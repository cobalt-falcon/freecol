/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.*;

/** Resolution-independent silhouette fitting; final artwork is still painted as SVG. */
final class HeraldryChargeFit {
    private static final int SIZE=500;
    private static <K,T> Map<K,T> bounded(int limit) {
        return java.util.Collections.synchronizedMap(new LinkedHashMap<K,T>(16,.75f,true) {
            @Override protected boolean removeEldestEntry(Map.Entry<K,T> e) {return size()>limit;}
        });
    }
    private static final Map<String,BufferedImage> silhouettes=bounded(96);
    private static final Map<List<Object>,Double> fitted=bounded(256);
    private static final Map<String,Shape> splits=bounded(32);
    private static final Map<List<Object>,Mask> masks=bounded(32);
    static Shape split(HeraldryLibrary lib,HeraldryAttribution.Style style,int index,Rectangle2D bounds) {
        if(style==HeraldryAttribution.Style.PLAIN)return HeraldryRenderer.createMaskShape(HeraldryRenderer.Form.SHIELD,SIZE,SIZE).getBounds2D();
        String id=style==HeraldryAttribution.Style.PER_PALE?"per_pale":style==HeraldryAttribution.Style.PER_FESS?"per_fess":"quartered";
        String key=lib.renderFingerprint()+":"+ResourceManager.getResourceVersion()+":"+id+":"+index+":"+bounds;
        Shape cached=splits.get(key);if(cached!=null)return cached;
        if(!(lib.splitResource(id) instanceof SVGImageResource))throw new IllegalArgumentException("Missing SVG split: "+id);
        SVGImageResource source=(SVGImageResource)lib.splitResource(id);
        BufferedImage mask=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=mask.createGraphics();
        Color[] colors={new Color(0,true),new Color(0,true),new Color(0,true),new Color(0,true),new Color(0,true)};
        colors[index]=Color.WHITE;
        try{g.transform(HeraldryMasks.fieldTransform(bounds));source.paintDivision(g,colors);}finally{g.dispose();}
        // Convert scanline runs, rather than individual pixels, to a reusable clipping shape.
        java.awt.geom.Path2D path=new java.awt.geom.Path2D.Double();
        for(int y=0;y<SIZE;y++) {
            int start=-1;
            for(int x=0;x<=SIZE;x++) {
                boolean ink=x<SIZE&&(mask.getRGB(x,y)>>>24)>=128;
                if(ink&&start<0)start=x;
                if(!ink&&start>=0){path.append(new Rectangle2D.Double(start,y,x-start,1),false);start=-1;}
            }
        }
        Area area=new Area(path);
        splits.put(key,area);return area;
    }
    private static BufferedImage silhouette(HeraldryLibrary lib,HeraldryCharge charge) {
        ImageResource source=lib.chargeResource(charge.resource);
        String key=lib.renderFingerprint()+":"+ResourceManager.getResourceVersion()+":"+source.getCachingKey()+":"+charge.masks;
        BufferedImage cached=silhouettes.get(key);if(cached!=null)return cached;
        var nativeSize=source.getImageSize();
        double factor=SIZE/(double)Math.max(nativeSize.width,nativeSize.height);
        int w=Math.max(1,(int)Math.round(nativeSize.width*factor)),h=Math.max(1,(int)Math.round(nativeSize.height*factor));
        BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();
        try{HeraldryRenderer.paintCharge(g,lib,charge,source,w,h);}finally{g.dispose();}
        silhouettes.put(key,image);return image;
    }
    static double factor(HeraldryLibrary lib, HeraldryDefinition definition, Rectangle2D layout,
                         Shape shield, Shape internal) {
        List<Object> maskKey = List.of(ResourceManager.getResourceVersion(), shield.getBounds2D(), internal);
        List<Object> key = List.of(lib.renderFingerprint(), maskKey, layout, definition.id);
        Double cached = fitted.get(key);
        if (cached != null) return cached;

        double cx = layout.getCenterX(), cy = layout.getCenterY();
        List<List<double[]>> instances = new ArrayList<>();
        for (HeraldryCharge charge : definition.charges) {
            if (lib.isOrdinary(charge.resource)) continue;
            ImageResource source = lib.chargeResource(charge.resource);
            var transforms = HeraldryRenderer.chargeTransforms(charge, layout, source);
            BufferedImage image = silhouette(lib, charge);
            var points = samples(image, transforms.size());
            if (points.isEmpty()) continue;
            var size = source.getImageSize();
            for (AffineTransform tx : transforms) {
                tx.scale(size.width / (double) image.getWidth(), size.height / (double) image.getHeight());
                List<double[]> placed = new ArrayList<>(points.size());
                Point2D.Double point = new Point2D.Double();
                for (double[] sample : points) {
                    point.setLocation(sample[0], sample[1]);
                    tx.transform(point, point);
                    placed.add(new double[] {point.x - cx, point.y - cy, sample[2]});
                }
                instances.add(placed);
            }
        }
        if (instances.isEmpty()) return 1;

        Mask mask = masks.get(maskKey);
        if (mask == null) {
            mask = new Mask(shield, internal);
            masks.put(maskKey, mask);
        }
        double result = 1;
        if (!accepts(mask, instances, cx, cy, result)) {
            // Search downwards first. SVG contours need not give a monotonic test.
            final int steps = 48;
            int step = steps - 1;
            while (step > 0 && !accepts(mask, instances, cx, cy, step / (double) steps)) step--;
            double lo = step / (double) steps, hi = (step + 1) / (double) steps;
            for (int i = 0; i < 15; i++) {
                double mid = (lo + hi) / 2;
                if (accepts(mask, instances, cx, cy, mid)) lo = mid;
                else hi = mid;
            }
            result = lo;
        }
        fitted.put(key, result);
        return result;
    }

