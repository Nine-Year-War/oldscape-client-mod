import java.io.IOException;

/**
 * A login, or the attempt to get back into the game after the connection was lost. The server can take
 * its time, so this runs on a thread of its own. The game loop goes on meanwhile and looks at
 * {@link #message()} and {@link #result()}.
 */
class LoginAttempt implements Runnable {

    static final int NEW_SESSION = 2;
    /**
     * The server still had the player in the game: everything goes on where it was.
     */
    static final int SAME_SESSION = 15;

    private static final int PORT = 43594;
    /**
     * Some answers mean "try again". Not forever.
     */
    private static final int MAX_TRIES = 10;
    private static final int MAX_HANG_UPS = 3;
    private static final long RETRY_WAIT_MS = 2000L;

    /**
     * The two lines above the login form.
     */
    record Message(String line0, String line1) {
    }

    /**
     * How it ended.
     *
     * @param answer     {@link #NEW_SESSION} or {@link #SAME_SESSION}, or 0 if it failed. The message says
     *                   why, and the rest is empty.
     * @param connection to play on.
     * @param randomIn   decrypts the packet types that the server sends.
     * @param randomOut  encrypts those that the client sends.
     */
    record Result(int answer, Connection connection, IsaacRandom randomIn, IsaacRandom randomOut, int rights, boolean flagged) {

        private static final Result FAILED = new Result(0, null, null, null, 0, false);

    }

    final boolean reconnect;
    private final Game game;
    private final String username;
    private final String password;
    private volatile Message message = new Message("", "Connecting to server...");
    /**
     * Guarded by this, like the fields below.
     */
    private Connection connection;
    private Result result;
    private boolean cancelled;

    LoginAttempt(Game game, String username, String password, boolean reconnect) {
        this.game = game;
        this.username = username;
        this.password = password;
        this.reconnect = reconnect;
    }

    Message message() {
        return message;
    }

    /**
     * Returns null until the attempt is over. A connection in the result belongs to the caller from then
     * on.
     */
    synchronized Result result() {
        return result;
    }

    /**
     * Ends the attempt, also when it is over but nobody has used its connection yet.
     */
    synchronized void cancel() {
        cancelled = true;
        disconnect();
        notifyAll();
    }

    @Override
    public void run() {
        Result end = Result.FAILED;
        try {
            end = login();
        } catch (IOException e) {
            message = new Message("", "Error connecting to server.");
        } catch (RuntimeException e) {
            Log.error("Logging in failed", e);
            message = new Message("", "Error connecting to server.");
        }
        synchronized (this) {
            if (end == Result.FAILED) {
                disconnect();
            }
            result = end;
        }
    }

    private Result login() throws IOException {
        int hangUps = 0;

        for (int i = 0; i < MAX_TRIES; i++) {
            Connection connection = connect();
            Buffer out = new Buffer(5000);
            out.write8(14);
            out.write8((int) ((StringUtil.toBase37(username) >> 16) & 31L));
            connection.write(out.data, 0, out.position);

            for (int j = 0; j < 8; j++) {
                connection.read();
            }

            int answer = connection.read();
            boolean accepted = answer == 0;
            int[] seed = null;

            if (accepted) {
                seed = sendCredentials(connection);
                answer = connection.read();
            }

            switch (answer) {
                case NEW_SESSION -> {
                    int rights = connection.read();
                    boolean flagged = connection.read() == 1;
                    return succeeded(answer, connection, seed, rights, flagged);
                }
                case SAME_SESSION -> {
                    return succeeded(answer, connection, seed, 0, false);
                }
                case 1 -> pause(RETRY_WAIT_MS);
                case 21 -> {
                    for (int remaining = connection.read(); remaining >= 0; remaining--) {
                        message = new Message("You have only just left another world", "Your profile will be transferred in: " + remaining + " seconds");
                        pause(1000L);
                    }
                }
                case -1 -> {
                    if (!accepted) {
                        message = new Message("No response from server", "Please try using a different world.");
                        return Result.FAILED;
                    }
                    hangUps++;
                    if (hangUps == MAX_HANG_UPS) {
                        message = new Message("No response from loginserver", "Please wait 1 minute and try again.");
                        return Result.FAILED;
                    }
                    pause(RETRY_WAIT_MS);
                }
                default -> {
                    message = refusal(answer);
                    return Result.FAILED;
                }
            }
        }
        message = new Message("The server is busy.", "Please try again later.");
        return Result.FAILED;
    }

