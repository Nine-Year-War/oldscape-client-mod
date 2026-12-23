import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The triangles HD mode records in place of drawing them.
 */
class HdSceneTest {

    private final HdScene scene = new HdScene();

    @AfterEach
    void stop() {
        scene.end();
    }

    @Test
    void recordsOnlyBetweenBeginAndEnd() {
        assertNull(HdScene.recording);
        scene.begin(0, 0, 0, 128, 0);
        assertSame(scene, HdScene.recording);
        scene.end();
        assertNull(HdScene.recording);
    }

    @Test
    void positionsKeepTheirFractions() {
        // The camera is a quarter further east than its whole position, and the entity half a unit.
        scene.begin(0.25, -0.5, 0.125, 128, 0);
        scene.moveEntity(0.5f, 0.25f, 0f, 0f);
        Model model = triangle(new int[][]{{0, 0, 0}, {0, 100, 0}, {100, 0, 0}});
        scene.beginModel(model, 0, 10, 20, 300);
        scene.addFace(model, 0);

        assertEquals(3, scene.cornerCount());
        assertCorner(0, 10.25f, 20.75f, 299.875f);
        assertCorner(1, 10.25f, 120.75f, 299.875f);
        assertCorner(2, 110.25f, 20.75f, 299.875f);
    }

    @Test
    void modelsTurnAsInTheOriginalOnlyMoreExactly() {
        Random random = new Random(1);
        for (int round = 0; round < 300; round++) {
            Model model = triangle(new int[][]{point(random, 200), point(random, 200), point(random, 200)});
            int yaw = random.nextInt(2048);
            scene.begin(0, 0, 0, 128, 0);
            scene.beginModel(model, yaw, 5, 6, 700);
            scene.addFace(model, 0);
            for (int v = 0; v < 3; v++) {
                // From Model.draw.
                int sin = Model.sin[yaw];
                int cos = Model.cos[yaw];
                int x = ((model.vertexZ[v] * sin) + (model.vertexX[v] * cos)) >> 16;
                int z = ((model.vertexZ[v] * cos) - (model.vertexX[v] * sin)) >> 16;
                assertEquals(x + 5, number(v, 0), 1.02f, "x at yaw " + yaw);
                assertEquals(model.vertexY[v] + 6, number(v, 1), "y");
                assertEquals(z + 700, number(v, 2), 1.02f, "z at yaw " + yaw);
            }
        }
    }

    @Test
    void theSameSidesFaceTheCameraAsInTheOriginal() {
        Random random = new Random(2);
        int front = 0;
        for (int round = 0; round < 5000; round++) {
            Model model = triangle(new int[][]{point(random, 300), point(random, 300), point(random, 300)});
            scene.begin(0, 0, 0, 0, 0); // looking straight ahead: x is right, y down and z away
            scene.beginModel(model, 0, 0, 0, 1000);

            int[] x = new int[3];
            int[] y = new int[3];
            for (int v = 0; v < 3; v++) {
                x[v] = (model.vertexX[v] << 9) / (model.vertexZ[v] + 1000);
                y[v] = (model.vertexY[v] << 9) / (model.vertexZ[v] + 1000);
            }
            int area = ((x[0] - x[1]) * (y[2] - y[1])) - ((y[0] - y[1]) * (x[2] - x[1]));
            if (Math.abs(area) < 1500) {
                continue; // seen almost from the side, where whole pixels are not exact enough
            }
            assertEquals(area > 0, scene.isFrontFacing(0, 1, 2), "area " + area);
            front += (area > 0) ? 1 : 0;
        }
        assertTrue((front > 1000) && (front < 3000), "faces to the front: " + front);
    }

    @Test
    void coloursAreARowOfThePaletteAndALightness() {
        Model model = triangle(new int[][]{{0, 0, 0}, {0, 100, 0}, {100, 0, 0}});
        int hueAndSaturation = (37 << 10) | (5 << 7);
        model.faceColorA[0] = hueAndSaturation + 10;
        model.faceColorB[0] = hueAndSaturation + 64;
        model.faceColorC[0] = hueAndSaturation + 127;
        model.faceAlpha = new int[]{200};
        record(model);
        for (int v = 0; v < 3; v++) {
            assertEquals((hueAndSaturation << 9) | 200, material(v), "the same on every corner");
        }
        assertEquals(10f, number(0, 6));
        assertEquals(64f, number(1, 6));
        assertEquals(127f, number(2, 6));

        model.faceInfo = new int[]{1}; // one colour for the whole face
        model.faceAlpha = null;
        record(model);
        for (int v = 0; v < 3; v++) {
            assertEquals(hueAndSaturation << 9, material(v));
            assertEquals(10f, number(v, 6));
        }
    }

