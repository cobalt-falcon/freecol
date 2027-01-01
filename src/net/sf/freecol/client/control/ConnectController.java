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

package net.sf.freecol.client.control;

import static net.sf.freecol.common.util.CollectionUtils.alwaysTrue;
import static net.sf.freecol.common.util.CollectionUtils.makeUnmodifiableList;
import static net.sf.freecol.common.util.CollectionUtils.transform;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingUtilities;

import net.sf.freecol.FreeCol;
import net.sf.freecol.client.ClientOptions;
import net.sf.freecol.client.FreeColClient;
import net.sf.freecol.client.gui.ChoiceItem;
import net.sf.freecol.client.gui.GUI;
import net.sf.freecol.client.gui.LoadingSavegameInfo;
import net.sf.freecol.common.i18n.Messages;
import net.sf.freecol.common.io.FreeColModFile;
import net.sf.freecol.common.io.FreeColSavegameFile;
import net.sf.freecol.common.model.Game;
import net.sf.freecol.common.model.Game.LogoutReason;
import net.sf.freecol.common.model.Player;
import net.sf.freecol.common.model.Specification;
import net.sf.freecol.common.model.StringTemplate;
import net.sf.freecol.common.model.Unit;
import net.sf.freecol.common.util.Utils;
import net.sf.freecol.server.FreeColServer;
import net.sf.freecol.server.FreeColServer.ServerState;


/**
 * The controller responsible for starting a server and connecting to it.
 */
public final class ConnectController extends FreeColClientHolder {

    private static final Logger logger = Logger.getLogger(ConnectController.class.getName());

    /** Fixed argument list for startSavedGame. */
    private static final List<String> savedKeys
        = makeUnmodifiableList(FreeColServer.OWNER_TAG,
                               FreeColServer.SINGLE_PLAYER_TAG,
                               FreeColServer.PUBLIC_SERVER_TAG,
                               FreeColServer.OWNER_ID_TAG);


    /**
     * Creates a new {@code ConnectController}.
     *
     * @param freeColClient The {@code FreeColClient} for the game.
     */
    public ConnectController(FreeColClient freeColClient) {
        super(freeColClient);
    }


    // Blocks further handovers until the filtered view has been installed.
    private volatile Player debugSwitchTarget;

    public boolean isDebugSwitchingPlayer() {
        return debugSwitchTarget != null;
    }

    public boolean canDebugSwitchPlayer() {
        return net.sf.freecol.common.debug.FreeColDebugger.isInDebugMode(
                net.sf.freecol.common.debug.FreeColDebugger.DebugMode.MENUS)
            && canSwitchState();
    }

    /**
     * Can the user switch to another state right now?  Local single
     * player, our own fully prepared turn, no other switch pending.
     * Without debug menus only sibling states may be chosen.
     */
    public boolean canSwitchState() {
        FreeColClient client = getFreeColClient();
        FreeColServer server = client.getFreeColServer();
        return debugSwitchTarget == null && client.isLoggedIn() && client.isInGame()
            && !client.isMapEditor() && client.getSinglePlayer() && server != null
            && server.getSinglePlayer() && server.getServerState() == ServerState.IN_GAME
            && !igc().isChangingCurrentPlayer()
            && client.currentPlayerIsMyPlayer()
            && server.getGame().getCurrentPlayer() != null
            && server.getGame().getCurrentPlayer().getId().equals(client.getMyPlayer().getId())
            && server.getInGameController().getSkippedTurns() == 0;
    }

    /**
     * Play another state of our own realm (same culture and mother
     * country), immediately and without any turn transition.
     *
     * @param target The sibling state, from the client game.
     * @return True if the switch was started.
     */
    public boolean switchToSiblingState(Player target) {
        if (!canSwitchState() || !Player.areSiblingStates(getMyPlayer(), target)) return false;
        return startSwitch(target);
    }

    /** Immediately possess another country without running any turn transition. */
    public boolean debugSwitchPlayer(Player target) {
        if (!canDebugSwitchPlayer()) return false;
        return startSwitch(target);
    }

