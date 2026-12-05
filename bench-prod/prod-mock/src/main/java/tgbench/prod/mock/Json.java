package tgbench.prod.mock;

import java.util.Locale;

/**
 * Tiny JSON output helper. The mock deliberately avoids a JSON library in the hot path; only
 * request parsing and small response bodies need it.
 */
public final class Json {

    private Json() {}

    public static void key(StringBuilder sb, String key) {
        sb.append('"');
        escape(sb, key);
        sb.append("\":");
    }

    public static void string(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("null");
            return;
        }

        sb.append('"');
        escape(sb, value);
        sb.append('"');
    }

    public static String quote(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 8);
        string(sb, value);
        return sb.toString();
    }

    public static void number(StringBuilder sb, double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            sb.append('0');
        } else {
            sb.append(String.format(Locale.ROOT, "%.6f", value));
        }
    }

    private static void escape(StringBuilder sb, String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
    }
}
