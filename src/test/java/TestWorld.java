import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Real map regions from the 317 cache, built the way the client builds them, but without a window, a
 * server or background threads. For tests that need something to look at.
 */
final class TestWorld {

    /**
     * The size of the 3D view.
     */
    static final int WIDTH = 512;
    static final int HEIGHT = 334;

    /**
     * The tile in the middle of the region.
     */
    static final int CENTER = 52;

    private static FileStore[] stores;
    private static CacheFiles files;

    final Game game;
    final DrawArea area = new DrawArea(WIDTH, HEIGHT);

    /**
     * Loads everything a region is made of, or skips the test if there is no cache (see
     * {@link CacheDataTest}). Call before each class of tests: the client keeps what it loads in static
     * fields, where other tests put things too.
     */
    static synchronized void load() throws IOException {
        Path dir = Path.of(System.getProperty("rs317.cacheDir"), "317");
        assumeTrue(Files.isRegularFile(dir.resolve("main_file_cache.dat")), "no 317 cache at " + dir);

        if (stores == null) {
            Game.setHighmem();
            RandomAccessFile dat = new RandomAccessFile(dir.resolve("main_file_cache.dat").toFile(), "r");
            FileStore[] opened = new FileStore[5];
            for (int i = 0; i < opened.length; i++) {
                opened[i] = new FileStore(Game.MAX_CACHE_FILE_SIZE, dat, new RandomAccessFile(dir.resolve("main_file_cache.idx" + i).toFile(), "r"), i + 1);
            }
            stores = opened;
            files = new CacheFiles();
            files.load(archive(5), new Game() {
                @Override
                public void startThread(Runnable runnable, String name, int priority) {
                    // The files are read when asked for, not by a thread.
                }
            });
            SeqTransform.init(files.getSeqFrameCount());
            Model.init(files.getFileCount(0), files);
            for (int i = 0; i < files.getFileCount(1); i++) {
                byte[] data = read(1, i);
                if (data != null) {
                    SeqTransform.unpack(data);
                }
            }
            Draw3D.unpackTextures(archive(6));
            Draw3D.setBrightness(0.8);
            Draw3D.initPool(20);
            Censor.unpack(archive(7));
        }

        FileArchive config = archive(2);
        SeqType.unpack(config);
        LocType.unpack(config);
        FloType.unpack(config);
        ObjType.unpack(config);
        NPCType.unpack(config);
        IdkType.unpack(config);
        SpotAnimType.unpack(config);
        VarpType.unpack(config);
        VarbitType.unpack(config);
    }

    /**
     * One of the archives of the cache: 1 the title screen, 2 the types, 4 the images.
     */
    static FileArchive archive(int id) throws IOException {
        return new FileArchive(stores[0].read(id));
    }

