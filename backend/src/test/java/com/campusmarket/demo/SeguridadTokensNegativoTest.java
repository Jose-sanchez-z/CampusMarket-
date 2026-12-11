package com.campusmarket.demo;

import com.campusmarket.demo.auth.RegistroService;
import com.campusmarket.demo.auth.TokenRecuperacion;
import com.campusmarket.demo.auth.TokenVerificacion;
import com.campusmarket.demo.sesion.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** S4-T09 · Tokens de verificación (HU-02) y de recuperación (HU-04): ninguno inválido puede surtir efecto. */
class SeguridadTokensNegativoTest extends SeguridadBase {

    private static final Instant FUTURO = Instant.now().plus(1, ChronoUnit.HOURS);
    private static final Instant PASADO = Instant.now().minus(1, ChronoUnit.HOURS);

    // ---------------------------------------------------------------- ayudas

    private Usuario pendienteConToken(String codigo, Instant vence, boolean usado) {
        Usuario u = usuario("pend" + siguiente() + "@uni.edu", "ESTUDIANTE", "PENDIENTE");
        TokenVerificacion t = new TokenVerificacion(u.getId(), RegistroService.hash(codigo), vence);
        if (usado) t.marcarUsado();
        tokensVerificacion.save(t);
        return u;
    }

