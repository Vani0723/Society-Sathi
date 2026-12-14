package com.societystaff.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societystaff.config.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Sends email through Brevo's HTTP API (BREVO_API_KEY; works on hosts that block SMTP) or plain SMTP
 * (MAIL_HOST, e.g. Gmail with an app password). With neither configured it runs in demo mode:
 * nothing is sent and the caller shows the code on screen instead.
 */
@Service
@Slf4j
public class EmailService {

    private static final URI BREVO = URI.create("https://api.brevo.com/v3/smtp/email");

    private final String brevoKey;
    private final String from;
    private final String smtpHost;
    private final ObjectProvider<JavaMailSender> smtp;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public EmailService(@Value("${app.mail.brevo-api-key:}") String brevoKey,
                        @Value("${app.mail.from:}") String from,
                        @Value("${spring.mail.host:}") String smtpHost,
                        ObjectProvider<JavaMailSender> smtp, ObjectMapper json) {
        this.brevoKey = brevoKey.trim();
        this.from = from.trim();
        this.smtpHost = smtpHost.trim();
        this.smtp = smtp;
        this.json = json;
    }

    /** True when real emails go out. */
    public boolean enabled() {
        return !from.isEmpty() && (!brevoKey.isEmpty() || !smtpHost.isEmpty());
    }

    /** @return true if sent, false in demo mode. */
    public boolean send(String to, String subject, String text) {
        if (!enabled()) {
            log.info("[demo email] to={} subject={}", to, subject);
            return false;
        }
        try {
            if (!brevoKey.isEmpty()) {
                String body = json.writeValueAsString(Map.of(
                        "sender", Map.of("name", "SocietySathi", "email", from),
                        "to", List.of(Map.of("email", to)),
                        "subject", subject,
                        "textContent", text));
                HttpRequest req = HttpRequest.newBuilder(BREVO).timeout(Duration.ofSeconds(15))
                        .header("api-key", brevoKey).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() / 100 != 2) {
                    throw new IllegalStateException("Brevo answered " + res.statusCode() + ": " + res.body());
                }
            } else {
                SimpleMailMessage m = new SimpleMailMessage();
                m.setFrom(from);
                m.setTo(to);
                m.setSubject(subject);
                m.setText(text);
                smtp.getObject().send(m);
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed();
        } catch (Exception e) {
            log.warn("Email to {} failed: {}", to, e.getMessage());
            throw failed();
        }
    }

    private static ApiException failed() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "We couldn't send the email right now. Please try again in a minute.");
    }
}