    private boolean startSwitch(Player target) {
        if (target == null || target == getMyPlayer()
            || target.isDead() || target.isREF()
            || !(target.isEuropean() || target.isIndian())
            || target.getGame() != getGame()) return false;
        final FreeColClient client = getFreeColClient();
        final String previous = getMyPlayer().getId();
        final String next = target.getId();
        debugSwitchTarget = target;
        igc().resetForPlayerSwitch();
        Thread handover = new Thread(() -> {
            try {
                // Keep the live connection: logout/login can run unrelated UI/turn work.
                Game view = client.getFreeColServer().debugPossessPlayer(previous, next);
                SwingUtilities.invokeLater(() -> {
                    Player player = view.getFreeColGameObject(next, Player.class);
                    client.login(true, view, player, true);
                    FreeCol.setName(player.getName());
                    player.resetIterators();
                    client.restoreGUI(player);
                    debugSwitchTarget = null;
                    client.updateActions();
                    logger.info("Debug possession complete: " + previous + " -> " + next
                        + ", turn=" + view.getTurn().getNumber());
                });
            } catch (RuntimeException ex) {
                logger.log(Level.SEVERE, "Debug possession failed", ex);
                SwingUtilities.invokeLater(() -> {
                    debugSwitchTarget = null;
                    getGUI().showErrorPanel(StringTemplate.key("menuBar.debug.switchPlayer.failed"));
                });
            }
        }, "Debug-player-possession");
        handover.setDaemon(true);
        handover.start();
        return true;
    }

    /**
     * Establish the user connection.
     *
     * @param user The player name.
     * @param host The host name to connect to.
     * @param port The host port to connect to.
     * @return Null on success, an {@code StringTemplate} error
     *     message on failure.
     */
    private StringTemplate connect(String user, String host, int port) {
        if (askServer().isConnected()) return null;

        StringTemplate err = null;
        try {
            if (askServer().connect(FreeCol.CLIENT_THREAD + user,
                                    host, port) != null) {
                getFreeColClient().changeClientState(false);
                logger.info("Connected to " + host + ":" + port
                    + " as " + user);
            } else {
                logger.warning("Failed to connect to "
                    + host + ":" + port + " as " + user);
                err = StringTemplate.template("server.couldNotConnect");
            }
        } catch (Exception ex) {
            logger.log(Level.SEVERE, "Exception when connecting to "
                + host + ":" + port + " as " + user, ex);
            err = FreeCol.errorFromException(ex, "server.couldNotConnect");
        }
        return err;
    }

    /**
     * Request that this client log out from the server.
     *
     * @param reason The reason to logout from the server.
     * @return True if the player is already logged out,
     *     or a logout request was sent.
     */
    public boolean requestLogout(LogoutReason reason) {
        final FreeColClient fcc = getFreeColClient();
        final Player player = fcc.getMyPlayer();
        if (!fcc.isLoggedIn()) return true;

        // Save our active unit on reconnect.
        if (reason == LogoutReason.RECONNECT) {
            Unit active = getGUI().getActiveUnit();
            if (active != null && player.owns(active)) {
                FreeColServer fcs = fcc.getFreeColServer();
                if (fcs != null) {
                    fcs.getGame().setInitialActiveUnitId(active.getId());
                }
            }
        }
            
        logger.info("Logout begin for client " + player.getName()
            + ": " + reason);
        return askServer().logout(player, reason);
    }

    /**
     * Complete log out of this client from the server.
     *
     * @param reason The reason to logout from the server.
     * @return True if the logout completes.
     */
    public boolean logout(LogoutReason reason) {
        final FreeColClient fcc = getFreeColClient();
        final Player player = fcc.getMyPlayer();
        logger.info("Logout end for client " + player.getName()
            + ": " + reason);

        askServer().disconnect();

        switch (reason) {
        case DEFEATED: case QUIT:
            fcc.logout(false);
            SwingUtilities.invokeLater(() -> {
                mainTitle();
            });
            break;
        case LOGIN: // Occurs when you Open a new game during a current one
            fcc.logout(false);
            break;
        case MAIN_TITLE: // All the way back to the MainPanel
            fcc.logout(false);
            SwingUtilities.invokeLater(() -> {
                fcc.stopServer();
                getGUI().showMainTitle();
            });
            break;
        case NEW_GAME: // Back to the NewPanel
            fcc.logout(false);
            SwingUtilities.invokeLater(() -> {
                fcc.stopServer();
                getGUI().removeInGameComponents();
                // Remove the in-game menu before refreshing mod resources.
                getGUI().prepareShowingMainMenu();
                fcc.restoreMenuMods();
                getGUI().showNewPanel(null);
            });
            break;
        case RECONNECT:
        default: // default "can not happen", but if so, reconnect is safest
            fcc.logout(false);
            SwingUtilities.invokeLater(() -> {
                final Player loginPlayer = player;
                final String name = loginPlayer.getName();
                try {
                    if (askServer().reconnect() != null
                        && askServer().login(name, loginPlayer.getNationId(), loginPlayer.getId(),
                                             FreeCol.getVersion(),
                                             fcc.getSinglePlayer(),
                                             fcc.currentPlayerIsMyPlayer())) {
                        logger.info("Reconnected for client " + name);
                    } else {
                        logger.severe("Reconnect failed for client " + name);
                        fcc.askToQuit();
                    }
                } catch (IOException ioe) {
                    logger.log(Level.SEVERE, "Reconnect exception for client "
                        + name, ioe);
                    fcc.quit();
                }
            });
            break;
        }
        return true;
    }

