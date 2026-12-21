import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public abstract class GameShell extends Canvas implements Runnable, MouseListener, MouseMotionListener, KeyListener, FocusListener {

    public final long[] otim = new long[10];
    public final double[] frameTime = new double[100];
    public final int[] actionKey = new int[128];
    public final int[] keyQueue = new int[128];
    /**
     * Above 0: shut down after that many cycles. -1: shut down requested (window closed).
     * -2: shutting down. Written by the event dispatch thread, read by the game loop.
     */
    public volatile int state;
    public int deltime = 20;
    public int mindel = 1;
    public int fps;
    public boolean debug = false;
    public int screenWidth;
    public int screenHeight;
    /**
     * Guards {@link #frameImage}, {@link #frameGraphics} and {@link #frameDirty}. The game loop and
     * the title-screen flames thread both draw, and the event dispatch thread presents on repaint.
     */
    private final Object frameLock = new Object();
    /**
     * The whole client image. Regions are drawn into it as they change (see {@link #blit}), and it
     * is shown on screen in one piece by {@link #present}.
     */
    private BufferedImage frameImage;
    private Graphics2D frameGraphics;
    private boolean frameDirty;
    private BufferStrategy bufferStrategy;
    /**
     * A copy of {@link #frameImage} in video memory, drawn from when the window is scaled. Scaling
     * a {@link BufferedImage} that changes every frame is slow (about 20-30 ms a frame); copying it
     * to video memory at its own size and scaling that is not. Guarded by {@link #frameLock}.
     */
    private VolatileImage scaledSource;
    public GameFrame frame;
    public boolean refresh = true;
    public volatile boolean focused = true;
    public volatile int idleCycles;
    public volatile int mouseButton;
    public volatile int mouseX;
    public volatile int mouseY;
    // Input arrives on the event dispatch thread and is read by the game loop.
    // Clicks are handed over under this lock so one landing mid-copy is not lost (see run()).
    private final Object inputLock = new Object();
    /**
     * Written after input that changes plain fields ({@link #actionKey}); the game loop reads it
     * every tick, which makes those writes visible to it.
     */
    private volatile int inputSequence;
    private final AtomicBoolean shutdownStarted = new AtomicBoolean();
    public int lastMouseClickButton;
    public int lastMouseClickX;
    public int lastMouseClickY;
    public long lastMouseClickTime;
    public int mouseClickButton;
    public int mouseClickX;
    public int mouseClickY;
    public long mouseClickTime;
    public int keyQueueReadPos;
    /**
     * Volatile so a key written into {@link #keyQueue} is visible to the game loop before the
     * position that says it is there.
     */
    public volatile int keyQueueWritePos;

    /**
     * Creates the window and starts the game loop. The game always renders at {@code width} by
     * {@code height}; the window can be resized and the image is scaled to fit (see {@link #present}).
     * The window opens at that size times the {@code client.scale} system property (default 1).
     */
    public void init(int width, int height) {
        screenWidth = width;
        screenHeight = height;
        frameImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        frameGraphics = frameImage.createGraphics();
        int scale = Math.clamp(Integer.getInteger("client.scale", 1), 1, 8);

        // Swing components must be created and shown on the event dispatch thread.
        try {
            SwingUtilities.invokeAndWait(() -> {
                setSize(width * scale, height * scale);
                setPreferredSize(getSize());
                setFocusTraversalKeysEnabled(false);
                frame = new GameFrame(this);
                frame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosing(WindowEvent e) {
                        destroy();
                    }
                });
                createBufferStrategy(2);
                bufferStrategy = getBufferStrategy();
                requestFocus();
            });
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while creating the game window", e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Could not create the game window", e.getCause());
        }

        startThread(this, "game-loop", 1);
    }

    @Override
    public void run() {
        try {
            this.addMouseListener(this);
            this.addMouseMotionListener(this);
            this.addKeyListener(this);
            this.addFocusListener(this);

            drawProgress(0, "Loading...");
            load();

            int opos = 0;
            int fpos = 0;
            int ratio = 256;
            int delta = 1;
            int count = 0;
            int intex = 0; // interrupt exceptions

            for (int k1 = 0; k1 < 10; k1++) {
                otim[k1] = System.currentTimeMillis();
            }

            while (state >= 0) {
                if (state > 0) {
                    state--;
                    if (state == 0) {
                        shutdown();
                        return;
                    }
                }

                int lastRatio = ratio;
                int lastDelta = delta;

                ratio = 300;
                delta = 1;

                long ntime = System.currentTimeMillis();

                if (otim[opos] == 0L) {
                    ratio = lastRatio;
                    delta = lastDelta;
                } else if (ntime > otim[opos]) {
                    ratio = (int) ((2560L * deltime) / (ntime - otim[opos]));
                }

                if (ratio < 25) {
                    ratio = 25;
                }

                if (ratio > 256) {
                    ratio = 256;
                    delta = (int) ((long) deltime - ((ntime - otim[opos]) / 10L));
                }

                if (delta > deltime) {
                    delta = deltime;
                }

                otim[opos] = ntime;
                opos = (opos + 1) % 10;

                if (delta > 1) {
                    for (int k2 = 0; k2 < 10; k2++) {
                        if (otim[k2] != 0L) {
                            otim[k2] += delta;
                        }
                    }
                }

                if (delta < mindel) {
                    delta = mindel;
                }

                try {
                    Thread.sleep(delta);
                } catch (InterruptedException e) {
                    intex++;
                }

                long time = System.nanoTime();

                for (; count < 256; count += ratio) {
                    readInputSequence();
                    synchronized (inputLock) {
                        mouseClickButton = lastMouseClickButton;
                        mouseClickX = lastMouseClickX;
                        mouseClickY = lastMouseClickY;
                        mouseClickTime = lastMouseClickTime;
                        lastMouseClickButton = 0;
                    }
                    update();
                    keyQueueReadPos = keyQueueWritePos;
                }

                count &= 0xff;

                if (deltime > 0) {
                    fps = (1000 * ratio) / (deltime * 256);
                }

                draw();
                present();

                frameTime[fpos] = (double) (System.nanoTime() - time) / 1_000_000.0;
                fpos = (fpos + 1) % frameTime.length;

                if (debug) {
                    System.out.println("ntime:" + ntime);
                    for (int i = 0; i < 10; i++) {
                        int o = ((opos - i - 1) + 20) % 10;
                        System.out.println("otim" + o + ":" + otim[o]);
                    }
                    System.out.println("fps:" + fps + " ratio:" + ratio + " count:" + count);
                    System.out.println("del:" + delta + " deltime:" + deltime + " mindel:" + mindel);
                    System.out.println("intex:" + intex + " opos:" + opos);
                    debug = false;
                    intex = 0;
                }
            }
        } catch (Exception e) {
            state = -1;
            Log.error("Game loop crashed; shutting down", e);
        }

        if (state == -1) {
            shutdown();
        }
    }

    /**
     * Unloads the game and, for the standalone window, exits. Runs once, whichever thread gets
     * here first (the game loop, or the watchdog started by {@link #destroy}).
     */
    public void shutdown() {
        if (!shutdownStarted.compareAndSet(false, true)) {
            return;
        }
        state = -2;
        unload();

        if (frame != null) {
            SwingUtilities.invokeLater(frame::dispose);
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException ignored) {
            }
            System.exit(0);
        }
    }

    public void setFramerate(int fps) {
        deltime = 1000 / fps;
    }

    /**
     * Asks the game loop to shut down, without blocking the caller (usually the event dispatch
     * thread, from the window's close button). If the loop has not started shutting down within
     * five seconds, for example because it is stuck in a network call, shut down anyway.
     */
    public void destroy() {
        state = -1;

        Thread.ofPlatform().name("shutdown-watchdog").daemon().start(() -> {
            try {
                Thread.sleep(5000L);
            } catch (InterruptedException e) {
                return;
            }
            if (state == -1) {
                shutdown();
            }
        });
    }

    @Override
    public void update(Graphics g) {
        paint(g);
    }

    /**
     * Called by AWT when the window needs repainting, such as after being uncovered. The last
     * frame is still in {@link #frameImage}, so it is shown again straight away.
     */
    @Override
    public void paint(Graphics g) {
        refresh = true;
        refresh();
        synchronized (frameLock) {
            frameDirty = true;
        }
        present();
    }

    /**
     * Copies a drawn region into the frame. It appears on screen at the next {@link #present}.
     */
    public void blit(DrawArea area, int x, int y) {
        synchronized (frameLock) {
            area.draw(frameGraphics, x, y);
            frameDirty = true;
        }
    }

    /**
     * Draws directly into the frame with Java2D, for screens not made of {@link DrawArea}s.
     */
    public void drawToFrame(Consumer<Graphics2D> painter) {
        synchronized (frameLock) {
            painter.accept(frameGraphics);
            frameDirty = true;
        }
    }

    /**
     * Shows the frame on screen if anything was drawn since it was last shown. Safe to call from
     * any thread; does nothing before the window exists or after it is gone.
     */
    public void present() {
        synchronized (frameLock) {
            BufferStrategy strategy = bufferStrategy;
            if (!frameDirty || (strategy == null)) {
                return;
            }
            int canvasWidth = getWidth();
            int canvasHeight = getHeight();
            ScreenFit fit = ScreenFit.of(screenWidth, screenHeight, canvasWidth, canvasHeight);
            try {
                do {
                    do {
                        Graphics2D g = (Graphics2D) strategy.getDrawGraphics();
                        try {
                            drawBars(g, fit, canvasWidth, canvasHeight);
                            // Whole-number zoom keeps pixels crisp; anything else would make them uneven, so smooth it.
                            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, fit.isWholeScale()
                                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                                : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                            boolean scaled = (fit.width() != screenWidth) || (fit.height() != screenHeight);
                            Image source = scaled ? acceleratedFrame() : frameImage;
                            g.drawImage(source, fit.x(), fit.y(), fit.width(), fit.height(), null);
                        } finally {
                            g.dispose();
                        }
                    } while (strategy.contentsRestored());
                    strategy.show();
                } while (strategy.contentsLost());
                frameDirty = false;
            } catch (IllegalStateException e) {
                // The window is being torn down; there is nothing left to show the frame on.
                return;
            }
        }
        // Flush the window system's queue so frames are not batched up (noticeable on Linux/X11).
        Toolkit.getDefaultToolkit().sync();
    }

    /**
     * Copies the frame into {@link #scaledSource}, recreating it if the display changed, and
     * returns it; falls back to the frame itself if video memory keeps being lost.
     */
    private Image acceleratedFrame() {
        GraphicsConfiguration config = getGraphicsConfiguration();
        if (config == null) {
            return frameImage;
        }
        for (int attempt = 0; attempt < 3; attempt++) {
            if ((scaledSource == null) || (scaledSource.validate(config) == VolatileImage.IMAGE_INCOMPATIBLE)) {
                if (scaledSource != null) {
                    scaledSource.flush();
                }
                scaledSource = config.createCompatibleVolatileImage(screenWidth, screenHeight);
            }
            Graphics2D g = scaledSource.createGraphics();
            try {
                g.drawImage(frameImage, 0, 0, null);
            } finally {
                g.dispose();
            }
            if (!scaledSource.contentsLost()) {
                return scaledSource;
            }
        }
        return frameImage;
    }

    /**
     * Fills the space around the scaled image. The back buffer's old contents are undefined, so
     * this is redrawn on every present.
     */
    private static void drawBars(Graphics2D g, ScreenFit fit, int canvasWidth, int canvasHeight) {
        g.setColor(Color.BLACK);
        if (fit.x() > 0) {
            g.fillRect(0, 0, fit.x(), canvasHeight);
            g.fillRect(fit.x() + fit.width(), 0, canvasWidth - fit.x() - fit.width(), canvasHeight);
        }
        if (fit.y() > 0) {
            g.fillRect(0, 0, canvasWidth, fit.y());
            g.fillRect(0, fit.y() + fit.height(), canvasWidth, canvasHeight - fit.y() - fit.height());
        }
    }

    /**
     * Where the game image currently sits in the window; used to turn mouse positions into game
     * coordinates.
     */
    private ScreenFit screenFit() {
        return ScreenFit.of(screenWidth, screenHeight, getWidth(), getHeight());
    }

    @Override
    public void mousePressed(MouseEvent e) {
        idleCycles = 0;

        ScreenFit fit = screenFit();
        if (!fit.contains(e.getX(), e.getY())) {
            return; // a click on the bars around the game
        }

        int x = fit.toSourceX(e.getX());
        int y = fit.toSourceY(e.getY());

        int button = SwingUtilities.isRightMouseButton(e) ? 2 : 1;

        synchronized (inputLock) {
            lastMouseClickX = x;
            lastMouseClickY = y;
            lastMouseClickTime = System.currentTimeMillis();
            lastMouseClickButton = button;
        }
        mouseButton = button;
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        idleCycles = 0;
        mouseButton = 0;
    }

    @Override
    public void mouseClicked(MouseEvent e) {
    }

    @Override
    public void mouseEntered(MouseEvent e) {
    }

    @Override
    public void mouseExited(MouseEvent e) {
        idleCycles = 0;
        mouseX = -1;
        mouseY = -1;
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        // Not clamped: a drag past the edge of the game keeps reporting where the mouse is.
        ScreenFit fit = screenFit();
        int x = fit.toSourceX(e.getX());
        int y = fit.toSourceY(e.getY());
        idleCycles = 0;
        mouseX = x;
        mouseY = y;
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        idleCycles = 0;

        ScreenFit fit = screenFit();
        if (!fit.contains(e.getX(), e.getY())) {
            // Over the bars counts as off the game, the same as leaving the window.
            mouseX = -1;
            mouseY = -1;
            return;
        }

        mouseX = fit.toSourceX(e.getX());
        mouseY = fit.toSourceY(e.getY());
    }

    @Override
    public void keyPressed(KeyEvent e) {
        idleCycles = 0;
        int code = e.getKeyCode();
        int value = switch (code) {
            case KeyEvent.VK_HOME -> 1000;
            case KeyEvent.VK_END -> 1001;
            case KeyEvent.VK_PAGE_UP -> 1002;
            case KeyEvent.VK_PAGE_DOWN -> 1003;
            default -> ((code >= KeyEvent.VK_F1) && (code <= KeyEvent.VK_F12))
                ? (1008 + code) - KeyEvent.VK_F1
                : toActionKey(code, e.getKeyChar());
        };

        if ((value > 0) && (value < 128)) {
            actionKey[value] = 1;
        }

        if (value > 4) {
            int pos = keyQueueWritePos;
            keyQueue[pos] = value;
            keyQueueWritePos = (pos + 1) & 0x7f;
        }

        inputSequence++;
    }

    @Override
    public void keyReleased(KeyEvent e) {
        idleCycles = 0;

        int action = toActionKey(e.getKeyCode(), e.getKeyChar());

        if ((action > 0) && (action < 128)) {
            actionKey[action] = 0;
        }

        inputSequence++;
    }

    /**
     * The key value Esc produces (its ASCII code). Text inputs ignore it; the game uses it as a
     * hotkey.
     */
    public static final int KEY_ESCAPE = 27;

    /**
     * Maps a key to the client's key value: arrows are 1-4, control 5, backspace/delete 8, tab 9,
     * enter 10 and escape {@link #KEY_ESCAPE}. Any other key is its character, or 0 for control
     * characters (below 30).
     */
    private static int toActionKey(int code, char keyChar) {
        return switch (code) {
            case KeyEvent.VK_LEFT -> 1;
            case KeyEvent.VK_RIGHT -> 2;
            case KeyEvent.VK_UP -> 3;
            case KeyEvent.VK_DOWN -> 4;
            case KeyEvent.VK_CONTROL -> 5;
            case KeyEvent.VK_BACK_SPACE, KeyEvent.VK_DELETE -> 8;
            case KeyEvent.VK_TAB -> 9;
            case KeyEvent.VK_ENTER -> 10;
            case KeyEvent.VK_ESCAPE -> KEY_ESCAPE;
            default -> (keyChar < 30) ? 0 : keyChar;
        };
    }

    @Override
    public void keyTyped(KeyEvent e) {
    }

    /**
     * A volatile read that makes input written on the event dispatch thread (before its last
     * write of {@link #inputSequence}) visible to the game loop.
     */
    @SuppressWarnings("unused")
    private void readInputSequence() {
        int ignored = inputSequence;
    }

    public int pollKey() {
        int key = -1;
        if (keyQueueWritePos != keyQueueReadPos) {
            key = keyQueue[keyQueueReadPos];
            keyQueueReadPos = (keyQueueReadPos + 1) & 0x7f;
        }
        return key;
    }

    @Override
    public void focusGained(FocusEvent e) {
        focused = true;
        refresh = true;
        refresh();
    }

    @Override
    public void focusLost(FocusEvent e) {
        focused = false;
        for (int i = 0; i < 128; i++) {
            actionKey[i] = 0;
        }
        inputSequence++;
    }

    /**
     * Called when the {@link GameShell} thread starts.
     *
     * @see #run()
     */
    public abstract void load() throws IOException;

    /**
     * @see #run()
     */
    public abstract void update() throws IOException;

    /**
     * @see #run()
     */
    public abstract void unload();

    /**
     * @see #run()
     */
    public abstract void draw() throws IOException;

    /**
     * Refresh is invoked whenever the shell is expected to potentially lost its display image.
     *
     * @see #update(Graphics)
     * @see #paint(Graphics)
     * @see #focusGained(FocusEvent)
     */
    public abstract void refresh();

    /**
     * Starts a named platform thread. Priority is clamped to the range {@link Thread} accepts.
     */
    public void startThread(Runnable runnable, String name, int priority) {
        Thread.ofPlatform()
            .name(name)
            .priority(Math.clamp(priority, Thread.MIN_PRIORITY, Thread.MAX_PRIORITY))
            .start(runnable);
    }

    public void drawProgress(int percent, String message) throws IOException {
        drawToFrame(g -> {
            java.awt.Font helvetica = new java.awt.Font("Helvetica", java.awt.Font.BOLD, 13);
            FontMetrics metrics = g.getFontMetrics(helvetica);

            if (refresh) {
                g.setColor(Color.black);
                g.fillRect(0, 0, screenWidth, screenHeight);
                refresh = false;
            }

            int y = (screenHeight / 2) - 18;

            g.setColor(new Color(140, 17, 17));
            g.drawRect((screenWidth / 2) - 152, y, 304, 34);
            g.fillRect((screenWidth / 2) - 150, y + 2, percent * 3, 30);

            g.setColor(Color.black);
            g.fillRect(((screenWidth / 2) - 150) + (percent * 3), y + 2, 300 - (percent * 3), 30);

            g.setFont(helvetica);
            g.setColor(Color.white);
            g.drawString(message, (screenWidth - metrics.stringWidth(message)) / 2, y + 22);
        });
        present();
    }

}
