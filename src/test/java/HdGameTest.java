import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * HD mode may only change how the game looks. This plays the same stretch of the game in both modes,
 * with real maps, people walking about and somebody clicking, typing and turning the camera, and
 * compares everything the client knows and sends. Needs a cache, like {@link CacheDataTest}.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class HdGameTest {

    private static final int TICKS = 500;

    /**
     * What may differ between the modes and from frame to frame: where things are on screen.
     */
    private static final Set<String> PICTURE = Set.of(
        // The exact camera that HD draws from. The game's own camera has to stay the same.
        "exactCameraX", "exactCameraY", "exactCameraZ", "exactCameraPitch", "exactCameraYaw",
        // Where the last thing projected onto the screen ended up, and the overhead chats.
        "projectX", "projectY",
        "chatCount", "chats[]", "chatX", "chatY", "chatWidth", "chatHeight", "chatColors", "chatStyles", "chatTimers",
        // Which entity was drawn on a tile, so that a second one there is not.
        "occupiedCycle", "tileLastOccupiedCycle[]",
        // How tall an entity was when it was last drawn, to tell whether a wall hides it.
        "minY",
        // Where scrolling textures have got to.
        "textureBuffer");

    @BeforeAll
    static void load() throws IOException {
        System.setProperty("java.awt.headless", "true");
        TestWorld.load();
    }

    @Test
    void clicksAndMenusAreTheSameInBothModes() throws Exception {
        Play ld = new Play(false, true);
        ld.run(TICKS);
        Play hd = new Play(true, true);
        hd.run(TICKS);

        for (int tick = 0; tick < TICKS; tick++) {
            assertEquals(ld.menus.get(tick), hd.menus.get(tick), "what is under the mouse in tick " + tick);
        }
        assertEquals(ld.actions, hd.actions, "what was clicked on");
        assertArrayEquals(ld.sent.toByteArray(), hd.sent.toByteArray(), "what the server gets");
        assertEquals(List.of(), changesToTheGame(ld.state(), hd.state()));

        // Make sure there was something to compare.
        assertTrue(new TreeSet<>(ld.menus).size() > 150, "different menus: " + new TreeSet<>(ld.menus).size());
        assertTrue(ld.actions.size() > 20, "clicks: " + ld.actions);
        assertTrue(ld.actions.stream().distinct().count() > 5, "different things clicked on: " + ld.actions);
        assertTrue(ld.sent.size() > 500, "bytes sent: " + ld.sent.size());
    }

    @Test
    void itDoesNotMatterWhenFramesAreDrawn() throws Exception {
        // Nobody touches the mouse here. In HD the first frame after a tick shows the game somewhere on
        // its way to that tick, and the mouse finds what is on the screen then.
        Play ld = new Play(false, false);
        ld.run(TICKS);
        Play hd = new Play(true, false);
        hd.framesAnyTime = true;
        hd.run(TICKS);

        assertArrayEquals(ld.sent.toByteArray(), hd.sent.toByteArray(), "what the server gets");
        assertEquals(List.of(), changesToTheGame(ld.state(), hd.state()));
    }

    @Test
    void framesBetweenTicksOnlyChangeThePicture() throws Exception {
        Play play = new Play(true, true);
        play.framesAnyTime = true;
        play.checkFrames = true;
        play.run(150);

        assertEquals(Set.of(), play.changedBetweenTicks);
    }

    @Test
    void drawingAMomentAgainGivesTheSamePicture() throws Exception {
        // Nothing a frame leaves behind may show in the next. (After overhead chat that slides into view,
        // models near the top and bottom of the screen used to be missing from the next frame.)
        Play play = new Play(true, true);
        play.framesAnyTime = true;
        play.checkRepeats = true;
        play.run(TICKS);

        assertEquals(List.of(), play.changedWhenRepeated);
    }

    /**
     * Differences between two states apart from {@link #PICTURE}.
     */
    private static List<String> changesToTheGame(Map<String, Object> before, Map<String, Object> after) {
        return GameState.differences(before, after).stream()
            .filter(line -> {
                String name = line.substring(0, line.indexOf(':')).replaceAll("\\[\\d+]", "[]");
                return !PICTURE.contains(name.substring(name.lastIndexOf('.') + 1));
            })
            .toList();
    }

    /**
     * A stretch of the game in Lumbridge. Everything random in it is the same every time.
     */
    private static final class Play {

        final List<String> menus = new ArrayList<>();
        final List<String> actions = new ArrayList<>();
        final ByteArrayOutputStream sent = new ByteArrayOutputStream();
        final Set<String> changedBetweenTicks = new TreeSet<>();
        final List<String> changedWhenRepeated = new ArrayList<>();
        boolean framesAnyTime;
        boolean checkFrames;
        boolean checkRepeats;

        private final boolean hd;
        private final boolean mouse;
        private final Game game;
        private final HdFrame picture = new HdFrame(765, 503);
        private final List<PathingEntity> crowd = new ArrayList<>();
        private final Random random = new Random(3);
        private final Random frames = new Random(4);

        Play(boolean hd, boolean mouse) throws Exception {
            this.hd = hd;
            this.mouse = mouse;
            Game.loopCycle = 1000;
            Scene.takingInput = false;
            Scene.clickTileX = -1;
            Scene.clickTileZ = -1;

            game = new Game() {
                @Override
                public void drawGame() {
                    // The rest of the window is drawn in the same way in both modes.
                    drawScene();
                    delta = 0;
                }

                @Override
                public void useMenuOption(int option) {
                    actions.add(menuOption[option]);
                    super.useMenuOption(option);
                }
            };
            game.screenWidth = 765;
            game.screenHeight = 503;
            game.setSize(765, 503);
            game.out.random = new IsaacRandom(new int[4]);
            game.mouseRecorder = new MouseRecorder(game);
            game.minimapLevel = 0;
            game.ingame = true;
            set("hdFrame", picture);
            if (hd) {
                set("display", new NoDisplay());
            }

            TestWorld world = new TestWorld(game, 50, 50);
            crowd.add(Game.localPlayer);
            for (int i = 0; i < 4; i++) {
                crowd.add(world.addPlayer(i, 49 + i, 54));
            }
            // Men, a chicken, a goblin, a rat, a dragon as large as five tiles...
            int[] types = {1, 0, 41, 50, 9, 81, 3, 78};
            for (int i = 0; i < types.length; i++) {
                crowd.add(world.addNpc(i, types[i], 47 + ((i % 4) * 3), 48 + ((i / 4) * 8)));
            }
        }

        private void set(String field, Object value) throws ReflectiveOperationException {
            Field declared = GameShell.class.getDeclaredField(field);
            declared.setAccessible(true);
            declared.set(game, value);
        }

        /**
         * What was recorded for the graphics card to draw.
         */
        private int[] world() {
            HdScene scene = picture.scene();
            return Arrays.copyOf(scene.data(), scene.cornerCount() * HdScene.CORNER_SIZE);
        }

        Map<String, Object> state() throws IllegalAccessException {
            Map<String, Object> state = GameState.of(game);
            state.remove("game.display"); // the mode itself
            state.remove("game.tickFraction");
            state.remove("game.drawCycle");
            state.keySet().removeIf(name -> name.startsWith("game.this$"));
            return state;
        }

        void run(int ticks) throws Exception {
            for (int tick = 0; tick < ticks; tick++) {
                if ((tick % 30) == 0) {
                    updateFromServer(tick);
                }
                if (tick == (ticks / 2)) {
                    startCutscene();
                }
                if (tick == ((ticks * 2) / 3)) {
                    game.cutscene = false;
                }
                if (mouse) {
                    useMouse(tick);
                }
                useKeys();

                game.idleNetCycles = 0;
                game.tick();
                game.tickFraction = (hd && framesAnyTime) ? frames.nextDouble() : 1;
                game.draw();

                StringBuilder menu = new StringBuilder();
                for (int i = 0; i < game.menuSize; i++) {
                    menu.append(game.menuOption[i]).append(' ').append(game.menuAction[i]).append(' ')
                        .append(game.menuParamA[i]).append(' ').append(game.menuParamB[i]).append(' ').append(game.menuParamC[i]).append(", ");
                }
                menus.add(menu + "ground " + Scene.clickTileX + " " + Scene.clickTileZ);

                if (checkRepeats) {
                    int[] world = world();
                    int[] picture = game.areaViewport.pixels.clone();
                    game.drawBetweenTicks();
                    if (!Arrays.equals(world, world())) {
                        changedWhenRepeated.add("the world in tick " + tick + ": " + world.length + ", " + world().length);
                    }
                    if (!Arrays.equals(picture, game.areaViewport.pixels)) {
                        changedWhenRepeated.add("the 2D picture in tick " + tick);
                    }
                }

                for (int frame = hd ? frames.nextInt(3) : 0; frame > 0; frame--) {
                    game.tickFraction = frames.nextDouble();
                    Map<String, Object> before = checkFrames ? state() : null;
                    game.drawBetweenTicks();
                    if (checkFrames) {
                        changedBetweenTicks.addAll(changesToTheGame(before, state()));
                    }
                }

                sent.write(game.out.data, 0, game.out.position);
                game.out.position = 0;
            }
        }

        /**
         * What the server would have changed: people take a step, fight, talk and cast spells.
         */
        private void updateFromServer(int tick) {
            int[] stepX = {-1, 0, 1, -1, 1, -1, 0, 1};
            int[] stepZ = {1, 1, 1, 0, 0, -1, -1, -1};
            for (PathingEntity entity : crowd) {
                int direction = random.nextInt(8);
                if ((Math.abs((entity.pathTileX[0] + stepX[direction]) - TestWorld.CENTER) < 9) && (Math.abs((entity.pathTileZ[0] + stepZ[direction]) - TestWorld.CENTER) < 9)) {
                    entity.step(random.nextInt(3) == 0, direction);
                }
                if (random.nextInt(4) == 0) {
                    entity.hit(random.nextInt(2), random.nextInt(9));
                    entity.combatCycle = Game.loopCycle + 300;
                    entity.health = random.nextInt(11);
                    entity.totalHealth = 10;
                }
                if (random.nextInt(4) == 0) {
                    entity.chat = "tick " + tick;
                    entity.chatStyle = random.nextInt(6);
                    entity.chatColor = random.nextInt(12);
                    entity.chatTimer = 150;
                }
                if (random.nextInt(6) == 0) {
                    entity.spotanimID = 90 + random.nextInt(10);
                    entity.spotanimFrame = 0;
                    entity.spotanimCycle = 0;
                    entity.spotanimLastCycle = Game.loopCycle;
                    entity.spotanimOffset = 50;
                }
                if (random.nextInt(6) == 0) {
                    entity.primarySeqID = 422; // a punch
                    entity.primarySeqFrame = 0;
                    entity.primarySeqCycle = 0;
                    entity.primarySeqDelay = 0;
                    entity.primarySeqLoop = 0;
                }
            }

            int fromX = 50 * 128;
            int fromZ = 50 * 128;
            int toX = 55 * 128;
            int toZ = 55 * 128;
            ProjectileEntity projectile = new ProjectileEntity(16, 124, Game.loopCycle + 5, Game.loopCycle + 60, 64, 0,
                game.getHeightmapY(0, fromX, fromZ) - 160, fromZ, fromX, 1 + random.nextInt(8), 91);
            projectile.updateVelocity(Game.loopCycle + 5, toZ, game.getHeightmapY(0, toX, toZ) - 124, toX);
            game.projectiles.pushBack(projectile);
            game.spotanims.pushBack(new SpotAnimEntity(0, Game.loopCycle, 10, 92, game.getHeightmapY(0, toX, toZ) - 50, toZ, toX));
        }

        private void startCutscene() {
            game.cutscene = true;
            game.cutsceneSrcLocalTileX = 45;
            game.cutsceneSrcLocalTileZ = 45;
            game.cutsceneSrcHeight = 600;
            game.cutsceneMoveSpeed = 2;
            game.cutsceneMoveAcceleration = 10;
            game.cutsceneDstLocalTileX = 54;
            game.cutsceneDstLocalTileZ = 54;
            game.cutsceneDstHeight = 100;
            game.cutsceneRotateSpeed = 2;
            game.cutsceneRotateAcceleration = 10;
        }

        private void useMouse(int tick) {
            int what = random.nextInt(20);
            boolean overScene = random.nextInt(10) < 8;
            int x = random.nextInt(overScene ? 512 : 765);
            int y = random.nextInt(overScene ? 334 : 503);

            if (what < 10) {
                game.mouseMoved(new MouseEvent(game, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
            }
            if (what < 4) {
                int button = (random.nextInt(3) == 0) ? MouseEvent.BUTTON3 : MouseEvent.BUTTON1;
                int down = (button == MouseEvent.BUTTON3) ? InputEvent.BUTTON3_DOWN_MASK : InputEvent.BUTTON1_DOWN_MASK;
                game.mousePressed(new MouseEvent(game, MouseEvent.MOUSE_PRESSED, 0, down, x, y, x, y, 1, false, button));
                game.lastMouseClickTime = tick * 20L; // the server is told how long ago the last click was
                game.mouseReleased(new MouseEvent(game, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false));
            }
            if (what == 10) {
                game.mouseWheelMoved(new MouseWheelEvent(game, MouseEvent.MOUSE_WHEEL, 0, 0, x, y, x, y, 0, false,
                    MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1, random.nextInt(5) - 2));
            }
        }

        private void useKeys() {
            int what = random.nextInt(40);
            if (what < 2) {
                key(KeyEvent.KEY_PRESSED, KeyEvent.VK_LEFT + random.nextInt(4), KeyEvent.CHAR_UNDEFINED);
            } else if (what < 4) {
                for (int arrow = KeyEvent.VK_LEFT; arrow <= KeyEvent.VK_DOWN; arrow++) {
                    key(KeyEvent.KEY_RELEASED, arrow, KeyEvent.CHAR_UNDEFINED);
                }
            } else if (what == 4) {
                for (char c : "\nhi\n".toCharArray()) {
                    key(KeyEvent.KEY_PRESSED, KeyEvent.getExtendedKeyCodeForChar(c), c);
                    key(KeyEvent.KEY_RELEASED, KeyEvent.getExtendedKeyCodeForChar(c), c);
                }
            }
        }

        private void key(int type, int code, char c) {
            KeyEvent event = new KeyEvent(game, type, 0, 0, code, c);
            if (type == KeyEvent.KEY_PRESSED) {
                game.keyPressed(event);
            } else {
                game.keyReleased(event);
            }
        }

    }

    /**
     * Nothing is shown here.
     */
    private static final class NoDisplay implements HdDisplay {

        @Override
        public Component component() {
            return null;
        }

        @Override
        public boolean present(HdFrame frame) {
            return true;
        }

        @Override
        public void close() {
        }

    }

}