    /**
     * Request this client log in to <i>host:port</i>.
     *
     * Public for the test suite.
     *
     * @param user The name of the player to use.
     * @param nationId The nationId when the client is selecting a player.
     * @param host The name of the machine running the {@code FreeColServer}.
     * @param port The port to use when connecting to the host.
     * @return True if the player was already logged in, or if the login
     *     message was sent.
     */
    public boolean requestLogin(String user, String nationId, String host, int port) {
        return requestLogin(user, nationId, null, host, port);
    }

    public boolean requestLogin(String user, String nationId, String playerId, String host, int port) {
        final FreeColClient fcc = getFreeColClient();
        if (fcc.isLoggedIn()) return true;
        fcc.setMapEditor(false);

        // Clean up any old connections
        askServer().disconnect();

        // Establish the full connection here
        StringTemplate err = connect(user, host, port);
        if (err == null) {
            // Ask the server to log in a player with the given user
            // name.  Control effectively transfers through the server
            // back to PGIH.login() and then to login() below.
            logger.info("Login request for client " + FreeCol.getName());
            if (askServer().login(user, nationId, playerId, FreeCol.getVersion(),
                                  fcc.getSinglePlayer(),
                                  fcc.currentPlayerIsMyPlayer())) {
                return true;
            }
            err = StringTemplate.template("server.couldNotLogin");
        }
        getGUI().showErrorPanel(err);
        return false;
    }

    /**
     * Complete a login.
     *
     * If we are joining a running game, there is little more
     * needed to be done.  If we are restoring from saved, the
     * game should include a map and a full complement of players,
     * including ours.
     *
     * Otherwise we may still need to select a nation, and optionally
     * change game or map options (using several possible messages).
     * {@link net.sf.freecol.client.gui.panel.StartGamePanel} does
     * this.
     *
     * When all the parameters are in place and all players are
     * ready (trivially true in single player, needs checking in
     * multiplayer) the client needs to send a requestLaunch
     * message to ask the server to start the game.  That is
     * either done here or by the start game panel.
     *
     * requestLaunch effectively transfers control to
     * {@link FreeColServer#startGame}.
     *
     * @param state The state of the server.
     * @param game The new {@code Game} to attach to.
     * @param user The name of the player in the game.
     * @param single True if this is a single player game.
     * @param current True if the player is the current player.
     */
    public void login(ServerState state, Game game, String user,
                      boolean single, boolean current) {
        login(state, game, user, null, single, current);
    }

    public void login(ServerState state, Game game, String user, String playerId,
                      boolean single, boolean current) {
        final FreeColClient fcc = getFreeColClient();
        try {
            fcc.activateSessionMods(net.sf.freecol.common.io.ModManifest.resolve(
                game.getSpecification().getModManifest()));
        } catch (IllegalArgumentException ex) {
            getGUI().showErrorPanel(StringTemplate.template("mods.loadFailed")
                .addName("%reason%", ex.getMessage()));
            askServer().disconnect();
            fcc.restoreMenuMods();
            return;
        }

        Player player = playerId == null ? game.getPlayerByName(user)
            : game.getPlayer(p -> playerId.equals(p.getId()));
        if (player == null) {
            StringTemplate err = StringTemplate.template("server.noSuchPlayer")
                .addName("%player%", user);
            getGUI().showErrorPanel(err);
            logger.warning(Messages.message(err));
            return;
        }

        // Reattach to the game
        fcc.login(state == ServerState.IN_GAME, game, player, single);
        if (current) game.setCurrentPlayer(player);
        logger.info("Login accepted for client " + player.getName()
            + " to " + ((fcc.isInGame()) ? "running"
                : (game.allPlayersReadyToLaunch()) ? "ready" : "new")
            + " " + ((single) ? "single" : "multi")
            + "-player game as " + user + "/" + player.getId());

        if (fcc.isInGame()) { // Joining existing game or possibly reconnect
            fcc.restoreGUI(player);
            igc().nextModelMessage();
        } else if (getMap() != null
            && game.allPlayersReadyToLaunch()) { // Ready to launch!
            pgc().requestLaunch();
        } else { // More parameters need to be set or players to become ready
            getGUI().showStartGamePanel(game, player, single);
        }
    }

