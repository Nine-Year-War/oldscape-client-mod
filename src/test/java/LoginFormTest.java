import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Keys on the title screen's login form, driven through {@link GameShell}'s real key handling.
 */
class LoginFormTest {

    private final List<String> logins = new ArrayList<>();
    private Game game;

    @BeforeEach
    void setUp() {
        System.setProperty("java.awt.headless", "true");
        game = new Game() {
            @Override
            public void login(String username, String password, boolean reconnect) {
                logins.add(username + "/" + password + "/" + reconnect);
            }
        };
        game.titleScreenState = 2;
        game.titleLoginField = 0;
        game.username = "";
        game.password = "";
    }

    @Test
    void enterInThePasswordFieldLogsIn() {
        type("zezima");
        press(KeyEvent.VK_ENTER, '\n');
        type("hunter2");
        assertEquals(List.of(), logins, "nothing is sent before Enter in the password field");

        press(KeyEvent.VK_ENTER, '\n');

        assertEquals(List.of("zezima/hunter2/false"), logins, "the same call as the login button");
        assertEquals(1, game.titleLoginField, "the cursor stays in the password field");
        assertEquals("hunter2", game.password);
    }

    @Test
    void enterInTheUsernameFieldMovesToThePassword() {
        type("zezima");
        press(KeyEvent.VK_ENTER, '\n');

        assertEquals(1, game.titleLoginField);
        assertEquals(List.of(), logins);
    }

    @Test
    void tabMovesBetweenTheFieldsWithoutLoggingIn() {
        press(KeyEvent.VK_TAB, '\t');
        assertEquals(1, game.titleLoginField);
        press(KeyEvent.VK_TAB, '\t');
        assertEquals(0, game.titleLoginField);
        assertEquals(List.of(), logins);
    }

    @Test
    void theLoginButtonStillWorks() {
        game.screenWidth = 765;
        game.screenHeight = 503;
        game.username = "zezima";
        game.password = "hunter2";
        game.mouseClickButton = 1;
        game.mouseClickX = (765 / 2) - 80;
        game.mouseClickY = (503 / 2) + 70;
        game.updateTitle();

        assertEquals(List.of("zezima/hunter2/false"), logins);
    }

    @Test
    void aSecondEnterPressedWhileLoggingInIsIgnored() {
        game.titleLoginField = 1;
        type("pw");
        key(KeyEvent.VK_ENTER, '\n');
        key(KeyEvent.VK_ENTER, '\n');
        game.updateTitle();

        assertEquals(1, logins.size());
    }

    private void type(String text) {
        for (char c : text.toCharArray()) {
            press(KeyEvent.getExtendedKeyCodeForChar(c), c);
        }
    }

    private void press(int keyCode, char keyChar) {
        key(keyCode, keyChar);
        game.updateTitle();
    }

    private void key(int keyCode, char keyChar) {
        game.keyPressed(new KeyEvent(game, KeyEvent.KEY_PRESSED, 0, 0, keyCode, keyChar));
        game.keyReleased(new KeyEvent(game, KeyEvent.KEY_RELEASED, 0, 0, keyCode, keyChar));
    }

}
