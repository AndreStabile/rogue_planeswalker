package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.model.FModel;
import org.testng.annotations.Test;

import java.util.Map;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/** The deck's colors shown on the map (André, 24/12/2026): how many of the deck's spells have each color. */
public class RogueDeckColorsTest extends AITest {
    // Fails if lands count as a color, a two-color card counts only once, or the colors are out of WUBRG order
    @Test
    public void colorsCountTheSpellsOfEachColor() {
        Deck deck = new Deck();
        deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Lightning Bolt"), 3);
        deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Llanowar Elves"), 2);
        deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Boros Charm"), 1);
        deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Mountain"), 10);
        deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Sol Ring"), 1);
        Map<String, Integer> colors = RogueStandard.deckColorCounts(deck);
        assertEquals(String.join("", colors.keySet()), "WRG", "WUBRG order, only the colors the deck has");
        assertEquals(colors.get("W"), Integer.valueOf(1), "Boros Charm is white");
        assertEquals(colors.get("R"), Integer.valueOf(4), "3 Lightning Bolt and Boros Charm, without the Mountains");
        assertEquals(colors.get("G"), Integer.valueOf(2));
        assertTrue(RogueStandard.deckColorCounts(null).isEmpty());
    }
}
