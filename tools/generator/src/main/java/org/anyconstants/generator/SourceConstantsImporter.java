package org.anyconstants.generator;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Normalizes source profiles into generated TSV tables. The
 * resulting TSV files are intermediate build inputs for
 * {@link ConstantsGenerator}; they are not intended to be edited by hand.
 */
public final class SourceConstantsImporter {
    private static final String TSV_HEADER = "name\ttype\tvalue\tstrFormat";

    private SourceConstantsImporter() {
    }

    public static Result run(Path inputRoot, Path outputRoot, boolean clean) throws IOException {
        if (inputRoot == null || outputRoot == null) {
            throw new GeneratorException("Input and output directories are required.");
        }
        final Path input = inputRoot.toAbsolutePath().normalize();
        final Path output = outputRoot.toAbsolutePath().normalize();
        if (!Files.isDirectory(input)) {
            throw new GeneratorException("Source directory does not exist: " + input);
        }
        if (input.equals(output) || output.startsWith(input) || input.startsWith(output)) {
            throw new GeneratorException("Source and generated TSV directories must be separate.");
        }
        Path profilesDirectory = input.resolve("profiles");
        if (!Files.isDirectory(profilesDirectory)) {
            throw new GeneratorException("Profiles directory does not exist: " + profilesDirectory);
        }
        if (clean) {
            cleanGeneratedTsv(output);
        }
        Files.createDirectories(output);

        List<Path> profileFiles = new ArrayList<Path>();
        collectProfileFiles(profilesDirectory, profileFiles);
        Collections.sort(profileFiles);
        Map<String, SourceProfile> profilesById = new TreeMap<String, SourceProfile>();
        for (Path profileFile : profileFiles) {
            SourceProfile profile = SourceProfile.load(profileFile, input);
            if (profilesById.put(profile.id(), profile) != null) {
                throw new GeneratorException("Duplicate profile id '" + profile.id() + "'.");
            }
        }

        final List<TargetTable> targets = new ArrayList<TargetTable>();
        final Map<String, TargetTable> byTarget = new LinkedHashMap<String, TargetTable>();
        int rows = 0;
        for (SourceProfile profile : profilesById.values()) {
            Path targetFile = GeneratorFiles.resolveWithin(output, profile.target(),
                    profile.location() + ": option 'target'");
            String targetRelative = output.relativize(targetFile).toString().replace('\\', '/');
            validateTargetPath(targetRelative, profile);
            TargetTable target = byTarget.get(targetRelative);
            if (target == null) {
                target = new TargetTable(targetFile);
                byTarget.put(targetRelative, target);
                targets.add(target);
            }

            Path sourceFile = profile.sourceFile();
            SourceFormatAdapter adapter = adapter(profile);
            List<SourceField> fields = adapter.read(profile, sourceFile);
            if (fields == null || fields.isEmpty()) {
                throw new GeneratorException(profile.location()
                        + ": source adapter produced no fields.");
            }
            List<ValidatedField> validated = new ArrayList<ValidatedField>(fields.size());
            for (int i = 0; i < fields.size(); i++) {
                validated.add(validateField(profile, fields.get(i), i, target));
            }
            target.body.append(profileComments(profile));
            for (ValidatedField field : validated) {
                target.body.append(field.name).append('\t')
                        .append(field.type).append('\t')
                        .append(field.tsvValue).append('\t')
                        .append(field.strFormat).append('\n');
            }
            rows += validated.size();
        }

        for (TargetTable target : targets) {
            StringBuilder content = new StringBuilder();
            content.append("# Generated from source profiles by anyconstants generator. Do not edit.\n");
            content.append(TSV_HEADER).append('\n');
            content.append(target.body);
            GeneratorFiles.writeUtf8(target.file, content.toString());
        }
        return new Result(profilesById.size(), targets.size(), rows);
    }

