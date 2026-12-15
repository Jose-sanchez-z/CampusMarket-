package com.campusmarket.demo.auth;

import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine plantillas;
    private final String remitente;
    private final String claveBrevo;
    private final ObjectMapper mapper;
    private final HttpClient cliente = HttpClient.newHttpClient();

    public EmailService(JavaMailSender mailSender, TemplateEngine plantillas, ObjectMapper mapper,
                        @Value("${campusmarket.correo.remitente}") String remitente,
                        @Value("${campusmarket.brevo.api-key:}") String claveBrevo) {
        this.mailSender = mailSender;
        this.plantillas = plantillas;
        this.remitente = remitente;
        this.claveBrevo = claveBrevo;
        this.mapper = mapper;
    }

    public void enviarToken(String destino, String nombre, String token, long minutosVigencia) {
        enviar(destino, "Código de verificación", "verificacion", nombre, "Ingresa este código en CampusMarket para activar tu cuenta.", token, minutosVigencia);
    }

    void enviar(String destino, String asunto, String plantilla, String nombre, String instruccion, String token, long minutos) {
        String titulo = "CampusMarket - " + asunto;
        String texto = instruccion + "\n" + token + "\nVence en " + minutos
                + " minutos.\nSi no solicitaste este mensaje, puedes ignorarlo.";
        Context contexto = new Context();
        contexto.setVariable("nombre", nombre);
        contexto.setVariable("token", token);
        contexto.setVariable("minutos", minutos);
        String html = plantillas.process("correos/" + plantilla, contexto);

        entregar(destino, nombre, titulo, texto, html);
    }

    public void avisarCaducidad(String destino, String nombre, String producto, long dias, String panel) {
        Context contexto = new Context();
        contexto.setVariables(Map.of("nombre", nombre, "producto", producto, "dias", dias, "panel", panel));
        String texto = "Hola, " + nombre + ". La publicación «" + producto + "» vence en " + dias
                + (dias == 1 ? " día." : " días.") + " Puedes renovarla en " + panel;
        entregar(destino, nombre, "CampusMarket - Tu publicación está por vencer", texto,
                plantillas.process("correos/aviso-caducidad", contexto));
    }

    private void entregar(String destino, String nombre, String titulo, String texto, String html) {
        if (!claveBrevo.isBlank()) {
            enviarPorBrevo(destino, nombre, titulo, texto, html);
            return;
        }

        mailSender.send(mensaje -> {
            MimeMessageHelper cabecera = new MimeMessageHelper(mensaje, "UTF-8");
            cabecera.setFrom(remitente);
            cabecera.setTo(destino);
            cabecera.setSubject(titulo);
            MimeBodyPart plano = new MimeBodyPart();
            plano.setText(texto, "UTF-8");
            MimeBodyPart enriquecido = new MimeBodyPart();
            enriquecido.setText(html, "UTF-8", "html");
            MimeMultipart alternativas = new MimeMultipart("alternative");
            alternativas.addBodyPart(plano);
            alternativas.addBodyPart(enriquecido);
            mensaje.setContent(alternativas);
        });
    }

    private void enviarPorBrevo(String destino, String nombre, String titulo, String texto, String html) {
        String cuerpo = mapper.writeValueAsString(Map.of(
                "sender", Map.of("name", "CampusMarket", "email", remitente),
                "to", List.of(Map.of("email", destino, "name", nombre)),
                "subject", titulo, "textContent", texto, "htmlContent", html));
        HttpRequest peticion = HttpRequest.newBuilder(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(15))
                .header("api-key", claveBrevo)
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, UTF_8))
                .build();
        try {
            int estado = cliente.send(peticion, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (estado >= 300) {
                throw new IllegalStateException("Brevo rechazó el envío (HTTP " + estado + ")");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Envío de correo interrumpido", e);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo conectar con Brevo", e);
        }
    }
}
