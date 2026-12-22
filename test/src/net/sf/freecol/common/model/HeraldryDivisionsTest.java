package net.sf.freecol.common.model;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import net.sf.freecol.client.gui.images.HeraldryRenderer;
import net.sf.freecol.client.gui.panel.HeraldryDefinitionPanel;
import net.sf.freecol.common.io.FreeColDataFile;
import net.sf.freecol.common.io.FreeColDirectories;
import net.sf.freecol.common.model.heraldry.*;
import net.sf.freecol.common.resources.*;
import net.sf.freecol.util.test.FreeColTestCase;

public class HeraldryDivisionsTest extends FreeColTestCase {
    private HeraldryLibrary catalog() throws Exception {
        return HeraldryLibrary.load(List.of(new FreeColDataFile(FreeColDirectories.getBaseDirectory())));
    }
    private static Component find(Container parent, String name) {
        for (Component c : parent.getComponents()) {
            if (name.equals(c.getName())) return c;
            if (c instanceof Container) { Component result=find((Container)c,name);if(result!=null)return result; }
        }
        return null;
    }
    private static void layout(Container parent) {
        parent.doLayout();
        for(Component child:parent.getComponents())if(child instanceof Container)layout((Container)child);
    }
    public void testCountsComeFromDivisionResourcesAndAreLimitedToFive() throws Exception {
        var library=catalog();
        assertEquals(1,library.divisionColorCount("plain"));
        assertEquals(3,library.divisionColorCount("tricolor_horizontal"));
        assertEquals(3,library.divisionColorCount("tricolor_vertical"));
        assertEquals(4,library.divisionColorCount("quartered"));
        for(String id:library.divisions())assertTrue(library.divisionColorCount(id)<=5);
        var definitions=library.definitionsProperties();definitions.setProperty("bad.colors","gules,or");
        try {library.rebuild(definitions,library.flagsProperties(),library.armsProperties());fail("Excess plain colours accepted");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("requires 1"));}
        definitions.setProperty("bad.colors","none");definitions.setProperty("bad.base","gules");
        try {library.rebuild(definitions,library.flagsProperties(),library.armsProperties());fail("Removed background property accepted");}
        catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("bad.base"));}
    }
    public void testEditorTruncatesColoursAndAppendsNoneWithoutNationOrPurposeControls() throws Exception {
        var current=new AtomicReference<>(catalog());
        SwingUtilities.invokeAndWait(()->{
            var panel=new HeraldryDefinitionPanel(current::get,new HeraldryRenderer(new ImageCache()),
                p->current.set(current.get().rebuild(p,current.get().flagsProperties(),current.get().armsProperties())),(a,b)->{},id->{});
            panel.selectDefinition("russia_tricolor");
            assertNull(find(panel,"heraldry.previewNation"));assertNull(find(panel,"heraldry.designPurpose"));
            JComboBox<?> division=(JComboBox<?>)find(panel,"heraldry.division");
            assertNotNull(find(panel,"heraldry.tincture.3"));assertNull(find(panel,"heraldry.tincture.4"));
            division.setSelectedItem("per_pale");
            assertEquals(2,current.get().definition("russia_tricolor").colors.size());
            assertNull(find(panel,"heraldry.tincture.3"));
            division.setSelectedItem("tricolor_vertical");
            assertEquals(List.of("argent","azure","none"),current.get().definition("russia_tricolor").colors);
            division.setSelectedItem("quartered");
            assertEquals("none",current.get().definition("russia_tricolor").colors.get(3));
            division.setSelectedItem("plain");
            assertEquals("argent",current.get().definitionsProperties().getProperty("russia_tricolor.colors"));
            assertNull(current.get().definitionsProperties().getProperty("russia_tricolor.base"));
        });
        var file=Files.createTempFile("heraldry-division-", ".properties");
        try {
            HeraldryLibrary.save(file,current.get().definitionsProperties());
            assertTrue(Files.readString(file).contains("russia_tricolor.colors=argent\n"));
        } finally {Files.deleteIfExists(file);}
    }
    public void testDivisionHasStraightMappingAndAuthoredOverflowToShieldTip() throws Exception {
        var file=Files.createTempFile("heraldry-straight-", ".svg");
        try {
            Files.writeString(file,"<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'>"
                +"<rect width='300' height='500' fill='#ff0000'/><rect x='300' width='200' height='500' fill='#00ff00'/>"
                +"<rect y='500' width='500' height='100' fill='#0000ff'/></svg>");
            var library=catalog();var resources=new ResourceMapping();resources.addAll(library.resources());
            resources.add(HeraldryLibrary.DIVISION_PREFIX+"probe",new SVGImageResource("probe",file.toUri()));
            resources.add("heraldry.division.colors.probe",new StringResource("count",java.net.URI.create("file:/%223%22")));
            var definitions=library.definitionsProperties();definitions.setProperty("probe.division","probe");definitions.setProperty("probe.colors","gules,vert,azure");
            library=new HeraldryLibrary(definitions,library.flagsProperties(),library.armsProperties(),resources);
            var renderer=new HeraldryRenderer(new ImageCache());var design=HeraldryAttribution.parse("plain:probe");
            var shield=renderer.render(library,design,HeraldryRenderer.Form.SHIELD,500,500);
            for(int y:new int[]{40,250,380}) {
                assertEquals(library.tincture("gules").getRGB(),shield.getRGB(293,y));
                assertEquals(library.tincture("vert").getRGB(),shield.getRGB(297,y));
            }
            assertEquals("Authored overflow was clipped or warped",library.tincture("azure").getRGB(),shield.getRGB(250,475));
            assertEquals(0,shield.getRGB(20,250)>>>24);
            var flag=renderer.render(library,design,HeraldryRenderer.Form.FLAG,750,500);
            assertEquals(library.tincture("gules").getRGB(),flag.getRGB(448,480));
            assertEquals(library.tincture("vert").getRGB(),flag.getRGB(452,480));
            resources.add(HeraldryLibrary.ORDINARY_PREFIX+"probe",new SVGImageResource("ordinary-probe",file.toUri()));
            resources.add("heraldry.ordinary.colors.probe",new StringResource("ordinary-count",java.net.URI.create("file:/%223%22")));
            definitions.setProperty("layered.colors","none");definitions.setProperty("layered.charge.1","probe");
            definitions.setProperty("layered.charge.1.scale","1");
            definitions.setProperty("layered.charge.1.mask1","gules");definitions.setProperty("layered.charge.1.mask2","vert");definitions.setProperty("layered.charge.1.mask3","azure");
            library=new HeraldryLibrary(definitions,library.flagsProperties(),library.armsProperties(),resources);
            var ordinary=renderer.render(library,HeraldryAttribution.parse("plain:layered"),HeraldryRenderer.Form.SHIELD,500,500);
            for(int y=0;y<500;y++)for(int x=0;x<500;x++)assertEquals("Ordinary must use exactly the division transform",shield.getRGB(x,y),ordinary.getRGB(x,y));
        } finally {Files.deleteIfExists(file);}
    }

    public void testShapeResourceSeparatesLayoutFromClippingAndKeepsBleed() throws Exception {
        var library=catalog();
        var shapeResource=library.resources().getImageResource("image.heraldry.mask.shield_shape");
        assertTrue(shapeResource instanceof SVGImageResource);
        var rectangle=((SVGImageResource)shapeResource).fieldShape().getBounds2D();
        assertEquals(new java.awt.geom.Rectangle2D.Double(25,0,450,450),rectangle);
        var contour=HeraldryRenderer.createMaskShape(HeraldryRenderer.Form.SHIELD,500,500);
        assertEquals(new java.awt.geom.Rectangle2D.Double(25,0,450,500),contour.getBounds2D());
        assertEquals(rectangle,HeraldryRenderer.getChargePlane("",HeraldryRenderer.Form.SHIELD,500,500));
        assertEquals(rectangle,HeraldryRenderer.getLayerPlane(library,"pale",HeraldryRenderer.Form.SHIELD,500,500));
        double[] xs={137.5,362.5,137.5,362.5},ys={112.5,112.5,337.5,337.5};
        for(int n=0;n<4;n++) {
            var quarter=HeraldryRenderer.getChargePlane("",HeraldryRenderer.Form.SHIELD,500,500,HeraldryAttribution.Style.QUARTERED,n);
            assertEquals(225.0,quarter.getWidth(),.000001);assertEquals(225.0,quarter.getHeight(),.000001);
            assertEquals(xs[n],quarter.getCenterX(),.000001);assertEquals(ys[n],quarter.getCenterY(),.000001);
        }
        var defs=library.definitionsProperties();
        defs.setProperty("uniform_pale.colors","none");defs.setProperty("uniform_pale.charge.1","pale");
        defs.setProperty("uniform_pale.charge.1.mask1","gules");defs.setProperty("uniform_pale.charge.1.scale","1");
        for(String division:library.divisions()) {
            String id="coverage_"+division;defs.setProperty(id+".division",division);
            defs.setProperty(id+".colors",String.join(",",java.util.Collections.nCopies(library.divisionColorCount(division),"argent")));
        }
        library=library.rebuild(defs,library.flagsProperties(),library.armsProperties());
        var renderer=new HeraldryRenderer(new ImageCache());
        var pale=renderer.render(library,HeraldryAttribution.parse("plain:uniform_pale"),HeraldryRenderer.Form.SHIELD,500,500);
        assertEquals("Shape reference must not clip at y=450",library.tincture("gules").getRGB(),pale.getRGB(250,490));
        for(String division:library.divisions())for(var style:HeraldryAttribution.Style.values()) {
            String id="coverage_"+division;
            var design=new HeraldryAttribution(style,java.util.Collections.nCopies(style.fields,id));
            var image=renderer.render(library,design,HeraldryRenderer.Form.SHIELD,500,500);
            for(int y=451;y<499;y++)for(int x=25;x<475;x++)if(contour.contains(x-1,y-1,2,2))
                assertTrue("Missing authored bleed: "+division+"/"+style+" at "+x+","+y,(image.getRGB(x,y)>>>24)>100);
        }
        var changedResources=new ResourceMapping();changedResources.addAll(library.resources());
        var file=Files.createTempFile("shape-fingerprint-", ".svg");
        try {
            Files.writeString(file,"<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'><rect x='25' y='0' width='450' height='440'/></svg>");
            changedResources.add("image.heraldry.mask.shield_shape",new SVGImageResource("changed-shape",file.toUri()));
            var changed=new HeraldryLibrary(defs,library.flagsProperties(),library.armsProperties(),changedResources);
            assertFalse("Shape edits must invalidate generated images and fits",library.renderFingerprint().equals(changed.renderFingerprint()));
        } finally {Files.deleteIfExists(file);}
    }

    public void testSectionsCollapseWithoutEditingAndLayerOptionsStayIndependent() throws Exception {
        var initial=catalog();var definitions=initial.definitionsProperties();
        definitions.setProperty("sections.colors","none");
        definitions.setProperty("sections.charge.10","cross");
        definitions.setProperty("sections.charge.10.mask1","gules");
        definitions.setProperty("sections.charge.20","lion_passant");
        definitions.setProperty("sections.charge.20.mask1","or");
        var current=new AtomicReference<>(initial.rebuild(definitions,initial.flagsProperties(),initial.armsProperties()));
        SwingUtilities.invokeAndWait(()->{
            var panel=new HeraldryDefinitionPanel(current::get,new HeraldryRenderer(new ImageCache()),
                p->current.set(current.get().rebuild(p,current.get().flagsProperties(),current.get().armsProperties())),(a,b)->{},id->{});
            panel.selectDefinition("sections");
            var before=current.get().definitionsProperties();
            for(String id:List.of("divisions","ordinaries","charges")){
                var toggle=(javax.swing.JToggleButton)find(panel,"heraldry.section."+id);
                var body=(Container)find(panel,"heraldry.section."+id+".content");
                assertNotNull(toggle);assertNotNull(body);
                boolean expanded=body.isVisible();toggle.doClick();assertEquals(!expanded,body.isVisible());
                toggle.doClick();assertEquals(expanded,body.isVisible());
            }
            assertEquals("Folding sections changed design data",before,current.get().definitionsProperties());
            var ordinaryBody=(Container)find(panel,"heraldry.section.ordinaries.content");
            var chargeBody=(Container)find(panel,"heraldry.section.charges.content");
            panel.setSize(1200,850);
            var ordinaryToggle=(javax.swing.JToggleButton)find(panel,"heraldry.section.ordinaries");
            ordinaryToggle.doClick();layout(panel);layout(panel);
            assertTrue("Expanded controls did not receive layout space",ordinaryBody.getHeight()>200);
            int expandedHeight=ordinaryBody.getParent().getHeight();
            ordinaryToggle.doClick();layout(panel);layout(panel);
            assertTrue("Collapsed section kept its expanded height",ordinaryBody.getParent().getHeight()<expandedHeight-200);
            assertNotSame(ordinaryBody,chargeBody);
            var ordinaryScale=(javax.swing.JSpinner)find(ordinaryBody,"heraldry.ordinaries.scale");
            var chargeScale=(javax.swing.JSpinner)find(chargeBody,"heraldry.charges.scale");
            assertNotNull(ordinaryScale);assertNotNull(chargeScale);
            ordinaryScale.setValue(.31);chargeScale.setValue(.72);
            assertEquals("0.31",current.get().definitionsProperties().getProperty("sections.charge.10.scale"));
            assertEquals("0.72",current.get().definitionsProperties().getProperty("sections.charge.20.scale"));
            ((JComboBox<?>)find(ordinaryBody,"heraldry.ordinaries.mask1")).setSelectedItem("azure");
            assertEquals("azure",current.get().definitionsProperties().getProperty("sections.charge.10.mask1"));
            assertEquals("or",current.get().definitionsProperties().getProperty("sections.charge.20.mask1"));
            assertEquals("none",current.get().definitionsProperties().getProperty("sections.colors"));
            ((javax.swing.JButton)find(ordinaryBody,"heraldry.ordinaries.duplicate")).doClick();
            assertEquals(3,current.get().definition("sections").charges.size());
            ((javax.swing.JButton)find(ordinaryBody,"heraldry.ordinaries.remove")).doClick();
            assertEquals(2,current.get().definition("sections").charges.size());
            assertEquals("0.72",current.get().definitionsProperties().getProperty("sections.charge.20.scale"));
            assertNotNull(((javax.swing.JPanel)find(panel,"heraldry.definitionColumn")).getBorder());
        });
    }
    public void testShieldPreviewHitUsesNominalOutlineAndShieldContour() throws Exception {
        var base = catalog();
        var defs = base.definitionsProperties();
        defs.setProperty("editor_probe.charge.1", "quina");
        defs.setProperty("editor_probe.charge.1.mask1", "azure");
        defs.setProperty("editor_probe.charge.1.scale", ".5");
        defs.setProperty("editor_probe.charge.1.x", ".85");
        defs.setProperty("editor_probe.charge.1.y", ".85");
        defs.setProperty("editor_probe.charge.1.rotation", "25");
        var library = base.rebuild(defs, base.flagsProperties(), base.armsProperties());
        var charge = library.definition("editor_probe").charges.get(0);
        SwingUtilities.invokeAndWait(() -> {
            var panel = new HeraldryDefinitionPanel(() -> library, new HeraldryRenderer(new ImageCache()),
                p -> {}, (a, b) -> {}, id -> {});
            panel.selectDefinition("editor_probe");
            var preview = find(panel, "heraldry.previewShield");
            assertNotNull(preview);
            var form = HeraldryRenderer.Form.SHIELD;
            var outline = HeraldryRenderer.getPlacementOutlines(library, charge, form, 300, 300).get(0);
            var mask = HeraldryRenderer.createMaskShape(form, 300, 300);
            try {
                var hit = preview.getClass().getDeclaredMethod("contains",
                    HeraldryCharge.class, java.awt.geom.Point2D.class);
                hit.setAccessible(true);
                boolean visible = false, clipped = false;
                for (int y = 160; y < 300; y += 4) for (int x = 170; x < 300; x += 4) {
                    var point = new java.awt.geom.Point2D.Double(x, y);
                    boolean expected = outline.contains(point) && mask.contains(point);
                    assertEquals(expected, hit.invoke(preview, charge, point));
                    visible |= expected;
                    clipped |= outline.contains(point) && !mask.contains(point);
                }
                assertTrue(visible);
                assertTrue(clipped);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    public void testFivePrimarySlotsKeepFixedBlackAndTransparency() throws Exception {
        var file=Files.createTempFile("heraldry-five-", ".svg");
        try {
            String[] masks={"ff0000","00ff00","0000ff","ffff00","00ffff"};
            StringBuilder svg=new StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' width='500' height='500'>");
            for(int i=0;i<5;i++)svg.append("<rect x='").append(i*100).append("' width='100' height='490' fill='#").append(masks[i]).append("'/>");
            svg.append("<rect y='490' width='500' height='10' fill='black'/></svg>");Files.writeString(file,svg);
            var vector=new SVGImageResource("five",file.toUri());var image=new BufferedImage(500,500,BufferedImage.TYPE_INT_ARGB);
            Color[] colors={Color.WHITE,Color.PINK,new Color(0,true),Color.ORANGE,Color.MAGENTA};
            var g=image.createGraphics();vector.paintDivision(g,colors);g.dispose();
            for(int i=0;i<5;i++)assertEquals(colors[i].getRGB(),image.getRGB(50+i*100,250));
            assertEquals(Color.BLACK.getRGB(),image.getRGB(250,495));
        } finally {Files.deleteIfExists(file);}
    }
}
