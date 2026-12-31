package org.anyconstants.generator;

import java.math.BigDecimal;
import java.util.Map;

final class JsonSupport {
    private JsonSupport() {
    }

    static Object path(Map<String, Object> root, String path, SourceProfile profile) {
        if (path == null || path.isEmpty()) {
            throw new GeneratorException(profile.location() + ": json.path must not be empty.");
        }
        Object current = root;
        StringBuilder traversed = new StringBuilder();
        for (String segment : path.split("\\.", -1)) {
            if (segment.isEmpty()) {
                throw new GeneratorException(profile.location()
                        + ": json.path contains an empty segment: '" + path + "'.");
            }
            if (traversed.length() > 0) {
                traversed.append('.');
            }
            traversed.append(segment);
            if (!(current instanceof Map)) {
                throw new GeneratorException(profile.location() + ": JSON path '" + traversed
                        + "' is not an object in " + profile.source() + ".");
            }
            Map<?, ?> object = (Map<?, ?>) current;
            if (!object.containsKey(segment)) {
                throw new GeneratorException(profile.location() + ": JSON path '" + traversed
                        + "' does not exist in " + profile.source() + ".");
            }
            current = object.get(segment);
        }
        return current;
    }

    static Map<String, Object> object(Object value, SourceProfile profile, String path) {
        if (!(value instanceof Map)) {
            throw new GeneratorException(profile.location() + ": JSON path '" + path
                    + "' must contain an object in " + profile.source() + ".");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) value;
        return result;
    }

    static String string(Object value, SourceProfile profile, String path) {
        if (!(value instanceof String)) {
            throw new GeneratorException(profile.location() + ": JSON path '" + path
                    + "' must contain a string in " + profile.source() + ".");
        }
        return (String) value;
    }

    static int integer(Object value, SourceProfile profile, String path) {
        if (value instanceof BigDecimal) {
            try {
                return ((BigDecimal) value).intValueExact();
            } catch (ArithmeticException e) {
                throw new GeneratorException(profile.location() + ": JSON value at '" + path
                        + "' is not a 32-bit integer.");
            }
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException e) {
                throw new GeneratorException(profile.location() + ": JSON value at '" + path
                        + "' is not a decimal integer.");
            }
        }
        throw new GeneratorException(profile.location() + ": JSON value at '" + path
                + "' must be an integer in " + profile.source() + ".");
    }
}
