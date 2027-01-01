/**
 *  Copyright (C) 2002-2022   The FreeCol Team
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

package net.sf.freecol.server.control;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import net.sf.freecol.common.FreeColException;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Nation;
import net.sf.freecol.common.model.NationOptions.NationState;
import net.sf.freecol.common.model.NationType;
import net.sf.freecol.common.model.NativeCharacter;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.networking.ChangeSet;
import net.sf.freecol.common.networking.ReadyMessage;
import net.sf.freecol.common.networking.SetAvailableMessage;
import net.sf.freecol.common.networking.SetColorMessage;
import net.sf.freecol.common.networking.SetNationMessage;
import net.sf.freecol.common.networking.SetNationTypeMessage;
import net.sf.freecol.common.networking.SetNativeCharacterMessage;
import net.sf.freecol.common.networking.UpdateGameOptionsMessage;
import net.sf.freecol.common.networking.UpdateMapGeneratorOptionsMessage;
import net.sf.freecol.common.networking.VacantPlayersMessage;
import net.sf.freecol.common.option.OptionGroup;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.model.ServerPlayer;


/**
 * The control object that is responsible for setting parameters and
 * starting a new game.
 *
 * The game enters the state
 * {@link net.sf.freecol.server.FreeColServer.ServerState#IN_GAME}, when the
 *  has successfully been invoked.
 */
public final class PreGameController extends Controller {

    private static final Logger logger = Logger.getLogger(PreGameController.class.getName());


    /** Is the game launching yet. */
    private boolean launching = false;


    /**
     * The constructor to use.
     *
     * @param freeColServer The main {@code FreeColServer} object.
     */
    public PreGameController(FreeColServer freeColServer) {
        super(freeColServer);
    }


    /**
     * Set the launching state.
     *
     * @param launching The new launching state.
     * @return The former launching state.
     */
    private synchronized boolean setLaunching(boolean launching) {
        boolean old = this.launching;
        this.launching = launching;
        return old;
    }

