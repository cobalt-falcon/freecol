package net.sf.freecol.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import net.sf.freecol.FreeCol;
import net.sf.freecol.util.test.FreeColTestCase;

/** A game must start even when all of its usual ports are taken. */
public class ServerPortTest extends FreeColTestCase {
    private final List<ServerSocket> taken = new ArrayList<>();
    private int oldPort;

    private static java.lang.reflect.Field port() throws Exception {
        var field = FreeCol.class.getDeclaredField("serverPort");
        field.setAccessible(true);
        return field;
    }

    /** Take ten ports in a row, the number that the server tries. */
    @Override protected void setUp() throws Exception {
        super.setUp();
        oldPort = port().getInt(null);
        for (int first = 23000; first < 60000 && taken.size() < 10; first += 100) {
            release();
            try {
                for (int i = 0; i < 10; i++) taken.add(new ServerSocket(first + i));
                port().setInt(null, first);
            } catch (IOException busy) {
                // Try the next range.
            }
        }
        assertEquals(10, taken.size());
    }

    @Override protected void tearDown() throws Exception {
        ServerTestHelper.stopServer();
        release();
        port().setInt(null, oldPort);
        super.tearDown();
    }

    private void release() throws IOException {
        for (ServerSocket socket : taken) socket.close();
        taken.clear();
    }

    public void testFreePortWhenAllUsualOnesAreTaken() throws Exception {
        int first = FreeCol.getServerPort();
        var server = ServerTestHelper.startServer(false, true);
        assertTrue("The real port must be known", server.getPort() > 0);
        assertTrue(server.getPort() < first || server.getPort() >= first + 10);
        try (Socket client = new Socket(server.getHost(), server.getPort())) {
            assertTrue(client.isConnected());
        }
    }

    public void testUsualPortIsPreferred() throws Exception {
        int first = FreeCol.getServerPort();
        release();
        assertEquals(first, ServerTestHelper.startServer(false, true).getPort());
    }

    public void testChosenPortIsNotReplaced() throws Exception {
        try {
            new FreeColServer(false, false, spec(), null, FreeCol.getServerPort(), "taken").shutdown();
            fail("A port the player chose must be used or refused");
        } catch (IOException expected) {
            // Others would look for the game at the chosen port.
        }
    }
}
