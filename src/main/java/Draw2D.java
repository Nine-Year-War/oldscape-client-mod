import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Drawing into an {@code int[]} of pixels: lines, rectangles, gradients and soft-edged shapes.
 *
 * <p>Colours are {@code 0xRRGGBB}. Alpha runs from 0 (invisible) to 256 (solid). Everything is cut
 * off at the current bounds.
 *
 * <p>The top byte of a pixel says how much of whatever is behind this buffer shows through it: 0 is
 * a finished pixel, 255 an untouched one. The software renderer clears its buffers to 0, so there it
 * is always 0 and never matters. The OpenGL renderer draws the 3D scene separately and puts these
 * buffers over it, so it clears the viewport with {@link #clearTransparent()} instead. Solid drawing
 * replaces the whole pixel; anything that blends must go through {@link #blend}, or keep the top byte
 * right itself.
 */
public class Draw2D {

    /**
     * An untouched pixel of a buffer that lies over the 3D scene.
     */
    public static final int TRANSPARENT = 0xff000000;

    private static final ArrayDeque<int[]> boundsStack = new ArrayDeque<>();

    public static int[] pixels;
    public static int width;
    public static int height;
    public static int top;
    public static int bottom;
    public static int left;
    public static int right;
    public static int boundX;
    public static int centerX;
    public static int centerY;

    public static void bind(int[] pixels, int width, int height) {
        Draw2D.pixels = pixels;
        Draw2D.width = width;
        Draw2D.height = height;
        setBounds(0, 0, width, height);
    }

    /**
     * Narrows the bounds to the part of this rectangle that is inside the current ones, until
     * {@link #popBounds()}. {@link #setBounds} replaces the bounds, so an inner panel can draw
     * outside the panel that holds it; this cannot.
     */
    public static void pushBounds(int left, int top, int right, int bottom) {
        boundsStack.push(new int[]{Draw2D.left, Draw2D.top, Draw2D.right, Draw2D.bottom, centerX, centerY});
        left = Math.max(left, Draw2D.left);
        top = Math.max(top, Draw2D.top);
        setBounds(left, top, Math.max(left, Math.min(right, Draw2D.right)), Math.max(top, Math.min(bottom, Draw2D.bottom)));
    }

    /**
     * Restores the bounds from before the last {@link #pushBounds}.
     */
    public static void popBounds() {
        int[] saved = boundsStack.pop();
        left = saved[0];
        top = saved[1];
        right = saved[2];
        bottom = saved[3];
        boundX = right - 1;
        centerX = saved[4];
        centerY = saved[5];
    }

    public static void resetBounds() {
        setBounds(0, 0, width, height);
    }

    public static void setBounds(int left, int top, int right, int bottom) {
        if (left < 0) {
            left = 0;
        }
        if (top < 0) {
            top = 0;
        }
        if (right > width) {
            right = width;
        }
        if (bottom > height) {
            bottom = height;
        }
        Draw2D.left = left;
        Draw2D.top = top;
        Draw2D.right = right;
        Draw2D.bottom = bottom;
        boundX = Draw2D.right - 1;
        centerX = Draw2D.right / 2;
        centerY = Draw2D.bottom / 2;
    }

    public static void clear() {
        Arrays.fill(pixels, 0);
    }

    /**
     * Clears to "nothing drawn here", for a buffer that is put over the 3D scene.
     */
    public static void clearTransparent() {
        Arrays.fill(pixels, TRANSPARENT);
    }

    /**
     * What {@code dst} becomes when {@code rgb} is drawn over it.
     *
     * @param dst   the pixel already there, see-through amount included.
     * @param rgb   the colour; its top byte is ignored.
     * @param alpha 0 to 256.
     */
    public static int blend(int dst, int rgb, int alpha) {
        int invAlpha = 256 - alpha;
        int redBlue = (((rgb & 0xff00ff) * alpha) + ((dst & 0xff00ff) * invAlpha)) >>> 8;
        int green = (((rgb & 0xff00) * alpha) + ((dst & 0xff00) * invAlpha)) >>> 8;
        int through = ((dst >>> 24) * invAlpha) >> 8;
        return (through << 24) | (redBlue & 0xff00ff) | (green & 0xff00);
    }

    /**
     * What {@code dst} becomes when light of colour {@code rgb} is added to it.
     */
    public static int add(int dst, int rgb, int alpha) {
        int red = Math.min(255, ((dst >> 16) & 0xff) + ((((rgb >> 16) & 0xff) * alpha) >> 8));
        int green = Math.min(255, ((dst >> 8) & 0xff) + ((((rgb >> 8) & 0xff) * alpha) >> 8));
        int blue = Math.min(255, (dst & 0xff) + (((rgb & 0xff) * alpha) >> 8));
        return (dst & 0xff000000) | (red << 16) | (green << 8) | blue;
    }

    /**
     * The colour {@code fraction} / 65536 of the way from {@code rgb0} to {@code rgb1}.
     */
    public static int mix(int rgb0, int rgb1, int fraction) {
        return (mixChannel((rgb0 >> 16) & 0xff, (rgb1 >> 16) & 0xff, fraction) << 16)
            | (mixChannel((rgb0 >> 8) & 0xff, (rgb1 >> 8) & 0xff, fraction) << 8)
            | mixChannel(rgb0 & 0xff, rgb1 & 0xff, fraction);
    }

    private static int mixChannel(int from, int to, int fraction) {
        return from + ((((to - from) * fraction) + 0x8000) >> 16);
    }

    /**
     * How far step {@code i} of {@code count} is along a gradient, so that the first is 0 and the
     * last is 65536.
     */
    private static int fraction(int i, int count) {
        return (count <= 1) ? 0 : (int) (((long) i << 16) / (count - 1));
    }

    /**
     * Bresenham's line algorithm.
     *
     * @param x1  the first x coordinate.
     * @param y1  the first y coordinate.
     * @param x2  the second x coordinate.
     * @param y2  the second y coordinate.
     * @param rgb the color.
     */
    public static void drawLine(int x1, int y1, int x2, int y2, int rgb) {
        int dx = Math.abs(x2 - x1);
        int dy = Math.abs(y2 - y1);

        int sx = (x1 < x2) ? 1 : -1;
        int sy = (y1 < y2) ? 1 : -1;

        int err = dx - dy;

        while (true) {
            if ((x1 >= left) && (x1 < right) && (y1 >= top) && (y1 < bottom)) {
                pixels[x1 + (y1 * width)] = rgb;
            }

            if ((x1 == x2) && (y1 == y2)) {
                break;
            }

            int e2 = 2 * err;

            if (e2 > -dy) {
                err = err - dy;
                x1 = x1 + sx;
            }

            if (e2 < dx) {
                err = err + dx;
                y1 = y1 + sy;
            }
        }

    }

    public static void fillRect(int x, int y, int width, int height, int rgb, int alpha) {
        if (x < left) {
            width -= left - x;
            x = left;
        }

        if (y < top) {
            height -= top - y;
            y = top;
        }

        if ((x + width) > right) {
            width = right - x;
        }

        if ((y + height) > bottom) {
            height = bottom - y;
        }

        int step = Draw2D.width - width;
        int offset = x + (y * Draw2D.width);

        for (int i = 0; i < height; i++) {
            for (int j = -width; j < 0; j++) {
                pixels[offset] = blend(pixels[offset], rgb, alpha);
                offset++;
            }
            offset += step;
        }
    }

    public static void fillRect(int x, int y, int width, int height, int rgb) {
        if (x < left) {
            width -= left - x;
            x = left;
        }

        if (y < top) {
            height -= top - y;
            y = top;
        }

        if ((x + width) > right) {
            width = right - x;
        }

        if ((y + height) > bottom) {
            height = bottom - y;
        }

        int step = Draw2D.width - width;
        int offset = x + (y * Draw2D.width);

        for (int i = -height; i < 0; i++) {
            for (int j = -width; j < 0; j++) {
                pixels[offset++] = rgb;
            }
            offset += step;
        }
    }

    public static void drawRect(int x, int y, int width, int height, int rgb) {
        drawLineX(x, y, width, rgb);
        drawLineX(x, (y + height) - 1, width, rgb);
        drawLineY(x, y, height, rgb);
        drawLineY((x + width) - 1, y, height, rgb);
    }

    public static void drawRect(int x, int y, int width, int height, int rgb, int alpha) {
        drawLineX(x, y, width, rgb, alpha);
        drawLineX(x, (y + height) - 1, width, rgb, alpha);
        if (height >= 3) {
            drawLineY(x, y + 1, height - 2, rgb, alpha);
            drawLineY((x + width) - 1, y + 1, height - 2, rgb, alpha);
        }
    }

    public static void drawLineX(int x, int y, int length, int rgb) {
        if ((y < top) || (y >= bottom)) {
            return;
        }

        if (x < left) {
            length -= left - x;
            x = left;
        }

        if ((x + length) > right) {
            length = right - x;
        }

        int offset = x + (y * width);

        for (int i = 0; i < length; i++) {
            pixels[offset + i] = rgb;
        }
    }

    public static void drawLineX(int x, int y, int length, int rgb, int alpha) {
        if ((y < top) || (y >= bottom)) {
            return;
        }

        if (x < left) {
            length -= left - x;
            x = left;
        }

        if ((x + length) > right) {
            length = right - x;
        }

        int offset = x + (y * width);

        for (int i = 0; i < length; i++) {
            pixels[offset] = blend(pixels[offset], rgb, alpha);
            offset++;
        }
    }

    public static void drawLineY(int x, int y, int length, int rgb) {
        if ((x < left) || (x >= right)) {
            return;
        }

        if (y < top) {
            length -= top - y;
            y = top;
        }

        if ((y + length) > bottom) {
            length = bottom - y;
        }

        int offset = x + (y * width);

        for (int i = 0; i < length; i++) {
            pixels[offset + (i * width)] = rgb;
        }
    }

    public static void drawLineY(int x, int y, int length, int rgb, int alpha) {
        if ((x < left) || (x >= right)) {
            return;
        }

        if (y < top) {
            length -= top - y;
            y = top;
        }

        if ((y + length) > bottom) {
            length = bottom - y;
        }

        int offset = x + (y * width);

        for (int i = 0; i < length; i++) {
            pixels[offset] = blend(pixels[offset], rgb, alpha);
            offset += width;
        }
    }

    // ---- gradients -------------------------------------------------------------------------

    /**
     * Fills a rectangle that fades from {@code rgb0} on its top row to {@code rgb1} on its bottom
     * row. Cutting part of it off at the bounds does not change the colours of the rest.
     */
    public static void fillGradientY(int x, int y, int width, int height, int rgb0, int rgb1) {
        fillGradientY(x, y, width, height, rgb0, 256, rgb1, 256);
    }

    /**
     * {@link #fillGradientY(int, int, int, int, int, int)} with the alpha fading as well.
     */
    public static void fillGradientY(int x, int y, int width, int height, int rgb0, int alpha0, int rgb1, int alpha1) {
        for (int row = Math.max(0, top - y); row < Math.min(height, bottom - y); row++) {
            int fraction = fraction(row, height);
            drawLineX(x, y + row, width, mix(rgb0, rgb1, fraction), mixChannel(alpha0, alpha1, fraction));
        }
    }

    /**
     * Fills a rectangle that fades from {@code rgb0} on its left column to {@code rgb1} on its right
     * column.
     */
    public static void fillGradientX(int x, int y, int width, int height, int rgb0, int rgb1) {
        fillGradientX(x, y, width, height, rgb0, 256, rgb1, 256);
    }

    /**
     * {@link #fillGradientX(int, int, int, int, int, int)} with the alpha fading as well.
     */
    public static void fillGradientX(int x, int y, int width, int height, int rgb0, int alpha0, int rgb1, int alpha1) {
        for (int column = Math.max(0, left - x); column < Math.min(width, right - x); column++) {
            int fraction = fraction(column, width);
            drawLineY(x + column, y, height, mix(rgb0, rgb1, fraction), mixChannel(alpha0, alpha1, fraction));
        }
    }

    /**
     * Fills a rectangle with a colour at each corner, blended in between.
     */
    public static void fillGradientCorners(int x, int y, int width, int height, int topLeft, int topRight, int bottomLeft, int bottomRight, int alpha) {
        for (int row = Math.max(0, top - y); row < Math.min(height, bottom - y); row++) {
            int down = fraction(row, height);
            int rowLeft = mix(topLeft, bottomLeft, down);
            int rowRight = mix(topRight, bottomRight, down);
            for (int column = Math.max(0, left - x); column < Math.min(width, right - x); column++) {
                int offset = x + column + ((y + row) * Draw2D.width);
                pixels[offset] = blend(pixels[offset], mix(rowLeft, rowRight, fraction(column, width)), alpha);
            }
        }
    }

    /**
     * Fills a circle that fades from {@code rgb0} at its centre to {@code rgb1} at its edge. The
     * centre is the middle of pixel (x, y), and the circle is {@code 2 * radius + 1} pixels across.
     */
    public static void fillGradientRadial(int x, int y, int radius, int rgb0, int alpha0, int rgb1, int alpha1) {
        for (int py = Math.max(top, y - radius); py < Math.min(bottom, y + radius + 1); py++) {
            for (int px = Math.max(left, x - radius); px < Math.min(right, x + radius + 1); px++) {
                double distance = Math.sqrt(((px - x) * (px - x)) + ((py - y) * (py - y)));
                int coverage = coverage((radius + 1.0) - distance);
                if (coverage == 0) {
                    continue;
                }
                int fraction = (radius == 0) ? 0 : (int) (Math.min(1.0, distance / radius) * 65536.0);
                int offset = px + (py * width);
                pixels[offset] = blend(pixels[offset], mix(rgb0, rgb1, fraction), (mixChannel(alpha0, alpha1, fraction) * coverage) >> 8);
            }
        }
    }

    // ---- light -----------------------------------------------------------------------------

    /**
     * Brightens a rectangle by {@code rgb}, as light would, instead of painting over it.
     */
    public static void addRect(int x, int y, int width, int height, int rgb, int alpha) {
        for (int py = Math.max(top, y); py < Math.min(bottom, y + height); py++) {
            for (int px = Math.max(left, x); px < Math.min(right, x + width); px++) {
                int offset = px + (py * Draw2D.width);
                pixels[offset] = add(pixels[offset], rgb, alpha);
            }
        }
    }

    /**
     * Adds a round glow that is brightest at its centre and gone at {@code radius}.
     */
    public static void addGlow(int x, int y, int radius, int rgb, int alpha) {
        for (int py = Math.max(top, y - radius); py < Math.min(bottom, y + radius + 1); py++) {
            for (int px = Math.max(left, x - radius); px < Math.min(right, x + radius + 1); px++) {
                double falloff = 1.0 - (Math.sqrt(((px - x) * (px - x)) + ((py - y) * (py - y))) / Math.max(1, radius));
                if (falloff > 0.0) {
                    int offset = px + (py * width);
                    pixels[offset] = add(pixels[offset], rgb, (int) (alpha * falloff * falloff));
                }
            }
        }
    }

    // ---- soft-edged shapes -----------------------------------------------------------------

    /**
     * A filled rectangle with rounded corners and smooth edges.
     */
    public static void fillRoundRect(int x, int y, int width, int height, int radius, int rgb, int alpha) {
        fillRoundRect(x, y, width, height, radius, rgb, rgb, alpha);
    }

    /**
     * A filled rounded rectangle that fades from {@code rgb0} at the top to {@code rgb1} at the
     * bottom.
     */
    public static void fillRoundRect(int x, int y, int width, int height, int radius, int rgb0, int rgb1, int alpha) {
        for (int py = Math.max(top, y); py < Math.min(bottom, y + height); py++) {
            int rgb = mix(rgb0, rgb1, fraction(py - y, height));
            for (int px = Math.max(left, x); px < Math.min(right, x + width); px++) {
                int offset = px + (py * Draw2D.width);
                int coverage = coverage(0.5 - roundRectDistance(px, py, x, y, width, height, radius));
                pixels[offset] = blend(pixels[offset], rgb, (alpha * coverage) >> 8);
            }
        }
    }

    /**
     * The one pixel wide outline of a rounded rectangle.
     */
    public static void drawRoundRect(int x, int y, int width, int height, int radius, int rgb, int alpha) {
        for (int py = Math.max(top, y); py < Math.min(bottom, y + height); py++) {
            for (int px = Math.max(left, x); px < Math.min(right, x + width); px++) {
                double distance = roundRectDistance(px, py, x, y, width, height, radius);
                int coverage = coverage(0.5 - distance) - coverage(-0.5 - distance);
                if (coverage > 0) {
                    int offset = px + (py * Draw2D.width);
                    pixels[offset] = blend(pixels[offset], rgb, (alpha * coverage) >> 8);
                }
            }
        }
    }

    /**
     * A filled circle, placed as in {@link #fillGradientRadial}.
     */
    public static void fillCircle(int x, int y, int radius, int rgb, int alpha) {
        fillGradientRadial(x, y, radius, rgb, alpha, rgb, alpha);
    }

    /**
     * The one pixel wide outline of the circle {@link #fillCircle} fills.
     */
    public static void drawCircle(int x, int y, int radius, int rgb, int alpha) {
        for (int py = Math.max(top, y - radius); py < Math.min(bottom, y + radius + 1); py++) {
            for (int px = Math.max(left, x - radius); px < Math.min(right, x + radius + 1); px++) {
                double distance = Math.sqrt(((px - x) * (px - x)) + ((py - y) * (py - y)));
                int coverage = coverage((radius + 1.0) - distance) - coverage(radius - distance);
                if (coverage > 0) {
                    int offset = px + (py * width);
                    pixels[offset] = blend(pixels[offset], rgb, (alpha * coverage) >> 8);
                }
            }
        }
    }

    /**
     * A soft shadow around a rounded rectangle: {@code alpha} at its edge, gone {@code size} pixels
     * out. The inside of the rectangle is left alone; draw it afterwards.
     */
    public static void drawShadow(int x, int y, int width, int height, int radius, int size, int rgb, int alpha) {
        for (int py = Math.max(top, y - size); py < Math.min(bottom, y + height + size); py++) {
            for (int px = Math.max(left, x - size); px < Math.min(right, x + width + size); px++) {
                double distance = roundRectDistance(px, py, x, y, width, height, radius);
                if ((distance > -0.5) && (distance < size)) {
                    double falloff = 1.0 - (Math.max(distance, 0.0) / size);
                    int offset = px + (py * Draw2D.width);
                    pixels[offset] = blend(pixels[offset], rgb, (int) (alpha * falloff * falloff));
                }
            }
        }
    }

    /**
     * A line with smooth edges (Xiaolin Wu's algorithm, both ends included).
     */
    public static void drawLineSmooth(int x1, int y1, int x2, int y2, int rgb, int alpha) {
        boolean steep = Math.abs(y2 - y1) > Math.abs(x2 - x1);
        int length = steep ? Math.abs(y2 - y1) : Math.abs(x2 - x1);
        int direction = (steep ? (y2 < y1) : (x2 < x1)) ? -1 : 1;

        for (int i = 0; i <= length; i++) {
            int along = (steep ? y1 : x1) + (i * direction);
            int across = steep ? x1 : y1;
            int fraction = 0;
            if (length > 0) {
                int shift = (((steep ? (x2 - x1) : (y2 - y1)) * i) << 8) / length; // in 1/256 pixels
                across += shift >> 8;
                fraction = shift & 0xff;
            }
            blendPixel(steep ? across : along, steep ? along : across, rgb, (alpha * (256 - fraction)) >> 8);
            blendPixel(steep ? (across + 1) : along, steep ? along : (across + 1), rgb, (alpha * fraction) >> 8);
        }
    }

    private static void blendPixel(int x, int y, int rgb, int alpha) {
        if ((x >= left) && (x < right) && (y >= top) && (y < bottom)) {
            int offset = x + (y * width);
            pixels[offset] = blend(pixels[offset], rgb, alpha);
        }
    }

    /**
     * Turns the share of a pixel that a shape covers (0.5 when the edge runs through its middle)
     * into an alpha.
     */
    private static int coverage(double share) {
        return (share >= 1.0) ? 256 : ((share <= 0.0) ? 0 : (int) (share * 256.0));
    }

    /**
     * How far the middle of pixel (px, py) is outside a rounded rectangle; negative inside it.
     */
    private static double roundRectDistance(int px, int py, int x, int y, int width, int height, int radius) {
        double r = Math.min(radius, Math.min(width, height) / 2.0);
        double dx = Math.abs((px + 0.5) - (x + (width / 2.0))) - ((width / 2.0) - r);
        double dy = Math.abs((py + 0.5) - (y + (height / 2.0))) - ((height / 2.0) - r);
        double outside = Math.sqrt((Math.max(dx, 0.0) * Math.max(dx, 0.0)) + (Math.max(dy, 0.0) * Math.max(dy, 0.0)));
        return (outside + Math.min(Math.max(dx, dy), 0.0)) - r;
    }

    public Draw2D() {
    }

}
