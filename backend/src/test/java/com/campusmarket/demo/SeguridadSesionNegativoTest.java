package com.campusmarket.demo;

import com.campusmarket.demo.auth.RegistroService;
import com.campusmarket.demo.auth.TokenRecuperacion;
import com.campusmarket.demo.sesion.Usuario;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** S4-T09 · Sesión (HU-03, HU-04): sin cookie, cookie alterada, revocada por logout y por recuperación. */
class SeguridadSesionNegativoTest extends SeguridadBase {

    private static final String[] RUTAS_PROTEGIDAS_GET = {"/auth/yo", "/productos/mios", "/usuarios/yo"};

    @Test
    void sinCookieLasRutasProtegidasDan401() throws Exception {
        for (String ruta : RUTAS_PROTEGIDAS_GET) {
            mvc.perform(get(ruta)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/auth/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void cookieAlteradaDa401() throws Exception {
        Cookie buena = login(estudiante("sa"));
        String v = buena.getValue();
        char cambiado = v.charAt(5) == 'A' ? 'B' : 'A';
        String[] alteradas = {
                v.substring(0, 5) + cambiado + v.substring(6),
                v + "x",
                v.substring(1),
                "inventada-" + siguiente(),
                ""
        };
        for (String valor : alteradas) {
            mvc.perform(get("/auth/yo").cookie(new Cookie("CM_SESION", valor)))
                    .andExpect(status().isUnauthorized());
        }
        // control: la cookie original sí funciona
        mvc.perform(get("/auth/yo").cookie(buena)).andExpect(status().isOk());
    }

    @Test
    void logoutRevocaLaSesionAunConLaCookieGuardada() throws Exception {
        Cookie c = login(estudiante("sl"));
        mvc.perform(get("/auth/yo").cookie(c)).andExpect(status().isOk());
        mvc.perform(post("/auth/logout").cookie(c)).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/auth/yo").cookie(c)).andExpect(status().isUnauthorized());
        mvc.perform(get("/productos/mios").cookie(c)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutDeUnaSesionNoCierraLasDemasDelMismoUsuarioPeroSiLaPropia() throws Exception {
        Usuario u = estudiante("sd");
        Cookie c1 = login(u);
        Cookie c2 = login(u);
        mvc.perform(post("/auth/logout").cookie(c1)).andExpect(status().is2xxSuccessful());
        mvc.perform(get("/auth/yo").cookie(c1)).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/yo").cookie(c2)).andExpect(status().isOk()); // comportamiento documentado
    }

    @Test
    void recuperarLaClaveRevocaTodasLasSesionesAbiertas() throws Exception {
        Usuario u = estudiante("sr");
        Cookie c1 = login(u);
        Cookie c2 = login(u);
        mvc.perform(get("/auth/yo").cookie(c1)).andExpect(status().isOk());

        tokensRecuperacion.save(new TokenRecuperacion(u.getId(), RegistroService.hash("rec-sesion-abc"),
                Instant.now().plus(1, ChronoUnit.HOURS), Instant.now()));
        mvc.perform(post("/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ipNueva()); return r; })
                        .content("{\"token\":\"rec-sesion-abc\",\"nuevaContrasena\":\"ClaveNueva456!\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/auth/yo").cookie(c1)).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/yo").cookie(c2)).andExpect(status().isUnauthorized());
        // y la clave antigua ya no sirve para iniciar sesión
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + u.getCorreo() + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void recuperacionFallidaNoRevocaSesiones() throws Exception {
        Cookie c = login(estudiante("sf"));
        mvc.perform(post("/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ipNueva()); return r; })
                        .content("{\"token\":\"no-existe\",\"nuevaContrasena\":\"ClaveNueva456!\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/auth/yo").cookie(c)).andExpect(status().isOk());
    }

    @Test
    void sesionVencidaDa401() throws Exception {
        Usuario u = estudiante("sv");
        Cookie c = login(u);
        sesiones.findAll().forEach(s -> {
            try {
                var campo = s.getClass().getDeclaredField("vencimiento");
                campo.setAccessible(true);
                campo.set(s, Instant.now().minus(1, ChronoUnit.MINUTES));
                sesiones.save(s);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        mvc.perform(get("/auth/yo").cookie(c)).andExpect(status().isUnauthorized());
    }

    @Test
    void cookieDeSesionNoEsLegibleDesdeJavaScript() throws Exception {
        Usuario u = estudiante("sh");
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ipNueva()); return r; })
                        .content("{\"correo\":\"" + u.getCorreo() + "\",\"password\":\"" + CLAVE + "\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().httpOnly("CM_SESION", true));
    }

    // ---------------------------------------------------------------- H-02 (corregido en S4-T10)

    private int intentarLogin(String correo, String clave, String ip) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .content("{\"correo\":\"" + correo + "\",\"password\":\"" + clave + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void loginTrasCincoFallosDa429AunConLaClaveCorrecta() throws Exception {
        Usuario u = estudiante("lx");
        String ip = ipNueva();
        for (int i = 0; i < 5; i++) assertEquals(401, intentarLogin(u.getCorreo(), "mala" + i, ip));
        assertEquals(429, intentarLogin(u.getCorreo(), "mala5", ip));
        assertEquals(429, intentarLogin(u.getCorreo(), CLAVE, ip), "Bloqueada: ni la clave correcta debe entrar");
    }

    @Test
    void elBloqueoPorCorreoNoAfectaACuentasDistintas() throws Exception {
        Usuario victima = estudiante("lv");
        Usuario otra = estudiante("lo");
        for (int i = 0; i < 5; i++) intentarLogin(victima.getCorreo(), "mala" + i, ipNueva());
        assertEquals(429, intentarLogin(victima.getCorreo(), CLAVE, ipNueva()));
        assertEquals(200, intentarLogin(otra.getCorreo(), CLAVE, ipNueva()), "Otra cuenta sigue funcionando");
    }

    @Test
    void unAccesoCorrectoReiniciaElContadorDeFallos() throws Exception {
        Usuario u = estudiante("lr");
        String ip = ipNueva();
        for (int i = 0; i < 4; i++) assertEquals(401, intentarLogin(u.getCorreo(), "mala" + i, ip));
        assertEquals(200, intentarLogin(u.getCorreo(), CLAVE, ip));
        for (int i = 0; i < 4; i++) assertEquals(401, intentarLogin(u.getCorreo(), "otra" + i, ip));
        assertEquals(200, intentarLogin(u.getCorreo(), CLAVE, ip), "Tras el reinicio aún quedan intentos");
    }

    @Test
    void correoInexistenteTambienSeLimitaYNoRevelaSiExiste() throws Exception {
        String fantasma = "fantasma" + siguiente() + "@uni.edu";
        Usuario real = estudiante("lq");
        int ultimoFantasma = 0, ultimoReal = 0;
        for (int i = 0; i < 6; i++) {
            ultimoFantasma = intentarLogin(fantasma, "mala" + i, ipNueva());
            ultimoReal = intentarLogin(real.getCorreo(), "mala" + i, ipNueva());
        }
        assertEquals(429, ultimoFantasma);
        assertEquals(429, ultimoReal, "Mismo comportamiento exista o no la cuenta");
    }
}
