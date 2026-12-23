import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * What the client gets from the computer it runs on: a folder for the cache, a number that identifies the
 * computer to the server, and the names behind network addresses.
 */
public class Signlink implements Runnable {

    public static final RandomAccessFile[] cache_idx = new RandomAccessFile[5];
    private static final String CACHE_FILE = "main_file_cache.";

    public static int uid;
    /**
     * Part of the cache folder's name, so that different versions of the client can have their own.
     */
    public static int storeid = 32;
    /**
     * Null if there is no cache. The client works without one, but downloads everything each time.
     */
    public static RandomAccessFile cache_dat = null;
    /**
     * Where the cache is, or null.
     */
    static Path cacheFolder;
    public static volatile String dnsreq = null;
    public static volatile String dns = null;
    public static boolean reporterror = true;

    /**
     * Call once, before the client loads.
     */
    static void start() {
        openCache(places());
        Thread.ofPlatform().name("signlink").daemon().start(new Signlink());
    }

    /**
     * Where the cache can be: the player's own folder, and everywhere the original client put it.
     */
    private static List<Path> places() {
        return Stream.of(System.getProperty("user.home"), "c:/windows", "c:/winnt", "d:/windows", "d:/winnt", "e:/windows", "e:/winnt", "f:/windows", "f:/winnt", "c:/", "/tmp", "", "c:/rscache", "/rscache")
            .map(place -> new File(place).toPath())
            .toList();
    }

    /**
     * Opens the cache in the first of these places that has one, or else makes one in the first place that
     * allows it.
     *
     * @return its folder, or null if there is no such place.
     */
    static Path openCache(List<Path> places) {
        if ((storeid < 32) || (storeid > 34)) {
            storeid = 32;
        }
        List<Path> folders = places.stream().map(place -> place.resolve(".file_store_" + storeid)).toList();
        cacheFolder = Stream.concat(
                folders.stream().filter(folder -> Files.exists(folder.resolve(CACHE_FILE + "dat"))),
                folders.stream().filter(folder -> Files.isDirectory(folder.toAbsolutePath().getParent())))
            .filter(Signlink::open)
            .findFirst()
            .orElse(null);
        if (cacheFolder == null) {
            Log.warn("There is no folder for the cache, so everything is downloaded each time");
        }
        return cacheFolder;
    }

    private static boolean open(Path folder) {
        RandomAccessFile[] files = new RandomAccessFile[6];
        try {
            if (!Files.isDirectory(folder)) {
                Files.createDirectory(folder);
            }
            files[5] = new RandomAccessFile(folder.resolve(CACHE_FILE + "dat").toFile(), "rw");
            for (int i = 0; i < 5; i++) {
                files[i] = new RandomAccessFile(folder.resolve(CACHE_FILE + "idx" + i).toFile(), "rw");
            }
            uid = getuid(folder.resolve("uid.dat"));
        } catch (IOException e) {
            Log.warn("Could not open the cache in " + folder, e);
            for (RandomAccessFile file : files) {
                try {
                    if (file != null) {
                        file.close();
                    }
                } catch (IOException ignored) {
                    // Nothing was written to it.
                }
            }
            return false;
        }
        cache_dat = files[5];
        System.arraycopy(files, 0, cache_idx, 0, 5);
        return true;
    }

    /**
     * The number that identifies this computer, kept in a file.
     */
    private static int getuid(Path path) throws IOException {
        if (!Files.exists(path) || (Files.size(path) < 4L)) {
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(path))) {
                out.writeInt((int) (Math.random() * 99999999D));
            }
        }
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            return in.readInt() + 1;
        }
    }

    /**
     * Looks up the name behind an address. Until it is found, {@link #dns} is the address.
     */
    public static synchronized void dnslookup(String dns) {
        Signlink.dns = dns;
        dnsreq = dns;
    }

    public static void reporterror(String s) {
        reporterror(s, null);
    }

    /**
     * Logs an error, with its stack trace when there is one. Silent once the client is shutting
     * down ({@link #reporterror} is cleared by unload).
     */
    public static void reporterror(String s, Throwable cause) {
        if (reporterror) {
            Log.error(s, cause);
        }
    }

    /**
     * Looks up names.
     */
    @Override
    public void run() {
        while (true) {
            String address = dnsreq;

            if (address != null) {
                String name;
                try {
                    name = InetAddress.getByName(address).getHostName();
                } catch (UnknownHostException e) {
                    name = "unknown";
                }
                synchronized (Signlink.class) {
                    if (address.equals(dnsreq)) {
                        dns = name;
                        dnsreq = null;
                    }
                }
            }

            try {
                Thread.sleep(50L);
            } catch (InterruptedException ignored) {
            }
        }
    }

}
