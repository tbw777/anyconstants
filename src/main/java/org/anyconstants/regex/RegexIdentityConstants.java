// Generated from org/anyconstants/regex/RegexIdentityConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.regex;

public final class RegexIdentityConstants {
    private RegexIdentityConstants() {}

    public static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$";
    public static final String UUID_V1 = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-1[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$";
    public static final String UUID_V4 = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$";
    public static final String UUID_COMPACT = "^[0-9a-fA-F]{32}$";
    public static final String EMAIL = "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$";
    public static final String EMAIL_SIMPLE = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$";
    public static final String PHONE_E164 = "^\\+[1-9]\\d{1,14}$";
    public static final String PHONE_INTERNATIONAL = "^\\+?[0-9 .\\-()]{7,20}$";
    public static final String USERNAME = "^[A-Za-z0-9._-]{3,32}$";
    public static final String USERNAME_STRICT = "^[A-Za-z][A-Za-z0-9_]{2,31}$";
    public static final String SLUG = "^[a-z0-9]+(?:-[a-z0-9]+)*$";
    public static final String PASSWORD = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$";
    public static final String PASSWORD_SIMPLE = "^[A-Za-z0-9]{6,}$";
    public static final String IMEI = "^\\d{15}$";
    public static final String ISBN_10 = "^(?:\\d{9}[\\dXx])$";
    public static final String ISBN_13 = "^(?:97[89]\\d{10})$";
}
