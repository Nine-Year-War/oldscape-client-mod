import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The picture HD mode hands to the graphics card.
 */
class HdFrameTest {

    private static final int WIDTH = 40;
    private static final int HEIGHT = 30;

    private final HdFrame frame = new HdFrame(WIDTH, HEIGHT);

    @Test
    void partsAreCutOffAtTheEdges() {
        int[] source = filled(20, 20, 0x112233);
        for (int[] corner : new int[][]{{-10, -10}, {30, 20}, {-10, 25}, {35, -15}, {100, 0}, {0, -20}}) {
            Arrays.fill(frame.pixels, 0);
            frame.draw(source, 20, 20, corner[0], corner[1]);
            for (int i = 0; i < frame.pixels.length; i++) {
                int x = i % WIDTH;
                int y = i / WIDTH;
                boolean covered = (x >= corner[0]) && (x < (corner[0] + 20)) && (y >= corner[1]) && (y < (corner[1] + 20));
                assertEquals(covered ? 0x112233 : 0, frame.pixels[i], x + "," + y + " with the part at " + Arrays.toString(corner));
            }
        }
    }

    @Test
    void onlyTheViewportCanBeSeeThrough() {
        int[] source = filled(10, 10, 0x80112233);
        frame.draw(source, 10, 10, 0, 0);
        assertEquals(0x112233, frame.pixels[0], "the sidebar and the like are solid");
        frame.drawOverScene(source, 10, 10, 0, 0, new HdScene());
        assertEquals(0x80112233, frame.pixels[0]);
    }

    @Test
    void theWorldStaysUntilSomethingIsDrawnOverIt() {
        HdScene scene = new HdScene();
        frame.drawOverScene(filled(20, 20, Draw2D.TRANSPARENT), 20, 20, 4, 4, scene);
        assertSame(scene, frame.scene());
        assertArrayEquals(new int[]{4, 4, 20, 20}, new int[]{frame.sceneX(), frame.sceneY(), frame.sceneWidth(), frame.sceneHeight()});

        // Around it: the borders and the sidebar.
        frame.draw(filled(4, 30, 1), 4, 30, 0, 0);
        frame.draw(filled(16, 30, 1), 16, 30, 24, 0);
        frame.draw(filled(40, 4, 1), 40, 4, 0, 0);
        frame.draw(filled(40, 6, 1), 40, 6, 0, 24);
        assertSame(scene, frame.scene());

        // On it: the title screen after logging out.
        frame.draw(filled(1, 1, 1), 1, 1, 23, 23);
        assertNull(frame.scene());
    }

    @Test
    void everythingIsNewAtFirst() {
        assertArrayEquals(new int[]{0, 0, WIDTH, HEIGHT}, frame.takeChanges());
        assertEquals(0, frame.takeChanges().length, "and only once");
        frame.changeAll();
        assertArrayEquals(new int[]{0, 0, WIDTH, HEIGHT}, frame.takeChanges());
    }

    @Test
    void everyChangedPixelIsReported() {
        Random random = new Random(1);
        for (int round = 0; round < 200; round++) {
            frame.takeChanges();
            int[] before = frame.pixels.clone();
            int parts = random.nextInt(40);
            for (int part = 0; part < parts; part++) {
                int width = 1 + random.nextInt(12);
                int height = 1 + random.nextInt(12);
                frame.draw(filled(width, height, random.nextInt(0x1000000)), width, height, random.nextInt(50) - 5, random.nextInt(40) - 5);
            }
            int[] changes = frame.takeChanges();
            assertTrue(changes.length <= (16 * 4), "a short list: " + (changes.length / 4));
            for (int i = 0; i < before.length; i++) {
                if (before[i] != frame.pixels[i]) {
                    assertTrue(covers(changes, i % WIDTH, i / WIDTH), "pixel " + (i % WIDTH) + "," + (i / WIDTH) + " in round " + round);
                }
            }
        }
    }

    private static boolean covers(int[] changes, int x, int y) {
        for (int i = 0; i < changes.length; i += 4) {
            if ((x >= changes[i]) && (y >= changes[i + 1]) && (x < changes[i + 2]) && (y < changes[i + 3])) {
                return true;
            }
        }
        return false;
    }

    private static int[] filled(int width, int height, int rgb) {
        int[] pixels = new int[width * height];
        Arrays.fill(pixels, rgb);
        return pixels;
    }

}