    private int verificar(String correo, String token, String ip) throws Exception {
        return mvc.perform(post("/auth/verificar").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .content("{\"correo\":\"" + correo + "\",\"token\":\"" + token + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private int reenviar(String correo, String ip) throws Exception {
        return mvc.perform(post("/auth/reenviartoken").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .content("{\"correo\":\"" + correo + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private Usuario activaConTokenRecuperacion(String token, Instant vence, boolean usado) {
        Usuario u = usuario("rec" + siguiente() + "@uni.edu", "ESTUDIANTE", "ACTIVA");
        TokenRecuperacion t = new TokenRecuperacion(u.getId(), RegistroService.hash(token), vence, Instant.now());
        t.setUsado(usado);
        tokensRecuperacion.save(t);
        return u;
    }

    private int confirmar(String token, String clave, String ip) throws Exception {
        return mvc.perform(post("/auth/recuperacion/confirmar").contentType(MediaType.APPLICATION_JSON)
                        .with(r -> { r.setRemoteAddr(ip); return r; })
                        .content("{\"token\":\"" + token + "\",\"nuevaContrasena\":\"" + clave + "\"}"))
                .andReturn().getResponse().getStatus();
    }

    private void assertSigueConClaveVieja(Usuario u) {
        Usuario actual = usuarios.findById(u.getId()).orElseThrow();
        assertTrue(encoder.matches(CLAVE, actual.getPasswordHash()), "La contraseña no debía cambiar");
    }

    private void assertSigueConClaveNuevaSinCambiar(String nueva, Usuario u) {
        Usuario actual = usuarios.findById(u.getId()).orElseThrow();
        assertFalse(encoder.matches(nueva, actual.getPasswordHash()), "La contraseña nueva no debía aplicarse");
    }

    // ---------------------------------------------------------------- verificación (HU-02)

    @Test
    void verificacionTokenVencidoNoActivaLaCuenta() throws Exception {
        Usuario u = pendienteConToken("111111", PASADO, false);
        int s = verificar(u.getCorreo(), "111111", ipNueva());
        assertTrue(s >= 400 && s < 500, "estado inesperado " + s);
        assertEquals("PENDIENTE", usuarios.findById(u.getId()).orElseThrow().getEstado());
    }

    @Test
    void verificacionTokenYaUsadoNoActivaLaCuenta() throws Exception {
        Usuario u = pendienteConToken("222222", FUTURO, true);
        int s = verificar(u.getCorreo(), "222222", ipNueva());
        assertTrue(s >= 400 && s < 500, "estado inesperado " + s);
        assertEquals("PENDIENTE", usuarios.findById(u.getId()).orElseThrow().getEstado());
    }

    @Test
    void verificacionTokenDeOtroUsuarioNoActivaLaCuenta() throws Exception {
        Usuario victima = pendienteConToken("333333", FUTURO, false);
        Usuario atacante = pendienteConToken("444444", FUTURO, false);
        // el atacante intenta activar a la víctima con SU propio código
        int s = verificar(victima.getCorreo(), "444444", ipNueva());
        assertTrue(s >= 400 && s < 500, "estado inesperado " + s);
        assertEquals("PENDIENTE", usuarios.findById(victima.getId()).orElseThrow().getEstado());
        assertEquals("PENDIENTE", usuarios.findById(atacante.getId()).orElseThrow().getEstado());
    }

    @Test
    void verificacionTokenConCaracteresAlteradosNoActivaLaCuenta() throws Exception {
        Usuario u = pendienteConToken("555555", FUTURO, false);
        for (String alterado : new String[]{"555556", "055555", "55555", "5555555", "555 555", "55555a", "' OR '1'='1"}) {
            int s = verificar(u.getCorreo(), alterado, ipNueva());
            assertTrue(s >= 400 && s < 500, "'" + alterado + "' dio " + s);
        }
        assertEquals("PENDIENTE", usuarios.findById(u.getId()).orElseThrow().getEstado());
    }

    @Test
    void verificacionCorreoInexistenteNoRevelaSiExiste() throws Exception {
        Usuario u = pendienteConToken("666666", FUTURO, false);
        int existente = verificar(u.getCorreo(), "000000", ipNueva());
        int inexistente = verificar("nadie" + siguiente() + "@uni.edu", "000000", ipNueva());
        assertEquals(existente, inexistente, "Mismo error exista o no el correo");
    }

    @Test
    void verificacionExcesoDeFallosBloqueaIncluidoElTokenCorrecto() throws Exception {
        Usuario u = pendienteConToken("777777", FUTURO, false);
        String ip = ipNueva();
        for (int i = 0; i < 5; i++) {
            assertTrue(verificar(u.getCorreo(), "00000" + i, ip) >= 400);
        }
        assertEquals(429, verificar(u.getCorreo(), "777777", ip), "Con el límite alcanzado debe responder 429");
        assertEquals("PENDIENTE", usuarios.findById(u.getId()).orElseThrow().getEstado());
    }

    @Test
    void reenviosConsecutivosSeLimitanA429() throws Exception {
        Usuario u = pendienteConToken("888888", FUTURO, false);
        String ip = ipNueva();
        for (int i = 0; i < 3; i++) assertEquals(200, reenviar(u.getCorreo(), ip));
        assertEquals(429, reenviar(u.getCorreo(), ip));
    }

    // ---------------------------------------------------------------- recuperación (HU-04)

    private static final String NUEVA = "ClaveNueva456!";

    @Test
    void recuperacionTokenVencidoNoCambiaLaClave() throws Exception {
        Usuario u = activaConTokenRecuperacion("vencido-abc", PASADO, false);
        assertEquals(400, confirmar("vencido-abc", NUEVA, ipNueva()));
        assertSigueConClaveVieja(u);
    }

    @Test
    void recuperacionTokenYaUsadoNoCambiaLaClave() throws Exception {
        Usuario u = activaConTokenRecuperacion("usado-abc", FUTURO, true);
        assertEquals(400, confirmar("usado-abc", NUEVA, ipNueva()));
        assertSigueConClaveVieja(u);
    }

    @Test
    void recuperacionTokenDeOtroUsuarioSoloAfectaASuDueno() throws Exception {
        Usuario victima = usuario("vic" + siguiente() + "@uni.edu", "ESTUDIANTE", "ACTIVA");
        Usuario atacante = activaConTokenRecuperacion("tok-atacante-xyz", FUTURO, false);
        // el token vale para su dueño, jamás para la víctima: el cuerpo no admite elegir cuenta
        assertEquals(200, confirmar("tok-atacante-xyz", NUEVA, ipNueva()));
        assertSigueConClaveVieja(victima);
        assertFalse(encoder.matches(CLAVE, usuarios.findById(atacante.getId()).orElseThrow().getPasswordHash()));
    }

    @Test
    void recuperacionTokenConCaracteresAlteradosNoCambiaLaClave() throws Exception {
        String valido = "abcDEF123_-abcDEF123_-abcDEF123_-abcDEF123_-xyz";
        Usuario u = activaConTokenRecuperacion(valido, FUTURO, false);
        for (String alterado : new String[]{valido.substring(0, 10) + "Z" + valido.substring(11),
                valido.toUpperCase(), valido + "x", valido.substring(1), " ", "' OR '1'='1"}) {
            int s = confirmar(alterado, NUEVA, ipNueva());
            assertTrue(s == 400, "'" + alterado + "' dio " + s);
        }
        assertSigueConClaveVieja(u);
        assertSigueConClaveNuevaSinCambiar(NUEVA, u);
    }

    @Test
    void recuperacionTokenUsadoUnaVezNoSirveUnaSegunda() throws Exception {
        Usuario u = activaConTokenRecuperacion("una-vez-abc", FUTURO, false);
        assertEquals(200, confirmar("una-vez-abc", NUEVA, ipNueva()));
        assertEquals(400, confirmar("una-vez-abc", "OtraClave789!", ipNueva()));
        Usuario actual = usuarios.findById(u.getId()).orElseThrow();
        assertTrue(encoder.matches(NUEVA, actual.getPasswordHash()));
    }

    @Test
    void recuperacionExcesoDeFallosBloqueaPorIp() throws Exception {
        Usuario u = activaConTokenRecuperacion("bloqueo-abc", FUTURO, false);
        String ip = ipNueva();
        for (int i = 0; i < 10; i++) assertEquals(400, confirmar("falso-" + i, NUEVA, ip));
        assertEquals(429, confirmar("bloqueo-abc", NUEVA, ip), "Superado el límite, ni el token correcto debe valer");
        assertSigueConClaveVieja(u);
    }
}
