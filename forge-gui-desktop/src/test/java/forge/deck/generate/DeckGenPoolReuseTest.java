package forge.deck.generate;

import forge.ai.AITest;
import forge.card.CardDb;
import forge.card.CardDb.CardArtPreference;
import forge.deck.CardPool;
import forge.deck.DeckFormat;
import forge.deck.generation.DeckGenPool;
import forge.deck.generation.DeckGenerator2Color;
import forge.item.PaperCard;
import forge.model.FModel;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertSame;

/**
 * The random deck generator keeps its pool of cards between decks and looks cards up by name: the
 * decks must keep the print that the art preference picks, also after the preference changes.
 */
public class DeckGenPoolReuseTest extends AITest {

    @Test
    public void lookupByEditionReturnsThePoolPrint() {
        final CardDb db = FModel.getMagicDb().getCommonCards();
        final List<PaperCard> prints = db.getAllCards("Lightning Bolt");
        final DeckGenPool pool = new DeckGenPool(prints);
        final PaperCard kept = pool.getCard("Lightning Bolt");
        for (final PaperCard print : prints) {
            assertSame(pool.getCard("Lightning Bolt", print.getEdition()), kept, print.getEdition());
        }
        assertSame(pool.getCard("Lightning Bolt", "NO-SUCH-SET"), kept);
    }

    @Test
    public void generatedDecksFollowTheArtPreferenceAfterItChanges() {
        final CardDb db = FModel.getMagicDb().getCommonCards();
        final CardArtPreference original = db.getCardArtPreference();
        try {
            for (final CardArtPreference pref : new CardArtPreference[] {
                    CardArtPreference.LATEST_ART_ALL_EDITIONS, CardArtPreference.ORIGINAL_ART_ALL_EDITIONS,
                    CardArtPreference.LATEST_ART_ALL_EDITIONS}) {
                db.setCardArtPreference(pref.latestFirst, pref.filterSets, pref.blackBorderOnly);
                for (int i = 0; i < 2; i++) {
                    final CardPool deck = new DeckGenerator2Color(db, DeckFormat.Constructed, "white", "blue").getDeck(60, false);
                    assertFalse(deck.isEmpty());
                    for (final Map.Entry<PaperCard, Integer> entry : deck) {
                        final PaperCard card = entry.getKey();
                        if (card.getRules().getType().isBasicLand()) {
                            continue; // basic lands come from their own pool
                        }
                        final PaperCard preferred = new DeckGenPool(db.getAllCards(card.getName())).getCard(card.getName());
                        assertEquals(card.getEdition() + "#" + card.getCollectorNumber(),
                                preferred.getEdition() + "#" + preferred.getCollectorNumber(), pref + " / " + card.getName());
                    }
                }
            }
        } finally {
            db.setCardArtPreference(original.latestFirst, original.filterSets, original.blackBorderOnly);
        }
    }
}
