import com.jogamp.nativewindow.NativeSurface;
import com.jogamp.nativewindow.OffscreenLayerSurface;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL3;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.GLContext;
import com.jogamp.opengl.GLException;
import com.jogamp.opengl.GLProfile;
import com.jogamp.opengl.Threading;
import com.jogamp.opengl.awt.GLCanvas;

import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Graphics;
import java.lang.reflect.InvocationTargetException;

/**
 * The part of the window that OpenGL draws on in HD mode.
 *
 * <p>JOGL chooses its native code by itself: it looks up the operating system and processor and loads
 * the jar made for them (see pom.xml).
 */
final class HdCanvas extends GLCanvas implements HdDisplay {

    /**
     * How many frames go by between checks for OpenGL errors. Checking makes the processor wait for
     * the graphics card.
     */
    private static final int ERROR_CHECK_INTERVAL = 500;
    /**
     * How long to wait for macOS to let go of the canvas, in milliseconds. It normally takes a few.
     */
    private static final int CLOSE_TIMEOUT = 2000;

    private final transient GameShell shell;
    private transient HdRenderer renderer;
    private int frames;

    private HdCanvas(GameShell shell) {
        super(capabilities());
        this.shell = shell;
        // Frames are shown by present, not whenever the window system asks for a repaint.
        setAutoSwapBufferMode(false);
        setFocusTraversalKeysEnabled(false);
        addMouseListener(shell);
        addMouseMotionListener(shell);
        addMouseWheelListener(shell);
        addKeyListener(shell);
        addFocusListener(shell);
    }

    /**
     * Starts JOGL and creates the canvas. Takes a few seconds the first time, so not for the game loop
     * or the event dispatch thread.
     *
     * @throws GLException  if the computer cannot do HD.
     * @throws LinkageError if JOGL or its native code is missing.
     */
    static HdDisplay open(GameShell shell) throws InterruptedException {
        // JOGL would otherwise pass all drawing on to the event dispatch thread.
        Threading.disableSingleThreading();

        if (!GLProfile.isAvailable(GLProfile.GL3)) {
            throw new GLException("OpenGL 3.3 is not available");
        }

        HdCanvas[] canvas = new HdCanvas[1];
        try {
            SwingUtilities.invokeAndWait(() -> canvas[0] = new HdCanvas(shell));
        } catch (InvocationTargetException e) {
            throw new GLException("Could not create the canvas", e.getCause());
        }
        return canvas[0];
    }

    private static GLCapabilities capabilities() {
        GLCapabilities capabilities = new GLCapabilities(GLProfile.get(GLProfile.GL3));
        capabilities.setDepthBits(0); // everything is drawn from far to near
        return capabilities;
    }

    @Override
    public Component component() {
        return this;
    }

    @Override
    public boolean present(HdFrame frame) {
        GLContext context = getContext();
        if ((context == null) || !isRealized()) {
            return false;
        }
        int status = context.makeCurrent();
        if (status == GLContext.CONTEXT_NOT_CURRENT) {
            return false;
        }
        try {
            GL3 gl = context.getGL().getGL3();
            if ((renderer == null) || (status == GLContext.CONTEXT_CURRENT_NEW)) {
                renderer = new HdRenderer(gl);
                gl.setSwapInterval(1); // one frame per refresh of the display
                checkErrors(gl);
            }
            renderer.draw(gl, frame, gl.getDefaultDrawFramebuffer(), getSurfaceWidth(), getSurfaceHeight());
            if ((frames++ % ERROR_CHECK_INTERVAL) == 0) {
                checkErrors(gl);
            }
            context.getGLDrawable().swapBuffers();
        } finally {
            context.release();
        }
        return true;
    }

    private static void checkErrors(GL3 gl) {
        int error = gl.glGetError();
        if (error != GL.GL_NO_ERROR) {
            throw new GLException("OpenGL error 0x" + Integer.toHexString(error));
        }
    }

    @Override
    public void close() {
        NativeSurface surface = getNativeSurface();
        destroy();

        // On macOS the picture is in a layer of the window, which JOGL takes out and frees on the
        // system's own thread, a moment later. If the canvas leaves the window before that, JOGL can try
        // to take the layer out once more after it is freed, and the whole client crashes.
        if (surface instanceof OffscreenLayerSurface layer) {
            try {
                for (int waited = 0; layer.isSurfaceLayerAttached() && (waited < CLOSE_TIMEOUT); waited++) {
                    Thread.sleep(1L);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void update(Graphics g) {
        shell.paint(g);
    }

    @Override
    public void paint(Graphics g) {
        shell.paint(g);
    }

}
