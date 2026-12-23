import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Packets from the server, read by the whole client. A wrong value may cost the player what it was about,
 * but not the game: the client and the server need not have the same cache.
 */
@EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
class PacketTest {

    /**
     * Interfaces and parts of them in the 377 cache.
     */
    private static final int BANK = 5292;
    private static final int BANK_ITEMS = 5382;
    private static final int INVENTORY = 3214;
    /**
     * A dialogue with somebody's head, and that head.
     */
    private static final int DIALOGUE = 4882;
    private static final int DIALOGUE_HEAD = 4883;
    private static final int DIALOGUE_TEXT = 4885;
    /**
     * A graphic for projectiles, which has no animation of its own.
     */
    private static final int STILL_GRAPHIC = 10;
    private static final int UNKNOWN = 60_000;

    private static TestClient client;

    @BeforeAll
    static void load() throws IOException {
        client = TestClient.load(new TestClient());
    }

    @BeforeEach
    void enter() throws Exception {
        client.enter();
    }

    /**
     * A test that failed while drawing must not make the next ones fail.
     */
    @AfterEach
    void drawAgain() {
        client.areaViewport.bind();
        Draw3D.lineOffset = client.areaViewportOffsets;
    }

    /**
     * Runs and draws the game with every part of the window in use.
     */
    private static void goesOn() throws IOException {
        client.redrawSidebar = true;
        client.redrawChatback = true;
        client.play(5);
        assertTrue(client.ingame, "still playing");
    }

    private static void open(int interfaceID) {
        client.receive(PacketIn.IF_VIEWPORT, new PacketWriter().p2(interfaceID));
    }

    private static void openInChat(int interfaceID) {
        client.receive(PacketIn.IF_CHAT, new PacketWriter().p2le(interfaceID));
    }

    // ---- text ------------------------------------------------------------------------------------

    @Test
    void poundSignsAreShown() throws IOException {
        client.receive(PacketIn.MESSAGE_GAME, new PacketWriter().text("That costs \u00a35, Ren\u00e9."));

        assertEquals("That costs \u00a35, Ren\u00e9.", client.messageText[0]);
        goesOn();
    }

    @Test
    void poundSignsInInterfacesAreShown() throws IOException {
        openInChat(DIALOGUE);
        client.receive(PacketIn.IF_SETTEXT, new PacketWriter().text("\u00a35").p2a(DIALOGUE_TEXT));

        assertEquals("\u00a35", IfType.instances[DIALOGUE_TEXT].text);
        goesOn();
    }

    @Test
    void poundSignsOverHeadsAreShown() throws IOException {
        client.updatePlayer(0x4, new PacketWriter().text("\u00a35!"));

        assertEquals("\u00a35!", Game.localPlayer.chat);
        goesOn();
    }

    @Test
    void emptyForcedChatIsShownAsNothing() throws IOException {
        client.updatePlayer(0x4, new PacketWriter().text(""));

        goesOn();
    }

    // ---- players and NPCs --------------------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(ints = {UNKNOWN, STILL_GRAPHIC})
    void graphicsThatCannotPlayAreLeftOut(int graphic) throws IOException {
        client.updatePlayer(0x100, new PacketWriter().p2le(graphic).p2(100).p2(0));
        client.updateNpc(0x80, new PacketWriter().p2(graphic).p2(100).p2(0));

        assertEquals(-1, Game.localPlayer.spotanimID);
        assertEquals(-1, client.npcs[TestClient.NPC].spotanimID);
        goesOn();
    }

    @Test
    void graphicsThatCanPlayAreShown() throws IOException {
        client.updatePlayer(0x100, new PacketWriter().p2le(86).p2(100).p2(0));
        client.updateNpc(0x80, new PacketWriter().p2(86).p2(100).p2(0));

        assertEquals(86, Game.localPlayer.spotanimID);
        assertEquals(86, client.npcs[TestClient.NPC].spotanimID);
        goesOn();
    }

    @Test
    void unknownAnimationsAreLeftOut() throws IOException {
        client.updatePlayer(0x8, new PacketWriter().p2le(UNKNOWN).p1c(0));
        client.updateNpc(0x10, new PacketWriter().p2le(UNKNOWN).p1(0));

        assertEquals(-1, Game.localPlayer.primarySeqID);
        assertEquals(-1, client.npcs[TestClient.NPC].primarySeqID);
        goesOn();
    }

