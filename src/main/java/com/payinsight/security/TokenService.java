package com.payinsight.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/**
 * Signed, expiring session tokens (HMAC-SHA256). Format:  base64url(payload) "." base64url(signature)
 * The payload holds the username, role, customer id, display name and the expiry time.
 * The server keeps no session: it only needs the secret. Tokens cannot be revoked before they expire.
 */
public class TokenService {

    private static final String VERSION = "v1";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] secret;
    private final Clock clock;

    public TokenService(byte[] secret, Clock clock) {
        if (secret == null || secret.length < 32) {
            throw new IllegalArgumentException("The token secret must have at least 32 bytes.");
        }
        this.secret = secret.clone();
        this.clock = clock;
    }

    public String issue(AuthUser user, Duration lifetime) {
        long expires = clock.instant().plus(lifetime).getEpochSecond();
        String payload = String.join("\n", VERSION, clean(user.getUsername()), user.getRole().name(),
                user.getCustomerId() == null ? "" : clean(user.getCustomerId()), clean(user.getDisplayName()), String.valueOf(expires));
        byte[] body = payload.getBytes(StandardCharsets.UTF_8);
        return ENCODER.encodeToString(body) + "." + ENCODER.encodeToString(sign(body));
    }

    /** Returns the user when the token is authentic and not expired, otherwise empty. */
    public Optional<AuthUser> verify(String token) {
        try {
            if (token == null) {
                return Optional.empty();
            }
            int dot = token.indexOf('.');
            if (dot <= 0 || dot == token.length() - 1) {
                return Optional.empty();
            }
            byte[] body = DECODER.decode(token.substring(0, dot));
            byte[] signature = DECODER.decode(token.substring(dot + 1));
            if (!MessageDigest.isEqual(signature, sign(body))) {
                return Optional.empty();
            }
            String[] f = new String(body, StandardCharsets.UTF_8).split("\n", -1);
            if (f.length != 6 || !VERSION.equals(f[0])) {
                return Optional.empty();
            }
            if (clock.instant().getEpochSecond() >= Long.parseLong(f[5])) {
                return Optional.empty();
            }
            return Optional.of(new AuthUser(f[1], Role.valueOf(f[2]), f[3].isEmpty() ? null : f[3], f[4]));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private byte[] sign(byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace('\n', ' ').replace('\r', ' ');
    }
}
