/**
 *  Copyright (C) 2002-2024   The FreeCol Team
 *
 *  This file is part of FreeCol.
 *
 *  FreeCol is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  FreeCol is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with FreeCol.  If not, see <http://www.gnu.org/licenses/>.
 */

package net.sf.freecol.server.model;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.List;

import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.AbstractUnit;
import net.sf.freecol.common.model.Building;
import net.sf.freecol.common.model.Colony;
import net.sf.freecol.common.model.CombatModel;
import net.sf.freecol.common.model.NationSummary;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Player.PlayerType;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.model.Unit.UnitState;
import net.sf.freecol.server.ServerTestHelper;
import net.sf.freecol.util.test.FreeColTestCase;


/** The chances when the king attacks, and the rule for walls (alpha 12). */
public class IndependenceOddsTest extends FreeColTestCase {

    private static final String[] WALLS = {
        null, "model.building.stockade", "model.building.fort", "model.building.fortress"
    };

    private ServerGame game;
    private ServerPlayer dutch, king;
    private Colony colony;
    private Tile beach;


    @Override
    protected void setUp() throws Exception {
        super.setUp();
        this.game = (ServerGame)ServerTestHelper.startServerGame(getTestMap());
        ServerTestHelper.getServer().ensureEuropeanStates();
        this.dutch = getServerPlayer(this.game, "model.nation.dutch");
        this.king = (ServerPlayer)this.dutch.getMotherCountry();
        this.colony = getStandardColony(3, 5, 5);
        this.beach = this.game.getMap().getTile(5, 5).getNeighbourOrNull(
            net.sf.freecol.common.model.Direction.N);
    }

    @Override
    protected void tearDown() throws Exception {
        ServerTestHelper.stopServerGame();
        super.tearDown();
    }

    private void remove(Building b) throws Exception {
        final java.lang.reflect.Method m
            = Colony.class.getDeclaredMethod("removeBuilding", Building.class);
        m.setAccessible(true);
        m.invoke(this.colony, b);
    }

    private void wall(String id) throws Exception {
        final Building old = this.colony.getStockade();
        if (old != null) remove(old);
        if (id != null) {
            this.colony.addBuilding(new ServerBuilding(this.game, this.colony,
                spec().getBuildingType(id)));
        }
        this.colony.invalidateCache();
    }

    private void support(int percent) {
        this.colony.modifyLiberty(-this.colony.getLiberty());
        this.colony.modifyLiberty(Colony.LIBERTY_PER_REBEL
            * this.colony.getUnitCount() * percent / 100);
        assertEquals(percent, this.colony.getSonsOfLiberty(), 1);
    }

    private Unit guard(String type, String role) {
        final Unit u = new ServerUnit(this.game, this.colony.getTile(), this.dutch,
                                      spec().getUnitType(type), spec().getRole(role));
        dig(u);
        return u;
    }

    private static void dig(Unit u) {
        u.setMovesLeft(u.getInitialMovesLeft());
        u.setState(UnitState.FORTIFYING);
        u.setState(UnitState.FORTIFIED);
    }

    private NationSummary.Attack foretold() {
        return new NationSummary(this.king, this.dutch).getAttack(this.colony);
    }

    /** The worst that the units of the king can really do. */
    private int real() {
        final CombatModel cm = this.game.getCombatModel();
        double win = 0.0;
        for (AbstractUnit au : this.king.getMilitaryReserve().getLandUnitsList()) {
            final Unit u = new ServerUnit(this.game, this.beach, this.king,
                au.getType(spec()), au.getRole(spec()));
            final Unit d = this.colony.getTile().getDefendingUnit(u);
            win = Math.max(win, cm.calculateCombatOdds(u, d).win);
            u.dispose();
        }
        return (int)Math.round(100.0 - 100.0 * win);
    }