    @Test
    void hitsOfAnUnknownTypeOnlyShowTheHealth() throws IOException {
        client.updatePlayer(0x20, new PacketWriter().p1(4).p1a(200).p1c(6).p1(10));
        client.updatePlayer(0x200, new PacketWriter().p1(4).p1s(200).p1(6).p1c(10));
        client.updateNpc(0x8, new PacketWriter().p1a(4).p1c(200).p1a(6).p1(10));
        client.updateNpc(0x40, new PacketWriter().p1c(4).p1s(200).p1s(6).p1c(10));

        for (PathingEntity hit : new PathingEntity[]{Game.localPlayer, client.npcs[TestClient.NPC]}) {
            assertEquals(6, hit.health);
            assertTrue(hit.damageCycle[0] <= Game.loopCycle, "no hit is shown");
        }
        goesOn();
    }

    @Test
    void aHealthOfNothingOutOfNothingIsAnEmptyBar() throws IOException {
        client.updatePlayer(0x20, new PacketWriter().p1(4).p1a(1).p1c(0).p1(0));
        client.updateNpc(0x8, new PacketWriter().p1a(4).p1c(1).p1a(0).p1(0));

        goesOn();
    }

    @ParameterizedTest
    @ValueSource(ints = {20_000, 32_768 + 2048, 65_534})
    void nobodyCanBeFacedWhoCannotExist(int target) throws IOException {
        client.updatePlayer(0x1, new PacketWriter().p2le(target));
        client.updateNpc(0x20, new PacketWriter().p2(target));

        assertEquals(-1, Game.localPlayer.targetID);
        assertEquals(-1, client.npcs[TestClient.NPC].targetID);
        goesOn();
    }

    @Test
    void aForcedMovementWithoutDurationEndsWhereItShould() throws IOException {
        int here = TestClient.TILE;
        client.updatePlayer(0x400, new PacketWriter().p1s(here).p1s(here).p1s(here + 2).p1s(here + 1).p2lea(3).p2a(3).p1s(0));
        client.play(3);

        assertEquals((here + 2) * 128 + 64, Game.localPlayer.x);
        assertEquals((here + 1) * 128 + 64, Game.localPlayer.z);
        goesOn();
    }

    @ParameterizedTest
    @CsvSource({"0, 65000", "4, 511", "3, 20000"})
    void unknownClothesAreNotWorn(int part, int worn) throws IOException {
        int[] parts = {0, 0, 0, 0, 256 + 18, 0, 256 + 26, 256 + 36, 256, 256 + 33, 256 + 42, 256 + 10};
        parts[part] = worn;
        byte[] looks = TestClient.looks(parts, 808);
        client.updatePlayer(0x10, new PacketWriter().p1c(looks.length).raw(looks));

        assertEquals(0, Game.localPlayer.appearances[part]);
        assertEquals(256 + 26, Game.localPlayer.appearances[6], "the rest is");
        goesOn();
    }

    @Test
    void unknownWaysToStandAreNotUsed() throws IOException {
        byte[] looks = TestClient.looks(new int[]{0, 0, 0, 0, 256 + 18, 0, 256 + 26, 256 + 36, 256, 256 + 33, 256 + 42, 256 + 10}, UNKNOWN);
        client.updatePlayer(0x10, new PacketWriter().p1c(looks.length).raw(looks));

        assertEquals(-1, Game.localPlayer.seqStandID);
        goesOn();
    }

    @Test
    void aPlayerTurnedIntoAnUnknownNpcKeepsTheirLook() throws IOException {
        int[] before = Game.localPlayer.appearances.clone();
        PacketWriter looks = new PacketWriter().p1(0).p1(0).p2(65_535).p2(UNKNOWN);
        for (int color = 0; color < 5; color++) {
            looks.p1(color);
        }
        for (int i = 0; i < 7; i++) {
            looks.p2(808);
        }
        byte[] all = looks.p8(StringUtil.toBase37("tester")).p1(3).p2(0).bytes();
        client.updatePlayer(0x10, new PacketWriter().p1c(all.length).raw(all));

        assertNull(Game.localPlayer.transmogrify);
        assertArrayEquals(before, Game.localPlayer.appearances);
        goesOn();
        Arrays.fill(Game.localPlayer.appearances, 0); // as when somebody is seen for the first time
        goesOn();
    }

    @Test
    void anUnknownNpcIsNotDrawn() throws IOException {
        client.receive(PacketIn.SYNC_NPCS, new PacketWriter().bits(8, 0).bits(14, TestClient.NPC).bits(5, 1).bits(5, 1).bits(1, 1).bits(12, 4095).bits(1, 0));

        assertFalse(client.npcs[TestClient.NPC].isVisible());
        goesOn();
    }

