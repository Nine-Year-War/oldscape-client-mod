import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sound.midi.MidiSystem;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Checks against real cache data, which this repository does not contain. Runs when the
 * {@code rs317.cacheDir} system property names a folder holding {@code 317/} and/or {@code 377/}
 * caches (the build sets it to Apollo's {@code data/fs} when that exists); skipped otherwise.
 *
 * <p>The overlay checks drive the real {@link Game#draw2DEntityElements()} and
 * {@code drawChats()} code and compare pixels, so they catch layout regressions that unit tests of
 * the arithmetic would miss.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class CacheDataTest {

    private static final int BG = 0x123456;
    private static final int[] PITCHES = {128, 256, 383};
    private static final int[] DISTANCES = {350, 600, 900, 1400, 2200, 3200};
    /**
     * Rows "jumpy grape" covers around its baseline in the bold font, shadow included.
     */
    private static final int TEXT_TOP = -7;
    private static final int TEXT_BOTTOM = 4;

    @BeforeAll
    static void headless() {
        System.setProperty("java.awt.headless", "true");
    }

    // ---- head icons ------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void everyMappedHeadIconLoads(String revision) throws IOException {
        Cache cache = Cache.open(revision);
        Image24[] slots = HeadIcons.loadSlots(cache.media);

        // skull, multi-combat, hint arrows, the three protection prayers, missiles + magic
        for (int slot : new int[]{0, 1, 2, 3, 4, 5, 7, 8}) {
            assertNotNull(slots[slot], revision + " cache, head icon slot " + slot);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void everyNpcHeadIconHasASprite(String revision) throws IOException {
        Cache cache = Cache.open(revision);
        Image24[] npcIcons = HeadIcons.loadNpcIcons(cache.media, HeadIcons.loadSlots(cache.media));
        NPCType.unpack(new FileArchive(cache.archive(2)));

        int checked = 0;
        for (int id = 0; id < NPCType.count; id++) {
            NPCType type = NPCType.get(id);
            if ((type != null) && (type.headicon >= 0)) {
                assertNotNull(npcIcons[type.headicon], revision + " cache, NPC " + id + " (" + type.name + ") head icon " + type.headicon);
                checked++;
            }
        }
        assertTrue(checked > 0, "expected some NPCs with head icons (the Kalphite Queen has one)");
    }

    /**
     * The server sends the six overhead prayers on these head icon bits (Retribution, Smite and
     * Redemption have no 317 bit, so they use 6, 1 and 2), and the 377 cache has their sprites in
     * this order in {@code headicons_prayer}.
     */
    private static final int[][] PRAYER_BIT_TO_SPRITE = {
        {3, 0}, // protect from melee
        {4, 1}, // protect from missiles
        {5, 2}, // protect from magic
        {6, 3}, // Retribution
        {1, 4}, // Smite
        {2, 5}, // Redemption
    };

    @org.junit.jupiter.api.Test
    void everyOverheadPrayerBitDrawsItsOwnSpriteOnThe377Cache() throws IOException {
        Cache cache = Cache.open("377");
        Image24[] slots = HeadIcons.loadSlots(cache.media);
        Image24[] player = HeadIcons.loadPlayerSlots(cache.media, slots);

        for (int[] bitAndSprite : PRAYER_BIT_TO_SPRITE) {
            Image24 expected = new Image24(cache.media, "headicons_prayer", bitAndSprite[1]);
            assertSameSprite(expected, player[bitAndSprite[0]], "player head icon bit " + bitAndSprite[0]);
        }
        // Hint arrows and the multi-combat icon still use the shared slots.
        assertSameSprite(new Image24(cache.media, "overlay_multiway", 0), slots[1], "multi-combat icon (slot 1)");
        assertSameSprite(new Image24(cache.media, "headicons_hint", 0), slots[2], "NPC hint arrow (slot 2)");
        assertSameSprite(new Image24(cache.media, "headicons_hint", 1), slots[7], "player hint arrow (slot 7)");
    }

    @org.junit.jupiter.api.Test
    void playersUseTheSharedSlotsOnThe317Cache() throws IOException {
        Cache cache = Cache.open("317");
        Image24[] slots = HeadIcons.loadSlots(cache.media);

        assertSame(slots, HeadIcons.loadPlayerSlots(cache.media, slots));
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void eachPrayerBitShowsAnIconAboveAPlayer(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        overlay.camera(256, 900);
        assertEquals(0, count(overlay.iconAndBarMasks(0)[0]), "no head icon bits: nothing drawn");
        int[] bits = revision.equals("377") ? new int[]{3, 4, 5, 6, 1, 2} : new int[]{3, 4, 5};
        for (int bit : bits) {
            assertTrue(count(overlay.iconAndBarMasks(1 << bit)[0]) > 100, revision + " cache, head icon bit " + bit + " draws an icon");
        }
    }

    /**
     * Some colours in the cache have a digit too many, such as 0xf342e10. The top byte of a pixel says how
     * much of the world shows through it in HD mode, so it must not come from there.
     */
    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void interfaceColoursAreSolid(String revision) throws IOException {
        Cache cache = Cache.open(revision);
        IfType.instances = null;
        IfType.unpack(new FileArchive(cache.archive(3)), null, null);
        int checked = 0;
        for (IfType type : IfType.instances) {
            if (type != null) {
                assertEquals(0, (type.color | type.activeColor | type.hoverColor | type.activeHoverColor) >>> 24, revision + " cache, interface " + type.id);
                checked++;
            }
        }
        assertTrue(checked > 10_000, checked + " interface parts");
    }

    private static void assertSameSprite(Image24 expected, Image24 actual, String what) {
        assertNotNull(actual, what);
        assertEquals(expected.width, actual.width, what + " width");
        assertEquals(expected.height, actual.height, what + " height");
        assertArrayEquals(expected.pixels, actual.pixels, what + " pixels");
    }

    private static int count(boolean[] mask) {
        int n = 0;
        for (boolean b : mask) {
            if (b) {
                n++;
            }
        }
        return n;
    }

    // ---- overhead chat ---------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void chatOutsideCombatStaysAtTheTopOfTheHead(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        for (int icons : new int[]{0, 8}) {
            for (int pitch : PITCHES) {
                for (int distance : DISTANCES) {
                    overlay.camera(pitch, distance);
                    Overlay.Result r = overlay.measure(false, icons);
                    int head = overlay.projectHead();
                    assertEquals(head + TEXT_TOP, r.chatTop, "chat top, " + overlay.where(icons));
                    assertEquals(head + TEXT_BOTTOM, r.chatBottom, "chat bottom, " + overlay.where(icons));
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void chatNeverOverlapsTheHealthBarOrHeadIcons(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        // none, protect from melee, skull + protect from melee
        for (int icons : new int[]{0, 8, 9}) {
            for (int pitch : PITCHES) {
                for (int distance : DISTANCES) {
                    overlay.camera(pitch, distance);
                    Overlay.Result r = overlay.measure(true, icons);
                    assertEquals(0, r.onBar, "chat pixels on the health bar, " + overlay.where(icons));
                    assertEquals(0, r.onIcons, "chat pixels on head icons, " + overlay.where(icons));
                    assertTrue(r.chatBottom < (r.barTop - 1), "a clear row above the bar, " + overlay.where(icons));
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void stackedHeadIconsGoUpwardsAndClearTheBar(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        for (int pitch : PITCHES) {
            for (int distance : DISTANCES) {
                overlay.camera(pitch, distance);
                boolean[][] skull = overlay.iconAndBarMasks(1);
                boolean[][] both = overlay.iconAndBarMasks(9); // skull + protect from melee
                int[] skullRows = rows(skull[0], overlay.area.width);
                int[] bothRows = rows(both[0], overlay.area.width);
                for (int i = 0; i < both[0].length; i++) {
                    assertTrue(!(both[0][i] && both[1][i]), "icon drawn over the health bar, " + overlay.where(9));
                }
                assertEquals(skullRows[1], bothRows[1], "the first icon stays put, " + overlay.where(9));
                assertTrue(bothRows[0] <= (skullRows[0] - 25), "the second icon is above the first, " + overlay.where(9));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void chatEffectsNeverOverlapTheHealthBarOrHeadIcons(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        overlay.game.chatEffects = 0;
        for (int style = 0; style <= 5; style++) {
            for (int icons : new int[]{0, 9}) {
                for (int pitch : new int[]{128, 383}) {
                    for (int distance : new int[]{350, 900, 3200}) {
                        overlay.camera(pitch, distance);
                        assertEquals(0, overlay.effectOverlap(style, icons), "chat style " + style + ", " + overlay.where(icons));
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void everyStoredChatGetsItsOwnEffectAdjustments(String revision) throws Exception {
        Overlay overlay = new Overlay(Cache.open(revision));
        Game game = overlay.game;
        game.chatEffects = 0;
        overlay.camera(256, 900);
        overlay.player.chat = null;
        // As many players as there are chat slots, all using the wave effect. The adjustments used
        // to go to the next slot, which for the last message is past the end of the arrays.
        for (int i = 0; i < Game.MAX_CHATS; i++) {
            PlayerEntity other = new PlayerEntity();
            other.visible = true;
            other.x = overlay.player.x + ((i % 10) * 128);
            other.z = overlay.player.z + ((i / 10) * 128);
            other.chat = "wave " + i;
            other.chatStyle = 1;
            other.chatTimer = 100;
            game.players[i] = other;
            game.playerIDs[i] = i;
        }
        game.playerCount = Game.MAX_CHATS;
        try {
            overlay.area.bind();
            game.draw2DEntityElements();

            assertEquals(Game.MAX_CHATS, game.chatCount);
            for (int slot = 0; slot < Game.MAX_CHATS; slot++) {
                PlayerEntity other = game.players[slot];
                game.projectFromGround(other, other.height);
                assertEquals(game.fontBold12.height + 10, game.chatHeight[slot], "slot " + slot + " height");
                assertEquals(game.projectY + OverheadLayout.EFFECT_BASELINE_SHIFT, game.chatY[slot], "slot " + slot + " baseline");
            }
        } finally {
            game.playerCount = 0;
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void cacheFileLimitFitsEveryFile(String revision) throws IOException {
        Cache cache = Cache.open(revision);
        for (int index = 0; index < 5; index++) {
            byte[] idx = Files.readAllBytes(cache.dir.resolve("main_file_cache.idx" + index));
            for (int entry = 0; (entry + 6) <= idx.length; entry += 6) {
                int size = ((idx[entry] & 0xff) << 16) | ((idx[entry + 1] & 0xff) << 8) | (idx[entry + 2] & 0xff);
                assertTrue(size <= Game.MAX_CACHE_FILE_SIZE, revision + " idx" + index + " file " + (entry / 6) + " is " + size + " bytes");
            }
        }
        // the archive that used to be over the limit
        try (RandomAccessFile idx0 = new RandomAccessFile(cache.dir.resolve("main_file_cache.idx0").toFile(), "r")) {
            assertNotNull(new FileStore(Game.MAX_CACHE_FILE_SIZE, cache.dat, idx0, 1).read(2));
        }
    }

    private static int[] rows(boolean[] mask, int width) {
        int top = Integer.MAX_VALUE;
        int bottom = -1;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i]) {
                top = Math.min(top, i / width);
                bottom = Math.max(bottom, i / width);
            }
        }
        return new int[]{top, bottom};
    }

    // ---- audio -----------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void everySoundEffectGenerates(String revision) throws IOException {
        Cache cache = Cache.open(revision);
        SoundTrack.unpack(new Buffer(new FileArchive(cache.archive(8)).read("sounds.dat")));
        int generated = 0;
        for (int id = 0; id < SoundTrack.tracks.length; id++) {
            if (SoundTrack.tracks[id] != null) {
                SoundTrack.generate(0, id); // threw for some sounds before SoundEnvelope had a default shape
                generated++;
            }
        }
        assertTrue(generated > 1000, "sound effects in the cache: " + generated);
    }

    @ParameterizedTest
    @ValueSource(strings = {"317", "377"})
    void everySongParses(String revision) throws Exception {
        Cache cache = Cache.open(revision);
        FileStore songs = cache.store(3);
        List<Integer> failed = new ArrayList<>();
        int parsed = 0;
        for (int id = 0; id < songs.getFileCount(); id++) {
            byte[] raw = songs.read(id);
            if (raw == null) {
                continue;
            }
            byte[] midi;
            try (GzipCompressorInputStream in = new GzipCompressorInputStream(new ByteArrayInputStream(raw))) {
                midi = in.readAllBytes();
            }
            try {
                MidiSystem.getSequence(new ByteArrayInputStream(AudioPlayer.unwrapRmid(midi)));
                parsed++;
            } catch (Exception e) {
                failed.add(id);
            }
        }
        assertEquals(List.of(), failed, "songs that did not parse");
        assertTrue(parsed > 400, "songs in the cache: " + parsed);
    }

    // ---- helpers ---------------------------------------------------------------------------

    private record Cache(String revision, RandomAccessFile dat, Path dir, FileStore[] stores, FileArchive media, FileArchive title) {

        /**
         * Opened once per cache and kept for the whole test run (read-only).
         */
        private static final java.util.Map<String, Cache> OPEN = new java.util.HashMap<>();

        static synchronized Cache open(String revision) throws IOException {
            Path dir = Path.of(System.getProperty("rs317.cacheDir"), revision);
            assumeTrue(Files.isRegularFile(dir.resolve("main_file_cache.dat")), "no " + revision + " cache at " + dir);
            Cache cache = OPEN.get(revision);
            if (cache == null) {
                RandomAccessFile dat = new RandomAccessFile(dir.resolve("main_file_cache.dat").toFile(), "r");
                FileStore[] stores = new FileStore[5];
                for (int index = 0; index < stores.length; index++) {
                    // Large enough for the 377 config archive.
                    stores[index] = new FileStore(5_000_000, dat, new RandomAccessFile(dir.resolve("main_file_cache.idx" + index).toFile(), "r"), index + 1);
                }
                FileArchive media = new FileArchive(stores[0].read(4));
                FileArchive title = new FileArchive(stores[0].read(1));
                cache = new Cache(revision, dat, dir, stores, media, title);
                OPEN.put(revision, cache);
            }
            return cache;
        }

        FileStore store(int index) {
            return stores[index];
        }

        byte[] archive(int id) {
            return store(0).read(id);
        }

    }

    /**
     * A minimal {@link Game} with one player at the centre of the scene and a camera that can be
     * moved, rendering into an offscreen buffer.
     */
    private static final class Overlay {

        final Game game = new Game();
        final PlayerEntity player = new PlayerEntity();
        final DrawArea area = new DrawArea(512, 334);
        final Method drawChats;
        int pitch;
        int distance;

        Overlay(Cache cache) throws Exception {
            game.fontBold12 = new BitmapFont(cache.title, "b12_full", false);
            game.fontPlain11 = new BitmapFont(cache.title, "p11_full", false);
            game.imageHeadicons = HeadIcons.loadSlots(cache.media);
            game.imagePlayerHeadicons = HeadIcons.loadPlayerSlots(cache.media, game.imageHeadicons);
            game.imageNpcHeadicons = HeadIcons.loadNpcIcons(cache.media, game.imageHeadicons);
            game.levelHeightmap = new int[4][105][105];
            game.levelTileFlags = new byte[4][104][104];
            game.publicChatSetting = 0;
            Draw3D.centerX = 256;
            Draw3D.centerY = 167;
            Game.loopCycle = 1000;

            player.visible = true;
            player.x = (50 * 128) + 64;
            player.z = (50 * 128) + 64;
            player.totalHealth = 10;
            player.health = 6;
            Game.localPlayer = player;
            game.playerCount = 0;
            game.npcCount = 0;

            drawChats = Game.class.getDeclaredMethod("drawChats");
            drawChats.setAccessible(true);
        }

        void camera(int pitch, int distance) {
            this.pitch = pitch;
            this.distance = distance;
            double angle = (pitch * 2 * Math.PI) / 2048;
            game.cameraPitch = pitch;
            game.cameraYaw = 0;
            game.cameraX = player.x;
            game.cameraY = -player.height - (int) Math.round(distance * Math.sin(angle));
            game.cameraZ = player.z - (int) Math.round(distance * Math.cos(angle));
        }

        int projectHead() {
            game.projectFromGround(player, player.height);
            return game.projectY;
        }

        String where(int icons) {
            return "pitch " + pitch + ", distance " + distance + ", head icons " + icons;
        }

        record Result(int chatTop, int chatBottom, int barTop, int onBar, int onIcons) {
        }

        Result measure(boolean healthBar, int icons) throws Exception {
            player.combatCycle = healthBar ? (Game.loopCycle + 300) : -1000;
            player.headicons = 0;
            int[] barOnly = render(null);
            player.headicons = icons;
            int[] noChat = render(null);
            int[] withChat = render("jumpy grape");

            int chatTop = Integer.MAX_VALUE;
            int chatBottom = -1;
            int barTop = Integer.MAX_VALUE;
            int onBar = 0;
            int onIcons = 0;
            for (int i = 0; i < withChat.length; i++) {
                int row = i / area.width;
                if (barOnly[i] != BG) {
                    barTop = Math.min(barTop, row);
                }
                if (withChat[i] == noChat[i]) {
                    continue;
                }
                chatTop = Math.min(chatTop, row);
                chatBottom = Math.max(chatBottom, row);
                if (barOnly[i] != BG) {
                    onBar++;
                } else if (noChat[i] != BG) {
                    onIcons++;
                }
            }
            return new Result(chatTop, chatBottom, barTop, onBar, onIcons);
        }

        /**
         * Chat pixels on, or in the row just above, the bar or icons, over every frame of an
         * effect: 40 animation phases and the message's whole lifetime.
         */
        int effectOverlap(int style, int icons) throws Exception {
            player.combatCycle = Game.loopCycle + 300;
            player.headicons = icons;
            int[] scene = render(null);
            // Bar and icon pixels, plus the row directly above each: chat must leave a clear row,
            // as it does for plain text.
            boolean[] keepOut = new boolean[scene.length];
            for (int i = 0; i < scene.length; i++) {
                if (scene[i] != BG) {
                    keepOut[i] = true;
                    if (i >= area.width) {
                        keepOut[i - area.width] = true;
                    }
                }
            }
            int overlap = 0;
            for (int timer = 150; timer > 0; timer -= 10) {
                for (int cycle = 0; cycle < 40; cycle += 3) {
                    game.sceneCycle = cycle;
                    int[] noChat = render(null, style, timer);
                    int[] withChat = render("jumpy grape", style, timer);
                    for (int i = 0; i < withChat.length; i++) {
                        if ((withChat[i] != noChat[i]) && keepOut[i]) {
                            overlap++;
                        }
                    }
                }
            }
            game.sceneCycle = 0;
            return overlap;
        }

        /**
         * Pixels drawn by the head icons alone, and by the health bar alone.
         */
        boolean[][] iconAndBarMasks(int icons) throws Exception {
            player.combatCycle = -1000;
            player.headicons = icons;
            int[] iconsOnly = render(null);
            player.combatCycle = Game.loopCycle + 300;
            player.headicons = 0;
            int[] barOnly = render(null);
            boolean[] iconMask = new boolean[iconsOnly.length];
            boolean[] barMask = new boolean[barOnly.length];
            for (int i = 0; i < iconMask.length; i++) {
                iconMask[i] = iconsOnly[i] != BG;
                barMask[i] = barOnly[i] != BG;
            }
            return new boolean[][]{iconMask, barMask};
        }

        int[] render(String chat) throws Exception {
            return render(chat, 0, 100);
        }

        int[] render(String chat, int style, int timer) throws Exception {
            player.chat = chat;
            player.chatTimer = timer;
            player.chatColor = 0;
            player.chatStyle = style;
            Arrays.fill(area.pixels, BG);
            area.bind();
            game.draw2DEntityElements();
            drawChats.invoke(game);
            return area.pixels.clone();
        }

    }

}
