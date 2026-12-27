package forge.web.console;

import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.util.List;

/**
 * Rogue Planeswalker in its own window: the desktop program (forge.jar, next to forge-web.jar). The package has a single
 * executable, which opens the browser version, so the window opens from the console. The way back is the program's own
 * "Play in the browser".
 */
final class WindowVersion {
    static final String TITLE = "Rogue Planeswalker";
    static final String JAR = "forge.jar";

    private WindowVersion() {
    }

    /** Whether this copy of the game has the desktop program. The launcher starts the game in the jars' folder. */
    static boolean isAvailable() {
        return new File(JAR).isFile();
    }

    /** The command that starts the program, with the Java that runs the server. The jar's manifest opens the packages it needs.
     * Forge asks for a full garbage collection after each game, which must not stop the screen. */
    static List<String> command(final File javaHome) {
        final File windowless = new File(javaHome, "bin" + File.separator + "javaw.exe");
        final File java = windowless.isFile() ? windowless : new File(javaHome, "bin" + File.separator + "java");
        return List.of(java.getPath(), "-Xmx3g", "-XX:+ExplicitGCInvokesConcurrent", "-Drogue.planeswalker=true", "-Dio.netty.tryReflectionSetAccessible=true",
                "-Dfile.encoding=UTF-8", "-jar", JAR);
    }

    static void start() throws IOException {
        // Nothing reads its output, and a full pipe would stop it
        new ProcessBuilder(command(new File(System.getProperty("java.home"))))
                .redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start();
    }
}
