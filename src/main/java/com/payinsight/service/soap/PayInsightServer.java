package com.payinsight.service.soap;

import com.payinsight.config.AppSettings;
import com.payinsight.security.TlsSupport;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpServer;

import jakarta.xml.ws.Endpoint;

import javax.net.ssl.SSLContext;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;


public class PayInsightServer {

    private static final String PATH = "/PayInsight/PaymentService";

    public static void main(String[] args) throws Exception {

        String host = args.length > 0 ? args[0] : AppSettings.get("soap.host", "0.0.0.0");
        int port = args.length > 1 ? Integer.parseInt(args[1]) : AppSettings.getInt("soap.port", 8086);
        String keystore = AppSettings.get("tls.keystore", null);
        String keystorePassword = AppSettings.get("tls.password", null);

        HttpServer server;
        String scheme;
        InetSocketAddress address = new InetSocketAddress(host, port);
        if (keystore != null) {
            if (keystorePassword == null) {
                throw new IllegalStateException("tls.keystore is set but tls.password is missing.");
            }
            SSLContext ssl = TlsSupport.serverContext(Path.of(keystore), keystorePassword.toCharArray());
            server = TlsSupport.createHttpsServer(address, ssl);
            scheme = "https";
        } else {
            server = HttpServer.create(address, 0);
            scheme = "http";
        }
        server.setExecutor(Executors.newFixedThreadPool(16)); // several agents can be served at the same time

        HttpContext context = server.createContext(PATH);
        Endpoint.create(new PaymentService()).publish(context);
        server.start();

        System.out.println("==================================");
        System.out.println("PayInsight SOAP service is running (" + scheme.toUpperCase() + ")");
        if (host.equals("0.0.0.0")) {
            System.out.println("WSDL (this machine)  : " + scheme + "://localhost:" + port + PATH + "?wsdl");
            for (String ip : localAddresses()) {
                System.out.println("WSDL (other machines): " + scheme + "://" + ip + ":" + port + PATH + "?wsdl");
            }
        } else {
            System.out.println("WSDL : " + scheme + "://" + host + ":" + port + PATH + "?wsdl");
        }
        if (scheme.equals("http")) {
            System.out.println("WARNING: plain HTTP. Credentials and payment data are NOT encrypted. Use it on this machine only,");
            System.out.println("         or enable HTTPS (see docs/SECURITE-ET-HTTPS.md).");
        }
        System.out.println("Every call requires the HTTP Basic credentials of an AGENT or ADMIN account.");
        System.out.println("==================================");
    }

    private static List<String> localAddresses() throws Exception {
        List<String> result = new ArrayList<>();
        for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!nic.isUp() || nic.isLoopback()) {
                continue;
            }
            for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                if (address instanceof java.net.Inet4Address) {
                    result.add(address.getHostAddress());
                }
            }
        }
        return result;
    }
}
