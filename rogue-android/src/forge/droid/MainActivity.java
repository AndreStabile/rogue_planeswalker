package forge.droid;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import com.rogueplaneswalker.game.R;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The app's one screen: the loading picture, then the game's page. */
public final class MainActivity extends Activity implements GameStart.Watcher {
    /** The page's colors come from CSS color-mix, which Chrome has had since this version, of March 2023. */
    private static final int OLDEST_BROWSER = 111;
    private static final Pattern BROWSER = Pattern.compile("Chrome/(\\d+)");

    private FrameLayout root;
    private LinearLayout loading;
    private TextView label;
    private ProgressBar bar;
    private Button retry;
    private WebView page;

    @Override
    protected void onCreate(final Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        // The battle's page has no room on a phone held sideways, and asks to be turned upright. A tablet plays both ways
        if (getResources().getConfiguration().smallestScreenWidthDp < 600) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            clearOfEdges(view, insets);
            return insets;
        });
        buildLoading();
        // Only the build that the automatic tests drive
        WebView.setWebContentsDebuggingEnabled((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0);
        setContentView(root);
        GameStart.watch(this, this);
    }

    /** Keeps the page off the camera's hole and above the keyboard. The bars are hidden and take no room. */
    private static void clearOfEdges(final View view, final WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            final android.graphics.Insets edge = insets.getInsets(WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(edge.left, edge.top, edge.right, edge.bottom);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && insets.getDisplayCutout() != null) {
            view.setPadding(insets.getDisplayCutout().getSafeInsetLeft(), insets.getDisplayCutout().getSafeInsetTop(),
                    insets.getDisplayCutout().getSafeInsetRight(), insets.getDisplayCutout().getSafeInsetBottom());
        }
    }

    private void buildLoading() {
        final int dp = Math.round(getResources().getDisplayMetrics().density);
        loading = new LinearLayout(this);
        loading.setOrientation(LinearLayout.VERTICAL);
        loading.setGravity(Gravity.CENTER);
        final ImageView emblem = new ImageView(this);
        emblem.setImageResource(R.drawable.emblem);
        loading.addView(emblem, new LinearLayout.LayoutParams(128 * dp, 128 * dp));
        final TextView name = new TextView(this);
        name.setText("Rogue Planeswalker");
        name.setTypeface(Typeface.createFromAsset(getAssets(), "title.ttf"));
        name.setTextSize(30);
        name.setGravity(Gravity.CENTER);
        name.setTextColor(getColor(R.color.gold));
        name.setPadding(0, 8 * dp, 0, 16 * dp);
        loading.addView(name);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loading.addView(bar, new LinearLayout.LayoutParams(260 * dp, LinearLayout.LayoutParams.WRAP_CONTENT));
        label = new TextView(this);
        label.setTextSize(15);
        label.setGravity(Gravity.CENTER);
        label.setTextColor(0xffeee2c6);
        label.setPadding(24 * dp, 8 * dp, 24 * dp, 8 * dp);
        loading.addView(label);
        retry = new Button(this);
        retry.setText(R.string.retry);
        retry.setVisibility(View.GONE);
        retry.setOnClickListener(v -> begin());
        loading.addView(retry, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        label.setText(R.string.loading);
        bar.setIndeterminate(true);
        root.addView(loading, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private void begin() {
        retry.setVisibility(View.GONE);
        bar.setVisibility(View.VISIBLE);
        bar.setIndeterminate(true);
        label.setText(R.string.loading);
        GameStart.watch(this, this);
    }

    @Override
    public void step(final int text, final int done, final int of) {
        label.setText(text);
        bar.setIndeterminate(false);
        bar.setMax(of);
        bar.setProgress(done);
    }

    @Override
    public void failed(final Throwable why) {
        bar.setVisibility(View.GONE);
        retry.setVisibility(View.VISIBLE);
        label.setText(getString(R.string.failed) + "\n" + why);
    }

    @Override
    public void ready(final String url) {
        page = new WebView(this);
        page.setBackgroundColor(getColor(R.color.ground));
        final WebSettings settings = page.getSettings();
        final Matcher browser = BROWSER.matcher(settings.getUserAgentString());
        if (browser.find() && Integer.parseInt(browser.group(1)) < OLDEST_BROWSER) {
            page.destroy();
            page = null;
            askForNewerBrowser(browser.group(1));
            return;
        }
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        // The page sizes its own text for small screens
        settings.setTextZoom(100);
        final String home = Uri.parse(url).getAuthority();
        page.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(final WebView view, final int percent) {
                Log.i("Rogue", "Page at " + percent + "%");
            }

            @Override
            public boolean onConsoleMessage(final ConsoleMessage said) {
                Log.i("Rogue", "Page: " + said.message() + " (" + said.sourceId() + ":" + said.lineNumber() + ")");
                return true;
            }
        });
        page.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(final WebView view, final WebResourceRequest request) {
                if (home.equals(request.getUrl().getAuthority())) {
                    return false;
                }
                RogueApp.openLink(request.getUrl().toString());
                return true;
            }

            @Override
            public void onPageCommitVisible(final WebView view, final String at) {
                // Not when the page has finished: that waits for the card pictures, which come from the internet
                Log.i("Rogue", "Page shown");
                loading.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(final WebView view, final WebResourceRequest request, final WebResourceError error) {
                Log.w("Rogue", "Page error: " + error.getDescription() + " " + request.getUrl().getPath());
            }

            @Override
            public boolean onRenderProcessGone(final WebView view, final RenderProcessGoneDetail detail) {
                // Android took the page's memory back. The game itself still runs, so its page is only opened again
                root.removeView(view);
                view.destroy();
                loading.setVisibility(View.VISIBLE);
                ready(url);
                return true;
            }
        });
        root.addView(page, 0, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        page.loadUrl(url);
    }

    /** An old browser would only show a black page. The store updates it, and Android then closes the app by itself. */
    private void askForNewerBrowser(final String version) {
        Log.w("Rogue", "Browser too old: " + version);
        final PackageInfo browser = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? WebView.getCurrentWebViewPackage() : null;
        final String id = browser == null ? "com.google.android.webview" : browser.packageName;
        bar.setVisibility(View.GONE);
        label.setText(getString(R.string.old_browser, version));
        retry.setText(R.string.update);
        retry.setVisibility(View.VISIBLE);
        retry.setOnClickListener(v -> RogueApp.openLink("https://play.google.com/store/apps/details?id=" + id));
    }

    @Override
    public void onWindowFocusChanged(final boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            hideBars();
        }
    }

    @SuppressWarnings("deprecation")
    private void hideBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            final WindowInsetsController bars = getWindow().getInsetsController();
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    /**
     * Back closes what is open on the page: a zoomed card, a zone, a menu. With nothing to close it leaves the game as it is,
     * as the home button does, so that a battle is never lost by a slip.
     */
    @Override
    public void onBackPressed() {
        if (page == null || loading.getVisibility() == View.VISIBLE) {
            moveTaskToBack(true);
            return;
        }
        page.evaluateJavascript("!!(window.pressBack && pressBack())", closed -> {
            Log.i("Rogue", "Back closed something: " + closed);
            if (!"true".equals(closed)) {
                moveTaskToBack(true);
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (page != null) {
            page.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (page != null) {
            page.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        GameStart.unwatch(this);
        if (page != null) {
            page.destroy();
        }
        super.onDestroy();
    }
}
