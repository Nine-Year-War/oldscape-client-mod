import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Where HD mode shows things that are on their way from one tick to the next.
 */
class BetweenTest {

    @Test
    void movesInAStraightLine() {
        assertEquals(100, Between.position(100, 108, 0));
        assertEquals(102, Between.position(100, 108, 0.25));
        assertEquals(108, Between.position(100, 108, 1));
        assertEquals(-3, Between.value(-1, -5, 0.5));
    }

    @Test
    void aTeleportIsNotShownOnTheWay() {
        for (double fraction : new double[]{0, 0.5, 1}) {
            assertEquals(1128, Between.position(1000, 1128, fraction), "a whole tile in one tick");
            assertEquals(0, Between.position(6000, 0, fraction));
        }
        assertEquals(1063.5, Between.position(1000, 1127, 0.5), "just under a tile");
    }

    @Test
    void turnsTheShortWayRound() {
        assertEquals(100, Between.angle(90, 110, 0.5));
        // Across north, where angles go from 2047 to 0.
        assertEquals(0, Between.angle(2040, 8, 0.5) % 2048);
        assertEquals(0, Between.angle(8, 2040, 0.5) % 2048);
        for (int from = 0; from < 2048; from += 37) {
            for (int to = 0; to < 2048; to += 41) {
                double middle = Between.angle(from, to, 0.5);
                double left = Math.abs((((to - middle) + 1024 + 4096) % 2048) - 1024);
                assertEquals(true, left <= 512, "half of a turn from " + from + " to " + to + " leaves " + left);
                assertEquals(to, Between.angle(from, to, 1), "the end of a turn");
                assertEquals(0, ((Between.angle(from, to, 0) - from) + 4096) % 2048, 1e-9, "the start of a turn");
            }
        }
    }

}
