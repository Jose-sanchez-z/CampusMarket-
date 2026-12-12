package com.campusmarket.demo.auth;

import org.springframework.beans.factory.annotation.Value;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine plantillas;
    private final String remitente;

    public EmailService(JavaMailSender mailSender, TemplateEngine plantillas,
                        @Value("${campusmarket.correo.remitente}") String remitente) {
        this.mailSender = mailSender;
        this.plantillas = plantillas;
        this.remitente = remitente;
    }

    public void enviarToken(String destino, String nombre, String token, long minutosVigencia) {
        enviar(destino, "Código de verificación", "verificacion", nombre, "Ingresa este código en CampusMarket para activar tu cuenta.", token, minutosVigencia);
    }

    void enviar(String destino, String asunto, String plantilla, String nombre, String instruccion, String token, long minutos) {
        mailSender.send(mensaje -> {
            MimeMessageHelper cabecera = new MimeMessageHelper(mensaje, "UTF-8");
            cabecera.setFrom(remitente);
            cabecera.setTo(destino);
            cabecera.setSubject("CampusMarket - " + asunto);
            String vigencia = "Vence en " + minutos + " minutos.";
            String aviso = "Si no solicitaste este mensaje, puedes ignorarlo.";
            MimeBodyPart texto = new MimeBodyPart();
            texto.setText(instruccion + "\n" + token + "\n" + vigencia + "\n" + aviso, "UTF-8");
            MimeBodyPart html = new MimeBodyPart();
            Context contexto = new Context();
            contexto.setVariable("nombre", nombre);
            contexto.setVariable("token", token);
            contexto.setVariable("minutos", minutos);
            html.setText(plantillas.process("correos/" + plantilla, contexto), "UTF-8", "html");
            MimeMultipart alternativas = new MimeMultipart("alternative");
            alternativas.addBodyPart(texto);
            alternativas.addBodyPart(html);
            mensaje.setContent(alternativas);
        });
    }
}
