package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.toolbox.FButton;
import org.testng.annotations.Test;

import java.awt.Color;

import static org.testng.Assert.*;

/** The mode's own button colours (14/12/2026). The fanned hand was removed on 15/12/2026 at André's request. */
public class RogueButtonColorsTest extends AITest {

    @Test
    public void buttonColoursReadWell() {
        assertEquals(FButton.accentText(RogueMatchLook.BUTTON_PRIMARY), new Color(0x1B, 0x14, 0x0C), "dark text on amber");
        assertEquals(FButton.accentText(RogueMatchLook.BUTTON_SECONDARY), Color.WHITE);
        assertEquals(FButton.accentText(RogueMatchLook.BUTTON_DANGER), Color.WHITE);
        for (Color c : new Color[]{RogueMatchLook.BUTTON_PRIMARY, RogueMatchLook.BUTTON_SECONDARY, RogueMatchLook.BUTTON_DANGER}) {
            assertTrue(contrast(c, FButton.accentText(c)) >= 4.5, "WCAG AA contrast for " + c);
        }

        // the colours differ enough from each other to tell the main action apart
        assertTrue(contrast(RogueMatchLook.BUTTON_PRIMARY, RogueMatchLook.BUTTON_SECONDARY) >= 3);
        // (painting needs the loaded skin; the screenshots of RogueScreenshots show the buttons)
    }

    private static double luminance(Color c) {
        double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
        for (int i = 0; i < 3; i++) {
            v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double contrast(Color a, Color b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
}
