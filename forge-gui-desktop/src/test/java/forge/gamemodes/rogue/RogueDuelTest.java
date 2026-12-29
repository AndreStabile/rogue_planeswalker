package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.card.CounterEnumType;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.RogueChallenge.Kind;
import forge.gamemodes.rogue.RogueDuels.Rival;
import forge.gamemodes.rogue.RogueDuels.State;
import forge.gamemodes.rogue.path.NodeEvent;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.testng.Assert.*;

/**
 * A planeswalker's challenge opens a duel in a stop of its own on the map, and winning it frees the planeswalker
 * (André, 28/12/2026).
 */
public class RogueDuelTest extends AITest {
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

    private static RogueDeck character(String who) {
        return RogueConfig.loadRogueDecks().stream().filter(d -> d.isStandard() && RogueFaces.shortName(d.getCommanderCardName()).equals(who))
            .findFirst().orElseThrow();
    }

    private static RogueRun run(String who, long seed) {
        RogueRun run = new RogueRun(character(who));
        RoguePathGenerator.generateStandardPath(run, seed);
        return run;
    }

    private static List<String> names(State state) {
        return RogueDuels.locked().stream().filter(r -> r.state() == state).map(r -> RogueFaces.shortName(r.name())).toList();
    }

    private static List<NodePlanebound> duels(RogueRun run) {
        return run.getPath().getNodes().stream().filter(n -> RogueDuels.rivalOf(n) != null).map(NodePlanebound.class::cast).toList();
    }

    private static void challengeDone(String who) {
        RogueMetaProgress.getInstance().recordChallengeDone(character(who).getCommanderCardName());
    }

    @Test
    public void everyLockedPlaneswalkerHasAChallengeWithItsText() {
        List<Rival> locked = RogueDuels.locked();
        assertEquals(locked.size(), 47);
        Set<String> texts = new HashSet<>();
        for (Rival rival : locked) {
            assertNotNull(rival.challenge(), rival.name());
            String text = rival.challenge().text();
            assertFalse(text.contains("lblRogue") || text.contains("{"), rival.name() + ": " + text);
            assertTrue(texts.add(text), "two planeswalkers ask for the same: " + text);
        }
    }

    @Test
    public void threeChallengesAreOpenAtATime() {
        assertEquals(names(State.OPEN), List.of("Elspeth", "Kaito", "Ral"));
        assertEquals(names(State.DUEL), List.of());
        assertTrue(character("Elspeth").getUnlockDescription().startsWith("Challenge: Win with 6 or more"), character("Elspeth").getUnlockDescription());
        challengeDone("Kaito");
        assertEquals(names(State.OPEN), List.of("Elspeth", "Ral", "Quintorius"));
        assertEquals(names(State.DUEL), List.of("Kaito"));
        assertFalse(character("Kaito").isUnlocked(), "the challenge alone must not free the planeswalker");
    }

    @Test
    public void winningTheDuelFreesOnlyThatPlaneswalkerAndRunsStillFreeTheNext() {
        challengeDone("Kaito");
        RogueRun run = run("Chandra", 5);
        NodePlanebound duel = duels(run).get(0);
        assertEquals(RogueDuels.duelWon(run, duel), character("Kaito").getCommanderCardName());
        assertTrue(character("Kaito").isUnlocked());
        assertFalse(character("Elspeth").isUnlocked());
        assertFalse(character("Ral").isUnlocked());
        assertNull(RogueDuels.duelWon(run, duel), "nobody is freed twice");
        // a first win frees Elspeth, a second one skips Kaito, who is already free
        RogueStats.fireOnRunCompleted(run, RogueMetaProgress.getInstance(), true);
        assertEquals(RogueStandard.justFreed(run).getCommanderCardName(), character("Elspeth").getCommanderCardName());
        RogueRun second = run("Jace", 5);
        RogueStats.fireOnRunCompleted(second, RogueMetaProgress.getInstance(), true);
        assertEquals(RogueStandard.justFreed(second).getCommanderCardName(), character("Ral").getCommanderCardName());
        assertTrue(character("Ral").isUnlocked());
        assertFalse(character("Quintorius").isUnlocked());
    }

