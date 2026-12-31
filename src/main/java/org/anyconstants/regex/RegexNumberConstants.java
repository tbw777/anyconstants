// Generated from org/anyconstants/regex/RegexNumberConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.regex;

public final class RegexNumberConstants {
    private RegexNumberConstants() {}

    public static final String INTEGER = "^[+-]?\\d+$";
    public static final String INTEGER_POSITIVE = "^[1-9]\\d*$";
    public static final String INTEGER_NEGATIVE = "^-\\d+$";
    public static final String INTEGER_NON_ZERO = "^-?[1-9]\\d*$";
    public static final String DECIMAL = "^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$";
    public static final String DECIMAL_POSITIVE = "^\\+?(?:\\d+(?:\\.\\d*)?|\\.\\d+)$";
    public static final String DECIMAL_WITH_COMMA = "^[+-]?(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?$";
    public static final String SCIENTIFIC = "^[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)[eE][+-]?\\d+$";
    public static final String HEX = "^(?:0[xX])?[0-9a-fA-F]+$";
    public static final String OCTAL = "^(?:0[oO])?[0-7]+$";
    public static final String BINARY = "^(?:0[bB])?[01]+$";
    public static final String NUMBER_GROUPED = "^[+-]?\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?$";
    public static final String NUMBER_SPACE_GROUPED = "^[+-]?\\d{1,3}(?: \\d{3})*(?:\\.\\d+)?$";
    public static final String CURRENCY = "^[+-]?(?:\\p{Sc}\\s?)?(?:\\d{1,3}(?:,\\d{3})*|\\d+)(?:\\.\\d+)?$";
    public static final String PERCENTAGE = "^[+-]?(?:\\d+(?:\\.\\d+)?)%$";
    public static final String RANGE = "^\\d+\\s*-\\s*\\d+$";
    public static final String IP_PORT = "^(?:\\d{1,3}\\.){3}\\d{1,3}:\\d{1,5}$";
    public static final String VERSION = "^\\d+(?:\\.\\d+)+$";
    public static final String SEMVER = "^(?:0|[1-9]\\d*)\\.(?:0|[1-9]\\d*)\\.(?:0|[1-9]\\d*)(?:-[0-9A-Za-z.-]+)?(?:\\+[0-9A-Za-z.-]+)?$";
}
