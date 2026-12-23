import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Saving to the cache. The stores share one file for their contents.
 */
class FileStoreTest {

    private static final int FILES = 400;

    @TempDir
    private Path dir;
    private RandomAccessFile dat;
    private final RandomAccessFile[] idx = new RandomAccessFile[2];
    private final FileStore[] stores = new FileStore[2];

    @BeforeEach
    void open() throws IOException {
        dat = new RandomAccessFile(dir.resolve("main_file_cache.dat").toFile(), "rw");
        for (int i = 0; i < 2; i++) {
            idx[i] = new RandomAccessFile(dir.resolve("main_file_cache.idx" + i).toFile(), "rw");
            stores[i] = new FileStore(500_000, dat, idx[i], i + 1);
        }
    }

    @AfterEach
    void close() throws IOException {
        dat.close();
        idx[0].close();
        idx[1].close();
    }

    private static byte[] contents(int store, int file) {
        byte[] data = new byte[1 + new Random(file).nextInt(3000)];
        Arrays.fill(data, (byte) ((store * 100) + (file % 100)));
        return data;
    }

    @Test
    void whatWasSavedCanBeRead() {
        assertNull(stores[0].read(3));
        stores[0].write(contents(0, 3), 3, contents(0, 3).length);

        assertArrayEquals(contents(0, 3), stores[0].read(3));
        assertNull(stores[1].read(3));
        assertNull(stores[0].read(2));
    }

    /**
     * While loading, the game looks for files in one store and the update thread saves to another.
     */
    @Test
    void twoThreadsCanUseTwoStores() throws InterruptedException, ExecutionException {
        for (int file = 0; file < FILES; file++) {
            stores[0].write(contents(0, file), file, contents(0, file).length);
        }

        FutureTask<Void> saving = new FutureTask<>(() -> {
            for (int file = 0; file < FILES; file++) {
                stores[1].write(contents(1, file), file, contents(1, file).length);
            }
        }, null);
        Thread.ofPlatform().start(saving);
        for (int file = 0; !saving.isDone(); file = (file + 1) % FILES) {
            assertArrayEquals(contents(0, file), stores[0].read(file), "file " + file + " while saving others");
        }
        saving.get();

        for (int store = 0; store < 2; store++) {
            for (int file = 0; file < FILES; file++) {
                assertArrayEquals(contents(store, file), stores[store].read(file), "store " + store + ", file " + file);
            }
        }
    }

}
