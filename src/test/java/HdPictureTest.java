import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL3;
import com.jogamp.opengl.GLAutoDrawable;
import com.jogamp.opengl.GLCapabilities;
import com.jogamp.opengl.GLContext;
import com.jogamp.opengl.GLDrawableFactory;
import com.jogamp.opengl.GLException;
import com.jogamp.opengl.GLProfile;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.abort;

/**
 * What the graphics card makes of a frame. Draws off screen, so no window opens. Skipped on a computer
 * without OpenGL 3.3.
 */
class HdPictureTest {

    private static final int WIDTH = 765;
    private static final int HEIGHT = 503;

    private static GLAutoDrawable drawable;
    private static GL3 gl;
    private static HdRenderer renderer;

    private final HdFrame frame = new HdFrame(WIDTH, HEIGHT);

    @BeforeAll
    static void open() {
        System.setProperty("java.awt.headless", "true");
        try {
            GLProfile profile = GLProfile.get(GLProfile.GL3);
            // Room for the largest size used here. Smaller pictures go in its bottom left corner.
            drawable = GLDrawableFactory.getFactory(profile).createOffscreenAutoDrawable(null, new GLCapabilities(profile), null, WIDTH * 2, HEIGHT * 2);
            drawable.display();
            if (drawable.getContext().makeCurrent() == GLContext.CONTEXT_NOT_CURRENT) {
                throw new GLException("the context cannot be used");
            }
        } catch (GLException | LinkageError e) {
            abort("no OpenGL 3.3 here: " + e);
        }
        gl = drawable.getContext().getGL().getGL3();
        renderer = new HdRenderer(gl);
    }

    @AfterAll
    static void close() {
        if (drawable != null) {
            if (drawable.getContext().isCurrent()) {
                drawable.getContext().release();
            }
            drawable.destroy();
        }
    }

    @AfterEach
    void noErrors() {
        assertEquals(GL.GL_NO_ERROR, gl.glGetError(), "OpenGL error");
    }

    @Test
    void the2dPictureIsShownPixelForPixel() {
        int[] picture = noise(1);
        frame.draw(picture, WIDTH, HEIGHT, 0, 0);
        assertSamePixels(picture, show(WIDTH, HEIGHT), 1);
        assertSamePixels(picture, show(WIDTH * 2, HEIGHT * 2), 2);

        // Only the part that changed is sent to the graphics card again.
        int[] part = new int[190 * 261];
        Arrays.fill(part, 0x336699);
        frame.draw(part, 190, 261, 553, 205);
        for (int y = 205; y < 466; y++) {
            Arrays.fill(picture, 553 + (y * WIDTH), 743 + (y * WIDTH), 0x336699);
        }
        assertSamePixels(picture, show(WIDTH, HEIGHT), 1);
    }

    @Test
    void otherWindowShapesGetBars() {
        int[] picture = new int[WIDTH * HEIGHT];
        Arrays.fill(picture, 0xffffff);
        frame.draw(picture, WIDTH, HEIGHT, 0, 0);
        int[] shown = show(1000, HEIGHT);
        ScreenFit fit = ScreenFit.of(WIDTH, HEIGHT, 1000, HEIGHT);
        for (int x = 0; x < 1000; x++) {
            boolean inside = (x >= fit.x()) && (x < (fit.x() + fit.width()));
            assertEquals(inside ? 0xffffff : 0, shown[x + (100 * 1000)], "column " + x);
        }
    }

    @Test
    void theWorldShowsThroughWhereThePictureIsSeeThrough() {
        // A wall of palette colour 100 across the whole view, half a tile away.
        int color = (20 << 10) | (6 << 7) | 90;
        Draw3D.setBrightness(0.8);
        HdScene scene = new HdScene();
        Model wall = new Model();
        wall.vertexCount = 4;
        wall.vertexX = new int[]{-500, 500, 500, -500};
        wall.vertexY = new int[]{-500, -500, 500, 500};
        wall.vertexZ = new int[4];
        wall.faceCount = 2;
        wall.faceVertexA = new int[]{0, 0};
        wall.faceVertexB = new int[]{2, 3};
        wall.faceVertexC = new int[]{1, 2};
        wall.faceColorA = new int[]{color, color};
        wall.faceColorB = wall.faceColorA;
        wall.faceColorC = wall.faceColorA;
        scene.begin(0, 0, 0, 0, 0);
        scene.beginModel(wall, 0, 0, 0, 64);
        assertTrue(scene.isFrontFacing(0, 2, 1) && scene.isFrontFacing(0, 3, 2));
        scene.addFace(wall, 0);
        scene.addFace(wall, 1);
        scene.end();

        // From left to right: solid blue, half see-through blue, and nothing but the world.
        int[] view = new int[512 * 334];
        for (int i = 0; i < view.length; i++) {
            int x = i % 512;
            view[i] = (x < 100) ? 0x0000ff : ((x < 200) ? 0x80000080 : 0xff000000);
        }
        frame.drawOverScene(view, 512, 334, 4, 4, scene);
        int[] shown = show(WIDTH, HEIGHT);
        int world = Draw3D.palette[color];
        int row = 150 * WIDTH;
        assertEquals(0, shown[row + 2], "outside the view");
        assertEquals(0x0000ff, shown[row + 4 + 50]);
        assertClose(Draw2D.blend(world, 0x0000ff, 128), shown[row + 4 + 150], 2);
        assertClose(world, shown[row + 4 + 300], 1);
        assertClose(world, shown[row + 4 + 511], 1);
        assertEquals(0, shown[row + 4 + 512], "outside the view");
    }

