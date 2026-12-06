package com.campusmarket.demo.auth;

import org.springframework.stereotype.Component;

@Component
public class RecuperacionMailer {
    private final EmailService correo;

    public RecuperacionMailer(EmailService correo) {
        this.correo = correo;
    }

    public void enviar(String destino, String nombre, String token, long minutosVigencia) {
        correo.enviar(destino, "Recuperación de contraseña", "recuperacion", nombre,
                "Copia este token en CampusMarket para elegir una nueva contraseña.", token, minutosVigencia);
    }
}
