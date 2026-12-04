package tgbench.mock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Unit tests for loading a pre-serialized corpus. */
class CorpusTest {

    @TempDir Path temp;

    @Test
    void loadsSequentialCorpus() throws Exception {
        Path file = temp.resolve("corpus.jsonl");
        Files.writeString(
                file,
                "{\"update_id\":1000000,\"message\":{}}\n"
                        + "{\"update_id\":1000001,\"message\":{}}\n",
                StandardCharsets.UTF_8);
        Corpus corpus = Corpus.load(file);
        assertEquals(2, corpus.size());
        assertEquals(1_000_000, corpus.baseId());
        assertEquals(1_000_001, corpus.updateId(1));
    }

    @Test
    void rejectsNonSequentialCorpus() throws Exception {
        Path file = temp.resolve("bad.jsonl");
        Files.writeString(
                file, "{\"update_id\":1000000}\n{\"update_id\":1000002}\n", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> Corpus.load(file));
    }
}
