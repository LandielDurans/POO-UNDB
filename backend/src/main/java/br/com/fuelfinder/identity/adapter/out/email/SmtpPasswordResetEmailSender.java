package br.com.fuelfinder.identity.adapter.out.email;

import br.com.fuelfinder.identity.application.model.PasswordResetEmail;
import br.com.fuelfinder.identity.application.port.out.PasswordResetEmailSender;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

public final class SmtpPasswordResetEmailSender implements PasswordResetEmailSender {

    static final String SUBJECT = "Redefinição de senha no FuelFinder";

    private static final DateTimeFormatter EXPIRATION_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")
                    .withZone(ZoneId.of("America/Sao_Paulo"));

    private final JavaMailSender mailSender;
    private final String from;
    private final String linkBaseUrl;

    public SmtpPasswordResetEmailSender(JavaMailSender mailSender, String from, String linkBaseUrl) {
        this.mailSender = Objects.requireNonNull(mailSender);
        this.from = requireText(from, "Remetente nao pode ser vazio.");
        this.linkBaseUrl = requireText(linkBaseUrl, "URL do link de redefinicao nao pode ser vazia.");
    }

    @Override
    public void send(PasswordResetEmail email) {
        Objects.requireNonNull(email, "Email nao pode ser nulo.");

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email.recipient().value());
        message.setSubject(SUBJECT);
        message.setText(body(email));

        // O token bruto existe apenas no corpo da mensagem;
        // nunca deve ser registrado em logs.
        mailSender.send(message);
    }

    String resetLink(String token) {
        return linkBaseUrl
                + (linkBaseUrl.contains("?") ? "&" : "?")
                + "token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    private String body(PasswordResetEmail email) {
        return """
                Olá, %s!

                Recebemos um pedido para redefinir a senha da sua conta no \
                FuelFinder. Para criar uma nova senha, use o link abaixo:

                %s

                O link é válido até %s (horário de Brasília) e só pode ser \
                usado uma vez. Ao trocar a senha, todas as suas sessões \
                abertas serão encerradas.

                Se você não pediu a redefinição, ignore este e-mail: sua \
                senha continua a mesma.

                Equipe FuelFinder
                """.formatted(
                email.name(),
                resetLink(email.token()),
                EXPIRATION_FORMAT.format(email.expiresAt())
        );
    }

    private static String requireText(String value, String message) {
        Objects.requireNonNull(value, message);

        if (value.isBlank()) {
            throw new IllegalArgumentException(message);
        }

        return value.trim();
    }
}