    private static void validateTargetPath(String relative, SourceProfile profile) {
        if (!relative.endsWith(".tsv")) {
            throw new GeneratorException(profile.location() + ": target must end with .tsv: '"
                    + relative + "'.");
        }
        if ("aggregators.tsv".equals(relative)) {
            throw new GeneratorException(profile.location()
                    + ": source profiles cannot overwrite aggregators.tsv.");
        }
        int slash = relative.lastIndexOf('/');
        if (slash <= 0) {
            throw new GeneratorException(profile.location()
                    + ": target TSV must be inside a package directory: '" + relative + "'.");
        }
    }

    private static String profileComments(SourceProfile profile) {
        List<String> lines = new ArrayList<String>();
        lines.add("Import profile: " + profile.id());
            lines.add("Source file: " + profile.source());
        addMetadata(lines, "Source", profile.option("source.title"));
        addMetadata(lines, "Source URL", profile.option("source.url"));
        addMetadata(lines, "Source license", profile.option("source.license"));
        addMetadata(lines, "Source note", profile.option("source.note"));
        StringBuilder result = new StringBuilder();
        for (String line : lines) {
            result.append("# ").append(commentText(line)).append('\n');
        }
        return result.toString();
    }

    private static void addMetadata(List<String> lines, String label, String value) {
        if (value != null && !value.isEmpty()) {
            lines.add(label + ": " + value);
        }
    }

    private static String commentText(String value) {
        return value.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ');
    }

    private static ValidatedField validateField(SourceProfile profile, SourceField field,
                                                int index, TargetTable target) {
        if (field == null) {
            throw new GeneratorException(profile.location() + ": source adapter returned a null field.");
        }
        String location = profile.source();
        if (field.line > 0) {
            location += ":" + field.line;
        }
        location = "profile '" + profile.id() + "' (" + location + ")";
        if (field.name == null || field.name.isEmpty()) {
            throw new GeneratorException(location + ": field name is empty.");
        }
        if (field.type == null || field.value == null) {
            throw new GeneratorException(location + ": type and value are required.");
        }
        String typeName = field.type.trim();
        String strFormat = field.strFormat == null ? "" : field.strFormat.trim();
        if (strFormat.indexOf('\t') >= 0 || strFormat.indexOf('\r') >= 0 || strFormat.indexOf('\n') >= 0) {
            throw new GeneratorException(location + ": strFormat must not contain line breaks or tabs.");
        }
        ConstantsGenerator.validateIdentifier(field.name, "constant name", location);

        FieldType type;
        try {
            type = FieldType.parse(typeName);
        } catch (GeneratorException e) {
            throw new GeneratorException(location + ": " + e.getMessage());
        }
        String tsvValue = tsvValue(field.value, type, location);
        ValueCodec.ParsedField parsed =
                ValueCodec.parse(field.name, typeName, tsvValue, strFormat, location);
        if (!target.names.add(field.name)) {
            throw new GeneratorException(location + ": duplicate constant name '"
                    + field.name + "' in " + target.file + ".");
        }
        if (parsed.stringField != null && !target.names.add(parsed.stringField.name)) {
            throw new GeneratorException(location + ": duplicate generated constant name '"
                    + parsed.stringField.name + "' in " + target.file + ".");
        }
        return new ValidatedField(field.name, typeName, tsvValue, strFormat);
    }

