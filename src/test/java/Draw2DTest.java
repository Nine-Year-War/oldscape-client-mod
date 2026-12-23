import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Draw2DTest {

    private static final int W = 64;
    private static final int H = 48;
    private static final int BG = 0x204060;

    private final int[] pixels = new int[W * H];

    @BeforeEach
    void setUp() {
        Arrays.fill(pixels, BG);
        Draw2D.bind(pixels, W, H);
    }

    // ---- blending ----------------------------------------------------------------------------

    /**
     * The formula every blended primitive had its own copy of before {@link Draw2D#blend}.
     */
    private static int originalBlend(int dst, int rgb, int alpha) {
        int invAlpha = 256 - alpha;
        int r0 = ((rgb >> 16) & 0xff) * alpha;
        int g0 = ((rgb >> 8) & 0xff) * alpha;
        int b0 = (rgb & 0xff) * alpha;
        int r1 = ((dst >> 16) & 0xff) * invAlpha;
        int g1 = ((dst >> 8) & 0xff) * invAlpha;
        int b1 = (dst & 0xff) * invAlpha;
        return (((r0 + r1) >> 8) << 16) + (((g0 + g1) >> 8) << 8) + ((b0 + b1) >> 8);
    }

    @Test
    void blendGivesTheOriginalColours() {
        Random random = new Random(1);
        for (int i = 0; i < 200_000; i++) {
            int dst = random.nextInt(0x1000000);
            int rgb = random.nextInt(0x1000000);
            int alpha = random.nextInt(257);
            assertEquals(originalBlend(dst, rgb, alpha), Draw2D.blend(dst, rgb, alpha));
        }
        assertEquals(0xffffff, Draw2D.blend(0xffffff, 0xffffff, 256));
        assertEquals(0xffffff, Draw2D.blend(0xffffff, 0x000000, 0));
    }

    /**
     * What the OpenGL renderer relies on: drawing on an empty overlay and then putting the overlay
     * over a picture looks the same as drawing on the picture.
     */
    @Test
    void anOverlayPutOverAPictureLooksLikeDrawingOnThePicture() {
        Random random = new Random(2);
        for (int i = 0; i < 20_000; i++) {
            int picture = random.nextInt(0x1000000);
            int direct = picture;
            int overlay = Draw2D.TRANSPARENT;
            int steps = 1 + random.nextInt(5);
            for (int step = 0; step < steps; step++) {
                int rgb = random.nextInt(0x1000000);
                if (random.nextInt(6) == 0) {
                    direct = rgb;
                    overlay = rgb;
                } else {
                    int alpha = random.nextInt(257);
                    direct = Draw2D.blend(direct, rgb, alpha);
                    overlay = Draw2D.blend(overlay, rgb, alpha);
                }
            }
            for (int shift = 0; shift <= 16; shift += 8) {
                int shown = ((overlay >> shift) & 0xff) + Math.round((((picture >> shift) & 0xff) * (overlay >>> 24)) / 255f);
                assertEquals((direct >> shift) & 0xff, shown, 2 * steps, "after " + steps + " steps");
            }
        }
    }

    @Test
    void addBrightensWithoutOverflowing() {
        assertEquals(0x305070, Draw2D.add(BG, 0x101010, 256));
        assertEquals(0xffffff, Draw2D.add(0xf0f0f0, 0x808080, 256));
        assertEquals(BG, Draw2D.add(BG, 0xffffff, 0));
        assertEquals(Draw2D.TRANSPARENT | 0x101010, Draw2D.add(Draw2D.TRANSPARENT, 0x101010, 256));
    }

    // ---- gradients ---------------------------------------------------------------------------

    @Test
    void verticalGradientStartsAndEndsOnItsColours() {
        Draw2D.fillGradientY(4, 5, 20, 30, 0xff0010, 0x00ff20);

        for (int x = 4; x < 24; x++) {
            assertEquals(0xff0010, at(x, 5));
            assertEquals(0x00ff20, at(x, 34));
        }
        for (int y = 6; y < 35; y++) {
            assertTrue(red(at(4, y)) < red(at(4, y - 1)), "red falls at row " + y);
            assertTrue(green(at(4, y)) > green(at(4, y - 1)), "green rises at row " + y);
        }
        assertEquals(BG, at(4, 4));
        assertEquals(BG, at(4, 35));
        assertEquals(BG, at(3, 5));
        assertEquals(BG, at(24, 5));
    }

    @Test
    void horizontalGradientStartsAndEndsOnItsColours() {
        Draw2D.fillGradientX(4, 5, 30, 20, 0x102030, 0xf0e0d0);

        for (int y = 5; y < 25; y++) {
            assertEquals(0x102030, at(4, y));
            assertEquals(0xf0e0d0, at(33, y));
        }
        assertEquals(BG, at(3, 5));
        assertEquals(BG, at(34, 5));
        assertEquals(BG, at(4, 25));
    }

    @Test
    void cornerGradientHasEachColourInItsCorner() {
        Draw2D.fillGradientCorners(2, 3, 40, 30, 0xff0000, 0x00ff00, 0x0000ff, 0xffffff, 256);

        assertEquals(0xff0000, at(2, 3));
        assertEquals(0x00ff00, at(41, 3));
        assertEquals(0x0000ff, at(2, 32));
        assertEquals(0xffffff, at(41, 32));
    }

    @Test
    void radialGradientRunsFromTheCentreToTheEdge() {
        Draw2D.fillGradientRadial(30, 24, 10, 0xffffff, 256, 0x000000, 256);

        assertEquals(0xffffff, at(30, 24));
        assertEquals(0x000000, at(40, 24));
        assertEquals(0x000000, at(30, 14));
        assertEquals(BG, at(41, 24));
        assertEquals(BG, at(38, 32), "outside the circle, inside its square");
        for (int d = 1; d <= 10; d++) {
            assertTrue(red(at(30 + d, 24)) < red(at(29 + d, 24)));
            assertEquals(at(30 + d, 24), at(30 - d, 24), "symmetric");
            assertEquals(at(30 + d, 24), at(30, 24 + d), "round");
        }
    }

    @Test
    void gradientAlphaFades() {
        Draw2D.fillGradientY(0, 0, 10, 11, 0xffffff, 0, 0xffffff, 256);

        assertEquals(BG, at(0, 0));
        assertEquals(0xffffff, at(0, 10));
        assertEquals(Draw2D.blend(BG, 0xffffff, 128), at(0, 5));
    }

    @Test
    void cuttingAGradientOffDoesNotShiftItsColours() {
        Runnable[] gradients = {
            () -> Draw2D.fillGradientY(-5, -7, 60, 50, 0xff0010, 0x00ff20),
            () -> Draw2D.fillGradientX(-5, -7, 60, 50, 0xff0010, 0x00ff20),
            () -> Draw2D.fillGradientCorners(-5, -7, 60, 50, 0xff0000, 0x00ff00, 0x0000ff, 0xffffff, 200),
            () -> Draw2D.fillGradientRadial(20, 20, 25, 0xffffff, 256, 0x102030, 40),
        };
        for (Runnable gradient : gradients) {
            setUp();
            gradient.run();
            int[] whole = pixels.clone();
            setUp();
            Draw2D.setBounds(10, 12, 30, 28);
            gradient.run();
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    boolean inside = (x >= 10) && (x < 30) && (y >= 12) && (y < 28);
                    assertEquals(inside ? whole[x + (y * W)] : BG, at(x, y));
                }
            }
        }
    }

    @Test
    void oneRowAndEmptyGradients() {
        Draw2D.fillGradientY(0, 0, 5, 1, 0x111111, 0x222222);
        assertEquals(0x111111, at(0, 0));
        Draw2D.fillGradientX(0, 1, 1, 5, 0x111111, 0x222222);
        assertEquals(0x111111, at(0, 1));

        setUp();
        Draw2D.fillGradientY(5, 5, 10, 0, 1, 2);
        Draw2D.fillGradientY(5, 5, 0, 10, 1, 2);
        Draw2D.fillGradientX(5, 5, -3, 10, 1, 2);
        Draw2D.fillGradientCorners(5, 5, 0, 0, 1, 2, 3, 4, 256);
        assertUntouched();
    }

    // ---- shapes ------------------------------------------------------------------------------

    @Test
    void aRoundRectWithoutRadiusIsARect() {
        Draw2D.fillRoundRect(6, 7, 20, 11, 0, 0xabcdef, 150);
        int[] round = pixels.clone();
        setUp();
        Draw2D.fillRect(6, 7, 20, 11, 0xabcdef, 150);

        assertArrayEquals(pixels, round);
    }

    @Test
    void roundRectCutsItsCornersAndIsSymmetric() {
        Draw2D.fillRoundRect(6, 7, 30, 20, 8, 0xffffff, 256);

        assertEquals(BG, at(6, 7));
        assertEquals(BG, at(35, 26));
        assertEquals(0xffffff, at(20, 7), "top edge");
        assertEquals(0xffffff, at(6, 17), "left edge");
        assertEquals(0xffffff, at(20, 17), "middle");
        assertSymmetric(6, 7, 30, 20);
    }

    @Test
    void outlineFollowsTheEdgeOfTheFilledShape() {
        Draw2D.drawRoundRect(6, 7, 30, 20, 6, 0xffffff, 256);
        int[] outline = pixels.clone();

        assertEquals(0xffffff, at(20, 7));
        assertEquals(0xffffff, at(6, 17));
        assertEquals(BG, at(20, 17), "hollow");
        assertEquals(BG, at(6, 7), "round");
        assertSymmetric(6, 7, 30, 20);

        setUp();
        Draw2D.fillRoundRect(6, 7, 30, 20, 6, 0xffffff, 256);
        for (int i = 0; i < outline.length; i++) {
            assertTrue(red(outline[i]) <= red(pixels[i]), "the outline stays inside the shape");
        }
    }

    @Test
    void circlesAreRoundAndExactlyAsWideAsAsked() {
        Draw2D.fillCircle(30, 24, 9, 0xffffff, 256);
        assertEquals(0xffffff, at(21, 24));
        assertEquals(0xffffff, at(39, 24));
        assertEquals(BG, at(20, 24));
        assertEquals(BG, at(40, 24));
        assertSymmetric(21, 15, 19, 19);

        setUp();
        Draw2D.drawCircle(30, 24, 9, 0xffffff, 256);
        assertEquals(0xffffff, at(21, 24));
        assertEquals(BG, at(30, 24));
        assertSymmetric(21, 15, 19, 19);
    }

    @Test
    void shadowFadesOutwardsAndLeavesTheInsideAlone() {
        Draw2D.drawShadow(20, 16, 20, 12, 0, 6, 0x000000, 200);

        assertEquals(BG, at(30, 22));
        assertEquals(BG, at(20, 16));
        for (int d = 1; d < 6; d++) {
            assertTrue(red(at(20 - d, 22)) < red(BG));
            assertTrue(red(at(19 - d, 22)) >= red(at(20 - d, 22)));
        }
        assertEquals(BG, at(13, 22));
    }

    @Test
    void smoothLinesMatchPlainOnesWhenStraight() {
        int[][] lines = {{5, 9, 40, 9}, {40, 9, 5, 9}, {7, 3, 7, 30}, {7, 30, 7, 3}, {5, 5, 30, 30}, {30, 5, 5, 30}, {8, 8, 8, 8}};
        for (int[] l : lines) {
            setUp();
            Draw2D.drawLineSmooth(l[0], l[1], l[2], l[3], 0xffffff, 256);
            int[] smooth = pixels.clone();
            setUp();
            Draw2D.drawLine(l[0], l[1], l[2], l[3], 0xffffff);
            assertArrayEquals(pixels, smooth, Arrays.toString(l));
        }
    }

    @Test
    void smoothLinesReachBothEnds() {
        for (int[] end : new int[][]{{50, 20}, {50, 11}, {13, 40}, {3, 40}, {2, 3}, {30, 2}}) {
            setUp();
            Draw2D.drawLineSmooth(10, 10, end[0], end[1], 0xffffff, 256);
            assertEquals(0xffffff, at(10, 10));
            assertEquals(0xffffff, at(end[0], end[1]));
        }
    }

    // ---- bounds ------------------------------------------------------------------------------

    @Test
    void nothingIsDrawnOutsideTheBounds() {
        Random random = new Random(3);
        for (int i = 0; i < 4000; i++) {
            Arrays.fill(pixels, BG);
            Draw2D.setBounds(random.nextInt(W), random.nextInt(H), random.nextInt(W + 10), random.nextInt(H + 10));
            int x = random.nextInt(120) - 30;
            int y = random.nextInt(100) - 30;
            int w = random.nextInt(90) - 5;
            int h = random.nextInt(90) - 5;
            int r = random.nextInt(20);
            int rgb = 0xffffff;
            int alpha = 1 + random.nextInt(256);
            switch (i % 12) {
                case 0 -> Draw2D.fillGradientY(x, y, w, h, rgb, 0);
                case 1 -> Draw2D.fillGradientX(x, y, w, h, rgb, alpha, 0, 0);
                case 2 -> Draw2D.fillGradientCorners(x, y, w, h, rgb, 0, 1, 2, alpha);
                case 3 -> Draw2D.fillGradientRadial(x, y, r, rgb, alpha, 0, alpha);
                case 4 -> Draw2D.addRect(x, y, w, h, rgb, alpha);
                case 5 -> Draw2D.addGlow(x, y, r, rgb, alpha);
                case 6 -> Draw2D.fillRoundRect(x, y, w, h, r, rgb, alpha);
                case 7 -> Draw2D.drawRoundRect(x, y, w, h, r, rgb, alpha);
                case 8 -> Draw2D.drawCircle(x, y, r, rgb, alpha);
                case 9 -> Draw2D.drawShadow(x, y, w, h, r, r, rgb, alpha);
                case 10 -> Draw2D.drawLineSmooth(x, y, w, h, rgb, alpha);
                default -> new Image24(9, 9).drawScaled(x, y, w, h, alpha);
            }
            for (int py = 0; py < H; py++) {
                for (int px = 0; px < W; px++) {
                    if ((px < Draw2D.left) || (px >= Draw2D.right) || (py < Draw2D.top) || (py >= Draw2D.bottom)) {
                        assertEquals(BG, at(px, py), "case " + (i % 12) + " drew outside the bounds");
                    }
                }
            }
        }
    }

    @Test
    void afterDrawingInAPartTheWholeAreaIsBack() {
        // The 3D view leaves out what is too far from the middle, so that has to be right again too.
        int[] whole = {Draw2D.left, Draw2D.top, Draw2D.right, Draw2D.bottom, Draw2D.boundX, Draw2D.centerX, Draw2D.centerY};
        Draw2D.setBounds(3, 2, 10, 5);
        Draw2D.resetBounds();
        assertArrayEquals(whole, new int[]{Draw2D.left, Draw2D.top, Draw2D.right, Draw2D.bottom, Draw2D.boundX, Draw2D.centerX, Draw2D.centerY});
    }

    @Test
    void pushedBoundsOnlyGetSmallerAndComeBack() {
        Draw2D.setBounds(10, 10, 40, 40);
        Draw2D.centerY = 7; // resetBounds() can leave this out of step with the bounds

        Draw2D.pushBounds(5, 20, 30, 60);
        assertBounds(10, 20, 30, 40);
        Draw2D.pushBounds(50, 0, 60, 5); // no overlap
        Draw2D.fillRect(0, 0, W, H, 0xffffff);
        Draw2D.fillGradientY(0, 0, W, H, 0xffffff, 0);
        assertUntouched();
        Draw2D.popBounds();
        assertBounds(10, 20, 30, 40);

        // Drawing an item icon in between binds another buffer and puts this one back.
        Draw2D.bind(new int[32 * 32], 32, 32);
        Draw2D.bind(pixels, W, H);
        Draw2D.popBounds();
        assertBounds(10, 10, 40, 40);
        assertEquals(7, Draw2D.centerY);
        assertEquals(20, Draw2D.centerX);
        assertEquals(39, Draw2D.boundX);
    }

    // ---- helpers -----------------------------------------------------------------------------

    private int at(int x, int y) {
        return pixels[x + (y * W)];
    }

    private static int red(int rgb) {
        return (rgb >> 16) & 0xff;
    }

    private static int green(int rgb) {
        return (rgb >> 8) & 0xff;
    }

    private void assertUntouched() {
        for (int pixel : pixels) {
            assertEquals(BG, pixel);
        }
    }

    private void assertSymmetric(int x, int y, int w, int h) {
        for (int dy = 0; dy < h; dy++) {
            for (int dx = 0; dx < w; dx++) {
                assertEquals(at(x + dx, y + dy), at((x + w) - 1 - dx, y + dy), "left and right");
                assertEquals(at(x + dx, y + dy), at(x + dx, (y + h) - 1 - dy), "top and bottom");
            }
        }
    }

    private static void assertBounds(int left, int top, int right, int bottom) {
        assertArrayEquals(new int[]{left, top, right, bottom}, new int[]{Draw2D.left, Draw2D.top, Draw2D.right, Draw2D.bottom});
    }

}
