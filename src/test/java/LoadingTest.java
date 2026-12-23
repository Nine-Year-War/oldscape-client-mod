import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Loading the client while the server is slow, off or wrong.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class LoadingTest {

    /**
     * Loads without the maps in the cache: they have to come from a server that is off at first.
     */
    @Test
    void whatIsMissingIsDownloadedOnceTheServerIsOn(@TempDir Path dir) throws IOException {
        List<String> messages = new ArrayList<>();
        int[] connections = {0};

        try (RandomAccessFile dat = new RandomAccessFile(dir.resolve("dat").toFile(), "rw");
             RandomAccessFile idx = new RandomAccessFile(dir.resolve("idx").toFile(), "rw")) {
            FileStore[] maps = new FileStore[1];
            TestClient client = TestClient.load(new TestClient() {
                @Override
                public void drawProgress(int percent, String message) throws IOException {
                    super.drawProgress(percent, message);
                    messages.add(message);
                    if (message.equals("Requesting maps")) {
                        maps[0] = filestores[4];
                        filestores[4] = new FileStore(500_000, dat, idx, 5);
                    }
                    if (ondemand != null) {
                        ondemand.socketOpenTime = 0; // it may connect again at once
                    }
                }

                @Override
                public Socket openSocket(int port) throws IOException {
                    if (++connections[0] <= 6) {
                        throw new ConnectException("off");
                    }
                    return new Server() {
                        @Override
                        protected byte[] file(int store, int file) {
                            assertEquals(3, store);
                            return maps[0].read(file);
                        }
                    };
                }
            });

            assertFalse(client.errorLoading);
            assertTrue(messages.contains("Connection error - Retrying"), messages.toString());
            int lumbridge = client.ondemand.getMapFile(0, 48, 48);
            assertArrayEquals(maps[0].read(lumbridge), client.filestores[4].read(lumbridge), "saved to the cache");
        }
    }

    /**
     * A window that is closed while the client waits for the server.
     */
    @Test
    void closingTheWindowEndsTheWait() throws IOException {
        System.setProperty("java.awt.headless", "true");
        Game.started = false;
        int[] tries = {0};
        Game client = new Game() {
            @Override
            public void drawProgress(int percent, String message) {
                if (message.contains("retry")) {
                    state = -1; // as destroy() does
                }
            }

            @Override
            public DataInputStream openURL(String s) throws IOException {
                if (++tries[0] > 1) {
                    fail("tried again");
                }
                throw new ConnectException("off");
            }
        };

        long start = System.nanoTime();
        client.load();
        assertTrue((System.nanoTime() - start) < 1_000_000_000L, "took too long");
        assertFalse(client.errorLoading, "nothing went wrong");
    }

    /**
     * However long the server is off, the client goes on trying.
     */
    @Test
    void theServerIsTriedAgainAndAgain() throws IOException {
        System.setProperty("java.awt.headless", "true");
        List<String> messages = new ArrayList<>();
        int[] tries = {0};
        Game client = new Game() {
            @Override
            public void drawProgress(int percent, String message) {
                messages.add(message);
            }

            @Override
            void pause(long millis) {
                // no need to wait
            }

            @Override
            public DataInputStream openURL(String s) throws IOException {
                if (++tries[0] <= 15) {
                    throw new ConnectException("off");
                }
                PacketWriter checksums = new PacketWriter();
                int sum = 1234;
                for (int i = 0; i < 9; i++) {
                    checksums.p4(i + 1);
                    sum = (sum << 1) + i + 1;
                }
                return new DataInputStream(new ByteArrayInputStream(checksums.p4(sum).bytes()));
            }
        };
        client.loadArchiveChecksums();

        assertEquals(16, tries[0]);
        assertEquals(9, client.archiveChecksum[8]);
        assertFalse(messages.toString().contains("reload"), messages.toString());
    }

}
