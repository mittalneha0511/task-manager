package api;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Small JSON codec for the API and provider response. */
public final class SimpleJson {
    private SimpleJson() {}

    public static Object parse(String input) {
        Reader reader = new Reader(input);
        Object value = reader.value(0);
        reader.space();
        if (reader.index != input.length()) throw reader.invalid();
        return value;
    }

    public static String stringify(Object value) {
        if (value == null) return "null";
        if (value instanceof String string) return quote(string);
        if (value instanceof Boolean || value instanceof Number) return value.toString();
        if (value instanceof Map<?, ?> map) {
            StringJoiner parts = new StringJoiner(",", "{", "}");
            map.forEach((key, item) -> parts.add(quote((String) key) + ":" + stringify(item)));
            return parts.toString();
        }
        if (value instanceof Iterable<?> iterable) {
            StringJoiner parts = new StringJoiner(",", "[", "]");
            iterable.forEach(item -> parts.add(stringify(item)));
            return parts.toString();
        }
        throw new IllegalArgumentException("Unsupported JSON value");
    }

    private static String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char ch : value.toCharArray()) {
            switch (ch) {
                case '"' -> result.append("\\\"");
                case '\\' -> result.append("\\\\");
                default -> {
                    if (ch < 32 || Character.isSurrogate(ch)) result.append(String.format("\\u%04x", (int) ch));
                    else result.append(ch);
                }
            }
        }
        return result.append('"').toString();
    }

    private static final class Reader {
        private final String input;
        private int index;

        Reader(String input) { this.input = input; }

        private IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid JSON"); }

        private void space() {
            while (index < input.length() && " \r\n\t".indexOf(input.charAt(index)) >= 0) index++;
        }

        private boolean take(char ch) {
            space();
            if (index == input.length() || input.charAt(index) != ch) return false;
            index++;
            return true;
        }

        private void expect(char ch) {
            if (!take(ch)) throw invalid();
        }

        private Object value(int depth) {
            space();
            if (index == input.length() || depth > 64) throw invalid();
            return switch (input.charAt(index)) {
                case '{' -> object(depth);
                case '[' -> array(depth);
                case '"' -> string();
                case 't' -> literal("true", true);
                case 'f' -> literal("false", false);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        private Object literal(String token, Object value) {
            if (!input.startsWith(token, index)) throw invalid();
            index += token.length();
            return value;
        }

        private BigDecimal number() {
            var matcher = java.util.regex.Pattern.compile("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")
                    .matcher(input).region(index, input.length());
            if (!matcher.lookingAt()) throw invalid();
            index = matcher.end();
            return new BigDecimal(matcher.group());
        }

        private Map<String, Object> object(int depth) {
            expect('{');
            Map<String, Object> result = new LinkedHashMap<>();
            if (take('}')) return result;
            do {
                expect('"');
                index--;
                String key = string();
                expect(':');
                if (result.containsKey(key)) throw invalid();
                result.put(key, value(depth + 1));
            } while (take(','));
            expect('}');
            return result;
        }

        private List<Object> array(int depth) {
            expect('[');
            List<Object> result = new ArrayList<>();
            if (take(']')) return result;
            do {
                result.add(value(depth + 1));
            } while (take(','));
            expect(']');
            return result;
        }

        private String string() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (index < input.length()) {
                char ch = input.charAt(index++);
                if (ch == '"') return result.toString();
                if (ch < 32) throw invalid();
                if (ch != '\\') {
                    result.append(ch);
                    continue;
                }
                if (index == input.length()) throw invalid();
                char escaped = input.charAt(index++);
                result.append(switch (escaped) {
                    case '"', '/', '\\' -> escaped;
                    case 'b' -> '\b';
                    case 'f' -> '\f';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    case 'u' -> unicode();
                    default -> throw invalid();
                });
            }
            throw invalid();
        }

        private char unicode() {
            if (index + 4 > input.length()) throw invalid();
            String hex = input.substring(index, index + 4);
            if (!hex.matches("[0-9a-fA-F]{4}")) throw invalid();
            index += 4;
            return (char) Integer.parseInt(hex, 16);
        }
    }
}