    @Test
    void aTextureReachesFromItsOriginToItsFarEnds() {
        // The texture lies on the triangle itself: its corners are the origin, the end of u and the end of v.
        Model model = triangle(new int[][]{{-50, 10, 30}, {90, -20, 0}, {0, 80, -10}});
        model.faceInfo = new int[]{2};
        model.faceColor = new int[]{17};
        model.texturedVertexA = new int[]{0};
        model.texturedVertexB = new int[]{1};
        model.texturedVertexC = new int[]{2};
        record(model);
        assertTexture(0, 0f, 0f);
        assertTexture(1, 1f, 0f);
        assertTexture(2, 0f, 1f);
        assertEquals(HdScene.TEXTURED | (17 << 8), material(0));

        scene.scrollTexture(17, 3.25); // whole heights make no difference
        record(model);
        assertTexture(0, 0f, -0.25f);
        assertTexture(1, 1f, -0.25f);
        assertTexture(2, 0f, 0.75f);
    }

    @Test
    void hiddenGroundIsLeftOut() {
        int hidden = 12345678;
        int[][] flat = new int[2][2];
        Scene.eyeX = 64;
        Scene.eyeY = -500;
        Scene.eyeZ = 64;
        scene.begin(0, 0, 0, 383, 0);
        scene.addUnderlay(new SceneTileUnderlay(hidden, hidden, hidden, hidden, -1, 0, false), flat, 0, 0, false);
        assertEquals(0, scene.cornerCount());
        scene.addUnderlay(new SceneTileUnderlay(100, 100, 100, 100, -1, 0, false), flat, 0, 0, false);
        assertEquals(6, scene.cornerCount(), "two triangles");
    }

    @Test
    void thereIsRoomForAnyNumberOfTriangles() {
        Model model = triangle(new int[][]{{0, 0, 0}, {0, 100, 0}, {100, 0, 0}});
        scene.begin(0, 0, 0, 128, 0);
        for (int i = 0; i < 30_000; i++) {
            scene.beginModel(model, 0, i, 0, 300);
            scene.addFace(model, 0);
        }
        assertEquals(90_000, scene.cornerCount());
        for (int i = 0; i < 30_000; i += 777) {
            assertCorner(i * 3, i, 0, 300);
        }
        scene.begin(0, 0, 0, 128, 0);
        assertEquals(0, scene.cornerCount(), "a new frame starts empty");
    }

    private void record(Model model) {
        scene.begin(0, 0, 0, 128, 0);
        scene.beginModel(model, 0, 0, 0, 500);
        scene.addFace(model, 0);
    }

    private static int[] point(Random random, int size) {
        return new int[]{random.nextInt(2 * size) - size, random.nextInt(2 * size) - size, random.nextInt(2 * size) - size};
    }

    private static Model triangle(int[][] corners) {
        Model model = new Model();
        model.vertexCount = 3;
        model.vertexX = new int[]{corners[0][0], corners[1][0], corners[2][0]};
        model.vertexY = new int[]{corners[0][1], corners[1][1], corners[2][1]};
        model.vertexZ = new int[]{corners[0][2], corners[1][2], corners[2][2]};
        model.faceCount = 1;
        model.faceVertexA = new int[]{0};
        model.faceVertexB = new int[]{1};
        model.faceVertexC = new int[]{2};
        model.faceColorA = new int[1];
        model.faceColorB = new int[1];
        model.faceColorC = new int[1];
        return model;
    }

    private float number(int corner, int index) {
        return Float.intBitsToFloat(scene.data()[(corner * HdScene.CORNER_SIZE) + index]);
    }

    private int material(int corner) {
        return scene.data()[(corner * HdScene.CORNER_SIZE) + 7];
    }

    private void assertCorner(int corner, float x, float y, float z) {
        assertEquals(x, number(corner, 0), "x of corner " + corner);
        assertEquals(y, number(corner, 1), "y of corner " + corner);
        assertEquals(z, number(corner, 2), "z of corner " + corner);
    }

    private void assertTexture(int corner, float u, float v) {
        assertEquals(u, number(corner, 3) / number(corner, 5), 1e-5f, "u of corner " + corner);
        assertEquals(v, number(corner, 4) / number(corner, 5), 1e-5f, "v of corner " + corner);
    }

}
