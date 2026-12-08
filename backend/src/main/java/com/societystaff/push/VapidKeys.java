package com.societystaff.push;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.Properties;

/**
 * The server's VAPID key pair, which identifies this server to browser push services.
 * Taken from VAPID_PUBLIC_KEY / VAPID_PRIVATE_KEY if set; otherwise generated once and stored in
 * {@code app.push.key-file}. The key must stay the same: browsers' subscriptions are bound to it.
 */
@Component
@Slf4j
@Getter
public class VapidKeys {

    private final String publicKeyB64;
    private final PrivateKey privateKey;

    public VapidKeys(@Value("${app.push.public-key:}") String publicKey,
                     @Value("${app.push.private-key:}") String privateKey,
                     @Value("${app.push.key-file}") String keyFile) throws IOException {
        if (!publicKey.isBlank() && !privateKey.isBlank()) {
            this.publicKeyB64 = publicKey.trim();
            this.privateKey = WebPushCrypto.decodePrivateKey(WebPushCrypto.fromB64url(privateKey));
            return;
        }
        Path file = Path.of(keyFile);
        Properties props = new Properties();
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file)) {
                props.load(r);
            }
        } else {
            KeyPair kp = WebPushCrypto.generateKeyPair();
            props.setProperty("public", WebPushCrypto.b64url(WebPushCrypto.encodePublicKey((ECPublicKey) kp.getPublic())));
            props.setProperty("private", WebPushCrypto.b64url(kp.getPrivate().getEncoded()));
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (Writer w = Files.newBufferedWriter(file)) {
                props.store(w, "VAPID keys for Web Push. Keep private and do not change, or all devices must re-subscribe.");
            }
            log.info("Generated new VAPID key pair in {}", file.toAbsolutePath());
        }
        this.publicKeyB64 = props.getProperty("public");
        this.privateKey = WebPushCrypto.decodePrivateKey(WebPushCrypto.fromB64url(props.getProperty("private")));
    }
}
