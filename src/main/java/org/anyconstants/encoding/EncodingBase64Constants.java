// Generated from org/anyconstants/encoding/EncodingBase64Constants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.encoding;

public final class EncodingBase64Constants {
    private EncodingBase64Constants() {}

    public static final String ALPHABET_STANDARD = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    public static final String ALPHABET_URL_SAFE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    public static final String ALPHABET_MIME = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    public static final char PADDING = '=';
    public static final String PADDING_STR = "=";
    public static final String PREFIX_DATA_URI = "data:";
    public static final String PREFIX_DATA_URI_BASE64 = "data:;base64,";
    public static final String PREFIX_BASIC_AUTH = "Basic ";
    public static final String PREFIX_BEARER = "Bearer ";
    public static final int BITS_PER_CHAR = 6;
    public static final int CHARS_PER_GROUP = 4;
    public static final int BYTES_PER_GROUP = 3;
}
