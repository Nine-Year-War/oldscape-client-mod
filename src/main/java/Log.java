/**
 * The client's logger: the JDK's built-in {@link System.Logger}, which by default goes to
 * java.util.logging and prints to standard error with a timestamp and stack traces.
 */
final class Log {

    private static final System.Logger LOGGER = System.getLogger("rs317");

    private Log() {
    }

    static void error(String message, Throwable cause) {
        LOGGER.log(System.Logger.Level.ERROR, message, cause);
    }

    static void warn(String message, Throwable cause) {
        LOGGER.log(System.Logger.Level.WARNING, message, cause);
    }

}