    //
    // There are several ways to start a game.
    // - single player
    // - restore from saved game
    // - multi-player (can also be joined while in play)
    // - shortcut debug/fast-start
    //
    // They all ultimately have to establish a connection to the server,
    // and get the game from there, which is done in {@link #login()}.
    // Control then effectively transfers to the handler for the login
    // message.
    //

    /**
     * Starts a new single player game by connecting to the server.
     *
     * FIXME: connect client/server directly (not using network-classes)
     *
     * @param spec The {@code Specification} for the game.
     * @return True if the game starts successfully.
     */
    public boolean startSinglePlayerGame(Specification spec) {
        final FreeColClient fcc = getFreeColClient();
        fcc.setMapEditor(false);

        if (!fcc.unblockServer(FreeCol.getServerPort())) return false;

        if (fcc.isLoggedIn()) { // Should not happen, warn and suppress
            logger.warning("startSinglePlayer while logged in!");
            requestLogout(LogoutReason.LOGIN);
        }

        activateNewGameMods(spec);

        FreeColServer fcs = fcc.startServer(false, true, spec, null, -1);
        boolean started = fcs != null && requestLogin(FreeCol.getName(), null,
            fcs.getHost(), fcs.getPort());
        if (!started) fcc.restoreMenuMods();
        return started;
    }

    private void activateNewGameMods(Specification spec) {
        if (spec.getModManifest() == null) spec.loadMods(getClientOptions().getActiveMods());
        getFreeColClient().activateSessionMods(net.sf.freecol.common.io.ModManifest.resolve(
            spec.getModManifest()));
    }

    /**
     * Tell the player which mods a saved game uses before loading it.
     * The game runs with exactly those mods; the menu choice returns
     * afterwards.  Nothing is asked when neither the game nor the menu
     * uses mods.
     *
     * @param required The mods the saved game needs.
     * @param menu The mods chosen in the main menu.
     * @return True to go on loading.
     */
    private boolean confirmSavegameMods(List<FreeColModFile> required,
                                        List<FreeColModFile> menu) {
        if (required.isEmpty() && menu.isEmpty()) return true;
        final String need = net.sf.freecol.common.io.ModManifest.describe(required);
        final String have = net.sf.freecol.common.io.ModManifest.describe(menu);
        StringTemplate t;
        if (required.isEmpty()) {
            t = StringTemplate.template("mods.load.none")
                .addName("%active%", have);
        } else if (need.equals(have)) {
            t = StringTemplate.template("mods.load.same")
                .addName("%mods%", need);
        } else {
            t = StringTemplate.template("mods.load.switch")
                .addName("%mods%", need)
                .addName("%active%", menu.isEmpty()
                    ? Messages.message("mods.load.noActive") : have);
        }
        return getGUI().confirm(t, "mods.load.ok", "cancel");
    }

