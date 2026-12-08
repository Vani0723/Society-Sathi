package com.societystaff.push;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.societystaff.config.ApiException;
import com.societystaff.dto.Dtos.PushSubscribeRequest;
import com.societystaff.model.PushSubscription;
import com.societystaff.model.User;
import com.societystaff.repository.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Sends alerts to users' devices through their browser's push service, even when the app is closed. */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebPushService {

    private static final Duration VAPID_VALIDITY = Duration.ofHours(12);

    private final PushSubscriptionRepository subscriptions;
    private final VapidKeys vapid;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${app.push.subject}")
    private String subject;

    /** Host suffixes of real browser push services. Anything else is refused (prevents SSRF). */
    @Value("${app.push.allowed-hosts}")
    private List<String> allowedHosts;

    /** Optional extra endpoint prefix for local testing only (e.g. a mock push server). Empty in production. */
    @Value("${app.push.test-endpoint-prefix:}")
    private String testEndpointPrefix;

    public String publicKey() {
        return vapid.getPublicKeyB64();
    }

    @Transactional
    public void subscribe(User user, PushSubscribeRequest req) {
        byte[] p256dh;
        byte[] auth;
        try {
            p256dh = WebPushCrypto.fromB64url(req.keys().p256dh());
            auth = WebPushCrypto.fromB64url(req.keys().auth());
            WebPushCrypto.decodePublicKey(p256dh);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid push subscription keys");
        }
        if (auth.length != 16) {
            throw ApiException.badRequest("Invalid push subscription keys");
        }
        if (!isAllowedEndpoint(req.endpoint())) {
            throw ApiException.badRequest("Unsupported push service");
        }
        // A shared phone may switch accounts: the device then belongs to whoever logged in last.
        PushSubscription s = subscriptions.findByEndpoint(req.endpoint()).orElseGet(PushSubscription::new);
        s.setUser(user);
        s.setEndpoint(req.endpoint());
        s.setP256dh(req.keys().p256dh());
        s.setAuth(req.keys().auth());
        subscriptions.save(s);
    }

    @Transactional
    public void unsubscribe(String endpoint) {
        subscriptions.deleteByEndpoint(endpoint);
    }

    /** Pushes to all of the user's devices after the current transaction commits. Never throws. */
    public void send(Long userId, String title, String body, String url, String tag) {
        Runnable task = () -> {
            List<PushSubscription> subs = subscriptions.findByUserId(userId);
            if (subs.isEmpty()) {
                return;
            }
            byte[] payload;
            try {
                payload = json.writeValueAsBytes(Map.of("title", title, "body", body, "url", url, "tag", tag));
            } catch (Exception e) {
                log.warn("Could not serialise push payload", e);
                return;
            }
            subs.forEach(s -> deliver(s.getEndpoint(), s.getP256dh(), s.getAuth(), payload));
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private void deliver(String endpoint, String p256dh, String auth, byte[] payload) {
        if (!isAllowedEndpoint(endpoint)) {
            // e.g. stored while a test setting was active, or the allow-list was tightened since.
            subscriptions.deleteByEndpoint(endpoint);
            return;
        }
        try {
            URI uri = URI.create(endpoint);
            String audience = uri.getScheme() + "://" + uri.getAuthority();
            String jwt = WebPushCrypto.vapidJwt(audience, subject,
                    Instant.now().plus(VAPID_VALIDITY).getEpochSecond(), vapid.getPrivateKey());
            byte[] body = WebPushCrypto.encrypt(payload, WebPushCrypto.fromB64url(p256dh), WebPushCrypto.fromB64url(auth));

            HttpRequest req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "vapid t=" + jwt + ", k=" + vapid.getPublicKeyB64())
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", "86400")       // keep for a day if the phone is offline
                    .header("Urgency", "high")    // "your cook arrived" is time-sensitive
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();

            http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, err) -> {
                if (err != null) {
                    log.warn("Push to {} failed: {}", shortEndpoint(endpoint), err.toString());
                } else if (res.statusCode() == 404 || res.statusCode() == 410) {
                    // The user uninstalled / revoked permission: forget this device.
                    subscriptions.deleteByEndpoint(endpoint);
                    log.info("Removed expired push subscription {}", shortEndpoint(endpoint));
                } else if (res.statusCode() >= 300) {
                    log.warn("Push to {} rejected: {} {}", shortEndpoint(endpoint), res.statusCode(), res.body());
                } else {
                    log.debug("Push to {} accepted: {}", shortEndpoint(endpoint), res.statusCode());
                }
            });
        } catch (RuntimeException e) {
            log.warn("Push to {} failed: {}", shortEndpoint(endpoint), e.toString());
        }
    }

    boolean isAllowedEndpoint(String endpoint) {
        if (!testEndpointPrefix.isBlank() && endpoint.startsWith(testEndpointPrefix)) {
            return true;
        }
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();
            return "https".equals(uri.getScheme()) && host != null && uri.getUserInfo() == null
                    && allowedHosts.stream().anyMatch(h -> host.equals(h) || host.endsWith("." + h));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String shortEndpoint(String endpoint) {
        return endpoint.length() > 60 ? endpoint.substring(0, 60) + "…" : endpoint;
    }
}
