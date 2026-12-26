package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.item.PaperCard;
import forge.model.FModel;
import org.testng.annotations.Test;

import java.util.List;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

/**
 * The run's deck as the viewer shows it (26/12/2026, after NeoForge's Ascent deck view): groups by
 * cost or type, dearest first and lands last, the counts on top, and another art for the same card.
 */
public class RogueDeckViewTest extends AITest {

    private static PaperCard card(String name) {
        return FModel.getMagicDb().getCommonCards().getCard(name);
    }

    private static Deck deck() {
        Deck deck = new Deck("test");
        deck.getMain().add(card("Plains"), 10);
        deck.getMain().add(card("Llanowar Elves"), 4);
        deck.getMain().add(card("Shock"), 2);
        deck.getMain().add(card("Serra Angel"), 1);
        return deck;
    }

    @Test
    public void cardsGoDearestFirstWithLandsLast() {
        List<PaperCard> cards = RogueDeckView.sorted(deck(), false);
        assertEquals(cards.size(), 17);
        assertEquals(cards.get(0).getName(), "Serra Angel");
        assertEquals(cards.get(cards.size() - 1).getName(), "Plains");
        assertEquals(RogueDeckView.groupOf(card("Plains")), RogueDeckView.Group.LANDS);
        assertEquals(RogueDeckView.groupOf(card("Shock")), RogueDeckView.Group.SPELLS);
        assertEquals(RogueDeckView.groupOf(card("Serra Angel")), RogueDeckView.Group.CREATURES);
    }

    @Test
    public void byTypePutsCreaturesBeforeSpellsAndLands() {
        List<PaperCard> cards = RogueDeckView.sorted(deck(), true);
        assertEquals(RogueDeckView.groupOf(cards.get(0)), RogueDeckView.Group.CREATURES);
        assertEquals(RogueDeckView.groupOf(cards.get(5)), RogueDeckView.Group.SPELLS);
        assertEquals(RogueDeckView.groupOf(cards.get(16)), RogueDeckView.Group.LANDS);
    }

    @Test
    public void statsAndTypeLineCountTheDeck() {
        List<PaperCard> cards = RogueDeckView.sorted(deck(), false);
        String stats = RogueDeckView.stats(cards);
        // 7 spells: 4 x 1 + 2 x 1 + 1 x 5 = 11 -> 1.6
        assertTrue(stats.contains("17") && stats.contains("10"), stats);
        assertTrue(stats.contains("1.6") || stats.contains("1,6"), stats);
        String types = RogueDeckView.typeLine(cards);
        assertTrue(types.contains("5") && types.contains("2") && types.contains("10"), types);
    }

    @Test
    public void switchingArtMovesOnlyThatCardsCopies() {
        Deck deck = deck();
        PaperCard elves = deck.getMain().toFlatList().stream()
            .filter(c -> c.getName().equals("Llanowar Elves")).findFirst().orElseThrow();
        List<PaperCard> printings = RogueDeckView.printingsOf(elves);
        assertTrue(printings.size() > 1, "Llanowar Elves has many printings");
        PaperCard other = printings.stream().filter(p -> !p.equals(elves)).findFirst().orElseThrow();
        assertEquals(RogueDeckView.switchPrinting(deck, elves, other, 4), 4);
        assertEquals(deck.getMain().count(other), 4);
        assertEquals(deck.getMain().count(elves), 0);
        assertEquals(deck.getMain().countAll(), 17);
        // never another card's art
        assertEquals(RogueDeckView.switchPrinting(deck, other, card("Shock"), 4), 0);
    }

    // Fails if the editor's mana curve, cost pips or color filter read a card wrong
    @Test
    public void curvePipsAndColorsReadTheCards() {
        int[] curve = RogueDeckView.manaCurve(RogueDeckView.sorted(deck(), false));
        assertEquals(curve.length, RogueDeckView.CURVE_SLOTS);
        // lands do not count: 4 elves and 2 shocks cost 1, the angel 5
        assertEquals(curve[0], 0);
        assertEquals(curve[1], 6);
        assertEquals(curve[5], 1);
        assertEquals(RogueDeckView.pips(card("Serra Angel")), List.of("3", "W", "W"));
        assertEquals(RogueDeckView.pips(card("Plains")), List.of());
        assertEquals(RogueDeckView.colorsOf(card("Shock")), "R");
        assertEquals(RogueDeckView.colorsOf(card("Plains")), "C");
        assertEquals(RogueDeckView.colorsOf(card("Boros Charm")), "WR");
    }
}
