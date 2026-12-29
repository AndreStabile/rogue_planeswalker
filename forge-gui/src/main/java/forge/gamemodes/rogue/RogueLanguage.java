package forge.gamemodes.rogue;

import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import java.io.File;
import java.util.Locale;

/**
 * The language of the version that holds only Rogue Planeswalker: Portuguese on a computer in Portuguese (André, 28/12/2026).
 *
 * <p>The preferences file always names a language, English until the player picks another, so English there does not say that anybody chose
 * it. The system's language is therefore taken once. After that, whatever the player chooses stays.
 */
public final class RogueLanguage {
    static final String PORTUGUESE = "pt-BR";

    private RogueLanguage() {
    }

    /**
     * Call it before anything reads the language. Portugal's system gets the same translation, the only one in Portuguese.
     *
     * @param system the language the system shows. The PC versions ask for it, because iOS lacks Locale.Category and links this class too.
     */
    public static void followSystem(ForgePreferences preferences, Locale system) {
        if (follow(preferences, system)) {
            // The first opening comes here before the game has made its folders
            new File(ForgeConstants.MAIN_PREFS_FILE).getParentFile().mkdirs();
            preferences.save();
        }
    }

    /** Returns whether a preference changed. */
    static boolean follow(ForgePreferences preferences, Locale system) {
        if (!"pt".equals(system.getLanguage()) || preferences.getPrefBoolean(FPref.ROGUE_LANGUAGE_FOLLOWED)) {
            return false;
        }
        if (FPref.UI_LANGUAGE.getDefault().equals(preferences.getPref(FPref.UI_LANGUAGE))) {
            preferences.setPref(FPref.UI_LANGUAGE, PORTUGUESE);
        }
        preferences.setPref(FPref.ROGUE_LANGUAGE_FOLLOWED, "true");
        return true;
    }
}
