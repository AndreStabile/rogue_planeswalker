package forge.droid.awt;

import forge.droid.RogueApp;

import java.io.IOException;
import java.net.URI;

/** Opens a link outside the game, in the phone's browser. */
public class Desktop {
    private static final Desktop PHONE = new Desktop();

    /** Named as java.awt.Desktop's own. */
    public enum Action { BROWSE }

    public static boolean isDesktopSupported() {
        return true;
    }

    public static Desktop getDesktop() {
        return PHONE;
    }

    public boolean isSupported(final Action action) {
        return true;
    }

    public void browse(final URI uri) throws IOException {
        RogueApp.openLink(uri.toString());
    }
}
