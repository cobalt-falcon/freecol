/* Copyright (C) 2026 FreeCol contributors. Licensed under GPL v2 or later. */
package net.sf.freecol.client.gui.images;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.concurrent.ThreadLocalRandom;

import net.sf.freecol.client.gui.ImageLibrary;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.FreeColGameObject;
import net.sf.freecol.common.model.IndianSettlement;
import net.sf.freecol.common.model.Ownable;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Role;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.resources.ImageResource;
import net.sf.freecol.common.resources.ResourceManager;
import net.sf.freecol.common.util.ImageUtils;

import static net.sf.freecol.common.util.StringUtils.lastPart;


/**
 * The picture of a meeting, from layers: the sky, the terrain where they
 * meet, our people at the left and the others at the right.  At each side
 * a leader stands before a group of people.
 *
 * The keys are image.negotiation.sky.TERRAIN, .terrain.TERRAIN and
 * .people.WHO_background or .people.WHO_foreground (the leader), with
 * TERRAIN such as plains or mixedForest.  WHO is colonist, traveler, scout
 * or military for Europeans, and native or native_armed for natives.  Then
 * can follow _17 or _18, the century of the clothes, and then _NATION for
 * people of one nation: scout_17_background, native_inca_foreground.  What
 * is not there falls back to something more general, see {@link #getLayer}.
 * The leader of a native capital, or of a native nation that speaks for
 * itself, is its chief if there is a picture such as native_inca_chief.
 * The general people are in graphics/negotiation/people, those of one nation
 * in graphics/nation/negotiation_people, both also in a mod.
 * The picture with _mask added is white where the cloth takes the colour of
 * the nation.  All people are drawn for the left side, looking to the right;
 * those at the right are mirrored.
 */
public final class MeetingPicture {

    private static final String KEY = "image.negotiation.";
    private static final String MASK = "_mask";
    public static final String BACKGROUND = "_background";
    public static final String FOREGROUND = "_foreground";

    /** Room between the two parties, as part of the height. */
    private static final double GAP = 0.02;

    /**
     * How far a group and its leader move from the middle in a wide picture,
     * as part of the room that is left beside them.
     */
    private static final double[] SPREAD = { 0.45, 0.12 };

    /** Where the feet of a group are in its picture, from above. */
    private static final double FEET = 305.0 / 320;

    /** The height of the shadow of a group, behind and before their feet. */
    private static final double[] SHADOW = { 0.05, -0.045 };

    /** The shadows of both groups in the size of the last time. */
    private final BufferedImage[] shadows = new BufferedImage[2];

    private final BufferedImage sky, terrain;
    /** Per side the group and then its leader, null if there is no picture. */
    private final BufferedImage[] left = new BufferedImage[2],
        right = new BufferedImage[2];


    /**
     * Make the picture of a meeting.
     *
     * @param our Our unit or settlement, or our player at a distance.
     * @param other The same for the others.
     */
    public MeetingPicture(FreeColGameObject our, FreeColGameObject other) {
        final Tile tile = getPlace(our, other);
        final String name = (tile == null) ? ""
            : lastPart(tile.getType().getId(), ".");
        final BufferedImage land = find("terrain." + name);
        final float snow = (land == null) ? 0f : tile.getSnow();
        if (land == null) { // No place, or terrain of a mod without a picture
            this.sky = find("background");
            this.terrain = null;
        } else {
            final BufferedImage winter = (snow > 0f) ? find("sky.snow") : null;
            this.sky = (winter != null) ? winter : find("sky." + name);
            this.terrain = (snow <= 0f) ? land : SnowImages.paintSprite(land,
                snow, tile.getSeason().getSnowColor());
        }

        final String[] layers = { BACKGROUND, FOREGROUND };
        for (int i = 0; i < layers.length; i++) {
            final String us = getLayer(our, layers[i]),
                them = getLayer(other, layers[i]);
            final int first = pick(us, -1);
            this.left[i] = getPicture(us, first, getPlayer(our));
            // Not the same faces at both sides, if there are more
            final BufferedImage p = getPicture(them,
                pick(them, (them != null && them.equals(us)) ? first : -1),
                getPlayer(other));
            this.right[i] = (p == null) ? null : ImageUtils.createMirroredImage(p);
        }
    }


