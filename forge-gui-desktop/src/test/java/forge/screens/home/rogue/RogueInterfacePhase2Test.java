package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueStandard;
import org.testng.annotations.Test;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.testng.Assert.*;

/**
 * Phase 2 of the new look (decided 14/12/2026): the shop's drawn booster packs and the art crop
 * used for opponents on the map and for the planeswalker portrait.
 */
public class RogueInterfacePhase2Test {

    @Test
    public void boosterPackHasCardProportionsAndIsCached() {
        BufferedImage pack = BoosterArt.render("FDN", "Fundamentos", "Play Booster");
        assertEquals(pack.getWidth(), BoosterArt.WIDTH);
        assertEquals(pack.getHeight(), BoosterArt.HEIGHT);
        assertSame(BoosterArt.render("FDN", "Fundamentos", "Play Booster"), pack);
        // the corners stay transparent (the pack is a rounded shape), the middle is painted
        assertEquals(pack.getRGB(0, 0) >>> 24, 0);
        assertTrue((pack.getRGB(BoosterArt.WIDTH / 2, BoosterArt.HEIGHT / 2) >>> 24) > 0);
    }

    @Test
    public void everyShopSetGetsItsOwnColor() {
        Set<Integer> colors = new HashSet<>();
        for (String set : RogueStandard.BOOSTER_SETS) {
            Color c = BoosterArt.setColor(set);
            assertEquals(c, BoosterArt.setColor(set.toLowerCase()), set);
            colors.add(c.getRGB());
        }
        // at most two of the 20 sets may share a hue
        assertTrue(colors.size() >= RogueStandard.BOOSTER_SETS.size() - 2, colors.size() + " colors");
    }

    @Test
    public void longSetNamesWrapIntoThreeLines() {
        BufferedImage img = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Font font = new Font(Font.SANS_SERIF, Font.BOLD, 38);
        List<String> lines = BoosterArt.wrap(g, "Marvel Super Heroes and a very long subtitle that keeps going",
            font, BoosterArt.WIDTH - 70, 3);
        assertEquals(lines.size(), 3);
        assertTrue(lines.get(2).endsWith("…"));
        assertEquals(BoosterArt.wrap(g, "Aetherdrift", font, BoosterArt.WIDTH - 70, 3), List.of("Aetherdrift"));
        g.dispose();
    }

    @Test
    public void artCropFillsTheMapNode() {
        BufferedImage card = new BufferedImage(488, 680, BufferedImage.TYPE_INT_ARGB);
        BufferedImage art = NodePlaneboundPanel.cropArt(card);
        // the map node is 250x180; the crop keeps that shape and stays inside the art box
        assertEquals(art.getWidth() / (double) art.getHeight(), 250 / 180.0, 0.02);
        assertTrue(art.getHeight() < card.getHeight() * 0.5, art.getHeight() + "");
    }
}
