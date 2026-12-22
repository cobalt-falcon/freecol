/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.resources.SVGImageResource;

/** SVG files own both the clipping contour and the independent nominal layout. */
final class HeraldryMasks {
    private static final Map<String,Shape> shapes = new HashMap<>();
    private static long version = -1;
    private static String data = "";
    private HeraldryMasks() {}

    private static synchronized Shape source(String id) {
        String directory = FreeColDirectories.getBaseDirectory().getAbsolutePath();
        if (version != ResourceManager.getResourceVersion() || !directory.equals(data)) {
            shapes.clear(); version = ResourceManager.getResourceVersion(); data = directory;
        }
        return shapes.computeIfAbsent(id, key -> {
            var image = ResourceManager.getImageResource("image.heraldry.mask." + key, false);
            if (image == null) {
                String name=key.equals("shield_shape")?"shield_shape_mask":key+"_mask";
                Path file = Path.of(directory,"graphics","heraldry",name+".svg");
                image = new SVGImageResource(file.toString(),file.toUri());
            }
            if (!(image instanceof SVGImageResource)) throw new IllegalArgumentException("Heraldry mask must be an SVG: "+key);
            java.awt.Dimension expected = new java.awt.Dimension(key.equals("flag") ? 750 : 500,500);
            if (!expected.equals(image.getImageSize())) throw new IllegalArgumentException("Heraldry mask must be "+expected.width+"x500: "+image.getResourceLocator());
            Shape shape=((SVGImageResource)image).fieldShape();
            if(shape.getBounds2D().isEmpty())throw new IllegalArgumentException("Empty heraldry mask: "+image.getResourceLocator());
            return shape;
        });
    }
    static Shape shape(HeraldryRenderer.Form form,int width,int height) {
        return transform(form,width,height).createTransformedShape(source(form==HeraldryRenderer.Form.FLAG?"flag":"shield"));
    }
    /** A transform reference only: never use this rectangle for final clipping. */
    static Rectangle2D layout(HeraldryRenderer.Form form,int width,int height) {
        Shape source=source(form==HeraldryRenderer.Form.FLAG?"flag":"shield_shape");
        return transform(form,width,height).createTransformedShape(source).getBounds2D();
    }
    /** Shared 500-unit SVG mapping for divisions, splits and ordinaries. */
    static AffineTransform fieldTransform(Rectangle2D target) {
        AffineTransform result=AffineTransform.getTranslateInstance(target.getX(),target.getY());
        result.scale(target.getWidth()/500,target.getHeight()/500);return result;
    }
    static AffineTransform transform(HeraldryRenderer.Form form,int width,int height) {
        Rectangle2D bounds=source(form==HeraldryRenderer.Form.FLAG?"flag":"shield").getBounds2D();
        double scale=Math.min(width/bounds.getWidth(),height/bounds.getHeight());
        double viewportWidth=form==HeraldryRenderer.Form.FLAG?750:500;
        AffineTransform result=AffineTransform.getTranslateInstance((width-viewportWidth*scale)/2,(height-500*scale)/2);
        result.scale(scale,scale);return result;
    }
}