    /** On 200 maps: one duel in an act, off the first floors, the treasure, the rest and the boss, and never the only way up. */
    @Test
    public void theDuelTakesAPlaceThatCanBeReachedAndAvoided() {
        challengeDone("Elspeth");
        challengeDone("Kaito");
        for (long seed = 1; seed <= 200; seed++) {
            RogueRun run = run("Ajani", seed);
            RoguePath path = run.getPath();
            List<NodePlanebound> duels = duels(run);
            assertEquals(duels.stream().map(d -> RogueFaces.shortName(d.getRival())).toList(), List.of("Elspeth", "Kaito"), "seed " + seed);
            assertEquals(duels.stream().map(d -> path.actOfRow(d.getRowIndex())).toList(), List.of(0, 1), "seed " + seed);
            for (NodePlanebound duel : duels) {
                int floor = path.floorOfRow(duel.getRowIndex());
                assertTrue(floor >= 2 && floor <= 9, "floor " + floor);
                assertTrue(path.getNodesInRow(duel.getRowIndex()).size() > 1);
                assertNotNull(RogueDuels.duelAhead(run, duel.getRival()));
                assertEquals(duel.getRoguePlanebound().planeboundName(), duel.getRival());
                assertTrue(RogueConfig.loadPlaneboundDeck(duel.getRoguePlanebound()).getMain().countAll() >= 29);
            }
        }
    }

    @Test
    public void aRivalWalkedPastComesBackInTheNextAct() {
        challengeDone("Elspeth");
        RogueRun run = run("Ajani", 7);
        NodePlanebound first = duels(run).get(0);
        // climb the first act away from the duel
        RoguePath path = run.getPath();
        while (path.actOfRow(run.getCurrentNode().getRowIndex()) == 0) {
            RoguePathNode node = run.getCurrentNode();
            RogueDuels.afterStop(run);
            int act1 = (int) duels(run).stream().filter(d -> path.actOfRow(d.getRowIndex()) == 0).count();
            assertEquals(act1, 1);
            assertNotSame(node, first);
            node.setCompleted(true);
            List<RoguePathNode> ways = path.getReachableNodes(node).stream().filter(n -> n != first).toList();
            RoguePathNode next = ways.stream().filter(n -> RogueDuels.rivalOf(n) == null).findFirst().orElseThrow();
            run.setCurrentNodeIndex(path.getNodes().indexOf(next));
        }
        RogueDuels.afterStop(run);
        assertEquals(duels(run).size(), 2);
        assertEquals(path.actOfRow(duels(run).get(1).getRowIndex()), 1);
    }

    @Test
    public void noDuelWithoutAChallengeDone() {
        assertEquals(duels(run("Ajani", 3)).size(), 0);
    }

    @Test
    public void theRunsOwnChallengesAreReadAfterAStop() {
        for (String who : List.of("Elspeth", "Kaito", "Ral", "Quintorius", "Kaya")) challengeDone(who);
        // Oko 6 stolen cards, Ashiok, Tezzeret
        assertEquals(names(State.OPEN), List.of("Oko", "Ashiok", "Tezzeret"));
        RogueRun run = run("Garruk", 4);
        run.addCardsStolen(5);
        assertTrue(RogueDuels.stopDone(run).isEmpty());
        run.addCardsStolen(1);
        assertEquals(RogueDuels.stopDone(run).stream().map(r -> RogueFaces.shortName(r.name())).toList(), List.of("Oko"));
        RogueChallenge events = RogueChallenge.parse("EventsVisited$ 1");
        assertFalse(events.metInRun(run));
        run.getPath().getNodes().stream().filter(NodeEvent.class::isInstance).findFirst().orElseThrow().setCompleted(true);
        assertTrue(events.metInRun(run));
        run.setCurrentGold(300);
        assertTrue(RogueChallenge.parse("Coins$ 300").metInRun(run));
        assertFalse(RogueChallenge.parse("Coins$ 301").metInRun(run));
    }

    // ---- the counter of a battle, on a real table ----

    private static boolean met(String challenge, RogueBattleTally tally, RoguePlaneboundType type) {
        return RogueChallenge.parse(challenge).metInBattle(tally, type);
    }

    private static boolean met(String challenge, RogueBattleTally tally) {
        return met(challenge, tally, RoguePlaneboundType.NORMAL);
    }

