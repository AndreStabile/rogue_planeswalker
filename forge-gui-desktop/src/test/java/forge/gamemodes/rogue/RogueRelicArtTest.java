package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.item.PaperCard;
import forge.screens.home.rogue.RelicPictures;
import org.testng.annotations.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

import static org.testng.Assert.*;

/** The art of the relics, from Art Cards, asked for by André on 24/12/2026: the relics had no picture. */
public class RogueRelicArtTest extends AITest {

    // Fails if a relic of the mode has no Art Card, or its entry has no address, painter or Art Card name
    @Test
    public void everyRelicHasAnArtCard() {
        int relics = 0;
        for (ChestEffect relic : ChestEffect.values()) {
            if (!relic.isStandardRelic()) {
                continue;
            }
            relics++;
            RogueRelicArt.Entry entry = RogueRelicArt.entry(relic.getId());
            assertNotNull(entry, relic.getId() + " has no art");
            assertTrue(entry.url().startsWith("https://cards.scryfall.io/art_crop/"), entry.url());
            assertFalse(entry.artist().isBlank(), relic.getId());
            assertFalse(entry.artCard().isBlank(), relic.getId());
        }
        assertEquals(RogueRelicArt.entries().size(), relics, "the list names a relic the mode does not have");
    }

    // Fails if a relic's card is not recognised by its name, or another card is taken for a relic
    // Fails if a relic that acts in the shop (no effect card) is shown without its card's name and rules
    @Test
    public void aShopRelicIsNamedByItsCard() {
        final String[] stamp = RogueStandard.relicNameAndText("std_relic_ravnican_curio_stamp");
        assertNotNull(stamp);
        final PaperCard card = RogueStandard.relicCard(
            ChestEffect.STD_RELIC_RAVNICAN_CURIO_STAMP);
        assertNotNull(card, "the shop relic has no card");
        assertEquals(stamp[0], RogueStandard.displayName(card.getName()));
        assertFalse(stamp[1].isEmpty());
    }

    @Test
    public void aRelicsCardIsKnownByItsName() {
        for (ChestEffect relic : ChestEffect.values()) {
            if (relic.isStandardRelic()) {
                PaperCard card = RogueStandard.relicCard(relic);
                assertNotNull(card, relic.getId());
                assertEquals(RogueRelicArt.relicIdOfCard(card.getName()), relic.getId(), card.getName());
            }
        }
        assertNull(RogueRelicArt.relicIdOfCard("Plains"));
        assertNull(RogueRelicArt.relicIdOfCard(RogueStandard.BOOSTER_CARD_PREFIX + "Foundations"));
        assertNull(RogueRelicArt.relicIdOfCard(null));
    }

    @Test
    public void theListSkipsCommentsAndBrokenLines() {
        java.util.Map<String, RogueRelicArt.Entry> parsed = RogueRelicArt.parse(List.of(
            "# a comment", "", "a|https://x/a.jpg|Painter|Card (SET 1)", "b|not an address|P|C", "c|https://x/c.jpg|P",
            "d|https://x/d.jpg|P|C|17,3"));
        assertEquals(parsed.keySet(), java.util.Set.of("a", "d"));
        assertEquals(parsed.get("a").artist(), "Painter");
        assertEquals(parsed.get("a").trimTop(), 0);
        assertEquals(parsed.get("d").trimTop(), 17);
        assertEquals(parsed.get("d").trimBottom(), 3);
    }

    // Fails if the desktop does not give a relic's card the downloaded art, or gives art to a card that is no relic
    @Test
    public void theDesktopDrawsARelicWithItsArt() throws Exception {
        String id = ChestEffect.STD_RELIC_SERRAS_AEGIS.getId();
        File file = RogueRelicArt.file(id);
        boolean existed = file.isFile();
        File parent = file.getParentFile();
        assertTrue(parent.isDirectory() || parent.mkdirs());
        if (!existed) {
            BufferedImage red = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = red.createGraphics();
            g.setColor(Color.RED);
            g.fillRect(0, 0, 40, 30);
            g.dispose();
            assertTrue(ImageIO.write(red, "jpg", file));
        }
        try {
            PaperCard card = RogueStandard.relicCard(ChestEffect.STD_RELIC_SERRAS_AEGIS);
            BufferedImage art = RelicPictures.art(card);
            assertNotNull(art, "the relic's card has no art");
            if (!existed) {
                assertEquals(art.getWidth(), 40);
            }
            BufferedImage drawn = RelicPictures.card(card, 1);
            assertEquals(drawn.getWidth(), 488);
            assertEquals(new Color(drawn.getRGB(0, 0), true).getAlpha(), 0, "the card's corner is not round");
            if (!existed) {
                Color middle = new Color(drawn.getRGB(244, 230));
                assertTrue(middle.getRed() > 200 && middle.getGreen() < 60, "the art box does not show the art: " + middle);
            }
            assertNull(RelicPictures.card(RogueStandard.boosterCard("FDN"), 1), "a booster was drawn as a relic");
            assertNull(RelicPictures.art(RogueStandard.boosterCard("FDN")), "a booster was given a relic's art");
        } finally {
            if (!existed) {
                file.delete();
            }
        }
    }
}
