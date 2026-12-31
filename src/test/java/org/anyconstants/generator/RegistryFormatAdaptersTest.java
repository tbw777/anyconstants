package org.anyconstants.generator;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class RegistryFormatAdaptersTest {
    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void importsSelectedIanaRegistryWithFilteringAndCollisionSuffixes() throws Exception {
        Path input = newFolder("iana");
        Path output = newFolder("iana-tsv");
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<registry xmlns=\"http://www.iana.org/assignments\" id=\"test-group\">\n"
                + "  <registry id=\"values\">\n"
                + "    <title>Test Values</title>\n"
                + "    <record><value>0x13,0x01</value><description>First Cipher</description>"
                + "<status>assigned</status></record>\n"
                + "    <record><value>0x13,0x02</value><description>First Cipher</description>"
                + "<status>assigned</status></record>\n"
                + "    <record><value>0x13,0x03</value><description>Third Cipher</description>"
                + "<status>assigned</status></record>\n"
                + "    <record><value>0x13,0x04-0x05</value><description>Range</description>"
                + "<status>assigned</status></record>\n"
                + "    <record><value>0x13,0x07</value><description>Unassigned Slot</description>"
                + "<status>assigned</status></record>\n"
                + "    <record><value>0x13,0x06</value><description>Reserved</description>"
                + "<status>reserved</status></record>\n"
                + "  </registry>\n"
                + "  <registry id=\"other\">\n"
                + "    <title>Other</title>\n"
                + "    <record><value>0</value><description>Wrong registry</description></record>\n"
                + "  </registry>\n"
                + "</registry>\n";
        write(input, "external/iana/values.xml", xml);
        writeProfile(input, "iana.properties", ""
                + "id=iana-test\n"
                + "format=" + IanaXmlFormatAdapter.class.getName() + "\n"
                + "source=external/iana/values.xml\n"
                + "target=com/example/TlsCipherSuiteConstants.tsv\n"
                + "iana.registry=values\n"
                + "iana.name.fields=description\n"
                + "iana.value.fields=value\n"
                + "iana.filter.field=status\n"
                + "iana.filter.include=assigned\n"
                + "iana.name.collision=suffix\n"
                + "iana.name.javaSafe=true\n"
                + "iana.name.skip.regex=(?i)^(?:reserved|unassigned)\n"
                + "type=int\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "expect.rows=6\n"
                + "expect.fields=3\n");

        SourceConstantsImporter.Result result = SourceConstantsImporter.run(input, output, true);
        assertEquals(3, result.rows);
        String tsv = read(output.resolve("com/example/TlsCipherSuiteConstants.tsv"));
        assertTrue(tsv.contains("FIRST_CIPHER\tint\t4865\t\n"));
        assertTrue(tsv.contains("FIRST_CIPHER_4866\tint\t4866\t\n"));
        assertTrue(tsv.contains("THIRD_CIPHER\tint\t4867\t\n"));
        assertFalse(tsv.contains("RANGE"));
        assertFalse(tsv.contains("RESERVED"));
        assertFalse(tsv.contains("WRONG_REGISTRY"));
    }

    @Test
    public void supportsSuffixedPortNamesAndEmptyProtocolFilter() throws Exception {
        Path input = newFolder("ports");
        Path output = newFolder("ports-tsv");
        String xml = "<registry xmlns=\"http://www.iana.org/assignments\""
                + " id=\"service-names-port-numbers\">\n"
                + "  <record><name>http</name><protocol>tcp</protocol>"
                + "<number>80</number><description>HTTP</description></record>\n"
                + "  <record><name>http-alt</name><protocol>tcp</protocol>"
                + "<number>8080</number><description>HTTP alternate</description></record>\n"
                + "  <record><name>http</name><protocol>udp</protocol>"
                + "<number>80</number><description>HTTP</description></record>\n"
                + "  <record><protocol>tcp</protocol><number>1</number>"
                + "<description>Reserved without a name</description></record>\n"
                + "  <record><name>reserved-range</name><protocol>tcp</protocol>"
                + "<number>2-3</number><description>Range</description></record>\n"
                + "  <record><name>other</name><protocol></protocol>"
                + "<number>6400</number><description>Other</description></record>\n"
                + "</registry>\n";
        write(input, "external/iana/ports.xml", xml);
        String common = ""
                + "format=" + IanaXmlFormatAdapter.class.getName() + "\n"
                + "source=external/iana/ports.xml\n"
                + "iana.registry=service-names-port-numbers\n"
                + "iana.name.fields=name\n"
                + "iana.value.fields=number\n"
                + "iana.name.require=true\n"
                + "iana.value.suffixNames=true\n"
                + "iana.name.javaSafe=true\n"
                + "iana.name.collision=skip\n"
                + "type=int\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "expect.rows=6\n";
        writeProfile(input, "ports-tcp.properties", ""
                + "id=ports-tcp\n" + common
                + "iana.filter.field=protocol\n"
                + "iana.filter.include=tcp\n"
                + "target=com/example/ServiceNameTcpPortConstants.tsv\n"
                + "expect.fields=2\n");
        writeProfile(input, "ports-empty.properties", ""
                + "id=ports-empty\n" + common
                + "iana.filter.field=protocol\n"
                + "iana.filter.include=(empty)\n"
                + "target=com/example/ServiceNameOtherPortConstants.tsv\n"
                + "expect.fields=1\n");

        SourceConstantsImporter.run(input, output, true);
        String tcp = read(output.resolve("com/example/ServiceNameTcpPortConstants.tsv"));
        assertTrue(tcp.contains("HTTP_80\tint\t80\t\n"));
        assertTrue(tcp.contains("HTTP_ALT_8080\tint\t8080\t\n"));
        assertFalse(tcp.contains("OTHER_6400"));
        assertFalse(tcp.contains("RESERVED_RANGE"));
        String other = read(output.resolve("com/example/ServiceNameOtherPortConstants.tsv"));
        assertTrue(other.contains("OTHER_6400\tint\t6400\t\n"));
    }

    @Test
    public void supportsExplicitLowerBoundForRangeValuedIanaRecords() throws Exception {
        Path input = newFolder("iana-range");
        Path output = newFolder("iana-range-tsv");
        write(input, "external/iana/frames.xml",
                "<registry xmlns=\"http://www.iana.org/assignments\" id=\"frames\">\n"
                        + "  <record><value>0x02-0x03</value><name>ACK</name></record>\n"
                        + "  <record><value>0x04</value><name>RESET_STREAM</name></record>\n"
                        + "  <record><value>0x08-0x0f</value><name>STREAM</name></record>\n"
                        + "</registry>\n");
        writeProfile(input, "frames.properties", ""
                + "id=frames\n"
                + "format=" + IanaXmlFormatAdapter.class.getName() + "\n"
                + "source=external/iana/frames.xml\n"
                + "target=com/example/QuicFrameTypeConstants.tsv\n"
                + "iana.registry=frames\n"
                + "iana.name.fields=name\n"
                + "iana.value.fields=value\n"
                + "iana.range.bound=lower\n"
                + "iana.name.javaSafe=true\n"
                + "type=int\n"
                + "name.upper=true\n"
                + "expect.rows=3\n"
                + "expect.fields=3\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/QuicFrameTypeConstants.tsv"));
        assertTrue(tsv.contains("ACK\tint\t2\t\n"));
        assertTrue(tsv.contains("RESET_STREAM\tint\t4\t\n"));
        assertTrue(tsv.contains("STREAM\tint\t8\t\n"));
    }

    @Test
    public void rejectsIanaFieldCountDriftAndDoctype() throws Exception {
        Path input = newFolder("iana-errors");
        Path output = newFolder("iana-errors-tsv");
        write(input, "external/iana/values.xml",
                "<registry xmlns=\"http://www.iana.org/assignments\" id=\"values\">\n"
                        + "  <record><value>1</value><description>One</description></record>\n"
                        + "</registry>\n");
        writeProfile(input, "bad-count.properties", ""
                + "id=bad-count\n"
                + "format=" + IanaXmlFormatAdapter.class.getName() + "\n"
                + "source=external/iana/values.xml\n"
                + "target=com/example/BadConstants.tsv\n"
                + "iana.registry=values\n"
                + "iana.name.fields=description\n"
                + "iana.value.fields=value\n"
                + "type=int\n"
                + "expect.fields=2\n");
        expectFailure(input, output, true, "expected 2 emitted constants but found 1");

        Path xxeInput = newFolder("iana-xxe");
        Path xxeOutput = newFolder("iana-xxe-tsv");
        write(xxeInput, "external/iana/xxe.xml",
                "<?xml version=\"1.0\"?>\n"
                        + "<!DOCTYPE registry [<!ENTITY x \"surprise\">]>\n"
                        + "<registry xmlns=\"http://www.iana.org/assignments\" id=\"values\">\n"
                        + "  <record><value>1</value><description>&x;</description></record>\n"
                        + "</registry>\n");
        writeProfile(xxeInput, "xxe.properties", ""
                + "id=xxe\n"
                + "format=" + IanaXmlFormatAdapter.class.getName() + "\n"
                + "source=external/iana/xxe.xml\n"
                + "target=com/example/XxeConstants.tsv\n"
                + "iana.registry=values\n"
                + "iana.name.fields=description\n"
                + "iana.value.fields=value\n"
                + "type=int\n");
        expectFailure(xxeInput, xxeOutput, true, "invalid IANA XML");
    }

    @Test
    public void importsLanguageSubtagRecordsByType() throws Exception {
        Path input = newFolder("bcp47");
        Path output = newFolder("bcp47-tsv");
        write(input, "external/iana/language-subtag-registry",
                "File-Date: 2026-12-29\n"
                        + "%%\n"
                        + "Type: language\n"
                        + "Subtag: aa\n"
                        + "Description: Afar\n"
                        + "%%\n"
                        + "Type: region\n"
                        + "Subtag: 001\n"
                        + "Description: World\n"
                        + "%%\n"
                        + "Type: region\n"
                        + "Subtag: QM..QZ\n"
                        + "Description: Private use\n"
                        + "%%\n"
                        + "Type: grandfathered\n"
                        + "Tag: en-GB-oed\n"
                        + "Description: Oxford English\n"
                        + "%%\n"
                        + "Type: redundant\n"
                        + "Tag: zh-yue\n"
                        + "Description: Cantonese\n");
        String common = ""
                + "format=" + LanguageSubtagFormatAdapter.class.getName() + "\n"
                + "source=external/iana/language-subtag-registry\n"
                + "subtag.name.javaSafe=true\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "expect.rows=5\n";
        writeProfile(input, "language.properties", ""
                + "id=language\n" + common
                + "subtag.type=language\n"
                + "value.lower=true\n"
                + "target=com/example/LanguageSubtagConstants.tsv\n"
                + "expect.fields=1\n");
        writeProfile(input, "region.properties", ""
                + "id=region\n" + common
                + "subtag.type=region\n"
                + "name.prefix=REGION_\n"
                + "target=com/example/RegionSubtagConstants.tsv\n"
                + "expect.fields=2\n");

        SourceConstantsImporter.run(input, output, true);
        String language = read(output.resolve("com/example/LanguageSubtagConstants.tsv"));
        assertTrue(language.contains("AA\tString\taa\t\n"));
        String region = read(output.resolve("com/example/RegionSubtagConstants.tsv"));
        assertTrue(region.contains("REGION_001\tString\t001\t\n"));
        assertTrue(region.contains("REGION_QM_QZ\tString\tQM..QZ\t\n"));
    }

    @Test
    public void combinesTzdbFilesDeduplicatesAndKeepsPlusMinusDistinct() throws Exception {
        Path input = newFolder("tzdb");
        Path output = newFolder("tzdb-tsv");
        write(input, "external/iana/tzdb/zone.tab",
                "# zone table\nAD\t+4230+00131\tEurope/Andorra\n");
        write(input, "external/iana/tzdb/zone1970.tab",
                "AD\t+4230+00131\tEurope/Andorra\n");
        write(input, "external/iana/tzdb/backward",
                "# links\nLink\tAmerica/New_York\tUS/Eastern\n");
        write(input, "external/iana/tzdb/etcetera",
                "Zone\tEtc/GMT-1\t-1\t-\t%z\nZone\tEtc/GMT+1\t1\t-\t%z\n");
        writeProfile(input, "zones.properties", ""
                + "id=zones\n"
                + "format=" + TzdbFormatAdapter.class.getName() + "\n"
                + "source=external/iana/tzdb/zone.tab\n"
                + "tzdb.extra.files=external/iana/tzdb/zone1970.tab,"
                + "external/iana/tzdb/backward,external/iana/tzdb/etcetera\n"
                + "target=com/example/TimeZoneConstants.tsv\n"
                + "tzdb.name.javaSafe=true\n"
                + "name.replace.1.regex=/\n"
                + "name.replace.1.with=_\n"
                + "name.replace.2.regex=[+]\n"
                + "name.replace.2.with=_PLUS_\n"
                + "name.replace.3.regex=[-]\n"
                + "name.replace.3.with=_MINUS_\n"
                + "name.upper=true\n"
                + "expect.rows=5\n"
                + "expect.fields=4\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/TimeZoneConstants.tsv"));
        assertTrue(tsv.contains("EUROPE_ANDORRA\tString\tEurope/Andorra\t\n"));
        assertTrue(tsv.contains("US_EASTERN\tString\tUS/Eastern\t\n"));
        assertTrue(tsv.contains("ETC_GMT_MINUS_1\tString\tEtc/GMT-1\t\n"));
        assertTrue(tsv.contains("ETC_GMT_PLUS_1\tString\tEtc/GMT+1\t\n"));
        assertEquals(4, countRows(tsv));
    }

    @Test
    public void importsUnicodeBlocksAsInclusiveHexRanges() throws Exception {
        Path input = newFolder("blocks");
        Path output = newFolder("blocks-tsv");
        write(input, "external/unicode/Blocks.txt",
                "# Blocks-16.0.0.txt\n"
                        + "0000..007F; Basic Latin\n"
                        + "0080..00FF; Latin-1 Supplement\n");
        writeProfile(input, "blocks.properties", ""
                + "id=blocks\n"
                + "format=" + UcdBlocksFormatAdapter.class.getName() + "\n"
                + "source=external/unicode/Blocks.txt\n"
                + "target=com/example/UnicodeBlockConstants.tsv\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "strFormat=hex\n"
                + "expect.rows=2\n"
                + "expect.fields=4\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/UnicodeBlockConstants.tsv"));
        assertTrue(tsv.contains("BASIC_LATIN_START\tint\t0\thex\n"));
        assertTrue(tsv.contains("BASIC_LATIN_END\tint\t127\thex\n"));
        assertTrue(tsv.contains("LATIN_1_SUPPLEMENT_START\tint\t128\thex\n"));

        Path java = newFolder("blocks-java");
        ConstantsGenerator.run(output, java, false);
        String generated = read(java.resolve("com/example/UnicodeBlockConstants.java"));
        assertTrue(generated.contains("public static final int BASIC_LATIN_END = 127;"));
        assertTrue(generated.contains("public static final String BASIC_LATIN_END_STR = \"0x7f\";"));
    }

    @Test
    public void importsUnicodePropertyAliasesForOneProperty() throws Exception {
        Path input = newFolder("aliases");
        Path output = newFolder("aliases-tsv");
        write(input, "external/unicode/PropertyValueAliases.txt",
                "# PropertyValueAliases-16.0.0.txt\n"
                        + "gc ; Lu ; Uppercase_Letter ; uppercase letter\n"
                        + "sc ; Latn ; Latin\n"
                        + "gc ; Ll ; Lowercase_Letter\n");
        writeProfile(input, "gc.properties", ""
                + "id=gc\n"
                + "format=" + UcdPropertyValueAliasesFormatAdapter.class.getName() + "\n"
                + "source=external/unicode/PropertyValueAliases.txt\n"
                + "target=com/example/UnicodeGeneralCategoryConstants.tsv\n"
                + "ucd.property=gc\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n"
                + "expect.rows=2\n"
                + "expect.fields=2\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/UnicodeGeneralCategoryConstants.tsv"));
        assertTrue(tsv.contains("UPPERCASE_LETTER\tString\tLu\t\n"));
        assertTrue(tsv.contains("LOWERCASE_LETTER\tString\tLl\t\n"));
        assertFalse(tsv.contains("LATIN"));
    }

    @Test
    public void importsCanonicalAndComponentEmojiWithCollisionSuffixes() throws Exception {
        Path input = newFolder("emoji");
        Path output = newFolder("emoji-tsv");
        write(input, "external/unicode/emoji-test.txt",
                "# emoji-test.txt\n"
                        + "1F600 ; fully-qualified # \uD83D\uDE00 E1.0 grinning face\n"
                        + "1F601 ; minimally-qualified # \uD83D\uDE01 E0.6 grinning face with big eyes\n"
                        + "0023 FE0F 20E3 ; fully-qualified # #\uFE0F\u20E3 E0.6 keycap: #\n"
                        + "002A FE0F 20E3 ; fully-qualified # *\uFE0F\u20E3 E2.0 keycap: *\n"
                        + "1F3FB ; component # \uD83C\uDFFB E1.0 light skin tone\n");
        String common = ""
                + "format=" + EmojiFormatAdapter.class.getName() + "\n"
                + "source=external/unicode/emoji-test.txt\n"
                + "emoji.name.javaSafe=true\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.replace.2.regex=^_+|_+$\n"
                + "name.replace.2.with=\n"
                + "name.upper=true\n";
        writeProfile(input, "emoji.properties", ""
                + "id=emoji\n" + common
                + "emoji.status=fully-qualified\n"
                + "name.prefix=EMOJI_\n"
                + "target=com/example/EmojiConstants.tsv\n"
                + "expect.rows=3\n"
                + "expect.fields=3\n");
        writeProfile(input, "component.properties", ""
                + "id=component\n" + common
                + "emoji.status=component\n"
                + "name.prefix=EMOJI_COMPONENT_\n"
                + "target=com/example/EmojiComponentConstants.tsv\n"
                + "expect.rows=1\n"
                + "expect.fields=1\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/EmojiConstants.tsv"));
        assertTrue(tsv.contains("EMOJI_GRINNING_FACE\tString\t\uD83D\uDE00\t\n"));
        assertTrue(tsv.contains("EMOJI_KEYCAP_0023_FE0F_20E3\tString\t#\uFE0F\u20E3\t\n"));
        assertTrue(tsv.contains("EMOJI_KEYCAP_002A_FE0F_20E3\tString\t*\uFE0F\u20E3\t\n"));
        assertFalse(tsv.contains("BIG_EYES"));
        String component = read(output.resolve("com/example/EmojiComponentConstants.tsv"));
        assertTrue(component.contains(
                "EMOJI_COMPONENT_LIGHT_SKIN_TONE\tString\t\uD83C\uDFFB\t\n"));

        Path java = newFolder("emoji-java");
        ConstantsGenerator.run(output, java, false);
        String generated = read(java.resolve("com/example/EmojiConstants.java"));
        assertTrue(generated.contains(
                "public static final String EMOJI_GRINNING_FACE = \"\\uD83D\\uDE00\";"));
    }

    @Test
    public void importsCldrKeySetsWithRequiredFieldFiltering() throws Exception {
        Path input = newFolder("cldr");
        Path output = newFolder("cldr-tsv");
        write(input, "external/cldr/core.json",
                "{\n"
                        + "  \"supplemental\": {\n"
                        + "    \"numberingSystems\": {\n"
                        + "      \"adlm\": {\"_digits\": \"0123456789\", \"_type\": \"numeric\"},\n"
                        + "      \"latn\": {\"_digits\": \"0123456789\", \"_type\": \"numeric\"}\n"
                        + "    }\n"
                        + "  },\n"
                        + "  \"main\": {\"en\": {\"units\": {\"long\": {\n"
                        + "    \"10p-1\": {\"unitPrefixPattern\": \"deci{0}\"},\n"
                        + "    \"length-meter\": {\"displayName\": \"meters\"},\n"
                        + "    \"duration-day\": {\"displayName\": \"days\"}\n"
                        + "  }}}}\n"
                        + "}\n");
        String common = ""
                + "format=" + JsonKeySetFormatAdapter.class.getName() + "\n"
                + "source=external/cldr/core.json\n"
                + "json.name.javaSafe=true\n"
                + "name.replace.1.regex=[^A-Za-z0-9]+\n"
                + "name.replace.1.with=_\n"
                + "name.upper=true\n";
        writeProfile(input, "scripts.properties", ""
                + "id=scripts\n" + common
                + "json.path=supplemental.numberingSystems\n"
                + "target=com/example/NumberingSystemConstants.tsv\n"
                + "expect.rows=2\n"
                + "expect.fields=2\n");
        writeProfile(input, "units.properties", ""
                + "id=units\n" + common
                + "json.path=main.en.units.long\n"
                + "json.require.field=displayName\n"
                + "target=com/example/MeasurementUnitConstants.tsv\n"
                + "expect.rows=3\n"
                + "expect.fields=2\n");

        SourceConstantsImporter.run(input, output, true);
        String numbering = read(output.resolve("com/example/NumberingSystemConstants.tsv"));
        assertTrue(numbering.contains("ADLM\tString\tadlm\t\n"));
        assertTrue(numbering.contains("LATN\tString\tlatn\t\n"));
        String units = read(output.resolve("com/example/MeasurementUnitConstants.tsv"));
        assertTrue(units.contains("LENGTH_METER\tString\tlength-meter\t\n"));
        assertTrue(units.contains("DURATION_DAY\tString\tduration-day\t\n"));
        assertFalse(units.contains("10P_1"));
    }

    @Test
    public void rejectsDuplicateOrMalformedJson() throws Exception {
        Path input = newFolder("json-bad");
        Path output = newFolder("json-bad-tsv");
        write(input, "external/cldr/duplicate.json",
                "{\"object\": {\"first\": {\"value\": 1}, \"first\": {\"value\": 2}}}");
        writeProfile(input, "duplicate.properties", ""
                + "id=duplicate\n"
                + "format=" + JsonKeySetFormatAdapter.class.getName() + "\n"
                + "source=external/cldr/duplicate.json\n"
                + "json.path=object\n"
                + "target=com/example/DuplicateConstants.tsv\n");
        expectFailure(input, output, true, "duplicate object key 'first'");

        Path malformedInput = newFolder("json-malformed");
        Path malformedOutput = newFolder("json-malformed-tsv");
        write(malformedInput, "external/cldr/malformed.json",
                "{\"object\": {\"first\": {\"value\": 1},}}");
        writeProfile(malformedInput, "malformed.properties", ""
                + "id=malformed\n"
                + "format=" + JsonKeySetFormatAdapter.class.getName() + "\n"
                + "source=external/cldr/malformed.json\n"
                + "json.path=object\n"
                + "target=com/example/MalformedConstants.tsv\n");
        expectFailure(malformedInput, malformedOutput, true, "invalid JSON");
    }

    @Test
    public void importsCldrCurrencyFractionsAsIntegerPairs() throws Exception {
        Path input = newFolder("currency");
        Path output = newFolder("currency-tsv");
        write(input, "external/cldr/currencyData.json",
                "{\"supplemental\": {\"currencyData\": {\"fractions\": {\n"
                        + "  \"USD\": {\"_digits\": \"2\", \"_rounding\": \"0\"},\n"
                        + "  \"JPY\": {\"_digits\": 0, \"_rounding\": 5}\n"
                        + "}}}}\n");
        writeProfile(input, "fractions.properties", ""
                + "id=fractions\n"
                + "format=" + CldrCurrencyFractionFormatAdapter.class.getName() + "\n"
                + "source=external/cldr/currencyData.json\n"
                + "json.path=supplemental.currencyData.fractions\n"
                + "target=com/example/CurrencyFractionConstants.tsv\n"
                + "name.upper=true\n"
                + "expect.rows=2\n"
                + "expect.fields=4\n");

        SourceConstantsImporter.run(input, output, true);
        String tsv = read(output.resolve("com/example/CurrencyFractionConstants.tsv"));
        assertTrue(tsv.contains("USD_DIGITS\tint\t2\t\n"));
        assertTrue(tsv.contains("USD_ROUNDING\tint\t0\t\n"));
        assertTrue(tsv.contains("JPY_DIGITS\tint\t0\t\n"));
        assertTrue(tsv.contains("JPY_ROUNDING\tint\t5\t\n"));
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

    private static int countRows(String tsv) {
        int count = 0;
        for (String line : tsv.split("\n")) {
            if (!line.isEmpty() && !line.startsWith("#") && !line.startsWith("name\t")) {
                count++;
            }
        }
        return count;
    }
}
