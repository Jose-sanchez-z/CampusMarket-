package com.campusmarket.demo.auth;

import com.campusmarket.demo.producto.ImagenStorageService;

import com.campusmarket.demo.sesion.*;
import com.campusmarket.demo.api.ErrorApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/auth")
public class AuthController {

    public record LoginRequest(@NotBlank String correo, @NotBlank String password) {}
    public record LoginResponse(Long id, String nombre, String rol, String fotoUrl) {}
    public record YoResponse(Long id, String nombre, String correo, String rol, String fotoUrl) {}
    public record Mensaje(String mensaje) {}

    // Hash válido de relleno: gasta el mismo tiempo cuando el correo no existe (evita enumerar usuarios)
    private final String hashFalso;

    // S4-T10 / H-02: límite de intentos fallidos de login (misma política que la verificación)
    private static final Duration VENTANA_LOGIN = Duration.ofMinutes(15);
    private static final int MAX_FALLOS_LOGIN_CORREO = 5;
    private static final int MAX_FALLOS_LOGIN_IP = 20;

    private final UsuarioRepository usuarios;
    private final SesionService sesiones;
    private final PasswordEncoder encoder;
    private final IntentosLimiter limiter;
    private final boolean cookieSecure;
    private final String cookieSameSite;

    public AuthController(UsuarioRepository usuarios, SesionService sesiones, PasswordEncoder encoder,
                          IntentosLimiter limiter,
                          @Value("${app.cookie.secure:false}") boolean cookieSecure,
                          @Value("${app.cookie.samesite:Lax}") String cookieSameSite) {
        this.usuarios = usuarios;
        this.sesiones = sesiones;
        this.encoder = encoder;
        this.limiter = limiter;
        this.hashFalso = encoder.encode("relleno-anti-enumeracion");
        this.cookieSecure = cookieSecure;
        this.cookieSameSite = cookieSameSite;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest body, HttpServletRequest req) {
        String correo = body.correo().trim().toLowerCase();
        String claveCorreo = "l:" + correo;
        String claveIp = "lip:" + req.getRemoteAddr();

        // 429 antes de comprobar la clave: con el límite alcanzado ni la contraseña correcta entra
        if (limiter.bloqueado(claveCorreo, MAX_FALLOS_LOGIN_CORREO, VENTANA_LOGIN)
                || limiter.bloqueado(claveIp, MAX_FALLOS_LOGIN_IP, VENTANA_LOGIN)) {
            return ResponseEntity.status(429).body(
                    new ErrorApi("DEMASIADOS_INTENTOS", "Demasiados intentos. Intenta de nuevo más tarde"));
        }

        var usuario = usuarios.findByCorreo(correo).orElse(null);

        boolean passwordOk = encoder.matches(body.password(),
                usuario != null ? usuario.getPasswordHash() : hashFalso);

        if (usuario == null || !passwordOk) {
            limiter.registrar(claveCorreo);
            limiter.registrar(claveIp);
            return ResponseEntity.status(401).body(new ErrorApi("CREDENCIALES_INVALIDAS", "Credenciales incorrectas"));   // 401 Inválido
        }
        if (!"ACTIVA".equals(usuario.getEstado())) {
            return ResponseEntity.status(403).body(new ErrorApi("CUENTA_PENDIENTE", "Cuenta pendiente de verificación")); // CA-03-02
        }

        limiter.limpiar(claveCorreo); // un acceso correcto reinicia el contador de esa cuenta
        String token = sesiones.crear(usuario);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(token, sesiones.getDuracion()).toString()) // CA-03-01
                .body(new LoginResponse(usuario.getId(), usuario.getNombre(), usuario.getRol(), ImagenStorageService.urlImagen(usuario.getFotoPerfil())));
    }

    @RequiereSesion
    @PostMapping("/logout")
    public ResponseEntity<Mensaje> logout(HttpServletRequest req) {
        String token = (String) req.getAttribute(SesionInterceptor.ATTR_TOKEN);
        sesiones.revocar(token);                                                              // CA-03-03
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                .body(new Mensaje("Sesión cerrada"));
    }

    @RequiereSesion
    @GetMapping("/yo")
    public YoResponse yo(HttpServletRequest req) {
        Usuario u = (Usuario) req.getAttribute(SesionInterceptor.ATTR_USUARIO);
        return new YoResponse(u.getId(), u.getNombre(), u.getCorreo(), u.getRol(), ImagenStorageService.urlImagen(u.getFotoPerfil()));
    }

    private ResponseCookie cookie(String valor, Duration maxAge) {
        return ResponseCookie.from(SesionInterceptor.COOKIE, valor)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/")
                .maxAge(maxAge)
                .build();
    }
}
