import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How the game loop hands typed keys to the game: each one once, whatever the moment it is pressed.
 */
class KeyInputTest {

    private final StringBuilder read = new StringBuilder();
    private String typedBeforeReading = "";
    private String typedAfterReading = "";
    private boolean reading = true;
    private Game game;

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    @BeforeEach
    void setUp() {
        game = new Game() {
            @Override
            public void update() {
                press(typedBeforeReading);
                if (reading) {
                    for (int key = pollKey(); key != -1; key = pollKey()) {
                        read.append((char) key);
                    }
                }
                press(typedAfterReading);
                typedBeforeReading = "";
                typedAfterReading = "";
            }
        };
    }

    @Test
    void keysPressedBetweenTicksAreRead() throws IOException {
        press("ab");
        game.tick();
        press("c");
        game.tick();

        assertEquals("abc", read.toString());
    }

    @Test
    void aKeyPressedDuringATickIsNotLost() throws IOException {
        press("::h");
        typedAfterReading = "d";
        game.tick();
        assertEquals("::h", read.toString());

        game.tick();
        assertEquals("::hd", read.toString());
    }

    @Test
    void aKeyPressedJustBeforeReadingIsReadOnce() throws IOException {
        press("a");
        typedBeforeReading = "b";
        typedAfterReading = "c";
        game.tick();
        game.tick();
        game.tick();

        assertEquals("abc", read.toString());
    }

    @Test
    void keysNobodyReadsAreDroppedAfterTheTick() throws IOException {
        // Otherwise they would turn up in the next text field that opens.
        reading = false;
        press("lost");
        game.tick();
        reading = true;
        press("x");
        game.tick();

        assertEquals("x", read.toString());
    }

    @Test
    void theQueueWrapsAround() throws IOException {
        StringBuilder typed = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            char c = (char) ('a' + (i % 26));
            typed.append(c);
            if ((i % 3) == 0) {
                typedAfterReading = String.valueOf(c);
            } else {
                press(String.valueOf(c));
            }
            game.tick();
        }
        game.tick();

        assertEquals(typed.toString(), read.toString());
    }

    private void press(String text) {
        for (char c : text.toCharArray()) {
            int code = KeyEvent.getExtendedKeyCodeForChar(c);
            game.keyPressed(new KeyEvent(game, KeyEvent.KEY_PRESSED, 0, 0, code, c));
            game.keyReleased(new KeyEvent(game, KeyEvent.KEY_RELEASED, 0, 0, code, c));
        }
    }

}
