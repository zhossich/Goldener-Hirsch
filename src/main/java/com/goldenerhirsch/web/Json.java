package com.goldenerhirsch.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Браузер JSON жібереді. Бұл класс оны Java мәндеріне айналдырады және жауапты қайта жазады.
final class Json {
    private static final Pattern NUMBER = Pattern.compile("-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");
    private final String text;
    private int pos;

    private Json(String text) {
        this.text = text;
    }

    static Map<?, ?> readObject(String text) {
        Json reader = new Json(text);
        Object value = reader.value(0);
        reader.space();
        if (reader.pos != text.length() || !(value instanceof Map<?, ?> object)) {
            throw invalid();
        }
        return object;
    }

    private Object value(int depth) {
        space();
        if (depth > 40 || pos >= text.length()) {
            throw invalid();
        }
        return switch (text.charAt(pos)) {
            case '{' -> object(depth + 1);
            case '[' -> array(depth + 1);
            case '"' -> string();
            case 't' -> literal("true", true);
            case 'f' -> literal("false", false);
            case 'n' -> literal("null", null);
            default -> number();
        };
    }

    private Map<String, Object> object(int depth) {
        expect('{');
        Map<String, Object> members = new LinkedHashMap<>();
        if (!take('}')) {
            do {
                String key = string();
                if (members.containsKey(key)) {
                    throw invalid();
                }
                expect(':');
                members.put(key, value(depth));
            } while (take(','));
            expect('}');
        }
        return members;
    }

    private List<Object> array(int depth) {
        expect('[');
        List<Object> values = new ArrayList<>();
        if (!take(']')) {
            do {
                values.add(value(depth));
            } while (take(','));
            expect(']');
        }
        return values;
    }

    private String string() {
        expect('"');
        StringBuilder result = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') {
                String decoded = result.toString();
                if (decoded.codePoints().anyMatch(point -> point >= 0xD800 && point <= 0xDFFF)) {
                    throw invalid();
                }
                return decoded;
            }
            if (c < 32) {
                throw invalid();
            }
            if (c == '\\') {
                if (pos >= text.length()) {
                    throw invalid();
                }
                c = switch (text.charAt(pos++)) {
                    case '"' -> '"';
                    case '\\' -> '\\';
                    case '/' -> '/';
                    case 'b' -> '\b';
                    case 'f' -> '\f';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    case 'u' -> unicode();
                    default -> throw invalid();
                };
            }
            result.append(c);
        }
        throw invalid();
    }

    private char unicode() {
        if (pos + 4 > text.length()) {
            throw invalid();
        }
        String hex = text.substring(pos, pos + 4);
        if (!hex.matches("[0-9a-fA-F]{4}")) {
            throw invalid();
        }
        pos += 4;
        return (char) Integer.parseInt(hex, 16);
    }

    private BigDecimal number() {
        Matcher found = NUMBER.matcher(text).region(pos, text.length());
        if (!found.lookingAt()) {
            throw invalid();
        }
        pos = found.end();
        return new BigDecimal(found.group());
    }

    private Object literal(String token, Object result) {
        if (!text.startsWith(token, pos)) {
            throw invalid();
        }
        pos += token.length();
        return result;
    }

    private void space() {
        while (pos < text.length() && " \t\r\n".indexOf(text.charAt(pos)) >= 0) {
            pos++;
        }
    }

    private boolean take(char expected) {
        space();
        if (pos < text.length() && text.charAt(pos) == expected) {
            pos++;
            return true;
        }
        return false;
    }

    private void expect(char expected) {
        if (!take(expected)) {
            throw invalid();
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid JSON object.");
    }

    static String write(Object value) {
        StringBuilder out = new StringBuilder();
        append(out, value);
        return out.toString();
    }

    private static void append(StringBuilder out, Object value) {
        if (value == null) {
            out.append("null");
        } else if (value instanceof String text) {
            quote(out, text);
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else if (value instanceof Map<?, ?> map) {
            out.append('{');
            boolean first = true;
            for (var entry : map.entrySet()) {
                if (!first) out.append(',');
                first = false;
                quote(out, (String) entry.getKey());
                out.append(':');
                append(out, entry.getValue());
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) out.append(',');
                append(out, list.get(i));
            }
            out.append(']');
        } else {
            throw new IllegalArgumentException("Unsupported JSON value.");
        }
    }

    private static void quote(StringBuilder out, String text) {
        out.append('"');
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 32) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        out.append('"');
    }
}
