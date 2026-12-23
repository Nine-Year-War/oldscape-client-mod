import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ConnectException;
import java.net.Socket;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Downloading files from the update server.
 */
class OnDemandTest {

    private static final int SONGS = 2;
    private static final int FILE = 3;

    private final List<FakeSocket> sockets = new CopyOnWriteArrayList<>();
    private volatile boolean serverIsOff;
    private OnDemand ondemand;
    private Thread thread;

    @BeforeEach
    void start() {
        System.setProperty("java.awt.headless", "true");
        ondemand = new OnDemand();
        ondemand.game = new Game() {
            @Override
            public Socket openSocket(int port) throws IOException {
                if (serverIsOff) {
                    throw new ConnectException("off");
                }
                FakeSocket socket = new FakeSocket();
                socket.send(new byte[8]);
                sockets.add(socket);
                return socket;
            }
        };
        for (int store = 0; store < 4; store++) {
            ondemand.storeFileVersions[store] = new int[]{1, 1, 1, 1, 1};
            ondemand.storeFileChecksums[store] = new int[5];
            ondemand.storeFilePriorities[store] = new byte[5];
        }
        thread = Thread.ofPlatform().daemon().start(ondemand);
    }

    @AfterEach
    void stop() throws InterruptedException {
        ondemand.stop();
        thread.join(5000);
    }

    private void await(String what, BooleanSupplier happened) throws InterruptedException {
        long limit = System.nanoTime() + 5_000_000_000L;
        while (!happened.getAsBoolean()) {
            assertTrue(System.nanoTime() < limit, "waited for " + what);
            Thread.sleep(5);
            ondemand.socketOpenTime = 0; // it may connect again at once
        }
    }

    private void awaitRequest(int connection) throws InterruptedException {
        await("request on connection " + connection, () -> (sockets.size() > connection) && (sockets.get(connection).received().length >= 5));
    }

    private static byte[] zip(byte[] data) throws IOException {
        ByteArrayOutputStream zipped = new ByteArrayOutputStream();
        try (GZIPOutputStream out = new GZIPOutputStream(zipped)) {
            out.write(data);
        }
        return zipped.toByteArray();
    }

    private static byte[] part(int size, int number, byte[] contents) {
        return new PacketWriter().p1(SONGS).p2(FILE).p2(size).p1(number).raw(contents).bytes();
    }

    @Test
    void aFileIsDownloaded() throws Exception {
        ondemand.request(SONGS, FILE);
        awaitRequest(0);
        assertArrayEquals(new byte[]{15, SONGS, 0, FILE, 2}, Arrays.copyOf(sockets.getFirst().received(), 4 + 1), "the kind of connection, then store, file and priority");

        byte[] song = zip("a song".getBytes());
        sockets.getFirst().send(part(song.length, 0, song));

        OnDemandRequest[] done = new OnDemandRequest[1];
        await("file", () -> (done[0] = poll()) != null);
        assertEquals("a song", new String(done[0].data));
        assertEquals(0, ondemand.remaining());
    }

    /**
     * A file has as many bytes in its last part as in its first, and no more parts than it needs.
     */
    @ParameterizedTest
    @CsvSource({"5000, 2", "1000, 200"})
    void aFileIsAskedForAgainAfterNonsense(int size, int number) throws Exception {
        byte[] song = zip("a song".getBytes());
        ondemand.request(SONGS, FILE);
        awaitRequest(0);
        sockets.getFirst().send(part(1000, 0, new byte[500]));
        sockets.getFirst().send(part(size, number, new byte[500]));

        awaitRequest(1);
        sockets.get(1).send(part(song.length, 0, song));

        OnDemandRequest[] done = new OnDemandRequest[1];
        await("file", () -> (done[0] = poll()) != null);
        assertEquals("a song", new String(done[0].data));
    }

    /**
     * If that ended the thread, nothing would ever load again.
     */
    @Test
    void anUnexpectedErrorIsNotTheEnd() throws Exception {
        boolean[] failed = {false};
        FileStore cache = new FileStore(500_000, null, null, SONGS + 1) {
            @Override
            public byte[] read(int file) {
                return null;
            }

            @Override
            public void write(byte[] src, int file, int size) {
                if (!failed[0]) {
                    failed[0] = true;
                    throw new IllegalStateException("by the test");
                }
            }
        };
        ondemand.game.filestores[0] = cache;
        ondemand.game.filestores[SONGS + 1] = cache;
        byte[] song = zip("a song".getBytes());
        ondemand.request(SONGS, FILE);
        awaitRequest(0);
        sockets.getFirst().send(part(song.length, 0, song));

        awaitRequest(1);
        assertTrue(failed[0]);
        sockets.get(1).send(part(song.length, 0, song));

        OnDemandRequest[] done = new OnDemandRequest[1];
        await("file", () -> (done[0] = poll()) != null);
        assertEquals("a song", new String(done[0].data));
    }

    @Test
    void theServerIsTriedUntilItIsOn() throws Exception {
        serverIsOff = true;
        ondemand.request(SONGS, FILE);
        await("failures", () -> ondemand.failCount >= 2);

        serverIsOff = false;
        awaitRequest(0);
        assertEquals(0, ondemand.failCount);
    }

    /**
     * The server hangs up after 15 seconds without a word. Opening the connection again takes much longer
     * than a file.
     */
    @Test
    void aSignOfLifeKeepsAnIdleConnectionOpen() throws Exception {
        byte[] song = zip("a song".getBytes());
        ondemand.request(SONGS, FILE);
        awaitRequest(0);
        sockets.getFirst().send(part(song.length, 0, song));
        await("file", () -> poll() != null);
        int before = sockets.getFirst().received().length;

        ondemand.lastSendTime -= 9_000_000_000L;
        Thread.sleep(100);
        assertEquals(before, sockets.getFirst().received().length, "too early");

        ondemand.lastSendTime -= 1_500_000_000L;
        await("sign of life", () -> sockets.getFirst().received().length > before);
        Thread.sleep(100);
        byte[] received = sockets.getFirst().received();
        assertArrayEquals(new byte[]{0, 0, 0, 10}, Arrays.copyOfRange(received, before, received.length), "one is enough");
    }

    private OnDemandRequest poll() {
        try {
            return ondemand.poll();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

}
