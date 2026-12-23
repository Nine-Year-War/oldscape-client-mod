import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;

/**
 * A connection to a server that is part of the test, without a network.
 */
class FakeSocket extends Socket {

    private final ByteArrayOutputStream received = new ByteArrayOutputStream();
    private final Object lock = new Object();
    private byte[] waiting = {};
    private boolean closed;
    private boolean hungUp;

    /**
     * Called with everything the client sent so far each time it sends something, on the thread that
     * sends.
     */
    protected void onReceive(byte[] all) {
    }

    /**
     * Sends something to the client.
     */
    void send(byte[] data) {
        synchronized (lock) {
            byte[] joined = java.util.Arrays.copyOf(waiting, waiting.length + data.length);
            System.arraycopy(data, 0, joined, waiting.length, data.length);
            waiting = joined;
            lock.notifyAll();
        }
    }

    /**
     * Ends the connection from the server's side.
     */
    void hangUp() {
        synchronized (lock) {
            hungUp = true;
            lock.notifyAll();
        }
    }

    byte[] received() {
        synchronized (lock) {
            return received.toByteArray();
        }
    }

    @Override
    public InputStream getInputStream() {
        return new InputStream() {
            @Override
            public int available() {
                synchronized (lock) {
                    return waiting.length;
                }
            }

            @Override
            public int read() throws IOException {
                byte[] one = new byte[1];
                return (read(one, 0, 1) < 1) ? -1 : (one[0] & 0xff);
            }

            @Override
            public int read(byte[] dst, int off, int len) throws IOException {
                synchronized (lock) {
                    long end = System.nanoTime() + 5_000_000_000L;
                    while ((waiting.length == 0) && !hungUp && !closed) {
                        long left = (end - System.nanoTime()) / 1_000_000L;
                        if (left <= 0) {
                            throw new SocketTimeoutException("the test sent nothing");
                        }
                        try {
                            lock.wait(left);
                        } catch (InterruptedException e) {
                            throw new IOException(e);
                        }
                    }
                    if (closed) {
                        throw new IOException("closed");
                    }
                    if (waiting.length == 0) {
                        return -1;
                    }
                    int count = Math.min(len, waiting.length);
                    System.arraycopy(waiting, 0, dst, off, count);
                    waiting = java.util.Arrays.copyOfRange(waiting, count, waiting.length);
                    return count;
                }
            }
        };
    }

    @Override
    public OutputStream getOutputStream() {
        return new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                write(new byte[]{(byte) b}, 0, 1);
            }

            @Override
            public void write(byte[] src, int off, int len) throws IOException {
                byte[] all;
                synchronized (lock) {
                    if (closed || hungUp) {
                        throw new IOException("Broken pipe");
                    }
                    received.write(src, off, len);
                    all = received.toByteArray();
                }
                onReceive(all);
            }
        };
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            lock.notifyAll();
        }
    }

    @Override
    public boolean isClosed() {
        synchronized (lock) {
            return closed;
        }
    }

    @Override
    public void setSoTimeout(int timeout) {
    }

    @Override
    public void setTcpNoDelay(boolean on) {
    }

}
