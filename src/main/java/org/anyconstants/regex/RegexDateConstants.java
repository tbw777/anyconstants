// Generated from org/anyconstants/regex/RegexDateConstants.tsv by anyconstants generator. Do not edit.
package org.anyconstants.regex;

public final class RegexDateConstants {
    private RegexDateConstants() {}

    public static final String ISO_DATE = "^(?:\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01]))$";
    public static final String ISO_TIME = "^(?:[01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d(?:\\.\\d+)?)?$";
    public static final String ISO_DATETIME = "^\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])[T ](?:[01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d(?:\\.\\d+)?)?$";
    public static final String ISO_DATETIME_OFFSET = "^\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])[T ](?:[01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d(?:\\.\\d+)?)?(?:Z|[+-](?:[01]\\d|2[0-3]):[0-5]\\d)$";
    public static final String ISO_DATETIME_UTC = "^\\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\\d|3[01])[T ](?:[01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d(?:\\.\\d+)?)?Z$";
    public static final String RFC_1123 = "^(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun), \\d{1,2} (?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) \\d{4} \\d{2}:\\d{2}:\\d{2} GMT$";
    public static final String RFC_850 = "^(?:Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday), \\d{2}-(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)-\\d{2} \\d{2}:\\d{2}:\\d{2} GMT$";
    public static final String ASCTIME = "^(?:Mon|Tue|Wed|Thu|Fri|Sat|Sun) (?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) [ 0-3]?\\d \\d{2}:\\d{2}:\\d{2} \\d{4}$";
    public static final String TIME_24H = "^(?:[01]\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?$";
    public static final String TIME_12H = "^(?:0?[1-9]|1[0-2]):[0-5]\\d(?::[0-5]\\d)?\\s*(?:[AaPp][Mm])$";
    public static final String DATE_US = "^(?:0?[1-9]|1[0-2])/(?:0?[1-9]|[12]\\d|3[01])/\\d{4}$";
    public static final String DATE_EU = "^(?:0?[1-9]|[12]\\d|3[01])/(?:0?[1-9]|1[0-2])/\\d{4}$";
    public static final String YEAR = "^\\d{4}$";
    public static final String MONTH = "^(?:0?[1-9]|1[0-2])$";
    public static final String DAY = "^(?:0?[1-9]|[12]\\d|3[01])$";
}
