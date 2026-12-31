package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads tzdb source files (zone.tab, zone1970.tab, zonenow.tab, backward and
 * etcetera) and emits unique IANA time-zone identifiers. Extra tzdb files can
 * be read from the same profile so that links and current zones form one
 * deterministic table.
 */
public final class TzdbFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "tzdb.extra.files", "tzdb.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        boolean javaSafe = profile.booleanOption("tzdb.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");

        List<Path> files = new ArrayList<Path>();
        files.add(sourceFile);
        String extra = profile.option("tzdb.extra.files");
        Set<Path> seenFiles = new HashSet<Path>();
        seenFiles.add(sourceFile.toAbsolutePath().normalize());
        if (extra != null) {
            if (extra.trim().isEmpty()) {
                throw new GeneratorException(profile.location()
                        + ": tzdb.extra.files must not be empty.");
            }
            for (String part : extra.split(",", -1)) {
                String relative = part.trim();
                if (relative.isEmpty()) {
                    throw new GeneratorException(profile.location()
                            + ": tzdb.extra.files contains an empty path.");
                }
                Path path = profile.resolveInput(relative, "tzdb.extra.files")
                        .toAbsolutePath().normalize();
                if (!Files.isRegularFile(path)) {
                    throw new GeneratorException(profile.location()
                            + ": tzdb extra file does not exist: " + path);
                }
                if (!seenFiles.add(path)) {
                    throw new GeneratorException(profile.location()
                            + ": tzdb file listed twice: " + relative);
                }
                files.add(path);
            }
        }

        List<TzdbId> ids = new ArrayList<TzdbId>();
        for (Path file : files) {
            parse(file, ids);
        }
        SourceAdapterSupport.checkRows(profile, ids.size());

        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        List<SourceField> result = new ArrayList<SourceField>();
        for (TzdbId id : ids) {
            String name = nameTransform.apply(id.value);
            name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                    "tzdb line " + id.line);
            SourceField previous = byName.get(name);
            if (previous != null) {
                if (previous.value.equals(id.value)) {
                    continue;
                }
                throw new GeneratorException(profile.location()
                        + ": tzdb identifiers '" + previous.value + "' and '" + id.value
                        + "' normalize to the same constant name '" + name + "'.");
            }
            SourceField field = new SourceField(name, "String", id.value, "", id.line);
            byName.put(name, field);
            result.add(field);
        }
        if (result.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": tzdb source produced no time-zone identifiers.");
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static void parse(Path file, List<TzdbId> ids) throws IOException {
        String[] lines = GeneratorFiles.readUtf8(file).split("\\r\\n|\\r|\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int hash = line.indexOf('#');
            if (hash >= 0) {
                line = line.substring(0, hash);
            }
            if (line.trim().isEmpty()) {
                continue;
            }
            String[] tokens = line.trim().split("\\s+");
            String identifier = null;
            if ("Zone".equals(tokens[0]) && tokens.length >= 2) {
                identifier = tokens[1];
            } else if ("Link".equals(tokens[0]) && tokens.length >= 3) {
                identifier = tokens[2];
            } else if (!"Rule".equals(tokens[0]) && line.indexOf('\t') >= 0) {
                String[] columns = line.split("\\t", -1);
                if (columns.length >= 3) {
                    identifier = columns[2].trim();
                }
            }
            if (identifier == null || identifier.isEmpty()) {
                continue;
            }
            if (!identifier.matches("[A-Za-z0-9_+./-]+")) {
                throw new GeneratorException("Invalid tzdb identifier '" + identifier
                        + "' at " + file + ":" + (i + 1) + ".");
            }
            ids.add(new TzdbId(identifier, i + 1));
        }
    }

    private static final class TzdbId {
        final String value;
        final int line;

        TzdbId(String value, int line) {
            this.value = value;
            this.line = line;
        }
    }
}
