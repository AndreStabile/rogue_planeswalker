package forge.gamemodes.rogue;

import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.item.PaperCard;

/**
 * The cards a Rogue Planeswalker run has won but left out of its deck (André, 26/12/2026, after the Quest deck
 * editor of NeoForge): a card taken out of the deck is kept here and can go back in, both for free. Basic lands are
 * not kept, since they are always there to add. The collection is the deck's sideboard, which the mode does not
 * otherwise use and which stays out of every match.
 */
public final class RogueCollection {

    private RogueCollection() { }

    /** Whether the run keeps a collection: Rogue Planeswalker runs do, and their deck edits cost nothing. */
    public static boolean active(RogueRun run) {
        return run != null && run.isStandard() && run.getCurrentDeck() != null;
    }

    /** The cards kept out of the deck, never null for an active run. */
    public static CardPool cards(RogueRun run) {
        Deck deck = run.getCurrentDeck();
        return deck.getOrCreate(DeckSection.Sideboard);
    }

    private static boolean basic(PaperCard card) {
        return card.getRules().getType().isBasicLand();
    }

    /** Whether n copies of the card can go into the deck: basic lands always, other cards from the collection. */
    public static boolean canAdd(RogueRun run, PaperCard card, int n) {
        return basic(card) || active(run) && cards(run).count(card) >= n;
    }

    /** Cards that left the deck: the collection keeps them. */
    public static void kept(RogueRun run, PaperCard card, int n) {
        if (active(run) && n > 0 && !basic(card)) {
            cards(run).add(card, n);
        }
    }

    /** Cards that went into the deck: they leave the collection. */
    public static void taken(RogueRun run, PaperCard card, int n) {
        if (active(run) && n > 0 && !basic(card)) {
            cards(run).remove(card, Math.min(n, cards(run).count(card)));
        }
    }

    /** How many cards the collection holds. */
    public static int size(RogueRun run) {
        return active(run) ? cards(run).countAll() : 0;
    }
}