    /**
     * Loads and starts a game from the given file.
     *
     * @param file The saved game.
     * @return True if the game starts successully.
     */
    public boolean startSavedGame(File file) {
        final long loadStarted = System.nanoTime();
        final FreeColClient fcc = getFreeColClient();
        fcc.beginSavedGameLoad(loadStarted);
        final GUI gui = getGUI();
        fcc.setMapEditor(false);

        // Get suggestions for player name, single/multiplayer and
        // public server state from the file, and update the client
        // options if possible.
        final ClientOptions options = getClientOptions();
        final boolean defaultSinglePlayer;
        final boolean defaultPublicServer;
        FreeColSavegameFile fis = null;
        final List<FreeColModFile> requiredMods;
        try {
            fis = new FreeColSavegameFile(file);
            FreeColModFile.reloadMods();
            requiredMods = fis.getRequiredMods();
        } catch (IllegalArgumentException | javax.xml.stream.XMLStreamException ex) {
            gui.showErrorPanel(StringTemplate.template("mods.loadFailed")
                .addName("%reason%", ex.getMessage()));
            return false;
        } catch (FileNotFoundException fnfe) {
            logger.log(Level.WARNING, "Can not find file: " + file.getName(),
                       fnfe);
            gui.showErrorPanel(fnfe,
                FreeCol.badFile("error.couldNotFind", file));
            return false;
        } catch (IOException ioe) {
            logger.log(Level.WARNING, "Could not load file: " + file.getName(),
                       ioe);
            gui.showErrorPanel(ioe,
                FreeCol.badFile("error.couldNotLoad", file));
            return false;
        }
        if (!confirmSavegameMods(requiredMods, options.getMenuMods())) return false;
        options.merge(fis);
        options.fixClientOptions();       
        
        List<String> values = null;
        try {
            values = fis.peekAttributes(savedKeys);
        } catch (Exception ex) {
            logger.log(Level.WARNING, "Could not read from: " + file.getName(),
                       ex);
            gui.showErrorPanel(ex,
                FreeCol.badFile("error.couldNotLoad", file));
            return false;
        }
        if (values != null && values.size() == savedKeys.size()) {
            String str = values.get(0);
            if (str != null) FreeCol.setName(str);
            defaultSinglePlayer = Boolean.parseBoolean(values.get(1));
            defaultPublicServer = Boolean.parseBoolean(values.get(2));
        } else {
            defaultSinglePlayer = true;
            defaultPublicServer = false;
        }

        // Reload the client options saved with this game.
        final boolean publicServer = defaultPublicServer;
        final boolean singlePlayer;
        final String serverName;
        final InetAddress address;
        final int port;
        final int sgo = options.getInteger(ClientOptions.SHOW_SAVEGAME_SETTINGS);
        boolean show = sgo == ClientOptions.SHOW_SAVEGAME_SETTINGS_ALWAYS
            || (!defaultSinglePlayer
                && sgo == ClientOptions.SHOW_SAVEGAME_SETTINGS_MULTIPLAYER);
        if (show) {
            LoadingSavegameInfo lsi = getGUI()
                .showLoadingSavegameDialog(defaultPublicServer,
                                           defaultSinglePlayer);
            if (lsi == null) return false;
            singlePlayer = lsi.isSinglePlayer();
            serverName = lsi.getServerName();
            address = lsi.getAddress();
            // Nobody else connects to a single player game, any port will do.
            port = (singlePlayer) ? -1 : lsi.getPort();
        } else {
            singlePlayer = defaultSinglePlayer;
            serverName = null;
            address = null;
            port = -1;
        }
        fcc.activateSessionMods(requiredMods);

        final long optionsReady = System.nanoTime();

        FreeColServer fcs = fcc.startServer(publicServer, singlePlayer, file,
                address, port, serverName);
        if (fcs == null) { fcc.restoreMenuMods(); return false; }
        final long serverReady = System.nanoTime();
        
        getGUI().refreshGuiUsingClientOptions();
        final long interfaceReady = System.nanoTime();

        fcc.setFreeColServer(fcs);
        fcc.setSinglePlayer(singlePlayer);
        String ownerId = values == null || values.size() < 4 ? null : values.get(3);
        final boolean requested = requestLogin(FreeCol.getName(), null, ownerId, fcs.getHost(), fcs.getPort());
        if (!requested) fcc.restoreMenuMods();
        logger.info(String.format(java.util.Locale.ROOT,
            "Saved game load: options_ms=%.1f server_ms=%.1f interface_ms=%.1f login_request_ms=%.1f",
            (optionsReady - loadStarted) / 1e6, (serverReady - optionsReady) / 1e6,
            (interfaceReady - serverReady) / 1e6, (System.nanoTime() - interfaceReady) / 1e6));
        return requested;
    }

