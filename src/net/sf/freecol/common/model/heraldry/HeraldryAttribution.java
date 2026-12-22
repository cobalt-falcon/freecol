/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model.heraldry;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.xml.stream.XMLStreamException;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;

/** Immutable references only: shared by flags, arms, saves and network messages. */
public final class HeraldryAttribution {
    public enum Style {
        PLAIN("plain", 1), PER_PALE("perPale", 2), PER_FESS("perFess", 2), QUARTERED("quartered", 4);
        public final String id;
        public final int fields;
        Style(String id, int fields) { this.id = id; this.fields = fields; }
        public static Style parse(String id) {
            for (Style style : values()) if (style.id.equals(id)) return style;
            throw new IllegalArgumentException("Unknown heraldic composition: " + id);
        }
        @Override public String toString() { return id; }
    }
    private final Style style;
    private final List<String> fields;

    public HeraldryAttribution(Style style, List<String> fields) {
        this.style = Objects.requireNonNull(style);
        if (fields.size() != style.fields) throw new IllegalArgumentException("Wrong heraldic field count");
        for (String id : fields) validateId(id);
        this.fields = List.copyOf(fields);
    }
    public HeraldryAttribution(Style style, String... fields) { this(style, Arrays.asList(fields)); }
    public static void validateId(String id) {
        if (id == null || id.length() > 96 || !id.matches("[A-Za-z][A-Za-z0-9_-]*(\\.[A-Za-z][A-Za-z0-9_-]*)*"))
            throw new IllegalArgumentException("Invalid heraldic identifier: " + id);
    }
    public Style getStyle() { return style; }
    public List<String> getFields() { return fields; }

    public String canonicalKey() {
        // Equal identifiers still denote independent fields, each with its own charges.
        return style.id + ":" + String.join(",", fields);
    }
    public static HeraldryAttribution parse(String value) {
        if (value == null || value.length() > 420) throw new IllegalArgumentException("Invalid heraldic attribution");
        int colon = value.indexOf(':');
        if (colon < 1) throw new IllegalArgumentException("Missing heraldic style");
        return new HeraldryAttribution(Style.parse(value.substring(0, colon)), value.substring(colon + 1).split(",", -1));
    }
    public void writeTo(FreeColXMLWriter out, String tag) throws XMLStreamException {
        out.writeStartElement(tag);
        out.writeAttribute("style", style.id);
        for (int i = 0; i < fields.size(); i++) out.writeAttribute("field" + (i + 1), fields.get(i));
        out.writeEndElement();
    }
    public static HeraldryAttribution readFrom(FreeColXMLReader in) throws XMLStreamException {
        String tag = in.getLocalName();
        try {
            Style style = Style.parse(in.getAttribute("style", "plain"));
            String[] fields = new String[style.fields];
            for (int i = 0; i < fields.length; i++) fields[i] = in.getAttribute("field" + (i + 1), (String)null);
            return new HeraldryAttribution(style, fields);
        } finally {
            // Even invalid saved attributes consume their element, so Player can
            // warn/default them. Genuine malformed XML still raises XMLStreamException.
            in.closeTag(tag);
        }
    }
    @Override public boolean equals(Object other) {
        return other instanceof HeraldryAttribution && canonicalKey().equals(((HeraldryAttribution)other).canonicalKey());
    }
    @Override public int hashCode() { return canonicalKey().hashCode(); }
    @Override public String toString() { return canonicalKey(); }
}
