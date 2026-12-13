package com.campusmarket.demo.producto;

import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.TreeMap;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;

/** API de imágenes firmada. Las credenciales nunca forman parte de la URL HTTP. */
final class Cloudinary {
    private static final Pattern ENTREGA = Pattern.compile(
            "https://res\\.cloudinary\\.com/([\\w-]+)/image/upload/(?:v\\d+/)?(campusmarket/[\\w-]+)\\.\\w+");

    private final String cuenta;
    private final String clave;
    private final String secreto;
    private final ObjectMapper json;
    private final HttpClient cliente = HttpClient.newHttpClient();

    Cloudinary(String url, ObjectMapper json) {
        // Evitar que los errores de análisis de una URI incluyan las credenciales.
        var partes = Pattern.compile("cloudinary://([^:@/]+):([^@/]+)@([\\w-]+)/?").matcher(url);
        if (!partes.matches()) {
            throw new IllegalArgumentException("Formato de CLOUDINARY_URL incorrecto");
        }
        clave = partes.group(1);
        secreto = partes.group(2);
        cuenta = partes.group(3);
        this.json = json;
    }

    static String publicId(String url, String cuenta) {
        var partes = ENTREGA.matcher(url);
        if (!partes.matches() || !partes.group(1).equals(cuenta)) {
            throw new IllegalArgumentException("La imagen no pertenece a la carpeta de CampusMarket");
        }
        return partes.group(2);
    }

    String subir(MultipartFile archivo, String extension) throws IOException {
        String id = UUID.randomUUID().toString();
        var campos = new TreeMap<String, String>();
        campos.put("folder", "campusmarket");
        campos.put("public_id", id);
        String limite = UUID.randomUUID().toString();
        var cabecera = camposFirmados(campos, limite)
                + "--" + limite + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\""
                + id + "." + extension + "\"\r\nContent-Type: application/octet-stream\r\n\r\n";
        var cuerpo = HttpRequest.BodyPublishers.concat(
                HttpRequest.BodyPublishers.ofString(cabecera, UTF_8),
                HttpRequest.BodyPublishers.ofByteArray(archivo.getBytes()),
                HttpRequest.BodyPublishers.ofString("\r\n--" + limite + "--\r\n", UTF_8));
        String respuesta = ejecutar("upload", limite, cuerpo);
        String url = json.readTree(respuesta).path("secure_url").asString("");
        if (url.length() > 255 || !publicId(url, cuenta).equals("campusmarket/" + id)) {
            throw new IllegalStateException("URL de imagen inesperada");
        }
        return url;
    }

    void eliminar(String url) throws IOException {
        var campos = new TreeMap<String, String>();
        campos.put("public_id", publicId(url, cuenta));
        String limite = UUID.randomUUID().toString();
        String cuerpo = camposFirmados(campos, limite) + "--" + limite + "--\r\n";
        ejecutar("destroy", limite, HttpRequest.BodyPublishers.ofString(cuerpo, UTF_8));
    }

    private String camposFirmados(TreeMap<String, String> campos, String limite) {
        campos.put("timestamp", Long.toString(Instant.now().getEpochSecond()));
        // Cloudinary firma los parámetros en orden alfabético, sin file, api_key ni signature.
        String parametros = campos.entrySet().stream()
                .map(campo -> campo.getKey() + "=" + campo.getValue())
                .collect(Collectors.joining("&"));
        try {
            byte[] firma = MessageDigest.getInstance("SHA-256").digest((parametros + secreto).getBytes(UTF_8));
            campos.put("signature", HexFormat.of().formatHex(firma));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        campos.put("api_key", clave);
        StringBuilder cuerpo = new StringBuilder();
        campos.forEach((nombre, valor) -> cuerpo.append("--").append(limite)
                .append("\r\nContent-Disposition: form-data; name=\"").append(nombre)
                .append("\"\r\n\r\n").append(valor).append("\r\n"));
        return cuerpo.toString();
    }

    private String ejecutar(String accion, String limite, HttpRequest.BodyPublisher cuerpo) throws IOException {
        var peticion = HttpRequest.newBuilder(URI.create("https://api.cloudinary.com/v1_1/" + cuenta + "/image/" + accion))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .POST(cuerpo).build();
        try {
            var respuesta = cliente.send(peticion, HttpResponse.BodyHandlers.ofString(UTF_8));
            if (respuesta.statusCode() >= 300) {
                throw new IOException("Cloudinary rechazó la operación (HTTP " + respuesta.statusCode() + ")");
            }
            return respuesta.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Operación de imagen interrumpida", e);
        }
    }
}
