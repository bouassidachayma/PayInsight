package com.payinsight.service.soap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.payinsight.business.PaymentProviderSimulator;
import com.payinsight.exception.AccessDeniedException;
import com.payinsight.exception.AuthenticationException;
import com.payinsight.security.Account;
import com.payinsight.security.AccountStore;
import com.payinsight.security.AuthService;
import com.payinsight.security.LoginRateLimiter;
import com.payinsight.security.PasswordHasher;
import com.payinsight.security.Role;
import com.payinsight.security.TokenService;

import org.junit.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** SOAP credentials checking and the server-side decision on customer payments. No SOAP runtime, no database. */
public class SoapAuthenticatorTest {

    private static final int FAST = 1000;

    private final List<Account> accounts = new ArrayList<>();
    private final AuthService auth;

    public SoapAuthenticatorTest() {
        accounts.add(new Account("agent", PasswordHasher.hash("Agent-pw-12345".toCharArray(), FAST), Role.AGENT, null, "Agent"));
        accounts.add(new Account("admin", PasswordHasher.hash("Admin-pw-12345".toCharArray(), FAST), Role.ADMIN, null, "Admin"));
        accounts.add(new Account("c001", PasswordHasher.hash("Cust-pw-123456".toCharArray(), FAST), Role.CUSTOMER, "C001", "Ahmed"));
        AccountStore store = new AccountStore() {
            public Optional<Account> findByUsername(String u) { return accounts.stream().filter(a -> a.getUsername().equals(u)).findFirst(); }
            public List<Account> findAll() { return accounts; }
            public void insert(Account a) { accounts.add(a); }
            public boolean updatePasswordHash(String u, String h) { return false; }
            public int deleteByCustomerId(String c) { return 0; }
        };
        Clock clock = Clock.systemUTC();
        auth = new AuthService(store, new TokenService("0123456789abcdef0123456789abcdef-secret".getBytes(StandardCharsets.UTF_8), clock),
                new LoginRateLimiter(50, Duration.ofMinutes(15), clock), Duration.ofHours(8), clock, FAST);
    }

    private static Map<String, List<String>> basic(String user, String password) {
        Map<String, List<String>> headers = new HashMap<>();
        headers.put("authorization", List.of("Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8))));
        return headers;
    }

    @Test
    public void headerParsingHandlesCaseAndGarbage() {
        String[] parsed = SoapAuthenticator.parseBasic(basic("agent", "pa:ss:word"));
        assertEquals("agent", parsed[0]);
        assertEquals("password may contain colons", "pa:ss:word", parsed[1]);

        Map<String, List<String>> upper = new HashMap<>();
        upper.put("Authorization", basic("a", "b").get("authorization"));
        assertEquals("a", SoapAuthenticator.parseBasic(upper)[0]);

        assertNull(SoapAuthenticator.parseBasic(null));
        assertNull(SoapAuthenticator.parseBasic(new HashMap<>()));
        Map<String, List<String>> bearer = new HashMap<>();
        bearer.put("Authorization", List.of("Bearer abc"));
        assertNull("a Bearer token is not accepted on SOAP", SoapAuthenticator.parseBasic(bearer));
        Map<String, List<String>> broken = new HashMap<>();
        broken.put("Authorization", List.of("Basic !!!not-base64!!!"));
        assertNull(SoapAuthenticator.parseBasic(broken));
        Map<String, List<String>> noColon = new HashMap<>();
        noColon.put("Authorization", List.of("Basic " + Base64.getEncoder().encodeToString("nocolon".getBytes(StandardCharsets.UTF_8))));
        assertNull(SoapAuthenticator.parseBasic(noColon));
    }

    @Test
    public void agentAndAdminMayUseSoap() {
        assertEquals(Role.AGENT, SoapAuthenticator.authenticate(auth, basic("agent", "Agent-pw-12345")).getRole());
        assertEquals(Role.ADMIN, SoapAuthenticator.authenticate(auth, basic("admin", "Admin-pw-12345")).getRole());
    }

    @Test
    public void customerAccountIsForbidden() {
        try {
            SoapAuthenticator.authenticate(auth, basic("c001", "Cust-pw-123456"));
            fail("a customer must not use the SOAP service");
        } catch (AccessDeniedException expected) {
            // ok
        }
    }

    @Test
    public void missingOrWrongCredentialsAreUnauthorized() {
        try {
            SoapAuthenticator.authenticate(auth, new HashMap<>());
            fail();
        } catch (AuthenticationException expected) {
            // ok
        }
        try {
            SoapAuthenticator.authenticate(auth, basic("agent", "Agent-pw-WRONG!"));
            fail();
        } catch (AuthenticationException expected) {
            // ok
        }
    }

    // ---- the customer cannot decide the outcome of his own payment ----

    @Test
    public void providerApprovesSmallAndDeclinesLargeAmounts() {
        assertEquals("approved", PaymentProviderSimulator.decide(new BigDecimal("12.50"), true).status);
        assertEquals("approved", PaymentProviderSimulator.decide(new BigDecimal("500.00"), true).status);
        PaymentProviderSimulator.Decision large = PaymentProviderSimulator.decide(new BigDecimal("500.01"), true);
        assertEquals("declined", large.status);
        assertEquals("51", large.errorCode);
    }

    @Test
    public void withoutProviderEverythingStaysPending() {
        PaymentProviderSimulator.Decision d = PaymentProviderSimulator.decide(new BigDecimal("10"), false);
        assertEquals("pending", d.status);
        assertNull(d.errorCode);
        assertTrue(PaymentProviderSimulator.decide(null, true).status.equals("pending"));
    }
}
