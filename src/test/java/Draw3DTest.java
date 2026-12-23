import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Triangles drawn by the software renderer. In HD mode that is still how the models on interfaces are drawn.
 */
class Draw3DTest {

    private static final int W = 64;
    private static final int H = 48;
    private static final int COLOR = (10 << 10) | (5 << 7) | 70;

    private final int[] pixels = new int[W * H];

    @BeforeEach
    void setUp() {
        Draw3D.setBrightness(0.8);
        Draw2D.bind(pixels, W, H);
        Draw3D.init2D();
        Draw3D.clipX = false;
    }

    @AfterEach
    void solidAgain() {
        Draw3D.alpha = 0;
        Draw3D.jagged = true;
    }

    /**
     * A translucent face of an interface model that lies straight over the game world. The world has to
     * show through it, not the black that an untouched pixel holds.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 64, 128, 255})
    void theWorldShowsThroughATranslucentFace(int alpha) {
        int rgb = Draw3D.palette[COLOR];
        int world = 0x4080c0;
        for (Runnable triangle : triangles()) {
            Draw3D.alpha = 0;
            Arrays.fill(pixels, Draw2D.TRANSPARENT);
            Draw3D.alpha = alpha;
            triangle.run();
            int pixel = pixels[20 + (20 * W)];
            assertEquals((255 * alpha) >> 8, pixel >>> 24, "how much of the world shows through");

            // The finished picture is that of a face drawn on the world itself.
            int through = pixel >>> 24;
            for (int shift = 0; shift < 24; shift += 8) {
                int expected = ((((rgb >> shift) & 0xff) * (256 - alpha)) + (((world >> shift) & 0xff) * alpha)) >> 8;
                int shown = ((pixel >> shift) & 0xff) + ((((world >> shift) & 0xff) * through) / 255);
                assertEquals(expected, shown, 2, "colour, alpha " + alpha);
            }
            assertEquals(Draw2D.TRANSPARENT, pixels[60 + (40 * W)], "nothing was drawn here");
        }
    }

    /**
     * The closest faces are cut off at the camera. They once were as see-through as whatever was drawn
     * before them.
     */
    @Test
    void aSolidFaceCloseToTheCameraIsSolid() {
        Model floor = new Model();
        floor.vertexCount = 3;
        floor.vertexX = new int[]{-500, 500, 0};
        floor.vertexY = new int[]{5, 5, 5};
        floor.vertexZ = new int[]{400, 400, -100};
        floor.faceCount = 1;
        floor.faceVertexA = new int[]{0};
        floor.faceVertexB = new int[]{2};
        floor.faceVertexC = new int[]{1};
        floor.faceColorA = new int[]{COLOR};
        floor.faceColorB = floor.faceColorA;
        floor.faceColorC = floor.faceColorA;
        floor.radius = 500;
        floor.minY = -20;
        floor.maxY = 20;
        floor.minDepth = 600;
        floor.maxDepth = 1200;

        Arrays.fill(pixels, 0);
        Draw3D.alpha = 200;
        floor.draw(0, 0, 65536, 0, 65536, 0, 0, 0, 0);

        assertEquals(1, Arrays.stream(pixels).filter(pixel -> pixel != 0).distinct().count());
        assertEquals(Draw3D.palette[COLOR], Arrays.stream(pixels).max().orElseThrow());
    }

    @Test
    void aSolidPictureStaysSolid() {
        for (Runnable triangle : triangles()) {
            Arrays.fill(pixels, 0x4080c0);
            Draw3D.alpha = 100;
            triangle.run();
            for (int pixel : pixels) {
                assertEquals(0, pixel >>> 24);
            }
        }
    }

    /**
     * One colour, and the two ways of shading between the corners.
     */
    private static Runnable[] triangles() {
        return new Runnable[]{
            () -> Draw3D.fillTriangle(2, 45, 2, 2, 2, 60, Draw3D.palette[COLOR]),
            () -> {
                Draw3D.jagged = true;
                Draw3D.fillGouraudTriangle(2, 45, 2, 2, 2, 60, COLOR, COLOR, COLOR);
            },
            () -> {
                Draw3D.jagged = false;
                Draw3D.fillGouraudTriangle(2, 45, 2, 2, 2, 60, COLOR, COLOR, COLOR);
            },
        };
    }

}
