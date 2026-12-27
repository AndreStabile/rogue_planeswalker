package forge.gamemodes.rogue.awt;

import forge.GuiDesktop;
import forge.card.mana.ManaCostShard;
import forge.gamemodes.rogue.RogueNeoRelics;
import forge.gamemodes.rogue.RogueRelicArt;
import forge.gamemodes.rogue.RogueStandard;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgeConstants;
import forge.util.Localizer;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

public class RelicCardPainterTest {
    @BeforeClass
    public void setUp() {
        GuiBase.setInterface(new GuiDesktop());
        Localizer.getInstance().initialize("en-US", ForgeConstants.LANG_DIR);
    }

    // Fails if a relic's text only fits its box in letters too small to read
    @Test
    public void everyRelicsTextFitsAtAReadableSize() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        for (String id : RogueRelicArt.entries().keySet()) {
            int size = RelicCardPainter.rulesSize(g, RogueStandard.relicNameAndText(id)[1]);
            assertTrue(size >= 15, id + " needs size " + size);
        }
        g.dispose();
    }

    // Fails if a mana symbol is left in the text as letters, or text beside one is lost
    @Test
    public void symbolsAreCutOutOfTheText() {
        assertEquals(ManaText.parts("add {B}{B}."), List.of("add ", "{B}", "{B}", "."));
        assertEquals(ManaText.parts("no symbol"), List.of("no symbol"));
    }

    // Fails if the deck editor has no picture for a mana symbol a card's cost can have
    @Test
    public void everyManaSymbolHasItsPicture() {
        for (ManaCostShard shard : ManaCostShard.values()) {
            assertNotNull(ManaText.picture(shard.toShortString(), 16), shard + " (" + shard.toShortString() + ") has no picture");
        }
        for (int generic = 0; generic <= 16; generic++) {
            assertNotNull(ManaText.picture(String.valueOf(generic), 16), generic + " has no picture");
        }
    }

    // Fails if a legendary relic loses the crown over its name
    @Test
    public void onlyALegendaryRelicHasACrown() {
        String legendary = "std_relic_neo_aegis_eternal";
        String common = "std_relic_serras_aegis";
        assertEquals(RogueNeoRelics.entry(legendary).rarity(), RogueNeoRelics.Rarity.LEGENDARY);
        assertTrue(RogueRelicArt.entries().containsKey(common), common);
        int crowned = RelicCardPainter.draw(legendary, null, 1).getRGB(244, 13);
        int plain = RelicCardPainter.draw(common, null, 1).getRGB(244, 13);
        assertNotEquals(crowned, plain);
    }
}