    /** What we tell before the war is what happens in the war. */
    public void testAsInTheWar() throws Exception {
        assertTrue("The king has an army",
            !this.king.getMilitaryReserve().getLandUnitsList().isEmpty());
        final String[][] guards = { null,
            { "model.unit.freeColonist", "model.role.soldier" },
            { "model.unit.veteranSoldier", "model.role.dragoon" },
            { "model.unit.artillery", "model.role.default" } };
        for (String[] g : guards) {
            final Unit guard = (g == null) ? null : guard(g[0], g[1]);
            for (String w : WALLS) {
                wall(w);
                int last = -1;
                for (int support : new int[] { 0, 50, 100 }) {
                    support(support);
                    final String what = guard + " " + w + " " + support;
                    final NationSummary.Attack a = foretold();
                    assertNotNull(what, a);
                    this.dutch.changePlayerType(PlayerType.REBEL);
                    assertEquals(what, real(), a.holds);
                    assertEquals("The same when the war is on: " + what,
                                 a.holds, foretold().holds);
                    this.dutch.changePlayerType(PlayerType.COLONIAL);
                    if (guard != null) assertEquals(what, guard.getId(), a.defender);
                    assertTrue("Support helps: " + what, a.holds > last);
                    last = a.holds;
                }
            }
            if (guard != null) guard.dispose();
        }
    }

    /** A better wall is never worse, and digging in always helps. */
    public void testWalls() throws Exception {
        final Unit guard = guard("model.unit.freeColonist", "model.role.soldier");
        final CombatModel cm = this.game.getCombatModel();
        final Unit enemy = new ServerUnit(this.game, this.beach, this.king,
            spec().getUnitType("model.unit.kingsRegular"), spec().getRole("model.role.infantry"));
        double base = 0.0;
        final double[] expect = { 1.5, 3.0, 3.75, 4.5 };
        for (int i = 0; i < WALLS.length; i++) {
            wall(WALLS[i]);
            guard.setState(UnitState.ACTIVE);
            final double up = cm.getDefencePower(enemy, guard);
            dig(guard);
            final double down = cm.getDefencePower(enemy, guard);
            assertEquals(1.5, down / up, 0.01);
            if (i == 0) base = up;
            assertEquals(WALLS[i], expect[i], down / base, 0.01);
        }
    }

    /** Only for our own king, and nothing is left behind in the game. */
    public void testOnlyOurKing() {
        final int objects = this.game.getFreeColGameObjectList().size(),
            next = Integer.parseInt(String.valueOf(this.game.getNextId())),
            units = this.king.getUnitCount();
        assertNotNull(foretold());
        assertEquals(objects, this.game.getFreeColGameObjectList().size());
        assertEquals("No number is used", next + 1, this.game.getNextId());
        assertEquals(units, this.king.getUnitCount());
        final Player french = this.game.getPlayerByNationId("model.nation.french");
        assertNull(new NationSummary(this.king, french).getAttack(this.colony));
        assertNull(new NationSummary(french, this.dutch).getAttack(this.colony));
        assertNull(new NationSummary(this.dutch, this.dutch).getAttack(this.colony));
        this.dutch.changePlayerType(PlayerType.INDEPENDENT);
        assertNull("The war is over", foretold());
    }

    public void testMessage() throws Exception {
        guard("model.unit.artillery", "model.role.default");
        final NationSummary ns = new NationSummary(this.king, this.dutch);
        final StringWriter sw = new StringWriter();
        try (FreeColXMLWriter xw = new FreeColXMLWriter(sw,
                FreeColXMLWriter.WriteScope.toClient(this.dutch))) {
            ns.toXML(xw);
        }
        final NationSummary read = new NationSummary();
        try (FreeColXMLReader xr = new FreeColXMLReader(new StringReader(sw.toString()))) {
            xr.nextTag();
            read.readFromXML(xr);
        }
        final NationSummary copy = new NationSummary();
        copy.copyIn(read);
        for (NationSummary n : List.of(read, copy)) {
            assertEquals(ns.getAttack(this.colony).holds, n.getAttack(this.colony).holds);
            assertEquals(ns.getAttack(this.colony).defender, n.getAttack(this.colony).defender);
            assertEquals(ns.getArmedForces().size(), n.getArmedForces().size());
        }
    }
}