    @Test
    void anNpcTurnedIntoAnUnknownOneStaysAsItIs() throws IOException {
        NPCType before = client.npcs[TestClient.NPC].type;
        client.updateNpc(0x2, new PacketWriter().p2lea(UNKNOWN));

        assertSame(before, client.npcs[TestClient.NPC].type);
        goesOn();
    }

    // ---- the ground ----------------------------------------------------------------------------------

    private static void zone() {
        // The eight by eight tiles that the player stands in, from 48, 48.
        client.receive(PacketIn.ZONE_BASE, new PacketWriter().p1c(48).p1c(48));
    }

    @ParameterizedTest
    @ValueSource(ints = {UNKNOWN, STILL_GRAPHIC})
    void graphicsOnTheGroundThatCannotPlayAreLeftOut(int graphic) throws IOException {
        zone();
        client.receive(PacketIn.MAP_ANIM, new PacketWriter().p1(0x44).p2(graphic).p1(0).p2(0));

        assertNull(client.spotanims.peekFront());
        goesOn();
    }

    @ParameterizedTest
    @ValueSource(ints = {20_000, -5_000})
    void aProjectileAtNobodyFliesToItsTile(int target) throws IOException {
        zone();
        client.receive(PacketIn.MAP_PROJECTILE, projectile(target, STILL_GRAPHIC));

        assertEquals(0, ((ProjectileEntity) client.projectiles.peekFront()).target);
        goesOn();
    }

    @Test
    void anUnknownProjectileIsLeftOut() throws IOException {
        zone();
        client.receive(PacketIn.MAP_PROJECTILE, projectile(0, UNKNOWN));

        assertNull(client.projectiles.peekFront());
        goesOn();
    }

    @Test
    void aProjectileThatStaysOnItsTileIsDrawnThere() throws IOException {
        zone();
        client.receive(PacketIn.MAP_PROJECTILE, new PacketWriter().p1(0x44).p1(0).p1(0).p2(0).p2(STILL_GRAPHIC).p1(43).p1(31).p2(0).p2(50).p1(16).p1(64));
        client.play(3);

        ProjectileEntity projectile = (ProjectileEntity) client.projectiles.peekFront();
        assertEquals((52 * 128) + 64, projectile.x, 1);
        assertEquals((52 * 128) + 64, projectile.z, 1);
        goesOn();
    }

    private static PacketWriter projectile(int target, int graphic) {
        return new PacketWriter().p1(0x44).p1(3).p1(2).p2(target).p2(graphic).p1(43).p1(31).p2(0).p2(50).p1(16).p1(64);
    }

    @Test
    void unknownItemsOnTheGroundAreLeftOut() throws IOException {
        zone();
        client.receive(PacketIn.OBJ_ADD, new PacketWriter().p2lea(UNKNOWN).p2(1).p1(0x44));
        client.receive(PacketIn.OBJ_REVEAL, new PacketWriter().p2a(UNKNOWN).p1s(0x44).p2a(1).p2(1));

        assertNull(client.levelObjStacks[0][52][52]);
        goesOn();
    }

    @Test
    void objectsOfAnUnknownKindAreLeftOut() throws IOException {
        zone();
        client.receive(PacketIn.LOC_ADD, new PacketWriter().p1a(0x44).p2le(1276).p1s(63 << 2));
        client.receive(PacketIn.LOC_CHANGE, new PacketWriter().p1s(0x44).p1s(63 << 2).p2a(1));
        client.receive(PacketIn.LOC_DEL, new PacketWriter().p1c(63 << 2).p1(0x44));

        assertNull(client.temporaryLocs.peekFront());
        goesOn();
    }

    @Test
    void anObjectIsNotAnimatedInAnUnknownWay() throws IOException {
        zone();
        client.receive(PacketIn.LOC_ADD, new PacketWriter().p1a(0x44).p2le(1276).p1s(10 << 2));
        client.play(2);
        Entity before = client.scene.getLoc(0, 52, 52).entity;
        client.receive(PacketIn.LOC_CHANGE, new PacketWriter().p1s(0x44).p1s(10 << 2).p2a(UNKNOWN));

        assertSame(before, client.scene.getLoc(0, 52, 52).entity);
        goesOn();
    }

    // ---- interfaces ----------------------------------------------------------------------------------