    private static byte[] read(int type, int id) {
        byte[] raw = stores[type + 1].read(id);
        if (raw == null) {
            return null;
        }
        try (GzipCompressorInputStream in = new GzipCompressorInputStream(new ByteArrayInputStream(raw))) {
            return in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }

    private static final class CacheFiles extends OnDemand {

        @Override
        public void requestModel(int id) {
            Model.unpack(TestWorld.read(0, id), id);
        }

        @Override
        public void request(int store, int file) {
            if (store == 0) {
                requestModel(file);
            }
        }

    }

    /**
     * Builds the 104 by 104 tiles around the middle of a map square, such as 50, 50 for Lumbridge.
     */
    TestWorld(Game game, int mapX, int mapZ) throws IOException {
        this.game = game;
        game.ondemand = files;
        game.levelTileFlags = new byte[4][104][104];
        game.levelHeightmap = new int[4][105][105];
        Scene.levelOccluders = new SceneOccluder[4][1000];
        Scene.levelOccluderCount = new int[4];
        game.scene = new Scene(104, 104, game.levelHeightmap, 4);
        LocEntity.game = game;
        LocType.game = game;
        NPCType.game = game;
        for (int level = 0; level < 4; level++) {
            game.levelCollisionMap[level] = new CollisionMap(104, 104);
        }

        game.sceneCenterZoneX = (mapX * 8) + 4;
        game.sceneCenterZoneZ = (mapZ * 8) + 4;
        game.sceneBaseTileX = (game.sceneCenterZoneX - 6) * 8;
        game.sceneBaseTileZ = (game.sceneCenterZoneZ - 6) * 8;
        // Tests must not depend on the ones before them.
        LocType.modelCacheStatic.clear();
        LocType.modelCacheDynamic.clear();
        PlayerEntity.modelCache.clear();
        SceneBuilder builder = new SceneBuilder(game.levelTileFlags, 104, 104, game.levelHeightmap);

        for (int step = 0; step < 3; step++) {
            for (int x = game.sceneBaseTileX / 64; x <= ((game.sceneBaseTileX + 103) / 64); x++) {
                for (int z = game.sceneBaseTileZ / 64; z <= ((game.sceneBaseTileZ + 103) / 64); z++) {
                    int originX = (x * 64) - game.sceneBaseTileX;
                    int originZ = (z * 64) - game.sceneBaseTileZ;
                    int file = files.getMapFile((step == 0) ? 0 : 1, x, z);
                    byte[] data = (file < 0) ? null : read(3, file);
                    if (data == null) {
                        if (step == 0) {
                            builder.stitchHeightmap(originX, originZ, 64, 64);
                        }
                    } else if (step == 0) {
                        builder.readTiles(data, originZ, originX, game.sceneBaseTileX, game.sceneBaseTileZ, game.levelCollisionMap);
                    } else if (step == 1) {
                        SceneBuilder.validateLocs(data, originX, originZ); // loads the models
                    } else {
                        builder.readLocs(game.levelCollisionMap, game.scene, originX, originZ, data);
                    }
                }
            }
        }
        builder.build(game.levelCollisionMap, game.scene);
        game.scene.setMinLevel(0);
        startAnimations();

        Draw3D.init3D(WIDTH, HEIGHT);
        Scene.init(WIDTH, HEIGHT);
        game.areaViewport = area;
        game.areaViewportOffsets = Draw3D.lineOffset;
        game.sceneState = 2;

        FileArchive title = archive(1);
        FileArchive media = archive(4);
        game.fontPlain11 = new BitmapFont(title, "p11_full", false);
        game.fontPlain12 = new BitmapFont(title, "p12_full", false);
        game.fontBold12 = new BitmapFont(title, "b12_full", false);
        game.imageHeadicons = HeadIcons.loadSlots(media);
        game.imagePlayerHeadicons = HeadIcons.loadPlayerSlots(media, game.imageHeadicons);
        game.imageNpcHeadicons = HeadIcons.loadNpcIcons(media, game.imageHeadicons);
        for (int i = 0; i < 5; i++) {
            game.imageHitmarks[i] = new Image24(media, "hitmarks", i);
        }
        for (int i = 0; i < 8; i++) {
            game.imageCrosses[i] = new Image24(media, "cross", i);
        }

        PlayerEntity player = addPlayer(Game.LOCAL_PLAYER_INDEX, CENTER, CENTER);
        Game.localPlayer = player;
    }

    /**
     * Animated scenery normally starts at a random moment, which would make every run different.
     */
    private void startAnimations() {
        for (SceneTile[][] level : game.scene.levelTiles) {
            for (SceneTile[] column : level) {
                for (SceneTile top : column) {
                    for (SceneTile tile = top; tile != null; tile = tile.bridge) {
                        for (int i = 0; i < tile.locCount; i++) {
                            startAnimation(tile.locs[i].entity);
                        }
                        if (tile.wall != null) {
                            startAnimation(tile.wall.entityA);
                            startAnimation(tile.wall.entityB);
                        }
                        if (tile.wallDecoration != null) {
                            startAnimation(tile.wallDecoration.entity);
                        }
                        if (tile.groundDecoration != null) {
                            startAnimation(tile.groundDecoration.entity);
                        }
                    }
                }
            }
        }
    }

    private static void startAnimation(Entity entity) {
        if (entity instanceof LocEntity loc) {
            loc.seqFrame = 0;
            loc.seqCycle = Game.loopCycle;
        }
    }

    /**
     * A man in the clothes everyone starts with.
     */
    PlayerEntity addPlayer(int id, int tileX, int tileZ) {
        Buffer appearance = new Buffer(new byte[100]);
        appearance.write8(0); // male
        appearance.write8(0); // no head icons
        // Nothing worn: a hat, cape, amulet, weapon or shield would be an item. The rest is the body.
        for (int part : new int[]{-1, -1, -1, -1, 18, -1, 26, 36, 0, 33, 42, 10}) {
            if (part == -1) {
                appearance.write8(0);
            } else {
                appearance.write16(256 + part);
            }
        }
        for (int i = 0; i < 5; i++) {
            appearance.write8(i);
        }
        for (int seq : new int[]{808, 823, 819, 820, 821, 822, 824}) {
            appearance.write16(seq);
        }
        appearance.write64(StringUtil.toBase37("player" + id));
        appearance.write8(3);
        appearance.write16(0);

        PlayerEntity player = new PlayerEntity();
        player.read(appearance);
        player.move(tileX, tileZ, true);
        game.players[id] = player;
        if (id != Game.LOCAL_PLAYER_INDEX) {
            game.playerIDs[game.playerCount++] = id;
        }
        return player;
    }

    /**
     * An NPC, set up as in {@link Game#readNewNPCs}.
     */
    NPCEntity addNpc(int id, int type, int tileX, int tileZ) {
        NPCEntity npc = new NPCEntity();
        npc.type = NPCType.get(type);
        npc.size = npc.type.size;
        npc.turnSpeed = npc.type.turnSpeed;
        npc.seqWalkID = npc.type.seqWalkID;
        npc.seqTurnAroundID = npc.type.seqTurnAroundID;
        npc.seqTurnLeftID = npc.type.seqTurnLeftID;
        npc.seqTurnRightID = npc.type.seqTurnRightID;
        npc.seqStandID = npc.type.seqStandID;
        npc.move(tileX, tileZ, true);
        game.npcs[id] = npc;
        game.npcIDs[game.npcCount++] = id;
        return npc;
    }

    /**
     * Puts the player somewhere and the camera behind them, at the lowest angle the client allows there
     * or higher.
     */
    void look(int x, int z, int pitch, int yaw) {
        Game.localPlayer.x = x;
        Game.localPlayer.z = z;
        int wholePitch = Math.max(pitch, minPitch(x, z));
        game.orbitCamera(Game.cameraDistance(wholePitch, 0), wholePitch, x, game.getHeightmapY(0, x, z) - 50, yaw, z);
    }

    private int minPitch(int x, int z) {
        int groundY = game.getHeightmapY(0, x, z);
        int highest = 0;
        for (int tileX = (x >> 7) - 4; tileX <= ((x >> 7) + 4); tileX++) {
            for (int tileZ = (z >> 7) - 4; tileZ <= ((z >> 7) + 4); tileZ++) {
                int level = ((game.levelTileFlags[1][tileX][tileZ] & 2) == 2) ? 1 : 0;
                highest = Math.max(highest, groundY - game.levelHeightmap[level][tileX][tileZ]);
            }
        }
        return Math.clamp(highest * 192L, 32768, 98048) / 256;
    }

    /**
     * Draws the world as the software renderer shows it, or records it if {@link HdScene#recording} is set.
     */
    int[] draw() {
        area.bind();
        Draw3D.lineOffset = game.areaViewportOffsets;
        Draw3D.centerX = WIDTH / 2;
        Draw3D.centerY = HEIGHT / 2;
        Draw2D.clear();
        game.scene.draw(game.cameraX, game.cameraZ, game.cameraYaw, game.cameraY, game.getTopLevel(), game.cameraPitch);
        return area.pixels;
    }

}