    /**
     * Starts a multiplayer server and connects to it.
     *
     * @param specification The {@code Specification} for the game.
     * @param publicServer Whether to make the server public.
     * @param address The address in which the server should listen for new clients.
     * @param port The port in which the server should listen for new clients.
     * @return True if the game is started successfully.
     */
    public boolean startMultiplayerGame(Specification specification,
                                        boolean publicServer,
                                        InetAddress address,
                                        int port) {
        final FreeColClient fcc = getFreeColClient();
        fcc.setMapEditor(false);

        if (!fcc.unblockServer(port)) return false;

        if (fcc.isLoggedIn()) { // Should not happen, warn and suppress
            logger.warning("startMultiPlayer while logged in!");
            requestLogout(LogoutReason.LOGIN);
        }

        activateNewGameMods(specification);
        FreeColServer fcs = fcc.startServer(publicServer, false,
                                            specification, address, port);
        if (fcs == null) {
            fcc.restoreMenuMods();
            return false;
        }
        fcc.setFreeColServer(fcs);
        fcc.setSinglePlayer(false);
        boolean started = requestLogin(FreeCol.getName(), null, fcs.getHost(), fcs.getPort());
        if (!started) fcc.restoreMenuMods();
        return started;
    }

    /**
     * Join an existing multiplayer game.
     *
     * @param host The name of the machine running the server.
     * @param port The port to use when connecting to the host.
     * @return True if the game starts successfully.
     */
    public boolean joinMultiplayerGame(String host, int port) {
        final FreeColClient fcc = getFreeColClient();
        fcc.setMapEditor(false);

        if (fcc.isLoggedIn()) { // Should not happen, warn and suppress
            logger.warning("joinMultiPlayer while logged in!");
            requestLogout(LogoutReason.LOGIN);
        }

        // Connect and disconnect, allow GameState message to arrive
        String name = FreeCol.getName();
        StringTemplate err = connect(name, host, port);
        if (err != null) {
            getGUI().showErrorPanel(err);
            return false;
        }
        while (fcc.getServerState() == null) Utils.delay(1000, null);
        askServer().disconnect();
        
        String nationId = null;
        String selectedPlayerId = null;
        switch (fcc.getServerState()) {
        case PRE_GAME: case LOAD_GAME:
            // Name is good
            break;

        case IN_GAME:
            /*
            // Disable this check if you need to debug a multiplayer client.
            if (FreeColDebugger.isInDebugMode(FreeColDebugger.DebugMode.MENUS)) {
                getGUI().showErrorPanel(StringTemplate
                    .template("client.debugConnect"));
                return false;
            }
            */
            // Find the players, choose one.
            List<String> names = fcc.getVacantPlayerNames();
            if (names.isEmpty()) return false;
            if (names.contains(name)) break; // Already there, use it
            StringTemplate tmpl = StringTemplate.template("client.choicePlayer");
            String selection = getGUI().getChoice(tmpl, "cancel",
                    transform(names, alwaysTrue(), n ->
                        new ChoiceItem<>(fcc.getVacantPlayerLabel(n) != null
                            ? fcc.getVacantPlayerLabel(n)
                            : Messages.message(StringTemplate.template("countryName")
                                .add("%nation%", Messages.nameKey(n))), n)));
            if (selection == null) return false;
            if (fcc.getVacantPlayerLabel(selection) != null) selectedPlayerId = selection;
            else nationId = selection; // Older server, unique cultural slot.
            break;

        case END_GAME: default:
            getGUI().showErrorPanel(StringTemplate.template("client.ending"));
            return false;
        }
        return requestLogin(name, nationId, selectedPlayerId, host, port);
    }

    /**
     * Reset to the MainPanel.
     *
     * Called from ShowMainAction.
     */
    public void mainTitle() {
        final FreeColClient fcc = getFreeColClient();
        if ((fcc.isLoggedIn() || fcc.isMapEditor()) && !getGUI().confirmStopGame()) {
            return;
        }
        
        if (fcc.isMapEditor()) {
            fcc.setMapEditor(false);
        }
        
        if (fcc.isLoggedIn()) {
            requestLogout(LogoutReason.MAIN_TITLE);
        } else {
            fcc.logout(false);
            fcc.stopServer();
            getGUI().showMainTitle();
        }
    }
    
    /**
     * Reset to the NewPanel (except in the map editor).
     */
    public void newGame() {
        final FreeColClient fcc = getFreeColClient();

        if (fcc.isLoggedIn() && !getGUI().confirmStopGame()) {
            return;
        }
        
        if (fcc.isMapEditor()) {
            fcc.getMapEditorController().newMap();
            return;
        }

        if (fcc.isLoggedIn()) {
            requestLogout(LogoutReason.NEW_GAME);
        } else {
            fcc.stopServer();
            getGUI().prepareShowingMainMenu();
            fcc.restoreMenuMods();
            getGUI().showNewPanel(null);
        }
    }
}
