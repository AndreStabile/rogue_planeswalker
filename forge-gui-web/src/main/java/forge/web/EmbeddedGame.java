package forge.web;

import forge.error.ExceptionHandler;
import forge.gui.GuiBase;
import forge.gui.interfaces.IProgressBar;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.web.rogue.WebRogue;
import forge.util.Localizer;

import java.io.File;

/**
 * Starts Forge and its web server inside another program, which shows the page itself. The Android app is that
 * program. It has no console, no browser to open and no process of its own to quit.
 */
public final class EmbeddedGame {
    private static ServerControl service;

    private EmbeddedGame() {
    }

    /**
     * Loads the game and returns the link of its page. A second call returns the link of the game that already runs.
     *
     * @param assets the folder that holds res. Saves and downloaded pictures go into data and cache beside it.
     * @param language the language to start with, such as pt-BR, used until the player chooses another
     */
    public static synchronized String start(final File assets, final String language, final IProgressBar progress) throws InterruptedException {
        if (service == null) {
            final WebGuiBase ui = new WebGuiBase(assets);
            GuiBase.setInterface(ui);
            ExceptionHandler.registerErrorHandling();
            GuiBase.logHWInfo();
            final boolean firstStart = !new File(ForgeConstants.MAIN_PREFS_FILE).exists();
            final ForgePreferences preferences = FModel.getPreferences();
            if (firstStart && new File(ForgeConstants.LANG_DIR, language + ".properties").isFile()) {
                preferences.setPref(FPref.UI_LANGUAGE, language);
                preferences.save();
            }
            Localizer.getInstance().initialize(preferences.getPref(FPref.UI_LANGUAGE), ForgeConstants.LANG_DIR);
            FModel.initialize(progress, prefs -> null, false);
            WebRogue.readAhead();
            service = new ServerControl(ui, 0, () -> { }, true);
            service.quitWhenEmpty(false);
        }
        service.start();
        return service.url();
    }
}
