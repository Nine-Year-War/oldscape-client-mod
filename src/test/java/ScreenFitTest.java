import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenFitTest {

    @Test
    void sameSizeIsIdentity() {
        ScreenFit fit = ScreenFit.of(765, 503, 765, 503);

        assertEquals(new ScreenFit(0, 0, 765, 503, 765, 503), fit);
        assertTrue(fit.isWholeScale());
        assertEquals(0, fit.toSourceX(0));
        assertEquals(764, fit.toSourceX(764));
        assertEquals(502, fit.toSourceY(502));
    }

    @Test
    void doubleSizeIsWholeScaleAndMapsBack() {
        ScreenFit fit = ScreenFit.of(765, 503, 1530, 1006);

        assertEquals(new ScreenFit(0, 0, 1530, 1006, 765, 503), fit);
        assertTrue(fit.isWholeScale());
        assertEquals(100, fit.toSourceX(200));
        assertEquals(100, fit.toSourceX(201));
        assertEquals(764, fit.toSourceX(1529));
    }

    @Test
    void wideWindowGetsBarsLeftAndRight() {
        ScreenFit fit = ScreenFit.of(765, 503, 1920, 1006);

        assertEquals(1006, fit.height());
        assertEquals(1530, fit.width());
        assertEquals((1920 - 1530) / 2, fit.x());
        assertEquals(0, fit.y());
        assertFalse(fit.contains(fit.x() - 1, 500));
        assertTrue(fit.contains(fit.x(), 500));
        assertEquals(0, fit.toSourceX(fit.x()));
    }

    @Test
    void tallWindowGetsBarsTopAndBottom() {
        ScreenFit fit = ScreenFit.of(765, 503, 765, 800);

        assertEquals(765, fit.width());
        assertEquals(503, fit.height());
        assertEquals(0, fit.x());
        assertEquals((800 - 503) / 2, fit.y());
        assertTrue(fit.isWholeScale());
    }

    @Test
    void mapsToThePixelDrawnAtThatPoint() {
        // At 851/765 a window pixel's left edge can fall in the previous game pixel; its centre does not.
        ScreenFit fit = ScreenFit.of(765, 503, 851, 560);

        for (int windowX = 0; windowX < fit.width(); windowX++) {
            int expected = (int) Math.floor(((windowX + 0.5) * 765) / fit.width());
            assertEquals(expected, fit.toSourceX(windowX), "window x " + windowX);
        }
        assertEquals(-1, fit.toSourceX(-1));
    }

    @Test
    void fractionalScaleIsNotWhole() {
        ScreenFit fit = ScreenFit.of(765, 503, 1147, 754);

        assertFalse(fit.isWholeScale());
    }

    @Test
    void pointsOutsideTheImageMapOutsideTheGame() {
        ScreenFit fit = ScreenFit.of(765, 503, 1920, 1006);

        assertTrue(fit.toSourceX(0) < 0);
        assertTrue(fit.toSourceX(1919) >= 765);
    }

    @Test
    void emptyTargetFallsBackToSourceSize() {
        assertEquals(new ScreenFit(0, 0, 765, 503, 765, 503), ScreenFit.of(765, 503, 0, 0));
    }

}
