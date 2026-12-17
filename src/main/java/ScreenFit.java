/**
 * Where the fixed-size game image goes inside a window of any size: as large as fits with its
 * aspect ratio kept, centred, with bars around it. Also maps window coordinates back to game
 * coordinates for mouse input.
 *
 * @param x            left edge of the image in the window.
 * @param y            top edge of the image in the window.
 * @param width        drawn width of the image.
 * @param height       drawn height of the image.
 * @param sourceWidth  the game's width, such as 765.
 * @param sourceHeight the game's height, such as 503.
 */
public record ScreenFit(int x, int y, int width, int height, int sourceWidth, int sourceHeight) {

    public static ScreenFit of(int sourceWidth, int sourceHeight, int targetWidth, int targetHeight) {
        if ((targetWidth <= 0) || (targetHeight <= 0)) {
            return new ScreenFit(0, 0, sourceWidth, sourceHeight, sourceWidth, sourceHeight);
        }

        long widthBySourceHeight = (long) targetWidth * sourceHeight;
        long heightBySourceWidth = (long) targetHeight * sourceWidth;
        int width;
        int height;

        if (widthBySourceHeight > heightBySourceWidth) {
            // Window is wider than the game: full height, bars left and right.
            height = targetHeight;
            width = (int) (heightBySourceWidth / sourceHeight);
        } else {
            // Window is taller (or exactly the same shape): full width, bars top and bottom.
            width = targetWidth;
            height = (int) (widthBySourceHeight / sourceWidth);
        }

        return new ScreenFit((targetWidth - width) / 2, (targetHeight - height) / 2, width, height, sourceWidth, sourceHeight);
    }

    /**
     * Whether the image is drawn at exactly 1x, 2x, 3x... its size, where nearest-neighbour
     * scaling keeps every pixel the same size.
     */
    public boolean isWholeScale() {
        return ((width % sourceWidth) == 0)
            && ((height % sourceHeight) == 0)
            && ((width / sourceWidth) == (height / sourceHeight));
    }

    public boolean contains(int windowX, int windowY) {
        return (windowX >= x) && (windowY >= y) && (windowX < (x + width)) && (windowY < (y + height));
    }

    /**
     * Converts a window x to the game x drawn there. Uses the centre of the window pixel, which is
     * how the scaler picks source pixels, so a click lands on exactly the pixel the player sees.
     * Not clamped: points outside the image give coordinates outside the game, as drags past the
     * edge of the window always have.
     */
    public int toSourceX(int windowX) {
        return toSource(windowX - x, sourceWidth, width);
    }

    public int toSourceY(int windowY) {
        return toSource(windowY - y, sourceHeight, height);
    }

    private static int toSource(int offset, int source, int drawn) {
        // floor((offset + 0.5) * source / drawn), in integers
        return (int) Math.floorDiv(((2L * offset) + 1) * source, 2L * drawn);
    }

}
