package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.messaging.EmailService;
import com.societystaff.model.CodePurpose;
import com.societystaff.model.User;
import com.societystaff.model.VerificationCode;
import com.societystaff.repository.VerificationCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 6-digit email codes for sign-up verification and password reset: valid 10 minutes, 5 tries,
 * one new code per minute and at most 6 per hour per person.
 */
@Service
@RequiredArgsConstructor
public class CodeService {

    public static final int VALID_MINUTES = 10;
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration RESEND_WAIT = Duration.ofSeconds(60);
    private static final int MAX_PER_HOUR = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final VerificationCodeRepository codes;
    private final PasswordEncoder encoder;
    private final EmailService email;

    /** When no email service is configured, show the code on screen (demo) instead of failing. */
    @Value("${app.auth.show-codes-without-email:true}")
    private boolean showCodesWithoutEmail;

    /** What happened when a code was sent. demoCode is only set in demo mode. */
    public record Sent(String emailMasked, String demoCode, int resendInSeconds) {
    }

    /** Must run inside the caller's transaction. */
    public Sent send(User u, CodePurpose purpose) {
        if (u.getEmail() == null) {
            throw ApiException.badRequest("There's no email address on this account");
        }
        LocalDateTime now = LocalDateTime.now();
        var last = codes.findFirstByUserAndPurposeOrderByCreatedAtDesc(u, purpose);
        if (last.isPresent() && last.get().getCreatedAt().isAfter(now.minus(RESEND_WAIT))) {
            long wait = RESEND_WAIT.getSeconds() - Duration.between(last.get().getCreatedAt(), now).getSeconds();
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait " + Math.max(wait, 1) + " seconds before asking for a new code");
        }
        if (codes.countByUserAndCreatedAtAfter(u, now.minusHours(1)) >= MAX_PER_HOUR) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many codes asked for. Please try again in an hour.");
        }
        if (!email.enabled() && !showCodesWithoutEmail) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Email isn't set up on this server yet. Please contact the society office.");
        }
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        codes.deleteByUserAndPurpose(u, purpose);
        VerificationCode c = new VerificationCode();
        c.setUser(u);
        c.setPurpose(purpose);
        c.setCodeHash(encoder.encode(code));
        c.setExpiresAt(now.plusMinutes(VALID_MINUTES));
        codes.save(c);

        String what = purpose == CodePurpose.VERIFY_EMAIL ? "confirm your email" : "reset your password";
        boolean sent = email.send(u.getEmail(), "SocietySathi code: " + code,
                """
                Hi %s,

                Your SocietySathi code to %s is: %s

                It works for %d minutes. If you didn't ask for it, you can ignore this email.
                """.formatted(u.getName(), what, code, VALID_MINUTES));
        return new Sent(mask(u.getEmail()), sent ? null : code, (int) RESEND_WAIT.getSeconds());
    }

    /**
     * Checks a code; throws with a helpful message if wrong. Callers must not roll back on ApiException,
     * so that failed attempts are counted.
     */
    public void check(User u, CodePurpose purpose, String code) {
        VerificationCode c = codes.findFirstByUserAndPurposeOrderByCreatedAtDesc(u, purpose)
                .orElseThrow(() -> ApiException.badRequest("No code was sent. Tap “Send code” first."));
        if (c.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw ApiException.badRequest("This code has expired. Ask for a new one.");
        }
        if (c.getAttempts() >= MAX_ATTEMPTS) {
            throw ApiException.badRequest("Too many wrong tries. Ask for a new code.");
        }
        if (code == null || !encoder.matches(code.trim(), c.getCodeHash())) {
            c.setAttempts(c.getAttempts() + 1);
            int left = MAX_ATTEMPTS - c.getAttempts();
            throw ApiException.badRequest(left > 0 ? "Wrong code. " + left + " tr" + (left == 1 ? "y" : "ies") + " left." : "Too many wrong tries. Ask for a new code.");
        }
        codes.deleteByUserAndPurpose(u, purpose);
    }

    /** r***a@gmail.com */
    public static String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        String name = email.substring(0, at);
        return name.charAt(0) + "*".repeat(Math.max(1, Math.min(name.length() - 2, 5))) + name.charAt(name.length() - 1) + email.substring(at);
    }
}