    @Test
    public void theTableIsReadAtTheEnd() {
        Game game = initAndCreateGame();
        Player hero = game.getPlayers().get(1);
        Player other = game.getPlayers().get(0);
        RogueBattleTally tally = new RogueBattleTally(5, true, true);
        tally.watch(game, p -> p == hero);
        Card angel = addCard("Serra Angel", hero);
        addCard("Bonesplitter", hero);
        for (int i = 0; i < 3; i++) addCard("Grizzly Bears", hero);
        for (int i = 0; i < 8; i++) addCard("Forest", hero);
        for (int i = 0; i < 4; i++) addCardToZone("Forest", hero, ZoneType.Graveyard);
        addCardToZone("Grizzly Bears", other, ZoneType.Graveyard);
        addCard("Grizzly Bears", other);
        game.getAction().checkStateEffects(true);
        assertTrue(met("CreaturesInPlay$ 4", tally));
        assertFalse(met("CreaturesInPlay$ 5", tally));
        assertTrue(met("SharedType$ 3", tally));
        assertFalse(met("SharedType$ 4", tally));
        assertTrue(met("FlyersInPlay$ 1", tally) && !met("FlyersInPlay$ 2", tally));
        assertTrue(met("FlyerPower$ 4", tally) && !met("FlyerPower$ 5", tally));
        assertTrue(met("TotalPower$ 10", tally) && !met("TotalPower$ 11", tally));
        assertTrue(met("ArtifactsInPlay$ 1", tally) && !met("ArtifactsInPlay$ 2", tally));
        assertTrue(met("LandsInPlay$ 8", tally) && !met("LandsInPlay$ 9", tally));
        assertTrue(met("LandsAndGraveyard$ 12", tally) && !met("LandsAndGraveyard$ 13", tally));
        assertTrue(met("OwnGraveyard$ 4", tally) && !met("OwnGraveyard$ 5", tally));
        assertTrue(met("OpponentGraveyard$ 1", tally) && met("OpponentCreaturesInGraveyard$ 1", tally));
        assertFalse(met("LoneCreature$ 1", tally));
        assertTrue(met("OpponentHandEmpty$ 0", tally));
        addCardToZone("Forest", other, ZoneType.Hand);
        assertFalse(met("OpponentHandEmpty$ 0", tally));
        assertTrue(met("VigorAtMost$ 5", tally) && !met("VigorAtMost$ 4", tally));
        assertTrue(met("SmallestDeck$ 0 | Where$ Boss", tally, RoguePlaneboundType.BOSS));
        assertFalse(met("SmallestDeck$ 0 | Where$ Boss", tally, RoguePlaneboundType.ELITE));
        assertTrue(met("PactAccepted$ 0 | Where$ Elite", tally, RoguePlaneboundType.ELITE));
        assertFalse(met("PactAccepted$ 0 | Where$ Elite", tally, RoguePlaneboundType.NORMAL));
        angel.addCounterInternal(CounterEnumType.P1P1, 5, hero, false, null, null);
        assertTrue(met("CountersOnCreature$ 5", tally) && !met("CountersOnCreature$ 6", tally));
        assertTrue(met("CreaturePower$ 9", tally));
        hero.setLife(3, null);
        assertTrue(met("LifeAtMost$ 3", tally) && !met("LifeAtMost$ 2", tally) && !met("NoLifeLost$ 0", tally));
    }

    @Test
    public void whatHappensInTheBattleIsCounted() {
        Game game = initAndCreateGame();
        Player hero = game.getPlayers().get(1);
        Player other = game.getPlayers().get(0);
        RogueBattleTally tally = new RogueBattleTally(20, false, false);
        tally.watch(game, p -> p == hero);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, hero);
        List<Card> enemies = List.of(addCard("Grizzly Bears", other), addCard("Grizzly Bears", other), addCard("Grizzly Bears", other));
        for (Card c : enemies) game.getAction().moveToGraveyard(c, null);
        assertEquals(tally.count(Kind.OpponentDeathsInTurn), 3);
        assertEquals(tally.count(Kind.OwnCreaturesDied), 0);
        Card own = addCard("Grizzly Bears", hero);
        Card dead = game.getAction().moveToGraveyard(own, null);
        assertEquals(tally.count(Kind.OwnCreaturesDied), 1);
        Card back = game.getAction().moveToPlay(dead, null, null);
        assertEquals(tally.count(Kind.GraveyardPlays), 1);
        game.getAction().moveToHand(back, null);
        assertEquals(tally.count(Kind.CreaturesReturned), 2);
        hero.gainLife(4, null, null);
        hero.gainLife(3, null, null);
        assertEquals(tally.count(Kind.LifeGained), 7);
        hero.addSpellCountered();
        assertEquals(tally.count(Kind.SpellsCountered), 1);
    }

    @Test
    public void aRunKeepsItsDuelWhenSaved() throws Exception {
        challengeDone("Elspeth");
        RogueRun run = run("Ajani", 11);
        run.addCardsStolen(2);
        run.setPactAccepted(true);
        run.setName("duel-test");
        RogueIO.saveRun(run);
        RogueRun loaded = RogueIO.loadRun(RogueIO.getRogueFile(run));
        assertNotNull(loaded);
        NodePlanebound duel = duels(loaded).get(0);
        assertEquals(RogueFaces.shortName(duel.getRival()), "Elspeth");
        assertNotNull(RogueConfig.loadPlaneboundDeck(duel.getRoguePlanebound()));
        assertEquals(loaded.getCardsStolen(), 2);
        assertTrue(loaded.isPactAccepted());
        assertTrue(RogueIO.getRogueFile(run).delete());
    }
}
