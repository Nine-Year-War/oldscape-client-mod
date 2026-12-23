import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pace of the game in HD mode: 50 ticks a second on any display, and even movement between them.
 */
class FrameClockTest {

    private static final long MS = 1_000_000L;
    private static final long TICK = 20 * MS;
    private static final long SECOND = 1000 * MS;

    @ParameterizedTest
    @ValueSource(ints = {30, 50, 60, 75, 120, 144, 240, 360})
    void theGameRunsAtItsOwnPaceOnAnyDisplay(int rate) {
        long period = SECOND / rate;
        FrameClock clock = new FrameClock();
        long start = 12345 * MS;
        clock.start(start);
        Random random = new Random(rate);
        int ticks = 0;
        long frames = 60L * rate;
        for (long frame = 1; frame <= frames; frame++) {
            // The loop never wakes up exactly on time.
            long now = start + (frame * period) + random.nextLong(period / 5);
            ticks += clock.nextFrame(now, period, TICK);
        }
        assertEquals(60 * 50, ticks, 1, "ticks in a minute");
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 60, 75, 120, 144})
    void movementIsEvenThoughTheLoopIsNot(int rate) {
        long period = SECOND / rate;
        FrameClock clock = new FrameClock();
        clock.start(0);
        Random random = new Random(1);
        double shown = 0;
        int ticks = 0;
        for (int frame = 1; frame < 2000; frame++) {
            long now = (frame * period) + (long) (random.nextGaussian() * (period / 20.0));
            ticks += clock.nextFrame(now, period, TICK);
            double position = ticks + clock.fraction();
            if (frame > 1) {
                double step = (position - shown) * TICK;
                assertEquals(period, step, period * 0.03, "movement in frame " + frame);
            }
            shown = position;
        }
    }

    @Test
    void theFractionIsAlwaysBetweenTheTwoTicks() {
        // Also when frames follow each other at once, or come much too late.
        FrameClock clock = new FrameClock();
        clock.start(0);
        Random random = new Random(2);
        long now = 0;
        for (int frame = 0; frame < 5000; frame++) {
            now += random.nextLong((frame % 100 == 0) ? (SECOND / 2) : (30 * MS));
            clock.nextFrame(now, 16 * MS, TICK);
            assertTrue((clock.fraction() >= 0) && (clock.fraction() <= 1), "fraction " + clock.fraction());
        }
    }

    @Test
    void afterADelayTheGameCatchesUpInSteps() {
        FrameClock clock = new FrameClock();
        clock.start(0);
        long now = SECOND; // 50 ticks late
        int total = clock.nextFrame(now, 16 * MS, TICK);
        assertEquals(FrameClock.MAX_TICKS_PER_FRAME, total);
        assertEquals(1, clock.fraction(), "still behind");
        for (int frame = 0; frame < 10; frame++) {
            now += 16 * MS;
            total += clock.nextFrame(now, 16 * MS, TICK);
        }
        assertEquals(now / TICK, total, 1);
    }

    @Test
    void aLongPauseIsNotReplayed() {
        // Such as a laptop that slept for an hour.
        FrameClock clock = new FrameClock();
        clock.start(0);
        long now = 3600 * SECOND;
        int total = 0;
        for (int frame = 0; frame < 100; frame++) {
            total += clock.nextFrame(now, 16 * MS, TICK);
            now += 16 * MS;
        }
        assertEquals(FrameClock.MAX_TICKS_BEHIND + ((100 * 16) / 20), total, 2);
    }

}
