package com.campusmarket.demo.auth;

import org.springframework.beans.factory.annotation.Value;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMultipart;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.web.util.HtmlUtils;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String remitente;

    public EmailService(JavaMailSender mailSender,
                        @Value("${campusmarket.correo.remitente}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    public void enviarToken(String destino, String token, long minutosVigencia) {
        enviar(destino, "Código de verificación", "Verifica tu correo", "Ingresa este código en CampusMarket para activar tu cuenta.", token, minutosVigencia);
    }

    void enviar(String destino, String asunto, String titulo, String instruccion, String token, long minutos) {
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
            html.setText("""
                    <div lang="es" style="background:#f1efff;padding:24px;font-family:Arial,sans-serif;color:#282b51">
                      <div style="max-width:480px;margin:auto;background:white;padding:28px;border-radius:12px">
                        <strong style="color:#0050d4">CampusMarket</strong>
                        <h1 style="font-size:22px">%s</h1><p>%s</p>
                        <p style="padding:16px;background:#eef3ff;color:#003eaa;font: bold 20px monospace;word-break:break-all">%s</p>
                        <p>%s</p><p style="color:#555881">%s</p>
                      </div>
                    </div>
                    """.formatted(titulo, instruccion, HtmlUtils.htmlEscape(token), vigencia, aviso), "UTF-8", "html");
            MimeMultipart alternativas = new MimeMultipart("alternative");
            alternativas.addBodyPart(texto);
            alternativas.addBodyPart(html);
            mensaje.setContent(alternativas);
        });
    }
}
