package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.item.PaperCard;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

/**
 * "Make my own path" (André, 26/12/2026): the sixth character builds its deck from a theme of the mode's Standard
 * cards (a creature type, a mechanic or a play style), as NeoForge's Ascent does, and starts with a random relic.
 */
public class RogueOwnPathTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    // Fails if the theme list misses one of the three kinds, or offers a theme with too few cards
    @Test
    public void themesComeFromTheStandardCards() {
        initAndCreateGame();
        Map<String, RogueOwnPath.Theme> themes = RogueOwnPath.themes();
        int[] kinds = new int[3];
        for (RogueOwnPath.Theme t : themes.values()) {
            kinds[t.kind().ordinal()]++;
            assertTrue(t.cards().size() >= RogueOwnPath.MIN_CARDS, t.id());
            for (PaperCard c : t.cards()) {
                assertTrue(RogueStandard.isLegal(c), c.getName() + " in " + t.id());
            }
        }
        System.out.println("OWNPATH themes: tribes=" + kinds[0] + " mechanics=" + kinds[1] + " styles=" + kinds[2]);
        assertTrue(kinds[0] >= 15, "creature types: " + kinds[0]);
        assertTrue(kinds[1] >= 15, "mechanics: " + kinds[1]);
        assertTrue(kinds[2] >= 10, "play styles: " + kinds[2]);
        assertNotNull(themes.get("Elf"));
        assertNotNull(themes.get("style:tokens"));
        assertTrue(themes.get("Elf").matches("elf"));
        assertFalse(themes.get("Elf").matches("goblin"));
    }

    // Fails if a theme's deck is not 30 legal cards of its colors, mostly of the theme, with the placeholder kept out of the match
    @Test
    public void everyThemeBuildsAThirtyCardDeck() {
        initAndCreateGame();
        int built = 0;
        for (RogueOwnPath.Kind kind : RogueOwnPath.Kind.values()) {
            for (RogueOwnPath.Theme t : RogueOwnPath.options(kind, "")) {
                Deck deck = RogueOwnPath.buildDeck(t, "", 7);
                assertNotNull(deck, t.id());
                assertEquals(RogueStandard.countMain(deck), 30, t.id());
                Deck match = RogueStandard.toMatchDeck(deck);
                assertEquals(match.getMain().countAll(), 30, t.id());
                int themed = 0;
                int lands = 0;
                for (Map.Entry<PaperCard, Integer> e : match.getMain()) {
                    PaperCard c = e.getKey();
                    assertFalse(RogueOwnPath.isPathCard(c), t.id());
                    if (c.getRules().getType().isBasicLand()) {
                        lands += e.getValue();
                        continue;
                    }
                    assertTrue(RogueStandard.isLegal(c), c.getName());
                    assertTrue(e.getValue() <= 2, c.getName());
                    assertTrue(c.getRules().getManaCost().getCMC() <= 5, c.getName());
                    if (t.cards().contains(c)) {
                        themed += e.getValue();
                    }
                }
                assertEquals(lands, RogueOwnPath.LANDS, t.id());
                assertTrue(themed >= 8, t.id() + " has " + themed + " theme cards");
                built++;
            }
        }
        System.out.println("OWNPATH decks built: " + built);
        assertTrue(built > 40);
    }

    // Fails if picked colors are not kept, or if colors with too few theme cards are offered
    @Test
    public void pickedColorsAreKept() {
        initAndCreateGame();
        RogueOwnPath.Theme elf = RogueOwnPath.themes().get("Elf");
        Deck deck = RogueOwnPath.buildDeck(elf, "G", 3);
        for (PaperCard c : deck.getMain().toFlatList()) {
            String colors = RogueOwnPath.colorsOf(c);
            assertTrue(colors.isEmpty() || colors.equals("G"), c.getName() + " " + colors);
        }
        for (RogueOwnPath.Theme t : RogueOwnPath.options(RogueOwnPath.Kind.TRIBE, "W")) {
            assertNotNull(RogueOwnPath.buildDeck(t, "W", 1), t.id());
        }
        assertNull(RogueOwnPath.buildDeck(elf, "R", 1));
    }

    // Fails if the character is not a Standard run deck with a random relic that the run then starts with
    @Test
    public void theCharacterStartsARunWithARandomRelic() {
        initAndCreateGame();
        RogueOwnPath.Theme tokens = RogueOwnPath.themes().get("style:tokens");
        List<String> relics = new ArrayList<>();
        for (long seed = 1; seed <= 12; seed++) {
            RogueDeck deck = RogueOwnPath.character(tokens, "", seed);
            assertTrue(deck.isStandard());
            assertEquals(deck.getCommanderCardName(), RogueOwnPath.PATH_CARD);
            assertEquals(deck.getStartDeck().get(DeckSection.Commander).countAll(), 1);
            ChestEffect relic = ChestEffect.fromId(deck.getStartingRelic());
            assertNotNull(relic);
            assertTrue(relic.isStandardRelic() && !relic.isDarkRelic(), relic.getId());
            if (!relics.contains(relic.getId())) {
                relics.add(relic.getId());
            }
        }
        assertTrue(relics.size() >= 6, "relics vary: " + relics);
        RogueDeck deck = RogueOwnPath.character(tokens, "", 5);
        RogueRun run = new RogueRun(deck);
        assertTrue(run.getActiveChestEffects().stream().anyMatch(e -> e.getId().equals(deck.getStartingRelic())));
        assertEquals(RogueStandard.countMain(run.getCurrentDeck()), 30);
        assertFalse(run.basicLands().isEmpty());
        assertNotNull(RogueOwnPath.randomRelic(deck.getStartDeck(), new Random(1)));
    }
}
