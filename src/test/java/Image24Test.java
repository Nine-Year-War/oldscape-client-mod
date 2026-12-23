import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Container;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class Image24Test {

    private static final int W = 40;
    private static final int H = 30;

    private int[] pixels;
    private Image24 sprite;

    @BeforeEach
    void setUp() {
        clear();
        // 7 x 5 pixels with holes, inside a 12 x 9 box
        sprite = new Image24(7, 5);
        sprite.cropX = 3;
        sprite.cropY = 1;
        sprite.cropW = 12;
        sprite.cropH = 9;
        Random random = new Random(4);
        for (int i = 0; i < sprite.pixels.length; i++) {
            sprite.pixels[i] = (random.nextInt(3) == 0) ? 0 : (1 + random.nextInt(0xffffff));
        }
    }

    @Test
    void aPictureThatCannotBeReadIsEmpty() {
        System.setProperty("java.awt.headless", "true");
        Image24[] image = new Image24[1];
        assertEquals(1, LogReader.during(() -> image[0] = new Image24(new byte[]{1, 2, 3}, new Container())).size());
        assertEquals(0, image[0].width);
        assertEquals(0, image[0].height);
        image[0].blitOpaque(0, 0);
    }

    private void clear() {
        pixels = new int[W * H];
        Draw2D.bind(pixels, W, H);
    }

    @Test
    void scaledToItsOwnSizeIsPlainDrawing() {
        for (int[] at : new int[][]{{5, 6}, {-6, -3}, {34, 25}}) {
            clear();
            sprite.draw(at[0], at[1]);
            int[] plain = pixels;
            clear();
            sprite.drawScaled(at[0], at[1], sprite.cropW, sprite.cropH, 256);
            assertArrayEquals(plain, pixels);
        }
    }

    @Test
    void scaledUpRepeatsEachPixel() {
        sprite.drawScaled(2, 1, sprite.cropW * 2, sprite.cropH * 2, 256);

        for (int y = 0; y < sprite.height; y++) {
            for (int x = 0; x < sprite.width; x++) {
                int rgb = sprite.pixels[x + (y * sprite.width)];
                for (int i = 0; i < 4; i++) {
                    int px = 2 + (2 * (x + sprite.cropX)) + (i & 1);
                    int py = 1 + (2 * (y + sprite.cropY)) + (i >> 1);
                    assertEquals(rgb, pixels[px + (py * W)]);
                }
            }
        }
    }

    @Test
    void tintGoesFromTheSpriteToTheColour() {
        sprite.draw(4, 4);
        int[] plain = pixels;
        clear();
        sprite.drawTinted(4, 4, 0x123456, 0);
        assertArrayEquals(plain, pixels);

        clear();
        sprite.drawTinted(4, 4, 0x123456, 256);
        for (int i = 0; i < pixels.length; i++) {
            assertEquals((plain[i] != 0) ? 0x123456 : 0, pixels[i]);
        }
    }

    @Test
    void flippingMirrorsTheWholeBox() {
        sprite.draw(0, 0);
        int[] plain = pixels;

        sprite.flipHorizontally();
        clear();
        sprite.draw(0, 0);
        for (int y = 0; y < sprite.cropH; y++) {
            for (int x = 0; x < sprite.cropW; x++) {
                assertEquals(plain[x + (y * W)], pixels[(sprite.cropW - 1 - x) + (y * W)]);
            }
        }

        sprite.flipHorizontally();
        sprite.flipVertically();
        clear();
        sprite.draw(0, 0);
        for (int y = 0; y < sprite.cropH; y++) {
            for (int x = 0; x < sprite.cropW; x++) {
                assertEquals(plain[x + (y * W)], pixels[x + ((sprite.cropH - 1 - y) * W)]);
            }
        }
    }

    @Test
    void greyscaleKeepsTheShape() {
        sprite.pixels[0] = 0x000001; // almost black must not become see-through
        Image24 grey = sprite.toGreyscale();

        for (int i = 0; i < sprite.pixels.length; i++) {
            int rgb = grey.pixels[i];
            assertEquals(sprite.pixels[i] == 0, rgb == 0);
            assertEquals(rgb & 0xff, (rgb >> 8) & 0xff);
            assertEquals(rgb & 0xff, (rgb >> 16) & 0xff);
        }
        assertEquals(3, grey.cropX);
        assertEquals(12, grey.cropW);
    }

    @Test
    void outlineSurroundsThePictureWithoutMovingIt() {
        sprite.draw(10, 10);
        int[] plain = pixels;
        clear();
        sprite.withOutline(0xffff00).draw(10, 10);

        for (int y = 1; y < (H - 1); y++) {
            for (int x = 1; x < (W - 1); x++) {
                int i = x + (y * W);
                boolean touches = (plain[i - 1] != 0) || (plain[i + 1] != 0) || (plain[i - W] != 0) || (plain[i + W] != 0);
                assertEquals((plain[i] != 0) ? plain[i] : (touches ? 0xffff00 : 0), pixels[i]);
            }
        }
    }

}
