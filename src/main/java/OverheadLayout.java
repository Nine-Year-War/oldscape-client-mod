/**
 * Where overhead chat goes relative to the other things drawn above an entity's head.
 *
 * <p>Chat is anchored at the top of the head ({@code entity.height}). The health bar and head
 * icons are anchored 15 units higher, which at normal zoom is only a few pixels, so without help
 * the text is drawn on top of them. While the health bar is showing, chat is moved up to clear the
 * bar and any head icons; otherwise it stays where it always was.
 *
 * <p>All values are screen y coordinates (larger is lower), so the result holds at any zoom and
 * camera angle.
 */
final class OverheadLayout {

    /**
     * Rows between the chat baseline and the top of whatever it must clear. The bold chat font's
     * descenders reach 3 rows below the baseline and its shadow one more, so 6 leaves one clear row.
     */
    static final int CHAT_BAR_GAP = 6;

    /**
     * The health bar's top row, relative to its anchor ({@code entity.height + 15}).
     */
    static final int BAR_TOP_OFFSET = -3;

    /**
     * How far {@code draw2DEntityElements} moves the baseline down for the wave, wave2 and shake
     * chat effects.
     */
    static final int EFFECT_BASELINE_SHIFT = 5;

    /**
     * Means "nothing drawn above the head".
     */
    static final int NONE = Integer.MAX_VALUE;

    private OverheadLayout() {
    }

    /**
     * Returns the chat baseline to use while the health bar is showing.
     *
     * @param chatY      the chat baseline from projecting the top of the head.
     * @param barAnchorY the health bar anchor's screen y.
     * @param iconsTop   the top row of the highest head icon or hint arrow drawn for this entity,
     *                   or {@link #NONE}.
     */
    static int chatYWithHealthBar(int chatY, int barAnchorY, int iconsTop) {
        return chatYWithHealthBar(chatY, barAnchorY, iconsTop, 0);
    }

    /**
     * As {@link #chatYWithHealthBar(int, int, int)}, for text whose effect reaches
     * {@code effectBelow} rows further down than plain text (see {@link #effectExtentBelow}).
     */
    static int chatYWithHealthBar(int chatY, int barAnchorY, int iconsTop, int effectBelow) {
        int gap = CHAT_BAR_GAP + effectBelow;
        int y = Math.min(chatY, (barAnchorY + BAR_TOP_OFFSET) - gap);
        if (iconsTop != NONE) {
            y = Math.min(y, iconsTop - gap);
        }
        return y;
    }

    /**
     * How many rows further down than plain text a chat effect can reach, counting the baseline
     * shift: wave and wave2 move glyphs up to 5 rows, shake up to 7.
     *
     * @param chatStyle 0 plain, 1 wave, 2 wave2, 3 shake, 4 scroll, 5 slide (scroll and slide are
     *                  clipped to the plain text's rows).
     */
    static int effectExtentBelow(int chatStyle) {
        return switch (chatStyle) {
            case 1, 2 -> EFFECT_BASELINE_SHIFT + 5;
            case 3 -> EFFECT_BASELINE_SHIFT + 7;
            default -> 0;
        };
    }

}