    /**
     * A player changes its readiness.
     *
     * @param serverPlayer The {@code ServerPlayer} that changes its state.
     * @param ready The new readiness.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet ready(ServerPlayer serverPlayer, boolean ready) {
        serverPlayer.setReady(ready);
        getFreeColServer().sendToAll(new ReadyMessage(serverPlayer, ready),
                                     serverPlayer);
        return null;
    }
        
    /**
     * Launch the game if possible.
     * 
     * @param serverPlayer The {@code ServerPlayer} that requested launching.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet requestLaunch(ServerPlayer serverPlayer) {
        logger.info("Launching for " + serverPlayer);
        if (setLaunching(true)) {
            logger.warning("Already launching");
            return null;
        }

        final FreeColServer freeColServer = getFreeColServer();
        final Game game = getGame();
        final Specification spec = game.getSpecification();

        // Check if launching player is an admin.
        if (!serverPlayer.isAdmin()) {
            setLaunching(false);
            return serverPlayer.clientError(StringTemplate
                .template("server.onlyAdminCanLaunch"));
        }
        serverPlayer.setReady(true);

        // Nation is a cultural/rules template. Scenario states may share it;
        // political actors are uniquely identified by their Player IDs.

        // Check if all players are ready.
        if (!game.allPlayersReadyToLaunch()) {
            setLaunching(false);
            return serverPlayer.clientError(StringTemplate
                .template("server.notAllReady"));
        }
        try {
            freeColServer.startGame();
        } catch (FreeColException|RuntimeException fce) {
            logger.log(Level.WARNING, "Exception while trying to start the game", fce);
            return serverPlayer.clientError(fce.getMessage());
        }

        return null;
    }

    /**
     * Handle a player changing its availability.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param nation The changed {@code Nation}.
     * @param state The new {@code NationState}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setAvailable(ServerPlayer serverPlayer, Nation nation,
                                  NationState state) {
        if (serverPlayer == null)
            return ChangeSet.clientError((ChangeSet.See) null, "Missing server player");
        var roster = getGame().getNationOptions();
        if (!serverPlayer.isAdmin() || nation == null || state == null || roster.getNationState(nation) == null
                || getGame().getPlayerByNation(nation) != null) {
            return serverPlayer.clientError("Cannot change nation availability: " + nation);
        }
        roster.setNationState(nation, state);
        getFreeColServer().sendToAll(new SetAvailableMessage(nation, state),
                                     serverPlayer);
        return null;
    }

    /**
     * Handle a player changing its color.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param nation The changed {@code Nation}.
     * @param color The new {@code Color}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setColor(ServerPlayer serverPlayer, Nation nation,
                              Color color) {
        nation.setColor(color);
        getFreeColServer().sendToAll(new SetColorMessage(nation, color),
                                     serverPlayer);
        return null;
    }

    /**
     * Handle a player changing its nation.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param nation The changed {@code Nation}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setNation(ServerPlayer serverPlayer, Nation nation) {
        if (getGame().getNationOptions().getNationState(nation) != NationState.AVAILABLE
                || nation.getType().isREF()
                || getGame().getPlayerByNation(nation) != null) {
            return serverPlayer.clientError("Nation is not vacant: " + nation.getId());
        }
        serverPlayer.setNation(nation);
        serverPlayer.changeNationType(getGame().getNationOptions().getNationType(nation));
        serverPlayer.changeWorld();
        serverPlayer.initializeStartingGovernment();
        getFreeColServer().sendToAll(new SetNationMessage(serverPlayer, nation),
                                     serverPlayer);
        ChangeSet cs = new ChangeSet().add(net.sf.freecol.common.networking.ChangeSet.See.all(), serverPlayer);
        getFreeColServer().getGame().sendToOthers(serverPlayer, cs);
        return cs;
    }

    /**
     * Handle a player changing the character of a native nation.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed it.
     * @param nation The native {@code Nation}.
     * @param character The new {@code NativeCharacter}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setNativeCharacter(ServerPlayer serverPlayer, Nation nation,
                                        NativeCharacter character) {
        nation.setNativeCharacter(character);
        getFreeColServer().sendToAll(new SetNativeCharacterMessage(nation, character),
                                     serverPlayer);
        return null;
    }

    /**
     * Handle a player changing its nation type.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param nationType The changed {@code NationType}.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet setNationType(ServerPlayer serverPlayer,
                                   NationType nationType) {
        return setNationType(serverPlayer, serverPlayer, serverPlayer.getNation(), nationType);
    }

    public ChangeSet setNationType(ServerPlayer serverPlayer, Player target, Nation nation, NationType nationType) {
        getGame().getNationOptions().setNationType(nation, nationType);
        if (target != null) target.changeNationType(nationType);
        getFreeColServer().sendToAll(new SetNationTypeMessage(target, nation, nationType),
                                     serverPlayer);
        return null;
    }

    /**
     * Handle a player changing its game options.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param options The new {@code OptionGroup} containing the game options.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet updateGameOptions(ServerPlayer serverPlayer,
                                       OptionGroup options) {
        final FreeColServer fcs = getFreeColServer();
        final Game game = fcs.getGame();
        final Specification spec = game.getSpecification();

        if (!spec.mergeGameOptions(options, "server")) {
            return serverPlayer.clientError("Game option merge failed");
        }
        fcs.sendToAll(new UpdateGameOptionsMessage(spec.getGameOptions()),
                                                   serverPlayer);
        return null;
    }

    /**
     * Handle a player changing its map generator options.
     *
     * @param serverPlayer The {@code ServerPlayer} that changed.
     * @param options The new {@code OptionGroup} containing the map
     *     generator options.
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet updateMapGeneratorOptions(ServerPlayer serverPlayer,
                                               OptionGroup options) {
        final FreeColServer fcs = getFreeColServer();
        final Game game = fcs.getGame();
        final Specification spec = game.getSpecification();
        
        final boolean rosterChanged;
        try {
            // Validate the merge against a copy before changing the lobby roster.
            var proposed = spec.getMapGeneratorOptions().cloneOption();
            if (!proposed.merge(options, new net.sf.freecol.common.util.LogBuilder(0))) {
                return serverPlayer.clientError("Map option merge failed");
            }
            rosterChanged = fcs.updateMapNationOptions(proposed);
        } catch (java.io.IOException | javax.xml.stream.XMLStreamException | IllegalArgumentException e) {
            return serverPlayer.clientError(e.getMessage());
        }
        if (!spec.mergeMapGeneratorOptions(options, "server")) {
            return serverPlayer.clientError("Map option merge failed");
        }
        fcs.sendToAll(new UpdateMapGeneratorOptionsMessage(spec.getMapGeneratorOptions(),
                rosterChanged ? game.getNationOptions() : null), null);
        return null;
    }

    /**
     * Handle a request for vacant players.
     *
     * @return A {@code ChangeSet} encapsulating this action.
     */
    public ChangeSet vacantPlayers() {
        return ChangeSet.simpleChange((Player)null,
            new VacantPlayersMessage()
                .setVacantPlayers(getFreeColServer().getGame()));
    }
}
