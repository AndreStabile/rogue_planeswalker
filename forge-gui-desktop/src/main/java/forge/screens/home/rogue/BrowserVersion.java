package forge.screens.home.rogue;

import java.io.File;
import java.io.IOException;
import java.lang.ProcessBuilder.Redirect;
import java.util.List;

import forge.Singletons;
import forge.gamemodes.rogue.RogueStandard;
import forge.screens.deckeditor.CDeckEditorUI;
import forge.sound.SoundSystem;
import forge.toolbox.FOptionPane;

/**
 * "Play in the browser", from the standalone version's home screen: the package has a single
 * executable, so the browser version (forge-web.jar, next to forge.jar) starts from here. The two
 * share the saves, so the program closes when the browser version starts.
 */
final class BrowserVersion {
    static final String JAR = "forge-web.jar";

    private BrowserVersion() {
    }

    /** Whether this copy of the game has the browser version; the launcher starts the game in the jars' folder. */
    static boolean isAvailable() {
        return new File(JAR).isFile();
    }

    /** The command that starts the browser version, with the Java that runs this program. */
    static List<String> command(final File javaHome) {
        final File windowless = new File(javaHome, "bin" + File.separator + "javaw.exe");
        final File java = windowless.isFile() ? windowless : new File(javaHome, "bin" + File.separator + "java");
        return List.of(java.getPath(), "-Xmx3g", "-XX:+ExplicitGCInvokesConcurrent", "-D" + RogueBrand.PROPERTY + "=true",
                "-Dio.netty.tryReflectionSetAccessible=true", "-Dfile.encoding=UTF-8", "-jar", JAR);
    }

    /** Asks, starts the browser version and closes the program. */
    static void open() {
        final String title = RogueStandard.message("lblRogueHubBrowser");
        String prompt = RogueStandard.message("lblRogueHubBrowserConfirm");
        final boolean playing = Singletons.getControl().hasCurrentMatches();
        if (playing) {
            prompt = RogueStandard.message("lblOneOrMoreGamesActive") + ". " + prompt;
        }
        if (!FOptionPane.showConfirmDialog(prompt, title, RogueStandard.message("lblRogueHubBrowserOpen"),
                RogueStandard.message("lblCancel"), !playing)
                || !CDeckEditorUI.SINGLETON_INSTANCE.canSwitchAway(true)) {
            return;
        }
        try {
            start();
        } catch (final IOException e) {
            FOptionPane.showErrorDialog(RogueStandard.message("lblRogueHubBrowserFailed", e.getMessage()), title);
            return;
        }
        SoundSystem.instance.dispose();
        System.exit(0);
    }

    /** Starts the browser version on its own: it keeps running after this program closes. */
    static Process start() throws IOException {
        // nothing reads its output, and a full pipe would stop it
        return new ProcessBuilder(command(new File(System.getProperty("java.home"))))
                .redirectOutput(Redirect.DISCARD).redirectError(Redirect.DISCARD).start();
    }
}
