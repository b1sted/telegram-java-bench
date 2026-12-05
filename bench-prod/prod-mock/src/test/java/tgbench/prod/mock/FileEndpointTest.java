package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/** Integration tests for getFile, streaming downloads and multipart sendDocument. */
class FileEndpointTest {

    @TempDir Path temp;

    @Test
    void getFileAndStreamingDownloadReturnConfiguredSize() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("corpus"), 1);
        HttpClient client = TestSupport.client(false, null);
        long size = 64 * 1024 + 123;

        try (MockServer.Running server =
                MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w4", 0, "polling", "", "", 64, size, 0, 0, 0, 1));

            HttpResponse<String> file =
                    TestSupport.get(
                            client,
                            "http://127.0.0.1:"
                                    + server.port()
                                    + "/bot"
                                    + TestSupport.TOKEN
                                    + "/getFile");
            assertEquals(200, file.statusCode());
            assertTrue(file.body().contains("\"file_size\":" + size));
            assertTrue(file.body().contains("\"file_path\":\"documents/bench-" + size + ".bin\""));

            HttpRequest download =
                    HttpRequest.newBuilder(
                                    URI.create(
                                            "http://127.0.0.1:"
                                                    + server.port()
                                                    + "/file/bot"
                                                    + TestSupport.TOKEN
                                                    + "/documents/bench-"
                                                    + size
                                                    + ".bin"))
                            .GET()
                            .build();
            HttpResponse<byte[]> bytes =
                    client.send(download, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, bytes.statusCode());
            assertEquals(size, bytes.body().length);
        }
    }

    @Test
    void multipartSendDocumentExtractsFieldsAndFileSize() throws Exception {
        Path corpus = TestSupport.writeCorpus(temp.resolve("doc-corpus"), 1);
        HttpClient client = TestSupport.client(false, null);
        byte[] fileBytes = new byte[1_048_576 + 7];
        String boundary = "----prod-mock-boundary";
        byte[] body = multipartBody(boundary, fileBytes);

        try (MockServer.Running server =
                MockServer.start(TestSupport.config(corpus, false, null, null, "h1"))) {
            RunState state = server.state();
            state.applyScenario(
                    TestSupport.scenario(
                            "w4", 1, "polling", "", "", 64, 0, 0, 0, 0, 1));

            HttpResponse<String> response =
                    TestSupport.post(
                            client,
                            "http://127.0.0.1:"
                                    + server.port()
                                    + "/bot"
                                    + TestSupport.TOKEN
                                    + "/sendDocument",
                            "multipart/form-data; boundary=" + boundary,
                            body);
            assertEquals(200, response.statusCode());
            assertTrue(response.body().contains("\"file_size\":" + fileBytes.length));
            assertTrue(response.body().contains("\"caption\":\"u1000000: upload\""));
            assertTrue(state.statsJson(state.isCompleted()).contains("\"unique_replied\":1"));
        }
    }

    private static byte[] multipartBody(String boundary, byte[] fileBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream(fileBytes.length + 512);
        String head =
                "--"
                        + boundary
                        + "\r\nContent-Disposition: form-data; name=\"chat_id\"\r\n\r\n1\r\n"
                        + "--"
                        + boundary
                        + "\r\nContent-Disposition: form-data; name=\"caption\"\r\n\r\n"
                        + "u1000000: upload\r\n"
                        + "--"
                        + boundary
                        + "\r\nContent-Disposition: form-data; name=\"document\"; "
                        + "filename=\"bench.bin\"\r\nContent-Type: application/octet-stream\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.UTF_8));
        out.write(fileBytes);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }
}
