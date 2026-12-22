/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.resources;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.Arrays;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.SVGRenderingHints;
import com.github.weisj.jsvg.renderer.Graphics2DOutput;
import com.github.weisj.jsvg.renderer.awt.NullPlatformSupport;
import com.github.weisj.jsvg.attributes.paint.AwtSVGPaint;
import com.github.weisj.jsvg.attributes.paint.DefaultPaintParser;
import com.github.weisj.jsvg.attributes.paint.PaintParser;
import com.github.weisj.jsvg.attributes.paint.SVGPaint;
import com.github.weisj.jsvg.attributes.paint.SimplePaintSVGPaint;
import com.github.weisj.jsvg.parser.AttributeNode;
import com.github.weisj.jsvg.parser.DefaultParserProvider;
import com.github.weisj.jsvg.parser.LoaderContext;
import com.github.weisj.jsvg.parser.ResourcePolicy;
import com.github.weisj.jsvg.parser.SVGLoader;

/** Vector source with paint substitution before rasterization, not on edge pixels. */
public final class SVGImageResource extends ImageResource {
    private static final Color[] ORIGINAL = { Color.RED, Color.GREEN, Color.BLUE };
    private byte[] source;
    private byte[] divisionSource;
    private boolean documentOverflow;
    private SVGDocument document;
    private Color[] documentColors;
    private Dimension intrinsicSize;
    private BufferedImage originalImage;
    private boolean overflowVisible;

    public SVGImageResource(String cachingKey, URI locator) { super(cachingKey, locator); }

    /** Retain one parsed vector document; rendered results use the shared ImageCache. */
    private SVGDocument document(Color[] colors) {
        return document(colors, false);
    }

    private SVGDocument document(Color[] colors, boolean forceOverflow) {
        if (document != null && documentOverflow == (forceOverflow && !overflowVisible)
                && Arrays.equals(documentColors, colors)) return document;
        if (source == null) {
            try (InputStream input = getResourceLocator().toURL().openStream()) {
                source = input.readNBytes(8 * 1024 * 1024 + 1);
                if (source.length > 8 * 1024 * 1024) throw new IOException("SVG exceeds 8 MiB");
                source = normalize(source);
            } catch (IOException ex) {
                throw new IllegalArgumentException("Could not read SVG: " + getResourceLocator(), ex);
            }
        }
        final Color[] palette = colors.clone();
        LoaderContext context = LoaderContext.builder()
            .externalResourcePolicy(ResourcePolicy.DENY_ALL)
            .parserProvider(new DefaultParserProvider() {
                @Override public PaintParser createPaintParser() { return new MaskPaintParser(palette); }
            }).build();
        boolean overflow = forceOverflow && !overflowVisible;
        SVGDocument parsed = new SVGLoader().load(new ByteArrayInputStream(overflow ? divisionSource() : source), getResourceLocator(), context);
        if (parsed == null) throw new IllegalArgumentException("Unreadable SVG: " + getResourceLocator());
        double width = parsed.size().width, height = parsed.size().height;
        if (!Double.isFinite(width) || !Double.isFinite(height) || width <= 0 || height <= 0
                || width > 16384 || height > 16384) {
            throw new IllegalArgumentException("Invalid SVG dimensions: " + getResourceLocator());
        }
        intrinsicSize = new Dimension((int)Math.ceil(width), (int)Math.ceil(height));
        document = parsed;
        documentColors = palette;
        documentOverflow = overflow;
        return document;
    }

