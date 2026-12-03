package com.payinsight.security;

import com.payinsight.config.AppSettings;
import com.payinsight.dao.AccountDao;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.logging.Logger;

/** Builds the one {@link AuthService} of this JVM from the settings. */
public final class Security {

    private static final Logger LOGGER = Logger.getLogger(Security.class.getName());
    private static AuthService instance;

    private Security() {
    }

    public static synchronized AuthService authService() {
        if (instance == null) {
            Clock clock = Clock.systemUTC();
            instance = new AuthService(
                    new AccountDao(),
                    new TokenService(tokenSecret(), clock),
                    new LoginRateLimiter(5, Duration.ofMinutes(15), clock),
                    Duration.ofHours(AppSettings.getInt("token.hours", 8)),
                    clock,
                    PasswordHasher.DEFAULT_ITERATIONS);
        }
        return instance;
    }

    private static byte[] tokenSecret() {
        String configured = AppSettings.get("token.secret", null);
        if (configured != null) {
            if (configured.length() < 32) {
                throw new IllegalStateException("token.secret must have at least 32 characters.");
            }
            return configured.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        byte[] random = new byte[48];
        new SecureRandom().nextBytes(random);
        LOGGER.warning("No token.secret configured: a random one was generated. Sessions end when the server restarts. "
                + "Set PAYINSIGHT_TOKEN_SECRET (32+ characters) for stable sessions.");
        return Base64.getEncoder().encode(random);
    }
}
