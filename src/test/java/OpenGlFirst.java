import com.jogamp.opengl.GLException;
import com.jogamp.opengl.GLProfile;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Starts JOGL before the first test of each Java. Without a window it finds no OpenGL any more once
 * something else has used AWT, and {@link HdPictureTest} would be skipped, depending on which tests came
 * before it.
 */
public class OpenGlFirst implements BeforeAllCallback {

    private static boolean started;

    @Override
    public synchronized void beforeAll(ExtensionContext context) {
        if (started) {
            return;
        }
        started = true;
        System.setProperty("java.awt.headless", "true");
        try {
            GLProfile.initSingleton();
        } catch (GLException | LinkageError e) {
            // No OpenGL on this computer.
        }
    }

}
