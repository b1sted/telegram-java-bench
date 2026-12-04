package tgbench.validate;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Runs one library adapter over every line of a corpus and compares a sample against independently
 * parsed expectations.
 */
public final class CorpusValidator {

    public record Result(
            String library,
            long updates,
            long errors,
            long deserializeNanos,
            long totalNanos,
            int sample,
            int sampleErrors) {}

    private static final int MAX_REPORTED_ERRORS = 10;

    private CorpusValidator() {}

    /**
     * Streams the corpus through one adapter, times deserialization, and deep-compares the first
     * {@code sampleSize} successfully parsed updates against an independent Gson parse.
     */
    public static Result validate(
            Path corpus, int sampleSize, String library, LibraryAdapter adapter)
            throws IOException {
        long started = System.nanoTime();
        long deserializeNanos = 0;
        long updates = 0;
        long errors = 0;
        int sample = 0;
        int sampleErrors = 0;
        List<String> firstErrors = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(corpus, StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;

            while ((line = reader.readLine()) != null) {
                lineNo++;

                if (line.isEmpty()) {
                    continue;
                }

                updates++;

                // Time only the library's deserialization; expectation parsing is separate.
                Object update = null;
                long t0 = System.nanoTime();

                try {
                    update = adapter.deserialize(line);
                } catch (Throwable t) {
                    errors++;

                    if (firstErrors.size() < MAX_REPORTED_ERRORS) {
                        firstErrors.add(
                                "line "
                                        + lineNo
                                        + ": "
                                        + t.getClass().getName()
                                        + ": "
                                        + oneLine(t.getMessage()));
                    }
                } finally {
                    deserializeNanos += System.nanoTime() - t0;
                }

                // Deep-compare a bounded sample so validation stays fast on large corpora.
                if (update != null && sample < sampleSize) {
                    sample++;
                    ExpectedUpdate expected;

                    try {
                        expected = ExpectedUpdate.parse(line);
                    } catch (Throwable t) {
                        sampleErrors++;

                        if (firstErrors.size() < MAX_REPORTED_ERRORS) {
                            firstErrors.add("line " + lineNo + ": expected-parse: " + t);
                        }
                        continue;
                    }

                    String mismatch = compare(adapter, update, expected);

                    if (mismatch != null) {
                        sampleErrors++;

                        if (firstErrors.size() < MAX_REPORTED_ERRORS) {
                            firstErrors.add("line " + lineNo + ": " + mismatch);
                        }
                    }
                }
            }
        }

        long totalNanos = System.nanoTime() - started;
        Result result =
                new Result(
                        library,
                        updates,
                        errors,
                        deserializeNanos,
                        totalNanos,
                        sample,
                        sampleErrors);
        print(result, corpus, firstErrors);
        return result;
    }

    private static String compare(LibraryAdapter adapter, Object update, ExpectedUpdate expected) {
        int actualId = adapter.updateId(update);

        if (actualId != expected.updateId()) {
            return "update_id expected " + expected.updateId() + " but was " + actualId;
        }

        String mismatch = compareMessage("message", expected.message(), adapter.message(update));

        if (mismatch != null) {
            return mismatch;
        }

        mismatch =
                compareMessage(
                        "edited_message", expected.editedMessage(), adapter.editedMessage(update));

        if (mismatch != null) {
            return mismatch;
        }

        return compareCallback(expected.callback(), adapter.callbackQuery(update));
    }

    private static String compareMessage(
            String path, ExpectedUpdate.ExpectedMessage expected, MessageView actual) {
        if (expected == null) {
            return actual == null ? null : path + " unexpectedly present";
        }

        if (actual == null) {
            return path + " missing";
        }

        if (actual.textLength() != expected.textLength()) {
            return path
                    + ".text length expected "
                    + expected.textLength()
                    + " but was "
                    + actual.textLength();
        }

        if (actual.entityCount() != expected.entityCount()) {
            return path
                    + ".entities expected "
                    + expected.entityCount()
                    + " but was "
                    + actual.entityCount();
        }

        String nested =
                compareMessage(path + ".reply_to_message", expected.replyTo(), actual.replyTo());

        if (nested != null) {
            return nested;
        }

        return null;
    }

    private static String compareCallback(
            ExpectedUpdate.ExpectedCallback expected, CallbackView actual) {
        if (expected == null) {
            return actual == null ? null : "callback_query unexpectedly present";
        }

        if (actual == null) {
            return "callback_query missing";
        }

        if (!eq(expected.data(), actual.data())) {
            return "callback_query.data expected " + expected.data() + " but was " + actual.data();
        }

        if (!eq(expected.chatInstance(), actual.chatInstance())) {
            return "callback_query.chat_instance expected "
                    + expected.chatInstance()
                    + " but was "
                    + actual.chatInstance();
        }

        if (expected.fromId() != actual.fromId()) {
            return "callback_query.from.id expected "
                    + expected.fromId()
                    + " but was "
                    + actual.fromId();
        }

        if (expected.messageId() != actual.messageId()) {
            return "callback_query.message.message_id expected "
                    + expected.messageId()
                    + " but was "
                    + actual.messageId();
        }

        return compareMessage("callback_query.message", expected.message(), actual.message());
    }

    private static boolean eq(Object a, Object b) {
        return a == null ? b == null : a.equals(b);
    }

    private static void print(Result result, Path corpus, List<String> errors) {
        double deserializeMs = result.deserializeNanos() / 1_000_000.0;
        double totalMs = result.totalNanos() / 1_000_000.0;
        System.out.printf(Locale.ROOT, "%n=== corpus validation: %s ===%n", result.library());
        System.out.printf(
                Locale.ROOT,
                "corpus=%s updates=%d sample=%d%n",
                corpus.toAbsolutePath(),
                result.updates(),
                result.sample());
        System.out.printf(
                Locale.ROOT,
                "%-30s %10s %8s %16s %10s %8s %13s%n",
                "library",
                "updates",
                "errors",
                "deserialize_ms",
                "total_ms",
                "sample",
                "sample_errors");
        System.out.printf(
                Locale.ROOT,
                "%-30s %10d %8d %16.3f %10.3f %8d %13d%n",
                result.library(),
                result.updates(),
                result.errors(),
                deserializeMs,
                totalMs,
                result.sample(),
                result.sampleErrors());

        if (!errors.isEmpty()) {
            System.out.println("first errors:");

            for (String error : errors) {
                System.out.println("  " + error);
            }
        }

        System.out.printf(
                Locale.ROOT,
                "VALIDATE_ROW library=%s updates=%d errors=%d deserializeMs=%.3f "
                        + "totalMs=%.3f sample=%d sampleErrors=%d%n",
                result.library().replace(' ', '_'),
                result.updates(),
                result.errors(),
                deserializeMs,
                totalMs,
                result.sample(),
                result.sampleErrors());
    }

    private static String oneLine(String value) {
        if (value == null) {
            return "";
        }

        String s = value.replace('\r', ' ').replace('\n', ' ');
        return s.length() <= 300 ? s : s.substring(0, 300) + "...";
    }
}
