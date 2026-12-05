package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.net.ssl.SSLContext;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.file.Path;

/** Integration tests for TLS, ALPN and both HTTP protocol stacks. */
class TlsAlpnTest {

    @TempDir static Path temp;

    private static Path cert;
    private static Path key;

    @BeforeAll
    static void generateCertificates() throws Exception {
        Path[] files = TestSupport.generateCerts(temp.resolve("certs"));
        cert = files[0];
        key = files[1];
    }

    @Test
    void servesHttp11OverTlsWithAlpnH1() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("h1-corpus"), 1);
        MockConfig config = TestSupport.config(corpus, true, cert, key, "h1");
        SSLContext ssl = TestSupport.trustAllContext();
        HttpClient client = TestSupport.client(false, ssl);

        try (MockServer.Running server = MockServer.start(config)) {
            HttpResponse<String> response =
                    TestSupport.get(
                            client,
                            "https://localhost:" + server.port() + "/bot" + TestSupport.TOKEN + "/getMe");
            assertEquals(200, response.statusCode());
            assertTrue(response.body().contains("\"ok\":true"));

            HttpResponse<String> stats =
                    TestSupport.get(
                            client,
                            "https://localhost:" + server.port() + "/_control/stats");
            assertTrue(stats.body().contains("\"HTTP/1.1\""));
            assertTrue(stats.body().contains("\"tls_handshakes\":1"));
        }
    }

    @Test
    void servesHttp2OverTlsWithAlpnH2() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("h2-corpus"), 1);
        MockConfig config = TestSupport.config(corpus, true, cert, key, "h2");
        SSLContext ssl = TestSupport.trustAllContext();
        HttpClient client = TestSupport.client(true, ssl);

        try (MockServer.Running server = MockServer.start(config)) {
            HttpResponse<String> response =
                    TestSupport.get(
                            client,
                            "https://localhost:" + server.port() + "/bot" + TestSupport.TOKEN + "/getMe");
            assertEquals(200, response.statusCode());
            assertTrue(response.body().contains("\"ok\":true"));

            HttpResponse<String> stats =
                    TestSupport.get(
                            client,
                            "https://localhost:" + server.port() + "/_control/stats");
            assertTrue(stats.body().contains("\"HTTP/2\""));
            assertTrue(stats.body().contains("\"tls_handshakes\":1"));
        }
    }

    @Test
    void defaultsToH2WhenTlsIsEnabled() {
        MockConfig config =
                MockConfig.parse(
                        new String[] {
                            "--tls",
                            "--cert",
                            cert.toString(),
                            "--key",
                            key.toString(),
                            "--corpus",
                            cert.toString()
                        });
        assertTrue(config.tls());
        assertEquals("h2", config.alpn());
    }
}
