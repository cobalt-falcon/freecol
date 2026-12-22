/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.common.model;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.ImageCache;
import net.sf.freecol.common.resources.SVGImageResource;
import net.sf.freecol.common.resources.ResourceFactory;
import net.sf.freecol.util.test.FreeColTestCase;

/** Shared composition/save contracts; no game UI or external services required. */
public class HeraldryTest extends FreeColTestCase {
    public void testOrdinaryChargeClassificationChiefCantonAndUSUnion() throws Exception {
        var library=catalog();
        for(String id:List.of("billet","cross_pattee_2color","escutcheon","star")) {
            assertTrue(id,library.charges().contains(id));assertFalse(id,library.isOrdinary(id));
            assertTrue(library.chargeResource(id).getResourceLocator().toString().contains("/charges/"));
        }
        assertFalse(library.charges().contains("circle"));assertFalse(library.charges().contains("diamond"));
        assertTrue(library.isOrdinary("chief"));assertTrue(library.isOrdinary("canton"));
        var chief=library.chargeResource("chief").getImage();var canton=library.chargeResource("canton").getImage();
        assertEquals(0xffff0000,chief.getRGB(250,50));assertEquals(0,chief.getRGB(250,250)>>>24);
        assertEquals(0xffff0000,canton.getRGB(50,50));assertEquals(0,canton.getRGB(250,50)>>>24);
        assertEquals(0,canton.getRGB(50,250)>>>24);
        var flag=new HeraldryRenderer(new ImageCache()).render(library,HeraldryAttribution.parse("plain:us_stars_and_stripes"),HeraldryRenderer.Form.FLAG,750,500);
        assertEquals("US union retains its authored ordinary and overflow",library.tincture("azure").getRGB(),flag.getRGB(290,260));
        assertEquals(library.tincture("gules").getRGB(),flag.getRGB(650,260));
        assertEquals(library.tincture("argent").getRGB(),flag.getRGB(650,280));
    }

    public void testExternalOrdinariesAndDivisionsAreFiveHundredPixelSVGs() throws Exception {
        var library=catalog();int ordinaries=0;
        for(String id:library.charges())if(library.isOrdinary(id)) {
            assertTrue(id,library.chargeResource(id) instanceof SVGImageResource);
            assertEquals(id,new java.awt.Dimension(500,500),library.chargeResource(id).getImageSize());
            assertTrue(library.chargeResource(id).getResourceLocator().toString().contains("/ordinaries/"));
            ordinaries++;
        }
        assertEquals(15,ordinaries);
        for(String id:library.divisions()) {
            assertTrue(id,library.divisionResource(id) instanceof SVGImageResource);
            assertEquals(id,new java.awt.Dimension(500,500),library.divisionResource(id).getImageSize());
        }
        assertEquals(13,library.divisions().size());
    }

