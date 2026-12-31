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
 * Reads Unicode {@code Blocks.txt}. Each block becomes a pair of integer
 * constants {@code NAME_START} and {@code NAME_END}, inclusive.
 */
public final class UcdBlocksFormatAdapter implements SourceFormatAdapter {
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "ucd.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        boolean javaSafe = profile.booleanOption("ucd.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");
        String strFormat = profile.option("strFormat") == null ? "" : profile.option("strFormat");

        String[] lines = GeneratorFiles.readUtf8(sourceFile).split("\\r\\n|\\r|\\n", -1);
        List<Block> blocks = new ArrayList<Block>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int semicolon = line.indexOf(';');
            int dots = line.indexOf("..");
            if (semicolon <= 0 || dots < 0 || dots >= semicolon) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": expected 'START..END; Block Name'.");
            }
            String startText = line.substring(0, dots).trim();
            String endText = line.substring(dots + 2, semicolon).trim();
            String blockName = line.substring(semicolon + 1).trim();
            int start;
            int end;
            try {
                start = Integer.parseInt(startText, 16);
                end = Integer.parseInt(endText, 16);
            } catch (NumberFormatException e) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": invalid Unicode block range.");
            }
            if (start < 0 || end < start || end > Character.MAX_CODE_POINT) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": invalid Unicode block range " + startText + ".." + endText);
            }
            if (blockName.isEmpty()) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": Unicode block name is empty.");
            }
            blocks.add(new Block(start, end, blockName, i + 1));
        }
        SourceAdapterSupport.checkRows(profile, blocks.size());

        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        for (Block block : blocks) {
            String base = nameTransform.apply(block.name);
            add(profile, result, byName, base + "_START", block.start, strFormat,
                    block.line, javaSafe);
            add(profile, result, byName, base + "_END", block.end, strFormat,
                    block.line, javaSafe);
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static void add(SourceProfile profile, List<SourceField> result,
                            Map<String, SourceField> byName, String name, int value,
                            String strFormat, int line, boolean javaSafe) {
        name = SourceAdapterSupport.ensureIdentifier(name, javaSafe, profile,
                "Unicode block line " + line);
        if (byName.put(name, new SourceField(name, "int", Integer.toString(value), strFormat, line))
                != null) {
            throw new GeneratorException(profile.location()
                    + ": duplicate Unicode block constant name '" + name + "'.");
        }
        result.add(new SourceField(name, "int", Integer.toString(value), strFormat, line));
    }

    private static final class Block {
        final int start;
        final int end;
        final String name;
        final int line;

        Block(int start, int end, String name, int line) {
            this.start = start;
            this.end = end;
            this.name = name;
            this.line = line;
        }
    }
}