    /**
     * Where does this meeting take place?
     *
     * @param our Our side.
     * @param other The other side.
     * @return The {@code Tile} of the settlement that is visited, or else
     *     of a unit on land, or of a ship; null if there is no such place.
     */
    public static Tile getPlace(FreeColGameObject our, FreeColGameObject other) {
        Tile ret = null; // None for players, who write a letter
        for (FreeColGameObject o : new FreeColGameObject[] { other, our }) {
            if (o instanceof Settlement) return ((Settlement)o).getTile();
            final Tile tile = (o instanceof Unit) ? ((Unit)o).getTile() : null;
            if (tile != null && (ret == null || !ret.isLand() && tile.isLand())) {
                ret = tile;
            }
        }
        return ret;
    }

    /**
     * Which people stand there?
     *
     * @param who A unit, settlement or player.
     * @return The first part of the name of their pictures.
     */
    public static String getPeople(FreeColGameObject who) {
        final Player player = getPlayer(who);
        final Unit unit = (who instanceof Unit) ? (Unit)who : null;
        final Role role = (unit == null) ? null : unit.getRole();
        if (player.isIndian()) {
            return (role != null && role.isOffensive()) ? "native_armed" : "native";
        } else if (unit == null || unit.isNaval()) {
            return "colonist";
        } else if ("model.role.scout".equals(role.getId())) {
            return "scout"; // Before the soldiers, scouts can fight a little
        } else if (role.isOffensive() || unit.hasAbility(Ability.BOMBARD)) {
            return "military";
        } else if (role.isDefaultRole()
                   && unit.getType().hasAbility(Ability.EXPERT_SCOUT)) {
            return "scout";
        } else {
            final Tile tile = unit.getTile();
            final boolean wagon = !unit.isPerson() && unit.canCarryGoods();
            final boolean inOpenCountry = tile != null && tile.isLand()
                && unit.getSettlement() == null;
            return (wagon || inOpenCountry) ? "traveler" : "colonist";
        }
    }

    /**
     * Which picture shows the group or the leader at one side?
     *
     * Natives of one tribe come before armed people of any tribe, so one
     * picture of a tribe is enough.  Travelers can be colonists.  Clothes of
     * the other century are better than nobody.
     *
     * @param who A unit, settlement or player.
     * @param layer {@link #BACKGROUND} or {@link #FOREGROUND}.
     * @return The key of the picture, after "people.", or null if none.
     */
    public static String getLayer(FreeColGameObject who, String layer) {
        final Player player = getPlayer(who);
        final String kind = getPeople(who), nation = "_"
            + ImageLibrary.getPictureName(player.getCultureResourceKey());
        if (FOREGROUND.equals(layer)
            && ((who instanceof IndianSettlement)
                ? ((IndianSettlement)who).isCapital()
                : who instanceof Player && player.isIndian())) {
            final String chief = "native" + nation + "_chief";
            if (exists("people." + chief)) return chief;
        }
        // The last age starts in 1700, unless the rules say otherwise
        final boolean late = player.getGame().getAge() >= 2;
        final String[][] times = { { (late) ? "_18" : "_17", "" },
                                   { (late) ? "_17" : "_18" } };
        final String[][] people = ("native_armed".equals(kind))
            ? new String[][] { { kind, nation }, { "native", nation },
                               { kind, "" }, { "native", "" } }
            : ("traveler".equals(kind))
            ? new String[][] { { kind, nation }, { kind, "" },
                               { "colonist", nation }, { "colonist", "" } }
            : new String[][] { { kind, nation }, { kind, "" } };
        for (String[] some : times) {
            for (String[] p : people) {
                for (String time : some) {
                    final String name = p[0] + time + p[1] + layer;
                    if (exists("people." + name)) return name;
                }
            }
        }
        return null;
    }

    private static Player getPlayer(FreeColGameObject o) {
        return (o instanceof Player) ? (Player)o : ((Ownable)o).getOwner();
    }

    private static boolean exists(String name) {
        return ResourceManager.getImageResource(KEY + name, false) != null;
    }

    private static BufferedImage find(String name) {
        return (exists(name)) ? ImageLibrary.getUnscaledImage(KEY + name) : null;
    }

    /** Pick one of the variations of a picture, not a given one. */
    private static int pick(String name, int not) {
        if (name == null) return 0;
        final int n = ResourceManager.getImageResource(KEY + "people." + name,
                                                       false).getNumberOfVariations();
        if (n <= 1) return 0;
        return (not < 0) ? ThreadLocalRandom.current().nextInt(n)
            : (not + 1 + ThreadLocalRandom.current().nextInt(n - 1)) % n;
    }

