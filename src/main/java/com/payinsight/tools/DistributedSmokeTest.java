package com.payinsight.tools;

import com.payinsight.agent.TransactionGenerator;
import com.payinsight.model.Customer;
import com.payinsight.model.ErrorCode;
import com.payinsight.model.Merchant;
import com.payinsight.model.Terminal;
import com.payinsight.model.Transaction;
import com.payinsight.service.soap.IPaymentService;
import com.payinsight.service.soap.PaymentFault;
import com.payinsight.service.soap.SoapNamespaces;

import jakarta.xml.ws.BindingProvider;
import jakarta.xml.ws.Service;

import javax.xml.namespace.QName;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * End-to-end test of a RUNNING PayInsight deployment. Run it from a computer that is NOT the server, and the test
 * proves that machines really talk to each other: REST over the network, SOAP over the network, authentication,
 * authorization, many agents writing at once, and the same data seen through both protocols.
 *
 * Usage (see docs/PROTOCOLE-TESTS-REPARTIS.md):
 *   DistributedSmokeTest --rest https://192.168.1.20:8443/PayInsight/api
 *                        --wsdl https://192.168.1.21:8086/PayInsight/PaymentService?wsdl
 *                        [--threads 8] [--per-thread 5] [--truststore FILE --truststore-password PW]
 * Credentials come from environment variables (never from arguments):
 *   PAYINSIGHT_ADMIN_USER / PAYINSIGHT_ADMIN_PASSWORD      an ADMIN account
 *   PAYINSIGHT_AGENT_USER / PAYINSIGHT_AGENT_PASSWORD      an AGENT account
 *   PAYINSIGHT_CUSTOMER_USER / PAYINSIGHT_CUSTOMER_PASSWORD  a CUSTOMER account
 * The test creates transactions and deletes them again at the end. Exit code 0 = everything passed.
 */
public class DistributedSmokeTest {

    private static int passed = 0;
    private static int failed = 0;

    private static HttpClient http;
    private static String rest;

    private static final class Reply {
        final int status;
        final String body;

        Reply(int status, String body) {
            this.status = status;
            this.body = body;
        }
    }

