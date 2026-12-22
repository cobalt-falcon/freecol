/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.AlphaComposite;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import com.github.weisj.jsvg.SVGRenderingHints;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.resources.SVGImageResource;

/** One flat-composition renderer; cloth, crown frames and shadows are presentation layers. */
public final class HeraldryRenderer {
    public enum Form { FLAG, SHIELD }
    static final double MAX_OUTER_CLIPPING = .02;
    static final double MAX_CLIPPING_DEPTH = .016;
    private static final double FLAG_CHARGE_FIT = .9;
    private final ImageCache cache;
    private final Color background;
    public HeraldryRenderer(ImageCache cache) { this(cache, null); }
    private HeraldryRenderer(ImageCache cache, Color background) { this.cache = cache; this.background = background; }
    /** Immutable nation context; all generated pixels still use the same bounded cache. */
    public HeraldryRenderer withBackground(Color color) { return new HeraldryRenderer(cache, color); }
    public ImageCache.PreparedImage requestCharge(HeraldryLibrary library, String resource, int width, int height) {
        validateSize(width, height);
        java.util.Properties p = new java.util.Properties();
        p.setProperty("preview.charge.1", resource);
        p.setProperty("preview.charge.1.scale", ".8"); p.setProperty("preview.charge.1.mask1", "or");
        p.setProperty("preview.charge.1.mask2", "gules"); p.setProperty("preview.charge.1.mask3", "argent");
        HeraldryDefinition definition = new HeraldryDefinition("preview", p);
        String key = "heraldry-charge-preview:" + library.renderFingerprint() + ":" + ResourceManager.getResourceVersion() + ":" + resource;
        return cache.requestGeneratedImage(key, new Dimension(width, height),
            token -> {
                if(!library.isOrdinary(resource))return drawDefinition(library, definition, width, height, token);
                BufferedImage image=canvas(width,height);Graphics2D g=graphics(image);
                try{g.scale(width/500.0,height/500.0);((SVGImageResource)library.chargeResource(resource)).paintDivision(g,
                    new Color[]{library.tincture("or"),library.tincture("gules"),library.tincture("argent"),library.tincture("azure"),library.tincture("vert")});}
                finally{g.dispose();}return image;
            });
    }
    public ImageCache.PreparedImage request(HeraldryLibrary library, HeraldryAttribution attribution, Form form, int width, int height) {
        validateSize(width, height);
        library.validate(attribution);
        HeraldryAttribution immutable = attribution;
        String key = key(library, immutable, form);
        return cache.requestGeneratedImage(key, new Dimension(width, height),
            token -> compose(library, immutable, form, width, height, token));
    }
    public void prepare(HeraldryLibrary library, HeraldryAttribution attribution, Form form, int width, int height) {
        validateSize(width, height); library.validate(attribution);
        HeraldryAttribution snapshot = attribution;
        cache.prepareGeneratedImage(key(library, snapshot, form), new Dimension(width,height),
            token -> compose(library, snapshot, form, width, height, token));
    }
    public ImageCache.PreparedImage request(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height, boolean grayscale) {
        if (!grayscale) return request(library,attribution,form,width,height);
        validateSize(width,height); library.validate(attribution);
        HeraldryAttribution snapshot = attribution;
        return cache.requestGeneratedImage(key(library,snapshot,form) + ":grayscale", new Dimension(width,height), token -> {
            BufferedImage image = compose(library,snapshot,form,width,height,token);
            return image == null ? null : net.sf.freecol.common.util.ImageUtils.createGrayscaleImage(image);
        });
    }
    public static final String SHIELD_FRAME = "image.heraldry.shield.frame";

    /** Presentation is separate from the flat heraldic composition and authoring masks. */
    public ImageCache.PreparedImage requestDisplay(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height) {
        return requestDisplay(library, attribution, form, width, height, false);
    }

    public ImageCache.PreparedImage requestDisplay(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height, boolean grayscale) {
        if (form == Form.FLAG) return request(library, attribution, form, width, height, grayscale);
        validateSize(width, height); library.validate(attribution);
        HeraldryAttribution snapshot = attribution;
        return cache.requestGeneratedImage(displayKey(library, snapshot, form) + ":gray=" + grayscale,
            new Dimension(width, height), token -> {
                BufferedImage image = composeDisplay(library, snapshot, form, width, height, token);
                return image == null || !grayscale ? image
                    : net.sf.freecol.common.util.ImageUtils.createGrayscaleImage(image);
            });
    }

