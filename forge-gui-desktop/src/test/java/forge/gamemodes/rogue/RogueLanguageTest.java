package forge.gamemodes.rogue;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import forge.ai.AITest;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.properties.ForgePreferences.FPref;
import java.util.Locale;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** The standalone version speaks Portuguese on a computer in Portuguese, and keeps a language chosen after that. */
public class RogueLanguageTest extends AITest {
    private static final Locale BRAZIL = new Locale("pt", "BR");
    private ForgePreferences preferences;

    @BeforeMethod
    public void freshPreferences() {
        initAndCreateGame();
        preferences = new ForgePreferences();
        preferences.reset();
    }

    @Test
    public void aComputerInPortugueseOpensInPortuguese() {
        assertTrue(RogueLanguage.follow(preferences, BRAZIL));
        assertEquals(preferences.getPref(FPref.UI_LANGUAGE), "pt-BR");
    }

    /** A game opened before this has English written in its file, although nobody chose it. */
    @Test
    public void anEarlierGameInEnglishFollowsToo() {
        preferences.setPref(FPref.UI_LANGUAGE, "en-US");
        assertTrue(RogueLanguage.follow(preferences, new Locale("pt", "PT")));
        assertEquals(preferences.getPref(FPref.UI_LANGUAGE), "pt-BR");
    }

    @Test
    public void aLanguageChosenLaterStays() {
        RogueLanguage.follow(preferences, BRAZIL);
        preferences.setPref(FPref.UI_LANGUAGE, "en-US");
        assertFalse(RogueLanguage.follow(preferences, BRAZIL));
        assertEquals(preferences.getPref(FPref.UI_LANGUAGE), "en-US");
    }

    @Test
    public void otherSystemsAndOtherChoicesAreLeftAlone() {
        assertFalse(RogueLanguage.follow(preferences, Locale.US));
        assertEquals(preferences.getPref(FPref.UI_LANGUAGE), "en-US");
        preferences.setPref(FPref.UI_LANGUAGE, "es-ES");
        RogueLanguage.follow(preferences, BRAZIL);
        assertEquals(preferences.getPref(FPref.UI_LANGUAGE), "es-ES");
    }
}