    private static BufferedImage getPicture(String name, int index, Player player) {
        if (name == null) return null;
        final ImageResource group
            = ResourceManager.getImageResource(KEY + "people." + name, false);
        final BufferedImage ret = group.getVariation(index).getImage();
        final ImageResource masks = ResourceManager.getImageResource(KEY
            + "people." + name + MASK, false);
        if (masks == null || ret == null || player.getNationColor() == null) {
            return ret;
        }
        // The variations come first, the picture without a number is last
        final boolean plain = index == group.getNumberOfVariations() - 1;
        if (!plain && index >= masks.getNumberOfVariations() - 1) return ret;
        BufferedImage mask = masks.getVariation((plain)
            ? masks.getNumberOfVariations() - 1 : index).getImage();
        if (mask == null) return ret;
        if (mask.getWidth() != ret.getWidth()
            || mask.getHeight() != ret.getHeight()) {
            mask = ImageUtils.createResizedImage(mask, ret.getWidth(),
                                                 ret.getHeight());
        }
        return UnitImages.colourCoat(ret, mask, player.getNationColor());
    }


    /**
     * Paint the picture.
     *
     * @param g The {@code Graphics2D} to paint on, clipped to the place.
     * @param x The left side.
     * @param y The upper side.
     * @param w The width.
     * @param h The height.
     */
    public void paint(Graphics2D g, int x, int y, int w, int h) {
        cover(g, this.sky, x, y, w, h);
        cover(g, this.terrain, x, y, w, h);
        final int gap = (int)Math.round(h * GAP), room = (w - gap) / 2;
        for (int i = 0; i < 2; i++) { // On the ground, behind everybody
            castShadow(g, (i == 0) ? this.left[0] : this.right[0], i,
                       (i == 0) ? x + room : x + w - room, y + h, room, h);
        }
        for (int i = 0; i < this.left.length; i++) {
            stand(g, this.left[i], x + room, y + h, room, h, SPREAD[i], true);
            stand(g, this.right[i], x + w - room, y + h, room, h, SPREAD[i], false);
        }
    }

    /**
     * The shadow of a group on the ground, right under their feet: their own
     * shape, almost flat, to both sides of the line they stand on.
     */
    private void castShadow(Graphics2D g, BufferedImage p, int side, int x,
                            int foot, int w, int h) {
        if (p == null) return;
        final double k = Math.min((double)h / p.getHeight(),
                                  (double)w / p.getWidth());
        final int pw = (int)Math.round(p.getWidth() * k),
            ph = (int)Math.round(p.getHeight() * k),
            r = Math.max(2, ph / 45), out
            = (int)Math.round((w - pw) * SPREAD[0]);
        if (this.shadows[side] == null
            || this.shadows[side].getHeight() != ph + 2 * r + 2) {
            final BufferedImage flat
                = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            final Graphics2D f = flat.createGraphics();
            f.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                               RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            final double ground = FEET * p.getHeight() * k;
            for (double height : SHADOW) {
                f.drawImage(p, new AffineTransform(k, 0, 0, height * k, 0,
                        ground * (1 - height)), null);
            }
            f.dispose();
            this.shadows[side] = ImageUtils.createShadow(flat, r, 0.7f);
        }
        g.drawImage(this.shadows[side], ((side == 0) ? x - pw - out : x + out)
            - r - 1, foot - ph - r - 1, null);
    }

    /** People stand on the lower edge, with their leader near the middle. */
    private static void stand(Graphics2D g, BufferedImage p, int x, int foot,
                              int w, int h, double spread, boolean left) {
        if (p == null) return;
        final double k = Math.min((double)h / p.getHeight(),
                                  (double)w / p.getWidth());
        final int pw = (int)Math.round(p.getWidth() * k),
            ph = (int)Math.round(p.getHeight() * k);
        final int out = (int)Math.round((w - pw) * spread);
        ImageUtils.drawScaled(g, p, (left) ? x - pw - out : x + out, foot - ph, pw, ph);
    }

    private static void cover(Graphics2D g, BufferedImage p, int x, int y,
                              int w, int h) {
        if (p == null) return;
        final double k = Math.max((double)w / p.getWidth(),
                                  (double)h / p.getHeight());
        final int pw = (int)Math.round(p.getWidth() * k),
            ph = (int)Math.round(p.getHeight() * k);
        ImageUtils.drawScaled(g, p, x - (pw - w) / 2, y - (ph - h) / 2, pw, ph);
    }
}
