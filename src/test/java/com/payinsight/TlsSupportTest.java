package com.payinsight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.payinsight.security.TlsSupport;
import com.sun.net.httpserver.HttpsServer;

import org.junit.Assume;
import org.junit.Test;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;

/**
 * A real TLS handshake over a loopback socket: the server uses a self-signed certificate made with keytool.
 * It proves the HTTPS code path works and that a client WITHOUT the certificate is refused.
 */
public class TlsSupportTest {

    private static final char[] PASSWORD = "changeit-test".toCharArray();

    private Path createKeystore() throws Exception {
        Path keytool = Path.of(System.getProperty("java.home"), "bin", "keytool");
        Assume.assumeTrue("keytool not found", Files.exists(keytool));
        Path dir = Files.createTempDirectory("payinsight-tls");
        Path store = dir.resolve("test.p12");
        Process p = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", "payinsight", "-keyalg", "RSA", "-keysize", "2048",
                "-validity", "2", "-storetype", "PKCS12", "-keystore", store.toString(), "-storepass", new String(PASSWORD),
                "-dname", "CN=PayInsight test", "-ext", "SAN=dns:localhost,ip:127.0.0.1")
                .redirectErrorStream(true).start();
        p.getInputStream().readAllBytes();
        assertEquals("keytool failed", 0, p.waitFor());
        store.toFile().deleteOnExit();
        dir.toFile().deleteOnExit();
        return store;
    }

    private HttpsServer start(Path store) throws Exception {
        SSLContext context = TlsSupport.serverContext(store, PASSWORD);
        HttpsServer server = TlsSupport.createHttpsServer(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), context);
        server.createContext("/hello", exchange -> {
            byte[] body = "secure hello".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return server;
    }

    @Test
    public void clientThatTrustsTheCertificateCanTalkOverTls() throws Exception {
        Path store = createKeystore();
        HttpsServer server = start(store);
        try {
            KeyStore trust = KeyStore.getInstance("PKCS12");
            try (InputStream in = Files.newInputStream(store)) {
                trust.load(in, PASSWORD);
            }
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(trust);
            SSLContext clientContext = SSLContext.getInstance("TLS");
            clientContext.init(null, tmf.getTrustManagers(), null);

            HttpClient client = HttpClient.newBuilder().sslContext(clientContext).build();
            HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(URI.create("https://127.0.0.1:" + server.getAddress().getPort() + "/hello")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertEquals("secure hello", response.body());
            assertTrue("TLS 1.2 or 1.3 expected", response.sslSession().get().getProtocol().startsWith("TLSv1."));
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void clientThatDoesNotTrustTheCertificateIsRefused() throws Exception {
        Path store = createKeystore();
        HttpsServer server = start(store);
        try {
            HttpClient client = HttpClient.newHttpClient(); // default trust store: does not know our self-signed certificate
            client.send(HttpRequest.newBuilder(URI.create("https://127.0.0.1:" + server.getAddress().getPort() + "/hello")).build(),
                    HttpResponse.BodyHandlers.ofString());
            fail("an untrusted certificate must be refused");
        } catch (SSLException expected) {
            // ok: the handshake failed, nothing was sent
        } finally {
            server.stop(0);
        }
    }

    @Test
    public void plainHttpToAnHttpsPortGetsNoData() throws Exception {
        Path store = createKeystore();
        HttpsServer server = start(store);
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(3)).build();
            try {
                HttpResponse<String> response = client.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/hello"))
                                .timeout(java.time.Duration.ofSeconds(3)).build(), HttpResponse.BodyHandlers.ofString());
                assertTrue("plain HTTP must not get the secure content", !"secure hello".equals(response.body()));
            } catch (java.io.IOException expected) {
                // connection closed or reset: also fine
            }
        } finally {
            server.stop(0);
        }
    }
}
