// Generated from org/anyconstants/regex/RegexStringConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.regex;

public final class RegexStringConstants {
    private RegexStringConstants() {}

    public static final String WHITESPACE = "^\\s*$";
    public static final String NON_WHITESPACE = "\\S";
    public static final String NOT_BLANK = "^(?=.*\\S)[\\s\\S]*$";
    public static final String TRIMMED = "^\\S(?:[\\s\\S]*\\S)?$";
    public static final String WORD = "^\\w+$";
    public static final String WORD_WITH_SPACES = "^\\w+(?:\\s+\\w+)*$";
    public static final String ALPHANUMERIC = "^[A-Za-z0-9]+$";
    public static final String ALPHA = "^[A-Za-z]+$";
    public static final String DIGITS = "^[0-9]+$";
    public static final String LETTERS = "^[A-Za-z]+$";
    public static final String LETTERS_DIGITS = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d]+$";
    public static final String LOWERCASE = "^[a-z]+$";
    public static final String UPPERCASE = "^[A-Z]+$";
    public static final String MIXED_CASE = "^(?=.*[a-z])(?=.*[A-Z]).+$";
    public static final String ASCII = "^[\\x00-\\x7F]*$";
    public static final String PRINTABLE_ASCII = "^[\\x20-\\x7E]*$";
    public static final String NON_ASCII = "^[^\\x00-\\x7F]+$";
    public static final String CONTROL_CHARS = "^[\\x00-\\x1F\\x7F]*$";
    public static final String NON_PRINTABLE = "^[\\x00-\\x1F\\x7F-\\x9F]*$";
    public static final String HEX_STRING = "^[0-9a-fA-F]+$";
    public static final String BASE64_STRING = "^[A-Za-z0-9+/]*={0,2}$";
    public static final String BASE64_URL_SAFE_STRING = "^[A-Za-z0-9_-]*={0,2}$";
    public static final String LINE = "^[^\\r\\n]*$";
    public static final String MULTILINE = "(?s)^.*$";
    public static final String ANY = "^[\\s\\S]*$";
}
