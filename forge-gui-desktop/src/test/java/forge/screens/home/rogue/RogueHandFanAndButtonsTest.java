package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.toolbox.FButton;
import forge.view.arcane.HandFan;
import org.testng.annotations.Test;

import java.awt.Color;

import static org.testng.Assert.*;

/** The fanned hand and the mode's own button colours (14/12/2026). */
public class RogueHandFanAndButtonsTest extends AITest {

    @Test
    public void fanOpensFromTheMiddleSymmetrically() {
        int n = 7;
        int h = 280;
        assertEquals(HandFan.angle(3, n), 0.0, 1e-9, "the middle card stands upright");
        assertEquals(HandFan.dip(3, n, h), 0, "the middle card does not dip");
        assertEquals(HandFan.angle(0, n), -Math.toRadians(HandFan.MAX_ANGLE_DEGREES), 1e-9);
        assertEquals(HandFan.angle(6, n), Math.toRadians(HandFan.MAX_ANGLE_DEGREES), 1e-9);
        assertEquals(HandFan.dip(0, n, h), (int) Math.round(HandFan.MAX_DIP * h));
        for (int i = 0; i < n; i++) {
            assertEquals(HandFan.angle(i, n), -HandFan.angle(n - 1 - i, n), 1e-9, "symmetric tilt at " + i);
            assertEquals(HandFan.dip(i, n, h), HandFan.dip(n - 1 - i, n, h), "symmetric dip at " + i);
        }
        // the dip is a curve: it grows faster towards the ends
        int step1 = HandFan.dip(2, n, h) - HandFan.dip(3, n, h);
        int step3 = HandFan.dip(0, n, h) - HandFan.dip(1, n, h);
        assertTrue(step3 > step1, step1 + " vs " + step3);
    }

    @Test
    public void smallHandsOpenLessAndOneCardStaysStraight() {
        assertEquals(HandFan.angle(0, 1), 0.0, 1e-9);
        assertEquals(HandFan.dip(0, 1, 280), 0);
        double twoCards = Math.abs(HandFan.angle(0, 2));
        double fullHand = Math.abs(HandFan.angle(0, 7));
        double bigHand = Math.abs(HandFan.angle(0, 12));
        assertTrue(twoCards > 0 && twoCards < fullHand, twoCards + " vs " + fullHand);
        assertEquals(bigHand, fullHand, 1e-9, "the tilt never passes the maximum");
    }

    @Test
    public void tiltFitsInsideTheCardPanel() {
        // A card panel keeps room for a 90 degree tap: 0.207 of the card width at the left and 0.13 at the
        // top. A card tilted around its centre must stay inside that room.
        double w = 200;
        double h = w * 3.5 / 2.5;
        double a = Math.toRadians(HandFan.MAX_ANGLE_DEGREES);
        double sideShift = (w / 2) * (1 - Math.cos(a)) + (h / 2) * Math.sin(a);
        double topShift = (h / 2) * (1 - Math.cos(a)) + (w / 2) * Math.sin(a);
        assertTrue(sideShift < 0.207 * w, "side " + sideShift);
        assertTrue(topShift < 0.13 * w, "top " + topShift);
    }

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
