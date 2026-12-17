import javax.swing.*;
import java.awt.*;

public class GameFrame extends JFrame {

    public final GameShell shell;

    public GameFrame(GameShell shell) {
        this.shell = shell;
        setTitle("Jagex");
        setResizable(true);
        setLayout(new BorderLayout());
        add(shell, BorderLayout.CENTER);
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

}
