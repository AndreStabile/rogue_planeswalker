package forge.screens.home.rogue;

import forge.ai.AITest;
import org.testng.annotations.Test;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.image.BufferedImage;

import static org.testng.Assert.*;

/** The screen after a Rogue Planeswalker battle (15/12/2026): dark tint over a blurred board. */
public class RoguePostMatchLookTest extends AITest {

    /** Left half black, right half white: a sharp edge for the blur to soften. */
    @SuppressWarnings("serial")
    private static JPanel halfAndHalf(int w, int h) {
        JPanel p = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, w / 2, h);
                g.setColor(Color.WHITE);
                g.fillRect(w / 2, 0, w - w / 2, h);
            }
        };
        p.setSize(w, h);
        return p;
    }

    @Test
    public void snapshotIsSmallAndBlurred() {
        BufferedImage img = RogueMatchLook.blurredSnapshot(halfAndHalf(800, 400));
        assertNotNull(img);
        assertEquals(img.getWidth(), 800 / RogueMatchLook.SNAPSHOT_SCALE);
        assertEquals(img.getHeight(), 400 / RogueMatchLook.SNAPSHOT_SCALE);
        int y = img.getHeight() / 2;
        int mid = img.getWidth() / 2;
        // far from the edge the colours stay; at the edge they mix into greys
        assertTrue(new Color(img.getRGB(10, y)).getRed() < 30);
        assertTrue(new Color(img.getRGB(img.getWidth() - 10, y)).getRed() > 225);
        int greys = 0;
        for (int x = mid - 4; x <= mid + 4; x++) {
            int r = new Color(img.getRGB(x, y)).getRed();
            if (r > 30 && r < 225) greys++;
        }
        assertTrue(greys >= 4, "the edge is soft: " + greys + " grey pixels");
    }

    @Test
    public void noSnapshotBeforeTheScreenHasASize() {
        assertNull(RogueMatchLook.blurredSnapshot(halfAndHalf(8, 8)));
    }

    @Test
    public void tintHidesMostOfTheBoard() {
        Color tint = RogueMatchLook.POST_MATCH_TINT;
        assertTrue(tint.getAlpha() >= 200, "alpha " + tint.getAlpha());
        // a white card under the tint ends up dark
        double a = tint.getAlpha() / 255.0;
        double shown = 255 * (1 - a) + tint.getRed() * a;
        assertTrue(shown < 50, "white shows as " + shown);
    }
}
