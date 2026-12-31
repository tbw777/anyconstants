package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the IANA Language Subtag Registry (BCP 47). The registry is a
 * printable-text record format with records separated by {@code %%}.
 */
public final class LanguageSubtagFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "subtag.type", "subtag.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String type = SourceAdapterSupport.requireNonEmpty(profile, "subtag.type");
        boolean javaSafe = profile.booleanOption("subtag.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");
        FieldTransform valueTransform = FieldTransform.parse(profile, "value");

        List<LanguageRecord> records = parse(profile, sourceFile);
        SourceAdapterSupport.checkRows(profile, records.size());
        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        for (LanguageRecord record : records) {
            if (!type.equals(record.type)) {
                continue;
            }
            String name = nameTransform.apply(record.subtag);
            String value = valueTransform.apply(record.subtag);
            name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                    "record " + record.line);
            SourceField field = new SourceField(name, "String", value, "", record.line);
            SourceField previous = byName.get(name);
            if (previous != null) {
                if (previous.value.equals(field.value)) {
                    continue;
                }
                throw new GeneratorException(profile.location()
                        + ": duplicate constant name '" + name + "' in language subtag records "
                        + previous.line + " and " + record.line + ".");
            }
            byName.put(name, field);
            result.add(field);
        }
        if (result.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": no language subtag records have Type '" + type + "'.");
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static List<LanguageRecord> parse(SourceProfile profile, Path file) throws IOException {
        String[] lines = GeneratorFiles.readUtf8(file).split("\\r\\n|\\r|\\n", -1);
        List<LanguageRecord> records = new ArrayList<LanguageRecord>();
        Map<String, String> current = new LinkedHashMap<String, String>();
        String currentKey = null;
        int recordStart = 1;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if ("%%".equals(line.trim())) {
                addRecord(profile, records, current, recordStart);
                current = new LinkedHashMap<String, String>();
                currentKey = null;
                recordStart = i + 2;
                continue;
            }
            if (line.isEmpty()) {
                continue;
            }
            if (line.charAt(0) == ' ' || line.charAt(0) == '\t') {
                if (currentKey == null) {
                    throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                            + (i + 1) + ": continuation line without a field.");
                }
                String previous = current.get(currentKey);
                current.put(currentKey, previous + " " + line.trim());
                continue;
            }
            int colon = line.indexOf(':');
            if (colon <= 0) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": expected 'Field: value'.");
            }
            String key = line.substring(0, colon).trim();
            String value = line.substring(colon + 1).trim();
            if (current.containsKey(key)) {
                // Description and other fields may legally repeat in the registry.
                String previous = current.get(key);
                if (!"Description".equals(key) && !"Comments".equals(key)
                        && !"Prefix".equals(key)) {
                    throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                            + (i + 1) + ": duplicate field '" + key + "'.");
                }
                current.put(key, previous + "\n" + value);
            } else {
                current.put(key, value);
            }
            currentKey = key;
        }
        addRecord(profile, records, current, recordStart);
        return records;
    }

    private static void addRecord(SourceProfile profile, List<LanguageRecord> records,
                                  Map<String, String> current, int line) {
        if (current.isEmpty()) {
            return;
        }
        if (current.size() == 1 && current.containsKey("File-Date")) {
            return;
        }
        String type = current.get("Type");
        String subtag = current.get("Subtag");
        if (subtag == null) {
            subtag = current.get("Tag");
        }
        if (type == null || type.isEmpty() || subtag == null || subtag.isEmpty()) {
            throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                    + line + ": language registry record requires Type and Subtag or Tag.");
        }
        if (!subtag.matches("[A-Za-z0-9.-]+")) {
            throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                    + line + ": invalid subtag '" + subtag + "'.");
        }
        records.add(new LanguageRecord(type, subtag, line));
    }

    private static final class LanguageRecord {
        final String type;
        final String subtag;
        final int line;

        LanguageRecord(String type, String subtag, int line) {
            this.type = type;
            this.subtag = subtag;
            this.line = line;
        }
    }
}
