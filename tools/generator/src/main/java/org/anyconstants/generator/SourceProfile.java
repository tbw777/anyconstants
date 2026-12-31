package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A per-source import profile. The file format is a small UTF-8
 * key=value format; values are trimmed and no escape processing is performed.
 */
public final class SourceProfile {
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    private final Path file;
    private final Path root;
    private final Map<String, String> options;
    private final String id;
    private final String format;
    private final String source;
    private final String target;

    private SourceProfile(Path file, Path root, Map<String, String> options,
                          String id, String format, String source, String target) {
        this.file = file;
        this.root = root;
        this.options = Collections.unmodifiableMap(options);
        this.id = id;
        this.format = format;
        this.source = source;
        this.target = target;
    }

    static SourceProfile load(Path profileFile, Path inputRoot) throws IOException {
        Path file = profileFile.toAbsolutePath().normalize();
        Path root = inputRoot.toAbsolutePath().normalize();
        Map<String, String> options = new LinkedHashMap<String, String>();
        String[] lines = GeneratorFiles.readUtf8(file).split("\\r\\n|\\r|\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int equals = line.indexOf('=');
            if (equals <= 0) {
                throw new GeneratorException(location(file) + ":" + (i + 1)
                        + ": expected key=value.");
            }
            String key = line.substring(0, equals).trim();
            String value = line.substring(equals + 1).trim();
            if (key.isEmpty()) {
                throw new GeneratorException(location(file) + ":" + (i + 1)
                        + ": property key must not be empty.");
            }
            if (options.put(key, value) != null) {
                throw new GeneratorException(location(file) + ":" + (i + 1)
                        + ": duplicate option '" + key + "'.");
            }
        }
        String id = required(options, "id", file);
        if (!ID.matcher(id).matches()) {
            throw new GeneratorException(location(file)
                    + ": profile id must match " + ID.pattern() + ", got '" + id + "'.");
        }
        String format = options.containsKey("format") ? options.get("format") : "tabular";
        if (format.isEmpty()) {
            throw new GeneratorException(location(file) + ": format must not be empty.");
        }
        String source = required(options, "source", file);
        String target = required(options, "target", file);
        return new SourceProfile(file, root, options, id, format, source, target);
    }

    private static String required(Map<String, String> options, String key, Path file) {
        String value = options.get(key);
        if (value == null || value.isEmpty()) {
            throw new GeneratorException(location(file) + ": missing required option '" + key + "'.");
        }
        return value;
    }

    static String location(Path profileFile) {
        return profileFile.toAbsolutePath().normalize().toString();
    }

    public String id() {
        return id;
    }

    public String format() {
        return format;
    }

    public String source() {
        return source;
    }

    public String target() {
        return target;
    }

    public String option(String key) {
        return options.get(key);
    }

    public String requiredOption(String key) {
        String value = options.get(key);
        if (value == null || value.isEmpty()) {
            throw new GeneratorException(location(file) + ": missing required option '" + key + "'.");
        }
        return value;
    }

    public boolean hasOption(String key) {
        return options.containsKey(key);
    }

    public boolean booleanOption(String key, boolean defaultValue) {
        String value = options.get(key);
        if (value == null) {
            return defaultValue;
        }
        if ("true".equals(value)) {
            return true;
        }
        if ("false".equals(value)) {
            return false;
        }
        throw new GeneratorException(location(file) + ": option '" + key
                + "' must be 'true' or 'false', got '" + value + "'.");
    }

    public int intOption(String key, int defaultValue) {
        String value = options.get(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new GeneratorException(location(file) + ": option '" + key
                    + "' must be an integer, got '" + value + "'.");
        }
    }

    Map<String, String> options() {
        return options;
    }

    Path root() {
        return root;
    }

    Path sourceFile() {
        Path path = GeneratorFiles.resolveWithin(root, source,
                location(file) + ": option 'source'");
        if (!Files.isRegularFile(path)) {
            throw new GeneratorException(location(file) + ": Source file does not exist: " + path);
        }
        return path;
    }

    Path resolveInput(String relative, String optionName) {
        return GeneratorFiles.resolveWithin(root, relative,
                location(file) + ": option '" + optionName + "'");
    }

    String location() {
        return location(file);
    }
}
