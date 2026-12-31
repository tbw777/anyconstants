package org.anyconstants.generator;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads {@code emoji-test.txt} published by Unicode and emits the selected
 * status (canonical fully-qualified sequences by default) as String constants.
 */
public final class EmojiFormatAdapter implements SourceFormatAdapter {
    private static final Pattern COMMENT = Pattern.compile(
            "^#\\s+\\S+\\s+E[0-9.]+\\s+(.+?)\\s*$");
    private static final Pattern SEQUENCE = Pattern.compile(
            "[0-9A-Fa-f]{4,6}(?: [0-9A-Fa-f]{4,6})*");
    private static final Set<String> OPTIONS = new HashSet<String>(Arrays.asList(
            "emoji.status", "emoji.name.javaSafe"));

    @Override
    public List<SourceField> read(SourceProfile profile, Path sourceFile) throws IOException {
        SourceAdapterSupport.validateOptions(profile, OPTIONS);
        String status = profile.option("emoji.status") == null
                ? "fully-qualified" : profile.option("emoji.status").trim();
        if (status.isEmpty()) {
            throw new GeneratorException(profile.location() + ": emoji.status must not be empty.");
        }
        boolean javaSafe = profile.booleanOption("emoji.name.javaSafe", false);
        FieldTransform nameTransform = FieldTransform.parse(profile, "name");

        String[] lines = GeneratorFiles.readUtf8(sourceFile).split("\\r\\n|\\r|\\n", -1);
        List<Emoji> emojis = new ArrayList<Emoji>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().isEmpty() || line.startsWith("#")) {
                continue;
            }
            int semicolon = line.indexOf(';');
            if (semicolon <= 0) {
                continue;
            }
            String sequence = line.substring(0, semicolon).trim();
            String remainder = line.substring(semicolon + 1);
            int hash = remainder.indexOf('#');
            if (hash < 0) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": emoji record has no comment.");
            }
            String recordStatus = remainder.substring(0, hash).trim();
            if (!status.equals(recordStatus)) {
                continue;
            }
            if (!SEQUENCE.matcher(sequence).matches()) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": invalid emoji code-point sequence '" + sequence + "'.");
            }
            String value = sequence(profile, sequence, i + 1);
            Matcher comment = COMMENT.matcher(remainder.substring(hash));
            if (!comment.matches()) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + (i + 1) + ": unrecognized emoji comment.");
            }
            emojis.add(new Emoji(value, comment.group(1).trim(), sequence, i + 1));
        }
        SourceAdapterSupport.checkRows(profile, emojis.size());

        Map<String, List<Emoji>> groups = new LinkedHashMap<String, List<Emoji>>();
        for (Emoji emoji : emojis) {
            String base = nameTransform.apply(emoji.name);
            emoji.baseName = SourceAdapterSupport.ensureIdentifier(base, javaSafe, profile,
                    "emoji line " + emoji.line);
            List<Emoji> group = groups.get(emoji.baseName);
            if (group == null) {
                group = new ArrayList<Emoji>();
                groups.put(emoji.baseName, group);
            }
            group.add(emoji);
        }

        Set<String> ambiguousBases = new HashSet<String>();
        for (Map.Entry<String, List<Emoji>> group : groups.entrySet()) {
            Set<String> values = new HashSet<String>();
            for (Emoji emoji : group.getValue()) {
                values.add(emoji.value);
            }
            if (values.size() > 1) {
                ambiguousBases.add(group.getKey());
            }
        }

        List<SourceField> result = new ArrayList<SourceField>();
        Map<String, SourceField> byName = new LinkedHashMap<String, SourceField>();
        Set<String> seenValues = new HashSet<String>();
        for (Emoji emoji : emojis) {
            String name = emoji.baseName;
            if (ambiguousBases.contains(name)) {
                name = name + "_" + emoji.sequence.replace(' ', '_');
            }
            if (!seenValues.add(emoji.baseName + "\u0000" + emoji.value)) {
                continue;
            }
            SourceField field = new SourceField(name, "String", emoji.value, "", emoji.line);
            SourceField previous = byName.get(name);
            if (previous != null) {
                if (previous.value.equals(field.value)) {
                    continue;
                }
                throw new GeneratorException(profile.location()
                        + ": duplicate emoji constant name '" + name + "' at line "
                        + emoji.line + ".");
            }
            byName.put(name, field);
            result.add(field);
        }
        if (result.isEmpty()) {
            throw new GeneratorException(profile.location()
                    + ": emoji status '" + status + "' produced no constants.");
        }
        SourceAdapterSupport.checkFields(profile, result.size());
        return result;
    }

    private static String sequence(SourceProfile profile, String sequence, int line) {
        StringBuilder value = new StringBuilder();
        for (String token : sequence.split(" ")) {
            int codePoint = Integer.parseInt(token, 16);
            if (!Character.isValidCodePoint(codePoint)
                    || codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE) {
                throw new GeneratorException(profile.location() + ": " + profile.source() + ":"
                        + line + ": invalid Unicode code point U+"
                        + token.toUpperCase(Locale.ROOT));
            }
            value.append(Character.toChars(codePoint));
        }
        return value.toString();
    }

    private static final class Emoji {
        final String value;
        final String name;
        final String sequence;
        final int line;
        String baseName;

        Emoji(String value, String name, String sequence, int line) {
            this.value = value;
            this.name = name;
            this.sequence = sequence;
            this.line = line;
        }
    }
}
