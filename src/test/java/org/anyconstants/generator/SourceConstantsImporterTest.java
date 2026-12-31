package org.anyconstants.generator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class SourceConstantsImporterTest {
    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void importsSemicolonCsvWithQuotesFilteringAndProvenance() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "regions.properties", ""
                + "id=regions\n"
                + "source=external/regions.csv\n"
                + "target=com/example/RegionConstants.tsv\n"
                + "encoding=UTF-8\n"
                + "delimiter=;\n"
                + "quote=\"\n"
                + "header=true\n"
                + "skip.rows=1\n"
                + "name.column=Description\n"
                + "name.trim=true\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "value.column=Code\n"
                + "value.trim=true\n"
                + "type=String\n"
                + "row.filter.column=Code\n"
                + "row.include=FR,us\n"
                + "row.filter.ignoreCase=true\n"
                + "row.order=include\n"
                + "expect.fields=2\n"
                + "source.title=Example Regions\n"
                + "source.url=https://example.test/regions\n"
                + "source.license=CC0\n"
                + "source.note=Fixture for a semicolon-separated CSV.\n");
        String csv = "\uFEFFpreamble\r\n"
                + "Code;Description;Note\r\n"
                + "US;\"United States; USA\";\"quoted \"\"text\"\"\"\r\n"
                + "DE;Germany\r\n"
                + "FR;France\r\n";
        write(input, "external/regions.csv", csv);

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(1, result.profiles);
        assertEquals(1, result.classes);
        assertEquals(2, result.rows);

        String tsv = read(output.resolve("com/example/RegionConstants.tsv"));
        assertTrue(tsv.startsWith("# Generated from source profiles by anyconstants generator."));
        assertTrue(tsv.contains("# Import profile: regions\n"));
        assertTrue(tsv.contains("# Source file: external/regions.csv\n"));
        assertTrue(tsv.contains("# Source: Example Regions\n"));
        assertTrue(tsv.contains("# Source URL: https://example.test/regions\n"));
        assertTrue(tsv.contains("# Source license: CC0\n"));
        assertTrue(tsv.contains("FRANCE\tString\tFR\t\n"));
        assertTrue(tsv.contains("UNITED_STATES_USA\tString\tUS\t\n"));
        assertTrue("row.order=include must control output order",
                tsv.indexOf("FRANCE\t") < tsv.indexOf("UNITED_STATES_USA\t"));
        assertFalse(tsv.contains("GERMANY"));

        Path javaOutput = newFolder("java");
        ConstantsGenerator.run(output, javaOutput, false);
        String generated = read(javaOutput.resolve("com/example/RegionConstants.java"));
        assertTrue(generated.contains("    public static final String FRANCE = \"FR\";\n"));
        assertTrue(generated.contains(
                "    public static final String UNITED_STATES_USA = \"US\";\n"));
    }

    @Test
    public void importsTabSeparatedHeaderlessCsvWithPerRowTypes() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "choices.properties", ""
                + "id=choices\n"
                + "source=external/choices.tsv\n"
                + "target=com/example/ChoiceConstants.tsv\n"
                + "delimiter=\\t\n"
                + "quote=none\n"
                + "header=false\n"
                + "name.column=#0\n"
                + "value.column=1\n"
                + "type.column=2\n"
                + "strFormat.column=3\n"
                + "name.trim=true\n");
        write(input, "external/choices.tsv",
                "READY\t1\tint\tdec\n"
                        + "FLAG\ttrue\tboolean\t\n"
                        + "CODE\t004\tString\t\n");

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(3, result.rows);
        String tsv = read(output.resolve("com/example/ChoiceConstants.tsv"));
        assertTrue(tsv.contains("READY\tint\t1\tdec\n"));
        assertTrue(tsv.contains("FLAG\tboolean\ttrue\t\n"));
        assertTrue(tsv.contains("CODE\tString\t004\t\n"));

        Path javaOutput = newFolder("java");
        ConstantsGenerator.run(output, javaOutput, false);
        String generated = read(javaOutput.resolve("com/example/ChoiceConstants.java"));
        assertTrue(generated.contains("    public static final int READY = 1;\n"));
        assertTrue(generated.contains("    public static final String READY_STR = \"1\";\n"));
        assertTrue(generated.contains("    public static final boolean FLAG = true;\n"));
        assertTrue(generated.contains("    public static final String CODE = \"004\";\n"));
    }

    @Test
    public void preservesQuotedCommasNewlinesAndEscapedQuotes() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "text.properties", ""
                + "id=text\n"
                + "source=external/text.csv\n"
                + "target=com/example/TextConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/text.csv",
                "name,value\n"
                        + "LINE,\"first line\n"
                        + "second \"\"quoted\"\", with comma\"\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/TextConstants.tsv"));
        assertTrue(tsv.contains(
                "LINE\tString\tfirst line\\nsecond \"quoted\", with comma\t\n"));

        Path javaOutput = newFolder("java");
        ConstantsGenerator.run(output, javaOutput, false);
        String generated = read(javaOutput.resolve("com/example/TextConstants.java"));
        assertTrue(generated.contains(
                "    public static final String LINE = "
                        + "\"first line\\nsecond \\\"quoted\\\", with comma\";\n"));
    }

    @Test
    public void mergesMultipleProfilesIntoOneTargetAndRejectsDuplicateNames() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "alpha.properties", ""
                + "id=alpha\n"
                + "source=external/alpha.csv\n"
                + "target=com/example/MergedConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        writeProfile(input, "beta.properties", ""
                + "id=beta\n"
                + "source=external/beta.csv\n"
                + "target=com/example/MergedConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/alpha.csv", "name,value\nA,alpha\n");
        write(input, "external/beta.csv", "name,value\nB,beta\n");

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(2, result.profiles);
        assertEquals(1, result.classes);
        assertEquals(2, result.rows);
        String tsv = read(output.resolve("com/example/MergedConstants.tsv"));
        assertTrue(tsv.contains("A\tString\talpha\t\n"));
        assertTrue(tsv.contains("B\tString\tbeta\t\n"));
        assertTrue(tsv.indexOf("# Import profile: alpha") < tsv.indexOf("# Import profile: beta"));

        writeProfile(input, "gamma.properties", ""
                + "id=gamma\n"
                + "source=external/gamma.csv\n"
                + "target=com/example/MergedConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/gamma.csv", "name,value\nA,duplicate\n");
        expectFailure(input, output, true, "duplicate constant name 'A'");
    }

    @Test
    public void supportsCustomAdapterClass() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "custom.properties", ""
                + "id=custom\n"
                + "format=" + PrefixAdapter.class.getName() + "\n"
                + "source=external/source.data\n"
                + "target=com/example/CustomConstants.tsv\n"
                + "custom.prefix=MY\n");
        write(input, "external/source.data", "not a CSV; the adapter owns the format\n");

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(1, result.rows);
        String tsv = read(output.resolve("com/example/CustomConstants.tsv"));
        assertTrue(tsv.contains("MY_ALPHA\tString\talpha\t\n"));
    }

    @Test
    public void cleanRemovesStaleGeneratedTsv() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "one.properties", ""
                + "id=one\n"
                + "source=external/one.csv\n"
                + "target=com/example/OneConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/one.csv", "name,value\nA,a\n");
        write(output, "com/example/StaleConstants.tsv",
                "name\ttype\tvalue\tstrFormat\nSTALE\tString\told\t\n");

        SourceConstantsImporter.run(input, output, false);
        assertTrue(Files.exists(output.resolve("com/example/StaleConstants.tsv")));
        SourceConstantsImporter.run(input, output, true);
        assertFalse(Files.exists(output.resolve("com/example/StaleConstants.tsv")));
        assertTrue(Files.exists(output.resolve("com/example/OneConstants.tsv")));
    }

    @Test
    public void supportsCommentPrefixAndEnforcesSourceContract() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        String profile = ""
                + "id=contract\n"
                + "source=external/contract.csv\n"
                + "target=com/example/ContractConstants.tsv\n"
                + "header=true\n"
                + "comment.prefix=#\n"
                + "expect.rows=2\n"
                + "expect.columns=2\n"
                + "header.required=name,value\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n";
        writeProfile(input, "contract.properties", profile);
        write(input, "external/contract.csv",
                "# leading comment\n"
                        + "name,value\n"
                        + "A,a\n"
                        + "# comment between records\n"
                        + "B,b\n");

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(2, result.rows);
        String tsv = read(output.resolve("com/example/ContractConstants.tsv"));
        assertTrue(tsv.contains("A\tString\ta\t\n"));
        assertTrue(tsv.contains("B\tString\tb\t\n"));

        writeProfile(input, "contract.properties", profile.replace("expect.rows=2", "expect.rows=3"));
        expectFailure(input, output, true, "expected 3 data rows but found 2");

        writeProfile(input, "contract.properties", profile.replace("expect.columns=2", "expect.columns=3"));
        expectFailure(input, output, true, "expected 3 columns in the header but found 2");

        writeProfile(input, "contract.properties", profile.replace("header.required=name,value", "header.required=missing"));
        expectFailure(input, output, true, "required header column 'missing' was not found");

        writeProfile(input, "contract.properties", ""
                + "id=contract\n"
                + "source=external/contract.csv\n"
                + "target=com/example/ContractConstants.tsv\n"
                + "header=false\n"
                + "comment.prefix=#\n"
                + "expect.rows=3\n"
                + "expect.columns=2\n"
                + "header.required=name\n"
                + "name.column=#0\n"
                + "value.column=#1\n"
                + "type=String\n");
        expectFailure(input, output, true, "header.required requires header=true");

        writeProfile(input, "contract.properties", profile);
        write(input, "external/contract.csv",
                "name,value\n"
                        + "A,a\n"
                        + "B\n");
        expectFailure(input, output, true, "expected 2 columns but found 1");
    }

    @Test
    public void commentPrefixDoesNotAffectQuotedMultilineValues() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "comments.properties", ""
                + "id=comments\n"
                + "source=external/comments.csv\n"
                + "target=com/example/CommentConstants.tsv\n"
                + "comment.prefix=#\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/comments.csv",
                "# comment before header\n"
                        + "name,value\n"
                        + "FIELD,\"line 1\n"
                        + "# not a comment\n"
                        + "line 3\"\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/CommentConstants.tsv"));
        assertTrue(tsv.contains("FIELD\tString\tline 1\\n# not a comment\\nline 3\t\n"));
    }

    @Test
    public void rejectsMalformedProfilesCsvAndValues() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=com/example/BadConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n"
                + "value.upper=true\n"
                + "value.lower=true\n");
        write(input, "external/bad.csv", "name,value\nA,a\n");
        expectFailure(input, output, true, "cannot both be true");

        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=com/example/BadConstants.tsv\n"
                + "header=true\n"
                + "name.colunm=name\n"
                + "value.column=value\n"
                + "type=String\n");
        expectFailure(input, output, true, "unknown option 'name.colunm'");

        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=com/example/BadConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/bad.csv", "name,value\nA,\"unterminated\n");
        expectFailure(input, output, true, "unterminated quoted field");

        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=com/example/BadConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n"
                + "row.filter.column=name\n"
                + "row.include=Z\n");
        write(input, "external/bad.csv", "name,value\nA,a\n");
        expectFailure(input, output, true, "was not found");

        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=../BadConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        expectFailure(input, output, true, "escapes its root");

        writeProfile(input, "bad.properties", ""
                + "id=bad\n"
                + "source=external/bad.csv\n"
                + "target=com/example/BadConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=int\n");
        write(input, "external/bad.csv", "name,value\nA,not-an-int\n");
        expectFailure(input, output, true, "invalid int value");
    }

    @Test
    public void rejectsDuplicateProfileIdsAndGeneratedStrCollisions() throws Exception {
        Path input = newFolder("source");
        Path output = newFolder("tsv");
        writeProfile(input, "a.properties", ""
                + "id=same\n"
                + "source=external/a.csv\n"
                + "target=com/example/AColumns.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        writeProfile(input, "b.properties", ""
                + "id=same\n"
                + "source=external/b.csv\n"
                + "target=com/example/BColumns.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type=String\n");
        write(input, "external/a.csv", "name,value\nA,a\n");
        write(input, "external/b.csv", "name,value\nB,b\n");
        expectFailure(input, output, true, "Duplicate profile id 'same'");

        deleteTree(input.resolve("profiles"));
        writeProfile(input, "collision.properties", ""
                + "id=collision\n"
                + "source=external/collision.csv\n"
                + "target=com/example/CollisionConstants.tsv\n"
                + "header=true\n"
                + "name.column=name\n"
                + "value.column=value\n"
                + "type.column=columnType\n"
                + "strFormat.column=format\n");
        write(input, "external/collision.csv",
                "name,value,columnType,format\nA_STR,text,String,\nA,1,int,dec\n");
        expectFailure(input, output, true, "duplicate generated constant name 'A_STR'");
    }

    private void expectFailure(Path input, Path output, boolean clean, String messagePart)
            throws Exception {
        try {
            SourceConstantsImporter.run(input, output, clean);
            fail("Expected GeneratorException containing: " + messagePart);
        } catch (GeneratorException e) {
            assertTrue("Unexpected message: " + e.getMessage(),
                    e.getMessage().contains(messagePart));
        }
    }

    private Path newFolder(String prefix) throws IOException {
        return temporary.newFolder(prefix + "-" + System.nanoTime()).toPath();
    }

    private static void writeProfile(Path root, String name, String content) throws IOException {
        write(root, "profiles/" + name, content);
    }

    private static void write(Path root, String relative, String content) throws IOException {
        Path file = root.resolve(relative);
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.write(file, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static void deleteTree(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        List<Path> paths = new ArrayList<Path>();
        try (java.util.stream.Stream<Path> stream = Files.walk(directory)) {
            stream.forEach(paths::add);
        }
        java.util.Collections.sort(paths, java.util.Collections.reverseOrder());
        for (Path path : paths) {
            Files.deleteIfExists(path);
        }
    }

    public static final class PrefixAdapter implements SourceFormatAdapter {
        @Override
        public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
            String prefix = profile.requiredOption("custom.prefix");
            return Arrays.asList(new SourceField(prefix + "_ALPHA", "String", "alpha", "", 0));
        }
    }
}
