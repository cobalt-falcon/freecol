/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.panel;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JViewport;

/** Stable organic settlement: current buildings grow outwards around a common centre. */
public class BuildingsLayoutManager implements LayoutManager {
    private long fittedSignature = Long.MIN_VALUE;
    private float fittedScale = 1f;
    private Dimension fittedSize;
    private final java.util.Map<Component, Rectangle> fittedBounds = new java.util.IdentityHashMap<>();
    public BuildingsLayoutManager() {}
    /** Retained API; no per-colony random seed is used. */
    public BuildingsLayoutManager(long ignored) {}
    private Dimension place(Container parent, boolean apply) {
        int height = parent.getParent() instanceof JViewport ? parent.getParent().getHeight() : parent.getHeight();
        if (height > 0) {
            // Choose one common artwork scale, reserving the fixed-size staffing
            // and production panels before fitting. Worker hit targets stay readable.
            long signature = signature(parent);
            if (signature == fittedSignature && fittedSize != null) {
                if (apply) fittedBounds.forEach((child, bounds) -> child.setBounds(bounds));
                return new Dimension(fittedSize);
            }
            float scale = signature == fittedSignature ? fittedScale : 1f;
            if (signature != fittedSignature) {
                while (scale > .05f && arrange(parent, false, scale).height > height) scale -= .025f;
                scale = Math.max(.025f, Math.round(scale * 40) / 40f);
            }
            if (apply) {
                for (Component child : parent.getComponents()) if (child instanceof BuildingPanel)
                    ((BuildingPanel) child).setDisplayScale(scale);
                // Rounding and the halo's one-pixel safety padding can add a few pixels.
                while (scale > .025f && arrange(parent, false, scale).height > height) {
                    scale = Math.max(.025f, scale - .025f);
                    for (Component child : parent.getComponents()) if (child instanceof BuildingPanel)
                        ((BuildingPanel) child).setDisplayScale(scale);
                }
                fittedSignature = signature(parent);
                fittedScale = scale;
            }
            Dimension result = arrange(parent, apply, scale);
            if (apply) {
                fittedSize = new Dimension(result);
                fittedBounds.clear();
                for (Component child : parent.getComponents()) if (child.isVisible())
                    fittedBounds.put(child, child.getBounds());
            }
            return result;
        }
        return arrange(parent, apply, 1f);
    }

    private long signature(Container parent) {
        long hash = 31L * parent.getWidth() + parent.getHeight();
        for (Component child : parent.getComponents()) if (child.isVisible()) {
            Dimension d = child.getPreferredSize();
            hash = 31 * hash + System.identityHashCode(child);
            hash = 31 * hash + d.width;
            hash = 31 * hash + d.height;
            if (child instanceof BuildingPanel)
                hash = 31 * hash + Float.floatToIntBits(((BuildingPanel) child).getDisplayScale());
        }
        return hash;
    }

    private Dimension arrange(Container parent, boolean apply, float scale) {
        Insets in=parent.getInsets();
        int available=parent.getParent() instanceof JViewport ? parent.getParent().getWidth() : parent.getWidth();
        if(available<100) available=640;
        int width=Math.max(1,available-in.left-in.right);
        List<Component> children=new ArrayList<>();
        for(Component child:parent.getComponents()) if(child.isVisible()) {children.add(child);width=Math.max(width,scaledSize(child,scale).width+Math.max(2,Math.round(16*scale)));}
        List<Rectangle> positions=new ArrayList<>();int minY=0,maxY=0;
        for(int i=0;i<children.size();i++) {
            Dimension d=scaledSize(children.get(i),scale);Rectangle chosen=null;
            int margin=Math.max(1,Math.round(8*scale));
            // Fixed angular progression gives recognisable relationships without
            // straight rows. Increasing radius packs new buildings outwards.
            Object slot=children.get(i) instanceof javax.swing.JComponent
                ? ((javax.swing.JComponent)children.get(i)).getClientProperty("colony.buildingSlot") : null;
            double direction=-Math.PI/2+(slot instanceof Number ? ((Number)slot).intValue() : i)*2.399963229728653;
            for(int ring=0;chosen==null && ring<512;ring++) {
                for(int probe=0;probe<16 && chosen==null;probe++) {
                    double angle=direction+probe*Math.PI/8;
                    int x=(int)Math.round(width/2.0+Math.cos(angle)*ring*Math.max(1,12*scale))-d.width/2;
                    int y=(int)Math.round(Math.sin(angle)*ring*Math.max(1,10*scale))-d.height/2;
                    if(x<margin || x+d.width>width-margin)continue;
                    Rectangle candidate=new Rectangle(x,y,d.width,d.height);
                    Rectangle padded=new Rectangle(candidate);padded.grow(margin,margin);
                    boolean overlap=false;for(Rectangle old:positions)if(padded.intersects(old)){overlap=true;break;}
                    if(!overlap) chosen=candidate;
                }
            }
            // Extremely large modded building sets must never stall layout.
            if(chosen==null) chosen=new Rectangle((width-d.width)/2,maxY+12,d.width,d.height);
            positions.add(chosen);minY=Math.min(minY,chosen.y);maxY=Math.max(maxY,chosen.y+chosen.height);
        }
        int margin=Math.max(1,Math.round(8*scale));
        int contentHeight=maxY-minY+2*margin+in.top+in.bottom;
        int centering=apply?Math.max(0,(parent.getHeight()-contentHeight)/2):0;
        if(apply)for(int i=0;i<children.size();i++) {Rectangle r=new Rectangle(positions.get(i));r.translate(in.left,in.top+margin-minY+centering);children.get(i).setBounds(r);}
        return new Dimension(width+in.left+in.right,contentHeight);
    }
    private Dimension scaledSize(Component child,float scale) {
        if (child instanceof BuildingPanel) return ((BuildingPanel) child).getPreferredSizeAtScale(scale);
        float current=child instanceof BuildingPanel?((BuildingPanel)child).getDisplayScale():1f;
        Dimension d=child.getPreferredSize();
        return new Dimension(Math.max(1,Math.round(d.width*scale/current)),Math.max(1,Math.round(d.height*scale/current)));
    }
    public Dimension preferredLayoutSize(Container parent) {return place(parent,false);}
    public Dimension minimumLayoutSize(Container parent) {return new Dimension(1,1);}
    public void layoutContainer(Container parent) {synchronized(parent.getTreeLock()){place(parent,true);}}
    public void addLayoutComponent(String name,Component comp) {}
    public void removeLayoutComponent(Component comp) {}
}
