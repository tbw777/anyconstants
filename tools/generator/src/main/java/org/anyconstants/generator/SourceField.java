package org.anyconstants.generator;

/**
 * One normalized constant produced by a source adapter. Values are raw
 * logical values; the importer performs TSV escaping and validation.
 */
public final class SourceField {
    public final String name;
    public final String type;
    public final String value;
    public final String strFormat;
    public final int line;

    public SourceField(String name, String type, String value, String strFormat, int line) {
        this.name = name;
        this.type = type;
        this.value = value;
        this.strFormat = strFormat == null ? "" : strFormat;
        this.line = line;
    }
}
