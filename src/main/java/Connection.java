import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

/**
 * The connection to the game server. Reading waits for the server, for up to 30 seconds. Writing doesn't:
 * a thread of the connection's own sends what is written, in the same order.
 */
public class Connection implements Runnable {

    private static final int READ_TIMEOUT_MS = 30_000;
    /**
     * Once this many bytes are waiting to be sent, the server is not reading any more.
     */
    private static final int MAX_UNSENT = 4900;

    private final GameShell shell;
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    /**
     * What the writer has not taken yet. Guarded by this, like the fields below.
     */
    private final Queue<byte[]> queue = new ArrayDeque<>();
    /**
     * The bytes in the queue, and those that are being sent.
     */
    private int unsent;
    private boolean writerStarted;
    private IOException writeError;
    private volatile boolean closed;

    public Connection(GameShell shell, Socket socket) throws IOException {
        this.shell = shell;
        this.socket = socket;
        socket.setSoTimeout(READ_TIMEOUT_MS);
        socket.setTcpNoDelay(true);
        in = socket.getInputStream();
        out = socket.getOutputStream();
    }

    /**
     * Ends the connection and its writer. What was not sent by then is lost.
     */
    public void close() {
        synchronized (this) {
            closed = true;
            queue.clear();
            notifyAll();
        }
        try {
            socket.close(); // and its streams; wakes up whoever waits for them
        } catch (IOException e) {
            Log.warn("Error closing the connection", e);
        }
    }

    /**
     * Returns the next byte, -1 if the server has hung up, or 0 after {@link #close()}.
     */
    public int read() throws IOException {
        return closed ? 0 : in.read();
    }

    public int available() throws IOException {
        return closed ? 0 : in.available();
    }

    public void read(byte[] dst, int off, int len) throws IOException {
        if (closed) {
            return;
        }
        if (in.readNBytes(dst, off, len) < len) {
            throw new IOException("EOF");
        }
    }

    /**
     * Has the bytes sent soon. If that fails, the next call throws the error.
     */
    public synchronized void write(byte[] src, int off, int len) throws IOException {
        if (closed) {
            return;
        }
        if (writeError != null) {
            throw new IOException("Error in writer thread", writeError);
        }
        if ((unsent + len) >= MAX_UNSENT) {
            throw new IOException("buffer overflow");
        }
        queue.add(Arrays.copyOfRange(src, off, off + len));
        unsent += len;
        notifyAll();
        if (!writerStarted) {
            writerStarted = true;
            shell.startThread(this, "connection-writer", 3);
        }
    }

    /**
     * The writer.
     */
    @Override
    public void run() {
        try {
            for (byte[] next = take(); next != null; next = take()) {
                out.write(next);
                synchronized (this) {
                    unsent -= next.length;
                }
            }
        } catch (IOException e) {
            synchronized (this) {
                writeError = e;
            }
        }
    }

    /**
     * Waits for something to send. Returns null once the connection is closed.
     */
    private synchronized byte[] take() {
        while (!closed && queue.isEmpty()) {
            try {
                wait();
            } catch (InterruptedException ignored) {
                // Only close() ends the writer.
            }
        }
        return queue.poll();
    }

    /**
     * Describes the connection's state, for the log.
     */
    @Override
    public synchronized String toString() {
        String available;
        try {
            available = String.valueOf(available());
        } catch (IOException e) {
            available = e.toString();
        }
        return "closed:" + closed + " unsent:" + unsent + " error:" + writeError + " available:" + available;
    }

}
