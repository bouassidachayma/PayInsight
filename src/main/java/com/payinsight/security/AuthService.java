package com.payinsight.security;

import com.payinsight.exception.AuthenticationException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authentication for both entry points:
 *  - REST: login with username + password, then a signed Bearer token (login / verifyToken)
 *  - SOAP: HTTP Basic credentials on every call (authenticateBasic, with a short-lived cache because
 *    PBKDF2 is deliberately slow)
 * Failed attempts are rate limited, and an unknown user costs the same time as a wrong password.
 */
public class AuthService {

    private static final long BASIC_CACHE_MILLIS = 5 * 60 * 1000L;

    private final AccountStore accounts;
    private final TokenService tokens;
    private final LoginRateLimiter limiter;
    private final Duration tokenLifetime;
    private final Clock clock;
    private final String dummyHash;
    private final ConcurrentHashMap<String, CachedLogin> basicCache = new ConcurrentHashMap<>();

    public AuthService(AccountStore accounts, TokenService tokens, LoginRateLimiter limiter,
                       Duration tokenLifetime, Clock clock, int hashIterations) {
        this.accounts = accounts;
        this.tokens = tokens;
        this.limiter = limiter;
        this.tokenLifetime = tokenLifetime;
        this.clock = clock;
        this.dummyHash = PasswordHasher.hash("not-a-real-password".toCharArray(), hashIterations);
    }

    /** REST login. Throws AuthenticationException (401) or TooManyAttemptsException (429). */
    public LoginResult login(String username, char[] password) {
        AuthUser user = checkPassword("rest:" + username, username, password);
        String token = tokens.issue(user, tokenLifetime);
        return new LoginResult(token, tokenLifetime.getSeconds(), user.getRole().name(), user.getCustomerId(), user.getDisplayName());
    }

    /** Validates a Bearer token. */
    public AuthUser verifyToken(String token) {
        Optional<AuthUser> user = tokens.verify(token);
        if (user.isEmpty()) {
            throw new AuthenticationException("Your session is missing or expired. Please sign in again.");
        }
        return user.get();
    }

    /** SOAP: validates HTTP Basic credentials. */
    public AuthUser authenticateBasic(String username, char[] password) {
        String digest = digest(username, password);
        CachedLogin cached = basicCache.get(username);
        if (cached != null && cached.expires > clock.millis() && MessageDigest.isEqual(cached.digest, digest.getBytes(StandardCharsets.UTF_8))) {
            return cached.user;
        }
        AuthUser user = checkPassword("soap:" + username, username, password);
        basicCache.put(username, new CachedLogin(digest.getBytes(StandardCharsets.UTF_8), user, clock.millis() + BASIC_CACHE_MILLIS));
        return user;
    }

    private AuthUser checkPassword(String limiterKey, String username, char[] password) {
        if (username == null || username.isBlank() || password == null || password.length == 0) {
            throw new AuthenticationException("Wrong username or password.");
        }
        limiter.checkAllowed(limiterKey);
        Optional<Account> account = accounts.findByUsername(username.trim());
        boolean ok;
        if (account.isPresent()) {
            ok = PasswordHasher.verify(password, account.get().getPasswordHash());
        } else {
            PasswordHasher.verify(password, dummyHash); // same cost as a real check: no user enumeration by timing
            ok = false;
        }
        if (!ok) {
            limiter.recordFailure(limiterKey);
            throw new AuthenticationException("Wrong username or password.");
        }
        limiter.recordSuccess(limiterKey);
        return account.get().toUser();
    }

    private static String digest(String username, char[] password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(username.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0);
            md.update(new String(password).getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class CachedLogin {
        final byte[] digest;
        final AuthUser user;
        final long expires;

        CachedLogin(byte[] digest, AuthUser user, long expires) {
            this.digest = digest;
            this.user = user;
            this.expires = expires;
        }
    }
}
