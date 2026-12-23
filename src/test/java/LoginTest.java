import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.awt.event.KeyEvent;
import java.io.IOException;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Logging in, losing the connection and logging out, in the whole client.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class LoginTest {

    private static final byte[] TRY_AGAIN = {1};
    private static final byte[] WRONG_PASSWORD = {3};
    private static final byte[] LEFT_ANOTHER_WORLD = {21, 1};
    private static final byte[] RECONNECTED = {15};
    private static final byte[] HANG_UP = {};

    private static TestClient client;
    private static volatile boolean serverIsOff;
    /**
     * Makes the next tick or the next picture of the game fail.
     */
    private static boolean failTick;
    private static boolean failPicture;
    private static boolean hd;
    /**
     * How often the 3D view was shown in HD mode: with the world behind it, and without.
     */
    private static int withWorld;
    private static int withoutWorld;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient() {
            @Override
            public Socket openSocket(int port) throws IOException {
                if (serverIsOff) {
                    throw new ConnectException("off");
                }
                return super.openSocket(port);
            }

            @Override
            public boolean isHd() {
                return hd;
            }

            @Override
            public void blitOverScene(DrawArea area, int x, int y, HdScene scene) {
                assertTrue(scene.cornerCount() > 1000, "an empty world");
                withWorld++;
            }

            @Override
            public void blit(DrawArea area, int x, int y) {
                if (area == areaViewport) {
                    withoutWorld++;
                }
            }

            @Override
            public void updateGame() {
                if (failTick) {
                    failTick = false;
                    throw new IllegalStateException("on purpose");
                }
                super.updateGame();
            }

            @Override
            public void drawScene() {
                if (failPicture) {
                    failPicture = false;
                    // As if in the middle of an item's picture.
                    Draw3D.init3D(32, 32);
                    Draw3D.jagged = false;
                    Draw3D.alpha = 200;
                    throw new IllegalStateException("on purpose");
                }
                super.drawScene();
            }
        });
    }

    @BeforeEach
    void titleScreen() {
        serverIsOff = false;
        hd = false;
        client.logout();
        client.loginAnswers.clear();
        client.servers.clear();
        client.titleScreenState = 2;
        client.username = "tester";
        client.password = "secret";
    }

    private static void await(String what, BooleanSupplier happened) throws Exception {
        long limit = System.nanoTime() + 8_000_000_000L;
        while (!happened.getAsBoolean()) {
            assertTrue(System.nanoTime() < limit, "waited for " + what + "; " + client.loginMessage0 + " " + client.loginMessage1);
            client.idleNetCycles = 0;
            client.tick();
            client.draw();
            Thread.sleep(1);
        }
    }

    private static void awaitMessage(String message) throws Exception {
        await(message, () -> (client.loginMessage0 + "|" + client.loginMessage1).equals(message));
    }

    private static void click(int x, int y) {
        client.mouseClickButton = 1;
        client.mouseClickX = x;
        client.mouseClickY = y;
        client.updateTitle();
        client.mouseClickButton = 0;
    }

    private static void assertAllClosed(int count) throws Exception {
        assertEquals(count, client.servers.size());
        await("closed connections", () -> client.servers.stream().allMatch(FakeSocket::isClosed));
    }

    @Test
    void theServerGetsWhatItAlwaysGot() throws Exception {
        client.login("tester", "secret", false);
        await("the game", () -> client.ingame);

        ByteBuffer sent = ByteBuffer.wrap(client.servers.getFirst().received());
        assertEquals(14, sent.get(), "a login");
        assertEquals((StringUtil.toBase37("tester") >> 16) & 31, sent.get(), "part of the name");
        assertEquals(16, sent.get(), "a new session");
        int length = sent.get() & 0xff;
        assertEquals(length, sent.remaining());
        assertEquals((byte) 255, sent.get());
        assertEquals(317, sent.getShort());
        assertEquals(0, sent.get(), "high memory");
        for (int i = 0; i < 9; i++) {
            assertEquals(client.archiveChecksum[i], sent.getInt());
        }
        assertEquals(sent.get() & 0xff, sent.remaining(), "the encrypted block, up to the end");
        assertTrue((sent.remaining() >= 120) && (sent.remaining() <= 129), "about 1024 bits");
    }

    @Test
    void theWindowKeepsWorkingWhileTheServerThinks() throws Exception {
        client.loginAnswers.add(TRY_AGAIN);
        long start = System.nanoTime();
        client.login("tester", "secret", false);
        client.tick();
        client.draw();
        assertTrue((System.nanoTime() - start) < 1_000_000_000L, "the game loop had to wait");
        assertFalse(client.ingame);
        assertEquals("Connecting to server...", client.loginMessage1);

        await("the game", () -> client.ingame);
        assertTrue(client.servers.get(0).isClosed());
        assertFalse(client.servers.get(1).isClosed());
    }

    @Test
    void theCancelButtonEndsALogin() throws Exception {
        client.loginAnswers.add(TRY_AGAIN);
        client.login("tester", "secret", false);
        await("the first try", () -> client.servers.size() == 1);
        click((765 / 2) + 80, (503 / 2) + 70);

        assertEquals(0, client.titleScreenState);
        assertAllClosed(1);
        Thread.sleep(2200); // it would have tried again by now
        client.tick();
        assertFalse(client.ingame);
        assertEquals(1, client.servers.size());
    }

    @Test
    void theLoginButtonAndTheFieldsWaitForTheAnswer() throws Exception {
        client.loginAnswers.add(TRY_AGAIN);
        client.titleLoginField = 1;
        client.login("tester", "secret", false);
        click((765 / 2) - 80, (503 / 2) + 70);
        for (char key : "x\n".toCharArray()) {
            client.keyPressed(new KeyEvent(client, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.getExtendedKeyCodeForChar(key), key));
        }
        client.tick();
        Thread.sleep(200);

        assertEquals(1, client.servers.size());
        assertEquals("secret", client.password);
    }

    @Test
    void failedLoginsLeaveNothingOpen() throws Exception {
        for (int i = 1; i <= 3; i++) {
            client.loginAnswers.add(WRONG_PASSWORD);
            client.login("tester", "wrong", false);
            awaitMessage("|Invalid username or password.");
            assertAllClosed(i);
            assertEquals("tester", client.username);
        }
    }

    @Test
    void theCountdownFromAnotherWorldIsShown() throws Exception {
        client.loginAnswers.add(LEFT_ANOTHER_WORLD);
        client.login("tester", "secret", false);
        awaitMessage("You have only just left another world|Your profile will be transferred in: 1 seconds");
        awaitMessage("You have only just left another world|Your profile will be transferred in: 0 seconds");
        await("the game", () -> client.ingame);
    }

    @Test
    void aServerThatHangsUpGetsThreeTries() throws Exception {
        for (int i = 0; i < 5; i++) {
            client.loginAnswers.add(HANG_UP);
        }
        client.login("tester", "secret", false);
        awaitMessage("No response from loginserver|Please wait 1 minute and try again.");
        assertAllClosed(3);
    }

    @Test
    void aServerThatIsOffIsAnError() throws Exception {
        serverIsOff = true;
        client.login("tester", "secret", false);
        awaitMessage("|Error connecting to server.");
        assertFalse(client.ingame);
    }

    @Test
    void aLostConnectionIsOpenedAgain() throws Exception {
        client.enter();
        PlayerEntity player = Game.localPlayer;
        TestClient.Server lost = client.servers.getLast();
        client.loginAnswers.add(RECONNECTED);
        client.tryReconnect();
        assertFalse(lost.isClosed(), "not before the login has ended");
        await("the game", () -> client.ingame);

        TestClient.Server now = client.servers.getLast();
        assertEquals(18, now.received()[2], "the same session");
        assertTrue(lost.isClosed());
        assertFalse(now.isClosed());
        assertEquals(player, Game.localPlayer);
        assertNotNull(client.npcs[TestClient.NPC]);
        assertEquals(2, client.sceneState);

        client.randomIn = null;
        client.receive(PacketIn.MESSAGE_GAME, new PacketWriter().text("Hello again."));
        assertEquals("Hello again.", client.messageText[0]);
        client.out.position = 0;
        client.play(60);
        assertTrue(now.received().length > (4 + (now.received()[3] & 0xff)), "the client talks to the new connection");
    }

    @Test
    void aConnectionThatStaysLostEndsAtTheTitleScreen() throws Exception {
        client.enter();
        TestClient.Server lost = client.servers.getLast();
        client.loginAnswers.add(WRONG_PASSWORD);
        client.tryReconnect();
        await("the title screen", () -> client.connection == null && client.titleScreenState == 0 && client.username.isEmpty());

        assertFalse(client.ingame);
        assertTrue(lost.isClosed());
        assertAllClosed(client.servers.size());
    }

    /**
     * What the player saw last stays, with the message on top.
     */
    @Test
    void theGameStaysOnScreenMeanwhile() throws Exception {
        client.enter();
        client.loginAnswers.add(TRY_AGAIN);
        client.tryReconnect();
        int[] picture = client.areaViewport.pixels.clone();
        for (int i = 0; i < 20; i++) {
            client.tick();
            client.draw();
        }

        assertFalse(client.ingame);
        assertArrayEquals(picture, client.areaViewport.pixels);
        assertNull(client.imageTitle4, "no title screen");
        await("the game", () -> client.ingame);
    }

    /**
     * In HD mode the world is not part of the picture that the message is written on.
     */
    @Test
    void theWorldStaysOnScreenInHdModeToo() throws Exception {
        hd = true;
        client.enter();
        client.play(1);
        withWorld = 0;
        withoutWorld = 0;
        client.loginAnswers.add(RECONNECTED);
        client.tryReconnect();
        assertEquals(1, withWorld);

        await("the game", () -> client.ingame);
        client.randomIn = null;
        client.receive(PacketIn.REBUILD_REGION, new PacketWriter().p2a((3213 >> 3) + 1).p2(3428 >> 3));
        client.draw();
        assertTrue(client.sceneState != 2);
        assertEquals(0, withoutWorld, "Loading - please wait");

        // Whoever logs in next does not get to see it.
        client.logout();
        client.login("tester", "secret", false);
        await("the game", () -> client.ingame);
        withWorld = 0;
        client.redrawTitleBackground = true;
        client.draw();
        assertEquals(0, withWorld);
    }

    /**
     * The server does not know the old session any more: the game starts afresh, as after a login.
     */
    @Test
    void aNewSessionStartsAfresh() throws Exception {
        client.enter();
        PlayerEntity player = Game.localPlayer;
        client.tryReconnect();
        await("the game", () -> client.ingame);

        assertFalse(player == Game.localPlayer);
        assertNull(client.npcs[TestClient.NPC]);
        assertEquals(0, client.sceneState);
        assertTrue(Arrays.stream(client.messageText).allMatch(java.util.Objects::isNull));
    }

    @Test
    void theNextPlayerDoesNotInheritIgnoredNames() throws Exception {
        client.enter();
        client.receive(PacketIn.IGNORE_LIST, new PacketWriter().p8(StringUtil.toBase37("spammer")));
        assertEquals(1, client.ignoreCount);
        client.enter();

        assertEquals(0, client.ignoreCount);
    }

    private static void assertGameEnded(FakeSocket server) {
        assertFalse(client.ingame);
        assertTrue(server.isClosed());
        assertEquals(2, client.titleScreenState);
        assertEquals("The game has stopped because of an error.|You can log in again.", client.loginMessage0 + "|" + client.loginMessage1);
    }

    @Test
    void anErrorEndsTheGameButNotTheClient() throws Exception {
        client.enter();
        failTick = true;
        client.play(2);
        assertGameEnded(client.servers.getLast());

        client.enter();
        client.play(2);
    }

    @Test
    void anErrorWhileDrawingDoesNotSpoilTheNextGame() throws Exception {
        client.enter();
        failPicture = true;
        client.play(2);
        assertGameEnded(client.servers.getLast());

        client.enter();
        client.play(1);
        assertEquals(334, Draw3D.lineOffset.length);
        assertEquals(256, Draw3D.centerX);
        assertEquals(167, Draw3D.centerY);
        assertEquals(0, Draw3D.alpha);
        assertTrue(Draw3D.jagged);
    }

    @Test
    void loggingOutClosesTheConnection() throws Exception {
        client.enter();
        TestClient.Server server = client.servers.getLast();
        server.send(PacketWriter.packet(PacketIn.LOGOUT, new PacketWriter()));
        await("the title screen", () -> !client.ingame);

        assertTrue(server.isClosed());
        assertEquals(0, client.titleScreenState);
    }

}
