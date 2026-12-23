import java.awt.Component;

/**
 * Shows {@link HdFrame}s in the game's window with the graphics card.
 *
 * <p>The rest of the client only knows this interface. The JOGL library behind it (see
 * {@link HdCanvas}) is not touched until HD mode is turned on, so the client also runs on a computer
 * where it does not work.
 */
public interface HdDisplay {

    /**
     * What to put in the window.
     */
    Component component();

    /**
     * Draws a frame and shows it, waiting for the display to be ready for it. Any thread may call this,
     * one at a time.
     *
     * @return false if there is nothing to show it on yet.
     * @throws RuntimeException if the graphics card cannot do it.
     */
    boolean present(HdFrame frame);

    /**
     * Frees everything held on the graphics card. Call before taking {@link #component} out of the
     * window, and not on the event dispatch thread.
     */
    void close();

}
