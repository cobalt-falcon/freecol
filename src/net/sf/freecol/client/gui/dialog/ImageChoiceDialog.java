/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.dialog;

import java.util.Collections;
import java.util.List;
import javax.swing.JFrame;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.panel.ImageChoicePanel;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.model.StringTemplate;


/**
 * Choose one thing from a grid of pictures with names, as the unit
 * type dialog does for units.
 *
 * @param <T> The type of the things to choose from.
 */
public final class ImageChoiceDialog<T> extends FreeColDialog<T> {

    private T selected;


    public ImageChoiceDialog(FreeColClient client, JFrame frame,
                             StringTemplate prompt, List<ChoiceItem<T>> choices) {
        super(client, frame);
        ChoiceItem<T> cancel = new ChoiceItem<T>(Messages.message("cancel"), null)
            .cancelOption().defaultOption();
        ImageChoicePanel<T> panel = new ImageChoicePanel<>(prompt, choices,
            client.getGUI().getMapViewDimension(), object -> {
                selected = object;
                setValue(cancel);
            });
        initializeDialog(frame, DialogType.PLAIN, true, panel, null,
            Collections.singletonList(cancel));
    }

    @Override
    public T getResponse() {
        if (!responded()) return null;
        getValue();
        return selected;
    }
}
