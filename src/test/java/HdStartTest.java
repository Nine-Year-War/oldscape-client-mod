import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Whether the client starts in HD mode.
 */
class HdStartTest {

    private final String before = System.getProperty("client.hd");

    @AfterEach
    void restore() {
        set(before);
    }

    @Test
    void startsInHdMode() {
        set(null);
        assertEquals(List.of(true), switchesAtStart());
        set("true");
        assertEquals(List.of(true), switchesAtStart());
    }

    @Test
    void unlessToldNotTo() {
        set("false");
        assertEquals(List.of(), switchesAtStart());
    }

    private static void set(String value) {
        if (value == null) {
            System.clearProperty("client.hd");
        } else {
            System.setProperty("client.hd", value);
        }
    }

    /**
     * Runs the game loop up to its first cycle, without a window.
     */
    private static List<Boolean> switchesAtStart() {
        System.setProperty("java.awt.headless", "true");
        List<Boolean> switches = new ArrayList<>();
        GameShell shell = new GameShell() {
            @Override
            public void setHd(boolean hd) {
                switches.add(hd);
            }

            @Override
            public void drawProgress(int percent, String message) {
            }

            @Override
            public void load() {
                state = -1;
            }

            @Override
            public void update() {
            }

            @Override
            public void unload() {
            }

            @Override
            public void draw() {
            }

            @Override
            public void refresh() {
            }
        };
        shell.run();
        return switches;
    }

}
