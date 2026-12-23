import com.jogamp.common.os.Platform;
import jogamp.common.os.PlatformPropsImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * JOGL picks its native code by the operating system and processor it finds itself on. This checks, on
 * any computer, that what it would look for on each supported system is in the build.
 */
class HdNativesTest {

    @ParameterizedTest
    // The third column is what Java calls the processor there (the os.arch property).
    @CsvSource({
        "MACOS,   macosx-universal, aarch64, lib%s.dylib, nativewindow_macosx",
        "MACOS,   macosx-universal, x86_64,  lib%s.dylib, nativewindow_macosx",
        "LINUX,   linux-amd64,      amd64,   lib%s.so,    nativewindow_x11",
        "LINUX,   linux-aarch64,    aarch64, lib%s.so,    nativewindow_x11",
        "WINDOWS, windows-amd64,    amd64,   %s.dll,      nativewindow_win32",
    })
    void theNativeCodeForEachSystemIsThere(Platform.OSType system, String expected, String processor, String file, String windowLibrary) throws IOException {
        Platform.CPUType type = Platform.CPUType.query(processor);
        String name = PlatformPropsImpl.getOSAndArch(system, type, Platform.ABIType.query(type, processor), true);
        assertEquals(expected, name, "what JOGL calls " + system + " on " + processor);

        // JOGL adds this to the name of its own jar and looks for the result next to it.
        Set<String> gluegen = contents("gluegen-rt", name);
        assertTrue(gluegen.contains("natives/" + name + "/" + file.formatted("gluegen_rt")), gluegen::toString);
        Set<String> jogl = contents("jogl-all", name);
        for (String library : new String[]{"nativewindow_awt", windowLibrary, "jogl_desktop"}) {
            assertTrue(jogl.contains("natives/" + name + "/" + file.formatted(library)), library + " in " + jogl);
        }
    }

    private static Set<String> contents(String library, String system) throws IOException {
        String[] classPath = System.getProperty("java.class.path").split(File.pathSeparator);
        String main = find(classPath, library + "-\\d[\\d.]*\\.jar");
        String natives = find(classPath, library + "-\\d[\\d.]*-natives-" + system + "\\.jar");
        assertEquals(new File(main).getName().replace(".jar", "-natives-" + system + ".jar"), new File(natives).getName(), "the same version");
        try (JarFile jar = new JarFile(natives)) {
            return jar.stream().map(entry -> entry.getName()).collect(Collectors.toSet());
        }
    }

    private static String find(String[] classPath, String name) {
        return Arrays.stream(classPath)
            .filter(path -> new File(path).getName().matches(name))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no " + name + " among the libraries"));
    }

}
