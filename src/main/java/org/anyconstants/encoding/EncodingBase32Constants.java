// Generated from org/anyconstants/encoding/EncodingBase32Constants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.encoding;

public final class EncodingBase32Constants {
    private EncodingBase32Constants() {}

    public static final String ALPHABET_RFC4648 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    public static final String ALPHABET_HEX = "0123456789ABCDEFGHIJKLMNOPQRSTUV";
    public static final String ALPHABET_CROCKFORD = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    public static final String ALPHABET_ZBASE32 = "ybndrfg8ejkmcpqxot1uwisza345h769";
    public static final char PADDING = '=';
    public static final String PADDING_STR = "=";
    public static final String PREFIX_TOTP = "otpauth://totp/";
    public static final String PREFIX_HOTP = "otpauth://hotp/";
    public static final int BITS_PER_CHAR = 5;
    public static final int CHARS_PER_GROUP = 8;
    public static final int BYTES_PER_GROUP = 5;
}
