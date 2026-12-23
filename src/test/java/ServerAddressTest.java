import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Which server the client talks to.
 */
class ServerAddressTest {

    private final String server = Game.server;
    private final int portOffset = Game.portOffset;
    private final List<Integer> ports = new ArrayList<>();
    private Game game;

    @BeforeEach
    void setUp() {
        System.setProperty("java.awt.headless", "true");
        game = new Game() {
            @Override
            public Socket openSocket(int port) {
                ports.add(port);
                return new FakeSocket();
            }
        };
    }

    @AfterEach
    void restore() {
        Game.server = server;
        Game.portOffset = portOffset;
    }

    static class Probe {

        public static void main(String[] args) {
            System.out.print("[" + Game.server + "]");
        }

    }

    private static String serverOf(String... options) throws Exception {
        List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true"));
        command.addAll(List.of(options));
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), "ServerAddressTest$Probe"));
        Process java = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        return new String(java.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    }

    @Test
    void theServerIsAStartOption() throws Exception {
        assertEquals("[play.example.org]", serverOf("-Dclient.server= play.example.org "));
    }

    @Test
    void withoutItTheServerIsOnThisComputer() throws Exception {
        assertEquals("[]", serverOf());
        assertTrue(InetAddress.getByName("").isLoopbackAddress());
    }

    @Test
    void theWebAddressIsAlwaysOne() {
        Game.portOffset = 3;
        Game.server = "";
        assertEquals("http://localhost:83", game.getCodeBase().toString());
        Game.server = "play.example.org";
        assertEquals("http://play.example.org:83", game.getCodeBase().toString());
        Game.server = "::1";
        assertEquals("http://[::1]:83", game.getCodeBase().toString());
    }

    @Test
    void thePortOffsetCountsForFilesToo() throws IOException {
        Game.portOffset = 100;
        game.jaggrabEnabled = true;
        game.openURL("crc");
        assertEquals(List.of(43695), ports);
    }

    /**
     * A web server that never answers must not stop the client for good.
     */
    @Test
    void downloadsOverTheWebHaveATimeLimit() throws IOException {
        URLConnection connection = game.openWeb("crc");
        assertEquals("http://localhost:" + (80 + portOffset) + "/crc", connection.getURL().toString());
        assertTrue(connection.getConnectTimeout() > 0);
        assertTrue(connection.getReadTimeout() > 0);
    }

    /**
     * A name often stands for an IPv6 and an IPv4 address, and the server may only be there on one.
     */
    @Test
    void everyAddressOfTheServerIsTried() throws IOException {
        InetAddress[] addresses = InetAddress.getAllByName("localhost");
        assumeTrue(addresses.length > 1, "localhost has only one address here");

        try (ServerSocket listener = new ServerSocket(0, 1, addresses[addresses.length - 1])) {
            Game.server = "localhost";
            try (Socket socket = new Game().openSocket(listener.getLocalPort())) {
                assertEquals(addresses[addresses.length - 1], socket.getInetAddress());
            }
        }
    }

}
