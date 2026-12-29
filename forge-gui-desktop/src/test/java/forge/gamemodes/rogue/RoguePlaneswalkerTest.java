package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.CardRewardContext;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import static org.testng.Assert.*;

/**
 * Third round of André's decisions (09/12/2026): the mode is called Rogue Planeswalker, the stolen
 * card can be rerolled for 15 coins, and the starting relics were retuned to even out the characters.
 */
public class RoguePlaneswalkerTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static Map<String, String> props(String file) throws IOException {
        Map<String, String> map = new HashMap<>();
        for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, file).toPath(), StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (!line.startsWith("#") && eq > 0) map.put(line.substring(0, eq), line.substring(eq + 1));
        }
        return map;
    }

    @Test
    public void modeIsCalledRoguePlaneswalkerInBothLanguages() throws IOException {
        for (String file : List.of("en-US.properties", "pt-BR.properties")) {
            Map<String, String> p = props(file);
            assertEquals(p.get("lblRogueCommander"), "Rogue Planeswalker", file);
            assertEquals(p.get("lblRogueCommanderRuns"), "Rogue Planeswalker", file);
            assertTrue(p.get("lblRogueRogueCommanderMap").startsWith("Rogue Planeswalker"), file);
            for (Map.Entry<String, String> e : p.entrySet()) {
                if (e.getKey().startsWith("lblRogue")) {
                    assertFalse(e.getValue().contains("Rogue Commander"), file + " " + e.getKey());
                }
            }
        }
    }

    /** What the fake reward screen saw each time it opened. */
    private record Shown(List<PaperCard> cards, String rerollLabel, int rerollCost, boolean rerollEnabled) {}

    @Test
    public void stolenCardCanBeRerolledFor15Coins() {
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard)
            .findFirst().orElseThrow());
        assertEquals(run.getCurrentGold(), 40);
        RoguePlanebound pb = RogueConfig.loadPlanebounds().get(0);
        Deck defeated = RogueConfig.loadPlaneboundDeck(pb);

        List<Shown> shown = new ArrayList<>();
        CardRewardContext steal = new CardRewardContext(1);
        steal.rewardCards = RogueStandard.stealOptions(run, defeated, 3, new Random(1));
        RogueStandard.addStealReroll(steal, run, defeated, 3, new Random(2));
        // reroll twice, then take the first card offered
        List<PaperCard> chosen = CardRewardHelper.runReward(run, (title, cards, max, label, cost, enabled, gold) -> {
            shown.add(new Shown(List.copyOf(cards), label, cost, enabled));
            return shown.size() <= 2 ? null : List.of(cards.get(0));
        }, false, null, steal);

        assertEquals(shown.size(), 3);
        for (Shown s : shown) {
            assertEquals(s.rerollCost(), 15);
            assertTrue(s.rerollLabel().contains("15"), s.rerollLabel());
            assertEquals(s.cards().size(), 3);
        }
        assertEquals(run.getCurrentGold(), 40 - 15 - 15);
        assertEquals(chosen.size(), 1);
        assertTrue(run.getCurrentDeck().getMain().contains(chosen.get(0)));
        // with 10 coins left the button is there but disabled, and a click on it takes nothing
        run.spendGold(run.getCurrentGold() - 10);
        shown.clear();
        CardRewardContext poor = new CardRewardContext(1);
        poor.rewardCards = RogueStandard.stealOptions(run, defeated, 3, new Random(3));
        RogueStandard.addStealReroll(poor, run, defeated, 3, new Random(4));
        CardRewardHelper.runReward(run, (title, cards, max, label, cost, enabled, gold) -> {
            shown.add(new Shown(List.copyOf(cards), label, cost, enabled));
            return null;
        }, false, null, poor);
        assertEquals(shown.size(), 1);
        assertFalse(shown.get(0).rerollEnabled());
        assertEquals(run.getCurrentGold(), 10);
    }

    private static Card relic(Game game, Player p, String name) {
        Card c = Card.fromPaperCard(RogueConfig.getRogueCard("Rogue Relic - " + name), p);
        c.setGameTimestamp(game.getNextTimestamp());
        p.getZone(ZoneType.Command).add(c);
        return c;
    }

    @Test
    public void retunedStartingRelicsWorkInGame() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        relic(game, p, "Mardu War Drum");
        relic(game, p, "Garruk's Hunting Horn");
        relic(game, p, "Orzhov Debt Ledger");
        Card bears = addCard("Grizzly Bears", p);
        Card trained = addCard("Enormous Baloth", p);
        game.getAction().checkStateEffects(true);
        // War Drum: only the damage in the upkeep, nothing for the creatures (André, 29/12/2026)
        assertEquals(bears.getNetPower(), 2);
        assertFalse(bears.hasKeyword(Keyword.HASTE));
        Player other = game.getPlayers().get(0);
        int otherLife = other.getLife();
        for (int i = 0; i < 5; i++) {
            addCardToZone("Swamp", p, ZoneType.Library);
            addCardToZone("Swamp", other, ZoneType.Library);
        }
        game.getPhaseHandler().devModeSet(PhaseType.CLEANUP, other);
        playUntilPhase(game, PhaseType.DRAW);
        assertEquals(game.getPhaseHandler().getPlayerTurn(), p);
        assertEquals(other.getLife(), otherLife - 1);
        // Hunting Horn: power 4 or more gets +1/+1 and trample (7/7 Baloth)
        assertEquals(trained.getNetPower(), 7 + 1);
        assertEquals(trained.getNetToughness(), 7 + 1);
        assertTrue(trained.hasKeyword(Keyword.TRAMPLE));
        assertFalse(bears.hasKeyword(Keyword.TRAMPLE));
        // Debt Ledger: a nontoken creature dying draws a card and costs no life
        for (int i = 0; i < 5; i++) addCardToZone("Swamp", p, ZoneType.Library);
        int hand = p.getCardsIn(ZoneType.Hand).size();
        int life = p.getLife();
        game.getAction().destroy(bears, null, false, null);
        playUntilStackClear(game);
        assertEquals(p.getCardsIn(ZoneType.Hand).size(), hand + 1);
        assertEquals(p.getLife(), life);
    }

    /** 13/12/2026: only the deck size counts (30/35/40); any mix of lands and spells is allowed. */
    @Test
    public void deckSizeHasNoLandRatio() {
        RogueStandard.setActive(true);
        PaperCard plains = forge.model.FModel.getMagicDb().getCommonCards().getCard("Plains");
        PaperCard spell = forge.model.FModel.getMagicDb().getCommonCards().getCard("Burst Lightning");
        Deck lands = new Deck();
        lands.getMain().add(plains, 28);
        lands.getMain().add(spell, 2);
        assertNull(RogueStandard.validateDeck(lands, 1), "28 lands of 30 is fine");
        Deck spells = new Deck();
        spells.getMain().add(spell, 4);
        for (String name : List.of("Choco-Comet", "Fiery Annihilation", "Torch the Tower", "Imodane's Recruiter",
                "Reckless Detective", "Explosive Prodigy", "Terrapact Intimidator")) {
            spells.getMain().add(forge.model.FModel.getMagicDb().getCommonCards().getCard(name), 4);
        }
        spells.getMain().add(plains, 2);
        assertEquals(spells.getMain().countAll(), 34);
        assertNull(RogueStandard.validateDeck(spells, 1), "2 lands of 34 is fine");
        assertNotNull(RogueStandard.validateDeck(spells, 4), "but act 2 still needs 35 cards");
        lands.getMain().remove(plains, 1);
        assertNotNull(RogueStandard.validateDeck(lands, 1), "29 cards is too few");
    }

    /** The starter decks keep the GDD shape after the balance swaps: 30 cards, 13 basics, 4 copies at most. */
    @Test
    public void starterDecksStayLegal() {
        RogueStandard.setActive(true);
        for (RogueDeck c : RogueConfig.loadRogueDecks()) {
            if (!c.isStandard()) continue;
            List<PaperCard> cards = RogueStandard.toMatchDeck(c.getStartDeck()).getMain().toFlatList();
            assertEquals(cards.size(), 30, c.getName());
            assertEquals(cards.stream().filter(pc -> pc.getRules().getType().isLand()).count(), 13, c.getName());
            Map<String, Integer> copies = new HashMap<>();
            for (PaperCard pc : cards) {
                // The colorless decks play Wastes, and twenty characters have only an older card of theirs (André, 28/12/2026)
                boolean older = pc.getName().equals("Wastes") || c.getUnlockOrder() > 0 && pc.getName().equals(c.getCommanderCardName());
                assertTrue(older || RogueStandard.isLegal(pc), pc.getName());
                copies.merge(pc.getName(), 1, Integer::sum);
            }
            copies.forEach((n, k) -> assertTrue(pc4(n, k), n));
        }
    }

    private static boolean pc4(String name, int copies) {
        return copies <= 4 || name.equals("Plains") || name.equals("Island") || name.equals("Swamp")
            || name.equals("Mountain") || name.equals("Forest") || name.equals("Wastes");
    }
}
