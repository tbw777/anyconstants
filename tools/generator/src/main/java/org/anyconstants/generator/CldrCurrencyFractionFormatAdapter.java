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
 * Emits CLDR currency fraction metadata as paired integer constants:
 * {@code USD_DIGITS} (minor-unit digits) and {@code USD_ROUNDING}
 * (cash rounding increment).
 */
public final class CldrCurrencyFractionFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "json.path", "json.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String path = SourceAdapterSupport.requireNonEmpty(profile, "json.path");
        boolean javaSafe = profile.booleanOption("json.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");

        Map<String, Object> root = JsonSupport.object(
                JsonParser.parse(GeneratorFiles.readUtf8(sourceFile),
                        "JSON source " + profile.source()), profile, "$");
        Map<String, Object> entries = JsonSupport.object(JsonSupport.path(root, path, profile),
                profile, path);
        SourceAdapterSupport.checkRows(profile, entries.size());

        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        int ordinal = 0;
        for (Map.Entry<String, Object> entry : entries.entrySet()) {
            ordinal++;
            String entryPath = path + "." + entry.getKey();
            Map<String, Object> object = JsonSupport.object(entry.getValue(), profile, entryPath);
            int digits = JsonSupport.integer(object.get("_digits"), profile,
                    entryPath + "._digits");
            int rounding = JsonSupport.integer(object.get("_rounding"), profile,
                    entryPath + "._rounding");
            String base = nameTransform.apply(entry.getKey());
            base = SourceAdapterSupport.ensureIdentifier(base, javaSafe, profile,
                    "CLDR currency " + entry.getKey());
            add(result, byName, profile, base + "_DIGITS", digits, ordinal);
            add(result, byName, profile, base + "_ROUNDING", rounding, ordinal);
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static void add(List<SourceField> result, Map<String, SourceField> byName,
                            SourceProfile profile, String name, int value, int ordinal) {
        SourceField field = new SourceField(name, "int", Integer.toString(value), "", ordinal);
        if (byName.put(name, field) != null) {
            throw new GeneratorException(profile.location()
                    + ": duplicate CLDR currency fraction constant name '" + name + "'.");
        }
        result.add(field);
    }
}
