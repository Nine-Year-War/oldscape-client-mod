import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The connection to the game server. It writes on a thread of its own.
 */
class ConnectionTest {

    private final List<Thread> writers = new CopyOnWriteArrayList<>();
    private final CountDownLatch reached = new CountDownLatch(1);
    private final CountDownLatch goOn = new CountDownLatch(1);
    private volatile boolean slow;
    private FakeSocket socket;
    private Connection connection;

    @BeforeEach
    void connect() throws IOException {
        System.setProperty("java.awt.headless", "true");
        socket = new FakeSocket() {
            @Override
            protected void onReceive(byte[] all) {
                if (slow) {
                    reached.countDown();
                    try {
                        goOn.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
        };
        connection = new Connection(new Game() {
            @Override
            public void startThread(Runnable runnable, String name, int priority) {
                writers.add(Thread.ofPlatform().daemon().start(runnable));
            }
        }, socket);
    }

    @AfterEach
    void close() {
        goOn.countDown();
        connection.close();
    }

    private static void await(String what, BooleanSupplier happened) throws InterruptedException {
        long limit = System.nanoTime() + 5_000_000_000L;
        while (!happened.getAsBoolean()) {
            assertTrue(System.nanoTime() < limit, "waited for " + what);
            Thread.sleep(1);
        }
    }

    @Test
    void everythingArrivesInOrder() throws Exception {
        byte[] sent = new byte[30_000];
        for (int i = 0; i < sent.length; i++) {
            sent[i] = (byte) (i * 31);
        }
        for (int i = 0; i < sent.length; i += 100) {
            int end = i;
            await("room", () -> socket.received().length > (end - 4000));
            connection.write(sent, i, 100);
        }
        await("all of it", () -> socket.received().length == sent.length);
        assertArrayEquals(sent, socket.received());
        assertEquals(1, writers.size());
    }

    @Test
    void aServerThatDoesNotReadIsAnErrorInTheEnd() throws Exception {
        slow = true;
        connection.write(new byte[4000], 0, 4000);
        assertTrue(reached.await(5, java.util.concurrent.TimeUnit.SECONDS));
        connection.write(new byte[899], 0, 899);

        assertThrows(IOException.class, () -> connection.write(new byte[1], 0, 1));
    }

    @Test
    void aFailedWriteIsReportedByTheNextOne() throws Exception {
        socket.hangUp();
        connection.write(new byte[]{1}, 0, 1);

        await("the error", () -> {
            try {
                connection.write(new byte[]{2}, 0, 1);
                return false;
            } catch (IOException e) {
                return true;
            }
        });
    }

    /**
     * Closes the connection at the one moment when its writer would not notice: after it looked whether to
     * go on, and before it waits for more to write.
     */
    @Test
    void theWriterEndsWheneverTheConnectionIsClosed() throws Exception {
        slow = true;
        connection.write(new byte[]{1}, 0, 1);
        assertTrue(reached.await(5, java.util.concurrent.TimeUnit.SECONDS));
        synchronized (connection) {
            goOn.countDown();
            await("the writer", () -> writers.getFirst().getState() == Thread.State.BLOCKED);
            connection.close();
        }
        writers.getFirst().join(2000);

        assertEquals(Thread.State.TERMINATED, writers.getFirst().getState());
        assertTrue(socket.isClosed());
    }

    @Test
    void nothingHappensAfterClosing() throws IOException {
        socket.send(new byte[]{1, 2, 3});
        assertEquals(3, connection.available());
        connection.close();

        assertEquals(0, connection.available());
        connection.write(new byte[]{1}, 0, 1);
        assertEquals(0, socket.received().length);
        assertTrue(writers.isEmpty());
    }

}
