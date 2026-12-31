// Generated from org/anyconstants/regex/RegexWebConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.regex;

public final class RegexWebConstants {
    private RegexWebConstants() {}

    public static final String HTML_TAG = "<[^>]+>";
    public static final String HTML_OPEN_TAG = "<([a-zA-Z][a-zA-Z0-9]*)\\b[^>]*>";
    public static final String HTML_CLOSE_TAG = "</([a-zA-Z][a-zA-Z0-9]*)\\s*>";
    public static final String HTML_ATTRIBUTE = "([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s\"'=<>`]+))";
    public static final String CSS_HEX_COLOR_3 = "^#([0-9a-fA-F]{3})$";
    public static final String CSS_HEX_COLOR_4 = "^#([0-9a-fA-F]{4})$";
    public static final String CSS_HEX_COLOR_6 = "^#([0-9a-fA-F]{6})$";
    public static final String CSS_HEX_COLOR_8 = "^#([0-9a-fA-F]{8})$";
    public static final String CSS_HEX_COLOR = "^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$";
    public static final String CSS_IDENTIFIER = "-?[_a-zA-Z][_a-zA-Z0-9-]*";
    public static final String CSS_CLASS_SELECTOR = "\\.[A-Za-z_][A-Za-z0-9_-]*";
    public static final String JS_IDENTIFIER = "[$_\\p{L}][$_\\p{L}\\p{N}]*";
    public static final String JS_IDENTIFIER_ASCII = "[$_A-Za-z][$_A-Za-z0-9]*";
    public static final String HTML_ENTITY = "&(?:#\\d+|#x[0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);";
    public static final String BASE64 = "(?:[A-Za-z0-9+/]{4})*(?:[A-Za-z0-9+/]{2}==|[A-Za-z0-9+/]{3}=)?";
    public static final String BASE64_URL_SAFE = "(?:[A-Za-z0-9_-]{4})*(?:[A-Za-z0-9_-]{2}==|[A-Za-z0-9_-]{3}=)?";
    public static final String BASE64_DATA_URI = "^data:([\\w/+.-]+);base64,([A-Za-z0-9+/]*={0,2})$";
    public static final String HEX_COLOR = "^#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$";
    public static final String HEX_STRING = "^[0-9a-fA-F]+$";
    public static final String DATA_URI = "^data:([\\w/+.-]+)(?:;[\\w=.-]+)*(?:;base64)?,.*$";
}