    /**
     * The same views drawn by both renderers. They cannot be the same to the pixel: HD smooths edges and
     * textures. But everything has to be in the same place and have the same colours. When this was
     * written the average difference was 0.6 to 4.8 (of 255), and HD 0.5 to 1.7 brighter, because the
     * original rounds down when it shades from one corner to another.
     */
    @Test
    @EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
    void theWorldLooksLikeThatOfTheSoftwareRenderer() throws Exception {
        TestWorld.load();
        int[] nothing = new int[512 * 334];
        Arrays.fill(nothing, Draw2D.TRANSPARENT);
        Random random = new Random(5);
        // A town, a city, a desert, a swamp, mountains and a dungeon.
        for (int[] region : new int[][]{{50, 50}, {50, 53}, {51, 47}, {54, 54}, {45, 57}, {48, 153}}) {
            TestWorld world = new TestWorld(new Game(), region[0], region[1]);
            double difference = 0;
            double shifted = 0;
            double[] average = new double[6];
            int views = 8;
            for (int view = 0; view < views; view++) {
                int[] ld;
                do {
                    world.look(3000 + random.nextInt(7000), 3000 + random.nextInt(7000), 128 + random.nextInt(256), random.nextInt(2048));
                    ld = world.draw().clone();
                } while (Arrays.stream(ld).filter(rgb -> rgb == 0).count() > (ld.length / 2)); // hardly anything there
                HdScene scene = new HdScene();
                scene.begin(0, 0, 0, world.game.cameraPitch, world.game.cameraYaw);
                world.draw();
                scene.end();
                frame.drawOverScene(nothing, 512, 334, 4, 4, scene);
                int[] shown = show(WIDTH, HEIGHT);
                int[] hd = new int[512 * 334];
                for (int y = 0; y < 334; y++) {
                    System.arraycopy(shown, 4 + ((y + 4) * WIDTH), hd, y * 512, 512);
                }
                difference += difference(ld, hd, 0) / views;
                shifted += Math.min(difference(ld, hd, 1), difference(ld, hd, 512)) / views;
                for (int channel = 0; channel < 3; channel++) {
                    average[channel] += average(ld, channel) / views;
                    average[channel + 3] += average(hd, channel) / views;
                }
            }
            String where = "around " + region[0] + ", " + region[1];
            assertTrue(difference < 6, "average difference " + difference + " " + where);
            assertTrue(difference < shifted, "in place " + difference + ", one pixel off " + shifted + " " + where);
            for (int channel = 0; channel < 3; channel++) {
                assertEquals(average[channel], average[channel + 3], 2.5, "average colour, channel " + channel + " " + where);
            }
        }
    }

    /**
     * @param offset how many pixels further to compare the second picture.
     */
    private static double difference(int[] a, int[] b, int offset) {
        long sum = 0;
        for (int i = 0; i < (a.length - offset); i++) {
            for (int shift = 0; shift < 24; shift += 8) {
                sum += Math.abs(((a[i] >> shift) & 0xff) - ((b[i + offset] >> shift) & 0xff));
            }
        }
        return (double) sum / (3 * (a.length - offset));
    }

    private static double average(int[] pixels, int channel) {
        long sum = 0;
        for (int rgb : pixels) {
            sum += (rgb >> (8 * channel)) & 0xff;
        }
        return (double) sum / pixels.length;
    }

    /**
     * Draws the frame and reads back what is shown, top row first.
     */
    private int[] show(int width, int height) {
        int target = gl.getDefaultDrawFramebuffer();
        renderer.draw(gl, frame, target, width, height);
        ByteBuffer bytes = ByteBuffer.allocateDirect(width * height * 4);
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, target);
        gl.glPixelStorei(GL.GL_PACK_ALIGNMENT, 1);
        gl.glReadPixels(0, 0, width, height, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, bytes);
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int at = (((height - 1 - y) * width) + x) * 4;
                pixels[x + (y * width)] = ((bytes.get(at) & 0xff) << 16) | ((bytes.get(at + 1) & 0xff) << 8) | (bytes.get(at + 2) & 0xff);
            }
        }
        return pixels;
    }

    private static int[] noise(int seed) {
        return new Random(seed).ints(WIDTH * HEIGHT, 0, 0x1000000).toArray();
    }

    private static void assertSamePixels(int[] picture, int[] shown, int scale) {
        for (int i = 0; i < shown.length; i++) {
            int x = i % (WIDTH * scale);
            int y = i / (WIDTH * scale);
            if (picture[(x / scale) + ((y / scale) * WIDTH)] != shown[i]) {
                assertEquals(Integer.toHexString(picture[(x / scale) + ((y / scale) * WIDTH)]), Integer.toHexString(shown[i]), "pixel " + x + "," + y + " at " + scale + "x");
            }
        }
    }

    private static void assertClose(int expected, int actual, int tolerance) {
        for (int shift = 0; shift < 24; shift += 8) {
            assertEquals((expected >> shift) & 0xff, (actual >> shift) & 0xff, tolerance, Integer.toHexString(expected) + " and " + Integer.toHexString(actual));
        }
    }

}
