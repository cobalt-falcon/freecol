/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model.heraldry;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/** A renderable field with no dependency on nation, political status or output shape. */
public final class HeraldryDefinition {
    public final String id, division;
    public final List<String> colors;
    public final List<HeraldryCharge> charges;

    public HeraldryDefinition(String id, Properties properties) {
        HeraldryAttribution.validateId(id);
        this.id = id;
        division = properties.getProperty(id + ".division", "plain");
        HeraldryAttribution.validateId(division);
        colors = List.of(properties.getProperty(id + ".colors", "none").split(",", -1));
        if (colors.isEmpty() || colors.size() > 5) throw new IllegalArgumentException("Invalid field colors (1-5): " + id);
        Set<Integer> orders = new TreeSet<>();
        String fields = "resource|x|y|scale|width|height|rotation|spacingX|spacingY|mirror|stagger|arrangement|mask[12345]";
        boolean namedCharge = properties.containsKey(id + ".charge") || properties.containsKey(id + ".charge.resource");
        String prefix = id + ".charge.";
        for (String key : properties.stringPropertyNames()) if (key.startsWith(prefix)) {
            if (namedCharge && key.substring(prefix.length()).matches(fields)) continue;
            if (!key.substring(prefix.length()).matches("[0-9]+(\\.(resource|x|y|scale|width|height|rotation|spacingX|spacingY|mirror|stagger|arrangement|mask[12345]))?"))
                throw new IllegalArgumentException("Unknown charge property: " + key);
            String value = key.substring(prefix.length()).split("\\.")[0];
            int order = Integer.parseInt(value);
            if (order < 0 || order > 9999) throw new IllegalArgumentException("Invalid charge order");
            orders.add(order);
        }
        if (orders.size() > 64) throw new IllegalArgumentException("Too many charges: " + id);
        List<HeraldryCharge> result = new ArrayList<>();
        if (namedCharge) {
            if (!orders.isEmpty()) throw new IllegalArgumentException("Mixed named/numbered charges: " + id);
            result.add(new HeraldryCharge(properties, id + ".charge", 0));
        }
        for (int order : orders) result.add(new HeraldryCharge(properties, prefix + order, order));
        if (result.stream().mapToInt(c -> c.instances).sum() > 4096) throw new IllegalArgumentException("Definition has too many charge placements: " + id);
        for (String key : properties.stringPropertyNames()) if (!key.equals("tinctures") && HeraldryLibrary.definitionId(key).equals(id) && !key.startsWith(prefix)
            && !List.of(id + ".division", id + ".colors", id + ".deleted", id + ".charge").contains(key))
            throw new IllegalArgumentException("Unknown definition property: " + key);
        charges = List.copyOf(result);
    }
}
