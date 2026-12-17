import java.io.*;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Signlink implements Runnable {

    public static final RandomAccessFile[] cache_idx = new RandomAccessFile[5];
    public static int uid;
    public static int storeid = 32;
    public static RandomAccessFile cache_dat = null;
    public static boolean active;
    public static int threadliveid;
    public static String dnsreq = null;
    public static String dns = null;
    public static boolean reporterror = true;

    public static void startpriv() {
        threadliveid = (int) (Math.random() * 99999999D);

        if (active) {
            try {
                Thread.sleep(500L);
            } catch (InterruptedException ignored) {
            }
            active = false;
        }

        dnsreq = null;
        Thread.ofPlatform().name("signlink").daemon().start(new Signlink());

        while (!active) {
            try {
                Thread.sleep(50L);
            } catch (InterruptedException ignored) {
            }
        }
    }

    public static String findcachedir() {
        String[] as = {"c:/windows/", "c:/winnt/", "d:/windows/", "d:/winnt/", "e:/windows/", "e:/winnt/", "f:/windows/", "f:/winnt/", "c:/", System.getProperty("user.home") + "/", "/tmp/", "", "c:/rscache", "/rscache"};
        if ((storeid < 32) || (storeid > 34)) {
            storeid = 32;
        }
        String s = ".file_store_" + storeid;
        for (String a : as) {
            try {
                if (a.length() > 0) {
                    File file = new File(a);
                    if (!file.exists()) {
                        continue;
                    }
                }
                File file1 = new File(a + s);
                if (file1.exists() || file1.mkdir()) {
                    return a + s + "/";
                }
            } catch (Exception ignored) {
                // Not usable here; try the next candidate folder.
            }
        }
        return null;
    }

    public static int getuid(String s) {
        Path path = Path.of(s + "uid.dat");

        try {
            if (!Files.exists(path) || (Files.size(path) < 4L)) {
                try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(path))) {
                    out.writeInt((int) (Math.random() * 99999999D));
                }
            }
        } catch (IOException ignored) {
        }

        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            return in.readInt() + 1;
        } catch (IOException ignored) {
            return 0;
        }
    }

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
        if (!reporterror) {
            return;
        }
        if (!active) {
            return;
        }
        Log.error(s, cause);
    }

    public Signlink() {
    }

    @Override
    public void run() {
        active = true;

        String cachedir = findcachedir();
        System.out.println(cachedir);
        uid = getuid(cachedir);

        try {
            cache_dat = new RandomAccessFile(cachedir + "main_file_cache.dat", "rw");
            for (int j = 0; j < 5; j++) {
                cache_idx[j] = new RandomAccessFile(cachedir + "main_file_cache.idx" + j, "rw");
            }
        } catch (Exception e) {
            Log.error("Could not open the cache in " + cachedir, e);
        }

        for (int i = threadliveid; threadliveid == i; ) {
            if (dnsreq != null) {
                try {
                    dns = InetAddress.getByName(dnsreq).getHostName();
                } catch (UnknownHostException e) {
                    dns = "unknown";
                }
                dnsreq = null;
            }

            try {
                Thread.sleep(50L);
            } catch (InterruptedException ignored) {
            }
        }
    }

}
