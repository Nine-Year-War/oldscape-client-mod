import javax.swing.*;
import java.awt.*;

public class GameFrame extends JFrame {

    private static final String SHELL = "shell";
    private static final String OTHER = "other";

    public final GameShell shell;
    /**
     * The game fills the whole window: either on the shell's own canvas or on another one that takes
     * its place, for HD mode.
     */
    private final CardLayout layout = new CardLayout();
    private final JPanel screen = new JPanel(layout);

    public GameFrame(GameShell shell) {
        this.shell = shell;
        setTitle("oldscape client mod");
        setResizable(true);
        setLayout(new BorderLayout());
        screen.setBackground(Color.BLACK);
        screen.add(shell, SHELL);
        add(screen, BorderLayout.CENTER);
        pack();

        // Never smaller than the game itself (1x).
        Insets insets = getInsets();
        setMinimumSize(new Dimension(
            shell.screenWidth + insets.left + insets.right,
            shell.screenHeight + insets.top + insets.bottom));
        setLocationRelativeTo(null);
        setVisible(true);
        transferFocus();
    }

    /**
     * Puts a component in the window without showing it yet.
     */
    public void addScreen(Component component) {
        screen.add(component, OTHER);
        screen.validate();
    }

    /**
     * Shows the component given to {@link #addScreen} in place of the shell.
     */
    public void showScreen(Component component) {
        layout.show(screen, OTHER);
        component.requestFocusInWindow();
    }

    /**
     * Shows the shell again.
     */
    public void showShell() {
        layout.show(screen, SHELL);
        shell.requestFocusInWindow();
    }

    /**
     * Takes the component given to {@link #addScreen} out of the window.
     */
    public void removeScreen(Component component) {
        screen.remove(component);
        screen.validate();
    }

}
