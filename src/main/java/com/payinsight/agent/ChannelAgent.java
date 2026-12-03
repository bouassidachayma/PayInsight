package com.payinsight.agent;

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
import jakarta.xml.ws.WebServiceException;

import javax.xml.namespace.QName;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A remote node of the distributed application. It plays the role of a payment channel (an ATM, a POS terminal,
 * an e-commerce site or a mobile wallet) and reports the transactions it sees to the PayInsight server.
 *
 * The agent depends only on the SOAP contract (the WSDL): it needs no database and no access to the server code.
 *
 * Usage:
 *   ChannelAgent --wsdl http://192.168.1.20:8086/PayInsight/PaymentService?wsdl --channel POS --count 50 --delay 500
 *
 * Options:  --wsdl URL   (default: local server)        --channel ATM|POS|ONLINE|MOBILE|ALL (default ALL)
 *           --count N    (default 20, 0 = run forever)  --delay MILLISECONDS (default 1000)
 *           --name TEXT  (label printed in the log)     --seed N (repeatable simulation)
 *           --user NAME  --password SECRET   credentials of an AGENT account. Prefer the environment variables
 *                        PAYINSIGHT_AGENT_USER / PAYINSIGHT_AGENT_PASSWORD: a password given on the command line is
 *                        visible to other users of the machine (process list) and stays in the shell history.
 *           --truststore FILE --truststore-password SECRET   needed to trust a self-signed HTTPS certificate
 */
public class ChannelAgent {

    private static final String[] ALL_CHANNELS = {"ONLINE", "MOBILE", "ATM", "POS"};
    private static final int MAX_CONSECUTIVE_FAILURES = 5;

    public static void main(String[] args) throws Exception {

        String wsdl = SoapNamespaces.ADDRESS + "?wsdl";
        String channel = "ALL";
        int count = 20;
        long delay = 1000;
        String name = hostName();
        Long seed = null;
        String user = System.getenv("PAYINSIGHT_AGENT_USER");
        String password = System.getenv("PAYINSIGHT_AGENT_PASSWORD");
        String truststore = null;
        String truststorePassword = null;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--wsdl":    wsdl = args[++i]; break;
                case "--channel": channel = args[++i].toUpperCase(); break;
                case "--count":   count = Integer.parseInt(args[++i]); break;
                case "--delay":   delay = Long.parseLong(args[++i]); break;
                case "--name":    name = args[++i]; break;
                case "--seed":    seed = Long.parseLong(args[++i]); break;
                case "--user":    user = args[++i]; break;
                case "--password": password = args[++i]; break;
                case "--truststore": truststore = args[++i]; break;
                case "--truststore-password": truststorePassword = args[++i]; break;
                default:
                    System.out.println("Unknown option: " + args[i]);
                    return;
            }
        }
        if (!channel.equals("ALL") && !List.of(ALL_CHANNELS).contains(channel)) {
            System.out.println("--channel must be ATM, POS, ONLINE, MOBILE or ALL");
            return;
        }

        if (user == null || password == null) {
            System.out.println("Credentials missing: set PAYINSIGHT_AGENT_USER and PAYINSIGHT_AGENT_PASSWORD (or --user / --password).");
            return;
        }
        if (truststore != null) {
            // Must be set before the first HTTPS connection (the WSDL download).
            System.setProperty("javax.net.ssl.trustStore", truststore);
            if (truststorePassword != null) {
                System.setProperty("javax.net.ssl.trustStorePassword", truststorePassword);
            }
        }
        if (wsdl.startsWith("http://")) {
            System.out.println("WARNING: plain HTTP - the agent's password and the payment data travel unencrypted.");
        }

        String label = "[" + name + "/" + channel + "]";
        System.out.println(label + " connecting to " + wsdl);

        Service service = Service.create(java.net.URI.create(wsdl).toURL(),
                new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.SERVICE_NAME));
        IPaymentService proxy = service.getPort(new QName(SoapNamespaces.NAMESPACE, SoapNamespaces.PORT_NAME), IPaymentService.class);

        // Credentials (HTTP Basic) and the real service address: the address inside a WSDL can be the server's
        // internal name, so the agent always talks to the address it was given.
        BindingProvider binding = (BindingProvider) proxy;
        binding.getRequestContext().put(BindingProvider.USERNAME_PROPERTY, user);
        binding.getRequestContext().put(BindingProvider.PASSWORD_PROPERTY, password);
        binding.getRequestContext().put(BindingProvider.ENDPOINT_ADDRESS_PROPERTY, wsdl.endsWith("?wsdl") ? wsdl.substring(0, wsdl.length() - 5) : wsdl);

        // Reference data comes from the server through the same SOAP contract.
        List<Customer> customers;
        List<Merchant> merchants;
        List<Terminal> terminals;
        List<ErrorCode> errorCodes;
        try {
            customers = proxy.getCustomers();
            merchants = proxy.getMerchants();
            terminals = proxy.getTerminals();
            errorCodes = proxy.getErrorCodes();
        } catch (PaymentFault fault) {
            System.out.println(label + " the server refused the request: " + fault.getFaultInfo().getCode() + " - " + fault.getMessage());
            return;
        } catch (WebServiceException e) {
            System.out.println(label + " cannot reach the server: " + e.getMessage());
            return;
        }
        System.out.println(label + " reference data: " + customers.size() + " customers, " + merchants.size()
                + " merchants, " + terminals.size() + " terminals");

        TransactionGenerator generator = new TransactionGenerator(
                seed == null ? new Random() : new Random(seed), customers, merchants, terminals, errorCodes);

        List<String> channels = new ArrayList<>();
        for (String c : channel.equals("ALL") ? ALL_CHANNELS : new String[]{channel}) {
            if (generator.canGenerate(c)) {
                channels.add(c);
            } else {
                System.out.println(label + " skipping " + c + ": no suitable data on the server");
            }
        }
        if (channels.isEmpty()) {
            System.out.println(label + " nothing to simulate.");
            return;
        }

        int sent = 0, refused = 0, failures = 0;
        for (int n = 1; count == 0 || n <= count; n++) {
            String current = channels.get((n - 1) % channels.size());
            Transaction t = generator.generate(current);
            try {
                Transaction saved = proxy.registerTransaction(t);
                sent++;
                failures = 0;
                System.out.printf("%s #%d  %-6s %s  %9s TND  %s%s%n", label, n, current, saved.getId(),
                        saved.getAmount(), saved.getStatus(), saved.getErrorCode() == null ? "" : " (error " + saved.getErrorCode() + ")");
            } catch (PaymentFault fault) {
                if ("UNAUTHORIZED".equals(fault.getFaultInfo().getCode()) || "FORBIDDEN".equals(fault.getFaultInfo().getCode())) {
                    System.out.println(label + " the server refused the credentials: " + fault.getMessage() + " - stopping.");
                    return;
                }
                refused++;
                System.out.println(label + " #" + n + " refused by the server: " + fault.getFaultInfo().getCode()
                        + " " + fault.getFaultInfo().getDetails());
            } catch (WebServiceException e) {
                failures++;
                System.out.println(label + " #" + n + " network problem: " + e.getMessage());
                if (failures >= MAX_CONSECUTIVE_FAILURES) {
                    System.out.println(label + " server unreachable " + failures + " times in a row, stopping.");
                    break;
                }
            }
            if (delay > 0 && (count == 0 || n < count)) {
                Thread.sleep(delay);
            }
        }
        System.out.println(label + " finished: " + sent + " recorded, " + refused + " refused.");
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "agent";
        }
    }
}
