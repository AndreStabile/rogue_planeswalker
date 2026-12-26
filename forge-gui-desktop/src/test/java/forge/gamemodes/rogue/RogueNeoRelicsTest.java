package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.item.PaperCard;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The relics brought from NeoForge's Ascent mode (André, 26/12/2026): every one is a card the game reads, with a
 * Portuguese name, and keeps NeoForge's rarity (boss relics from act 2, legendary ones only now and then in a
 * treasure and never in a shop) and color (offered only to a deck of that color).
 */
public class RogueNeoRelicsTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static List<ChestEffect> neo() {
        List<ChestEffect> list = new ArrayList<>();
        for (ChestEffect relic : ChestEffect.values()) {
            if (relic.getId().startsWith("std_relic_neo_")) {
                list.add(relic);
            }
        }
        return list;
    }

    // Fails if a relic is missing its card, its rarity line, its abilities or its Portuguese name
    @Test
    public void everyRelicIsACardWithItsRarity() {
        List<ChestEffect> relics = neo();
        assertEquals(relics.size(), 95);
        assertEquals(RogueNeoRelics.entries().size(), 95);
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        for (ChestEffect relic : relics) {
            assertTrue(relic.isStandardRelic(), relic.getId());
            assertNotNull(RogueNeoRelics.entry(relic.getId()), relic.getId() + " has no rarity");
            PaperCard paper = RogueStandard.relicCard(relic);
            assertNotNull(paper, relic.getId() + " has no card");
            Card card = Card.fromPaperCard(paper, p);
            int abilities = card.getStaticAbilities().size() + card.getTriggers().size() + card.getReplacementEffects().size();
            assertTrue(abilities > 0, relic.getId() + " does nothing");
            String[] text = RogueStandard.relicNameAndText(relic.getId());
            assertNotNull(text);
            assertFalse(text[1].isEmpty(), relic.getId());
        }
    }

    private static Card relic(Game game, Player p, String name) {
        Card c = Card.fromPaperCard(RogueConfig.getRogueCard("Rogue Relic - " + name), p);
        c.setGameTimestamp(game.getNextTimestamp());
        p.getZone(ZoneType.Command).add(c);
        return c;
    }

    // Fails if a static relic and a triggered relic from NeoForge do not work in a game from the command zone
    @Test
    public void relicsWorkInGame() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        relic(game, p, "Smith's Blessing");
        relic(game, p, "Swiftfoot Anklet");
        relic(game, p, "Font of Souls");
        Card bears = addCard("Grizzly Bears", p);
        game.getAction().checkStateEffects(true);
        assertEquals(bears.getNetPower(), 3);
        assertEquals(bears.getNetToughness(), 3);
        assertTrue(bears.hasKeyword(Keyword.HASTE));
        for (int i = 0; i < 5; i++) addCardToZone("Plains", p, ZoneType.Library);
        int hand = p.getCardsIn(ZoneType.Hand).size();
        game.getAction().destroy(bears, null, false, null);
        playUntilStackClear(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 1, "Font of Souls did not draw");
    }

    // Fails if boss or legendary relics show up where NeoForge does not offer them, or prices ignore rarity
    @Test
    public void rarityDecidesWhereARelicTurnsUp() {
        ChestEffect common = ChestEffect.STD_RELIC_NEO_SMITHS_BLESSING;
        ChestEffect boss = ChestEffect.STD_RELIC_NEO_CROWN_OF_ASCENT;
        ChestEffect legendary = ChestEffect.STD_RELIC_NEO_AEGIS_ETERNAL;
        assertEquals(RogueNeoRelics.rarity(common), RogueNeoRelics.Rarity.COMMON);
        assertEquals(RogueNeoRelics.rarity(boss), RogueNeoRelics.Rarity.BOSS);
        assertEquals(RogueNeoRelics.rarity(legendary), RogueNeoRelics.Rarity.LEGENDARY);
        assertTrue(RogueNeoRelics.offeredInAct(common, 0));
        assertFalse(RogueNeoRelics.offeredInAct(boss, 0));
        assertTrue(RogueNeoRelics.offeredInAct(boss, 1));
        assertFalse(RogueNeoRelics.offeredInAct(legendary, 2));
        assertEquals(RogueStandard.relicPrice(common.getId()), 70);
        assertEquals(RogueStandard.relicPrice(boss.getId()), 150);
        // An act-1 treasure never holds a boss relic; over many draws a legendary one slips in now and then
        int legendaries = 0;
        for (int seed = 0; seed < 240; seed++) {
            List<ChestEffect> pool = new ArrayList<>(List.of(boss, common, legendary, ChestEffect.STD_RELIC_NEO_COPPER_RING,
                ChestEffect.STD_RELIC_NEO_LUCKY_COIN));
            List<ChestEffect> drawn = RogueNeoRelics.drawForAct(pool, 0, 3, new Random(seed));
            assertEquals(drawn.size(), 3);
            assertFalse(drawn.contains(boss), "a boss relic in act 1");
            if (drawn.contains(legendary)) {
                legendaries++;
            }
        }
        assertTrue(legendaries > 0 && legendaries < 60, "legendary relics turned up " + legendaries + " times in 240");
    }

    // Fails if a colored relic is offered to a deck without its color
    @Test
    public void aColoredRelicNeedsItsColor() {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getName().startsWith("Ajani")).findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        // white, with a white-blue hybrid card
        assertTrue(RogueNeoRelics.deckColors(run).contains("W"));
        assertFalse(RogueNeoRelics.deckColors(run).contains("R"));
        ChestEffect white = null;
        ChestEffect red = null;
        for (ChestEffect relic : neo()) {
            String colors = RogueNeoRelics.entry(relic.getId()).colors();
            if (colors.equals("W") && white == null) white = relic;
            if (colors.equals("R") && red == null) red = relic;
        }
        assertNotNull(white);
        assertNotNull(red);
        assertTrue(RogueNeoRelics.fitsDeck(white, run));
        assertFalse(RogueNeoRelics.fitsDeck(red, run));
        assertFalse(ChestEffect.getAvailableEffects(run, null).contains(red), "a red relic offered to a white deck");
    }
}