    @Test
    void unknownItemsLeaveTheirSlotEmpty() throws IOException {
        client.receive(PacketIn.UPDATE_INV_FULL, new PacketWriter().p2(INVENTORY).p2(3)
            .p1(1).p2lea(996).p1(1).p2lea(UNKNOWN).p1(1).p2lea(1512));
        client.selectedTab = 3;

        assertEquals(996, IfType.instances[INVENTORY].inventorySlotObjID[0]);
        assertEquals(0, IfType.instances[INVENTORY].inventorySlotObjID[1]);
        assertEquals(1512, IfType.instances[INVENTORY].inventorySlotObjID[2]);
        goesOn();

        client.receive(PacketIn.UPDATE_INV_PARTIAL, new PacketWriter().p2(INVENTORY).p1(2).p2(UNKNOWN).p1(1).p1(4).p2(1512).p1(1));
        assertEquals(0, IfType.instances[INVENTORY].inventorySlotObjID[2]);
        assertEquals(1512, IfType.instances[INVENTORY].inventorySlotObjID[4]);
        goesOn();
    }

    @Test
    void unknownModelsAnimationsAndHeadsInInterfacesAreLeftOut() throws IOException {
        openInChat(DIALOGUE);
        client.receive(PacketIn.IF_SETNPCHEAD, new PacketWriter().p2lea(1).p2lea(DIALOGUE_HEAD));
        client.receive(PacketIn.IF_SETANIM, new PacketWriter().p2(DIALOGUE_HEAD).p2(591));
        goesOn();

        client.receive(PacketIn.IF_SETANIM, new PacketWriter().p2(DIALOGUE_HEAD).p2(20_000));
        client.receive(PacketIn.IF_SETNPCHEAD, new PacketWriter().p2lea(UNKNOWN).p2lea(DIALOGUE_HEAD));
        client.receive(PacketIn.IF_SETMODEL, new PacketWriter().p2lea(DIALOGUE_HEAD).p2(UNKNOWN));
        client.receive(PacketIn.IF_SETOBJECT, new PacketWriter().p2le(DIALOGUE_HEAD).p2(100).p2(UNKNOWN));

        IfType head = IfType.instances[DIALOGUE_HEAD];
        assertEquals(IfType.MODEL_TYPE_NPC, head.modelType);
        assertEquals(1, head.modelID);
        assertEquals(591, head.seqID);
        goesOn();
    }

