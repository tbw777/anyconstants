package org.anyconstants.generator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Small RFC 4180-style CSV reader without dependencies. Quoted fields may
 * contain delimiters and line breaks; doubled quotes and an optional custom
 * escape character are supported.
 */
final class CsvParser {
    private CsvParser() {
    }

    static List<Record> parse(String text, char delimiter, Character quote, Character escape,
                              String commentPrefix, String location) {
        final List<Record> records = new ArrayList<Record>();
        final List<String> fields = new ArrayList<String>();
        final StringBuilder field = new StringBuilder();
        int line = 1;
        int recordLine = 1;
        int index = 0;
        boolean inQuotes = false;
        boolean afterQuote = false;
        boolean fieldWasQuoted = false;
        boolean recordHasContent = false;
        final int length = text.length();

        while (index < length) {
            char current = text.charAt(index);
            if (inQuotes) {
                if (quote != null && current == quote.charValue()) {
                    if (escape != null && escape.charValue() == quote.charValue()
                            && index + 1 < length && text.charAt(index + 1) == quote.charValue()) {
                        field.append(current);
                        index += 2;
                    } else {
                        inQuotes = false;
                        afterQuote = true;
                        index++;
                    }
                    continue;
                }
                if (escape != null && quote != null && escape.charValue() != quote.charValue()
                        && current == escape.charValue()) {
                    int escapeStart = index;
                    index = appendEscaped(text, index, field, location, line);
                    line = countEscapedLineBreaks(text, escapeStart, index, line);
                    continue;
                }
                field.append(current);
                index++;
                if (current == '\n') {
                    line++;
                } else if (current == '\r'
                        && (index >= length || text.charAt(index) != '\n')) {
                    line++;
                }
                continue;
            }

            if (commentPrefix != null && !commentPrefix.isEmpty()
                    && !recordHasContent && fields.isEmpty() && field.length() == 0
                    && !fieldWasQuoted && text.startsWith(commentPrefix, index)) {
                index += commentPrefix.length();
                while (index < length && text.charAt(index) != '\r'
                        && text.charAt(index) != '\n') {
                    index++;
                }
                if (index < length) {
                    index += text.charAt(index) == '\r' && index + 1 < length
                            && text.charAt(index + 1) == '\n' ? 2 : 1;
                    line++;
                    recordLine = line;
                }
                continue;
            }

            if (afterQuote) {
                if (current == delimiter) {
                    fields.add(field.toString());
                    field.setLength(0);
                    fieldWasQuoted = false;
                    afterQuote = false;
                    recordHasContent = true;
                    index++;
                    continue;
                }
                if (current == '\r' || current == '\n') {
                    addRecord(records, fields, field, recordLine);
                    line++;
                    recordLine = line;
                    index += current == '\r' && index + 1 < length
                            && text.charAt(index + 1) == '\n' ? 2 : 1;
                    fieldWasQuoted = false;
                    afterQuote = false;
                    recordHasContent = false;
                    continue;
                }
                if (current == ' ' || current == '\t') {
                    index++;
                    continue;
                }
                throw error(location, line, "unexpected character after closing quote");
            }

            if (quote != null && current == quote.charValue()
                    && field.length() == 0 && !fieldWasQuoted) {
                inQuotes = true;
                fieldWasQuoted = true;
                recordHasContent = true;
                index++;
                continue;
            }

            if (escape != null && (quote == null || escape.charValue() != quote.charValue())
                    && current == escape.charValue()) {
                int before = index;
                index = appendEscaped(text, index, field, location, line);
                recordHasContent = true;
                line = countEscapedLineBreaks(text, before, index, line);
                continue;
            }

            if (current == delimiter) {
                fields.add(field.toString());
                field.setLength(0);
                fieldWasQuoted = false;
                recordHasContent = true;
                index++;
                continue;
            }

            if (current == '\r' || current == '\n') {
                if (recordHasContent || !fields.isEmpty() || field.length() > 0 || fieldWasQuoted) {
                    addRecord(records, fields, field, recordLine);
                }
                line++;
                recordLine = line;
                index += current == '\r' && index + 1 < length
                        && text.charAt(index + 1) == '\n' ? 2 : 1;
                fieldWasQuoted = false;
                recordHasContent = false;
                continue;
            }

            field.append(current);
            recordHasContent = true;
            index++;
        }

        if (inQuotes) {
            throw error(location, line, "unterminated quoted field");
        }
        if (recordHasContent || !fields.isEmpty() || field.length() > 0 || fieldWasQuoted) {
            addRecord(records, fields, field, recordLine);
        }
        return records;
    }

    private static int appendEscaped(String text, int index, StringBuilder field,
                                     String location, int line) {
        if (index + 1 >= text.length()) {
            throw error(location, line, "unfinished escape sequence");
        }
        char next = text.charAt(index + 1);
        if (next == '\r' && index + 2 < text.length() && text.charAt(index + 2) == '\n') {
            field.append(next).append('\n');
            return index + 3;
        }
        field.append(next);
        return index + 2;
    }

    private static int countEscapedLineBreaks(String text, int escapeStart, int afterEscape,
                                              int line) {
        for (int i = escapeStart + 1; i < afterEscape; i++) {
            char current = text.charAt(i);
            if (current == '\n' || (current == '\r'
                    && (i + 1 >= afterEscape || text.charAt(i + 1) != '\n'))) {
                line++;
            }
        }
        return line;
    }

    private static void addRecord(List<Record> records, List<String> fields,
                                  StringBuilder field, int line) {
        List<String> values = new ArrayList<String>(fields.size() + 1);
        values.addAll(fields);
        values.add(field.toString());
        records.add(new Record(line, Collections.unmodifiableList(values)));
        fields.clear();
        field.setLength(0);
    }

    private static GeneratorException error(String location, int line, String message) {
        return new GeneratorException(location + ":" + line + ": " + message);
    }

    static final class Record {
        final int line;
        final List<String> values;

        Record(int line, List<String> values) {
            this.line = line;
            this.values = values;
        }
    }
}
