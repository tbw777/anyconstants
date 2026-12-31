package org.anyconstants.generator;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.nio.charset.UnsupportedCharsetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Declarative adapter for ordinary tabular CSV files. Dialect, column
 * selection, transformations and row filtering are configured per profile.
 */
final class TabularSourceFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> KNOWN_OPTIONS = new HashSet<String>(Arrays.asList(
            "id", "source", "target", "format", "source.title", "source.url",
            "source.license", "source.note", "encoding", "delimiter", "quote",
            "escape", "header", "skip.rows", "comment.prefix", "expect.rows",
            "expect.fields", "expect.columns", "header.required", "name.column", "value.column",
            "type", "type.column", "strFormat", "strFormat.column",
            "name.trim", "name.lower", "name.upper", "name.prefix", "name.suffix",
            "value.trim", "value.lower", "value.upper", "value.prefix", "value.suffix",
            "row.filter.column", "row.include", "row.include.file",
            "row.filter.ignoreCase", "row.order"));
    private static final Pattern REPLACEMENT_KEY =
            Pattern.compile("^(name|value)\\.replace\\.[0-9]+\\.(regex|with)$");

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        validateOptions(profile);

        Charset charset = charset(profile);
        char delimiter = delimiter(profile);
        Character quote = quote(profile);
        Character escape = escape(profile, quote);
        if (quote != null && quote.charValue() == delimiter) {
            throw new GeneratorException(profile.location() + ": quote and delimiter must differ.");
        }
        if (escape != null && escape.charValue() == delimiter) {
            throw new GeneratorException(profile.location() + ": escape and delimiter must differ.");
        }
        boolean hasHeader = profile.booleanOption("header", true);
        int skipRows = profile.intOption("skip.rows", 0);
        if (skipRows < 0) {
            throw new GeneratorException(profile.location() + ": skip.rows must not be negative.");
        }
        String commentPrefix = profile.option("comment.prefix");
        if (commentPrefix != null && commentPrefix.isEmpty()) {
            throw new GeneratorException(profile.location() + ": comment.prefix must not be empty.");
        }

        List<CsvParser.Record> records = CsvParser.parse(
                GeneratorFiles.decode(sourceFile, charset), delimiter, quote, escape,
                commentPrefix, profile.source());
        List<String> headers = null;
        int dataStart = skipRows;
        if (skipRows > records.size() || (hasHeader && skipRows >= records.size())) {
            throw new GeneratorException(profile.source() + ": CSV has no "
                    + (hasHeader ? "header row" : "data rows") + " after skip.rows=" + skipRows + ".");
        }
        if (hasHeader) {
            headers = new ArrayList<String>(records.get(skipRows).values.size());
            for (String value : records.get(skipRows).values) {
                headers.add(value.trim());
            }
            dataStart++;
        }

        int nameColumn = resolveColumn(profile, "name.column", true, headers);
        int valueColumn = resolveColumn(profile, "value.column", true, headers);
        ColumnSpec type = columnSpec(profile, "type", headers, true);
        ColumnSpec strFormat = columnSpec(profile, "strFormat", headers, false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");
        FieldTransform valueTransform = FieldTransform.parse(profile, "value");

        int filterColumn = resolveColumn(profile, "row.filter.column", false, headers);
        List<String> includes = includeValues(profile);
        String rowOrder = profile.option("row.order") == null ? "source" : profile.option("row.order");
        if (!"source".equals(rowOrder) && !"include".equals(rowOrder)) {
            throw new GeneratorException(profile.location()
                    + ": row.order must be 'source' or 'include', got '" + rowOrder + "'.");
        }
        if (filterColumn >= 0 && includes.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": row.filter.column requires row.include or row.include.file.");
        }
        if (filterColumn < 0 && !includes.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": row.include/row.include.file require row.filter.column.");
        }
        if ("include".equals(rowOrder) && includes.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": row.order=include requires row.include or row.include.file.");
        }

        List<CsvParser.Record> data = new ArrayList<CsvParser.Record>();
        for (int i = dataStart; i < records.size(); i++) {
            data.add(records.get(i));
        }
        validateSourceContract(profile, headers, data);
        boolean ignoreCase = profile.booleanOption("row.filter.ignoreCase", false);
        List<CsvParser.Record> selected = selectRows(
                data, filterColumn, includes, ignoreCase, "include".equals(rowOrder),
                profile);
        if (selected.isEmpty()) {
            throw new GeneratorException(profile.source() + ": profile produced no data rows.");
        }
        if (profile.hasOption("expect.fields")) {
            int expectedFields = profile.intOption("expect.fields", -1);
            if (expectedFields < 1) {
                throw new GeneratorException(profile.location()
                        + ": expect.fields must be positive.");
            }
            if (selected.size() != expectedFields) {
                throw new GeneratorException(profile.source() + ": option 'expect.fields' expected "
                        + expectedFields + " emitted constants but found " + selected.size() + ".");
            }
        }

        List<SourceField> fields = new ArrayList<SourceField>(selected.size());
        for (CsvParser.Record record : selected) {
            String name = nameTransform.apply(cell(profile, record, nameColumn, "name.column"));
            String rawValue = valueTransform.apply(cell(profile, record, valueColumn, "value.column"));
            String typeName = type.value(profile, record);
            String format = strFormat == null ? "" : strFormat.value(profile, record);
            fields.add(new SourceField(name, typeName, rawValue, format, record.line));
        }
        return fields;
    }

    private static void validateSourceContract(SourceProfile profile, List<String> headers,
                                               List<CsvParser.Record> data) {
        boolean hasExpectedRows = profile.hasOption("expect.rows");
        int expectedRows = profile.intOption("expect.rows", -1);
        if (hasExpectedRows && expectedRows < 0) {
            throw new GeneratorException(profile.location() + ": expect.rows must not be negative.");
        }
        if (hasExpectedRows && data.size() != expectedRows) {
            throw new GeneratorException(profile.source() + ": expected " + expectedRows
                    + " data rows but found " + data.size() + ".");
        }

        String requiredHeaders = profile.option("header.required");
        if (requiredHeaders != null) {
            if (headers == null) {
                throw new GeneratorException(profile.location()
                        + ": header.required requires header=true.");
            }
            if (requiredHeaders.isEmpty()) {
                throw new GeneratorException(profile.location()
                        + ": header.required must not be empty.");
            }
            for (String part : requiredHeaders.split(",", -1)) {
                String required = part.trim();
                if (required.isEmpty()) {
                    throw new GeneratorException(profile.location()
                            + ": header.required contains an empty column name.");
                }
                if (!headers.contains(required)) {
                    throw new GeneratorException(profile.source()
                            + ": required header column '" + required + "' was not found.");
                }
            }
        }

        boolean hasExpectedColumns = profile.hasOption("expect.columns");
        int expectedColumns = profile.intOption("expect.columns", -1);
        if (hasExpectedColumns && expectedColumns < 1) {
            throw new GeneratorException(profile.location() + ": expect.columns must be positive.");
        }
        if (!hasExpectedColumns) {
            return;
        }
        if (headers != null && headers.size() != expectedColumns) {
            throw new GeneratorException(profile.source() + ": expected " + expectedColumns
                    + " columns in the header but found " + headers.size() + ".");
        }
        for (CsvParser.Record row : data) {
            if (row.values.size() != expectedColumns) {
                throw new GeneratorException(profile.source() + ":" + row.line + ": expected "
                        + expectedColumns + " columns but found " + row.values.size() + ".");
            }
        }
    }

    private static void validateOptions(SourceProfile profile) {
        for (String key : profile.options().keySet()) {
            if (KNOWN_OPTIONS.contains(key) || REPLACEMENT_KEY.matcher(key).matches()) {
                continue;
            }
            throw new GeneratorException(profile.location() + ": unknown option '" + key + "'.");
        }
    }

    private static Charset charset(SourceProfile profile) {
        String name = profile.option("encoding") == null ? "UTF-8" : profile.option("encoding");
        try {
            return Charset.forName(name);
        } catch (IllegalCharsetNameException e) {
            throw new GeneratorException(profile.location() + ": invalid encoding name '" + name + "'.");
        } catch (UnsupportedCharsetException e) {
            throw new GeneratorException(profile.location() + ": unsupported encoding '" + name + "'.");
        }
    }

    private static char delimiter(SourceProfile profile) {
        Character value = character(profile, "delimiter", ',');
        if (value == null) {
            throw new GeneratorException(profile.location() + ": delimiter must be a character.");
        }
        if (value == '\r' || value == '\n') {
            throw new GeneratorException(profile.location() + ": delimiter must not be a line break.");
        }
        return value.charValue();
    }

    private static Character quote(SourceProfile profile) {
        return character(profile, "quote", '"');
    }

    private static Character escape(SourceProfile profile, Character quote) {
        if (profile.option("escape") != null) {
            return character(profile, "escape", quote);
        }
        return quote;
    }

    private static Character character(SourceProfile profile, String key, Character defaultValue) {
        String raw = profile.option(key);
        if (raw == null) {
            return defaultValue;
        }
        if ("none".equals(raw)) {
            return null;
        }
        String value = "\\t".equals(raw) ? "\t" : raw;
        if (value.length() != 1) {
            throw new GeneratorException(profile.location() + ": option '" + key
                    + "' must be one character, '\\t' or 'none', got '" + raw + "'.");
        }
        char result = value.charAt(0);
        if (result == '\r' || result == '\n') {
            throw new GeneratorException(profile.location() + ": option '" + key
                    + "' must not be a line break.");
        }
        return result;
    }

    private static int resolveColumn(SourceProfile profile, String key, boolean required,
                                     List<String> headers) {
        String raw = profile.option(key);
        if (raw == null || raw.isEmpty()) {
            if (required) {
                throw new GeneratorException(profile.location() + ": missing required option '" + key + "'.");
            }
            return -1;
        }
        if (raw.startsWith("#")) {
            return parseIndex(profile, key, raw.substring(1));
        }
        if (headers != null) {
            int found = -1;
            for (int i = 0; i < headers.size(); i++) {
                if (headers.get(i).equals(raw)) {
                    if (found >= 0) {
                        throw new GeneratorException(profile.location() + ": header '" + raw
                                + "' for option '" + key + "' is ambiguous.");
                    }
                    found = i;
                }
            }
            if (found < 0) {
                throw new GeneratorException(profile.location() + ": header column '" + raw
                        + "' for option '" + key + "' was not found.");
            }
            return found;
        }
        return parseIndex(profile, key, raw);
    }

    private static int parseIndex(SourceProfile profile, String key, String raw) {
        try {
            int index = Integer.parseInt(raw);
            if (index < 0) {
                throw new NumberFormatException("negative");
            }
            return index;
        } catch (NumberFormatException e) {
            throw new GeneratorException(profile.location() + ": option '" + key
                    + "' must be a zero-based column index, '#<index>' or header name, got '"
                    + raw + "'.");
        }
    }

    private static ColumnSpec columnSpec(SourceProfile profile, String key,
                                         List<String> headers, boolean required) {
        String fixed = profile.option(key);
        String columnKey = key + ".column";
        String column = profile.option(columnKey);
        if (fixed != null && column != null) {
            throw new GeneratorException(profile.location() + ": specify either '" + key
                    + "' or '" + columnKey + "', not both.");
        }
        if (column != null) {
            return new ColumnSpec(null, resolveColumn(profile, columnKey, true, headers));
        }
        if (fixed == null || fixed.isEmpty()) {
            if (required) {
                throw new GeneratorException(profile.location() + ": missing required option '" + key + "'.");
            }
            return null;
        }
        return new ColumnSpec(fixed, -1);
    }

    private static List<String> includeValues(SourceProfile profile) throws IOException {
        String inline = profile.option("row.include");
        String file = profile.option("row.include.file");
        boolean hasInline = profile.hasOption("row.include");
        boolean hasFile = profile.hasOption("row.include.file");
        if (hasInline && hasFile) {
            throw new GeneratorException(profile.location()
                    + ": row.include and row.include.file are mutually exclusive.");
        }
        LinkedHashSet<String> values = new LinkedHashSet<String>();
        if (hasInline) {
            if (inline.isEmpty()) {
                throw new GeneratorException(profile.location() + ": row.include must not be empty.");
            }
            for (String part : inline.split(",", -1)) {
                String value = part.trim();
                if (value.isEmpty()) {
                    throw new GeneratorException(profile.location()
                            + ": row.include contains an empty value.");
                }
                values.add(value);
            }
        } else if (hasFile) {
            if (file.isEmpty()) {
                throw new GeneratorException(profile.location() + ": row.include.file must not be empty.");
            }
            Path includeFile = profile.resolveInput(file, "row.include.file");
            if (!Files.isRegularFile(includeFile)) {
                throw new GeneratorException(profile.location()
                        + ": include file does not exist: " + includeFile);
            }
            String[] lines = GeneratorFiles.readUtf8(includeFile).split("\\r\\n|\\r|\\n", -1);
            for (String line : lines) {
                String value = line.trim();
                if (value.isEmpty() || value.startsWith("#")) {
                    continue;
                }
                values.add(value);
            }
            if (values.isEmpty()) {
                throw new GeneratorException(profile.location()
                        + ": include file contains no values: " + includeFile);
            }
        }
        return new ArrayList<String>(values);
    }

    private static List<CsvParser.Record> selectRows(List<CsvParser.Record> rows, int filterColumn,
                                                     List<String> includes, boolean ignoreCase,
                                                     boolean includeOrder, SourceProfile profile) {
        if (filterColumn < 0) {
            return new ArrayList<CsvParser.Record>(rows);
        }
        Map<String, List<CsvParser.Record>> buckets =
                new LinkedHashMap<String, List<CsvParser.Record>>();
        for (String include : includes) {
            String normalized = normalize(include, ignoreCase);
            if (buckets.put(normalized, new ArrayList<CsvParser.Record>()) != null) {
                throw new GeneratorException(profile.location() + ": row include value '" + include
                        + "' is duplicated after " + (ignoreCase ? "case-insensitive " : "")
                        + "normalization.");
            }
        }
        for (CsvParser.Record row : rows) {
            String key = normalize(cell(profile, row, filterColumn, "row.filter.column").trim(),
                    ignoreCase);
            List<CsvParser.Record> bucket = buckets.get(key);
            if (bucket != null) {
                bucket.add(row);
            }
        }
        for (String include : includes) {
            if (buckets.get(normalize(include, ignoreCase)).isEmpty()) {
                throw new GeneratorException(profile.source() + ": row filter value '" + include
                        + "' was not found.");
            }
        }
        if (includeOrder) {
            List<CsvParser.Record> result = new ArrayList<CsvParser.Record>();
            for (String include : includes) {
                result.addAll(buckets.get(normalize(include, ignoreCase)));
            }
            return result;
        }
        Set<String> included = buckets.keySet();
        List<CsvParser.Record> result = new ArrayList<CsvParser.Record>();
        for (CsvParser.Record row : rows) {
            String key = normalize(cell(profile, row, filterColumn, "row.filter.column").trim(),
                    ignoreCase);
            if (included.contains(key)) {
                result.add(row);
            }
        }
        return result;
    }

    private static String normalize(String value, boolean ignoreCase) {
        return ignoreCase ? value.toLowerCase(Locale.ROOT) : value;
    }

    private static String cell(SourceProfile profile, CsvParser.Record record, int column,
                               String option) {
        if (column < 0 || column >= record.values.size()) {
            throw new GeneratorException(profile.source() + ":" + record.line
                    + ": row has " + record.values.size() + " column(s), but option '" + option
                    + "' selects column " + column + ".");
        }
        return record.values.get(column);
    }

    private static final class ColumnSpec {
        final String fixed;
        final int column;

        ColumnSpec(String fixed, int column) {
            this.fixed = fixed;
            this.column = column;
        }

        String value(SourceProfile profile, CsvParser.Record record) {
            if (fixed != null) {
                return fixed;
            }
            return cell(profile, record, column, "column").trim();
        }
    }
}
