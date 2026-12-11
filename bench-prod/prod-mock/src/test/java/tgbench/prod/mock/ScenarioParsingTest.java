package tgbench.prod.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Unit tests for scenario parsing and w4 document injection. */
class ScenarioParsingTest {

    @TempDir Path temp;

    @Test
    void parsesExtendedScenarioFields() {
        String json =
                "{\"name\":\"w5\",\"updates\":10,\"mode\":\"webhook\","
                        + "\"webhookUrl\":\"http://127.0.0.1:9999/hook\","
                        + "\"secretToken\":\"secret\",\"webhookConcurrency\":16,"
                        + "\"webhookTargetRps\":100,\"fileSizeBytes\":2048,"
                        + "\"rateLimitGlobalPerSec\":5,\"rateLimitPerChatPerSec\":2,"
                        + "\"rateLimitBurst\":3,\"rateLimitBurstGlobal\":30,"
                        + "\"rateLimitBurstPerChat\":1,\"retryAfterSec\":7}";
        ByteBuf buffer = Unpooled.copiedBuffer(json, StandardCharsets.UTF_8);

        try {
            BodyParser.ScenarioParams params = BodyParser.parseScenario(buffer);
            assertEquals("w5", params.name());
            assertEquals("webhook", params.mode());
            assertEquals("http://127.0.0.1:9999/hook", params.webhookUrl());
            assertEquals("secret", params.secretToken());
            assertEquals(16, params.webhookConcurrency());
            assertEquals(100, params.webhookTargetRps());
            assertEquals(2048, params.fileSizeBytes());
            assertEquals(5, params.rateLimitGlobalPerSec());
            assertEquals(2, params.rateLimitPerChatPerSec());
            assertEquals(3, params.rateLimitBurst());
            assertEquals(30, params.rateLimitBurstGlobal());
            assertEquals(1, params.rateLimitBurstPerChat());
            assertEquals(7, params.retryAfterSec());
        } finally {
            buffer.release();
        }
    }

    @Test
    void injectsDocumentIntoW4LineWithoutMutatingCorpus() throws Exception {
        Path file = temp.resolve("corpus.jsonl");
        Files.writeString(
                file,
                "{\"update_id\":1000000,\"message\":{\"text\":\"u1000000: hi\"}}\n",
                StandardCharsets.UTF_8);
        Corpus corpus = Corpus.load(file);
        byte[] original = corpus.line(0);
        byte[] withDocument = corpus.lineWithDocument(0, 4096);
        String json = new String(withDocument, StandardCharsets.UTF_8);
        assertTrue(json.contains("\"document\":{"));
        assertTrue(json.contains("\"file_size\":4096"));
        assertTrue(json.endsWith("}}"));
        assertEquals(original.length, corpus.line(0).length);
    }
}
