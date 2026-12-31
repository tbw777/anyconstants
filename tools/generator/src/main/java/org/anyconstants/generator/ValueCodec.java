package org.anyconstants.generator;

import java.util.Locale;
import java.util.regex.Pattern;

final class ValueCodec {
    private static final Pattern DECIMAL_INTEGER = Pattern.compile("[+-]?[0-9]+");

    private ValueCodec() {
    }

    static ParsedField parse(String name, String typeName, String rawValue,
                             String strFormat, String location) {
        final FieldType type;
        try {
            type = FieldType.parse(typeName);
        } catch (GeneratorException e) {
            throw new GeneratorException(location + ": " + e.getMessage());
        }
        String trimmed = rawValue.trim();
        String initializer;
        long integerValue = 0L;

        switch (type) {
            case STRING:
                initializer = stringLiteral(decodeEscapes(rawValue, location));
                break;
            case CHAR:
                String decoded = decodeEscapes(rawValue, location);
                if (decoded.length() != 1) {
                    throw new GeneratorException(location
                            + ": char value must contain exactly one UTF-16 code unit.");
                }
                initializer = charLiteral(decoded.charAt(0));
                break;
            case BOOLEAN:
                if (!trimmed.equals("true") && !trimmed.equals("false")) {
                    throw new GeneratorException(location
                            + ": boolean value must be 'true' or 'false'.");
                }
                initializer = trimmed;
                break;
            case BYTE:
            case SHORT:
            case INT:
            case LONG:
                integerValue = parseInteger(trimmed, type, location);
                initializer = integerLiteral(integerValue, type);
                break;
            case FLOAT:
                float floatValue = parseFloat(trimmed, location);
                initializer = floatLiteral(floatValue);
                break;
            case DOUBLE:
                double doubleValue = parseDouble(trimmed, location);
                initializer = doubleLiteral(doubleValue);
                break;
            default:
                throw new GeneratorException(location + ": unsupported type " + type);
        }

        FieldSpec base = new FieldSpec(name, type, initializer);
        FieldSpec stringField = null;
        if (strFormat != null && !strFormat.trim().isEmpty()) {
            String format = strFormat.trim();
            if (!type.isInteger()) {
                throw new GeneratorException(location
                        + ": strFormat is only supported for integer types.");
            }
            String formatted = formatIntegerString(integerValue, format, location);
            stringField = new FieldSpec(name + "_STR", FieldType.STRING,
                    stringLiteral(formatted));
        }
        return new ParsedField(base, stringField);
    }

    private static long parseInteger(String text, FieldType type, String location) {
        if (!DECIMAL_INTEGER.matcher(text).matches()) {
            throw new GeneratorException(location
                    + ": invalid " + type.javaName() + " value '" + text + "'.");
        }
        long value;
        try {
            value = Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new GeneratorException(location
                    + ": value '" + text + "' is out of range for " + type.javaName() + ".");
        }
        if (type == FieldType.BYTE && (value < Byte.MIN_VALUE || value > Byte.MAX_VALUE)) {
            throw new GeneratorException(location + ": value '" + text + "' is out of range for byte.");
        }
        if (type == FieldType.SHORT && (value < Short.MIN_VALUE || value > Short.MAX_VALUE)) {
            throw new GeneratorException(location + ": value '" + text + "' is out of range for short.");
        }
        if (type == FieldType.INT && (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE)) {
            throw new GeneratorException(location + ": value '" + text + "' is out of range for int.");
        }
        return value;
    }

    private static String integerLiteral(long value, FieldType type) {
        if (type == FieldType.LONG) {
            return Long.toString(value) + "L";
        }
        return Long.toString(value);
    }

    private static String formatIntegerString(long value, String format, String location) {
        if ("dec".equals(format)) {
            return Long.toString(value);
        }
        if ("iso3".equals(format)) {
            if (value < 0 || value > 999) {
                throw new GeneratorException(location
                        + ": iso3 format requires an integer between 0 and 999.");
            }
            return String.format(Locale.ROOT, "%03d", value);
        }
        if ("hex".equals(format)) {
            if (value < 0) {
                throw new GeneratorException(location
                        + ": hex format requires a non-negative integer.");
            }
            return "0x" + Long.toHexString(value);
        }
        throw new GeneratorException(location + ": unsupported strFormat '" + format + "'.");
    }

