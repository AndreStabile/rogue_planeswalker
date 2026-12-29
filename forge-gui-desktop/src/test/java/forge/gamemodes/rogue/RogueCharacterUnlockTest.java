package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.flow.RogueStart;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.testng.Assert.*;

/**
 * The 47 planeswalkers approved on 28/12/2026 are freed one at a time: the choice opens with the first five and "make my
 * own path", and a duel frees each of the others. Also the five relics André changed that day.
 */
public class RogueCharacterUnlockTest extends AITest {
    private static final List<String> FIRST = List.of("Elspeth", "Kaito", "Ral", "Quintorius", "Kaya", "Oko");

    @BeforeMethod
    public void newPlayer() {
        initAndCreateGame();
        RogueStandard.setActive(true);
        RogueMetaProgress.getInstance().reset();
    }

    @AfterMethod
    public void reset() {
        RogueMetaProgress.getInstance().reset();
        RogueStandard.setActive(false);
    }

    private static List<RogueDeck> choice() {
        return RogueStart.withOwnPath(new java.util.ArrayList<>(RogueStart.roster(false)));
    }

    private static List<String> free() {
        return choice().stream().filter(RogueDeck::isUnlocked).map(d -> RogueFaces.shortName(d.getCommanderCardName())).toList();
    }

    /** Wins a run with the character of this short name and gives back its closing summary. */
    private static String win(String who) {
        RogueDeck deck = choice().stream().filter(d -> RogueFaces.shortName(d.getCommanderCardName()).equals(who)).findFirst().orElseThrow();
        RogueRun run = new RogueRun(deck);
        RogueStats.fireOnRunCompleted(run, RogueMetaProgress.getInstance(), true);
        return String.join("\n", RogueStandard.runEndSummary(run, true, null));
    }

    private static String freed(String who) {
        return RogueStandard.message("lblRogueStdRunEndFreed", who);
    }

    @Test
    public void theChoiceOpensWithFivePlaneswalkersAndTheOwnPath() {
        assertEquals(new HashSet<>(free()), Set.of("Ajani", "Chandra", "Garruk", "Jace", "Liliana", "Fblthp"));
        List<RogueDeck> choice = choice();
        assertEquals(choice.size(), 53);
        assertTrue(RogueOwnPath.isPlaceholder(choice.get(5)), "the own path comes after the characters free to play");
        for (int i = 6; i < choice.size(); i++) {
            assertFalse(choice.get(i).isUnlocked(), choice.get(i).getName());
            assertEquals(choice.get(i).getUnlockOrder(), i - 5, "one planeswalker for each place of the order");
            assertFalse(new RogueStart(choice.get(i), false, Set.of(), 0).canBegin(RogueMetaProgress.getInstance()), choice.get(i).getName());
        }
        assertEquals(choice.subList(6, 12).stream().map(d -> RogueFaces.shortName(d.getCommanderCardName())).toList(), FIRST);
        assertTrue(choice.get(6).getUnlockDescription().startsWith("Challenge: "), choice.get(6).getUnlockDescription());
        assertEquals(choice.get(10).getUnlockDescription(), RogueStandard.message("lblRogueStdChallengeClosed", 3));
    }

    @Test
    public void winningRunsFreesNobody() {
        for (String who : List.of("Chandra", "Ajani", "Garruk", "Jace", "Liliana", "Fblthp")) {
            assertFalse(win(who).contains(freed("")), who + " freed someone by winning a run");
        }
        assertEquals(free().size(), 6);
    }

    /** Every planeswalker can be reached: 47 duels, each opened by its challenge. */
    @Test
    public void everyPlaneswalkerIsReachedByDuels() {
        RogueMetaProgress progress = RogueMetaProgress.getInstance();
        for (int won = 1; won <= 47; won++) {
            RogueDuels.Rival next = RogueDuels.active().get(0);
            assertEquals(next.state(), RogueDuels.State.OPEN);
            progress.recordChallengeDone(next.name());
            assertEquals(free().size(), 5 + won, "the challenge alone freed someone");
            progress.recordDuelWon(next.name());
            assertEquals(free().size(), 6 + won, "after " + won + " duels");
        }
        assertEquals(new HashSet<>(free()).size(), 53, "two characters share a name");
    }

    /** Progress saved while runs still freed planeswalkers keeps those, and wins from then on free nobody. */
    @Test
    public void planeswalkersFreedByRunsBeforeStayFree() throws Exception {
        win("Chandra");
        win("Ajani");
        RogueMetaProgress old = RogueMetaProgress.getInstance();
        java.lang.reflect.Field counted = RogueMetaProgress.class.getDeclaredField("freedByRunsCounted");
        counted.setAccessible(true);
        counted.set(old, false);
        old.save();
        RogueMetaProgress.reload();
        assertEquals(free().size(), 8);
        assertTrue(free().containsAll(List.of("Elspeth", "Kaito")));
        win("Garruk");
        RogueMetaProgress.reload();
        assertEquals(free().size(), 8);
        // a duel frees its own planeswalker and nobody else
        RogueMetaProgress.getInstance().recordDuelWon(RogueDuels.locked().get(1).name());
        assertEquals(free().size(), 9);
        assertFalse(free().contains("Ral"));
    }

    @Test
    public void theChangedRelicsCostWhatAndreSet() {
        assertEquals(RogueStandard.relicPrice(ChestEffect.STD_RELIC_UGINS_SCALE.getId()), 200);
        assertEquals(RogueStandard.relicPrice(ChestEffect.STD_RELIC_AKROAN_MEDAL_OF_VALOR.getId()), 95);
        assertEquals(RogueStandard.relicPrice(ChestEffect.STD_RELIC_NEO_PATHFINDERS_MAP.getId()), 150);
    }

    private static Card relic(Game game, Player p, String id) {
        Card c = Card.fromPaperCard(RogueConfig.getRogueCard("Rogue Relic - " + id), p);
        c.setGameTimestamp(game.getNextTimestamp());
        p.getZone(ZoneType.Command).add(c);
        return c;
    }

    @Test
    public void theCanopyMantleAndTheBerserkersMaskGiveNoSize() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        relic(game, p, "Canopy Mantle");
        relic(game, p, "Berserker's Mask");
        Card bears = addCard("Grizzly Bears", p);
        game.getAction().checkStateEffects(true);
        assertTrue(bears.hasKeyword(Keyword.REACH));
        assertTrue(bears.hasKeyword(Keyword.MENACE));
        assertEquals(bears.getNetPower() + "/" + bears.getNetToughness(), "2/2");
    }

    @Test
    public void theMedalOfValorWorksEveryThirdTurn() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player other = game.getPlayers().get(0);
        relic(game, p, "Akroan Medal of Valor");
        Card bears = addCard("Grizzly Bears", p);
        bears.setSickness(false);
        for (Player x : List.of(p, other)) {
            for (int i = 0; i < 20; i++) addCardToZone("Wastes", x, ZoneType.Library);
        }
        StringBuilder sizes = new StringBuilder();
        for (int turn = 1; turn <= 6; turn++) {
            while (p.getTurn() < turn) p.incrementTurn();
            game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p);
            game.getAction().checkStateEffects(true);
            playUntilPhase(game, PhaseType.COMBAT_END);
            sizes.append(bears.getNetPower()).append(' ');
        }
        assertEquals(sizes.toString().trim(), "2 2 4 4 4 6");
    }
}
