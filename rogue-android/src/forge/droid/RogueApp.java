package forge.droid;

import android.app.Application;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Gives the game's code, which knows no Android, the few things it asks the phone for. */
public final class RogueApp extends Application {
    private static Context context;

    @Override
    public void onCreate() {
        super.onCreate();
        context = this;
        // The package of only this mode, as in the Windows version
        System.setProperty("rogue.planeswalker", "true");
        System.setProperty("java.awt.headless", "true");
        // Netty reaches into the JVM's memory unless told not to, and has no native library for phones
        System.setProperty("io.netty.noUnsafe", "true");
        System.setProperty("io.netty.transport.noNative", "true");
        // Nor may it swap the lists inside Android's own network classes
        System.setProperty("io.netty.noKeySetOptimization", "true");
    }

    /** Opens a web link in the phone's browser. */
    public static void openLink(final String url) {
        final Uri uri = Uri.parse(url);
        if (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme())) {
            return;
        }
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (final ActivityNotFoundException e) {
            android.util.Log.w("Rogue", "No browser for " + url);
        }
    }
}
