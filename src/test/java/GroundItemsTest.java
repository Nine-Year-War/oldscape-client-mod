import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Items on the ground, in the whole client.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class GroundItemsTest {

    private static final int COINS = 995;
    private static final int LOGS = 1511;
    /**
     * A tile next to the player, within the eight by eight tiles from 48, 48.
     */
    private static final int X = 51;
    private static final int Z = 52;

    private static TestClient client;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient());
    }

    @BeforeEach
    void enter() throws Exception {
        client.enter();
        client.receive(PacketIn.ZONE_BASE, new PacketWriter().p1c(48).p1c(48));
    }

    private static void drop(int item, int count) {
        client.receive(PacketIn.OBJ_ADD, new PacketWriter().p2lea(item).p2(count).p1(((X - 48) << 4) | (Z - 48)));
    }

    private static ObjEntity top() {
        return (ObjEntity) client.scene.levelTiles[0][X][Z].objStack.topObj;
    }

    /**
     * The noted item with this name.
     */
    private static int note(String name) {
        for (int id = 0; id < ObjType.count; id++) {
            ObjType type = ObjType.get(id);
            if (name.equals(type.name) && (type.certificateID != -1)) {
                return id;
            }
        }
        throw new AssertionError(name);
    }

    /**
     * 2,500 noted new crystal bows are worth 2,250,000,000 coins, more than fits into an int.
     */
    @Test
    void theMostValuableItemsLieOnTop() {
        int bow = note("New crystal bow");
        assertEquals(900_000, ObjType.get(bow).cost);

        drop(bow, 2500);
        assertEquals(bow, top().id);

        drop(COINS, 60_000);
        assertEquals(bow, top().id);
        assertTrue(client.ingame);
    }

    /**
     * Each one brings its own lines to the menu.
     */
    @Test
    void anyNumberOfItemsCanBePointedAt() throws IOException {
        for (int i = 0; i < 300; i++) {
            drop(LOGS, 1);
        }

        client.play(60); // until the camera stands still
        client.projectFromGround((X << 7) + 64, 0, (Z << 7) + 64);
        int middleX = client.projectX + 4;
        int middleY = client.projectY + 4;

        int most = 0;
        for (int dy = -12; dy <= 12; dy += 4) {
            for (int dx = -12; dx <= 12; dx += 4) {
                client.mouseX = middleX + dx;
                client.mouseY = middleY + dy;
                client.play(1);
                most = Math.max(most, client.menuSize);
            }
        }
        assertEquals(client.menuOption.length, most, "no position with all of them");
    }

}