    public static void main(String[] args) throws Exception {

        rest = null;
        String wsdl = null;
        int threads = 8;
        int perThread = 5;
        String truststore = null;
        String truststorePassword = null;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--rest": rest = stripSlash(args[++i]); break;
                case "--wsdl": wsdl = args[++i]; break;
                case "--threads": threads = Integer.parseInt(args[++i]); break;
                case "--per-thread": perThread = Integer.parseInt(args[++i]); break;
                case "--truststore": truststore = args[++i]; break;
                case "--truststore-password": truststorePassword = args[++i]; break;
                default:
                    System.out.println("Unknown option " + args[i]);
                    return;
            }
        }
        String adminUser = env("PAYINSIGHT_ADMIN_USER"), adminPassword = env("PAYINSIGHT_ADMIN_PASSWORD");
        String agentUser = env("PAYINSIGHT_AGENT_USER"), agentPassword = env("PAYINSIGHT_AGENT_PASSWORD");
        String customerUser = env("PAYINSIGHT_CUSTOMER_USER"), customerPassword = env("PAYINSIGHT_CUSTOMER_PASSWORD");
        if (rest == null || wsdl == null || adminUser == null || adminPassword == null || agentUser == null || agentPassword == null
                || customerUser == null || customerPassword == null) {
            System.out.println("Missing --rest / --wsdl or one of the PAYINSIGHT_*_USER / PAYINSIGHT_*_PASSWORD variables. See the class comment.");
            return;
        }
        if (truststore != null) {
            System.setProperty("javax.net.ssl.trustStore", truststore);
            if (truststorePassword != null) {
                System.setProperty("javax.net.ssl.trustStorePassword", truststorePassword);
            }
        }
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

        // ---------------------------------------------------------------- where are we running?
        section("0. Topology");
        String restHost = URI.create(rest).getHost();
        String soapHost = URI.create(wsdl).getHost();
        System.out.println("   test machine : " + InetAddress.getLocalHost().getHostName() + " " + localAddresses());
        System.out.println("   REST node    : " + restHost + (isLocal(restHost) ? "   <-- THIS machine" : ""));
        System.out.println("   SOAP node    : " + soapHost + (isLocal(soapHost) ? "   <-- THIS machine" : ""));
        if (isLocal(restHost) || isLocal(soapHost)) {
            System.out.println("   NOTE: a node runs on this machine, so this run does NOT prove communication between separate computers.");
        }
        check("REST uses HTTPS", rest.startsWith("https://"), "plain HTTP: credentials and payments are readable on the network");
        check("SOAP uses HTTPS", wsdl.startsWith("https://"), "plain HTTP: credentials and payments are readable on the network");

        // ---------------------------------------------------------------- REST security
        section("1. REST: authentication and authorization");
        Reply r = rest("GET", "/error-codes", null, null);
        check("no token -> 401", r.status == 401, "status " + r.status);
        r = rest("POST", "/auth/login", null, "{\"username\":\"nobody-smoke-test\",\"password\":\"wrong-password-123\"}");
        check("unknown user -> 401", r.status == 401, "status " + r.status);
        r = rest("GET", "/transactions", "not.a.valid-token", null);
        check("forged token -> 401", r.status == 401, "status " + r.status);

        r = rest("POST", "/auth/login", null, json("username", adminUser, "password", adminPassword));
        check("admin login -> 200 with a token", r.status == 200 && jsonField(r.body, "token") != null, "status " + r.status);
        String adminToken = jsonField(r.body, "token");
        check("admin role is ADMIN", "ADMIN".equals(jsonField(r.body, "role")), r.body);
        if (adminToken == null) {
            finish();
            return;
        }
        r = rest("GET", "/stats/channels", adminToken, null);
        check("admin reads /stats/channels -> 200", r.status == 200 && r.body.contains("\"channel\""), "status " + r.status);
        r = rest("GET", "/transactions", adminToken, null);
        check("admin lists transactions -> 200", r.status == 200, "status " + r.status);
        int restCountBefore = ids(r.body).size();

        // ---------------------------------------------------------------- SOAP security
        section("2. SOAP: authentication");
        IPaymentService anonymous = port(wsdl, null, null);
        check("SOAP without credentials -> UNAUTHORIZED fault", faultCode(() -> anonymous.getTransactionCount()).equals("UNAUTHORIZED"), "");
        IPaymentService wrong = port(wsdl, "nobody-smoke-test", "wrong-password-123");
        check("SOAP with unknown user -> UNAUTHORIZED fault", faultCode(() -> wrong.getTransactionCount()).equals("UNAUTHORIZED"), "");
        IPaymentService asCustomer = port(wsdl, customerUser, customerPassword);
        check("SOAP with a CUSTOMER account -> FORBIDDEN fault", faultCode(() -> asCustomer.getTransactionCount()).equals("FORBIDDEN"), "");

        IPaymentService agent = port(wsdl, agentUser, agentPassword);
        long t0 = System.nanoTime();
        int soapCountBefore = agent.getTransactionCount();
        check("SOAP with the agent account works (" + ms(t0) + " ms)", soapCountBefore >= 0, "");
        check("SOAP and REST see the same database (" + soapCountBefore + " transactions)", soapCountBefore == restCountBefore,
                "SOAP " + soapCountBefore + " vs REST " + restCountBefore + " - another client may be writing right now");

        section("3. SOAP: validation faults");
        Transaction invalid = new Transaction();
        invalid.setCustomerId("C001");
        invalid.setMerchantId("M001");
        invalid.setChannel("ATM"); // ATM without terminal and not a withdrawal
        invalid.setPaymentMethod("BANK_CARD");
        invalid.setTransactionType("PURCHASE");
        invalid.setAmount(new java.math.BigDecimal("10.00"));
        invalid.setCurrency("TND");
        invalid.setDate(java.time.LocalDate.now().toString());
        invalid.setStatus("approved");
        check("invalid transaction -> VALIDATION_FAILED fault", faultCode(() -> agent.registerTransaction(invalid)).equals("VALIDATION_FAILED"), "");
        check("unknown transaction -> NOT_FOUND fault", faultCode(() -> agent.getTransaction("TX999999")).equals("NOT_FOUND"), "");

        // ---------------------------------------------------------------- concurrent agents
        section("4. Several agents writing at the same time over the network");
        List<Customer> customers = agent.getCustomers();
        List<Merchant> merchants = agent.getMerchants();
        List<Terminal> terminals = agent.getTerminals();
        List<ErrorCode> errorCodes = agent.getErrorCodes();
        final String user = agentUser, pass = agentPassword, wsdlUrl = wsdl;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<List<Transaction>>> futures = new ArrayList<>();
        long start = System.nanoTime();
        for (int t = 0; t < threads; t++) {
            final int seed = 1000 + t;
            final int count = perThread;
            futures.add(pool.submit((Callable<List<Transaction>>) () -> {
                IPaymentService own = port(wsdlUrl, user, pass); // one proxy per thread = one independent agent
                TransactionGenerator generator = new TransactionGenerator(new Random(seed), customers, merchants, terminals, errorCodes);
                String[] channels = {"ONLINE", "MOBILE", "ATM", "POS"};
                List<Transaction> saved = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    String channel = channels[i % channels.length];
                    if (generator.canGenerate(channel)) {
                        saved.add(own.registerTransaction(generator.generate(channel)));
                    }
                }
                return saved;
            }));
        }
        List<Transaction> created = new ArrayList<>();
        String problem = null;
        for (Future<List<Transaction>> f : futures) {
            try {
                created.addAll(f.get());
            } catch (Exception e) {
                problem = String.valueOf(e.getCause() != null ? e.getCause() : e);
            }
        }
        pool.shutdown();
        long elapsed = Math.max(1, (System.nanoTime() - start) / 1_000_000);
        Set<String> uniqueIds = new HashSet<>();
        created.forEach(t -> uniqueIds.add(t.getId()));
        check(threads + " agents x " + perThread + " transactions, no failure", problem == null && created.size() == threads * perThread, String.valueOf(problem));
        check("every server-assigned ID is unique (" + uniqueIds.size() + "/" + created.size() + ")", uniqueIds.size() == created.size(), "duplicate IDs");
        System.out.println("   " + created.size() + " transactions in " + elapsed + " ms (" + (created.size() * 1000L / elapsed) + " per second)");

        int soapCountAfter = agent.getTransactionCount();
        check("SOAP count grew by exactly " + created.size(), soapCountAfter == soapCountBefore + created.size(),
                "before " + soapCountBefore + ", after " + soapCountAfter + " (another client writing?)");

        section("5. Same data through the other protocol (written by SOAP, read by REST)");
        int mismatches = 0;
        for (Transaction t : created) {
            r = rest("GET", "/transactions/" + t.getId(), adminToken, null);
            boolean same = r.status == 200 && r.body.contains("\"channel\":\"" + t.getChannel() + "\"")
                    && r.body.contains("\"customerId\":\"" + t.getCustomerId() + "\"");
            if (!same) {
                mismatches++;
            }
        }
        check("all " + created.size() + " transactions are readable through REST with identical content", mismatches == 0, mismatches + " differ");

        // ---------------------------------------------------------------- mobile customer
        section("6. Mobile customer: can only act on his own data");
        r = rest("POST", "/auth/login", null, json("username", customerUser, "password", customerPassword));
        check("customer login -> 200", r.status == 200, "status " + r.status);
        String customerToken = jsonField(r.body, "token");
        String customerId = jsonField(r.body, "customerId");
        check("customer role is CUSTOMER with a customer id", "CUSTOMER".equals(jsonField(r.body, "role")) && customerId != null, r.body);
        List<String> mobileIds = new ArrayList<>();
        if (customerToken != null) {
            String merchantId = merchants.get(0).getId();
            r = rest("POST", "/me/payments", customerToken, "{\"merchantId\":\"" + merchantId + "\",\"amount\":\"12.50\"}");
            check("payment from the mobile app -> 201", r.status == 201, "status " + r.status + " " + r.body);
            check("recorded as MOBILE / DIGITAL_WALLET / own customer id",
                    r.body.contains("\"channel\":\"MOBILE\"") && r.body.contains("\"paymentMethod\":\"DIGITAL_WALLET\"")
                            && r.body.contains("\"customerId\":\"" + customerId + "\""), r.body);
            String mobileId = jsonField(r.body, "id");
            check("the server assigned the ID", mobileId != null && mobileId.matches("TX[0-9]{3,}"), String.valueOf(mobileId));
            if (mobileId != null) {
                mobileIds.add(mobileId);
            }

            r = rest("POST", "/me/payments", customerToken, "{\"merchantId\":\"" + merchantId + "\",\"amount\":\"900\",\"status\":\"approved\"}");
            boolean selfApproved = r.status == 201 && r.body.contains("\"status\":\"approved\"");
            check("customer cannot choose the outcome of his payment", !selfApproved, r.body);
            if (r.status == 201 && jsonField(r.body, "id") != null) {
                mobileIds.add(jsonField(r.body, "id"));
            }

            r = rest("GET", "/me/transactions", customerToken, null);
            check("customer reads his history -> 200", r.status == 200, "status " + r.status);
            Set<String> owners = new HashSet<>();
            Matcher m = Pattern.compile("\"customerId\"\\s*:\\s*\"([^\"]+)\"").matcher(r.body);
            while (m.find()) {
                owners.add(m.group(1));
            }
            check("history contains ONLY his own transactions", owners.size() == 1 && owners.contains(customerId), "owners seen: " + owners);
            check("his new payment appears in his history", mobileId != null && r.body.contains("\"id\":\"" + mobileId + "\""), "");

            check("customer cannot list all transactions -> 403", rest("GET", "/transactions", customerToken, null).status == 403, "");
            check("customer cannot read the statistics -> 403", rest("GET", "/stats/channels", customerToken, null).status == 403, "");
            check("customer cannot create a transaction directly -> 403",
                    rest("POST", "/transactions", customerToken, "{\"customerId\":\"" + customerId + "\"}").status == 403, "");
            check("customer cannot read the customer list -> 403", rest("GET", "/customers", customerToken, null).status == 403, "");
            check("admin cannot use the customer endpoint -> 403", rest("GET", "/me/transactions", adminToken, null).status == 403, "");
        }

        // ---------------------------------------------------------------- cleanup
        section("7. Cleanup");
        int deleted = 0;
        List<String> toDelete = new ArrayList<>(mobileIds);
        created.forEach(t -> toDelete.add(t.getId()));
        for (String id : toDelete) {
            if (rest("DELETE", "/transactions/" + id, adminToken, null).status == 204) {
                deleted++;
            }
        }
        check("all " + toDelete.size() + " test transactions deleted", deleted == toDelete.size(), deleted + " deleted");
        finish();
    }

    // ===================================================================== helpers

    private static Reply rest(String method, String path, String token, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(rest + path)).timeout(Duration.ofSeconds(20)).header("Accept", "application/json");
        if (token != null) {
            b.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> response = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
        return new Reply(response.statusCode(), response.body());
    }

    private static IPaymentService port(String wsdl, String user, String password) throws Exception {
        Service service = Service.create(URI.create(wsdl).toURL(), new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.SERVICE_NAME));
        IPaymentService port = service.getPort(new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.PORT_NAME), IPaymentService.class);
        BindingProvider binding = (BindingProvider) port;
        binding.getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, wsdl.endsWith("?wsdl") ? wsdl.substring(0, wsdl.length() - 5) : wsdl);
        if (user != null) {
            binding.getRequestContext().put(BindingProvider.USERNAME_PROPERTY, user);
            binding.getRequestContext().put(BindingProvider.PASSWORD_PROPERTY, password);
        }
        return port;
    }

    private interface SoapCall {
        void run() throws PaymentFault;
    }

    /** Returns the code of the SOAP Fault raised by the call, or "none" when it succeeded. */
    private static String faultCode(SoapCall call) {
        try {
            call.run();
            return "none";
        } catch (PaymentFault fault) {
            return fault.getFaultInfo().getCode();
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }

    private static String json(String k1, String v1, String k2, String v2) {
        return "{\"" + k1 + "\":\"" + escape(v1) + "\",\"" + k2 + "\":\"" + escape(v2) + "\"}";
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String jsonField(String body, String field) {
        Matcher m = Pattern.compile("\"" + field + "\"\\s*:\\s*\"([^\"]*)\"").matcher(body == null ? "" : body);
        return m.find() ? m.group(1) : null;
    }

    private static List<String> ids(String body) {
        List<String> result = new ArrayList<>();
        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"(TX[0-9]+)\"").matcher(body == null ? "" : body);
        while (m.find()) {
            result.add(m.group(1));
        }
        return result;
    }

    private static String env(String name) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? null : value;
    }

    private static String stripSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static long ms(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }

    private static boolean isLocal(String host) {
        try {
            InetAddress address = InetAddress.getByName(host);
            return address.isLoopbackAddress() || address.isAnyLocalAddress() || NetworkInterface.getByInetAddress(address) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static List<String> localAddresses() throws Exception {
        List<String> result = new ArrayList<>();
        for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (nic.isUp() && !nic.isLoopback()) {
                for (InetAddress a : Collections.list(nic.getInetAddresses())) {
                    if (a instanceof java.net.Inet4Address) {
                        result.add(a.getHostAddress());
                    }
                }
            }
        }
        return result;
    }

    private static void section(String title) {
        System.out.println("\n== " + title);
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.println("   PASS  " + name);
        } else {
            failed++;
            System.out.println("   FAIL  " + name + (detail == null || detail.isEmpty() ? "" : "   -> " + detail));
        }
    }

    private static void finish() {
        System.out.println("\n==== " + passed + " passed, " + failed + " failed ====");
        System.exit(failed == 0 ? 0 : 1);
    }
}
