package org.anyconstants.generator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ConstantsGeneratorTest {
    private static final String HEADER = "name\ttype\tvalue\tstrFormat";
    private static final String AGGREGATOR_HEADER = "className\tpackageName\tincludes";

    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void generatesCompileTimeConstantsAndOptionalStringFields() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "com/example/StatusConstants.tsv",
                "# Source: RFC 9110, https://www.rfc-editor.org/rfc/rfc9110",
                "# The comments are provenance notes for the data file only.",
                HEADER,
                "OK\tint\t200\tdec",
                "CREATED\tint\t36\tiso3",
                "MASK\tint\t26\thex",
                "TITLE\tString\tHello\\t\\\"world\\\"\\\\path\t",
                "EMPTY\tString\t\t",
                "TAB\tchar\t\\t\t",
                "FLAG\tboolean\ttrue\t",
                "BIG\tlong\t9223372036854775807\t",
                "MIN_LONG\tlong\t-9223372036854775808\t",
                "NAN\tdouble\tNaN\t",
                "PI\tfloat\t3.1415927\t",
                "NEG_ZERO\tdouble\t-0.0\t",
                "NEG_INF\tdouble\t-Infinity\t");

        ConstantsGenerator.Result result = ConstantsGenerator.run(input, output, false);
        assertEquals(1, result.classes);
        assertEquals(0, result.aggregators);
        assertEquals(1, result.files);
        assertFalse(result.verified);

        Path generated = output.resolve("com/example/StatusConstants.java");
        String source = read(generated);
        String expected = ""
                + "// Generated from com/example/StatusConstants.tsv by anyconstants generator. Do not edit.\n"
                + "package com.example;\n"
                + "\n"
                + "public final class StatusConstants {\n"
                + "    private StatusConstants() {}\n"
                + "\n"
                + "    public static final int OK = 200;\n"
                + "    public static final String OK_STR = \"200\";\n"
                + "    public static final int CREATED = 36;\n"
                + "    public static final String CREATED_STR = \"036\";\n"
                + "    public static final int MASK = 26;\n"
                + "    public static final String MASK_STR = \"0x1a\";\n"
                + "    public static final String TITLE = \"Hello\\t\\\"world\\\"\\\\path\";\n"
                + "    public static final String EMPTY = \"\";\n"
                + "    public static final char TAB = '\\t';\n"
                + "    public static final boolean FLAG = true;\n"
                + "    public static final long BIG = 9223372036854775807L;\n"
                + "    public static final long MIN_LONG = -9223372036854775808L;\n"
                + "    public static final double NAN = Double.NaN;\n"
                + "    public static final float PI = 3.1415927F;\n"
                + "    public static final double NEG_ZERO = -0.0;\n"
                + "    public static final double NEG_INF = Double.NEGATIVE_INFINITY;\n"
                + "}\n";
        assertEquals(expected, source);
        assertFalse(source.contains("RFC 9110"));

        URLClassLoader loader = compile(output, generated);
        try {
            Class<?> type = Class.forName("com.example.StatusConstants", true, loader);
            assertTrue(Modifier.isFinal(type.getModifiers()));
            Constructor<?> constructor = type.getDeclaredConstructor();
            assertTrue(Modifier.isPrivate(constructor.getModifiers()));
            assertEquals(Integer.valueOf(200), field(type, "OK"));
            assertEquals("200", field(type, "OK_STR"));
            assertEquals(Integer.valueOf(36), field(type, "CREATED"));
            assertEquals("036", field(type, "CREATED_STR"));
            assertEquals("0x1a", field(type, "MASK_STR"));
            assertEquals("Hello\t\"world\"\\path", field(type, "TITLE"));
            assertEquals("", field(type, "EMPTY"));
            assertEquals(Character.valueOf('\t'), field(type, "TAB"));
            assertEquals(Boolean.TRUE, field(type, "FLAG"));
            assertEquals(Long.MAX_VALUE, field(type, "BIG"));
            assertEquals(Long.MIN_VALUE, field(type, "MIN_LONG"));
            assertTrue(Double.isNaN((Double) field(type, "NAN")));
            assertEquals(Float.valueOf(3.1415927f), field(type, "PI"));
            assertEquals(Double.doubleToRawLongBits(-0.0d),
                    Double.doubleToRawLongBits((Double) field(type, "NEG_ZERO")));
            assertEquals(Double.NEGATIVE_INFINITY, field(type, "NEG_INF"));
        } finally {
            loader.close();
        }
    }

    @Test
    public void generationIsDeterministicAndVerifyDetectsDrift() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "com/example/SmallConstants.tsv",
                "# Source: test fixture",
                HEADER,
                "A\tint\t1\t",
                "B\tString\tbee\t");

        ConstantsGenerator.run(input, output, false);
        Path generated = output.resolve("com/example/SmallConstants.java");
        byte[] first = Files.readAllBytes(generated);
        ConstantsGenerator.run(input, output, false);
        assertArrayEquals(first, Files.readAllBytes(generated));

        ConstantsGenerator.Result verified = ConstantsGenerator.run(input, output, true);
        assertTrue(verified.verified);
        assertEquals(1, verified.files);

        Files.write(generated, (read(generated) + "// manual edit\n").getBytes(StandardCharsets.UTF_8));
        try {
            ConstantsGenerator.run(input, output, true);
            fail("Expected out-of-date error");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("out of date"));
            assertTrue(expected.getMessage().contains("com/example/SmallConstants.java"));
        }
    }

    @Test
    public void verifyDoesNotCreateMissingFiles() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "com/example/MissingConstants.tsv",
                HEADER,
                "A\tint\t1\t");
        try {
            ConstantsGenerator.run(input, output, true);
            fail("Expected out-of-date error");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("Missing"));
        }
        assertFalse(Files.exists(output.resolve("com/example/MissingConstants.java")));
    }

    @Test
    public void generatesEmptyHolderForHeaderOnlyTable() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "com/example/EmptyConstants.tsv",
                "# Source: intentionally empty holder",
                HEADER);
        ConstantsGenerator.run(input, output, false);
        String source = read(output.resolve("com/example/EmptyConstants.java"));
        assertEquals(""
                + "// Generated from com/example/EmptyConstants.tsv by anyconstants generator. Do not edit.\n"
                + "package com.example;\n"
                + "\n"
                + "public final class EmptyConstants {\n"
                + "    private EmptyConstants() {}\n"
                + "}\n", source);
    }

    @Test
    public void rejectsDuplicateNamesAndGeneratedCollisions() throws Exception {
        expectFailure("com/example/DuplicateConstants.tsv", ""
                + HEADER + "\n"
                + "X\tint\t1\t\n"
                + "X\tint\t2\t\n", "duplicate field 'X'");
        expectFailure("com/example/CollisionConstants.tsv", ""
                + HEADER + "\n"
                + "X\tint\t1\tdec\n"
                + "X_STR\tString\tone\t\n", "duplicate field 'X_STR'");
        expectFailure("com/example/CollisionTsvFirstConstants.tsv", ""
                + HEADER + "\n"
                + "X_STR\tString\tone\t\n"
                + "X\tint\t1\tdec\n", "duplicate field 'X_STR'");
    }

    @Test
    public void rejectsInvalidIdentifiersTypesAndValues() throws Exception {
        expectFailure("com/example/BadNameConstants.tsv", ""
                + HEADER + "\n"
                + "1BAD\tint\t1\t\n", "invalid constant name");
        expectFailure("com/example/KeywordConstants.tsv", ""
                + HEADER + "\n"
                + "class\tint\t1\t\n", "invalid constant name");
        expectFailure("com/example/BadTypeConstants.tsv", ""
                + HEADER + "\n"
                + "A\tInteger\t1\t\n", "Unsupported type");
        expectFailure("com/example/BadIntConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t2147483648\t\n", "out of range for int");
        expectFailure("com/example/BadByteConstants.tsv", ""
                + HEADER + "\n"
                + "A\tbyte\t128\t\n", "out of range for byte");
        expectFailure("com/example/BadBooleanConstants.tsv", ""
                + HEADER + "\n"
                + "A\tboolean\tyes\t\n", "boolean value");
        expectFailure("com/example/BadDoubleConstants.tsv", ""
                + HEADER + "\n"
                + "A\tdouble\tnot-a-number\t\n", "invalid double value");
        expectFailure("com/example/BadCharConstants.tsv", ""
                + HEADER + "\n"
                + "A\tchar\tab\t\n", "exactly one");
        expectFailure("com/example/BadEscapeConstants.tsv", ""
                + HEADER + "\n"
                + "A\tString\tbad\\q\t\n", "unsupported escape");
    }

    @Test
    public void rejectsInvalidStringFormats() throws Exception {
        expectFailure("com/example/FormatTypeConstants.tsv", ""
                + HEADER + "\n"
                + "A\tString\t1\tdec\n", "only supported for integer");
        expectFailure("com/example/FormatNameConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t1\tbinary\n", "unsupported strFormat");
        expectFailure("com/example/FormatRangeConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t1000\tiso3\n", "between 0 and 999");
        expectFailure("com/example/FormatNegativeConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t-1\tiso3\n", "between 0 and 999");
        expectFailure("com/example/FormatHexConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t-1\thex\n", "non-negative");
    }

    @Test
    public void rejectsMalformedTables() throws Exception {
        expectFailure("com/example/NoHeaderConstants.tsv", ""
                + "A\tint\t1\t\n", "expected header");
        expectFailure("com/example/EmptyFileConstants.tsv", "", "header is missing");
        expectFailure("com/example/ColumnsConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t1\n", "expected 4 tab-separated columns");
        expectFailure("com/example/ValueColumnsConstants.tsv", ""
                + HEADER + "\n"
                + "A\tint\t1\tdec\textra\n", "expected 4 tab-separated columns");
    }

    @Test
    public void generatesAggregatorsWithCompileTimeAliases() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "com/example/AlphaConstants.tsv",
                "# Source: test fixture",
                HEADER,
                "A\tint\t1\tdec",
                "A_TEXT\tString\talpha\t");
        write(input, "com/example/BetaConstants.tsv",
                HEADER,
                "B\tString\tbeta\t",
                "B_NUM\tint\t2\t");
        write(input, "aggregators.tsv",
                "# Source: test fixture",
                AGGREGATOR_HEADER,
                "AllConstants\tcom.example\tcom.example.AlphaConstants,com.example.BetaConstants",
                "NestedConstants\tcom.example\tcom.example.AllConstants");

        ConstantsGenerator.Result result = ConstantsGenerator.run(input, output, false);
        assertEquals(2, result.classes);
        assertEquals(2, result.aggregators);
        assertEquals(4, result.files);

        Path all = output.resolve("com/example/AllConstants.java");
        String allSource = read(all);
        assertTrue(allSource.contains(
                "    public static final int A = com.example.AlphaConstants.A;\n"));
        assertTrue(allSource.contains(
                "    public static final String A_STR = com.example.AlphaConstants.A_STR;\n"));
        assertTrue(allSource.contains(
                "    public static final String A_TEXT = com.example.AlphaConstants.A_TEXT;\n"));
        assertTrue(allSource.contains(
                "    public static final String B = com.example.BetaConstants.B;\n"));
        assertTrue(allSource.contains(
                "    public static final int B_NUM = com.example.BetaConstants.B_NUM;\n"));
        String nestedSource = read(output.resolve("com/example/NestedConstants.java"));
        assertTrue(nestedSource.contains(
                "    public static final int A = com.example.AllConstants.A;\n"));

        URLClassLoader loader = compile(output,
                output.resolve("com/example/AlphaConstants.java"),
                output.resolve("com/example/BetaConstants.java"),
                all,
                output.resolve("com/example/NestedConstants.java"));
        try {
            Class<?> nested = Class.forName("com.example.NestedConstants", true, loader);
            assertEquals(Integer.valueOf(1), field(nested, "A"));
            assertEquals("1", field(nested, "A_STR"));
            assertEquals("alpha", field(nested, "A_TEXT"));
            assertEquals("beta", field(nested, "B"));
            assertEquals(Integer.valueOf(2), field(nested, "B_NUM"));
        } finally {
            loader.close();
        }
    }

    @Test
    public void rejectsBrokenAggregators() throws Exception {
        expectAggregatorFailure(
                "className\tpackageName\tincludes\n"
                        + "Orphans\tcom.example\tcom.example.MissingConstants\n",
                "Unknown included class");
        expectAggregatorFailure(
                "className\tpackageName\tincludes\n"
                        + "Dup\tcom.example\tcom.example.AlphaConstants,com.example.AlphaConstants\n",
                "duplicate include");

        Path input = newFolder("input");
        write(input, "com/example/AlphaConstants.tsv",
                HEADER, "X\tint\t1\t");
        write(input, "com/example/BetaConstants.tsv",
                HEADER, "X\tint\t2\t");
        write(input, "aggregators.tsv",
                AGGREGATOR_HEADER,
                "BothConstants\tcom.example\tcom.example.AlphaConstants,com.example.BetaConstants");
        Path output = newFolder("output");
        ConstantsGenerator.run(input, output, false);
        String both = read(output.resolve("com/example/BothConstants.java"));
        assertFalse("Ambiguous alias X must be omitted", both.contains(" X ="));
    }

    @Test
    public void rejectsAggregatorCycles() throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "aggregators.tsv",
                AGGREGATOR_HEADER,
                "A\tcom.example\tcom.example.B",
                "B\tcom.example\tcom.example.A");
        try {
            ConstantsGenerator.run(input, output, false);
            fail("Expected cycle error");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("Cyclic"));
        }
    }

    @Test
    public void mergesMultipleInputRoots() throws Exception {
        Path manual = newFolder("manual");
        Path imported = newFolder("imported");
        Path output = newFolder("output");
        write(manual, "com/example/AlphaConstants.tsv",
                HEADER, "A\tint\t1\t");
        write(manual, "aggregators.tsv",
                AGGREGATOR_HEADER,
                "AllConstants\tcom.example\tcom.example.AlphaConstants,com.example.BetaConstants");
        write(imported, "com/example/BetaConstants.tsv",
                HEADER, "B\tString\tbee\t");

        ConstantsGenerator.Result result = ConstantsGenerator.run(
                Arrays.asList(manual, imported), output, false);

        assertEquals(2, result.classes);
        assertEquals(1, result.aggregators);
        assertTrue(read(output.resolve("com/example/AllConstants.java"))
                .contains("    public static final String B = com.example.BetaConstants.B;\n"));
    }

    @Test
    public void rejectsDuplicateClassesAcrossInputRoots() throws Exception {
        Path first = newFolder("first");
        Path second = newFolder("second");
        Path output = newFolder("output");
        write(first, "com/example/DuplicateConstants.tsv", HEADER, "A\tint\t1\t");
        write(second, "com/example/DuplicateConstants.tsv", HEADER, "A\tint\t2\t");
        try {
            ConstantsGenerator.run(Arrays.asList(first, second), output, false);
            fail("Expected duplicate class error");
        } catch (GeneratorException expected) {
            assertTrue(expected.getMessage().contains("Duplicate class"));
        }
    }

    private void expectAggregatorFailure(String aggregatorContent, String messagePart) throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, "aggregators.tsv", aggregatorContent);
        try {
            ConstantsGenerator.run(input, output, false);
            fail("Expected GeneratorException");
        } catch (GeneratorException expected) {
            assertTrue("Unexpected message: " + expected.getMessage(),
                    expected.getMessage().contains(messagePart));
        }
    }

    private void expectFailure(String relativePath, String content, String messagePart) throws Exception {
        Path input = newFolder("input");
        Path output = newFolder("output");
        write(input, relativePath, content);
        try {
            ConstantsGenerator.run(input, output, false);
            fail("Expected GeneratorException for " + relativePath);
        } catch (GeneratorException expected) {
            assertTrue("Unexpected message for " + relativePath + ": " + expected.getMessage(),
                    expected.getMessage().contains(messagePart));
        }
    }

    private Path newFolder(String prefix) throws IOException {
        return temporary.newFolder(prefix + "-" + System.nanoTime()).toPath();
    }

    private static void write(Path root, String relative, String... lines) throws IOException {
        StringBuilder content = new StringBuilder();
        for (String line : lines) {
            content.append(line).append('\n');
        }
        Path file = root.resolve(relative);
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, content.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static Object field(Class<?> type, String name) throws Exception {
        Field field = type.getField(name);
        return field.get(null);
    }

    private URLClassLoader compile(Path output, Path... sources) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull("A JDK is required to run generator compilation tests.", compiler);
        Path classes = Files.createDirectories(output.resolveSibling(
                output.getFileName().toString() + "-classes"));
        List<String> args = new ArrayList<String>(Arrays.asList(
                "-encoding", "UTF-8", "-source", "8", "-target", "8",
                "-d", classes.toString()));
        for (Path source : sources) {
            args.add(source.toString());
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int exitCode = compiler.run(null, null, errors, args.toArray(new String[0]));
        assertEquals("javac failed: " + new String(errors.toByteArray(), StandardCharsets.UTF_8),
                0, exitCode);
        return new URLClassLoader(new URL[]{classes.toUri().toURL()},
                ConstantsGeneratorTest.class.getClassLoader());
    }
}
