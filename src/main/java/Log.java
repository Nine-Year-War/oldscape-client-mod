import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.FileHandler;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * The client's logger: the JDK's built-in {@link System.Logger}, which by default goes to
 * java.util.logging and prints to standard error with a timestamp and stack traces.
 */
final class Log {

    private static final System.Logger LOGGER = System.getLogger("rs317");
    /**
     * What {@link #warnOnce} has logged, up to a number that nobody would read through.
     */
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    private static final int MAX_LOGGED = 1000;
    private static final int MAX_FILE_SIZE = 1 << 20;

    /**
     * The file that everything is logged to as well, or null.
     */
    private static Path file;
    private static FileHandler fileHandler;

    private Log() {
    }

    static void error(String message, Throwable cause) {
        LOGGER.log(System.Logger.Level.ERROR, message, cause);
    }

    /**
     * Logs to {@code client.0.log} in this folder from now on, or to no file if it is null. A file that
     * has grown too large becomes {@code client.1.log}.
     */
    static synchronized void keepIn(Path folder) {
        Logger logger = Logger.getLogger(LOGGER.getName());
        if (fileHandler != null) {
            logger.removeHandler(fileHandler);
            fileHandler.close();
            fileHandler = null;
            file = null;
        }
        if (folder == null) {
            return;
        }
        try {
            // A percent sign has a meaning for FileHandler.
            fileHandler = new FileHandler(folder.toString().replace("%", "%%") + "/client.%g.log", MAX_FILE_SIZE, 2, true);
            fileHandler.setFormatter(new SimpleFormatter());
            logger.addHandler(fileHandler);
            file = folder.resolve("client.0.log");
        } catch (IOException e) {
            warn("Could not write a log file in " + folder, e);
        }
    }

    /**
     * The file that {@link #keepIn} has started, or null.
     */
    static synchronized Path file() {
        return file;
    }

    static void info(String message) {
        LOGGER.log(System.Logger.Level.INFO, message);
    }

    static void warn(String message) {
        LOGGER.log(System.Logger.Level.WARNING, message);
    }

    static void warn(String message, Throwable cause) {
        LOGGER.log(System.Logger.Level.WARNING, message, cause);
    }

    /**
     * Logs something that would otherwise be logged again and again, such as in every frame.
     */
    static void warnOnce(String message) {
        if ((LOGGED.size() < MAX_LOGGED) && LOGGED.add(message)) {
            warn(message);
        }
    }

    /**
     * The same for an exception. A different one counts as something else.
     */
    static void warnOnce(String message, Throwable cause) {
        if ((LOGGED.size() < MAX_LOGGED) && LOGGED.add(message + ": " + cause)) {
            warn(message, cause);
        }
    }

}
