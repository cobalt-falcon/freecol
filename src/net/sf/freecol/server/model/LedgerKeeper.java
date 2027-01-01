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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.stream.XMLStreamException;

import net.sf.freecol.common.debug.FreeColDebugger;
import net.sf.freecol.common.io.FreeColXMLReader;
import net.sf.freecol.common.io.FreeColXMLWriter;
import net.sf.freecol.common.model.Ability;
import net.sf.freecol.common.model.GoodsType;
import net.sf.freecol.common.model.Ledger;
import net.sf.freecol.common.model.Ledger.Figure;
import net.sf.freecol.common.model.Ledger.Kind;
import net.sf.freecol.common.model.Ledger.Page;
import net.sf.freecol.common.model.Ledger.Town;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Settlement;
import net.sf.freecol.common.model.Stance;
import net.sf.freecol.common.model.Tile;
import net.sf.freecol.common.model.Unit;


/**
 * Writes the ledger of a game: that of the whole world, and for each human
 * player what he saw of the map himself.  Nobody is sent more than he may
 * know, until his game is over.
 */
public final class LedgerKeeper {

    public static final String TAG = "ledgers";

    /** The identifiers of all countries, shared by all ledgers. */
    private final List<String> players = new ArrayList<>();

    private Ledger world = null;

    /** What each human player saw, and his own trade. */
    private final Map<String, Ledger> own = new LinkedHashMap<>();


    /**
     * Is there anything in it?
     *
     * @return True if there is.
     */
    public boolean isEmpty() {
        return this.world == null;
    }

    private int number(Player player) {
        int i = this.players.indexOf(player.getId());
        if (i < 0) {
            i = this.players.size();
            this.players.add(player.getId());
        }
        return i;
    }

    /**
     * Write down how things are.  More than once in a turn is no problem.
     *
     * @param game The {@code ServerGame}.
     */
    public synchronized void record(ServerGame game) {
        final net.sf.freecol.common.model.Map map = game.getMap();
        if (map == null) return;
        final int w = map.getWidth(), h = map.getHeight(),
            turn = game.getTurn().getNumber();
        if (this.world == null) this.world = new Ledger(w, h, this.players);
        if (this.world.getWidth() != w || this.world.getHeight() != h
            || this.world.getLastTurn() > turn) return; // Another game

        final Map<Player, Integer> numbers = new HashMap<>();
        for (Player p : game.getPlayers(p -> !p.isUnknownEnemy())
                 .collect(java.util.stream.Collectors.toList())) {
            numbers.put(p, number(p));
        }
        final Map<Player, Ledger> seen = new HashMap<>();
        for (Player p : numbers.keySet()) {
            if (p.isAI() || p.isDead()) continue;
            seen.put(p, this.own.computeIfAbsent(p.getId(),
                    k -> new Ledger(w, h, this.players)));
        }

        final Map<Player, Set<String>> known = new HashMap<>();
        seen.keySet().forEach(p -> known.put(p, new HashSet<>()));
        map.forEachTile(t -> {
                final int i = t.getY() * w + t.getX();
                this.world.putLand(turn, i, owner(numbers, t));
                seen.forEach((p, l) -> {
                        final Tile k = t.getKnownTile(p);
                        if (k == null) return;
                        l.putLand(turn, i, owner(numbers, k));
                        final Settlement s = k.getSettlement();
                        if (s == null || !numbers.containsKey(s.getOwner())) return;
                        known.get(p).add(s.getId());
                        l.put(turn, Kind.TOWNS, s.getId(), new Town(
                            numbers.get(s.getOwner()), t.getX(), t.getY(),
                            (p.owns(s)) ? people(s) : Ledger.NOT_KNOWN,
                            s.getName()).toString());
                    });
            });
        seen.forEach((p, l) -> l.keepOnly(turn, Kind.TOWNS, known.get(p)));

        final Set<String> towns = new HashSet<>(), countries = new HashSet<>();
        final List<Player> live = new ArrayList<>(numbers.keySet());
        live.removeIf(Player::isDead);
        for (Player p : live) {
            final int n = numbers.get(p);
            for (Settlement s : p.getSettlementList()) {
                if (s.getTile() == null) continue;
                towns.add(s.getId());
                this.world.put(turn, Kind.TOWNS, s.getId(), new Town(n,
                    s.getTile().getX(), s.getTile().getY(), people(s),
                    s.getName()).toString());
            }
            for (Player q : live) {
                final int m = numbers.get(q);
                final Stance stance = p.getStance(q);
                if (m <= n || stance == null || stance == Stance.UNCONTACTED) continue;
                this.world.put(turn, Kind.STANCES, Ledger.pair(n, m), stance.name());
            }
            if (p.isMetropole()) continue; // Not a country over here
            countries.add(Integer.toString(n));
            this.world.put(turn, Kind.FIGURES, Integer.toString(n),
                Ledger.figures(p.getSettlementCount(), p.getUnitCount(),
                    p.calculateStrength(false), p.calculateStrength(true),
                    p.getGold(), (int)p.getUnits().filter(Unit::isPerson).count(),
                    p.getScore(), p.getTax()));
        }
        this.world.keepOnly(turn, Kind.TOWNS, towns);
        this.world.keepOnly(turn, Kind.FIGURES, countries);
        for (String pair : new ArrayList<>(this.world.getState(Kind.STANCES).keySet())) {
            for (String n : pair.split("\\.")) { // Nothing with who is gone
                final Player p = game.getFreeColGameObject(
                    this.players.get(Integer.parseInt(n)), Player.class);
                if (p == null || p.isDead()) {
                    this.world.put(turn, Kind.STANCES, pair, null);
                }
            }
        }

        seen.forEach((p, l) -> {
                l.put(turn, Kind.NOTES, Ledger.ADVISER,
                    (p.hasAbility(Ability.BETTER_FOREIGN_AFFAIRS_REPORT))
                        ? "true" : null);
                if (p.isIndian() || p.getMarket() == null) return;
                for (GoodsType gt : game.getSpecification().getStorableGoodsTypeList()) {
                    l.put(turn, Kind.GOODS, gt.getId(),
                        p.getMarket().getPaidForSale(gt) + ","
                        + p.getIncomeAfterTaxes(gt));
                }
            });
    }

