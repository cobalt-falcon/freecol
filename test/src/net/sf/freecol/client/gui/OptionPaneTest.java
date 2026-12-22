/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import junit.framework.TestCase;
import net.sf.freecol.client.gui.plaf.FreeColOptionPaneUI;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.i18n.Messages;

/** Default Swing options must display translated labels and retain their return values. */
public class OptionPaneTest extends TestCase {
    private List<JButton> buttons(Container root) {
        List<JButton> result = new ArrayList<>();
        for (Component child : root.getComponents()) {
            if (child instanceof JButton) result.add((JButton)child);
            else if (child instanceof Container) result.addAll(buttons((Container)child));
        }
        return result;
    }
    private JOptionPane pane(int type, Object[] options) {
        JOptionPane pane = new JOptionPane("Discard unsaved heraldry changes?", JOptionPane.QUESTION_MESSAGE,
            type, null, options, null);
        pane.setUI((javax.swing.plaf.OptionPaneUI)FreeColOptionPaneUI.createUI(pane));
        return pane;
    }
    public void testDefaultLabelsAndReturnValues() throws Exception {
        FreeColDirectories.setDataDirectory("data"); Messages.loadMessageBundle(Locale.ENGLISH);
        SwingUtilities.invokeAndWait(() -> {
            int[] types = {JOptionPane.YES_NO_OPTION, JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.DEFAULT_OPTION};
            String[][] labels = {{"Yes", "No"}, {"Yes", "No", "Cancel"}, {"OK", "Cancel"}, {"OK"}};
            int[][] values = {{0, 1}, {0, 1, 2}, {0, 2}, {0}};
            for (int type = 0; type < types.length; type++) for (int index = 0; index < labels[type].length; index++) {
                JOptionPane pane = pane(types[type], null);
                List<JButton> buttons = buttons(pane);
                assertEquals(labels[type].length, buttons.size());
                // OK/Cancel may be reordered by the themed layout; select by label.
                String label = labels[type][index];
                JButton button = buttons.stream().filter(b -> label.equals(b.getText())).findFirst().orElseThrow();
                assertFalse(button.getText().contains("ButtonFactory"));
                button.doClick(0);
                assertEquals(values[type][index], pane.getValue());
            }
        });
    }
    public void testExplicitOptionsKeepTheirLabelsAndValues() throws Exception {
        FreeColDirectories.setDataDirectory("data"); Messages.loadMessageBundle(Locale.ENGLISH);
        SwingUtilities.invokeAndWait(() -> {
            Object[] choices = {"Keep editing", "Discard"};
            for (String label : new String[]{"Keep editing", "Discard"}) {
                JOptionPane pane = pane(JOptionPane.YES_NO_OPTION, choices);
                buttons(pane).stream().filter(b -> label.equals(b.getText())).findFirst().orElseThrow().doClick(0);
                assertEquals(label, pane.getValue());
            }
        });
    }
    public void testDutchDefaultLabels() throws Exception {
        FreeColDirectories.setDataDirectory("data"); Messages.loadMessageBundle(Locale.forLanguageTag("nl"));
        try {
            SwingUtilities.invokeAndWait(() -> assertEquals(List.of("Ja", "Nee"),
                buttons(pane(JOptionPane.YES_NO_OPTION, null)).stream().map(JButton::getText).collect(java.util.stream.Collectors.toList())));
        } finally { Messages.loadMessageBundle(Locale.ENGLISH); }
    }
}
