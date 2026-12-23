import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Where the client keeps its cache.
 */
class SignlinkTest {

    private static final String NAME = ".file_store_32";

    @TempDir
    private Path dir;

    @AfterEach
    void close() throws IOException {
        if (Signlink.cache_dat != null) {
            Signlink.cache_dat.close();
            Signlink.cache_dat = null;
            for (RandomAccessFile idx : Signlink.cache_idx) {
                idx.close();
            }
        }
    }

    private Path place(String name) throws IOException {
        return Files.createDirectories(dir.resolve(name));
    }

    /**
     * A cache from an earlier version of the client.
     */
    private static Path oldCache(Path place) throws IOException {
        Path cache = Files.createDirectory(place.resolve(NAME));
        Files.write(cache.resolve("main_file_cache.dat"), new byte[]{1, 2, 3});
        return cache;
    }

    @Test
    void itGoesToTheFirstPlace() throws IOException {
        Path home = place("home");
        Path cache = Signlink.openCache(List.of(home, place("other")));

        assertEquals(home.resolve(NAME), cache);
        assertNotNull(Signlink.cache_dat);
        assertNotNull(Signlink.cache_idx[4]);
        assertTrue(Files.exists(cache.resolve("main_file_cache.idx4")));
        assertTrue(Signlink.uid > 0);
        int uid = Signlink.uid;
        close();
        Signlink.openCache(List.of(home));
        assertEquals(uid, Signlink.uid);
    }

    @Test
    void onlyInAPlaceThatExists() throws IOException {
        Path other = place("other");
        assertEquals(other.resolve(NAME), Signlink.openCache(List.of(dir.resolve("c:/windows"), other)));
        assertFalse(Files.exists(dir.resolve("c:")));
    }

    @Test
    void anOldCacheIsUsedWhereverItIs() throws IOException {
        Path home = place("home");
        Path old = oldCache(place("windows"));

        assertEquals(old, Signlink.openCache(List.of(home, dir.resolve("windows"))));
        assertFalse(Files.exists(home.resolve(NAME)));
        assertEquals(3, Signlink.cache_dat.length());
    }

    @Test
    void oneThatCannotBeWrittenIsNot() throws IOException {
        Path home = place("home");
        Path old = oldCache(place("windows"));
        Path dat = old.resolve("main_file_cache.dat");
        assumeTrue(dat.toFile().setWritable(false) && !Files.isWritable(dat));

        assertEquals(home.resolve(NAME), Signlink.openCache(List.of(dir.resolve("windows"), home)));
        assertArrayEquals(new byte[]{1, 2, 3}, Files.readAllBytes(dat));
        assertEquals(0, Signlink.cache_dat.length());
    }

    @Test
    void withoutAPlaceThereIsNoCache() throws IOException {
        Path here = Path.of("").toAbsolutePath();
        List<Path> before = list(here);

        assertNull(Signlink.openCache(List.of(dir.resolve("missing"))));
        assertNull(Signlink.cache_dat);
        assertEquals(before, list(here));
    }

    private static List<Path> list(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.sorted().toList();
        }
    }

}
