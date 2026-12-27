package forge.droid;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import forge.gui.GuiBase;
import forge.gui.interfaces.IProgressBar;
import com.rogueplaneswalker.game.R;
import forge.web.EmbeddedGame;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Unpacks the game's data once per version of the app, then loads the game. It lives as long as the process, so a screen that comes back finds it running. */
final class GameStart {
    /** Told on the main thread. */
    interface Watcher {
        void step(int text, int done, int of);
        void ready(String url);
        void failed(Throwable why);
    }

    private static final String TAG = "Rogue";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Watcher watcher;
    private static boolean running;
    private static String url;

    private GameStart() {
    }

    /** Main thread only, as is everything else that touches the fields. */
    static void watch(final Context context, final Watcher asking) {
        watcher = asking;
        if (url != null) {
            asking.ready(url);
        } else if (!running) {
            running = true;
            final Context app = context.getApplicationContext();
            // Reading card scripts goes deeper than the small stack Android gives a thread
            new Thread(null, () -> load(app), "GameStart", 16 << 20).start();
        }
    }

    static void unwatch(final Watcher leaving) {
        if (watcher == leaving) {
            watcher = null;
        }
    }

    private static void load(final Context context) {
        try {
            final File game = new File(context.getFilesDir(), "game");
            unpack(context, game);
            GuiBase.setIsAndroid(true);
            final String started = EmbeddedGame.start(game, language(), new Progress());
            Log.i(TAG, "Game ready");
            MAIN.post(() -> {
                running = false;
                url = started;
                if (watcher != null) {
                    watcher.ready(started);
                }
            });
        } catch (final Throwable e) {
            Log.e(TAG, "Game did not start", e);
            MAIN.post(() -> {
                running = false;
                if (watcher != null) {
                    watcher.failed(e);
                }
            });
        }
    }

    private static String language() {
        return "pt".equals(Locale.getDefault().getLanguage()) ? "pt-BR" : "en-US";
    }

    private static void unpack(final Context context, final File game) throws IOException, PackageManager.NameNotFoundException {
        final PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
        final String version = info.versionCode + "/" + info.lastUpdateTime;
        final File stamp = new File(game, "res.version");
        if (stamp.isFile() && version.equals(new String(Files.readAllBytes(stamp.toPath()), StandardCharsets.UTF_8))) {
            return;
        }
        Files.deleteIfExists(stamp.toPath());
        final File res = new File(game, "res");
        delete(res);
        final String root = game.getCanonicalPath() + File.separator;
        final byte[] buffer = new byte[1 << 16];
        final int total;
        try (InputStream count = context.getAssets().open("res.count")) {
            total = Integer.parseInt(new String(buffer, 0, count.read(buffer), StandardCharsets.UTF_8).trim());
        }
        int done = 0;
        try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(context.getAssets().open("res.zip"), 1 << 16))) {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                final File file = new File(game, entry.getName());
                if (!file.getCanonicalPath().startsWith(root)) {
                    throw new IOException("Bad name in the game's data: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    file.mkdirs();
                } else {
                    file.getParentFile().mkdirs();
                    try (OutputStream out = Files.newOutputStream(file.toPath())) {
                        for (int read = zip.read(buffer); read >= 0; read = zip.read(buffer)) {
                            out.write(buffer, 0, read);
                        }
                    }
                }
                if (++done % 40 == 0) {
                    tell(R.string.unpacking, done, total);
                }
            }
        }
        Files.write(stamp.toPath(), version.getBytes(StandardCharsets.UTF_8));
    }

    private static void delete(final File file) throws IOException {
        final File[] inside = file.listFiles();
        if (inside != null) {
            for (final File each : inside) {
                delete(each);
            }
        }
        Files.deleteIfExists(file.toPath());
    }

    private static void tell(final int text, final int done, final int of) {
        MAIN.post(() -> {
            if (watcher != null) {
                watcher.step(text, done, of);
            }
        });
    }

    /** Forge's own progress, passed on at most ten times a second. */
    private static final class Progress implements IProgressBar {
        private int maximum = 1;
        private long told;

        @Override
        public void setValue(final int progress) {
            final long now = System.currentTimeMillis();
            if (now - told >= 100) {
                told = now;
                tell(R.string.loading, progress, maximum);
            }
        }

        @Override
        public void reset() {
            tell(R.string.loading, 0, maximum);
        }

        @Override
        public int getMaximum() {
            return maximum;
        }

        @Override
        public void setMaximum(final int value) {
            maximum = Math.max(1, value);
        }

        @Override public void setDescription(final String text) { }
        @Override public void setShowETA(final boolean show) { }
        @Override public void setShowCount(final boolean show) { }
        @Override public void setPercentMode(final boolean percent) { }
    }
}
