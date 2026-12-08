package com.societystaff.service;

import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.GatePassDto;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-lived, single-use gate passes shown as a QR code (and a 6-digit code) in the staff app.
 * Because a pass expires in 90 seconds and works once, a forwarded screenshot is useless.
 *
 * Kept in memory: fine for a single server. With several servers, move this to Redis or a DB table.
 */
@Service
public class GatePassService {

    public static final String QR_PREFIX = "SOCIETYSATHI:";
    private static final long VALID_SECONDS = 90;

    private record Pass(Long staffId, Instant expiresAt) {
    }

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Pass> passes = new ConcurrentHashMap<>();

    /** Issues a new pass for this staff member; any older pass of theirs stops working. */
    public synchronized GatePassDto issue(Long staffId) {
        Instant now = Instant.now();
        passes.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now) || e.getValue().staffId().equals(staffId));
        String code;
        do {
            code = "%06d".formatted(random.nextInt(1_000_000));
        } while (passes.containsKey(code));
        Instant expiresAt = now.plusSeconds(VALID_SECONDS);
        passes.put(code, new Pass(staffId, expiresAt));
        return new GatePassDto(code, QR_PREFIX + code, expiresAt, VALID_SECONDS);
    }

    /** Accepts either the raw 6-digit code or the full QR text. Returns the staff id; the pass is used up. */
    public Long redeem(String input) {
        String code = input == null ? "" : input.trim();
        if (code.startsWith(QR_PREFIX)) {
            code = code.substring(QR_PREFIX.length());
        }
        Pass pass = passes.remove(code);
        if (pass == null || pass.expiresAt().isBefore(Instant.now())) {
            throw ApiException.badRequest("Invalid or expired pass. Ask them to open a fresh gate pass in the app.");
        }
        return pass.staffId();
    }
}