    @ParameterizedTest
    @CsvSource({"2000, 4000, 9000", "10, 150, 1900", "30, 150, 1900", "0, 0, 0", "1, 2047, 2047"})
    void modelsInInterfacesCanBeSeenFromAnywhere(int zoom, int pitch, int yaw) throws IOException {
        openInChat(DIALOGUE);
        client.receive(PacketIn.IF_SETNPCHEAD, new PacketWriter().p2lea(1).p2lea(DIALOGUE_HEAD));
        client.receive(PacketIn.IF_SETANGLE, new PacketWriter().p2a(zoom).p2(DIALOGUE_HEAD).p2(pitch).p2lea(yaw));

        goesOn();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 100, 65_535})
    void itemsInInterfacesCanHaveAnySize(int zoom) throws IOException {
        openInChat(DIALOGUE);
        client.receive(PacketIn.IF_SETOBJECT, new PacketWriter().p2le(DIALOGUE_HEAD).p2(zoom).p2(995));

        goesOn();
    }

    @Test
    void unknownInterfacesDoNotOpen() throws IOException {
        open(BANK);
        client.receive(PacketIn.IF_TAB, new PacketWriter().p2(UNKNOWN).p1a(3));
        client.receive(PacketIn.IF_VIEWPORT, new PacketWriter().p2(UNKNOWN));
        client.receive(PacketIn.IF_CHAT, new PacketWriter().p2le(UNKNOWN));
        client.receive(PacketIn.IF_CHAT_STICKY, new PacketWriter().p2lea(30_000));
        client.receive(PacketIn.IF_VIEWPORT_OVERLAY, new PacketWriter().p2le(30_000));
        client.receive(PacketIn.IF_VIEWPORT_AND_SIDEBAR, new PacketWriter().p2a(BANK).p2(UNKNOWN));
        client.receive(PacketIn.IF_VIEWPORT_AND_SIDEBAR, new PacketWriter().p2a(UNKNOWN).p2(3213));
        client.receive(PacketIn.IF_STOPANIM, new PacketWriter().p2le(UNKNOWN));

        assertEquals(3213, client.tabInterfaceID[3]);
        assertEquals(BANK, client.viewportInterfaceID);
        assertEquals(-1, client.sidebarInterfaceID);
        assertEquals(-1, client.chatInterfaceID);
        assertEquals(-1, client.stickyChatInterfaceID);
        assertEquals(-1, client.viewportOverlayInterfaceID);
        goesOn();
    }

    @Test
    void unknownPartsOfInterfacesAreLeftAlone() throws IOException {
        PacketWriter unknown = new PacketWriter().p2(UNKNOWN);
        client.receive(PacketIn.IF_SETTEXT, new PacketWriter().text("hello").p2a(UNKNOWN));
        client.receive(PacketIn.IF_SETHIDE, new PacketWriter().p1(1).p2(UNKNOWN));
        client.receive(PacketIn.IF_SETPOSITION, new PacketWriter().p2(1).p2le(1).p2le(UNKNOWN));
        client.receive(PacketIn.IF_SETSCROLLPOS, new PacketWriter().p2le(UNKNOWN).p2a(1));
        client.receive(PacketIn.IF_SETCOLOR, new PacketWriter().p2lea(UNKNOWN).p2lea(1));
        client.receive(PacketIn.IF_SETPLAYERHEAD, new PacketWriter().p2lea(UNKNOWN));
        client.receive(PacketIn.IF_SETANGLE, new PacketWriter().p2a(1).p2(UNKNOWN).p2(1).p2lea(1));
        client.receive(PacketIn.IF_SETANIM, unknown.p2(1));
        client.receive(PacketIn.INV_CLEAR, new PacketWriter().p2le(UNKNOWN));
        // These exist, but hold no items.
        client.receive(PacketIn.INV_CLEAR, new PacketWriter().p2le(DIALOGUE_TEXT));
        client.receive(PacketIn.UPDATE_INV_FULL, new PacketWriter().p2(DIALOGUE_TEXT).p2(1).p1(1).p2lea(996));
        client.receive(PacketIn.UPDATE_INV_PARTIAL, new PacketWriter().p2(DIALOGUE_TEXT).p1(1).p2(996).p1(1));

        goesOn();
    }

    @Test
    void anInterfaceWithoutPartsCanBeOpened() throws IOException {
        assertNull(IfType.instances[DIALOGUE_TEXT].childID);
        open(DIALOGUE_TEXT);
        goesOn();
        openInChat(DIALOGUE_TEXT);
        goesOn();
        client.receive(PacketIn.IF_STOPANIM, new PacketWriter().p2le(DIALOGUE_TEXT));
        goesOn();
        client.receive(PacketIn.IF_VIEWPORT_OVERLAY, new PacketWriter().p2le(DIALOGUE_TEXT));
        goesOn();
    }

    @Test
    void thereAreOnlySoManyTabs() throws IOException {
        client.receive(PacketIn.TAB_SELECTED, new PacketWriter().p1c(200));
        client.receive(PacketIn.TAB_HINT, new PacketWriter().p1s(100));
        client.receive(PacketIn.IF_TAB, new PacketWriter().p2(3213).p1a(20));

        assertEquals(3, client.selectedTab);
        assertEquals(-1, client.flashingTab);
        goesOn();

        client.receive(PacketIn.TAB_SELECTED, new PacketWriter().p1c(13));
        assertEquals(13, client.selectedTab);
        goesOn();
    }

    @Test
    void unknownSettingsSkillsSoundsAndShakesAreLeftOut() throws IOException {
        client.receive(PacketIn.VARP_SMALL, new PacketWriter().p2le(UNKNOWN).p1(1));
        client.receive(PacketIn.VARP_LARGE, new PacketWriter().p2le(UNKNOWN).p4(1));
        client.receive(PacketIn.UPDATE_STAT, new PacketWriter().p1(200).p4(1).p1(1));
        client.receive(PacketIn.SYNTH_SOUND, new PacketWriter().p2(UNKNOWN).p1(1).p2(0));
        client.receive(PacketIn.CAM_SHAKE, new PacketWriter().p1(9).p1(1).p1(1).p1(1));
        zone();
        client.receive(PacketIn.MAP_SOUND, new PacketWriter().p1(0x44).p2(UNKNOWN).p1(0xf1));

        assertEquals(0, client.waveCount);
        goesOn();
    }

    @Test
    void moreIgnoredNamesThanFitAreLeftOut() throws IOException {
        PacketWriter names = new PacketWriter();
        for (int i = 1; i <= 120; i++) {
            names.p8(i);
        }
        client.receive(PacketIn.IGNORE_LIST, names);

        assertEquals(100, client.ignoreCount);
        assertNotEquals(0, client.ignoreName37[99]);
        goesOn();
    }

}
