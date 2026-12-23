import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The client on a computer set to Turkish, where the capital of i is İ and the small letter of I is ı.
 */
class LanguageTest {

    private final Locale before = Locale.getDefault();

    @BeforeAll
    static void loadNoBadWords() {
        // The word filter from an archive in which every list is empty.
        Censor.readBadWords(new Buffer(new byte[4]));
        Censor.readDomains(new Buffer(new byte[4]));
        Censor.readFragments(new Buffer(new byte[4]));
        Censor.readTLD(new Buffer(new byte[4]));
    }

    @BeforeEach
    void speakTurkish() {
        Locale.setDefault(Locale.of("tr", "TR"));
    }

    @AfterEach
    void speakAsBefore() {
        Locale.setDefault(before);
    }

    @Test
    @EnabledIfSystemProperty(named = "rs317.cacheDir", matches = ".+")
    void filesAreFound() throws IOException {
        Path dir = Path.of(System.getProperty("rs317.cacheDir"), "317");
        try (RandomAccessFile dat = new RandomAccessFile(dir.resolve("main_file_cache.dat").toFile(), "r");
             RandomAccessFile idx = new RandomAccessFile(dir.resolve("main_file_cache.idx0").toFile(), "r")) {
            FileArchive title = new FileArchive(new FileStore(Game.MAX_CACHE_FILE_SIZE, dat, idx, 1).read(1));
            assertNotNull(title.read("title.dat"));
        }
    }

    @Test
    void imagesHaveTheSameName() {
        long name = StringUtil.hashCode("invback");
        Locale.setDefault(Locale.ROOT);
        assertEquals(StringUtil.hashCode("invback"), name);
    }

    @Test
    void capitalsAreSent() {
        Buffer packed = new Buffer(new byte[100]);
        ChatCompression.pack("IN VARROCK", packed);
        int length = packed.position;
        packed.position = 0;

        assertEquals("In varrock", ChatCompression.unpack(length, packed).trim());
    }

    @Test
    void theWordFilterLeavesCapitalsAlone() {
        assertEquals("I am In Varrock", Censor.filter("I am In Varrock"));
    }

    @Test
    void chatEffectsWorkInCapitals() {
        System.setProperty("java.awt.headless", "true");
        Game game = new Game();
        game.ingame = true;
        game.out.random = new IsaacRandom(new int[256]);
        Game.localPlayer = new PlayerEntity();
        game.chatInputActive = true;

        for (char c : "WHITE:SLIDE:hello\n".toCharArray()) {
            game.keyQueue[game.keyQueueWritePos] = c;
            game.keyQueueWritePos++;
        }
        game.handleInputKey();

        assertEquals("Hello", Game.localPlayer.chat);
        assertEquals(5, Game.localPlayer.chatColor);
        assertEquals(5, Game.localPlayer.chatStyle);
        assertEquals(4 + new IsaacRandom(new int[256]).nextInt() & 0xff, Arrays.copyOf(game.out.data, 1)[0] & 0xff);
    }

}
