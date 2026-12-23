import org.junit.jupiter.api.Test;

import java.awt.Canvas;
import java.awt.Component;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * When HD mode shows its picture on the display.
 */
class HdPresentTest {

    private int shown;

    /**
     * macOS drops the frames of a window that others cover. When it comes to the front it would keep an
     * old picture for as long as the game draws nothing new, such as while the connection is lost.
     */
    @Test
    void aPictureThatStaysTheSameIsShownAgainNowAndThen() throws Exception {
        System.setProperty("java.awt.headless", "true");
        GameShell shell = new Game();
        set(shell, "hdFrame", new HdFrame(4, 4));
        set(shell, "gameLoop", Thread.currentThread());
        set(shell, "display", new HdDisplay() {
            @Override
            public Component component() {
                return new Canvas();
            }

            @Override
            public boolean present(HdFrame frame) {
                shown++;
                return true;
            }

            @Override
            public void close() {
            }
        });

        set(shell, "frameDirty", true);
        shell.present();
        shell.present();
        assertEquals(1, shown, "nothing changed");

        Thread.sleep(300);
        shell.present();
        shell.present();
        assertEquals(2, shown, "a moment later");
    }

    private static void set(GameShell shell, String name, Object value) throws ReflectiveOperationException {
        Field field = GameShell.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(shell, value);
    }

}
