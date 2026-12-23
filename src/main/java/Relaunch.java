import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gives the client the access inside the JDK that JOGL needs for HD mode, however it was started.
 *
 * <p>Java only grants it when it starts. For {@code java -jar} the jar's manifest asks for it (see
 * pom.xml), but an IDE runs the classes without the jar, and JOGL then reports an
 * InaccessibleObjectException. In that case this starts Java once more, with the access, and waits
 * for it.
 */
final class Relaunch {

    /**
     * What JOGL calls inside the JDK, as {@code module/package}. The same as in the jar's manifest.
     */
    static final List<String> EXPORTS = List.of("java.base/java.lang", "java.desktop/sun.awt", "java.desktop/sun.java2d");
    /**
     * Where JOGL also reaches things that are not public. The Windows package only exists there.
     */
    static final List<String> OPENS = List.of("java.desktop/sun.awt", "java.desktop/sun.awt.windows", "java.desktop/sun.java2d");

    /**
     * Set in the second Java, so that there is never a third.
     */
    private static final String RELAUNCHED = "client.relaunched";

    private Relaunch() {
    }

    /**
     * Call first thing in {@code main}. Returns if the program can go on as it is; otherwise it runs in a
     * second Java, and this one ends with it.
     */
    static void ifNeeded(Class<?> mainClass, String[] args) {
        if (Boolean.getBoolean(RELAUNCHED)) {
            // Stopping the first Java, such as with an IDE's stop button, stops this one too.
            ProcessHandle.current().parent().ifPresent(first -> first.onExit().thenRun(() -> System.exit(0)));
            return;
        }

        List<String> options = ManagementFactory.getRuntimeMXBean().getInputArguments();

        if (hasAccess() || isDebugged(options)) {
            return;
        }

        List<String> command = new ArrayList<>();
        command.add(ProcessHandle.current().info().command()
            .orElseGet(() -> Path.of(System.getProperty("java.home"), "bin", "java").toString()));
        command.addAll(options);
        command.addAll(flags());
        command.add("-D" + RELAUNCHED + "=true");
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), mainClass.getName()));
        command.addAll(List.of(args));

        try {
            Process second = new ProcessBuilder(command).inheritIO().start();
            Runtime.getRuntime().addShutdownHook(new Thread(second::destroy, "stop-client"));
            System.exit(second.waitFor());
        } catch (IOException e) {
            Log.warn("Could not start Java again with the access HD mode needs; going on without it", e);
        } catch (InterruptedException e) {
            System.exit(1);
        }
    }

    /**
     * The options that give a new Java the access.
     */
    static List<String> flags() {
        List<String> flags = new ArrayList<>();
        flags.add("--enable-native-access=ALL-UNNAMED");
        EXPORTS.stream().filter(name -> module(name).isPresent()).forEach(name -> flags.add("--add-exports=" + name + "=ALL-UNNAMED"));
        OPENS.stream().filter(name -> module(name).isPresent()).forEach(name -> flags.add("--add-opens=" + name + "=ALL-UNNAMED"));
        return flags;
    }

    private static boolean hasAccess() {
        Module client = Relaunch.class.getModule();
        return client.isNativeAccessEnabled()
            && EXPORTS.stream().allMatch(name -> module(name).map(m -> m.isExported(packageOf(name), client)).orElse(true))
            && OPENS.stream().allMatch(name -> module(name).map(m -> m.isOpen(packageOf(name), client)).orElse(true));
    }

    /**
     * Whether a debugger is attached. It would be left with the first Java, which does nothing.
     */
    private static boolean isDebugged(List<String> options) {
        return options.stream().anyMatch(option -> option.startsWith("-agentlib:jdwp") || option.startsWith("-Xrunjdwp"));
    }

    /**
     * The module of a {@code module/package}, if this JDK has that package.
     */
    private static Optional<Module> module(String name) {
        return ModuleLayer.boot().findModule(name.substring(0, name.indexOf('/')))
            .filter(module -> module.getPackages().contains(packageOf(name)));
    }

    private static String packageOf(String name) {
        return name.substring(name.indexOf('/') + 1);
    }

}
