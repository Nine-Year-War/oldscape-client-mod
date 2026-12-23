import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What is left when the client ends because of an error.
 */
class CrashTest {

    private final List<String> events = new ArrayList<>();

    /**
     * Runs a game loop without a window, whose first tick does this.
     */
    private void run(Runnable tick, Runnable unload) {
        System.setProperty("java.awt.headless", "true");
        System.setProperty("client.hd", "false");
        try {
            new GameShell() {
                @Override
                public void drawProgress(int percent, String message) {
                }

                @Override
                public void load() {
                }

                @Override
                public void update() {
                    tick.run();
                    state = -1;
                }

                @Override
                public void unload() {
                    events.add("unload");
                    unload.run();
                }

                @Override
                public void draw() {
                }

                @Override
                public void refresh() {
                }

                @Override
                void showCrash(Throwable crash) {
                    events.add("show " + crash.getMessage());
                }

                @Override
                void exit(int status) {
                    events.add("exit " + status);
                }
            }.run();
        } finally {
            System.clearProperty("client.hd");
        }
    }

    private static void nothing() {
    }

    @Test
    void closingTheWindowIsNoCrash() {
        run(CrashTest::nothing, CrashTest::nothing);
        assertEquals(List.of("unload", "exit 0"), events);
    }

    @Test
    void aCrashIsShownAndHasItsOwnExitCode() {
        run(() -> {
            throw new IllegalStateException("on purpose");
        }, CrashTest::nothing);
        assertEquals(List.of("unload", "show on purpose", "exit 1"), events);
    }

    @Test
    void runningOutOfMemoryIsACrashToo() {
        run(() -> {
            throw new OutOfMemoryError("on purpose");
        }, () -> {
            throw new IllegalStateException("and unloading fails as well");
        });
        assertEquals(List.of("unload", "show on purpose", "exit 1"), events);
    }

    @Test
    void theLogIsKeptInAFile(@TempDir Path dir) throws IOException {
        Log.keepIn(dir);
        try {
            Log.error("Something failed", new IllegalStateException("on purpose"));
        } finally {
            Log.keepIn(null);
        }
        Log.info("Not in the file");

        String log = Files.readString(dir.resolve("client.0.log"));
        assertTrue(log.contains("Something failed"), log);
        assertTrue(log.contains("IllegalStateException: on purpose"), log);
        assertTrue(log.contains("at CrashTest."), log);
        assertTrue(!log.contains("Not in the file"), log);
    }

}
