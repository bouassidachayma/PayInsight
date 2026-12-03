package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.payinsight.exception.AuthenticationException;
import com.payinsight.exception.TooManyAttemptsException;
import com.payinsight.security.Account;
import com.payinsight.security.AccountStore;
import com.payinsight.security.AuthService;
import com.payinsight.security.AuthUser;
import com.payinsight.security.LoginRateLimiter;
import com.payinsight.security.LoginResult;
import com.payinsight.security.PasswordHasher;
import com.payinsight.security.PasswordPolicy;
import com.payinsight.security.Role;
import com.payinsight.security.TokenService;
import com.payinsight.security.TransportPolicy;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Authentication building blocks. No database and no network needed. */
public class SecurityTest {

    private static final int FAST = 1000; // few iterations: keeps the tests quick (production uses 600 000)

    /** A clock the test can move forward. */
    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-02T10:00:00Z");
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advance(Duration d) { now = now.plus(d); }
    }

    static class MemoryAccounts implements AccountStore {
        final List<Account> list = new ArrayList<>();
        public Optional<Account> findByUsername(String u) { return list.stream().filter(a -> a.getUsername().equals(u)).findFirst(); }
        public List<Account> findAll() { return list; }
        public void insert(Account a) { list.add(a); }
        public boolean updatePasswordHash(String u, String h) { return false; }
        public int deleteByCustomerId(String c) { return 0; }
    }

    private static final byte[] SECRET = "0123456789abcdef0123456789abcdef-secret".getBytes(StandardCharsets.UTF_8);

    private AuthService service(MutableClock clock, MemoryAccounts accounts) {
        return new AuthService(accounts, new TokenService(SECRET, clock), new LoginRateLimiter(3, Duration.ofMinutes(15), clock),
                Duration.ofHours(8), clock, FAST);
    }

    private MemoryAccounts accounts() {
        MemoryAccounts a = new MemoryAccounts();
        a.insert(new Account("admin", PasswordHasher.hash("S3cret-admin-pw".toCharArray(), FAST), Role.ADMIN, null, "Administrator"));
        a.insert(new Account("c001", PasswordHasher.hash("Customer-pw-001".toCharArray(), FAST), Role.CUSTOMER, "C001", "Ahmed Ben Ali"));
        a.insert(new Account("agent", PasswordHasher.hash("Agent-pw-12345".toCharArray(), FAST), Role.AGENT, null, "Agent"));
        return a;
    }

    // ---------------- passwords ----------------

    @Test
    public void passwordIsHashedWithSaltAndVerified() {
        String h1 = PasswordHasher.hash("correct horse 42".toCharArray(), FAST);
        String h2 = PasswordHasher.hash("correct horse 42".toCharArray(), FAST);
        assertTrue(h1.startsWith("pbkdf2-sha256$1000$"));
        assertFalse("two hashes of the same password must differ (random salt)", h1.equals(h2));
        assertFalse("the password must not appear in the hash", h1.contains("correct"));
        assertTrue(PasswordHasher.verify("correct horse 42".toCharArray(), h1));
        assertFalse(PasswordHasher.verify("correct horse 43".toCharArray(), h1));
    }

    @Test
    public void malformedStoredHashIsRejectedWithoutException() {
        assertFalse(PasswordHasher.verify("x".toCharArray(), "garbage"));
        assertFalse(PasswordHasher.verify("x".toCharArray(), "pbkdf2-sha256$abc$AAAA$BBBB"));
        assertFalse(PasswordHasher.verify("x".toCharArray(), ""));
    }

    @Test
    public void passwordPolicyRejectsWeakPasswords() {
        assertFalse(PasswordPolicy.check("admin", "short1".toCharArray()).isEmpty());
        assertFalse(PasswordPolicy.check("admin", "myadminpassword1".toCharArray()).isEmpty());
        assertFalse(PasswordPolicy.check("bob", "aaaaaaaaaaaa1".toCharArray()).isEmpty());
        assertFalse(PasswordPolicy.check("bob", "onlyletterslong".toCharArray()).isEmpty());
        assertTrue(PasswordPolicy.check("bob", "Tr0ub4dor-and-3".toCharArray()).isEmpty());
    }

    // ---------------- tokens ----------------

    @Test
    public void tokenRoundTripKeepsIdentityAndRole() {
        MutableClock clock = new MutableClock();
        TokenService tokens = new TokenService(SECRET, clock);
        String token = tokens.issue(new AuthUser("c001", Role.CUSTOMER, "C001", "Ahmed Ben Ali"), Duration.ofHours(1));
        AuthUser user = tokens.verify(token).orElseThrow(AssertionError::new);
        assertEquals("c001", user.getUsername());
        assertEquals(Role.CUSTOMER, user.getRole());
        assertEquals("C001", user.getCustomerId());
        assertEquals("Ahmed Ben Ali", user.getDisplayName());
    }

    @Test
    public void tokenExpires() {
        MutableClock clock = new MutableClock();
        TokenService tokens = new TokenService(SECRET, clock);
        String token = tokens.issue(new AuthUser("admin", Role.ADMIN, null, "Admin"), Duration.ofHours(1));
        clock.advance(Duration.ofMinutes(59));
        assertTrue(tokens.verify(token).isPresent());
        clock.advance(Duration.ofMinutes(2));
        assertFalse("an expired token must be refused", tokens.verify(token).isPresent());
    }

    @Test
    public void tamperedTokenIsRefused() {
        MutableClock clock = new MutableClock();
        TokenService tokens = new TokenService(SECRET, clock);
        String token = tokens.issue(new AuthUser("c001", Role.CUSTOMER, "C001", "Ahmed"), Duration.ofHours(1));

        // 1. flip one character of the signature
        String badSignature = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "B" : "A") + token.charAt(token.length() - 1);
        assertFalse(tokens.verify(badSignature).isPresent());

        // 2. keep the signature but replace the payload by an admin payload
        String adminPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                "v1\nc001\nADMIN\n\nAhmed\n9999999999".getBytes(StandardCharsets.UTF_8));
        assertFalse("privilege escalation by editing the payload must fail", tokens.verify(adminPayload + token.substring(token.indexOf('.'))).isPresent());

        // 3. a token signed with another secret
        TokenService other = new TokenService("another-secret-another-secret-123456".getBytes(StandardCharsets.UTF_8), clock);
        assertFalse(tokens.verify(other.issue(new AuthUser("admin", Role.ADMIN, null, "A"), Duration.ofHours(1))).isPresent());

        // 4. junk
        for (String junk : new String[]{null, "", ".", "abc", "a.b", "....", "not a token"}) {
            assertFalse("junk token accepted: " + junk, tokens.verify(junk).isPresent());
        }
    }

    @Test
    public void shortSecretIsRefused() {
        try {
            new TokenService("short".getBytes(StandardCharsets.UTF_8), Clock.systemUTC());
            fail("a short secret must be refused");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    // ---------------- login ----------------

    @Test
    public void loginSucceedsAndTokenWorks() {
        MutableClock clock = new MutableClock();
        AuthService auth = service(clock, accounts());
        LoginResult result = auth.login("c001", "Customer-pw-001".toCharArray());
        assertEquals("CUSTOMER", result.getRole());
        assertEquals("C001", result.getCustomerId());
        assertEquals(8 * 3600, result.getExpiresIn());
        assertEquals("c001", auth.verifyToken(result.getToken()).getUsername());
    }

    @Test
    public void wrongPasswordAndUnknownUserGiveTheSameMessage() {
        AuthService auth = service(new MutableClock(), accounts());
        String wrongPassword = null, unknownUser = null;
        try { auth.login("admin", "wrong-password-1".toCharArray()); } catch (AuthenticationException e) { wrongPassword = e.getMessage(); }
        try { auth.login("nobody", "wrong-password-1".toCharArray()); } catch (AuthenticationException e) { unknownUser = e.getMessage(); }
        assertEquals("Wrong username or password.", wrongPassword);
        assertEquals("no user enumeration", wrongPassword, unknownUser);
    }

    @Test(expected = AuthenticationException.class)
    public void emptyCredentialsAreRefused() {
        service(new MutableClock(), accounts()).login("admin", new char[0]);
    }

    @Test(expected = AuthenticationException.class)
    public void garbageTokenIsRefused() {
        service(new MutableClock(), accounts()).verifyToken("garbage");
    }

    @Test
    public void repeatedFailuresLockTheLoginTemporarily() {
        MutableClock clock = new MutableClock();
        AuthService auth = service(clock, accounts());
        for (int i = 0; i < 3; i++) {
            try { auth.login("admin", "bad-guess-000".toCharArray()); fail(); } catch (AuthenticationException expected) { /* ok */ }
        }
        try {
            auth.login("admin", "S3cret-admin-pw".toCharArray()); // even the right password is refused while locked
            fail("the account should be locked");
        } catch (TooManyAttemptsException expected) {
            // ok
        }
        clock.advance(Duration.ofMinutes(16));
        assertEquals("ADMIN", auth.login("admin", "S3cret-admin-pw".toCharArray()).getRole());
    }

    @Test
    public void successResetsTheFailureCounter() {
        AuthService auth = service(new MutableClock(), accounts());
        for (int round = 0; round < 3; round++) {
            try { auth.login("admin", "bad-guess-000".toCharArray()); } catch (AuthenticationException ignored) { /* expected */ }
            try { auth.login("admin", "bad-guess-001".toCharArray()); } catch (AuthenticationException ignored) { /* expected */ }
            assertEquals("ADMIN", auth.login("admin", "S3cret-admin-pw".toCharArray()).getRole()); // never reaches 3 in a row
        }
    }

    // ---------------- SOAP basic authentication ----------------

    @Test
    public void basicAuthenticationWorksAndIsCached() {
        AuthService auth = service(new MutableClock(), accounts());
        AuthUser first = auth.authenticateBasic("agent", "Agent-pw-12345".toCharArray());
        AuthUser second = auth.authenticateBasic("agent", "Agent-pw-12345".toCharArray());
        assertEquals(Role.AGENT, first.getRole());
        assertEquals(first.getUsername(), second.getUsername());
        try {
            auth.authenticateBasic("agent", "Agent-pw-WRONG".toCharArray());
            fail("a wrong password must not be accepted just because a good one was cached");
        } catch (AuthenticationException expected) {
            // ok
        }
    }

    // ---------------- HTTPS policy ----------------

    @Test
    public void httpsPolicy() {
        assertTrue(TransportPolicy.isAcceptable(false, false, null));
        assertFalse(TransportPolicy.isAcceptable(true, false, null));
        assertFalse(TransportPolicy.isAcceptable(true, false, "http"));
        assertTrue(TransportPolicy.isAcceptable(true, true, null));
        assertTrue(TransportPolicy.isAcceptable(true, false, "https"));
        assertNull(null);
    }
}
