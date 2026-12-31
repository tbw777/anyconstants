package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads one property section of Unicode {@code PropertyValueAliases.txt}.
 * The descriptive long alias becomes the Java constant name and the short
 * canonical alias becomes its value.
 */
public final class UcdPropertyValueAliasesFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "ucd.property", "ucd.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String property = SourceAdapterSupport.requireNonEmpty(profile, "ucd.property");
        boolean javaSafe = profile.booleanOption("ucd.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");

        String[] lines = GeneratorFiles.readUtf8(sourceFile).split("\\r\\n|\\r|\\n", -1);
        List<Row> rows = new ArrayList<Row>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] parts = line.split(";", -1);
            if (!property.equals(parts[0].trim())) {
                continue;
            }
            if (parts.length < 3) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": property row requires short and long aliases.");
            }
            String shortAlias = parts[1].trim();
            String longAlias = parts[2].trim();
            if (shortAlias.isEmpty() || longAlias.isEmpty()) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": empty Unicode property alias.");
            }
            rows.add(new Row(shortAlias, longAlias, i + 1));
        }
        if (rows.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": no Unicode property alias rows for property '" + property + "'.");
        }
        SourceAdapterSupport.checkRows(profile, rows.size());

        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        for (Row row : rows) {
            String name = nameTransform.apply(row.longAlias);
            name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                    "Unicode property line " + row.line);
            SourceField previous = byName.get(name);
            if (previous != null) {
                if (previous.value.equals(row.shortAlias)) {
                    continue;
                }
                throw new GeneratorException(profile.location()
                        + ": Unicode property aliases '" + previous.value + "' and '"
                        + row.shortAlias + "' normalize to the same constant name '" + name + "'.");
            }
            SourceField field = new SourceField(name, "String", row.shortAlias, "", row.line);
            byName.put(name, field);
            result.add(field);
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static final class Row {
        final String shortAlias;
        final String longAlias;
        final int line;

        Row(String shortAlias, String longAlias, int line) {
            this.shortAlias = shortAlias;
            this.longAlias = longAlias;
            this.line = line;
        }
    }
}
