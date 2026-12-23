import java.awt.Graphics2D;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The whole client, loaded from the 377 cache that the server uses (read only), but without a window,
 * sound or network. Its server is part of the test: {@link #receive} is what the server sends.
 */
class TestClient extends Game {

    /**
     * The interfaces the server puts behind the tabs.
     */
    private static final int[] TABS = {2423, 3917, 638, 3213, 1644, 5608, 1151, -1, 5065, 5715, 2449, 4445, 147, 6299};
    /**
     * Where the player stands: next to the fountain in Varrock.
     */
    static final int TILE = 52;
    private static final int MAP_X = 3213;
    private static final int MAP_Z = 3428;
    static final int OTHER_PLAYER = 5;
    static final int NPC = 7;

    /**
     * The game servers this client has connected to, the newest last.
     */
    final List<Server> servers = new CopyOnWriteArrayList<>();
    /**
     * What the server answers to the next logins; then 2, which lets the player in. Nothing at all means
     * it hangs up.
     */
    final Queue<byte[]> loginAnswers = new ConcurrentLinkedQueue<>();

    TestClient() {
        screenWidth = 765;
        screenHeight = 503;
        setSize(765, 503);
    }

    /**
     * Loads a client, or skips the test if there is no cache (see {@link CacheDataTest}). The client keeps
     * what it loads in static fields, where other tests put things too, so each class of tests needs its
     * own.
     */
    static TestClient load(TestClient client) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Path dir = Path.of(System.getProperty("rs317.cacheDir"), "377");
        assumeTrue(Files.isRegularFile(dir.resolve("main_file_cache.dat")), "no 377 cache at " + dir);

        Game.started = false;
        Game.setHighmem();
        Signlink.cache_dat = new RandomAccessFile(dir.resolve("main_file_cache.dat").toFile(), "r");
        for (int i = 0; i < 5; i++) {
            Signlink.cache_idx[i] = new RandomAccessFile(dir.resolve("main_file_cache.idx" + i).toFile(), "r");
        }
        try {
            client.load();
        } finally {
            Signlink.cache_dat = null;
        }
        assertTrue(!client.errorLoading && !client.errorStarted && (client.imageRedstone2hv != null), "the client did not load");
        return client;
    }

    /**
     * Logs in and waits until the world around the player is there, with another player and an NPC in it.
     */
    void enter() throws Exception {
        if (ingame) {
            logout();
        }
        login("tester", "secret", false);
        long loginLimit = System.nanoTime() + 5_000_000_000L;
        while (!ingame) {
            assertTrue(System.nanoTime() < loginLimit, loginMessage0 + " " + loginMessage1);
            tick();
        }
        randomIn = null; // packets are not encrypted from here on

        for (int tab = 0; tab < TABS.length; tab++) {
            receive(PacketIn.IF_TAB, new PacketWriter().p2(TABS[tab]).p1a(tab));
        }
        receive(PacketIn.REBUILD_REGION, new PacketWriter().p2a(MAP_X >> 3).p2(MAP_Z >> 3));

        byte[] looks = looks();
        PacketWriter sync = new PacketWriter();
        sync.bits(1, 1).bits(2, 3).bits(2, 0).bits(1, 1).bits(1, 1).bits(7, TILE).bits(7, TILE);
        sync.bits(8, 0);
        sync.bits(11, OTHER_PLAYER).bits(1, 1).bits(1, 1).bits(5, 2).bits(5, 2).bits(11, 2047);
        sync = new PacketWriter().raw(sync.bytes());
        sync.p1(0x10).p1c(looks.length).raw(looks);
        sync.p1(0x10).p1c(looks.length).raw(looks);
        receive(PacketIn.SYNC_PLAYERS, sync);

        long limit = System.nanoTime() + 20_000_000_000L;
        while (sceneState != 2) {
            assertTrue(System.nanoTime() < limit, "the region did not load");
            idleNetCycles = 0;
            tick();
            Thread.sleep(2L);
        }
        // A goblin
        receive(PacketIn.SYNC_NPCS, new PacketWriter().bits(8, 0).bits(14, NPC).bits(5, 1).bits(5, 1).bits(1, 1).bits(12, 100).bits(1, 0));
        play(2);
        assertTrue(ingame);
    }

    /**
     * The appearance of a man in the clothes everyone starts with.
     */
    static byte[] looks() {
        return looks(new int[]{0, 0, 0, 0, 256 + 18, 0, 256 + 26, 256 + 36, 256, 256 + 33, 256 + 42, 256 + 10}, 808);
    }

    static byte[] looks(int[] parts, int standing) {
        PacketWriter looks = new PacketWriter().p1(0).p1(0);
        for (int part : parts) {
            if (part == 0) {
                looks.p1(0);
            } else {
                looks.p2(part);
            }
        }
        for (int color = 0; color < 5; color++) {
            looks.p1(color);
        }
        looks.p2(standing);
        for (int walking : new int[]{823, 819, 820, 821, 822, 824}) {
            looks.p2(walking);
        }
        return looks.p8(StringUtil.toBase37("tester")).p1(3).p2(0).bytes();
    }

    /**
     * What the game server sends, read by the client at once.
     */
    void receive(int opcode, PacketWriter contents) {
        servers.getLast().send(PacketWriter.packet(opcode, contents));
        while (ingame && read()) {
            // the next one
        }
    }

    /**
     * An update of the player themself, such as a graphic.
     */
    void updatePlayer(int mask, PacketWriter update) {
        PacketWriter sync = new PacketWriter().bits(1, 1).bits(2, 0).bits(8, 1).bits(1, 0).bits(11, 2047);
        sync = new PacketWriter().raw(sync.bytes());
        if (mask > 0xff) {
            sync.p1((mask & 0xff) | 0x40).p1(mask >> 8);
        } else {
            sync.p1(mask);
        }
        receive(PacketIn.SYNC_PLAYERS, sync.raw(update.bytes()));
    }

    void updateNpc(int mask, PacketWriter update) {
        PacketWriter sync = new PacketWriter().bits(8, 1).bits(1, 1).bits(2, 0).bits(14, 16383);
        receive(PacketIn.SYNC_NPCS, new PacketWriter().raw(sync.bytes()).p1(mask).raw(update.bytes()));
    }

    /**
     * Runs the game for some ticks and draws it, as the game loop does.
     */
    void play(int ticks) throws IOException {
        for (int i = 0; i < ticks; i++) {
            idleNetCycles = 0;
            tick();
            draw();
        }
    }

    @Override
    public Socket openSocket(int port) throws IOException {
        return new Server();
    }

    @Override
    public void loadArchiveChecksums() {
        for (int i = 1; i < 9; i++) {
            CRC32 crc = new CRC32();
            crc.update(filestores[0].read(i));
            archiveChecksum[i] = (int) crc.getValue();
        }
    }

    @Override
    public void startThread(Runnable runnable, String name, int priority) {
        if (!name.equals("title-flames") && !name.equals("mouse-recorder")) {
            super.startThread(runnable, name, priority);
        }
    }

    @Override
    public void playSong(boolean fade, byte[] data) {
    }

    @Override
    public boolean wavesave(byte[] src, int len) {
        return true;
    }

    @Override
    public void drawToFrame(Consumer<Graphics2D> painter) {
    }

    @Override
    public void blit(DrawArea area, int x, int y) {
    }

    /**
     * The server's end of a connection. The first byte says what it is for: 14 to play, 15 for files.
     */
    class Server extends FakeSocket {

        private int answered;

        /**
         * A file that the client asks for, or null if there is none. Usually it is one that the cache does
         * not have either.
         */
        protected byte[] file(int store, int file) {
            return null;
        }

        @Override
        protected void onReceive(byte[] all) {
            if (answered == 0) {
                answered = 1;
                send(new byte[8]);
                if (all[0] == 14) {
                    servers.add(this);
                }
            }
            if (all[0] == 15) {
                for (; (answered + 4) <= all.length; answered += 4) {
                    if (all[answered + 3] != 10) {
                        sendFile(all[answered], ((all[answered + 1] & 0xff) << 8) + (all[answered + 2] & 0xff));
                    }
                }
            } else if ((answered == 1) && (all.length >= 2)) {
                answered = 2;
                send(new byte[]{0, 1, 2, 3, 4, 5, 6, 7, 8}); // go on, and a number for the encryption
            } else if ((answered == 2) && (all.length >= 4) && (all.length >= (4 + (all[3] & 0xff)))) {
                answered = 3;
                byte[] answer = loginAnswers.isEmpty() ? new byte[]{2, 0, 0} : loginAnswers.remove();
                if (answer.length == 0) {
                    hangUp();
                } else {
                    send(answer);
                }
            }
        }

        private void sendFile(int store, int file) {
            byte[] data = file(store, file);
            int size = (data == null) ? 0 : data.length;
            for (int part = 0; (part == 0) || ((part * 500) < size); part++) {
                int start = part * 500;
                PacketWriter packet = new PacketWriter().p1(store).p2(file).p2(size).p1(part);
                if (data != null) {
                    packet.raw(Arrays.copyOfRange(data, start, Math.min(start + 500, size)));
                }
                send(packet.bytes());
            }
        }

    }

}
