package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.CardPool;
import forge.deck.DeckSection;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.item.PaperCard;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * The run's collection (André, 26/12/2026, after the Quest deck editor of NeoForge): a card taken out of the deck is
 * kept and can go back in, both for free; basic lands are always there; the collection stays out of the match.
 */
public class RogueCollectionTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueRun newRun() {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getName().startsWith("Ajani")).findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateStandardPath(run, 3);
        return run;
    }

    private static PaperCard aSpell(RogueRun run) {
        return run.getCurrentDeck().getMain().toFlatList().stream()
            .filter(c -> !c.getRules().getType().isBasicLand()).findFirst().orElseThrow();
    }

    @Test
    public void takingACardOutIsFreeAndKeepsIt() {
        RogueRun run = newRun();
        assertTrue(RogueCollection.active(run));
        assertEquals(run.getRemovalCredits(), 0);
        CardPool main = run.getCurrentDeck().getMain();
        PaperCard spell = aSpell(run);
        int before = main.count(spell);
        RogueDeckEdits edits = new RogueDeckEdits(run);

        String refusal = edits.remove(List.of(Map.entry(spell, 1)), () -> main.remove(spell, 1));
        assertNull(refusal, "taking a card out was refused with no removal credit");
        assertEquals(main.count(spell), before - 1);
        assertEquals(RogueCollection.cards(run).count(spell), 1, "the card was not kept");
        assertEquals(run.getRemovalCredits(), 0);

        // it goes back in, and leaves the collection
        assertTrue(edits.canAdd(List.of(Map.entry(spell, 1))));
        assertFalse(edits.canAdd(List.of(Map.entry(spell, 2))), "more copies than kept could go in");
        main.add(spell, 1);
        edits.added(List.of(Map.entry(spell, 1)));
        assertEquals(main.count(spell), before);
        assertEquals(RogueCollection.size(run), 0);

        // undoing the return keeps it again
        edits.undo(edit -> main.remove(spell, 1));
        assertEquals(RogueCollection.cards(run).count(spell), 1);
    }

    @Test
    public void basicLandsAreAlwaysThereAndNeverKept() {
        RogueRun run = newRun();
        PaperCard plains = run.basicLands().get(0);
        assertTrue(RogueCollection.canAdd(run, plains, 20));
        RogueCollection.kept(run, plains, 3);
        assertEquals(RogueCollection.size(run), 0);
    }

    @Test
    public void theCollectionStaysOutOfTheMatch() {
        RogueRun run = newRun();
        PaperCard spell = aSpell(run);
        run.getCurrentDeck().getMain().remove(spell, 1);
        RogueCollection.kept(run, spell, 1);
        CardPool side = RogueStandard.toMatchDeck(run.getCurrentDeck()).get(DeckSection.Sideboard);
        assertTrue(side == null || side.isEmpty(), "the collection went into the match");
        assertEquals(RogueCollection.cards(run).count(spell), 1, "making the match deck emptied the collection");
    }

    // Fails if "Complete" does not bring the deck to the act's minimum with the deck's own color, or adds lands to a full deck
    @Test
    public void completeAddsBasicsUpToTheMinimumInTheDeckColors() {
        RogueRun run = newRun();
        int minimum = RogueStandard.minimumDeckSize(run, run.getCurrentBattleNumber());
        // take spells out until the deck is three short
        while (RogueStandard.countMain(run.getCurrentDeck()) > minimum - 3) {
            run.getCurrentDeck().getMain().remove(aSpell(run), 1);
        }
        java.util.List<java.util.Map.Entry<PaperCard, Integer>> lands = RogueDeckView.basicsToComplete(run);
        int added = lands.stream().mapToInt(java.util.Map.Entry::getValue).sum();
        assertEquals(added, 3);
        // Ajani's deck is white: only Plains
        for (java.util.Map.Entry<PaperCard, Integer> e : lands) {
            assertEquals(e.getKey().getName(), "Plains");
            run.getCurrentDeck().getMain().add(e.getKey(), e.getValue());
        }
        assertEquals(RogueStandard.countMain(run.getCurrentDeck()), minimum);
        assertTrue(RogueDeckView.basicsToComplete(run).isEmpty(), "a full deck got more lands");
    }
}
