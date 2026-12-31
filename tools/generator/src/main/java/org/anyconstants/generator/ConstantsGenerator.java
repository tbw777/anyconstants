package org.anyconstants.generator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Generates compile-time constant Java classes from TSV descriptions.
 *
 * <p>One TSV file describes one class. Its path below the input directory
 * determines the package and class name. Comments (lines whose trimmed form
 * starts with {@code #}) are ignored by the generator and are intended for
 * provenance notes. The optional {@code aggregators.tsv} file in the input
 * root describes aggregator classes; the generator emits compile-time alias
 * fields for all constants of the included classes.
 */
public final class ConstantsGenerator {
    private static final String CLASS_HEADER = "name\ttype\tvalue\tstrFormat";
    private static final String AGGREGATOR_HEADER = "className\tpackageName\tincludes";
    private static final String AGGREGATOR_FILE = "aggregators.tsv";
    private static final String GENERATED_PREFIX =
            "// Generated from ";
    private static final String GENERATED_SUFFIX =
            " by anyconstants generator. Do not edit.";

    private static final Set<String> KEYWORDS = new HashSet<String>(Arrays.asList(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch",
            "char", "class", "const", "continue", "default", "do", "double",
            "else", "enum", "extends", "final", "finally", "float", "for",
            "goto", "if", "implements", "import", "instanceof", "int",
            "interface", "long", "native", "new", "package", "private",
            "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws",
            "transient", "try", "void", "volatile", "while", "true", "false",
            "null"));

    private ConstantsGenerator() {
    }

    public static Result run(Path inputDir, Path outputDir, boolean verify) throws IOException {
        return run(Collections.singletonList(inputDir), outputDir, verify);
    }

    /**
     * Generates classes from one or more TSV roots. Roots are merged in memory;
     * a class must be defined in exactly one root.
     */
    public static Result run(List<Path> inputDirs, Path outputDir, boolean verify) throws IOException {
        if (inputDirs == null || inputDirs.isEmpty() || outputDir == null) {
            throw new GeneratorException("At least one input directory and an output directory are required.");
        }
        List<Path> inputs = new ArrayList<Path>(inputDirs.size());
        for (Path inputDir : inputDirs) {
            if (inputDir == null) {
                throw new GeneratorException("Input directory must not be null.");
            }
            Path input = inputDir.toAbsolutePath().normalize();
            if (!Files.isDirectory(input)) {
                throw new GeneratorException("Input directory does not exist: " + input);
            }
            if (inputs.contains(input)) {
                throw new GeneratorException("Duplicate input directory: " + input);
            }
            inputs.add(input);
        }
        final Path output = outputDir.toAbsolutePath().normalize();

        final List<SourceFile> tsvFiles = new ArrayList<SourceFile>();
        final List<Path> aggregatorFiles = new ArrayList<Path>();
        for (Path input : inputs) {
            collectTsvFiles(input, input, tsvFiles, aggregatorFiles);
        }
        Collections.sort(tsvFiles, new Comparator<SourceFile>() {
            @Override
            public int compare(SourceFile left, SourceFile right) {
                int byPath = left.relative.compareTo(right.relative);
                if (byPath != 0) {
                    return byPath;
                }
                return left.root.toString().compareTo(right.root.toString());
            }
        });
        if (aggregatorFiles.size() > 1) {
            throw new GeneratorException("Only one " + AGGREGATOR_FILE
                    + " may be supplied across input directories, but found: " + aggregatorFiles);
        }
        Path aggregatorsFile = aggregatorFiles.isEmpty() ? null : aggregatorFiles.get(0);

        final Map<String, ClassModel> classes = new LinkedHashMap<String, ClassModel>();
        final Map<String, String> expected = new TreeMap<String, String>();
        int classCount = 0;
        for (SourceFile source : tsvFiles) {
            ClassModel model = parseClassFile(source.root, source.file);
            if (classes.put(model.fqn, model) != null) {
                throw new GeneratorException("Duplicate class '" + model.fqn + "'.");
            }
            String outputPath = model.sourcePath.substring(0, model.sourcePath.length() - 4) + ".java";
            putExpected(expected, outputPath, renderClass(model));
            classCount++;
        }

        final Map<String, AggregatorSpec> aggregators = new LinkedHashMap<String, AggregatorSpec>();
        if (aggregatorsFile != null) {
            for (AggregatorSpec aggregator : parseAggregators(aggregatorsFile)) {
                if (classes.containsKey(aggregator.fqn) || aggregators.put(aggregator.fqn, aggregator) != null) {
                    throw new GeneratorException("Duplicate class '" + aggregator.fqn + "'.");
                }
            }
        }

        final Map<String, List<FieldSpec>> resolved = new LinkedHashMap<String, List<FieldSpec>>();
        for (AggregatorSpec aggregator : aggregators.values()) {
            List<FieldSpec> fields = resolveAggregator(aggregator.fqn, classes, aggregators,
                    resolved, new LinkedHashSet<String>());
            String outputPath = aggregator.packageName.replace('.', '/') + "/"
                    + aggregator.className + ".java";
            putExpected(expected, outputPath, renderAggregator(aggregator, fields));
        }

        if (verify) {
            verifyOutput(output, expected);
            return new Result(classCount, aggregators.size(), expected.size(), true);
        }

        int written = 0;
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            Path target = output.resolve(entry.getKey());
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(target, entry.getValue().getBytes(StandardCharsets.UTF_8));
            written++;
        }
        return new Result(classCount, aggregators.size(), written, false);
    }

    private static void putExpected(Map<String, String> expected, String path, String content) {
        if (expected.put(path, content) != null) {
            throw new GeneratorException("Multiple generated classes target the same file: " + path);
        }
    }

    private static void verifyOutput(Path output, Map<String, String> expected) throws IOException {
        List<String> missing = new ArrayList<String>();
        List<String> changed = new ArrayList<String>();
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            Path target = output.resolve(entry.getKey());
            if (!Files.isRegularFile(target)) {
                missing.add(entry.getKey());
                continue;
            }
            String actual = readUtf8(target);
            if (!actual.equals(entry.getValue())) {
                changed.add(entry.getKey());
            }
        }
        if (!missing.isEmpty() || !changed.isEmpty()) {
            StringBuilder message = new StringBuilder("Generated sources are out of date.");
            if (!missing.isEmpty()) {
                message.append(" Missing: ").append(missing);
            }
            if (!changed.isEmpty()) {
                message.append(" Changed: ").append(changed);
            }
            throw new GeneratorException(message.toString());
        }
    }

    private static void collectTsvFiles(Path root, Path directory, List<SourceFile> result,
                                        List<Path> aggregators) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path child : stream) {
                if (Files.isDirectory(child)) {
                    collectTsvFiles(root, child, result, aggregators);
                } else if (Files.isRegularFile(child)
                        && child.getFileName().toString().endsWith(".tsv")) {
                    String relative = root.relativize(child).toString().replace('\\', '/');
                    if (AGGREGATOR_FILE.equals(relative)) {
                        aggregators.add(child);
                    } else {
                        result.add(new SourceFile(root, child, relative));
                    }
                }
            }
        }
    }

    private static ClassModel parseClassFile(Path input, Path file) throws IOException {
        String relative = input.relativize(file).toString().replace('\\', '/');
        String withoutExt = relative.substring(0, relative.length() - 4);
        int slash = withoutExt.lastIndexOf('/');
        if (slash <= 0) {
            throw new GeneratorException(relative + ": TSV file must be inside a package directory.");
        }
        String packageName = withoutExt.substring(0, slash).replace('/', '.');
        String className = withoutExt.substring(slash + 1);
        validatePackageName(packageName, relative);
        validateIdentifier(className, "class name", relative);

        String text = readUtf8(file);
        String[] lines = text.split("\\r\\n|\\r|\\n", -1);
        boolean headerSeen = false;
        List<FieldSpec> fields = new ArrayList<FieldSpec>();
        Set<String> names = new LinkedHashSet<String>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (i == 0 && line.length() > 0 && line.charAt(0) == '\uFEFF') {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int lineNumber = i + 1;
            String location = relative + ":" + lineNumber;
            String[] parts = line.split("\t", -1);
            if (!headerSeen) {
                if (parts.length != 4 || !"name".equals(parts[0].trim())
                        || !"type".equals(parts[1].trim())
                        || !"value".equals(parts[2].trim())
                        || !"strFormat".equals(parts[3].trim())) {
                    throw new GeneratorException(location
                            + ": expected header '" + CLASS_HEADER.replace("\t", "\\t") + "'.");
                }
                headerSeen = true;
                continue;
            }
            if (parts.length != 4) {
                throw new GeneratorException(location
                        + ": expected 4 tab-separated columns: name, type, value, strFormat.");
            }
            String name = parts[0].trim();
            String typeName = parts[1].trim();
            String rawValue = parts[2];
            String strFormat = parts[3].trim();
            validateIdentifier(name, "constant name", location);
            ValueCodec.ParsedField parsed = ValueCodec.parse(
                    name, typeName, rawValue, strFormat, location);
            addField(fields, names, parsed.base, location);
            if (parsed.stringField != null) {
                addField(fields, names, parsed.stringField, location);
            }
        }
        if (!headerSeen) {
            throw new GeneratorException(relative + ": table header is missing.");
        }
        String fqn = packageName + "." + className;
        return new ClassModel(relative, packageName, className, fqn,
                Collections.unmodifiableList(fields));
    }

    private static void addField(List<FieldSpec> fields, Set<String> names,
                                 FieldSpec field, String location) {
        if (!names.add(field.name)) {
            throw new GeneratorException(location + ": duplicate field '" + field.name + "'.");
        }
        fields.add(field);
    }

    private static List<AggregatorSpec> parseAggregators(Path file) throws IOException {
        String relative = AGGREGATOR_FILE;
        String text = readUtf8(file);
        String[] lines = text.split("\\r\\n|\\r|\\n", -1);
        boolean headerSeen = false;
        List<AggregatorSpec> result = new ArrayList<AggregatorSpec>();
        Set<String> seenFqns = new HashSet<String>();

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (i == 0 && line.length() > 0 && line.charAt(0) == '\uFEFF') {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int lineNumber = i + 1;
            String location = relative + ":" + lineNumber;
            String[] parts = line.split("\t", -1);
            if (!headerSeen) {
                if (parts.length != 3 || !"className".equals(parts[0].trim())
                        || !"packageName".equals(parts[1].trim())
                        || !"includes".equals(parts[2].trim())) {
                    throw new GeneratorException(location
                            + ": expected header '" + AGGREGATOR_HEADER.replace("\t", "\\t") + "'.");
                }
                headerSeen = true;
                continue;
            }
            if (parts.length != 3) {
                throw new GeneratorException(location
                        + ": expected 3 tab-separated columns: className, packageName, includes.");
            }
            String className = parts[0].trim();
            String packageName = parts[1].trim();
            validateIdentifier(className, "aggregator class name", location);
            validatePackageName(packageName, location);
            String[] includeParts = parts[2].split(",", -1);
            Set<String> includeSet = new LinkedHashSet<String>();
            for (String includePart : includeParts) {
                String include = includePart.trim();
                if (include.isEmpty()) {
                    throw new GeneratorException(location + ": empty include entry.");
                }
                validateFqn(include, location);
                if (!includeSet.add(include)) {
                    throw new GeneratorException(location
                            + ": duplicate include '" + include + "'.");
                }
            }
            if (includeSet.isEmpty()) {
                throw new GeneratorException(location + ": aggregator must include at least one class.");
            }
            String fqn = packageName + "." + className;
            if (!seenFqns.add(fqn)) {
                throw new GeneratorException(location + ": duplicate aggregator '" + fqn + "'.");
            }
            result.add(new AggregatorSpec(className, packageName, fqn,
                    Collections.unmodifiableList(new ArrayList<String>(includeSet))));
        }
        if (!headerSeen) {
            throw new GeneratorException(relative + ": table header is missing.");
        }
        return result;
    }

    private static List<FieldSpec> resolveAggregator(String fqn,
                                                     Map<String, ClassModel> classes,
                                                     Map<String, AggregatorSpec> aggregators,
                                                     Map<String, List<FieldSpec>> resolved,
                                                     Set<String> visiting) {
        ClassModel classModel = classes.get(fqn);
        if (classModel != null) {
            return classModel.fields;
        }
        List<FieldSpec> cached = resolved.get(fqn);
        if (cached != null) {
            return cached;
        }
        AggregatorSpec aggregator = aggregators.get(fqn);
        if (aggregator == null) {
            throw new GeneratorException("Unknown included class '" + fqn + "'.");
        }
        if (!visiting.add(fqn)) {
            throw new GeneratorException("Cyclic aggregator inclusion involving '" + fqn + "'.");
        }
        Map<String, FieldSpec> fieldsByName = new LinkedHashMap<String, FieldSpec>();
        Set<String> ambiguousNames = new LinkedHashSet<String>();
        for (String include : aggregator.includes) {
            List<FieldSpec> includedFields = resolveAggregator(include, classes, aggregators,
                    resolved, visiting);
            for (FieldSpec included : includedFields) {
                if (ambiguousNames.contains(included.name)) {
                    continue;
                }
                if (fieldsByName.containsKey(included.name)) {
                    fieldsByName.remove(included.name);
                    ambiguousNames.add(included.name);
                } else {
                    fieldsByName.put(included.name, new FieldSpec(included.name,
                            included.type, include + "." + included.name));
                }
            }
        }
        visiting.remove(fqn);
        List<FieldSpec> immutable = Collections.unmodifiableList(
                new ArrayList<FieldSpec>(fieldsByName.values()));
        resolved.put(fqn, immutable);
        return immutable;
    }

    private static String renderClass(ClassModel model) {
        return render(model.sourcePath, model.packageName, model.className, model.fields);
    }

    private static String renderAggregator(AggregatorSpec aggregator, List<FieldSpec> fields) {
        return render(AGGREGATOR_FILE, aggregator.packageName, aggregator.className, fields);
    }

    private static String render(String sourcePath, String packageName,
                                 String className, List<FieldSpec> fields) {
        StringBuilder result = new StringBuilder();
        result.append(GENERATED_PREFIX).append(sourcePath).append(GENERATED_SUFFIX).append('\n');
        result.append("package ").append(packageName).append(";\n\n");
        result.append("public final class ").append(className).append(" {\n");
        result.append("    private ").append(className).append("() {}\n");
        if (!fields.isEmpty()) {
            result.append('\n');
            for (FieldSpec field : fields) {
                result.append("    public static final ").append(field.type.javaName())
                        .append(' ').append(field.name).append(" = ")
                        .append(field.initializer).append(";\n");
            }
        }
        result.append("}\n");
        return result.toString();
    }

    private static String readUtf8(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static void validatePackageName(String packageName, String location) {
        if (packageName == null || packageName.isEmpty()) {
            throw new GeneratorException(location + ": package name must not be empty.");
        }
        for (String segment : packageName.split("\\.", -1)) {
            validateIdentifier(segment, "package segment", location);
        }
    }

    private static void validateFqn(String fqn, String location) {
        int dot = fqn.lastIndexOf('.');
        if (dot <= 0 || dot == fqn.length() - 1) {
            throw new GeneratorException(location
                    + ": include must be a fully qualified class name: '" + fqn + "'.");
        }
        validatePackageName(fqn.substring(0, dot), location);
        validateIdentifier(fqn.substring(dot + 1), "class name", location);
    }

    static void validateIdentifier(String value, String what, String location) {
        if (value == null || value.isEmpty() || KEYWORDS.contains(value)) {
            throw new GeneratorException(location + ": invalid " + what + " '" + value + "'.");
        }
        if (!Character.isJavaIdentifierStart(value.charAt(0))) {
            throw new GeneratorException(location + ": invalid " + what + " '" + value + "'.");
        }
        for (int i = 1; i < value.length(); i++) {
            if (!Character.isJavaIdentifierPart(value.charAt(i))) {
                throw new GeneratorException(location + ": invalid " + what + " '" + value + "'.");
            }
        }
    }

    private static final class ClassModel {
        final String sourcePath;
        final String packageName;
        final String className;
        final String fqn;
        final List<FieldSpec> fields;

        ClassModel(String sourcePath, String packageName, String className,
                   String fqn, List<FieldSpec> fields) {
            this.sourcePath = sourcePath;
            this.packageName = packageName;
            this.className = className;
            this.fqn = fqn;
            this.fields = fields;
        }
    }

    private static final class SourceFile {
        final Path root;
        final Path file;
        final String relative;

        SourceFile(Path root, Path file, String relative) {
            this.root = root;
            this.file = file;
            this.relative = relative;
        }
    }

    private static final class AggregatorSpec {
        final String className;
        final String packageName;
        final String fqn;
        final List<String> includes;

        AggregatorSpec(String className, String packageName, String fqn,
                       List<String> includes) {
            this.className = className;
            this.packageName = packageName;
            this.fqn = fqn;
            this.includes = includes;
        }
    }

    public static final class Result {
        public final int classes;
        public final int aggregators;
        public final int files;
        public final boolean verified;

        Result(int classes, int aggregators, int files, boolean verified) {
            this.classes = classes;
            this.aggregators = aggregators;
            this.files = files;
            this.verified = verified;
        }
    }

    private static String usage() {
        return "Usage: ConstantsGenerator --input <dir> [--input <dir> ...] --output <dir> [--verify]";
    }

    public static void main(String[] args) {
        int code = execute(args);
        if (code != 0) {
            System.exit(code);
        }
    }

    static int execute(String[] args) {
        List<Path> inputs = new ArrayList<Path>();
        Path output = null;
        boolean verify = false;
        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if ("--input".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --input.");
                    }
                    inputs.add(java.nio.file.Paths.get(args[i]));
                } else if ("--output".equals(arg)) {
                    if (++i >= args.length) {
                        throw new GeneratorException("Missing value for --output.");
                    }
                    output = java.nio.file.Paths.get(args[i]);
                } else if ("--verify".equals(arg)) {
                    verify = true;
                } else if ("--help".equals(arg) || "-h".equals(arg)) {
                    System.out.println(usage());
                    return 0;
                } else {
                    throw new GeneratorException("Unknown argument: " + arg);
                }
            }
            if (inputs.isEmpty() || output == null) {
                throw new GeneratorException(usage());
            }
            Result result = run(inputs, output, verify);
            if (result.verified) {
                System.out.println("Verified " + result.classes + " classes, "
                        + result.aggregators + " aggregators, " + result.files + " files.");
            } else {
                System.out.println("Generated " + result.classes + " classes, "
                        + result.aggregators + " aggregators, " + result.files + " files.");
            }
            return 0;
        } catch (GeneratorException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return 1;
        }
    }
}
