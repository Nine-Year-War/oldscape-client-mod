import java.util.Arrays;

/**
 * What HD mode shows on screen: the client's 2D picture, and behind it the game world.
 *
 * <p>The 2D picture is the same one the software renderer shows, drawn by the same code. Where the
 * game world is, {@link Draw2D} leaves its pixels see-through (see {@link Draw2D#TRANSPARENT}).
 *
 * <p>This class knows nothing about OpenGL. Several threads can use it. A renderer has to hold its lock
 * from {@link #takeChanges} until it has copied the {@link #pixels}.
 */
public class HdFrame {

    /**
     * Room for the parts of the picture that changed. When there are more, the last grows to hold them.
     */
    private static final int MAX_CHANGES = 16;

    public final int width;
    public final int height;
    /**
     * The 2D picture, one 0xTTRRGGBB per pixel, where TT is how much of the game world shows through.
     */
    public final int[] pixels;
    /**
     * The game world, or null when it is not on screen.
     */
    private HdScene scene;
    private int sceneX;
    private int sceneY;
    private int sceneWidth;
    private int sceneHeight;

    // The parts of the picture that changed since it was last uploaded, as left, top, right, bottom.
    private final int[] changes = new int[MAX_CHANGES * 4];
    private int changeCount;

    public HdFrame(int width, int height) {
        this.width = width;
        this.height = height;
        pixels = new int[width * height];
        change(0, 0, width, height);
    }

    /**
     * Copies a part of the picture in. Hides the game world where it covers it.
     */
    public synchronized void draw(int[] source, int sourceWidth, int sourceHeight, int x, int y) {
        copy(source, sourceWidth, sourceHeight, x, y, 0xffffff);
        if ((x < (sceneX + sceneWidth)) && (y < (sceneY + sceneHeight)) && ((x + sourceWidth) > sceneX) && ((y + sourceHeight) > sceneY)) {
            scene = null;
        }
    }

    /**
     * Copies a part of the picture in with the game world behind it, showing through wherever the
     * source is see-through.
     */
    public synchronized void drawOverScene(int[] source, int sourceWidth, int sourceHeight, int x, int y, HdScene scene) {
        copy(source, sourceWidth, sourceHeight, x, y, 0xffffffff);
        this.scene = scene;
        sceneX = x;
        sceneY = y;
        sceneWidth = sourceWidth;
        sceneHeight = sourceHeight;
    }

    private void copy(int[] source, int sourceWidth, int sourceHeight, int x, int y, int mask) {
        int left = Math.max(0, x);
        int top = Math.max(0, y);
        int right = Math.min(width, x + sourceWidth);
        int bottom = Math.min(height, y + sourceHeight);

        if ((left >= right) || (top >= bottom)) {
            return;
        }

        for (int row = top; row < bottom; row++) {
            int from = ((row - y) * sourceWidth) + (left - x);
            int to = row * width;
            for (int column = left; column < right; column++) {
                pixels[to + column] = source[from++] & mask;
            }
        }
        change(left, top, right, bottom);
    }

    /**
     * Notes that a part of {@link #pixels} changed. A part inside one already noted is not added again.
     */
    private void change(int left, int top, int right, int bottom) {
        for (int i = 0; i < (changeCount * 4); i += 4) {
            if ((left >= changes[i]) && (top >= changes[i + 1]) && (right <= changes[i + 2]) && (bottom <= changes[i + 3])) {
                return;
            }
        }
        int at = changeCount * 4;
        if (changeCount < MAX_CHANGES) {
            changeCount++;
            changes[at] = left;
            changes[at + 1] = top;
            changes[at + 2] = right;
            changes[at + 3] = bottom;
        } else {
            at -= 4;
            changes[at] = Math.min(changes[at], left);
            changes[at + 1] = Math.min(changes[at + 1], top);
            changes[at + 2] = Math.max(changes[at + 2], right);
            changes[at + 3] = Math.max(changes[at + 3], bottom);
        }
    }

    /**
     * The parts of the picture that changed since the last call, as left, top, right, bottom of each.
     */
    public synchronized int[] takeChanges() {
        int[] taken = Arrays.copyOf(changes, changeCount * 4);
        changeCount = 0;
        return taken;
    }

    /**
     * Marks the whole picture as changed, for a renderer that has not seen it yet.
     */
    public synchronized void changeAll() {
        changeCount = 0;
        change(0, 0, width, height);
    }

    public synchronized HdScene scene() {
        return scene;
    }

    public synchronized int sceneX() {
        return sceneX;
    }

    public synchronized int sceneY() {
        return sceneY;
    }

    public synchronized int sceneWidth() {
        return sceneWidth;
    }

    public synchronized int sceneHeight() {
        return sceneHeight;
    }

}
