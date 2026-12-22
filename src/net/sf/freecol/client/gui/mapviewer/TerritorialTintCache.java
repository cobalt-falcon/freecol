package net.sf.freecol.client.gui.mapviewer;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Tile;

/**
 * Broad inward-fading shading along the border of a player's territory,
 * reused by local ownership pattern.  It follows all the land a player
 * owns, with or without a settlement, like the border line (2026-12-13:
 * back from the per-settlement glow at the user's request).
 */
final class TerritorialTintCache {
    // Two rings in the square grid underlying the isometric diamonds.
    private static final int[][] OFFSETS = new int[24][2];
    static {
        int i = 0;
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            if (a == 0 && b == 0) continue;
            OFFSETS[i][0] = a - b;
            OFFSETS[i++][1] = a + b;
        }
    }
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private final Map<Long, BufferedImage> images = new LinkedHashMap<>(32, .75f, true);
    private byte[][] edgeAlpha;
    private int width, height, bytes;

    void clear(int width, int height) {
        // A soft color wash contains no fine artwork. Keep one logical-size
        // bitmap across zooms rather than regenerating 16x as many pixels at
        // 4x zoom and repeatedly evicting visible patterns from the cache.
        if (this.width == 128 && this.height == 64) return;
        images.clear();
        edgeAlpha = null;
        bytes = 0;
        this.width = 128;
        this.height = 64;
    }

    BufferedImage get(Tile tile, Color color) {
        Player owner = tile.getOwner();
        if (owner == null) return null;
        int outside = 0;
        int y = tile.getY();
        for (int i = 0; i < OFFSETS.length; i++) {
            int otherY = y + OFFSETS[i][1];
            int otherX = tile.getX() + (OFFSETS[i][0] - ((otherY & 1) - (y & 1))) / 2;
            Tile other = tile.getMap().getTile(otherX, otherY);
            if (other == null || other.getOwner() != owner) outside |= 1 << i;
        }
        if (outside == 0) return null;
        long key = ((long) (color.getRGB() & 0xffffff) << 24) | outside;
        BufferedImage image = images.get(key);
        if (image != null) return image;
        if (edgeAlpha == null) prepareEdges();
        byte[] inside = roundedInterior(outside);
        int[] pixels = new int[width * height];
        int rgb = color.getRGB() & 0xffffff;
        for (int p = 0; p < pixels.length; p++) {
            if (inside[p] == 0) continue;
            int alpha = 0;
            for (int i = 0; i < OFFSETS.length; i++) {
                if ((outside & (1 << i)) != 0) alpha = Math.max(alpha, edgeAlpha[i][p] & 255);
            }
            pixels[p] = (alpha << 24) | rgb;
        }
        image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        int size = pixels.length * 4;
        while (bytes + size > MAX_BYTES && !images.isEmpty()) {
            var iterator = images.entrySet().iterator();
            BufferedImage old = iterator.next().getValue();
            bytes -= old.getWidth() * old.getHeight() * 4;
            iterator.remove();
        }
        images.put(key, image);
        bytes += size;
        return image;
    }

    /** Cache-miss only: flood the exterior of the exact rounded outline. */
    private static byte[] roundedInterior(int outside) {
        boolean[][] owned = new boolean[5][5];
        owned[2][2] = true;
        for (int i=0;i<OFFSETS.length;i++) {
            int a=(OFFSETS[i][0]+OFFSETS[i][1])/2;
            int b=(OFFSETS[i][1]-OFFSETS[i][0])/2;
            owned[a+2][b+2]=(outside&(1<<i))==0;
        }
        final int w=768,h=384,ox=320,oy=160;
        BufferedImage mask=new BufferedImage(w,h,BufferedImage.TYPE_BYTE_GRAY);
        java.awt.Graphics2D g=mask.createGraphics();
        g.setColor(Color.WHITE);
        g.setStroke(new java.awt.BasicStroke(1,java.awt.BasicStroke.CAP_ROUND,java.awt.BasicStroke.JOIN_ROUND));
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)if(owned[a+2][b+2]) {
            final int ca=a,cb=b;
            java.awt.geom.GeneralPath path=TerritorialBorderGeometry.path(d -> {
                int da=0,db=0;
                switch(d) {
                case N: da=-1;db=-1;break; case NE: db=-1;break;
                case E: da=1;db=-1;break; case SE: da=1;break;
                case S: da=1;db=1;break; case SW: db=1;break;
                case W: da=-1;db=1;break; case NW: da=-1;break;
                }
                int na=ca+da+2,nb=cb+db+2;
                return na>=0&&na<5&&nb>=0&&nb<5&&owned[na][nb];
            });
            g.translate(ox+(a-b)*64,oy+(a+b)*32);g.draw(path);
            g.translate(-ox-(a-b)*64,-oy-(a+b)*32);
        }
        g.dispose();
        byte[] data=((java.awt.image.DataBufferByte)mask.getRaster().getDataBuffer()).getData();
        int[] queue=new int[w*h];int head=0,tail=0;
        data[0]=1;queue[tail++]=0;
        // Enclosed foreign holes must also seed the exterior flood.
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)if(!owned[a+2][b+2]) {
            int p=(oy+(a+b)*32+32)*w+ox+(a-b)*64+64;
            if(data[p]==0){data[p]=1;queue[tail++]=p;}
        }
        while(head<tail) {
            int p=queue[head++],x=p%w;
            if(x>0&&data[p-1]==0){data[p-1]=1;queue[tail++]=p-1;}
            if(x<w-1&&data[p+1]==0){data[p+1]=1;queue[tail++]=p+1;}
            if(p>=w&&data[p-w]==0){data[p-w]=1;queue[tail++]=p-w;}
            if(p<w*(h-1)&&data[p+w]==0){data[p+w]=1;queue[tail++]=p+w;}
        }
        byte[] result=new byte[128*64];
        for(int y=0;y<64;y++)for(int x=0;x<128;x++)
            result[y*128+x]=(byte)(data[(oy+y)*w+ox+x]==1?0:1);
        return result;
    }

    private void prepareEdges() {
        edgeAlpha = new byte[OFFSETS.length][width * height];
        double hw = width / 2.0, hh = height / 2.0;
        // This band reaches beyond the first tile ring. Include second-ring
        // ownership to avoid visible resets at internal tile boundaries.
        double band = width * (72.0 / 128.0);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            double px = x + .5 - hw, py = y + .5 - hh;
            // Only tint our own diamond; never paint across the ownership edge.
            if (Math.abs(px) / hw + Math.abs(py) / hh > 1) continue;
            int p = y * width + x;
            for (int i = 0; i < OFFSETS.length; i++) {
                double ax = Math.abs(px - OFFSETS[i][0] * hw);
                double ay = Math.abs(py - OFFSETS[i][1] * hh);
                // Distance to the nearest point of the neighbouring diamond.
                double t = Math.max(0, Math.min(1, ((hw - ax) * hw + ay * hh) / (hw * hw + hh * hh)));
                double distance = Math.hypot(ax - hw * (1 - t), ay - hh * t);
                double fade = Math.max(0, 1 - distance / band);
                fade = fade * fade * (3 - 2 * fade);
                edgeAlpha[i][p] = (byte) Math.round(128 * fade);
            }
        }
    }
}
