import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The ::hd and ::ld commands, typed into chat.
 */
class HdCommandTest {

    private final List<Boolean> switches = new ArrayList<>();
    private Game game;

    @BeforeEach
    void setUp() {
        System.setProperty("java.awt.headless", "true");
        game = new Game() {
            @Override
            public void setHd(boolean hd) {
                switches.add(hd);
            }
        };
        game.ingame = true;
        game.out.random = new IsaacRandom(new int[4]);
    }

    @ParameterizedTest
    @ValueSource(strings = {"::hd", "::HD", "::ld", "::Ld", "::hd ", " ::ld"})
    void theServerDoesNotHearOfThem(String command) {
        for (int rights = 0; rights <= 2; rights++) {
            game.rights = rights;
            say(command);
        }
        boolean hd = command.trim().equalsIgnoreCase("::hd");
        assertEquals(List.of(hd, hd, hd), switches, "for every player, not only staff");
        assertEquals(0, game.out.position, "bytes sent");
        assertEquals("", game.chatTyped);
        assertFalse(game.chatInputActive);
    }

    @ParameterizedTest
    @ValueSource(strings = {"::hdx", "::h", "::ldd", "::bank"})
    void otherCommandsStillGoToTheServer(String command) {
        say(command);

        assertEquals(List.of(), switches);
        // The opcode, the length, and the text without the colons, ended by a line feed.
        assertEquals(2 + (command.length() - 1), game.out.position, "bytes sent");
        assertEquals(command.length() - 1, game.out.data[1]);
        assertEquals(command.substring(2) + "\n", new String(game.out.data, 2, command.length() - 1, java.nio.charset.StandardCharsets.ISO_8859_1));
    }

    @Test
    void saysWhatIsGoingOn() {
        say("::hd");
        assertEquals("Starting HD mode...", game.messageText[0]);
        say("::ld");
        assertTrue(game.messageText[0].startsWith("HD mode is already off"), game.messageText[0]);

        game.hdChanged(new UnsupportedOperationException("no OpenGL"));
        assertEquals("HD mode does not work on this computer, so it is off.", game.messageText[0]);
    }

    private void say(String text) {
        press(KeyEvent.VK_ENTER, '\n');
        for (char c : text.toCharArray()) {
            press(KeyEvent.getExtendedKeyCodeForChar(c), c);
        }
        press(KeyEvent.VK_ENTER, '\n');
    }

    private void press(int keyCode, char keyChar) {
        game.keyPressed(new KeyEvent(game, KeyEvent.KEY_PRESSED, 0, 0, keyCode, keyChar));
        game.keyReleased(new KeyEvent(game, KeyEvent.KEY_RELEASED, 0, 0, keyCode, keyChar));
        game.handleInputKey();
    }

}