    private byte[] divisionSource() {
        if (divisionSource != null) return divisionSource;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            var xml = factory.newDocumentBuilder().parse(new ByteArrayInputStream(source));
            var root = xml.getDocumentElement();
            root.setAttribute("overflow", "visible");
            root.setAttribute("style", root.getAttribute("style") + ";overflow:visible");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(xml), new StreamResult(output));
            divisionSource = output.toByteArray();
            return divisionSource;
        } catch (Exception ex) { throw new IllegalArgumentException("Could not prepare division overflow: " + getResourceLocator(), ex); }
    }

    /** Resolve local Illustrator namespace entities and SVG switch fallbacks.
     * JSVG does not implement switch; keep its first supported SVG alternative.
     * External DTDs/entities are never fetched.
     */
    private byte[] normalize(byte[] bytes) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            org.w3c.dom.Document xml = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(bytes));
            overflowVisible = "visible".equals(xml.getDocumentElement().getAttribute("overflow"));
            NodeList switches = xml.getElementsByTagNameNS("http://www.w3.org/2000/svg", "switch");
            while (switches.getLength() > 0) {
                Element sw = (Element)switches.item(switches.getLength() - 1);
                Element selected = null;
                for (Node child = sw.getFirstChild(); child != null; child = child.getNextSibling()) {
                    if (!(child instanceof Element)) continue;
                    Element e = (Element)child;
                    if (!"http://www.w3.org/2000/svg".equals(e.getNamespaceURI())
                            || "foreignObject".equals(e.getLocalName())
                            || !e.getAttribute("requiredExtensions").isEmpty()
                            || !e.getAttribute("requiredFeatures").isEmpty()) continue;
                    String language = e.getAttribute("systemLanguage");
                    if (!language.isEmpty() && !Arrays.stream(language.split(","))
                            .anyMatch(l -> java.util.Locale.getDefault().toLanguageTag()
                                .toLowerCase(java.util.Locale.ROOT).startsWith(l.trim().toLowerCase(java.util.Locale.ROOT)))) continue;
                    selected = e;
                    break;
                }
                while (sw.hasChildNodes()) sw.removeChild(sw.getFirstChild());
                if (selected != null) sw.appendChild(selected);
                xml.renameNode(sw, "http://www.w3.org/2000/svg", "g");
            }
            TransformerFactory transformers = TransformerFactory.newInstance();
            transformers.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            transformers.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            transformers.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            transformers.newTransformer().transform(new DOMSource(xml), new StreamResult(output));
            return output.toByteArray();
        } catch (Exception ex) { throw new IOException("Invalid SVG XML", ex); }
    }

    /** Draw vector paths directly through the caller's scale/rotation/clip. */
    public synchronized void paint(Graphics2D graphics, double width, double height,
            Color red, Color green, Color blue) {
        paintPalette(graphics, width, height, new Color[] {red,green,blue});
    }

    /** Exact primary paint slots: red, green, blue, yellow, cyan; black stays black. */
    public synchronized void paintPalette(Graphics2D graphics, double width, double height, Color[] colors) {
        document(colors);
        paintPalette(graphics, width, height, colors, overflowVisible);
    }

    /** The authoring mask's named vector contour, shared by clipping and guides. */
    public synchronized java.awt.Shape fieldShape() {
        document(ORIGINAL);
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var xml = factory.newDocumentBuilder().parse(new ByteArrayInputStream(source));
            var paths = xml.getElementsByTagNameNS("http://www.w3.org/2000/svg", "path");
            for (int i = 0; i < paths.getLength(); i++) {
                Element path = (Element)paths.item(i);
                if (!"field".equals(path.getAttribute("id"))) continue;
                var shape = new java.awt.geom.Path2D.Double();
                var history = new com.github.weisj.jsvg.geometry.path.BuildHistory();
                for (var command : new com.github.weisj.jsvg.geometry.path.PathParser(path.getAttribute("d")).parsePathCommand())
                    command.appendPath(shape, history);
                return shape;
            }
            // The nominal shape resource is a root-level rectangle, not a clip path.
            // Ignore rectangles in defs/clipPath and other editor-only scaffolding.
            for (Node child=xml.getDocumentElement().getFirstChild();child!=null;child=child.getNextSibling()) {
                if (!(child instanceof Element)) continue;
                Element rectangle=(Element)child;
                if (!"rect".equals(rectangle.getLocalName()) && !"rect".equals(rectangle.getNodeName())) continue;
                return new java.awt.geom.Rectangle2D.Double(
                    Double.parseDouble(rectangle.getAttribute("x")),Double.parseDouble(rectangle.getAttribute("y")),
                    Double.parseDouble(rectangle.getAttribute("width")),Double.parseDouble(rectangle.getAttribute("height")));
            }
            throw new IOException("Mask needs a path with id='field' or a root rectangle");
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid heraldry mask: " + getResourceLocator(), ex);
        }
    }

    /** Divisions retain authored overflow beyond the SVG's outer viewport. */
    public synchronized void paintDivision(Graphics2D graphics, Color[] colors) {
        paintPalette(graphics, 500, 500, colors, true);
    }

    private void paintPalette(Graphics2D graphics, double width, double height, Color[] colors, boolean overflow) {
        if(colors.length < 1 || colors.length > 5)throw new IllegalArgumentException("SVG palette requires 1 to 5 colours");
        SVGDocument svg = document(colors, overflow);
        double factor = Math.min(width / svg.size().width, height / svg.size().height);
        Graphics2D g = (Graphics2D)graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.translate((width - svg.size().width * factor) / 2,
                (height - svg.size().height * factor) / 2);
            g.scale(factor, factor);
            if (overflow) {
                // SVGDocument unconditionally clips its outer viewport. Honour explicit
                // source overflow without resizing its coordinate system or viewBox.
                g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g.setRenderingHint(SVGRenderingHints.KEY_IMAGE_ANTIALIASING, SVGRenderingHints.VALUE_IMAGE_ANTIALIASING_ON);
                g.setRenderingHint(SVGRenderingHints.KEY_MASK_CLIP_RENDERING, SVGRenderingHints.VALUE_MASK_CLIP_RENDERING_DEFAULT);
                var output = new OverflowOutput((Graphics2D)g.create());
                try { svg.renderWithPlatform(NullPlatformSupport.INSTANCE, output, null); }
                finally { output.dispose(); }
            } else svg.render((Component)null, g, null);
        } finally { g.dispose(); }
    }

    @Override public synchronized Dimension getImageSize() {
        if (intrinsicSize == null) document(ORIGINAL);
        return new Dimension(intrinsicSize);
    }
    @Override public synchronized void preload() { getImageSize(); }
    @Override public synchronized BufferedImage getImage() {
        if (originalImage == null) originalImage = rasterize(getImageSize());
        return originalImage;
    }
    private BufferedImage rasterize(Dimension size) {
        BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try { paint(g, size.width, size.height, ORIGINAL[0], ORIGINAL[1], ORIGINAL[2]); }
        finally { g.dispose(); }
        return image;
    }
    @Override public BufferedImage getImage(Dimension size, boolean grayscale) {
        Dimension target = net.sf.freecol.common.util.ImageUtils.wildcardDimension(size, getImageSize());
        BufferedImage image = rasterize(target);
        return grayscale ? net.sf.freecol.common.util.ImageUtils.createGrayscaleImage(image) : image;
    }
    @Override public BufferedImage getImage(int variation, Dimension size, boolean grayscale) {
        return getVariation(variation).getImage(size, grayscale);
    }
    @Override public BufferedImage getSizedImageIgnoringProportions(Dimension size) {
        Dimension nativeSize = getImageSize();
        BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.scale(size.width / (double)nativeSize.width, size.height / (double)nativeSize.height);
            paint(g, nativeSize.width, nativeSize.height, ORIGINAL[0], ORIGINAL[1], ORIGINAL[2]);
        } finally { g.dispose(); }
        return image;
    }
    @Override public synchronized void clean() {
        super.clean();
        source = null; divisionSource = null; document = null; documentColors = null; intrinsicSize = null; originalImage = null; overflowVisible = false;
    }

    /** Skip only JSVG's outer document clip; retain nested SVG/clip-path clipping. */
    private static final class OverflowOutput extends Graphics2DOutput {
        private boolean documentClip = true;
        OverflowOutput(Graphics2D graphics) { super(graphics); }
        @Override public void applyClip(java.awt.Shape shape) {
            if (documentClip) documentClip = false;
            else super.applyClip(shape);
        }
    }

    /** The SVG parser resolves CSS/inheritance first, then substitutes exact paints. */
    private static final class MaskPaintParser implements PaintParser {
        private final DefaultPaintParser delegate = new DefaultPaintParser();
        private final Color[] palette;
        MaskPaintParser(Color[] palette) { this.palette = palette; }
        private Color replace(Color original) {
            if (original == null) return null;
            int rgb = original.getRGB() & 0xffffff;
            int index = rgb == 0xff0000 ? 0 : rgb == 0x00ff00 ? 1 : rgb == 0x0000ff ? 2
                : rgb == 0xffff00 && palette.length > 3 ? 3 : rgb == 0x00ffff && palette.length > 4 ? 4 : -1;
            if (index < 0) return original;
            Color color = index < palette.length ? palette[index] : null;
            return color == null ? new Color(0, true) : new Color(color.getRed(), color.getGreen(),
                color.getBlue(), original.getAlpha() * color.getAlpha() / 255);
        }
        @Override public Color parseColor(String value, AttributeNode node) {
            return replace(delegate.parseColor(value, node));
        }
        @Override public SVGPaint parsePaint(String value, AttributeNode node) {
            SVGPaint paint = delegate.parsePaint(value, node);
            if (paint instanceof SimplePaintSVGPaint && ((SimplePaintSVGPaint)paint).paint() instanceof Color) {
                return new AwtSVGPaint(replace((Color)((SimplePaintSVGPaint)paint).paint()));
            }
            return paint;
        }
    }
}
