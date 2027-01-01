/* Copyright (C) 2002-2026 The FreeCol Team. GNU GPL version 2 or later. */
package net.sf.freecol.client.gui.dialog;

import java.text.ParseException;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import net.miginfocom.swing.MigLayout;

import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.panel.MigPanel;
import net.sf.freecol.client.gui.panel.Utility;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.Map;


/**
 * Ask for the latitudes of the north and south edge of the map, each as
 * degrees with north or south.
 */
public class MapLatitudeDialog extends FreeColDialog<int[]> {

    private final Edge north, south;


    /**
     * Create a MapLatitudeDialog.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     * @param frame The owner frame.
     */
    public MapLatitudeDialog(final FreeColClient freeColClient, JFrame frame) {
        super(freeColClient, frame);

        final Map map = freeColClient.getGame().getMap();
        final JPanel panel = new MigPanel(new MigLayout("wrap 3", "[][][]"));
        this.north = new Edge(panel, "mapLatitudeDialog.north", map.getMinimumLatitude());
        this.south = new Edge(panel, "mapLatitudeDialog.south", map.getMaximumLatitude());
        panel.setSize(panel.getPreferredSize());

        List<ChoiceItem<int[]>> c = choices();
        c.add(new ChoiceItem<>(Messages.message("ok"),
                               (int[])null).okOption().defaultOption());
        c.add(new ChoiceItem<>(Messages.message("cancel"),
                               (int[])null).cancelOption());
        initializeDialog(frame, DialogType.QUESTION, true, panel, null, c);
    }

    /**
     * Put two latitudes in order: north, which is negative, first, and
     * at least a degree apart.
     *
     * @param a The one latitude.
     * @param b The other latitude.
     * @return The latitudes of the north and the south edge.
     */
    static int[] order(int a, int b) {
        final int n = Math.min(a, b), s = Math.max(a, b);
        return (n < s) ? new int[] { n, s }
            : (n > -90) ? new int[] { n - 1, s } : new int[] { n, s + 1 };
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int[] getResponse() {
        return (options.get(0).equals(getValue()))
            ? order(this.north.get(), this.south.get()) : null;
    }


    /** The fields for one edge. */
    private static class Edge {

        private final JSpinner degrees;
        private final JComboBox<String> side;

        Edge(JPanel panel, String key, int latitude) {
            this.degrees = new JSpinner(new SpinnerNumberModel(
                Math.min(90, Math.abs(latitude)), 0, 90, 1));
            this.degrees.setName(key);
            this.side = new JComboBox<>(new String[] {
                Messages.message("mapLatitudeDialog.degreesNorth"),
                Messages.message("mapLatitudeDialog.degreesSouth") });
            this.side.setName(key + ".side");
            this.side.setSelectedIndex((latitude <= 0) ? 0 : 1);
            final JLabel label = Utility.localizedLabel(key);
            label.setLabelFor(this.degrees);
            panel.add(label);
            panel.add(this.degrees);
            panel.add(this.side);
        }

        int get() {
            try {
                this.degrees.commitEdit();
            } catch (ParseException pe) {
                // Not a number: keep the last good one
            }
            final int d = (Integer)this.degrees.getValue();
            return (this.side.getSelectedIndex() == 0) ? -d : d;
        }
    }
}