    private Connection connect() throws IOException {
        synchronized (this) {
            disconnect(); // from the last try
        }
        Connection opened = new Connection(game, game.openSocket(PORT + Game.portOffset));
        synchronized (this) {
            connection = opened;
            if (cancelled) {
                disconnect();
                throw new IOException("cancelled");
            }
        }
        return opened;
    }

    private void disconnect() {
        if (connection != null) {
            connection.close();
            connection = null;
        }
    }

    /**
     * Returns the numbers that the encryption of the packet types starts from.
     */
    private int[] sendCredentials(Connection connection) throws IOException {
        Buffer in = new Buffer(8);
        connection.read(in.data, 0, 8);
        long serverSeed = in.read64();

        // 256 numbers, although only four of them are used: Apache's generator would fill up the rest with
        // others.
        int[] seed = new int[1 << 8];
        seed[0] = (int) (Math.random() * 99999999D);
        seed[1] = (int) (Math.random() * 99999999D);
        seed[2] = (int) (serverSeed >> 32);
        seed[3] = (int) serverSeed;

        Buffer secret = new Buffer(5000);
        secret.write8(10);
        for (int i = 0; i < 4; i++) {
            secret.write32(seed[i]);
        }
        secret.write32(Signlink.uid);
        secret.writeString(username);
        secret.writeString(password);
        secret.encrypt(Game.RSA_EXPONENT, Game.RSA_MODULUS);

        Buffer login = new Buffer(1024);
        login.write8(reconnect ? 18 : 16);
        login.write8(secret.position + 36 + 1 + 1 + 2);
        login.write8(255);
        login.write16(317);
        login.write8(Game.lowmem ? 1 : 0);
        for (int archive = 0; archive < 9; archive++) {
            login.write32(game.archiveChecksum[archive]);
        }
        login.write(secret.data, 0, secret.position);
        connection.write(login.data, 0, login.position);
        return seed;
    }

    private static Result succeeded(int answer, Connection connection, int[] seed, int rights, boolean flagged) throws IOException {
        if (seed == null) {
            throw new IOException("Let in without a password");
        }
        IsaacRandom randomOut = new IsaacRandom(seed);
        for (int i = 0; i < 4; i++) {
            seed[i] += 50;
        }
        return new Result(answer, connection, new IsaacRandom(seed), randomOut, rights, flagged);
    }

    private synchronized void pause(long millis) throws IOException {
        disconnect();
        long end = System.nanoTime() + (millis * 1_000_000L);
        for (long left = millis; (left > 0) && !cancelled; left = (end - System.nanoTime()) / 1_000_000L) {
            try {
                wait(left);
            } catch (InterruptedException ignored) {
                // Only cancel() ends the attempt.
            }
        }
        if (cancelled) {
            throw new IOException("cancelled");
        }
    }

    private static Message refusal(int answer) {
        return switch (answer) {
            case 3 -> new Message("", "Invalid username or password.");
            case 4 -> new Message("Your account has been disabled.", "Please check your message-centre for details.");
            case 5 -> new Message("Your account is already logged in.", "Try again in 60 secs...");
            case 6 -> new Message("RuneScape has been updated!", "Please restart the client.");
            case 7 -> new Message("This world is full.", "Please use a different world.");
            case 8 -> new Message("Unable to connect.", "Login server offline.");
            case 9 -> new Message("Login limit exceeded.", "Too many connections from your address.");
            case 10 -> new Message("Unable to connect.", "Bad session id.");
            case 11 -> new Message("Login server rejected session.", "Please try again.");
            case 12 -> new Message("You need a members account to login to this world.", "Please subscribe, or use a different world.");
            case 13 -> new Message("Could not complete login.", "Please try using a different world.");
            case 14 -> new Message("The server is being updated.", "Please wait 1 minute and try again.");
            case 16 -> new Message("Login attempts exceeded.", "Please wait 1 minute and try again.");
            case 17 -> new Message("You are standing in a members-only area.", "To play on this world move to a free area first");
            case 20 -> new Message("Invalid loginserver requested", "Please try using a different world.");
            default -> {
                Log.warn("Unknown answer to the login: " + answer);
                yield new Message("Unexpected server response", "Please try using a different world.");
            }
        };
    }

}
