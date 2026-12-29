package forge.screens.home.rogue;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import forge.ai.AITest;
import forge.toolbox.FButton;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.testng.annotations.Test;

/** The buttons after MTG Arena's: orange in general, blue on the deck screens (André, 29/12/2026). */
public class RogueButtonsTest extends AITest {

    private static BufferedImage draw(int w, int h, java.util.function.Consumer<Graphics2D> painter) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        NeoLook.smooth(g);
        painter.accept(g);
        g.dispose();
        return image;
    }

    private static int[] average(BufferedImage image, int x0, int y0, int w, int h) {
        long[] sum = new long[3];
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                Color c = new Color(image.getRGB(x, y));
                sum[0] += c.getRed();
                sum[1] += c.getGreen();
                sum[2] += c.getBlue();
            }
        }
        long n = (long) w * h;
        return new int[] {(int) (sum[0] / n), (int) (sum[1] / n), (int) (sum[2] / n)};
    }

    // Fails if the textures leave the game's files or the two color sets are swapped
    @Test
    public void theMainActionIsOrangeAndBlueOnTheDeckScreens() {
        int[] orange = average(draw(240, 60, g -> RogueButtons.pill(g, 10, 10, 220, 40, RogueButtons.Tone.ORANGE, false, false, true)), 40, 15, 160, 30);
        assertTrue(orange[0] > 200 && orange[0] > orange[2] + 120, "not orange: " + java.util.Arrays.toString(orange));
        int[] blue = average(draw(240, 60, g -> RogueButtons.pill(g, 10, 10, 220, 40, RogueButtons.Tone.BLUE, false, false, true)), 40, 15, 160, 30);
        assertTrue(blue[2] > 180 && blue[2] > blue[0] + 80, "not blue: " + java.util.Arrays.toString(blue));
    }

    // Fails if the glow is lost, or the halo no longer lines up with the pill
    @Test
    public void theGlowReachesOutOfThePillOnEverySide() {
        BufferedImage image = draw(300, 140, g -> RogueButtons.pill(g, 50, 45, 200, 50, RogueButtons.Tone.ORANGE, true, false, true));
        int[][] outside = {{150, 40}, {150, 99}, {45, 70}, {254, 70}};
        for (int[] p : outside) {
            assertTrue(new Color(image.getRGB(p[0], p[1]), true).getAlpha() > 20, "no glow at " + p[0] + "," + p[1]);
        }
        assertEquals(new Color(image.getRGB(2, 2), true).getAlpha(), 0, "the glow fills the corners");
        BufferedImage off = draw(300, 140, g -> RogueButtons.pill(g, 50, 45, 200, 50, RogueButtons.Tone.ORANGE, true, false, false));
        assertEquals(new Color(off.getRGB(150, 40), true).getAlpha(), 0, "a disabled button glows");
    }

    // Fails if the map's or the result's main button turns into one of the plain ones
    @Test
    public void theRoleComesFromTheColorTheModeGives() {
        FButton button = new FButton("Teste");
        assertNull(RogueButtons.role(button));
        button.setAccent(RogueMatchLook.BUTTON_PRIMARY);
        assertEquals(RogueButtons.role(button), RogueButtons.Role.PRIMARY);
        button.setAccent(RogueMatchLook.BUTTON_DANGER);
        assertEquals(RogueButtons.role(button), RogueButtons.Role.DANGER);
        button.setAccent(RogueMatchLook.BUTTON_SECONDARY);
        assertNull(RogueButtons.role(button));
        RogueButtons.markPrimary(button);
        assertEquals(RogueButtons.role(button), RogueButtons.Role.PRIMARY);
    }

    // Fails if a button's text no longer fits in it
    @Test
    public void everyDeckButtonHasRoomForItsText() {
        for (NeoLook.Button.Kind kind : new NeoLook.Button.Kind[] {NeoLook.Button.Kind.PRIMARY, NeoLook.Button.Kind.SECONDARY,
                NeoLook.Button.Kind.SEGMENT, NeoLook.Button.Kind.CHIP}) {
            NeoLook.Button button = new NeoLook.Button("Adicionar ao deck", kind);
            Dimension size = button.getPreferredSize();
            assertTrue(size.width >= button.getFontMetrics(button.getFont()).stringWidth(button.getText()) + 16, kind + " " + size);
            assertTrue(size.height >= button.getFontMetrics(button.getFont()).getAscent() + 8, kind + " " + size);
        }
    }
}
