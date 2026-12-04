package tgbench.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

/** Unit tests for the fast request-body field extraction. */
class BodyParserTest {

    @Test
    void parsesGetUpdatesJson() {
        BodyParser.Params p =
                parse("{\"offset\":1000000,\"limit\":50,\"timeout\":7}", "application/json");
        assertTrue(p.hasOffset());
        assertEquals(1_000_000, p.offset());
        assertTrue(p.hasLimit());
        assertEquals(50, p.limit());
        assertTrue(p.hasTimeout());
        assertEquals(7, p.timeout());
        assertFalse(p.hasText());
    }

    @Test
    void parsesSendMessageJsonAndKeepsRawLiteral() {
        String text = "u1000000: привет 😀 \"quoted\"\nline";
        String json = "{\"chat_id\":\"-1001\",\"text\":" + Json.quote(text) + "}";
        BodyParser.Params p = parse(json, "application/json");
        assertTrue(p.hasChatId());
        assertEquals(-1001, p.chatId());
        assertEquals(text, p.text());
        assertTrue(p.textJsonLiteral().startsWith("\"u1000000:"));
        assertTrue(p.textJsonLiteral().endsWith("\""));
    }

    @Test
    void parsesFormBody() {
        BodyParser.Params p =
                parse(
                        "chat_id=42&text=hello+world&limit=100&timeout=2",
                        "application/x-www-form-urlencoded; charset=UTF-8");
        assertTrue(p.hasChatId());
        assertEquals(42, p.chatId());
        assertEquals("hello world", p.text());
        assertEquals(100, p.limit());
        assertEquals(2, p.timeout());
        assertNull(p.textJsonLiteral());
    }

    @Test
    void parsesScenario() {
        BodyParser.ScenarioParams p =
                parseScenario(
                        "{\"name\":\"s1\",\"updates\":50000,\"sendMessageDelayMs\":3,"
                                + "\"retryAfterRatio\":0.25,\"expectedSends\":50000,"
                                + "\"holdMaxSeconds\":2,\"warmupUpdates\":5000}");
        assertEquals("s1", p.name());
        assertEquals(50_000, p.updates());
        assertEquals(3, p.sendMessageDelayMs());
        assertEquals(0.25, p.retryAfterRatio());
        assertEquals(50_000, p.expectedSends());
        assertEquals(2, p.holdMaxSeconds());
        assertEquals(5_000, p.warmupUpdates());
    }

    private static BodyParser.Params parse(String body, String contentType) {
        ByteBuf buf = Unpooled.copiedBuffer(body, StandardCharsets.UTF_8);

        try {
            return BodyParser.parse(buf, contentType);
        } finally {
            buf.release();
        }
    }

    private static BodyParser.ScenarioParams parseScenario(String body) {
        ByteBuf buf = Unpooled.copiedBuffer(body, StandardCharsets.UTF_8);

        try {
            return BodyParser.parseScenario(buf);
        } finally {
            buf.release();
        }
    }
}