    private static String tsvValue(String value, FieldType type, String location) {
        if (type == FieldType.STRING || type == FieldType.CHAR) {
            StringBuilder result = new StringBuilder(value.length() + 8);
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                switch (c) {
                    case '\\':
                        result.append("\\\\");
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
                    default:
                        if (c < 0x20 || c == 0x7F) {
                            result.append(String.format(Locale.ROOT, "\\u%04X", (int) c));
                        } else {
                            result.append(c);
                        }
                        break;
                }
            }
            return result.toString();
        }
        if (value.indexOf('\t') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw new GeneratorException(location
                    + ": non-string value must not contain tabs or line breaks.");
        }
        return value;
    }

    private static void collectProfileFiles(Path directory, List<Path> result) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path child : stream) {
                if (Files.isDirectory(child)) {
                    collectProfileFiles(child, result);
                } else if (Files.isRegularFile(child)
                        && child.getFileName().toString().endsWith(".properties")) {
                    result.add(child);
                }
            }
        }
    }

    private static void cleanGeneratedTsv(Path output) throws IOException {
        if (!Files.exists(output)) {
            return;
        }
        Files.walkFileTree(output, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (attrs.isRegularFile() && file.getFileName().toString().endsWith(".tsv")) {
                    Files.delete(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static SourceFormatAdapter adapter(SourceProfile profile) {
        if ("tabular".equals(profile.format())) {
            return new TabularSourceFormatAdapter();
        }
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        if (loader == null) {
            loader = SourceConstantsImporter.class.getClassLoader();
        }
        try {
            Class<?> type = Class.forName(profile.format(), true, loader);
            if (!SourceFormatAdapter.class.isAssignableFrom(type)) {
                throw new GeneratorException(profile.location() + ": adapter '" + profile.format()
                        + "' does not implement SourceFormatAdapter.");
            }
            Constructor<?> constructor = type.getConstructor();
            return (SourceFormatAdapter) constructor.newInstance();
        } catch (ClassNotFoundException e) {
            throw new GeneratorException(profile.location() + ": adapter class not found: "
                    + profile.format());
        } catch (NoSuchMethodException e) {
            throw new GeneratorException(profile.location() + ": adapter '" + profile.format()
                    + "' needs a public no-argument constructor.");
        } catch (InstantiationException e) {
            throw new GeneratorException(profile.location() + ": cannot instantiate adapter '"
                    + profile.format() + "': " + e.getMessage());
        } catch (IllegalAccessException e) {
            throw new GeneratorException(profile.location() + ": cannot access adapter '"
                    + profile.format() + "': " + e.getMessage());
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            throw new GeneratorException(profile.location() + ": adapter '" + profile.format()
                    + "' failed: " + cause.getMessage(), cause);
        }
    }

    private static String usage() {
        return "Usage: SourceConstantsImporter --input <source-dir> --output <tsv-dir> [--clean]";
    }

    public static int execute(String[] args) {
        Path input = null;
        Path output = null;
        boolean clean = false;
        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if ("--input".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --input.");
                    }
                    input = Paths.get(args[i]);
                } else if ("--output".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --output.");
                    }
                    output = Paths.get(args[i]);
                } else if ("--clean".equals(arg)) {
                    clean = true;
                } else if ("--help".equals(arg) || "-h".equals(arg)) {
                    System.out.println(usage());
                    return 0;
                } else {
                    throw new GeneratorException("Unknown argument: " + arg);
                }
            }
            if (input == null || output == null) {
                throw new GeneratorException(usage());
            }
            Result result = run(input, output, clean);
            System.out.println("Imported " + result.profiles + " source profiles into "
                    + result.classes + " TSV table(s), " + result.rows + " row(s).");
            return 0;
        } catch (GeneratorException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        }
    }

    public static void main(String[] args) {
        int code = execute(args);
        if (code != 0) {
            System.exit(code);
        }
    }

    public static final class Result {
        public final int profiles;
        public final int classes;
        public final int rows;

        Result(int profiles, int classes, int rows) {
            this.profiles = profiles;
            this.classes = classes;
            this.rows = rows;
        }
    }

    private static final class TargetTable {
        final Path file;
        final Set<String> names = new LinkedHashSet<String>();
        final StringBuilder body = new StringBuilder();

        TargetTable(Path file) {
            this.file = file;
        }
    }

    private static final class ValidatedField {
        final String name;
        final String type;
        final String tsvValue;
        final String strFormat;

        ValidatedField(String name, String type, String tsvValue, String strFormat) {
            this.name = name;
            this.type = type;
            this.tsvValue = tsvValue;
            this.strFormat = strFormat;
        }
    }
}
