import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * "Press Enter to Chat" and the tab hotkeys, driven through {@link GameShell}'s real key handling
 * (key events in, {@link Game#handleInputKey()} out).
 */
class ChatAndHotkeyTest {

    private Game game;

    @BeforeEach
    void setUp() {
        System.setProperty("java.awt.headless", "true");
        game = new Game();
        Arrays.fill(game.tabInterfaceID, 1); // every tab has an interface
        game.out.random = new IsaacRandom(new int[4]);
        game.selectedTab = 3;
    }

    @Test
    void typingDoesNothingUntilEnterIsPressed() {
        type("hi");

        assertFalse(game.chatInputActive);
        assertEquals("", game.chatTyped);
    }

    @Test
    void enterStartsChatAndThenKeysType() {
        enter();
        type("hi");

        assertTrue(game.chatInputActive);
        assertEquals("hi", game.chatTyped);
    }

    @Test
    void sendingAMessageEndsChat() {
        enter();
        type("::hi");
        int before = game.out.position;
        enter();

        assertTrue(game.out.position > before, "the command was sent");
        assertEquals("", game.chatTyped);
        assertFalse(game.chatInputActive);
    }

    @Test
    void enterOnAnEmptyLineEndsChat() {
        enter();
        enter();

        assertFalse(game.chatInputActive);
    }

    @Test
    void escapeEndsChatKeepsTheTextAndDoesNotOpenTheLogoutTab() {
        enter();
        type("ab");
        press(KeyEvent.VK_ESCAPE, (char) 27);

        assertFalse(game.chatInputActive);
        assertEquals("ab", game.chatTyped);
        assertEquals(3, game.selectedTab);

        enter();
        assertTrue(game.chatInputActive);
        assertEquals("ab", game.chatTyped, "the unsent text comes back");
    }

    @Test
    void numberKeysAndEscapeOpenTabs() {
        int[][] keyToTab = {{'1', 0}, {'2', 3}, {'3', 5}, {'4', 6}, {'5', 4}, {'6', 11}, {'7', 12}};
        for (int[] pair : keyToTab) {
            game.redrawSidebar = false;
            game.redrawSideicons = false;
            type(String.valueOf((char) pair[0]));
            assertEquals(pair[1], game.selectedTab, "key " + (char) pair[0]);
            assertTrue(game.redrawSidebar && game.redrawSideicons, "key " + (char) pair[0] + " redraws the sidebar");
        }
        press(KeyEvent.VK_ESCAPE, (char) 27);
        assertEquals(10, game.selectedTab, "Esc opens the logout tab");
    }

    @Test
    void otherNumberKeysDoNothing() {
        type("890");

        assertEquals(3, game.selectedTab);
    }

    @Test
    void whileChattingNumberKeysTypeDigits() {
        enter();
        type("1234567");

        assertEquals("1234567", game.chatTyped);
        assertEquals(3, game.selectedTab);
    }

    @Test
    void aHotkeyDoesNotOpenAHiddenTab() {
        game.tabInterfaceID[5] = -1;
        type("3");

        assertEquals(3, game.selectedTab);
    }

    @Test
    void promptsStillGetTheirKeys() {
        game.chatbackInputType = 1; // "Enter amount"
        game.chatbackInput = "";
        type("12");

        assertEquals("12", game.chatbackInput);
        assertEquals(3, game.selectedTab);
        assertFalse(game.chatInputActive);
    }

    @Test
    void duringADialogueHotkeysWorkButChatDoesNotStart() {
        game.chatInterfaceID = 4882; // something open in the chatbox
        enter();
        type("2");

        assertFalse(game.chatInputActive);
        assertEquals(3, game.selectedTab);
        type("5");
        assertEquals(4, game.selectedTab);
    }

    private void type(String text) {
        for (char c : text.toCharArray()) {
            press(KeyEvent.getExtendedKeyCodeForChar(c), c);
        }
    }

    private void enter() {
        press(KeyEvent.VK_ENTER, '\n');
    }

    private void press(int keyCode, char keyChar) {
        game.keyPressed(new KeyEvent(game, KeyEvent.KEY_PRESSED, 0, 0, keyCode, keyChar));
        game.keyReleased(new KeyEvent(game, KeyEvent.KEY_RELEASED, 0, 0, keyCode, keyChar));
        game.handleInputKey();
    }

}