    private static float parseFloat(String text, String location) {
        try {
            return Float.parseFloat(text);
        } catch (NumberFormatException e) {
            throw new GeneratorException(location
                    + ": invalid float value '" + text + "'.");
        }
    }

    private static double parseDouble(String text, String location) {
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new GeneratorException(location
                    + ": invalid double value '" + text + "'.");
        }
    }

    private static String floatLiteral(float value) {
        if (Float.isNaN(value)) {
            return "Float.NaN";
        }
        if (value == Float.POSITIVE_INFINITY) {
            return "Float.POSITIVE_INFINITY";
        }
        if (value == Float.NEGATIVE_INFINITY) {
            return "Float.NEGATIVE_INFINITY";
        }
        return Float.toString(value) + "F";
    }

    private static String doubleLiteral(double value) {
        if (Double.isNaN(value)) {
            return "Double.NaN";
        }
        if (value == Double.POSITIVE_INFINITY) {
            return "Double.POSITIVE_INFINITY";
        }
        if (value == Double.NEGATIVE_INFINITY) {
            return "Double.NEGATIVE_INFINITY";
        }
        return Double.toString(value);
    }

    private static String decodeEscapes(String text, String location) {
        StringBuilder result = new StringBuilder(text.length());
        int index = 0;
        while (index < text.length()) {
            char current = text.charAt(index);
            if (current != '\\') {
                result.append(current);
                index++;
                continue;
            }
            if (index + 1 >= text.length()) {
                throw new GeneratorException(location + ": unfinished escape sequence.");
            }
            char escaped = text.charAt(index + 1);
            if (escaped == 'u') {
                int hexStart = index + 2;
                while (hexStart < text.length() && text.charAt(hexStart) == 'u') {
                    hexStart++;
                }
                if (hexStart + 4 > text.length()) {
                    throw new GeneratorException(location + ": incomplete unicode escape.");
                }
                int codePoint = 0;
                for (int i = 0; i < 4; i++) {
                    int digit = Character.digit(text.charAt(hexStart + i), 16);
                    if (digit < 0) {
                        throw new GeneratorException(location
                                + ": invalid unicode escape in value.");
                    }
                    codePoint = (codePoint << 4) | digit;
                }
                result.append((char) codePoint);
                index = hexStart + 4;
                continue;
            }
            switch (escaped) {
                case '\\':
                    result.append('\\');
                    break;
                case '\'':
                    result.append('\'');
                    break;
                case '"':
                    result.append('"');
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
                case 'b':
                    result.append('\b');
                    break;
                case 'f':
                    result.append('\f');
                    break;
                default:
                    throw new GeneratorException(location
                            + ": unsupported escape sequence '\\" + escaped + "'.");
            }
            index += 2;
        }
        return result.toString();
    }

    static String stringLiteral(String value) {
        StringBuilder result = new StringBuilder(value.length() + 2);
        result.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\':
                    result.append("\\\\");
                    break;
                case '"':
                    result.append("\\\"");
                    break;
                case '\n':
                    result.append("\\n");
                    break;
                case '\r':
                    result.append("\\r");
                    break;
                case '\t':
                    result.append("\\t");
                    break;
                case '\b':
                    result.append("\\b");
                    break;
                case '\f':
                    result.append("\\f");
                    break;
                default:
                    if (c >= 0x20 && c <= 0x7E) {
                        result.append(c);
                    } else {
                        result.append(String.format(Locale.ROOT, "\\u%04X", (int) c));
                    }
                    break;
            }
        }
        result.append('"');
        return result.toString();
    }

    private static String charLiteral(char value) {
        switch (value) {
            case '\\':
                return "'\\\\'";
            case '\'':
                return "'\\''";
            case '\n':
                return "'\\n'";
            case '\r':
                return "'\\r'";
            case '\t':
                return "'\\t'";
            case '\b':
                return "'\\b'";
            case '\f':
                return "'\\f'";
            default:
                if (value >= 0x20 && value <= 0x7E) {
                    return "'" + value + "'";
                }
                return String.format(Locale.ROOT, "'\\u%04X'", (int) value);
        }
    }

    static final class ParsedField {
        final FieldSpec base;
        final FieldSpec stringField;

        ParsedField(FieldSpec base, FieldSpec stringField) {
            this.base = base;
            this.stringField = stringField;
        }
    }
}
