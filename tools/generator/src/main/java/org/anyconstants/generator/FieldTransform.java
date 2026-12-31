package org.anyconstants.generator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Ordered value transformation for one source field: trim, numbered regex
 * replacements, case conversion, then prefix/suffix.
 */
final class FieldTransform {
    private final boolean trim;
    private final List<Replacement> replacements;
    private final boolean lower;
    private final boolean upper;
    private final String prefix;
    private final String suffix;

    private FieldTransform(boolean trim, List<Replacement> replacements, boolean lower,
                           boolean upper, String prefix, String suffix) {
        this.trim = trim;
        this.replacements = replacements;
        this.lower = lower;
        this.upper = upper;
        this.prefix = prefix;
        this.suffix = suffix;
    }

    static FieldTransform parse(SourceProfile profile, String field) {
        final String keyPrefix = field + ".";
        final boolean trim = profile.booleanOption(keyPrefix + "trim", false);
        final boolean lower = profile.booleanOption(keyPrefix + "lower", false);
        final boolean upper = profile.booleanOption(keyPrefix + "upper", false);
        if (lower && upper) {
            throw new GeneratorException(profile.location() + ": options '" + field
                    + ".lower' and '" + field + ".upper' cannot both be true.");
        }
        final String prefix = profile.option(keyPrefix + "prefix") == null
                ? "" : profile.option(keyPrefix + "prefix");
        final String suffix = profile.option(keyPrefix + "suffix") == null
                ? "" : profile.option(keyPrefix + "suffix");

        Map<Integer, String[]> byIndex = new TreeMap<Integer, String[]>();
        Pattern keyPattern = Pattern.compile("^" + Pattern.quote(keyPrefix)
                + "replace\\.([0-9]+)\\.(regex|with)$");
        for (Map.Entry<String, String> entry : profile.options().entrySet()) {
            Matcher matcher = keyPattern.matcher(entry.getKey());
            if (!matcher.matches()) {
                continue;
            }
            int index;
            try {
                index = Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException e) {
                throw new GeneratorException(profile.location() + ": invalid replacement index in '"
                        + entry.getKey() + "'.");
            }
            if (index < 1) {
                throw new GeneratorException(profile.location() + ": replacement index must be >= 1: '"
                        + entry.getKey() + "'.");
            }
            String[] pair = byIndex.get(index);
            if (pair == null) {
                pair = new String[2];
                byIndex.put(index, pair);
            }
            if ("regex".equals(matcher.group(2))) {
                pair[0] = entry.getValue();
            } else {
                pair[1] = entry.getValue();
            }
        }

        List<Replacement> replacements = new ArrayList<Replacement>();
        for (Map.Entry<Integer, String[]> entry : byIndex.entrySet()) {
            String regex = entry.getValue()[0];
            String replacement = entry.getValue()[1];
            if (regex == null || replacement == null) {
                throw new GeneratorException(profile.location() + ": option '" + keyPrefix
                        + "replace." + entry.getKey() + "' must define both .regex and .with.");
            }
            try {
                replacements.add(new Replacement(Pattern.compile(regex), replacement));
            } catch (PatternSyntaxException e) {
                throw new GeneratorException(profile.location() + ": invalid regex for '"
                        + keyPrefix + "replace." + entry.getKey() + ".regex': "
                        + e.getDescription());
            }
        }
        return new FieldTransform(trim, replacements, lower, upper, prefix, suffix);
    }

    String apply(String value) {
        String result = value;
        if (trim) {
            result = result.trim();
        }
        for (Replacement replacement : replacements) {
            result = replacement.pattern.matcher(result).replaceAll(replacement.replacement);
        }
        if (lower) {
            result = result.toLowerCase(Locale.ROOT);
        } else if (upper) {
            result = result.toUpperCase(Locale.ROOT);
        }
        return prefix + result + suffix;
    }

    private static final class Replacement {
        final Pattern pattern;
        final String replacement;

        Replacement(Pattern pattern, String replacement) {
            this.pattern = pattern;
            this.replacement = replacement;
        }
    }
}
