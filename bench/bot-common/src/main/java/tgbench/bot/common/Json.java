package tgbench.bot.common;

/** Tiny JSON writer used for metrics so bot-common has no JSON dependency. */
final class Json {
    private Json() {}

    static void key(StringBuilder sb, String key) {
        sb.append('"').append(escape(key)).append("\":");
    }

    static void string(StringBuilder sb, String value) {
        if (value == null) {
            sb.append("null");
        } else {
            sb.append('"').append(escape(value)).append('"');
        }
    }

    static void strings(StringBuilder sb, Iterable<String> values) {
        sb.append('[');
        boolean first = true;

        for (String value : values) {
            if (!first) {
                sb.append(',');
            }

            first = false;
            string(sb, value);
        }

        sb.append(']');
    }

    static String escape(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 16);

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }

        return sb.toString();
    }
}
