package org.anyconstants.generator;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shared validation and naming helpers for non-tabular source adapters.
 */
final class SourceAdapterSupport {
    private static final Set<String> BASE_OPTIONS = new HashSet<String>(Arrays.asList(
            "id", "source", "target", "format", "type", "strFormat",
            "source.title", "source.url", "source.license", "source.note",
            "expect.rows", "expect.fields"));
    private static final Pattern TRANSFORM_KEY = Pattern.compile(
            "^(name|value)\\.(trim|lower|upper|prefix|suffix|replace\\.[0-9]+\\.(regex|with))$");

    private SourceAdapterSupport() {
    }

    static void validateOptions(SourceProfile profile, Set<String> adapterOptions) {
        for (String key : profile.options().keySet()) {
            if (BASE_OPTIONS.contains(key) || adapterOptions.contains(key)
                    || TRANSFORM_KEY.matcher(key).matches()) {
                continue;
            }
            throw new GeneratorException(profile.location() + ": unknown option '" + key + "'.");
        }
    }

    static String requireNonEmpty(SourceProfile profile, String option) {
        String value = profile.requiredOption(option);
        if (value.isEmpty()) {
            throw new GeneratorException(profile.location() + ": option '" + option
                    + "' must not be empty.");
        }
        return value;
    }

    static int intOption(SourceProfile profile, String option, int defaultValue) {
        int value = profile.intOption(option, defaultValue);
        if (value < 0) {
            throw new GeneratorException(profile.location() + ": option '" + option
                    + "' must not be negative.");
        }
        return value;
    }

    static void checkRows(SourceProfile profile, int actual) {
        checkCount(profile, "expect.rows", "source records", actual);
    }

    static void checkFields(SourceProfile profile, int actual) {
        checkCount(profile, "expect.fields", "emitted constants", actual);
    }

    private static void checkCount(SourceProfile profile, String option, String what, int actual) {
        if (!profile.hasOption(option)) {
            return;
        }
        int expected = intOption(profile, option, -1);
        if (actual != expected) {
            throw new GeneratorException(profile.location() + ": option '" + option
                    + "' expected " + expected + " " + what + " but found " + actual + ".");
        }
    }

    static String ensureIdentifier(String value, boolean javaSafe, SourceProfile profile,
                                   String sourceLocation) {
        if (value == null || value.isEmpty()) {
            throw new GeneratorException(profile.location() + ": source entry " + sourceLocation
                    + " has an empty constant name.");
        }
        String result = value;
        if (!Character.isJavaIdentifierStart(result.charAt(0))) {
            if (!javaSafe) {
                throw new GeneratorException(profile.location() + ": source entry " + sourceLocation
                        + " produces invalid constant name '" + result
                        + "'; normalize it with name.* or set iana.name.javaSafe=true.");
            }
            result = "VALUE_" + result;
        }
        ConstantsGenerator.validateIdentifier(result, "constant name",
                profile.location() + ": source entry " + sourceLocation);
        return result;
    }

    static String identifierSuffix(String value) {
        StringBuilder result = new StringBuilder(value.length());
        boolean separator = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) {
                if (separator && result.length() > 0) {
                    result.append('_');
                }
                result.append(Character.toUpperCase(c));
                separator = false;
            } else {
                separator = true;
            }
        }
        return result.length() == 0 ? "VALUE" : result.toString();
    }

    static String collapseWhitespace(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("\\s+", " ");
    }
}
