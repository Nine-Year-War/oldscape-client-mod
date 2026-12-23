import com.jogamp.nativewindow.awt.AppContextInfo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JOGL needs access inside the JDK. The jar's manifest asks for it, but an IDE runs the classes without
 * the jar. These start Java the way an IDE does.
 */
class RelaunchTest {

    /**
     * Stands in for the client: gets itself access the same way, then does what JOGL complained about.
     */
    static final class Probe {
        public static void main(String[] args) {
            Relaunch.ifNeeded(Probe.class, args);
            new AppContextInfo("test");
            System.out.println("args " + Arrays.toString(args) + ", option " + System.getProperty("probe.option")
                + ", started again " + Boolean.getBoolean("client.relaunched")
                + ", native access " + Probe.class.getModule().isNativeAccessEnabled());
            System.exit(7);
        }
    }

    @Test
    void startedWithoutAccessItGetsIt() throws Exception {
        Result result = start(List.of("-Dprobe.option=a b"), "one", "two words");

        assertEquals("args [one, two words], option a b, started again true, native access true", result.output);
        assertEquals(7, result.exitCode, "the exit code is passed on");
    }

    @Test
    void theClientDoesTheSame() throws Exception {
        // With a wrong argument the client only says how to use it. Each Java that starts prints its options.
        List<String> command = command(List.of("-XX:+PrintCommandLineFlags"), "Game");
        command.add("wrong");
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        List<String> lines = new String(process.getInputStream().readAllBytes()).lines().toList();

        assertEquals(2, lines.stream().filter(line -> line.contains("-XX:+PrintCommandLineFlags")).count(), lines.toString());
        assertEquals(1, lines.stream().filter(line -> line.startsWith("Usage")).count(), lines.toString());
    }

    @Test
    void startedWithAccessItStaysAsItIs() throws Exception {
        Result result = start(Relaunch.flags());

        assertEquals("args [], option null, started again false, native access true", result.output);
        assertEquals(7, result.exitCode);
    }

    @Test
    void aDebuggerIsNotLeftBehind() throws Exception {
        Result result = start(List.of("-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,quiet=y,address=127.0.0.1:0"));

        assertTrue(result.output.contains("started again false"), result.output);
    }

    @Test
    void itStopsWithTheProgramThatStartedIt() throws Exception {
        Process first = new ProcessBuilder(command(List.of(), "RelaunchTest$Sleeper")).redirectErrorStream(true).start();
        ProcessHandle second = null;
        for (int i = 0; (i < 200) && (second == null); i++) {
            Thread.sleep(50L);
            second = first.children().findFirst().orElse(null);
        }
        assertNotNull(second, "not started again");
        assertEquals('!', first.getInputStream().read());

        first.destroyForcibly(); // as the stop button of an IDE may; it leaves no time to clean up
        second.onExit().get(10, TimeUnit.SECONDS);
    }

    static final class Sleeper {
        public static void main(String[] args) throws InterruptedException {
            Relaunch.ifNeeded(Sleeper.class, args);
            System.out.print('!');
            System.out.flush();
            Thread.sleep(30_000L);
        }
    }

    @Test
    void theJarAsksForTheSame() throws IOException {
        String pom = Files.readString(Path.of("pom.xml"));
        assertEquals(Relaunch.EXPORTS, manifestEntry(pom, "Add-Exports"));
        assertEquals(Relaunch.OPENS, manifestEntry(pom, "Add-Opens"));
    }

    private static List<String> manifestEntry(String pom, String name) {
        Matcher entry = Pattern.compile("<" + name + ">(.*?)</" + name + ">").matcher(pom);
        assertTrue(entry.find(), name);
        return List.of(entry.group(1).split(" "));
    }

    private record Result(String output, int exitCode) {
    }

    private static Result start(List<String> options, String... args) throws Exception {
        List<String> command = command(options, "RelaunchTest$Probe");
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes()).strip();
        if (output.contains("Caught AppContextInfo(Bug 1004) ClassNotFoundException")) {
            // JDK 27 has no applets any more. JOGL 2.6.0 reports that with a stack trace, and goes on.
            output = output.substring(output.lastIndexOf('\n') + 1);
        }
        assertTrue(process.waitFor(20, TimeUnit.SECONDS));
        return new Result(output, process.exitValue());
    }

    private static List<String> command(List<String> options, String mainClass) {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-Djava.awt.headless=true");
        command.addAll(options);
        command.addAll(List.of("-cp", System.getProperty("java.class.path"), mainClass));
        return command;
    }

}