    public void testOrdinaryBleedIsAuthoredInSVGNotAddedByRenderer() throws Exception {
        var directory=java.nio.file.Files.createTempDirectory("freecol-pattern-bleed-");
        try {
            var library=catalog();var defs=library.definitionsProperties();
            var resources=new net.sf.freecol.common.resources.ResourceMapping();resources.addAll(library.resources());
            for(int kind=0;kind<4;kind++) {
                String id="bleed_"+kind;
                var file=directory.resolve(id+".svg");
                String rect=kind==0?"x='100' y='100' width='300' height='300'":kind==1?"width='500' height='500'":"width='500' height='650'";
                String clip=kind==3?"<defs><clipPath id='clip'><rect x='100' y='100' width='300' height='300'/></clipPath></defs>":"";
                java.nio.file.Files.writeString(file,"<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500' viewBox='0 0 500 500' overflow='visible'>"+clip+"<rect "+rect+" fill='#ff0000'"+(kind==3?" clip-path='url(#clip)'":"")+"/></svg>");
                resources.add(HeraldryLibrary.ORDINARY_PREFIX+id,new SVGImageResource(id,file.toUri()));
                resources.add("heraldry.ordinary.colors."+id,new net.sf.freecol.common.resources.StringResource("count",java.net.URI.create("file:/%221%22")));
                defs.setProperty(id+".colors","none");defs.setProperty(id+".charge.1",id);
                defs.setProperty(id+".charge.1.scale","1");defs.setProperty(id+".charge.1.mask1","gules");
                
            }
            var test=new HeraldryLibrary(defs,library.flagsProperties(),library.armsProperties(),resources);
            var renderer=new HeraldryRenderer(new ImageCache());
            var flag=renderer.render(test,HeraldryAttribution.parse("plain:bleed_0"),HeraldryRenderer.Form.FLAG,750,500);
            int minX=750,maxX=-1,minY=500,maxY=-1;
            for(int y=0;y<500;y++)for(int x=0;x<750;x++)if((flag.getRGB(x,y)>>>24)>0) {
                minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);
            }
            assertEquals("Flag ordinary must use nominal viewport without automatic inset/overscan",450,maxX-minX+1,1);
            assertEquals(300,maxY-minY+1,1);assertEquals(150,minX);assertEquals(100,minY);
            var without=renderer.render(test,HeraldryAttribution.parse("plain:bleed_1"),HeraldryRenderer.Form.SHIELD,450,500);
            var with=renderer.render(test,HeraldryAttribution.parse("plain:bleed_2"),HeraldryRenderer.Form.SHIELD,450,500);
            assertEquals("No renderer-generated overscan",0,without.getRGB(225,475)>>>24);
            assertEquals("SVG path outside its 500px viewport must remain visible",255,with.getRGB(225,475)>>>24);
            var clipped=renderer.render(test,HeraldryAttribution.parse("plain:bleed_3"),HeraldryRenderer.Form.FLAG,500,500);
            assertEquals("Explicit SVG clip paths must remain active",0,clipped.getRGB(50,250)>>>24);
            assertEquals(255,clipped.getRGB(250,250)>>>24);
            assertFalse(test.renderFingerprint().isEmpty());
        } finally {
            try(var files=java.nio.file.Files.list(directory)){for(var file:files.collect(java.util.stream.Collectors.toList()))java.nio.file.Files.delete(file);}
            java.nio.file.Files.delete(directory);
        }
    }

    public void testOrdinarySourceEditsInvalidateCacheAndReportMissingFile() throws Exception {
        var path=java.nio.file.Files.createTempFile("freecol-pattern-edit-", ".svg");
        try {
            var library=catalog();var defs=library.definitionsProperties();
            defs.setProperty("external_ordinary.colors","none");defs.setProperty("external_ordinary.charge.1","cross");
            defs.setProperty("external_ordinary.charge.1.scale","1");
            defs.setProperty("external_ordinary.charge.1.mask1","gules");defs.setProperty("external_ordinary.charge.1.mask2","vert");
            String previous=null;var renderer=new HeraldryRenderer(new ImageCache());
            for(int edit=0;edit<2;edit++) {
                java.nio.file.Files.writeString(path,"<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'><rect width='500' height='500' fill='"+(edit==0?"#ff0000":"#00ff00")+"'/></svg>");
                var resources=new net.sf.freecol.common.resources.ResourceMapping();resources.addAll(library.resources());
                resources.add(HeraldryLibrary.ORDINARY_PREFIX+"cross",new SVGImageResource("edited-pattern-"+edit,path.toUri()));
                resources.add("heraldry.ordinary.colors.cross",new net.sf.freecol.common.resources.StringResource("count",java.net.URI.create("file:/%222%22")));
                var test=new HeraldryLibrary(defs,library.flagsProperties(),library.armsProperties(),resources);
                if(previous!=null)assertFalse("SVG edits must invalidate generated images",previous.equals(test.renderFingerprint()));
                previous=test.renderFingerprint();
                var image=renderer.render(test,HeraldryAttribution.parse("plain:external_ordinary"),HeraldryRenderer.Form.FLAG,500,500);
                assertEquals("Ordinary must be drawn from the actual SVG, not hardcoded geometry",library.tincture(edit==0?"gules":"vert").getRGB(),image.getRGB(250,250));
            }
            java.nio.file.Files.delete(path);
            var resources=new net.sf.freecol.common.resources.ResourceMapping();resources.addAll(library.resources());
            resources.add(HeraldryLibrary.ORDINARY_PREFIX+"cross",new SVGImageResource("missing-pattern",path.toUri()));
            try {
                new HeraldryLibrary(defs,library.flagsProperties(),library.armsProperties(),resources);
                fail("Missing SVG ordinary must not fall back to hardcoded geometry");
            } catch(IllegalArgumentException ex) {
                assertTrue(ex.getMessage(),ex.getMessage().contains("heraldic ordinary 'cross'"));
                assertTrue(ex.getMessage(),ex.getMessage().contains(path.toString()));
                assertTrue(ex.getMessage(),ex.getMessage().contains(HeraldryLibrary.ORDINARY_PREFIX+"cross"));
            }
        } finally {java.nio.file.Files.deleteIfExists(path);}
    }

    public void testFourColourSVGDivisionAndThreeColourStripes() throws Exception {
        var library=catalog();var defs=library.definitionsProperties();
        defs.setProperty("svg_quarters.colors","none");defs.setProperty("svg_quarters.division","quartered");
        defs.setProperty("svg_quarters.colors","gules,vert,azure,or");
        defs.setProperty("svg_stripes.colors","none");defs.setProperty("svg_stripes.division","tricolor_horizontal");
        defs.setProperty("svg_stripes.colors","gules,vert,azure");
        library=library.rebuild(defs,library.flagsProperties(),library.armsProperties());var renderer=new HeraldryRenderer(new ImageCache());
        var quarters=renderer.render(library,HeraldryAttribution.parse("plain:svg_quarters"),HeraldryRenderer.Form.FLAG,500,500);
        String[] palette={"gules","vert","azure","or"};
        for(int i=0;i<4;i++)assertEquals(library.tincture(palette[i]).getRGB(),quarters.getRGB(125+i%2*250,125+i/2*250));
        var stripes=renderer.render(library,HeraldryAttribution.parse("plain:svg_stripes"),HeraldryRenderer.Form.FLAG,750,500);
        String[] three={"gules","vert","azure"};
        for(int i=0;i<3;i++)assertEquals(library.tincture(three[i]).getRGB(),stripes.getRGB(375,83+i*166));
    }

    public void testFullScaleFlagArtworkFitsFivePercentMarginAndKeepsAspect() throws Exception {
        var directory = java.nio.file.Files.createTempDirectory("freecol-flag-margin-");
        try {
            var library = catalog();
            var resources = new net.sf.freecol.common.resources.ResourceMapping(); resources.addAll(library.resources());
            int[][] sizes = {{500,500}, {500,250}, {250,500}, {500,250}};
            String[] ids = {"margin_a", "margin_b", "margin_c", "margin_d"};
            for (int kind = 0; kind < sizes.length; kind++) {
                int iw = sizes[kind][0], ih = sizes[kind][1];
                var path = directory.resolve("charge_" + kind + (kind == 3 ? ".png" : ".svg"));
                if (kind == 3) {
                    BufferedImage png = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_ARGB);
                    var g = png.createGraphics(); g.setColor(Color.RED); g.fillRect(0,0,iw,ih); g.dispose();
                    javax.imageio.ImageIO.write(png,"png",path.toFile());
                    resources.add("image.heraldry.charge.margin_proof", new net.sf.freecol.common.resources.ImageResource("margin-png",path.toUri()));
                } else {
                    java.nio.file.Files.writeString(path,"<svg xmlns='http://www.w3.org/2000/svg' width='"+iw+"' height='"+ih+"'>"
                        +"<rect width='"+iw+"' height='"+ih+"' fill='red'/></svg>");
                    resources.add("image.heraldry.charge.margin_proof", new SVGImageResource("margin-svg-"+kind,path.toUri()));
                }
                var definitions = library.definitionsProperties();
                for (String id : ids) {
                    definitions.setProperty(id+".colors","none");definitions.setProperty(id+".charge.1","margin_proof");
                    definitions.setProperty(id+".charge.1.mask1","or");definitions.setProperty(id+".charge.1.scale","1");
                }
                var test = new HeraldryLibrary(definitions,library.flagsProperties(),library.armsProperties(),resources);
                var renderer = new HeraldryRenderer(new ImageCache());
                for (var style : HeraldryAttribution.Style.values()) {
                    var attribution = new HeraldryAttribution(style,java.util.Arrays.asList(ids).subList(0,style.fields));
                    BufferedImage image = renderer.render(test,attribution,HeraldryRenderer.Form.FLAG,750,500);
                    for (int i = 0; i < style.fields; i++) {
                        int fw = style == HeraldryAttribution.Style.PER_PALE || style == HeraldryAttribution.Style.QUARTERED ? 375 : 750;
                        int fh = style == HeraldryAttribution.Style.PER_FESS || style == HeraldryAttribution.Style.QUARTERED ? 250 : 500;
                        int left = style == HeraldryAttribution.Style.PER_PALE ? i*fw : style == HeraldryAttribution.Style.QUARTERED ? i%2*fw : 0;
                        int top = style == HeraldryAttribution.Style.PER_FESS ? i*fh : style == HeraldryAttribution.Style.QUARTERED ? i/2*fh : 0;
                        int minX=750,minY=500,maxX=-1,maxY=-1;
                        for(int y=top;y<top+fh;y++)for(int x=left;x<left+fw;x++)if((image.getRGB(x,y)>>>24)>0){
                            minX=Math.min(minX,x);minY=Math.min(minY,y);maxX=Math.max(maxX,x);maxY=Math.max(maxY,y);
                        }
                        double factor=Math.min(.9*fw/iw,.9*fh/ih), cw=factor*iw,ch=factor*ih;
                        assertEquals("Width distorted: "+kind+"/"+style,cw,maxX-minX+1,2);
                        assertEquals("Height distorted: "+kind+"/"+style,ch,maxY-minY+1,2);
                        assertEquals(left+fw/2.0,(minX+maxX+1)/2.0,1);
                        assertEquals(top+fh/2.0,(minY+maxY+1)/2.0,1);
                        assertTrue("Horizontal margin lost",minX>=left+.05*fw-1 && maxX+1<=left+.95*fw+1);
                        assertTrue("Vertical margin lost",minY>=top+.05*fh-1 && maxY+1<=top+.95*fh+1);
                    }
                    if(style==HeraldryAttribution.Style.PLAIN){
                        var outline=HeraldryRenderer.getPlacementOutlines(test,test.definition(ids[0]).charges.get(0),HeraldryRenderer.Form.FLAG,750,500).get(0).getBounds2D();
                        double factor=Math.min(675.0/iw,450.0/ih);
                        assertEquals(iw*factor,outline.getWidth(),.00001);assertEquals(ih*factor,outline.getHeight(),.00001);
                    }
                }
            }
        } finally {
            try(var files=java.nio.file.Files.list(directory)){for(var path:files.collect(java.util.stream.Collectors.toList()))java.nio.file.Files.delete(path);}
            java.nio.file.Files.delete(directory);
        }
    }

    public void testCompactFlagGeometryHasMarginWhileCrossStillSpansField() throws Exception {
        var library=catalog();var defs=library.definitionsProperties();
        for(String shape:new String[]{"star","cross"}){
            String id="margin_"+shape;defs.setProperty(id+".colors","none");defs.setProperty(id+".charge.1",shape);
            defs.setProperty(id+".charge.1.mask1","or");defs.setProperty(id+".charge.1.scale","1");
        }
        library=library.rebuild(defs,library.flagsProperties(),library.armsProperties());var renderer=new HeraldryRenderer(new ImageCache());
        var circle=renderer.render(library,HeraldryAttribution.parse("plain:margin_star"),HeraldryRenderer.Form.FLAG,750,500);
        assertEquals(0,circle.getRGB(375,24)>>>24);assertEquals(0,circle.getRGB(375,475)>>>24);
        assertEquals(255,circle.getRGB(375,250)>>>24);
        var cross=renderer.render(library,HeraldryAttribution.parse("plain:margin_cross"),HeraldryRenderer.Form.FLAG,750,500);
        for(int[] point:new int[][]{{375,0},{375,499},{0,250},{749,250}})
            assertTrue("Cross no longer reaches flag edge",(cross.getRGB(point[0],point[1])>>>24)>0);
    }

    public void testMissingChargeFileReportsResourcePathAndDesign() throws Exception {
        var directory = java.nio.file.Files.createTempDirectory("freecol-missing-charge-");
        try {
            var library = catalog();
            var resources = new net.sf.freecol.common.resources.ResourceMapping(); resources.addAll(library.resources());
            var missing = directory.resolve("renamed-charge.svg");
            resources.add("image.heraldry.charge.missing_file", new SVGImageResource("missing-file", missing.toUri()));
            var properties = library.definitionsProperties();
            properties.setProperty("broken_design.colors", "none");
            properties.setProperty("broken_design.charge.1", "missing_file");
            try {
                new HeraldryLibrary(properties, library.flagsProperties(), library.armsProperties(), resources);
                fail("Missing artwork must prevent an invalid catalog fingerprint");
            } catch (IllegalArgumentException ex) {
                // This is the top-level message shown by the editor's error dialog.
                assertTrue(ex.getMessage(), ex.getMessage().contains("heraldic charge 'missing_file'"));
                assertTrue(ex.getMessage(), ex.getMessage().contains(missing.toString()));
                assertTrue(ex.getMessage(), ex.getMessage().contains("image.heraldry.charge.missing_file"));
                assertTrue(ex.getMessage(), ex.getMessage().contains("broken_design"));
                assertTrue(ex.getMessage(), ex.getMessage().contains("Check that the file exists"));
                assertTrue(ex.getCause() instanceof java.io.IOException);
            }
        } finally { java.nio.file.Files.deleteIfExists(directory); }
    }

    public void testChargeAnchorsAndIndependentOrdinaryGeometry() throws Exception {
        var source = java.nio.file.Files.createTempFile("freecol-centred-charge-", ".svg");
        try {
            java.nio.file.Files.writeString(source, "<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'>"
                + "<circle cx='250' cy='250' r='245' fill='red'/></svg>");
            var library = catalog();
            var resources = new net.sf.freecol.common.resources.ResourceMapping(); resources.addAll(library.resources());
            resources.add("image.heraldry.charge.centred_test", new SVGImageResource("centred-test", source.toUri()));
            var definitions = library.definitionsProperties();
            String[] ids = {"centre_a", "centre_b", "centre_c", "centre_d"};
            String[] colors = {"or", "argent", "purpure", "vert"};
            for (int i = 0; i < ids.length; i++) {
                String id = ids[i];
                definitions.setProperty(id + ".colors", "none");
                definitions.setProperty(id + ".charge.1", "cross");
                definitions.setProperty(id + ".charge.1.mask1", "gules");
                definitions.setProperty(id + ".charge.1.scale", "1");
                definitions.setProperty(id + ".charge.2", "centred_test");
                definitions.setProperty(id + ".charge.2.mask1", colors[i]);
                definitions.setProperty(id + ".charge.2.scale", ".5");
            }
            library = new HeraldryLibrary(definitions, library.flagsProperties(), library.armsProperties(), resources);
            var renderer = new HeraldryRenderer(new ImageCache());
            for (int size : new int[]{64, 301, 500}) for (var form : HeraldryRenderer.Form.values()) {
                var plane = HeraldryRenderer.getChargePlane("cross", form, size, size);
                assertEquals(plane, HeraldryRenderer.getChargePlane("centred_test", form, size, size));
                for (var style : HeraldryAttribution.Style.values()) {
                    var fields = java.util.Arrays.asList(ids).subList(0, style.fields);
                    var attribution = new HeraldryAttribution(style, fields);
                    var image = renderer.render(library, attribution, form, size, size);
                    for (int i = 0; i < style.fields; i++) {
                        var fieldPlane = HeraldryRenderer.getChargePlane("centred_test", form, size, size, style, i);
                        int left = (int)Math.floor(fieldPlane.getX()), top = (int)Math.floor(fieldPlane.getY());
                        int width = (int)Math.ceil(fieldPlane.getMaxX()) - left, height = (int)Math.ceil(fieldPlane.getMaxY()) - top;
                        int color = library.tincture(colors[i]).getRGB();
                        int minX = size, minY = size, maxX = -1, maxY = -1;
                        for (int y = Math.max(0,top); y < Math.min(size,top + height); y++) for (int x = Math.max(0,left); x < Math.min(size,left + width); x++)
                            if (image.getRGB(x,y) == color) { minX = Math.min(minX,x); minY = Math.min(minY,y); maxX = Math.max(maxX,x); maxY = Math.max(maxY,y); }
                        assertTrue("Charge disappeared: " + form + "/" + style + "/" + size, maxX >= minX);
                        if (form == HeraldryRenderer.Form.FLAG) {
                            assertEquals("Charge shifted horizontally", fieldPlane.getCenterX(), (minX + maxX + 1) / 2.0, .6);
                            assertEquals("Charge shifted vertically", fieldPlane.getCenterY(), (minY + maxY + 1) / 2.0, .6);
                        }
                        double cx=fieldPlane.getCenterX(),cy=fieldPlane.getCenterY();
                        assertEquals("Charge does not cover its declared anchor", color, image.getRGB((int)Math.round(cx),(int)Math.round(cy)));
                    }
                }
            }
            var charge = library.definition("centre_a").charges.get(1);
            for (var form : HeraldryRenderer.Form.values()) {
                var centre = HeraldryRenderer.getChargePlane("cross", form, 301, 301);
                var outline = HeraldryRenderer.getPlacementOutlines(library, charge, form, 301, 301).get(0).getBounds2D();
                assertEquals("Editor outline horizontal centre", centre.getCenterX(), outline.getCenterX(), .00001);
                assertEquals("Editor outline vertical centre", centre.getCenterY(), outline.getCenterY(), .00001);
                var physical = HeraldryRenderer.createMaskShape(form, 301, 301).getBounds2D();
                if (form == HeraldryRenderer.Form.SHIELD) {
                    assertEquals("Shield centre should be raised slightly", physical.getY() + physical.getHeight() * .45,
                        centre.getCenterY(), .6);
                    var cross = library.definition("centre_a").charges.get(0);
                    var extent = HeraldryRenderer.getPlacementOutlines(library, cross, form, 301, 301).get(0).getBounds2D();
                    assertEquals("Pattern viewport must not be automatically enlarged",physical.getWidth(),extent.getWidth(),.00001);
                    assertEquals("Pattern viewport must not be automatically enlarged",HeraldryRenderer.getLayerPlane(library,"cross",form,301,301).getHeight(),extent.getHeight(),.00001);
                    var image = renderer.render(library, HeraldryAttribution.parse("plain:centre_a"), form, 301, 301);
                    assertEquals("Cross leaves a gap at the shield bottom", library.tincture("gules").getRGB() & 0xffffff,
                        image.getRGB(150, 298) & 0xffffff);
                } else assertEquals("Flag centre must stay unchanged", physical.getCenterY(), centre.getCenterY(), .00001);
            }
        } finally { java.nio.file.Files.deleteIfExists(source); }
    }

    public void testDefinitionHasNoPlayerOrOutputPurpose() throws Exception {
        var library=catalog();var definitions=library.definitionsProperties();
        definitions.setProperty("shared.colors","none");
        definitions.setProperty("shared.charge.1","arrows_crossed");
        var result=library.rebuild(definitions,library.flagsProperties(),library.armsProperties());
        assertTrue(result.definitionIds().contains("shared"));
        for(boolean shield:new boolean[]{false,true})
            for(var attribution:result.attributions(shield).values())assertFalse(attribution.getFields().contains("shared"));
        var renderer=new HeraldryRenderer(new ImageCache());
        var design=HeraldryAttribution.parse("plain:shared");
        for(var form:HeraldryRenderer.Form.values())assertNotNull(renderer.render(result,design,form,150,150));
    }

    public void testTransparentDesignUsesNationUnderlayAndSeparateCacheEntries() throws Exception {
        var library = catalog();
        var properties = library.definitionsProperties();
        properties.setProperty("overlay.colors", "none");
        properties.setProperty("overlay.charge.1", "billet");
        properties.setProperty("overlay.charge.1.mask1", "argent");
        properties.setProperty("overlay.charge.1.scale", ".3");
        library = library.rebuild(properties, library.flagsProperties(), library.armsProperties());
        var design = new HeraldryAttribution(HeraldryAttribution.Style.PLAIN, "overlay");
        var renderer = new HeraldryRenderer(new ImageCache());
        var red = renderer.withBackground(Color.RED);
        var blue = renderer.withBackground(Color.BLUE);
        var flag = red.render(library, design, HeraldryRenderer.Form.FLAG, 120, 80);
        var other = blue.render(library, design, HeraldryRenderer.Form.FLAG, 120, 80);
        assertEquals(Color.RED.getRGB(), flag.getRGB(2, 2));
        assertEquals(Color.BLUE.getRGB(), other.getRGB(2, 2));
        assertEquals(library.tincture("argent").getRGB(), flag.getRGB(60, 40));
        assertEquals(flag.getRGB(60, 40), other.getRGB(60, 40));
        assertSame(flag, red.render(library, design, HeraldryRenderer.Form.FLAG, 120, 80));
        var shield = blue.render(library, design, HeraldryRenderer.Form.SHIELD, 80, 100);
        assertEquals(0, shield.getRGB(0, 99) >>> 24);
        assertEquals(Color.BLUE.getRGB(), shield.getRGB(12, 8));
        var transparent = renderer.render(library, design, HeraldryRenderer.Form.FLAG, 120, 80);
        assertEquals(0, transparent.getRGB(2, 2));
    }

    public void testSVGIllustratorFallbackAndGradientPaints() throws Exception {
        String xml = "<?xml version='1.0'?><!DOCTYPE svg [<!ENTITY ai 'urn:illustrator'>]>"
            + "<svg xmlns='http://www.w3.org/2000/svg' xmlns:i='&ai;' width='100' height='20'>"
            + "<defs><linearGradient id='g'><stop stop-color='red'/><stop offset='1' stop-color='blue'/></linearGradient></defs>"
            + "<switch><foreignObject requiredExtensions='&ai;'/><g i:extraneous='self' color='red'>"
            + "<rect width='40' height='20' fill='currentColor'/><rect x='40' width='60' height='20' fill='url(#g)'/>"
            + "</g><rect width='100' height='20' fill='black'/></switch></svg>";
        var path = java.nio.file.Files.createTempFile("freecol-svg-fallback-", ".svg");
        try {
            java.nio.file.Files.writeString(path, xml);
            var vector = new SVGImageResource("svg-fallback", path.toUri());
            BufferedImage image = new BufferedImage(100, 20, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            // Replacement colours are themselves mask colours: apply exactly once.
            vector.paint(g, 100, 20, Color.GREEN, Color.BLUE, Color.GREEN); g.dispose();
            assertEquals(Color.GREEN.getRGB(), image.getRGB(20, 10));
            assertEquals(Color.GREEN.getRGB(), image.getRGB(70, 10));
        } finally { java.nio.file.Files.deleteIfExists(path); }
    }

    public void testAllBuiltInArtworkChargesUseSVG() throws Exception {
        HeraldryLibrary lib = catalog();
        int vectors = 0;
        for (String id : lib.charges()) {
            if (lib.isOrdinary(id)) continue;
            assertTrue(id, lib.chargeResource(id) instanceof SVGImageResource);
            assertTrue(id, lib.chargeResource(id).getImageSize().width > 0);
            // A valid transparent SVG is also useful as an authoring placeholder.
            assertNotNull(id, lib.chargeResource(id).getImage(new java.awt.Dimension(96, 96), false));
            vectors++;
        }
        assertTrue("No SVG charge resources registered", vectors > 0);
    }

    public void testSVGArrowsRecolorBeforeAntialiasing() throws Exception {
        SVGImageResource arrows = (SVGImageResource)catalog().chargeResource("arrows_crossed");
        for (int size : new int[] { 39, 113, 500, 801 }) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            arrows.paint(g, size, size, Color.WHITE, Color.WHITE, Color.WHITE);
            g.dispose();
            int visible = 0;
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                Color pixel = new Color(image.getRGB(x, y), true);
                if (pixel.getAlpha() == 0) continue;
                visible++;
                assertEquals("Red/green mask leaked into antialiased edge", pixel.getRed(), pixel.getGreen());
                assertEquals("Blue mask leaked into antialiased edge", pixel.getRed(), pixel.getBlue());
            }
            assertTrue("Empty vector at " + size, visible > size);
        }
    }

    public void testSVGStylesAlphaAndUnassignedMasks() throws Exception {
        String xml = "<svg xmlns='http://www.w3.org/2000/svg' width='120' height='40' viewBox='10 20 120 40'>"
            + "<style>.red {fill:rgb(255,0,0)} .blue {fill:#00f}</style>"
            + "<g transform='translate(10 20)'><rect class='red' width='40' height='40' fill-opacity='.5'/>"
            + "<g fill='#0f0'><rect x='40' width='40' height='40'/></g>"
            + "<rect class='blue' x='80' width='40' height='40'/><path d='M0 39 H120' stroke='black'/>"
            + "</g></svg>";
        var path = java.nio.file.Files.createTempFile("freecol-svg-mask-", ".svg");
        try {
            java.nio.file.Files.writeString(path, xml);
            var vector = (SVGImageResource)new ResourceFactory().createResource("image.test", "svg-test", path.toUri());
            assertEquals(new java.awt.Dimension(120, 40), vector.getImageSize());
            BufferedImage image = new BufferedImage(120, 40, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            vector.paint(g, 120, 40, Color.YELLOW, null, Color.MAGENTA);
            g.dispose();
            Color red = new Color(image.getRGB(20, 20), true);
            assertEquals(0xffff00, red.getRGB() & 0xffffff);
            assertTrue(red.getAlpha() >= 126 && red.getAlpha() <= 129);
            assertEquals("Unassigned inherited green fill", 0, image.getRGB(60, 20));
            assertEquals(Color.MAGENTA.getRGB(), image.getRGB(100, 20));
            assertEquals("Fixed black outline changed", 0, image.getRGB(60, 39) & 0xffffff);
            // Alternating palettes must not mutate a shared cached document's paints.
            g = image.createGraphics();
            g.setComposite(java.awt.AlphaComposite.Clear); g.fillRect(0, 0, 120, 40);
            g.setComposite(java.awt.AlphaComposite.SrcOver);
            vector.paint(g, 120, 40, Color.CYAN, Color.YELLOW, null);
            g.dispose();
            assertEquals(Color.YELLOW.getRGB(), image.getRGB(60, 20));
            assertEquals(0, image.getRGB(100, 20));
        } finally { java.nio.file.Files.deleteIfExists(path); }
    }

    public void testSVGLoadsFromZippedModResources() throws Exception {
        var path = java.nio.file.Files.createTempFile("freecol-svg-mod-", ".zip");
        try {
            try (var zip = new java.util.zip.ZipOutputStream(java.nio.file.Files.newOutputStream(path))) {
                zip.putNextEntry(new java.util.zip.ZipEntry("charge.svg"));
                zip.write(("<svg xmlns='http://www.w3.org/2000/svg' width='20' height='20'>"
                    + "<circle cx='10' cy='10' r='8' fill='#ff0000'/></svg>")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                zip.closeEntry();
            }
            java.net.URI uri = java.net.URI.create("jar:" + path.toUri() + "!/charge.svg");
            var vector = new SVGImageResource("zip-svg-test", uri);
            BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            vector.paint(g, 40, 40, Color.WHITE, null, null); g.dispose();
            assertEquals(Color.WHITE.getRGB(), image.getRGB(20, 20));
            assertEquals(0, image.getRGB(0, 0));
            vector.clean();
            assertEquals(new java.awt.Dimension(20, 20), vector.getImageSize());
        } finally { java.nio.file.Files.deleteIfExists(path); }
    }
    public void testSharedLayoutAndSplitAnchorsAtEveryResolution() {
        for(int size:new int[]{50,100,500})for(var style:HeraldryAttribution.Style.values()) {
            var shield=HeraldryRenderer.createMaskShape(HeraldryRenderer.Form.SHIELD,size,size).getBounds2D();
            for(int i=0;i<style.fields;i++) {
                var p=HeraldryRenderer.getChargePlane("",HeraldryRenderer.Form.SHIELD,size,size,style,i);
                boolean columns=style==HeraldryAttribution.Style.PER_PALE||style==HeraldryAttribution.Style.QUARTERED;
                boolean rows=style==HeraldryAttribution.Style.PER_FESS||style==HeraldryAttribution.Style.QUARTERED;
                double x=columns?(.25+.5*(style==HeraldryAttribution.Style.QUARTERED?i%2:i)):.5;
                double y=rows?(.225+.45*(style==HeraldryAttribution.Style.QUARTERED?i/2:i)):.45;
                assertEquals(shield.getX()+x*shield.getWidth(),p.getCenterX(),.000001);
                assertEquals(shield.getY()+y*shield.getHeight(),p.getCenterY(),.000001);
                assertEquals(shield.getWidth()/(columns?2:1),p.getWidth(),.000001);
                assertEquals(shield.getHeight()*.9/(rows?2:1),p.getHeight(),.000001);
            }
        }
    }
    public void testDivisionAndSplitUseTheSameShapeTransformation() throws Exception {
        var library=catalog();var defs=library.definitionsProperties();
        defs.setProperty("axis_a.colors","gules");defs.setProperty("axis_b.colors","argent");
        defs.setProperty("axis_div.division","per_fess");defs.setProperty("axis_div.colors","gules,argent");
        library=library.rebuild(defs,library.flagsProperties(),library.armsProperties());
        var renderer=new HeraldryRenderer(new ImageCache());
        for(var form:HeraldryRenderer.Form.values()) {
            int width=form==HeraldryRenderer.Form.SHIELD?450:750;
            var division=renderer.render(library,HeraldryAttribution.parse("plain:axis_div"),form,width,500);
            var split=renderer.render(library,HeraldryAttribution.parse("perFess:axis_a,axis_b"),form,width,500);
            int boundary=form==HeraldryRenderer.Form.SHIELD?225:250;
            assertEquals(library.tincture("gules").getRGB(),split.getRGB(width/2,boundary-1));
            assertEquals(library.tincture("argent").getRGB(),split.getRGB(width/2,boundary));
            assertEquals(library.tincture("gules").getRGB(),division.getRGB(width/2,boundary-1));
            assertEquals(library.tincture("argent").getRGB(),division.getRGB(width/2,boundary));
        }
        defs.setProperty("axis_div.division","quartered");defs.setProperty("axis_div.colors","gules,argent,azure,vert");
        defs.setProperty("axis_c.colors","azure");defs.setProperty("axis_d.colors","vert");
        library=library.rebuild(defs,library.flagsProperties(),library.armsProperties());
        var split=renderer.render(library,HeraldryAttribution.parse("quartered:axis_a,axis_b,axis_c,axis_d"),HeraldryRenderer.Form.SHIELD,450,500);
        var division=renderer.render(library,HeraldryAttribution.parse("plain:axis_div"),HeraldryRenderer.Form.SHIELD,450,500);
        assertEquals(library.tincture("azure").getRGB(),split.getRGB(100,230));
        assertEquals(library.tincture("azure").getRGB(),division.getRGB(100,230));
    }
    public void testNominalShieldOutlinesMatchRotatedArtworkAtEveryResolution() throws Exception {
        var file = java.nio.file.Files.createTempFile("freecol-nominal-", ".svg");
        try {
            java.nio.file.Files.writeString(file, "<svg xmlns='http://www.w3.org/2000/svg' width='500' height='250'>"
                + "<rect width='500' height='250' fill='red'/></svg>");
            var library = catalog();
            var resources = new net.sf.freecol.common.resources.ResourceMapping();
            resources.addAll(library.resources());
            resources.add("image.heraldry.charge.fit_probe", new SVGImageResource("fit-probe", file.toUri()));
            var defs = library.definitionsProperties();
            defs.setProperty("probe.charge.1", "fit_probe");
            defs.setProperty("probe.charge.1.mask1", "azure");
            defs.setProperty("probe.charge.1.scale", ".4");
            defs.setProperty("probe.charge.1.width", ".75");
            defs.setProperty("probe.charge.1.rotation", "90");
            defs.setProperty("probe.charge.1.mirror", "true");
            library = new HeraldryLibrary(defs, library.flagsProperties(), library.armsProperties(), resources);
            var renderer = new HeraldryRenderer(new ImageCache());
            var charge = library.definition("probe").charges.get(0);
            for (int size : new int[]{150, 300, 500}) {
                var outline = HeraldryRenderer.getPlacementOutlines(library, charge, HeraldryRenderer.Form.SHIELD,
                    size, size).get(0);
                var bounds = outline.getBounds2D();
                assertEquals(size * .5, bounds.getCenterX(), .00001);
                assertEquals(size * .45, bounds.getCenterY(), .00001);
                assertEquals(size * .162, bounds.getWidth(), .00001);
                assertEquals(size * .243, bounds.getHeight(), .00001);
                var image = renderer.render(library, HeraldryAttribution.parse("plain:probe"),
                    HeraldryRenderer.Form.SHIELD, size, size);
                var ink = colorBounds(image, library.tincture("azure").getRGB());
                assertEquals(bounds.getMinX(), ink.getMinX(), 1);
                assertEquals(bounds.getMinY(), ink.getMinY(), 1);
                assertEquals(bounds.getMaxX(), ink.getMaxX(), 1);
                assertEquals(bounds.getMaxY(), ink.getMaxY(), 1);
            }
        } finally { java.nio.file.Files.deleteIfExists(file); }
    }

    public void testCompositeFitKeepsSparseChargesAndProtectsEachInstance() throws Exception {
        var file = java.nio.file.Files.createTempFile("freecol-composite-", ".svg");
        try {
            java.nio.file.Files.writeString(file, "<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'>"
                + "<rect width='500' height='500' fill='red'/></svg>");
            var library = catalog();
            var resources = new net.sf.freecol.common.resources.ResourceMapping();
            resources.addAll(library.resources());
            resources.add("image.heraldry.charge.fit_probe", new SVGImageResource("fit-probe", file.toUri()));
            var defs = library.definitionsProperties();
            defs.setProperty("blank_fit.colors", "none");
            defs.setProperty("sparse_fit.colors", "none");
            defs.setProperty("sparse_fit.charge.1", "fit_probe");
            defs.setProperty("sparse_fit.charge.1.mask1", "azure");
            defs.setProperty("sparse_fit.charge.1.scale", ".15");
            defs.setProperty("sparse_fit.charge.1.x", ".2");
            defs.setProperty("sparse_fit.charge.1.y", ".2");
            for (String id : new String[]{"large_fit", "mixed_fit"}) {
                defs.setProperty(id + ".colors", "gules");
                defs.setProperty(id + ".charge.1", "cross");
                defs.setProperty(id + ".charge.1.mask1", "argent");
                defs.setProperty(id + ".charge.1.scale", "1");
                defs.setProperty(id + ".charge.2", "fit_probe");
                defs.setProperty(id + ".charge.2.mask1", "or");
                defs.setProperty(id + ".charge.2.scale", ".55");
            }
            defs.setProperty("mixed_fit.charge.3", "fit_probe");
            defs.setProperty("mixed_fit.charge.3.mask1", "azure");
            defs.setProperty("mixed_fit.charge.3.scale", ".05");
            defs.setProperty("mixed_fit.charge.3.x", ".93");
            defs.setProperty("mixed_fit.charge.3.y", ".9");
            for (String id : new String[]{"rows_fit", "singles_fit"}) {
                defs.setProperty(id + ".charge.1", "fit_probe");
                defs.setProperty(id + ".charge.1.mask1", "azure");
                defs.setProperty(id + ".charge.1.scale", ".2");
                defs.setProperty(id + ".charge.1.y", ".875");
            }
            defs.setProperty("rows_fit.charge.1.x", ".8125");
            defs.setProperty("rows_fit.charge.1.spacingX", ".25");
            defs.setProperty("rows_fit.charge.1.arrangement", "2");
            defs.setProperty("singles_fit.charge.1.x", ".6875");
            defs.setProperty("singles_fit.charge.2", "fit_probe");
            defs.setProperty("singles_fit.charge.2.mask1", "azure");
            defs.setProperty("singles_fit.charge.2.scale", ".2");
            defs.setProperty("singles_fit.charge.2.x", ".9375");
            defs.setProperty("singles_fit.charge.2.y", ".875");
            library = new HeraldryLibrary(defs, library.flagsProperties(), library.armsProperties(), resources);
            var renderer = new HeraldryRenderer(new ImageCache());
            var form = HeraldryRenderer.Form.SHIELD;
            int blue = library.tincture("azure").getRGB(), gold = library.tincture("or").getRGB();
            for (var style : HeraldryAttribution.Style.values()) {
                var fields = new java.util.ArrayList<>(java.util.Collections.nCopies(style.fields, "blank_fit"));
                fields.set(0, "sparse_fit");
                var image = renderer.render(library, new HeraldryAttribution(style, fields), form, 500, 500);
                var plane = HeraldryRenderer.getChargePlane("", form, 500, 500, style, 0);
                var ink = colorBounds(image, blue);
                assertEquals(plane.getX() + .2 * plane.getWidth(), ink.getCenterX(), 1);
                assertEquals(plane.getY() + .2 * plane.getHeight(), ink.getCenterY(), 1);
                assertEquals(.9 * .15 * Math.min(plane.getWidth(), plane.getHeight()), ink.getWidth(), 2);
            }
            String prefix = "quartered:sparse_fit,blank_fit,blank_fit,";
            var alone = renderer.render(library, HeraldryAttribution.parse(prefix + "large_fit"), form, 500, 500);
            var fitted = renderer.render(library, HeraldryAttribution.parse(prefix + "mixed_fit"), form, 500, 500);
            var original = colorBounds(alone, gold);
            var group = colorBounds(fitted, gold);
            assertTrue("The tiny charge must constrain the shared factor", group.getWidth() < original.getWidth() * .85);
            assertEquals(original.getCenterX(), group.getCenterX(), 1);
            assertEquals(original.getCenterY(), group.getCenterY(), 1);
            int bluePixels = 0;
            for (int y = 0; y < 500; y++) for (int x = 0; x < 500; x++) {
                if (fitted.getRGB(x, y) == blue && y >= 225) bluePixels++;
                if (y < 225) assertEquals(alone.getRGB(x, y), fitted.getRGB(x, y));
            }
            assertTrue("The tiny flank charge remains visible", bluePixels > 4);
            assertEquals(library.tincture("argent").getRGB(), fitted.getRGB(362, 245));
            assertEquals(library.tincture("gules").getRGB(), fitted.getRGB(400, 250));

            var rows = renderer.render(library, HeraldryAttribution.parse(prefix + "rows_fit"), form, 500, 500);
            var singles = renderer.render(library, HeraldryAttribution.parse(prefix + "singles_fit"), form, 500, 500);
            assertFalse(colorBounds(rows, blue).isEmpty());
            assertTrue(java.util.Arrays.equals(rows.getRGB(0, 0, 500, 500, null, 0, 500),
                singles.getRGB(0, 0, 500, 500, null, 0, 500)));

            var portugal = renderer.render(library, HeraldryAttribution.parse(prefix + "portugal_royal"), form, 500, 500);
            assertTrue("The royal design should retain visible gold in the lower quarter",
                colorBounds(portugal, gold).getMinY() > 225);

            for (String id : new String[]{"large_fit", "mixed_fit"}) {
                var plain = renderer.render(library, HeraldryAttribution.parse("plain:" + id), form, 500, 500);
                assertEquals(222, colorBounds(plain, gold).getWidth(), 2);
            }
        } finally { java.nio.file.Files.deleteIfExists(file); }
    }

    private static java.awt.Rectangle colorBounds(java.awt.image.BufferedImage image, int color) {
        var bounds = new java.awt.Rectangle(0, 0, -1, -1);
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            if (image.getRGB(x, y) == color) bounds.add(new java.awt.Rectangle(x, y, 1, 1));
        }
        assertFalse("Expected visible ink", bounds.isEmpty());
        return bounds;
    }

    private HeraldryLibrary catalog() throws Exception {
        return HeraldryLibrary.load(List.of(new FreeColDataFile(FreeColDirectories.getBaseDirectory())));
    }
    public void testSplitsRetainIndependentRepeatedDefinitions() {
        var plain = new HeraldryAttribution(HeraldryAttribution.Style.PLAIN,"holland_lion");
        assertFalse(plain.equals(new HeraldryAttribution(HeraldryAttribution.Style.QUARTERED,
            "holland_lion","holland_lion","holland_lion","holland_lion")));
        assertFalse(new HeraldryAttribution(HeraldryAttribution.Style.PER_PALE,"holland_lion","nassau_lion").equals(
            new HeraldryAttribution(HeraldryAttribution.Style.QUARTERED,"holland_lion","nassau_lion","holland_lion","nassau_lion")));
        assertFalse(new HeraldryAttribution(HeraldryAttribution.Style.PER_FESS,"holland_lion","nassau_lion").equals(
            new HeraldryAttribution(HeraldryAttribution.Style.QUARTERED,"holland_lion","holland_lion","nassau_lion","nassau_lion")));
    }
    public void testThreeMasksPreserveAlphaAndUnassignedMasksDisappear() {
        var image = new BufferedImage(4,1,BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0,0,0x80ff0000); image.setRGB(1,0,0x4000ff00);
        image.setRGB(2,0,0xff0000ff); image.setRGB(3,0,0xa0123456);
        var result = HeraldryRenderer.recolor(image,Color.YELLOW,Color.MAGENTA,null);
        assertEquals(0x80ffff00,result.getRGB(0,0)); assertEquals(0x40ff00ff,result.getRGB(1,0));
        assertEquals(0,result.getRGB(2,0)); assertEquals(0xa0123456,result.getRGB(3,0));
    }
    public void testActiveNationalDefaultsAreDistinct() throws Exception {
        var library = catalog();
        for (boolean shield : new boolean[]{false,true}) {
            var seen = new HashSet<HeraldryAttribution>();
            for (String id : new String[]{"dutch","english","french","spanish","portuguese","danish","swedish","russian"})
                for (String status : new String[]{"","REF","Indep"})
                    assertTrue("Duplicate " + (shield ? "arms " : "flag ") + id + status,
                        seen.add(library.attribution(id + status,shield)));
            var nativeIdentities = new HashSet<String>();
            for (String id : new String[]{"apache","arawak","aztec","cherokee","inca","iroquois","sioux","tupi","pirate"})
                assertTrue("Duplicate native/pirate appearance " + id, nativeIdentities.add(
                    library.attribution(id,shield).canonicalKey() + ":" + library.nationColor(id).getRGB()));
        }
    }
    public void testIdentityDoesNotChangeNationStatusOrDiscovery() {
        Game game = getStandardGame("classic"); Player player = game.getPlayerByNationId("model.nation.dutch");
        var nation = player.getNation(); var type = player.getPlayerType(); var world = player.getNewLandName();
        Color nationColor = nation.getColor();
        var flag = new HeraldryAttribution(HeraldryAttribution.Style.PER_PALE,"holland_lion","nassau_lion");
        player.setNationalIdentity(new NationalIdentity("New Netherlands","New Netherlanders",Color.MAGENTA,flag,flag));
        assertSame(nation,player.getNation()); assertEquals(type,player.getPlayerType()); assertEquals(world,player.getNewLandName());
        assertEquals(nationColor,nation.getColor()); assertEquals(Color.MAGENTA,player.getNationColor());
        assertEquals(flag,player.getHeraldryAttribution(false));
    }
    public void testOneDefinitionRendersBothShapesAndUsesSharedCache() throws Exception {
        var library = catalog(); var renderer = new HeraldryRenderer(new ImageCache());
        var attribution = library.attribution("dutch",false);
        var flag = renderer.render(library,attribution,HeraldryRenderer.Form.FLAG,120,80);
        assertNotNull(flag); assertSame(flag,renderer.render(library,attribution,HeraldryRenderer.Form.FLAG,120,80));
        var shield = renderer.render(library,attribution,HeraldryRenderer.Form.SHIELD,80,100);
        assertEquals(0,shield.getRGB(0,99) >>> 24); assertEquals(255,shield.getRGB(40,20) >>> 24);
    }
    public void testNamesAreBoundedAndSafeForExistingSaveNames() {
        assertTrue(NationalIdentity.validName("New Netherlanders"));
        assertFalse(NationalIdentity.validName("../invalid"));
        assertFalse(NationalIdentity.validName("bad\nname"));
        assertFalse(NationalIdentity.validName("a".repeat(81)));
        assertFalse(NationalIdentity.validName("  name  "));
    }
}
