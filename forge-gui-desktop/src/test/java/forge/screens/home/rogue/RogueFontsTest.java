package forge.screens.home.rogue;

import forge.ai.AITest;
import org.testng.annotations.Test;

import java.awt.Font;
import java.io.File;

import static org.testng.Assert.*;

/** The mode's fonts (26/12/2026): titles in Grenze, text and numbers in Source Sans 3. */
public class RogueFontsTest extends AITest {
    private static final String PORTUGUESE = "áàâãéêíóôõúüçÁÀÂÃÉÊÍÓÔÕÚÜÇ0123456789—–·×…“”’!?%";

    @Test
    public void bundledFontsAreUsed() {
        assertEquals(RogueFonts.title(20).getFamily(), "Rogue Title");
        assertEquals(RogueFonts.text(14).getFamily(), "Source Sans 3");
        assertEquals(RogueFonts.bold(14).getFontName(), "Source Sans 3 Bold");
        assertTrue(new File(RogueFonts.textFile()).isFile(), RogueFonts.textFile());
    }

    @Test
    public void fontsShowPortuguese() {
        for (Font font : new Font[] {RogueFonts.title(20), RogueFonts.text(14), RogueFonts.bold(14)}) {
            assertEquals(font.canDisplayUpTo(PORTUGUESE), -1, font.getFontName());
        }
    }

    @Test
    public void titlesUseTheTextFontsDigits() {
        java.awt.font.FontRenderContext frc = new java.awt.font.FontRenderContext(null, true, true);
        for (char digit = '0'; digit <= '9'; digit++) {
            String s = String.valueOf(digit);
            assertEquals(RogueFonts.title(100).createGlyphVector(frc, s).getVisualBounds().getHeight(),
                    RogueFonts.bold(100).createGlyphVector(frc, s).getVisualBounds().getHeight(), 1.0, s);
        }
    }

    @Test
    public void theSkinsBoldTextUsesTheBoldCut() {
        Font bold = RogueFonts.skinFont(RogueFonts.text(1), Font.BOLD, 14);
        assertEquals(bold.getFontName(), "Source Sans 3 Bold");
        assertEquals(bold.getSize(), 14);
        Font other = new Font(Font.DIALOG, Font.PLAIN, 1);
        assertEquals(RogueFonts.skinFont(other, Font.BOLD, 14), other.deriveFont(Font.BOLD, 14f), "plain Forge keeps its fonts");
    }
}
