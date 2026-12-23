import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * What blocks the way, when objects come and go.
 */
class CollisionMapTest {

    /**
     * What stops somebody who walks on to a tile from the west: a wall there, an object, and ground that
     * cannot be walked on.
     */
    private static final int BLOCKS_FROM_WEST = 0x1280108;

    private final CollisionMap map = new CollisionMap(104, 104);

    CollisionMapTest() {
        for (int[] column : map.flags) {
            java.util.Arrays.fill(column, 0); // land everywhere
        }
    }

    @Test
    void waterStaysBlockedWhenAnObjectOnItIsTakenAway() {
        map.addSolid(50, 50);
        map.add(true, 1, 1, 50, 50, 0);
        map.remove(0, 1, 50, 50, 1, true);

        assertNotEquals(0, map.flags[50][50] & BLOCKS_FROM_WEST);
    }

    @Test
    void waterStaysBlockedWhenAWallNextToItIsTakenAway() {
        map.addSolid(49, 50);
        map.addWall(50, 50, 0, 0, true);
        map.remove(50, 50, 0, 0, true);

        assertNotEquals(0, map.flags[49][50] & BLOCKS_FROM_WEST);
        assertEquals(0, map.flags[50][50]);
    }

    @Test
    void aBridgeOverWaterCanBeWalkedOn() {
        map.addSolid(50, 50);
        map.removeSolid(50, 50);

        assertEquals(0, map.flags[50][50]);
    }

}