    public void prepareDisplay(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height) {
        if (form == Form.FLAG) { prepare(library, attribution, form, width, height); return; }
        validateSize(width, height); library.validate(attribution);
        HeraldryAttribution snapshot = attribution;
        cache.prepareGeneratedImage(displayKey(library, snapshot, form) + ":gray=false",
            new Dimension(width, height), token -> composeDisplay(library, snapshot, form, width, height, token));
    }

    public BufferedImage renderDisplay(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height) {
        return renderDisplay(library, attribution, form, width, height, 0, 0);
    }

    /** Requested dimensions describe the framed emblem; an optional shadow adds transparent padding. */
    public BufferedImage renderDisplay(HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height, int shadowRadius, float shadowOpacity) {
        validateSize(width, height); library.validate(attribution);
        if (shadowRadius < 0 || shadowRadius > 64 || !Float.isFinite(shadowOpacity)
            || shadowOpacity < 0 || shadowOpacity > 1) throw new IllegalArgumentException("Invalid heraldry shadow");
        HeraldryAttribution snapshot = attribution;
        ImageCache.Generation token = cache.captureGeneration();
        BufferedImage image;
        if (form == Form.FLAG) image = render(library, snapshot, form, width, height);
        else image = cache.getCachedImageOrGenerate(displayKey(library, snapshot, form) + ":gray=false",
            new Dimension(width, height), false, 0,
            () -> composeDisplay(library, snapshot, form, width, height, token), token);
        if (image == null || shadowRadius == 0) return image;
        int padding = shadowRadius + 1;
        String identity = displayKey(library, snapshot, form) + ":shadow=" + shadowRadius + ":" + shadowOpacity;
        BufferedImage framed = image;
        return cache.getCachedImageOrGenerate(identity,
            new Dimension(width + 2 * padding, height + 2 * padding), false, 0,
            () -> net.sf.freecol.common.util.ImageUtils.createShadowedImage(framed, shadowRadius, shadowOpacity), token);
    }

    private String displayKey(HeraldryLibrary library, HeraldryAttribution attribution, Form form) {
        ImageResource frame = form == Form.SHIELD ? ResourceManager.getImageResource(SHIELD_FRAME, false) : null;
        return key(library, attribution, form) + ":presentation-v4:"
            + (frame == null ? "none" : frame.getCachingKey());
    }

    private BufferedImage composeDisplay(HeraldryLibrary library, HeraldryAttribution attribution, Form form,
            int width, int height, ImageCache.Generation token) {
        BufferedImage flat = cache.getCachedImageOrGenerate(key(library, attribution, form),
            new Dimension(width, height), false, 0,
            () -> compose(library, attribution, form, width, height, token), token);
        if (flat == null || form != Form.SHIELD) return flat;
        ImageResource resource = ResourceManager.getImageResource(SHIELD_FRAME, false);
        if (resource == null) return flat;
        Dimension frameSize = resource.getImageSize();
        if (frameSize == null) throw new IllegalArgumentException("Unreadable shield frame");
        BufferedImage result = canvas(width, height);
        Graphics2D g = graphics(result);
        try {
            // Keep the full masked field beneath the rim, so antialiased inner edges
            // never expose a transparent hairline. The frame covers only its outer border.
            g.drawImage(flat, 0, 0, null);
            double factor = createMaskShape(form, width, height).getBounds2D().getHeight() / frameSize.height;
            AffineTransform overlay = new AffineTransform();
            overlay.translate((width - frameSize.width * factor) / 2,
                (height - frameSize.height * factor) / 2);
            overlay.scale(factor, factor);
            if (resource instanceof SVGImageResource) {
                // SVG filter composites must act on the frame alone, not erase
                // the already painted field. Rasterize at final output resolution.
                BufferedImage overlayImage = canvas(width, height);
                Graphics2D vector = graphics(overlayImage);
                try {
                    // Fast mask clipping erases previously painted sibling layers
                    // (the gloss underneath the rim). Accuracy keeps groups isolated.
                    vector.setRenderingHint(SVGRenderingHints.KEY_MASK_CLIP_RENDERING,
                        SVGRenderingHints.VALUE_MASK_CLIP_RENDERING_ACCURACY);
                    vector.transform(overlay);
                    ((SVGImageResource)resource).paintPalette(vector, frameSize.width, frameSize.height,
                        new Color[] {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.CYAN});
                } finally { vector.dispose(); }
                g.drawImage(overlayImage, 0, 0, null);
            } else {
                BufferedImage frame = resource.getImage();
                if (frame == null) throw new IllegalArgumentException("Unreadable shield frame");
                g.drawImage(frame, overlay, null);
            }
            g.setComposite(AlphaComposite.DstIn);
            g.drawImage(createMask(form, width, height), 0, 0, null);
        } finally { g.dispose(); }
        return result;
    }

