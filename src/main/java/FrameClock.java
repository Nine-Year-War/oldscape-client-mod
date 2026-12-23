/**
 * Keeps the game running at its own pace in HD mode, whatever the pace of the display. For each frame
 * it works out how many ticks of the game are due, and how far the game then is between two ticks. All
 * times are in nanoseconds.
 */
final class FrameClock {

    /**
     * The most ticks to run for one frame. When further behind, the rest follow in the next frames.
     */
    static final int MAX_TICKS_PER_FRAME = 10;
    /**
     * How many ticks behind to catch up on. Any more are skipped.
     */
    static final int MAX_TICKS_BEHIND = 100;

    private long frameTime;
    /**
     * The part of the time up to {@link #frameTime} that the game has not run yet.
     */
    private long behind;
    private double fraction = 1;

    void start(long now) {
        frameTime = now;
        behind = 0;
    }

    /**
     * Starts the next frame.
     *
     * @param now    the current time.
     * @param period the time between two frames of the display.
     * @param tick   the length of a game tick.
     * @return how many ticks to run before drawing it.
     */
    int nextFrame(long now, long period, long tick) {
        // The display shows frames at an even pace, but the code that draws them does not run at an
        // even pace. Moving everything by one full period per frame, and only slowly correcting the
        // difference with the clock, keeps movement from shaking. After a delay, go by the clock.
        long expected = frameTime + period;
        long late = now - expected;
        long time = (Math.abs(late) < (period / 4)) ? (expected + (late / 10)) : Math.max(now, frameTime);

        behind = Math.min(behind + (time - frameTime), MAX_TICKS_BEHIND * tick);
        frameTime = time;

        int ticks = (int) Math.min(behind / tick, MAX_TICKS_PER_FRAME);
        behind -= ticks * tick;
        fraction = Math.min(1.0, (double) behind / tick);
        return ticks;
    }

    /**
     * How far the game is from the last tick to the next one at this frame, from 0 to 1.
     */
    double fraction() {
        return fraction;
    }

}
