import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverheadLayoutTest {

    /**
     * Measured from the cache's bold chat font: descenders plus the drop shadow reach 4 rows below
     * the baseline.
     */
    private static final int TEXT_BELOW_BASELINE = 4;

    @Test
    void chatClearsTheHealthBarWithAGap() {
        for (int d = 0; d <= 20; d++) {
            int chatY = 200;
            int barAnchor = chatY - d;
            int y = OverheadLayout.chatYWithHealthBar(chatY, barAnchor, OverheadLayout.NONE);

            int barTop = barAnchor + OverheadLayout.BAR_TOP_OFFSET;
            assertTrue((y + TEXT_BELOW_BASELINE) < (barTop - 1), "d=" + d + ": text must end above the bar with a clear row");
        }
    }

    @Test
    void chatClearsHeadIconsToo() {
        int iconsTop = 150;
        int y = OverheadLayout.chatYWithHealthBar(200, 195, iconsTop);

        assertEquals(iconsTop - OverheadLayout.CHAT_BAR_GAP, y);
        assertTrue((y + TEXT_BELOW_BASELINE) < iconsTop);
    }

    @Test
    void neverMovesChatDown() {
        // Already well above the bar (for example a very tall model): leave it.
        assertEquals(100, OverheadLayout.chatYWithHealthBar(100, 195, OverheadLayout.NONE));
    }

}