    private static void validateSize(int width, int height) {
        if (width < 1 || height < 1 || width > 4096 || height > 4096) throw new IllegalArgumentException("Invalid heraldry dimensions");
    }
    private String key(HeraldryLibrary library, HeraldryAttribution attribution, Form form) {
        return "heraldry-uniform-v21:" + library.renderFingerprint() + ":" + ResourceManager.getResourceVersion()
            + ":" + form + ":" + attribution.canonicalKey() + ":background=" + (background == null ? "transparent" : background.getRGB());
    }
    private static BufferedImage canvas(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }
    private static Graphics2D graphics(BufferedImage image) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        return g;
    }
    public BufferedImage render(HeraldryLibrary library, HeraldryAttribution attribution, Form form, int width, int height) {
        validateSize(width, height);
        library.validate(attribution);
        String key = key(library, attribution, form);
        ImageCache.Generation generation = cache.captureGeneration();
        return cache.getCachedImageOrGenerate(key, new Dimension(width, height), false, 0,
            () -> compose(library, attribution, form, width, height, generation), generation);
    }
    /** Canonical authoring/output contour. The shield always retains its 4:5 shape. */
    public static Shape createMaskShape(Form form, int width, int height) {
        validateSize(width, height);
        return HeraldryMasks.shape(form, width, height);
    }

    public static BufferedImage createMask(Form form, int width, int height) {
        BufferedImage image = canvas(width, height);
        Graphics2D g = graphics(image);
        try { g.setColor(Color.WHITE); g.fill(createMaskShape(form, width, height)); }
        finally { g.dispose(); }
        return image;
    }

    private static Rectangle2D flagChargeBounds(Rectangle2D field) {
        double w = field.getWidth() * FLAG_CHARGE_FIT, h = field.getHeight() * FLAG_CHARGE_FIT;
        return new Rectangle2D.Double(field.getCenterX() - w / 2, field.getCenterY() - h / 2, w, h);
    }

    /** Normalized positions refer to one common layout, independent of divisions. */
    public static Rectangle2D getChargePlane(String resource, Form form, int width, int height) {
        return getChargePlane(resource, form, width, height, HeraldryAttribution.Style.PLAIN, 0);
    }
    public static Rectangle2D getLayerPlane(HeraldryLibrary library, String resource, Form form, int width, int height) {
        return library.isOrdinary(resource) ? HeraldryMasks.layout(form,width,height)
            : getChargePlane(resource,form,width,height);
    }
    public static Rectangle2D getChargePlane(String resource, Form form, int width, int height,
            HeraldryAttribution.Style style, int field) {
        if (field < 0 || field >= style.fields) throw new IllegalArgumentException("Invalid heraldry field");
        Rectangle2D mask = createMaskShape(form,width,height).getBounds2D();
        if(form==Form.FLAG) {
            java.awt.Rectangle b=mask.getBounds();int x0=b.x,y0=b.y,x1=b.x+b.width,y1=b.y+b.height;
            if(style==HeraldryAttribution.Style.PER_PALE||style==HeraldryAttribution.Style.QUARTERED) {
                int col=style==HeraldryAttribution.Style.QUARTERED?field%2:field;
                x0=b.x+col*b.width/2;x1=b.x+(col+1)*b.width/2;
            }
            if(style==HeraldryAttribution.Style.PER_FESS||style==HeraldryAttribution.Style.QUARTERED) {
                int row=style==HeraldryAttribution.Style.QUARTERED?field/2:field;
                y0=b.y+row*b.height/2;y1=b.y+(row+1)*b.height/2;
            }
            return new Rectangle2D.Double(x0,y0,Math.max(1,x1-x0),Math.max(1,y1-y0));
        }
        Rectangle2D layout = HeraldryMasks.layout(form,width,height);
        // Subdivide the common layout once: never apply the optical correction per field.
        return physicalField(layout, style, field);
    }
    public static List<Shape> getPlacementOutlines(HeraldryLibrary library, HeraldryCharge charge,
            Form form, int width, int height) {
        Rectangle2D plane = getLayerPlane(library, charge.resource, form, width, height);
        List<Shape> result = new ArrayList<>();
        if (library.isOrdinary(charge.resource)) {
            for (Point2D point : positions(charge, 500, 500)) {
                AffineTransform tx = HeraldryMasks.fieldTransform(plane);
                tx.concatenate(chargeAnchor(charge, point, new Rectangle2D.Double(0, 0, 500, 500)));
                double w = 500 * charge.scale * charge.width;
                double h = 500 * charge.scale * charge.height;
                result.add(tx.createTransformedShape(new Rectangle2D.Double(-w / 2, -h / 2, w, h)));
            }
        } else {
            ImageResource source = library.chargeResource(charge.resource);
            Dimension size = source.getImageSize();
            for (AffineTransform tx : chargeTransforms(charge, plane, source)) {
                result.add(tx.createTransformedShape(new Rectangle2D.Double(0, 0, size.width, size.height)));
            }
        }
        return result;
    }

    private static AffineTransform chargeAnchor(HeraldryCharge charge, Point2D point, Rectangle2D plane) {
        AffineTransform tx = AffineTransform.getTranslateInstance(
            plane.getX() + point.getX() * plane.getWidth(), plane.getY() + point.getY() * plane.getHeight());
        tx.rotate(Math.toRadians(charge.rotation));
        if (charge.mirror) tx.scale(-1, 1);
        return tx;
    }

    private static AffineTransform chargeSize(HeraldryCharge charge, Rectangle2D plane, Dimension size, boolean vector) {
        Rectangle2D area = flagChargeBounds(plane);
        double factor = Math.min(area.getWidth() / size.width, area.getHeight() / size.height) * charge.scale;
        double sx = factor * charge.width, sy = factor * charge.height;
        double w = vector ? size.width * factor * charge.width : size.width * sx;
        double h = vector ? size.height * factor * charge.height : size.height * sy;
        AffineTransform tx = AffineTransform.getTranslateInstance(-w / 2, -h / 2);
        tx.scale(vector ? w / size.width : sx, vector ? h / size.height : sy);
        return tx;
    }

    static List<AffineTransform> chargeTransforms(HeraldryCharge charge, Rectangle2D plane, ImageResource source) {
        AffineTransform size = chargeSize(charge, plane, source.getImageSize(), source instanceof SVGImageResource);
        List<AffineTransform> transforms = new ArrayList<>();
        for (Point2D point : positions(charge, plane.getWidth(), plane.getHeight())) {
            AffineTransform tx = chargeAnchor(charge, point, plane);
            tx.concatenate(size);
            transforms.add(tx);
        }
        return transforms;
    }

    private static AffineTransform shieldOutput(int width,int height) {
        Rectangle2D logical=createMaskShape(Form.SHIELD,500,500).getBounds2D();
        Rectangle2D actual=createMaskShape(Form.SHIELD,width,height).getBounds2D();
        AffineTransform tx=AffineTransform.getTranslateInstance(actual.getX(),actual.getY());
        tx.scale(actual.getWidth()/logical.getWidth(),actual.getHeight()/logical.getHeight());
        tx.translate(-logical.getX(),-logical.getY());return tx;
    }

    /** A miniature exactly as the map shows it: flat flag plus the shared cloth relief. */
    public ImageCache.PreparedImage requestMiniature(HeraldryLibrary library, HeraldryAttribution attribution,
            int width, int height) {
        validateSize(width, height); library.validate(attribution);
        HeraldryAttribution snapshot = attribution;
        ImageResource relief = ResourceManager.getImageResource(MiniFlagImages.RELIEF, false);
        String identity = key(library, snapshot, Form.FLAG) + ":miniature:" + (relief == null ? "none" : relief.getCachingKey());
        return cache.requestGeneratedImage(identity, new Dimension(width, height), token -> {
            BufferedImage flat = compose(library, snapshot, Form.FLAG, width, height, token);
            if (flat == null) return null;
            BufferedImage mask = relief == null ? null : relief.getImage();
            return MiniFlagImages.shade(flat, mask == null ? MiniFlagImages.createRelief() : mask);
        });
    }

    /** Full rectangular bounds of one independent attribution field. */
    private static Rectangle2D physicalField(Rectangle2D mask, HeraldryAttribution.Style style, int field) {
        double x=mask.getX(),y=mask.getY(),w=mask.getWidth(),h=mask.getHeight();
        if(style==HeraldryAttribution.Style.PER_PALE || style==HeraldryAttribution.Style.QUARTERED) {
            int column=style==HeraldryAttribution.Style.QUARTERED?field%2:field;
            w/=2;x+=column*w;
        }
        if(style==HeraldryAttribution.Style.PER_FESS || style==HeraldryAttribution.Style.QUARTERED) {
            int row=style==HeraldryAttribution.Style.QUARTERED?field/2:field;
            double upper=mask.getHeight()/2;
            if(row==0)h=upper;else {y+=upper;h-=upper;}
        }
        return new Rectangle2D.Double(x,y,w,h);
    }

    private BufferedImage compose(HeraldryLibrary library, HeraldryAttribution attribution, Form form,
            int width, int height, ImageCache.Generation generation) {
        BufferedImage result=canvas(width,height);
        drawDivisions(result,library,attribution,form,width,height);
        Graphics2D g=graphics(result);
        try {
            if(form==Form.SHIELD)g.transform(shieldOutput(width,height));
            int logicalWidth=form==Form.SHIELD?500:width, logicalHeight=form==Form.SHIELD?500:height;
            Shape shield=createMaskShape(form,logicalWidth,logicalHeight);
            for(int i=0;i<attribution.getFields().size();i++) {
                Rectangle2D field=physicalField(shield.getBounds2D(),attribution.getStyle(),i);
                Rectangle2D layout=getChargePlane("",form,logicalWidth,logicalHeight,attribution.getStyle(),i);
                Shape internal=form==Form.SHIELD?HeraldryChargeFit.split(library,attribution.getStyle(),i,HeraldryMasks.layout(form,logicalWidth,logicalHeight)):field;
                Graphics2D layer=(Graphics2D)g.create();
                try {
                    layer.clip(internal);
                    HeraldryDefinition definition=library.definition(attribution.getFields().get(i));
                    if(form==Form.SHIELD) {
                        if (attribution.getStyle() != HeraldryAttribution.Style.PLAIN) {
                            double fit = HeraldryChargeFit.factor(library, definition, layout, shield, internal);
                            if (fit == 0) continue;
                            layer.translate(layout.getCenterX(), layout.getCenterY());
                            layer.scale(fit, fit);
                            layer.translate(-layout.getCenterX(), -layout.getCenterY());
                        }
                        if (!drawCharges(layer, library, definition, layout, generation)) return null;
                    } else {
                        Rectangle2D local=new Rectangle2D.Double(0,0,layout.getWidth(),layout.getHeight());
                        BufferedImage artwork=drawDefinition(library,definition,(int)local.getWidth(),(int)local.getHeight(),local,generation);
                        layer.drawImage(artwork,(int)layout.getX(),(int)layout.getY(),null);
                    }
                } finally {layer.dispose();}
            }
        } finally {g.dispose();}
        Graphics2D cut=result.createGraphics();
        try {cut.setComposite(AlphaComposite.DstIn);cut.drawImage(createMask(form,width,height),0,0,null);}
        finally {cut.dispose();}
        return result;
    }
    static void paintCharge(Graphics2D g,HeraldryLibrary library,HeraldryCharge charge,ImageResource source,int w,int h) {
        if(source instanceof SVGImageResource)((SVGImageResource)source).paintPalette(g,w,h,
            charge.masks.stream().map(library::tincture).toArray(Color[]::new));
        else g.drawImage(recolor(source.getImage(),library.tincture(charge.masks.get(0)),library.tincture(charge.masks.get(1)),
            library.tincture(charge.masks.get(2))),0,0,w,h,null);
    }
    private BufferedImage drawDefinition(HeraldryLibrary library, HeraldryDefinition definition,
            int width, int height, ImageCache.Generation generation) {
        return drawDefinition(library, definition, width, height,
            new Rectangle2D.Double(0, 0, width, height), generation);
    }

    private BufferedImage drawDefinition(HeraldryLibrary library, HeraldryDefinition definition,
            int width, int height, Rectangle2D placement, ImageCache.Generation generation) {
        BufferedImage image = canvas(width, height);
        Graphics2D g = graphics(image);
        try {
            return drawCharges(g, library, definition, placement, generation) ? image : null;
        } finally { g.dispose(); }
    }

    private boolean drawCharges(Graphics2D g, HeraldryLibrary library, HeraldryDefinition definition,
            Rectangle2D placement, ImageCache.Generation generation) {
        for (HeraldryCharge charge : definition.charges) {
            if (library.isOrdinary(charge.resource)) continue;
            ImageResource source = library.chargeResource(charge.resource);
            boolean vector = source instanceof SVGImageResource;
            BufferedImage colored = null;
            if (!vector) {
                BufferedImage original = source.getImage();
                if (original == null) throw new IllegalArgumentException("Unreadable charge: " + charge.resource);
                String key = "heraldry-charge:" + library.renderFingerprint() + ":" + ResourceManager.getResourceVersion() + ":" + source.getCachingKey() + ":" + charge.masks;
                colored = cache.getCachedImageOrGenerate(key, new Dimension(original.getWidth(), original.getHeight()), false, 0,
                    () -> recolor(original, library.tincture(charge.masks.get(0)), library.tincture(charge.masks.get(1)),
                        library.tincture(charge.masks.get(2))), generation);
                if (colored == null) return false;
            }
            Dimension size = vector ? source.getImageSize() : new Dimension(colored.getWidth(), colored.getHeight());
            AffineTransform sizing = chargeSize(charge, placement, size, vector);
            for (Point2D point : positions(charge, placement.getWidth(), placement.getHeight())) {
                Graphics2D cg = (Graphics2D) g.create();
                try {
                    cg.transform(chargeAnchor(charge, point, placement));
                    if (vector) {
                        cg.transform(sizing);
                        paintCharge(cg, library, charge, source, size.width, size.height);
                    } else {
                        cg.drawImage(colored, sizing, null);
                    }
                } finally { cg.dispose(); }
            }
        }
        return true;
    }

    /** Exact mask RGB at source resolution; preserve source alpha, hide unassigned masks. */
    public static BufferedImage recolor(BufferedImage original, Color red, Color green, Color blue) {
        BufferedImage result = canvas(original.getWidth(), original.getHeight());
        for (int y = 0; y < result.getHeight(); y++) for (int x = 0; x < result.getWidth(); x++) {
            int pixel = original.getRGB(x, y), rgb = pixel & 0xffffff;
            boolean mask = rgb == 0xff0000 || rgb == 0x00ff00 || rgb == 0x0000ff;
            Color replacement = rgb == 0xff0000 ? red : rgb == 0x00ff00 ? green : blue;
            if (mask && replacement == null) pixel = 0;
            else if (mask) {
                int alpha = (pixel >>> 24) * replacement.getAlpha() / 255;
                pixel = (alpha << 24) | (replacement.getRGB() & 0xffffff);
            }
            result.setRGB(x, y, pixel);
        }
        return result;
    }
    /** Straight SVG field mapping, independent of charge layout. */
    private void drawDivisions(BufferedImage image, HeraldryLibrary library, HeraldryAttribution attribution,
            Form form, int width, int height) {
        Graphics2D g = graphics(image);
        try {
            if (background != null) { g.setColor(background); g.fillRect(0, 0, width, height); }
            Rectangle2D plane = form == Form.FLAG ? new Rectangle2D.Double(0, 0, 750, 500)
                : HeraldryMasks.layout(Form.SHIELD,500,500);
            AffineTransform viewport = HeraldryMasks.transform(form, width, height);
            for (int i = 0; i < attribution.getFields().size(); i++) {
                HeraldryDefinition definition = library.definition(attribution.getFields().get(i));
                Rectangle2D target = physicalField(plane, attribution.getStyle(), i);
                Graphics2D field = (Graphics2D)g.create();
                try {
                    field.transform(viewport);
                    // Attribute partitions clip one another. A plain design has the entire
                    // mask as its clip and retains authored overflow outside its 500-unit field.
                    if (attribution.getStyle() != HeraldryAttribution.Style.PLAIN) field.clip(form==Form.SHIELD
                        ? HeraldryChargeFit.split(library,attribution.getStyle(),i,plane) : target);
                    field.transform(HeraldryMasks.fieldTransform(target));
                    Color[] palette = new Color[5];
                    for (int n = 0; n < definition.colors.size(); n++) palette[n] = library.tincture(definition.colors.get(n));
                    ((SVGImageResource)library.divisionResource(definition.division)).paintDivision(field, palette);
                    for(HeraldryCharge ordinary:definition.charges)if(library.isOrdinary(ordinary.resource)) {
                        for(Point2D point:positions(ordinary,500,500)) {
                            Graphics2D layer=(Graphics2D)field.create();
                            try {
                                layer.translate(point.getX()*500,point.getY()*500);
                                layer.rotate(Math.toRadians(ordinary.rotation));
                                layer.scale((ordinary.mirror?-1:1)*ordinary.scale*ordinary.width,ordinary.scale*ordinary.height);
                                layer.translate(-250,-250);
                                Color[] paints=new Color[5];
                                for(int n=0;n<library.ordinaryColorCount(ordinary.resource);n++)paints[n]=library.tincture(ordinary.masks.get(n));
                                ((SVGImageResource)library.chargeResource(ordinary.resource)).paintDivision(layer,paints);
                            } finally {layer.dispose();}
                        }
                    }

                } finally { field.dispose(); }
            }
        } finally { g.dispose(); }
    }
    static List<Point2D> positions(HeraldryCharge charge, double width, double height) {
        List<Point2D> points = new ArrayList<>();
        String arrangement = charge.arrangement;
        if (arrangement.equals("single")) points.add(new Point2D.Double(charge.x, charge.y));
        else if (arrangement.startsWith("circle:")) {
            int n = Integer.parseInt(arrangement.substring(7));
            double radius = Math.min(charge.spacingX * width, charge.spacingY * height);
            for (int i = 0; i < n; i++) {
                double a = -Math.PI / 2 + i * Math.PI * 2 / n;
                points.add(new Point2D.Double(charge.x + Math.cos(a) * radius / width, charge.y + Math.sin(a) * radius / height));
            }
        } else if (arrangement.equals("semy")) {
            int row = 0;
            for (double y = charge.y - Math.ceil(charge.y / charge.spacingY) * charge.spacingY; y <= 1 + charge.spacingY; y += charge.spacingY, row++)
                for (double x = charge.x - Math.ceil(charge.x / charge.spacingX) * charge.spacingX;
                        x <= 1 + charge.spacingX; x += charge.spacingX)
                    points.add(new Point2D.Double(x + (charge.stagger && row % 2 == 1 ? charge.spacingX / 2 : 0), y));
        } else if (arrangement.startsWith("grid:")) {
            String[] dimensions = arrangement.substring(5).split(",");
            int cols = Integer.parseInt(dimensions[0]), rows = Integer.parseInt(dimensions[1]);
            for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++)
                points.add(new Point2D.Double(charge.x + (c - (cols - 1) / 2.0 + (charge.stagger ? (r % 2 == 1 ? .25 : -.25) : 0)) * charge.spacingX,
                    charge.y + (r - (rows - 1) / 2.0) * charge.spacingY));
        } else {
            String[] rows = arrangement.split(",");
            for (int r = 0; r < rows.length; r++) {
                int n = Integer.parseInt(rows[r]);
                for (int c = 0; c < n; c++) points.add(new Point2D.Double(charge.x + (c - (n - 1) / 2.0) * charge.spacingX,
                    charge.y + (r - (rows.length - 1) / 2.0) * charge.spacingY));
            }
        }
        if (points.size() > 4096) throw new IllegalArgumentException("Too many repeated charges");
        return points;
    }
}
