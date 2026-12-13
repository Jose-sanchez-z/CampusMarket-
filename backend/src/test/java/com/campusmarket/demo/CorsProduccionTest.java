package com.campusmarket.demo;

import com.campusmarket.demo.sesion.Usuario;
import com.campusmarket.demo.sesion.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:pruebaCors;MODE=PostgreSQL",
    "APP_CORS_ORIGEN=http://localhost:5173, https://campus-market-orcin-seven.vercel.app",
    "APP_COOKIE_SECURE=true", "APP_COOKIE_SAMESITE=None"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CorsProduccionTest {
    private static final String ORIGEN = "https://campus-market-orcin-seven.vercel.app";
    @Autowired MockMvc mvc;

    @Test
    void loginEntreSitios(@Autowired UsuarioRepository usuarios, @Autowired PasswordEncoder encoder) throws Exception {
        Usuario usuario = new Usuario();
        usuario.setCorreo("cors@example.org");
        usuario.setNombre("Test");
        usuario.setEstado("ACTIVA");
        usuario.setRol("ESTUDIANTE");
        usuario.setPasswordHash(encoder.encode("Clave123!"));
        usuarios.save(usuario);
        mvc.perform(post("/auth/login").header("Origin", ORIGEN).contentType("application/json")
                .content("""
                    {"correo":"cors@example.org","password":"Clave123!"}
                    """))
            .andExpect(status().isOk())
            .andExpect(cookie().secure("CM_SESION", true))
            .andExpect(cookie().httpOnly("CM_SESION", true))
            .andExpect(cookie().sameSite("CM_SESION", "None"));
    }

    @Test
    void registroPermitePreflightSinSesion() throws Exception {
        mvc.perform(options("/auth/registro").header("Origin", ORIGEN)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type,authorization"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", ORIGEN))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
            .andExpect(header().exists("Access-Control-Allow-Headers"));
    }

    @Test
    void sesionAusenteEsLegibleSoloDesdeOrigenesPermitidos() throws Exception {
        for (String origen : new String[]{ORIGEN, "http://localhost:5173"}) {
            mvc.perform(get("/auth/yo").header("Origin", origen))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", origen));
        }
        mvc.perform(get("/auth/yo").header("Origin", "https://otro.example"))
            .andExpect(status().isForbidden())
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
