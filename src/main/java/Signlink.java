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
    public static int savelen;
    public static String savereq = null;
    public static byte[] savebuf = null;
    public static boolean midiplay;
    public static int midipos;
    public static String midi = null;
    public static int midivol;
    public static int midifade;
    public static boolean waveplay;
    public static int wavepos;
    public static String wave = null;
    public static int wavevol;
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
        savereq = null;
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

    public static synchronized boolean wavesave(byte[] src, int len) {
        if (len > 2000000) {
            return false;
        }
        if (savereq != null) {
            return false;
        } else {
            wavepos = (wavepos + 1) % 5;
            savelen = len;
            savebuf = src;
            waveplay = true;
            savereq = "sound" + wavepos + ".wav";
            return true;
        }
    }

    public static synchronized boolean wavereplay() {
        if (savereq != null) {
            return false;
        } else {
            savebuf = null;
            waveplay = true;
            savereq = "sound" + wavepos + ".wav";
            return true;
        }
    }

    public static synchronized void midisave(byte[] data, int len) {
        if (len > 0x1e8480) {
            return;
        }
        if (savereq == null) {
            midipos = (midipos + 1) % 5;
            savelen = len;
            savebuf = data;
            midiplay = true;
            savereq = "jingle" + midipos + ".mid";
        }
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
            } else if (savereq != null) {
                if (savebuf != null) {
                    try (OutputStream out = Files.newOutputStream(Path.of(cachedir + savereq))) {
                        out.write(savebuf, 0, savelen);
                    } catch (IOException ignored) {
                    }
                }
                if (waveplay) {
                    wave = cachedir + savereq;
                    waveplay = false;
                }
                if (midiplay) {
                    midi = cachedir + savereq;
                    midiplay = false;
                }
                savereq = null;
            }

            try {
                Thread.sleep(50L);
            } catch (InterruptedException ignored) {
            }
        }
    }

}
