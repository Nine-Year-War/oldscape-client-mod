/**
 * Values part of the way between two ticks, for moving things smoothly in HD mode.
 */
final class Between {

    /**
     * Anything that moves a whole tile or more in one tick did not walk there, so it is not shown on
     * the way.
     */
    private static final int JUMP = 128;

    private Between() {
    }

    /**
     * @param fraction 0 for {@code from}, 1 for {@code to}.
     */
    static double value(double from, double to, double fraction) {
        return from + ((to - from) * fraction);
    }

    static double position(int from, int to, double fraction) {
        return (Math.abs(to - from) >= JUMP) ? to : value(from, to, fraction);
    }

    /**
     * Between two angles in 2048ths of a turn, going the short way round. May end up just outside 0 to
     * 2047.
     */
    static double angle(int from, int to, double fraction) {
        int turn = ((to - from + 1024) & 2047) - 1024;
        return to - (turn * (1 - fraction));
    }

}
