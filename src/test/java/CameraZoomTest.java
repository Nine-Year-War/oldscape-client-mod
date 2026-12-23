import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Zooming with the mouse wheel, driven through {@link GameShell}'s real mouse handling.
 */
class CameraZoomTest {

    private Game game;

    @BeforeEach
    void setUp() {
        System.setProperty("java.awt.headless", "true");
        game = new Game();
        game.screenWidth = 765;
        game.screenHeight = 503;
        game.setSize(765, 503);
        moveTo(256, 160);
    }

    @Test
    void theWheelZoomsInAndOut() {
        wheel(-1);
        tick();
        assertEquals(-1, game.cameraZoomTarget);
        wheel(3);
        tick();
        assertEquals(2, game.cameraZoomTarget);
        tick();
        assertEquals(2, game.cameraZoomTarget, "one turn counts once");
    }

    @Test
    void zoomStopsAtItsLimitsAndGetsBackToExactlyNormal() {
        wheel(100);
        settle();
        assertEquals(Game.MAX_CAMERA_ZOOM, game.cameraZoom);
        for (int i = 0; i < Game.MAX_CAMERA_ZOOM; i++) {
            wheel(-1);
            tick();
        }
        settle();
        assertEquals(0, game.cameraZoom);
        wheel(-100);
        settle();
        assertEquals(Game.MIN_CAMERA_ZOOM, game.cameraZoom);
    }

    @Test
    void theCameraGlidesToTheNewDistance() {
        wheel(4);
        double last = 0;
        int ticks = 0;
        while (game.cameraZoom != 4) {
            tick();
            assertTrue((game.cameraZoom > last) && (game.cameraZoom <= 4));
            last = game.cameraZoom;
            ticks++;
        }
        assertTrue((ticks > 5) && (ticks < 40), "ticks: " + ticks);
    }

    @Test
    void withoutZoomTheDistanceIsTheOriginalOne() {
        for (int pitch = 128; pitch <= 383; pitch++) {
            assertEquals(600 + (pitch * 3), Game.cameraDistance(pitch, 0));
            assertTrue(Game.cameraDistance(pitch, Game.MIN_CAMERA_ZOOM) > 400);
        }
        // 984 at the lowest angle: a tenth further, and a tenth of the result closer.
        assertEquals(1082, Game.cameraDistance(128, 1));
        assertEquals(895, Game.cameraDistance(128, -1));
    }

    @Test
    void onlyTheSceneZooms() {
        for (int[] point : new int[][]{{600, 300}, {200, 400}, {4, 100}, {516, 100}, {600, 80}}) {
            moveTo(point[0], point[1]);
            wheel(2);
            tick();
            assertEquals(0, game.cameraZoomTarget, "wheel at " + point[0] + "," + point[1]);
        }
        moveTo(256, 160);
        tick();
        assertEquals(0, game.cameraZoomTarget, "turns made elsewhere are not saved up");
    }

    @Test
    void anOpenInterfaceOrMenuOrACutsceneKeepsTheZoom() {
        game.viewportInterfaceID = 5292;
        wheel(1);
        tick();
        game.viewportInterfaceID = -1;
        game.menuVisible = true;
        wheel(1);
        tick();
        game.menuVisible = false;
        game.cutscene = true;
        wheel(1);
        tick();
        assertEquals(0, game.cameraZoomTarget);
    }

    @Test
    void sidewaysScrollingDoesNotZoom() {
        game.mouseWheelMoved(wheelEvent(2, InputEvent.SHIFT_DOWN_MASK));
        tick();
        assertEquals(0, game.cameraZoomTarget);
    }

    @Test
    void theCameraMayBeOverThePlayersTileOrOutsideTheMap() {
        game.levelTileFlags = new byte[4][104][104];
        Game.localPlayer = new PlayerEntity();
        Game.localPlayer.x = (50 * 128) + 64;
        Game.localPlayer.z = (50 * 128) + 64;
        game.cameraPitch = 128;
        for (int dx = -60; dx <= 60; dx++) {
            for (int dz = -60; dz <= 60; dz++) {
                game.cameraX = Game.localPlayer.x + (dx * 128);
                game.cameraZ = Game.localPlayer.z + (dz * 128);
                assertEquals(3, game.getTopLevel());
            }
        }
        game.levelTileFlags[0][50][50] = 4; // under a roof
        game.cameraX = Game.localPlayer.x;
        game.cameraZ = Game.localPlayer.z;
        assertEquals(0, game.getTopLevel());
    }

    private void moveTo(int x, int y) {
        game.mouseMoved(new MouseEvent(game, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
    }

    private void wheel(double clicks) {
        game.mouseWheelMoved(wheelEvent(clicks, 0));
    }

    private MouseWheelEvent wheelEvent(double clicks, int modifiers) {
        return new MouseWheelEvent(game, MouseEvent.MOUSE_WHEEL, 0, modifiers, game.mouseX, game.mouseY, 0, 0, 0, false,
            MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, (int) clicks, clicks);
    }

    private void tick() {
        game.readInput();
        game.updateZoom();
    }

    private void settle() {
        for (int i = 0; i < 100; i++) {
            tick();
        }
    }

}
