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
 * Emits the keys of one JSON object as String constants. This covers CLDR
 * identifier sets such as scripts, numbering systems, calendars and units.
 */
public final class JsonKeySetFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "json.path", "json.value.field", "json.require.field", "json.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String path = SourceAdapterSupport.requireNonEmpty(profile, "json.path");
        String valueField = profile.option("json.value.field");
        String requiredField = profile.option("json.require.field");
        if (valueField != null && valueField.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": json.value.field must not be empty.");
        }
        if (requiredField != null && requiredField.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": json.require.field must not be empty.");
        }
        boolean javaSafe = profile.booleanOption("json.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");
        FieldTransform valueTransform = FieldTransform.parse(profile, "value");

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
            Map<String, Object> object = JsonSupport.object(entry.getValue(), profile,
                    path + "." + entry.getKey());
            if (requiredField != null) {
                Object required = object.get(requiredField);
                if (required == null) {
                    continue;
                }
                if (!(required instanceof String) || ((String) required).isEmpty()) {
                    throw new GeneratorException(profile.location() + ": JSON path '"
                            + path + "." + entry.getKey() + "." + requiredField
                            + "' must be a non-empty string.");
                }
            }
            String value = entry.getKey();
            if (valueField != null) {
                value = JsonSupport.string(object.get(valueField), profile,
                        path + "." + entry.getKey() + "." + valueField);
            }
            value = valueTransform.apply(value);
            String name = nameTransform.apply(entry.getKey());
            name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                    "JSON member " + path + "." + entry.getKey());
            SourceField field = new SourceField(name, "String", value, "", ordinal);
            SourceField previous = byName.get(name);
            if (previous != null) {
                if (previous.value.equals(field.value)) {
                    continue;
                }
                throw new GeneratorException(profile.location()
                        + ": JSON keys in '" + path + "' normalize to the same constant name '"
                        + name + "'.");
            }
            byName.put(name, field);
            result.add(field);
        }
        if (result.isEmpty()) {
            throw new GeneratorException(profile.location() + ": JSON path '" + path
                    + "' produced no constants.");
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }
}