    private static boolean accepts(Mask mask, List<List<double[]>> instances,
                                   double cx, double cy, double factor) {
        // If every instance passes the same limits, so does their alpha-weighted
        // total. Testing separately prevents a large motif from hiding losses.
        for (List<double[]> instance : instances) {
            if (!mask.accepts(instance, cx, cy, factor)) return false;
        }
        return true;
    }

    /** Alpha-weighted blocks retain thin strokes, including those outside the final canvas. */
    private static List<double[]> samples(BufferedImage image, int instances) {
        int step=Math.max(1,(int)Math.ceil(Math.sqrt(image.getWidth()*(double)image.getHeight()*instances/60000)));
        List<double[]> samples=new ArrayList<>();
        for(int y=0;y<image.getHeight();y+=step)for(int x=0;x<image.getWidth();x+=step) {
            double alpha=0,sx=0,sy=0;
            for(int py=y;py<Math.min(y+step,image.getHeight());py++)for(int px=x;px<Math.min(x+step,image.getWidth());px++) {
                int a=image.getRGB(px,py)>>>24;alpha+=a;sx+=(px+.5)*a;sy+=(py+.5)*a;
            }
            if(alpha==0)continue;
            // The area quadrature uses weighted centroids; separate zero-weight
            // support points keep block edges and narrow extremities in the depth test.
            int right=Math.min(x+step,image.getWidth())-1,bottom=Math.min(y+step,image.getHeight())-1;
            for(int[] corner:new int[][]{{x,y},{right,y},{right,bottom},{x,bottom}}) {
                if((image.getRGB(corner[0],corner[1])>>>24)<=8)continue;
                double cx=corner[0]+(corner[0]==right?1:0),cy=corner[1]+(corner[1]==bottom?1:0);
                samples.add(new double[]{cx,cy,0});
            }
            samples.add(new double[]{sx/alpha,sy/alpha,alpha});
        }
        return samples;
    }
    private static final class Mask {
        final boolean[] inside=new boolean[SIZE*SIZE],field=new boolean[SIZE*SIZE];
        final Shape internal;
        final Area expanded;
        final Rectangle2D bounds;
        Mask(Shape shield,Shape internal) {
            this.internal=internal;this.bounds=shield.getBounds2D();
            expanded=new Area(shield);
            expanded.add(new Area(new BasicStroke((float)(2*HeraldryRenderer.MAX_CLIPPING_DEPTH*shield.getBounds2D().getHeight()),BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND).createStrokedShape(shield)));
            for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++) {
                int i=y*SIZE+x;inside[i]=shield.contains(x+.5,y+.5);field[i]=inField(x+.5,y+.5);
            }
        }
        private boolean inField(double x,double y) {
            // Only internal split borders constrain fitting. The outer bounds belong
            // to the shield and have the separate area/depth clipping tolerance.
            x=Math.max(bounds.getMinX()+.001,Math.min(bounds.getMaxX()-.001,x));
            y=Math.max(bounds.getMinY()+.001,Math.min(bounds.getMaxY()-.001,y));
            return internal.contains(x,y);
        }
        boolean accepts(List<double[]> points,double ax,double ay,double scale) {
            if(scale<=0)return false;
            double total=0,clipped=0,splitClipped=0;
            for(double[] p:points) {
                double x=ax+p[0]*scale,y=ay+p[1]*scale;
                total+=p[2];
                int ix=(int)Math.floor(x),iy=(int)Math.floor(y),i=ix>=0&&iy>=0&&ix<SIZE&&iy<SIZE?iy*SIZE+ix:-1;
                boolean inField=i>=0?field[i]:inField(x,y);
                if(!inField)splitClipped+=p[2];
                if(i<0||!inside[i]) {
                    clipped+=p[2];
                    // Include off-canvas samples: none may silently disappear before testing.
                    if(!expanded.contains(x,y))return false;
                }
            }
            return total>0 && clipped/total<=HeraldryRenderer.MAX_OUTER_CLIPPING && splitClipped/total<=.0001;
        }
    }
}
