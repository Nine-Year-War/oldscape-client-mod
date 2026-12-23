import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Finished models of players are kept, because most look the same from one frame to the next.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class PlayerLookTest {

    private static final int BLACK_SCIMITAR = 1327;
    private static final int RUNE_SCIMITAR = 1333;
    private static final int HARDLEATHER_BODY = 1131;
    private static final int ZAMORAK_ROBE = 1035;

    private static TestClient client;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient());
    }

    private static PlayerEntity wearing(int weapon, int body) {
        PlayerEntity player = new PlayerEntity();
        byte[] looks = TestClient.looks(new int[]{0, 0, 0, 512 + weapon, 512 + body, 0, 256 + 26, 256 + 36, 256, 256 + 33, 256 + 42, 256 + 10}, 808);
        player.read(new Buffer(looks));
        return player;
    }

    /**
     * The colours and corners of the player as drawn.
     */
    private static int[] draw(PlayerEntity player) throws IOException {
        for (int i = 0; i < 1000; i++) {
            Model model = player.getSequencedModel();
            if (model != null) {
                int[] shape = Arrays.copyOf(model.faceColorA, model.faceCount + model.vertexCount);
                System.arraycopy(model.vertexY, 0, shape, model.faceCount, model.vertexCount);
                return shape;
            }
            client.tick(); // brings the models from the cache
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
        }
        throw new AssertionError("the models did not load");
    }

    /**
     * These two once had the same number in the list of finished models.
     */
    @Test
    void differentClothesLookDifferent() throws IOException {
        PlayerEntity one = wearing(BLACK_SCIMITAR, HARDLEATHER_BODY);
        PlayerEntity other = wearing(RUNE_SCIMITAR, ZAMORAK_ROBE);
        int[] oneAlone = draw(one);
        PlayerEntity.modelCache.clear();
        int[] otherAlone = draw(other);
        assertFalse(Arrays.equals(oneAlone, otherAlone));

        assertArrayEquals(oneAlone, draw(one));
        assertArrayEquals(otherAlone, draw(other));
    }

    @Test
    void theSameClothesShareAModel() throws IOException {
        draw(wearing(BLACK_SCIMITAR, HARDLEATHER_BODY));
        int before = PlayerEntity.modelCache.size();
        draw(wearing(BLACK_SCIMITAR, HARDLEATHER_BODY));

        assertTrue(before > 0);
        assertTrue(PlayerEntity.modelCache.size() == before);
    }

}
