package tgbench.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Ordering checks for replies within one chat. */
class RunStateOrderTest {

    @TempDir Path temp;

    @Test
    void countsOutOfOrderRepliesWithinOneChat() throws Exception {
        RunState state = newState();
        long chatId = 42L;

        state.recordReply(0, chatId);
        state.recordReply(2, chatId);
        state.recordReply(1, chatId);

        assertEquals(1, state.outOfOrderReplies());
        assertTrue(state.statsJson(true).contains("\"out_of_order_replies\":1"));
    }

    @Test
    void ignoresOrderBetweenDifferentChats() throws Exception {
        RunState state = newState();

        state.recordReply(0, 1L);
        state.recordReply(2, 2L);
        state.recordReply(1, 3L);

        assertEquals(0, state.outOfOrderReplies());
        assertTrue(state.statsJson(true).contains("\"out_of_order_replies\":0"));
    }

    private RunState newState() throws Exception {
        Path file = temp.resolve("corpus.jsonl");
        Files.writeString(
                file,
                "{\"update_id\":1000000}\n"
                        + "{\"update_id\":1000001}\n"
                        + "{\"update_id\":1000002}\n",
                StandardCharsets.UTF_8);
        Corpus corpus = Corpus.load(file);
        MockConfig config = new MockConfig(0, file, 1, 0, "127.0.0.1");
        RunState state = new RunState(corpus, config);
        state.applyScenario(new Scenario("s1", 3, 0, 0.0, 3, 1, 0));
        return state;
    }
}