    private static int owner(Map<Player, Integer> numbers, Tile tile) {
        final Player p = tile.getOwner();
        return (p == null) ? Ledger.NOBODY
            : numbers.getOrDefault(p, Ledger.NOBODY);
    }

    private static int people(Settlement s) {
        return (s instanceof net.sf.freecol.common.model.IndianSettlement)
            ? ((net.sf.freecol.common.model.IndianSettlement)s).getPeople().size()
            : (int)s.getUnits().filter(Unit::isPerson).count();
    }

    /**
     * May a player see everything?  Only when the game is over for him:
     * he won, lost or retired.  Or in debug mode.
     *
     * @param game The {@code ServerGame}.
     * @param player The {@code Player}.
     * @return True if he may.
     */
    public static boolean isOver(ServerGame game, Player player) {
        return player.isDead() || game.checkForWinner() == player
            || FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS);
    }

    /**
     * Make the ledger for a player: what he knew, or everything when his
     * game is over.
     *
     * @param game The {@code ServerGame}.
     * @param player The {@code Player} that asks.
     * @return The {@code Ledger}.
     */
    public synchronized Ledger getLedger(ServerGame game, Player player) {
        // Who is gone sees how it was until then
        if (!player.isDead() || isEmpty()) record(game);
        final Ledger ret = new Ledger(this.world.getWidth(),
            this.world.getHeight(), new ArrayList<>(this.players));
        final Ledger mine = this.own.getOrDefault(player.getId(),
            new Ledger(0, 0, this.players));
        final List<Page> pages = new ArrayList<>(this.world.getPages());
        if (isOver(game, player)) {
            final StringBuilder sb = new StringBuilder();
            game.getMap().forEachTile(t -> {
                    if (sb.length() > 0) sb.append(',');
                    sb.append((t.getType() == null) ? "" : t.getType().getSuffix());
                });
            ret.setTerrain(sb.toString());
            merge(ret, pages, mine.getPages(), (r, p) -> r.copy(p, true,
                Kind.TOWNS, Kind.FIGURES, Kind.STANCES), true);
            return ret;
        }
        merge(ret, pages, mine.getPages(), new Filter(game, player,
                ret.indexOf(player)), false);
        return ret;
    }

    /** How a page of the world is written down for somebody. */
    private interface Copier {
        void copy(Ledger ledger, Page page);

        /** His own page of the same turn comes first. */
        default void own(Ledger ledger, Page page) {}
    }

    /** Put the pages of the world and his own together, by turn. */
    private static void merge(Ledger ret, List<Page> world, List<Page> own,
                              Copier copier, boolean all) {
        int j = 0;
        for (int i = 0; i < world.size() || j < own.size();) {
            final boolean mine = j < own.size() && (i >= world.size()
                || own.get(j).turn <= world.get(i).turn);
            if (mine) {
                final Page p = own.get(j++);
                copier.own(ret, p);
                if (all) {
                    ret.copy(p, false, Kind.GOODS);
                } else {
                    ret.copy(p, true, Kind.TOWNS, Kind.GOODS);
                }
            } else {
                copier.copy(ret, world.get(i++));
            }
        }
    }

    /** What a player may know of the world while he plays. */
    private static final class Filter implements Copier {

        private final ServerGame game;
        private final int me;
        private final Map<String, String> figures = new LinkedHashMap<>();
        private final Map<String, String> stances = new LinkedHashMap<>();
        private final Set<String> met = new HashSet<>();
        private boolean adviser = false;

        Filter(ServerGame game, Player player, int me) {
            this.game = game;
            this.me = me;
            this.met.add(Integer.toString(me));
        }

        private boolean isIndian(Ledger ledger, String n) {
            final Player p = this.game.getFreeColGameObject(
                ledger.getPlayers().get(Integer.parseInt(n)), Player.class);
            return p != null && p.isIndian();
        }

        @Override
        public void own(Ledger ledger, Page page) {
            final String s = page.get(Kind.NOTES).get(Ledger.ADVISER);
            if (s == null) return;
            this.adviser = !s.isEmpty();
            treaties(ledger, page.turn); // Now he tells more, or less
        }

        @Override
        public void copy(Ledger ledger, Page page) {
            page.get(Kind.FIGURES).forEach(this.figures::put);
            page.get(Kind.STANCES).forEach(this.stances::put);
            for (Map.Entry<String, String> e : page.get(Kind.STANCES).entrySet()) {
                final String[] n = e.getKey().split("\\.");
                if (e.getValue().isEmpty()) continue;
                if (n[0].equals(Integer.toString(this.me))) this.met.add(n[1]);
                if (n[1].equals(Integer.toString(this.me))) this.met.add(n[0]);
            }
            this.figures.forEach((n, v) -> {
                    if (this.met.contains(n)) {
                        ledger.put(page.turn, Kind.FIGURES, n, hide(ledger, n, v));
                    }
                });
            treaties(ledger, page.turn);
        }

        private void treaties(Ledger ledger, int turn) {
            this.stances.forEach((pair, v) -> {
                    final String[] n = pair.split("\\.");
                    if (!this.met.contains(n[0]) || !this.met.contains(n[1])) return;
                    final boolean ours = n[0].equals(Integer.toString(this.me))
                        || n[1].equals(Integer.toString(this.me));
                    ledger.put(turn, Kind.STANCES, pair,
                        (v.isEmpty() || ours || this.adviser
                            || Stance.WAR.name().equals(v)
                            || isIndian(ledger, n[0]) || isIndian(ledger, n[1]))
                        ? v : Ledger.HIDDEN);
                });
        }

        /** As the adviser for foreign affairs tells it. */
        private String hide(Ledger ledger, String n, String value) {
            if (value.isEmpty() || n.equals(Integer.toString(this.me))) return value;
            final int[] f = Ledger.numbers(value);
            final boolean natives = isIndian(ledger, n);
            for (Figure x : Figure.values()) {
                if (x == Figure.SETTLEMENTS) continue;
                if (natives || x.compareTo(Figure.GOLD) > 0) {
                    f[x.ordinal()] = Ledger.NOT_KNOWN;
                }
            }
            return Ledger.figures(f);
        }
    }


    // Serialization, in a saved game only

    private static final String PLAYER_TAG = "player";


    /**
     * Write all ledgers.
     *
     * @param xw The {@code FreeColXMLWriter} to write to.
     * @exception XMLStreamException if there is a problem.
     */
    public synchronized void toXML(FreeColXMLWriter xw) throws XMLStreamException {
        xw.writeStartElement(TAG);
        xw.writeAttribute(PLAYER_TAG, String.join(",", this.own.keySet()));
        this.world.toXML(xw);
        for (Ledger l : this.own.values()) l.toXML(xw);
        xw.writeEndElement();
    }

    /**
     * Read all ledgers.
     *
     * @param xr The {@code FreeColXMLReader} to read from.
     * @exception XMLStreamException if there is a problem.
     */
    public synchronized void readFromXML(FreeColXMLReader xr)
        throws XMLStreamException {
        this.world = null;
        this.own.clear();
        this.players.clear();
        final String[] ids = xr.getAttribute(PLAYER_TAG, "").split(",");
        int i = 0;
        while (xr.moreTags()) {
            // All have the same list of countries, and go on with it
            final Ledger l = new Ledger(0, 0, this.players);
            l.readFromXML(xr);
            if (this.world == null) {
                this.world = l;
            } else if (i < ids.length) {
                this.own.put(ids[i++], l);
            }
        }
    }
}
