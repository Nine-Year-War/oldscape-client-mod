import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The objects of the world, such as trees, walls and roofs.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class LocTypeTest {

    private static TestClient client;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient());
    }

    @BeforeEach
    void forgetModels() {
        LocType.modelCacheDynamic.clear();
    }

    private static Model model(int id, int kind) throws IOException {
        for (int model : LocType.get(id).modelIDs) {
            try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(client.filestores[1].read(model)))) {
                Model.unpack(in.readAllBytes(), model);
            }
        }
        return LocType.get(id).getModel(kind, 0, 0, 0, 0, 0, -1);
    }

    /**
     * Roof 11971 has ten shapes. The ninth once had the same number as the first of roof 11972.
     */
    @Test
    void anObjectWithManyShapesIsNotTakenForTheNextOne() throws IOException {
        int[] alone = model(11972, 18).vertexX.clone();
        forgetModels();
        for (int kind = 12; kind <= 21; kind++) {
            model(11971, kind);
        }

        assertArrayEquals(alone, model(11972, 18).vertexX);
    }

    @Test
    void anUnknownObjectIsLoggedOnce() {
        List<String> log = LogReader.during(() -> {
            assertEquals(0, LocType.get(LocType.count).index);
            LocType.get(LocType.count);
        });
        assertEquals(List.of("Unknown object: " + LocType.count), log);
    }

    /**
     * These steps are deeper than any other object.
     */
    @Test
    void theDeepestObjectIsDrawn() throws IOException {
        Model steps = model(1761, 10);
        int[] pixels = new int[512 * 334];
        Draw2D.bind(pixels, 512, 334);
        Draw3D.init3D(512, 334);
        steps.draw(0, 0, 65536, 0, 65536, 0, 0, 2500, 0);

        assertTrue(Arrays.stream(pixels).filter(pixel -> pixel != 0).count() > 1000);
    }

}
