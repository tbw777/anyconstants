package org.anyconstants.generator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small strict JSON parser used by the source adapters. It supports the JSON
 * subset needed by CLDR files, rejects duplicate object keys, trailing data
 * and excessive nesting, and keeps object member order.
 */
final class JsonParser {
    private static final int MAX_DEPTH = 256;

    private JsonParser() {
    }

    static Object parse(String text, String location) {
        return new Parser(text, location).parse();
    }

    private static final class Parser {
        private final String text;
        private final String location;
        private int position;

        Parser(String text, String location) {
            this.text = text;
            this.location = location;
        }

        Object parse() {
            Object value = parseValue(0);
            skipWhitespace();
            if (position != text.length()) {
                throw error("unexpected trailing content");
            }
            return value;
        }

        private Object parseValue(int depth) {
            if (depth > MAX_DEPTH) {
                throw error("JSON nesting is too deep");
            }
            skipWhitespace();
            if (position >= text.length()) {
                throw error("unexpected end of input");
            }
            char c = text.charAt(position);
            switch (c) {
                case '{':
                    return parseObject(depth);
                case '[':
                    return parseArray(depth);
                case '"':
                    return parseString();
                case 't':
                    return literal("true", Boolean.TRUE);
                case 'f':
                    return literal("false", Boolean.FALSE);
                case 'n':
                    return literal("null", null);
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        return parseNumber();
                    }
                    throw error("unexpected character '" + c + "'");
            }
        }

        private Map<String, Object> parseObject(int depth) {
            expect('{');
            Map<String, Object> result = new LinkedHashMap<String, Object>();
            skipWhitespace();
            if (consume('}')) {
                return result;
            }
            while (true) {
                skipWhitespace();
                if (position >= text.length() || text.charAt(position) != '"') {
                    throw error("expected an object member name");
                }
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue(depth + 1);
                if (result.containsKey(key)) {
                    throw error("duplicate object key '" + key + "'");
                }
                result.put(key, value);
                skipWhitespace();
                if (consume('}')) {
                    return result;
                }
                expect(',');
            }
        }

        private List<Object> parseArray(int depth) {
            expect('[');
            List<Object> result = new ArrayList<Object>();
            skipWhitespace();
            if (consume(']')) {
                return result;
            }
            while (true) {
                result.add(parseValue(depth + 1));
                skipWhitespace();
                if (consume(']')) {
                    return result;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder result = new StringBuilder();
            while (position < text.length()) {
                char c = text.charAt(position++);
                if (c == '"') {
                    return result.toString();
                }
                if (c == '\\') {
                    if (position >= text.length()) {
                        throw error("unfinished escape sequence");
                    }
                    char escaped = text.charAt(position++);
                    switch (escaped) {
                        case '"':
                        case '\\':
                        case '/':
                            result.append(escaped);
                            break;
                        case 'b':
                            result.append('\b');
                            break;
                        case 'f':
                            result.append('\f');
                            break;
                        case 'n':
                            result.append('\n');
                            break;
                        case 'r':
                            result.append('\r');
                            break;
                        case 't':
                            result.append('\t');
                            break;
                        case 'u':
                            result.append(unicodeEscape());
                            break;
                        default:
                            throw error("invalid escape sequence '\\" + escaped + "'");
                    }
                } else if (c < 0x20) {
                    throw error("unescaped control character in string");
                } else {
                    result.append(c);
                }
            }
            throw error("unterminated string");
        }

        private char unicodeEscape() {
            if (position + 4 > text.length()) {
                throw error("incomplete unicode escape");
            }
            int value = 0;
            for (int i = 0; i < 4; i++) {
                int digit = Character.digit(text.charAt(position++), 16);
                if (digit < 0) {
                    throw error("invalid unicode escape");
                }
                value = (value << 4) | digit;
            }
            return (char) value;
        }

        private BigDecimal parseNumber() {
            int start = position;
            if (text.charAt(position) == '-') {
                position++;
            }
            if (position >= text.length()) {
                throw error("invalid number");
            }
            char first = text.charAt(position);
            if (first == '0') {
                position++;
                if (position < text.length() && isDigit(text.charAt(position))) {
                    throw error("leading zeros are not allowed");
                }
            } else if (first >= '1' && first <= '9') {
                position++;
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            } else {
                throw error("invalid number");
            }
            if (position < text.length() && text.charAt(position) == '.') {
                position++;
                requireDigit("fractional part");
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            }
            if (position < text.length()
                    && (text.charAt(position) == 'e' || text.charAt(position) == 'E')) {
                position++;
                if (position < text.length()
                        && (text.charAt(position) == '+' || text.charAt(position) == '-')) {
                    position++;
                }
                requireDigit("exponent");
                while (position < text.length() && isDigit(text.charAt(position))) {
                    position++;
                }
            }
            try {
                return new BigDecimal(text.substring(start, position));
            } catch (NumberFormatException e) {
                throw error("invalid number");
            }
        }

        private void requireDigit(String what) {
            if (position >= text.length() || !isDigit(text.charAt(position))) {
                throw error("invalid " + what);
            }
        }

        private Object literal(String literal, Object value) {
            if (!text.startsWith(literal, position)) {
                throw error("invalid literal");
            }
            position += literal.length();
            return value;
        }

        private void skipWhitespace() {
            while (position < text.length()) {
                char c = text.charAt(position);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    position++;
                } else {
                    break;
                }
            }
        }

        private boolean consume(char expected) {
            if (position < text.length() && text.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw error("expected '" + expected + "'");
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private GeneratorException error(String message) {
            int line = 1;
            int column = 1;
            int limit = Math.min(position, text.length());
            for (int i = 0; i < limit; i++) {
                if (text.charAt(i) == '\n') {
                    line++;
                    column = 1;
                } else {
                    column++;
                }
            }
            return new GeneratorException(location + ": invalid JSON at line " + line
                    + ", column " + column + ": " + message + ".");
        }
    }
}
