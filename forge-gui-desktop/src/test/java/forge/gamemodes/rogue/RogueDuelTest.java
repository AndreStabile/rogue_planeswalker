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

import java.util.ArrayList;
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
    public void everyChallengeIsOpenFromTheStart() {
        assertEquals(names(State.OPEN).size(), 47);
        assertEquals(names(State.DUEL), List.of());
        assertTrue(character("Elspeth").getUnlockDescription().startsWith("Challenge: Win with 7 or more"), character("Elspeth").getUnlockDescription());
        challengeDone("Kaito");
        assertEquals(names(State.OPEN).size(), 46);
        assertFalse(names(State.OPEN).contains("Kaito"));
        assertEquals(names(State.DUEL), List.of("Kaito"));
        assertFalse(character("Kaito").isUnlocked(), "the challenge alone must not free the planeswalker");
    }

    @Test
    public void onlyTheDuelFreesAPlaneswalker() {
        challengeDone("Kaito");
        RogueRun run = run("Chandra", 5);
        NodePlanebound duel = duels(run).get(0);
        assertEquals(RogueDuels.duelWon(run, duel), character("Kaito").getCommanderCardName());
        assertTrue(character("Kaito").isUnlocked());
        assertFalse(character("Elspeth").isUnlocked());
        assertFalse(character("Ral").isUnlocked());
        assertNull(RogueDuels.duelWon(run, duel), "nobody is freed twice");
        // the screen that shows the freed planeswalker has its deck, and counts it as free
        assertEquals(RogueDuels.deckOf(character("Kaito").getCommanderCardName()).getCommanderCardName(), character("Kaito").getCommanderCardName());
        assertNotNull(RogueDuels.deckOf(character("Kaito").getCommanderCardName()).getStartingRelic());
        int all = 5 + 47;
        assertTrue(RogueDuels.freedText().endsWith(RogueStandard.message("lblRogueStdFreedCount", all - RogueDuels.locked().size(), all)),
            RogueDuels.freedText());
    }

    /** The map without its duels, a line for each stop with where it leads. */
    private static List<String> stops(RoguePath path) {
        List<String> lines = new ArrayList<>();
        for (RoguePathNode node : path.getNodes()) {
            if (RogueDuels.rivalOf(node) == null) {
                lines.add(node.getRowIndex() + ":" + node.getColumnIndex() + " " + node.getClass().getSimpleName() + " "
                    + path.getReachableNodes(node).stream().filter(n -> RogueDuels.rivalOf(n) == null).map(RoguePathNode::getColumnIndex).toList());
            }
        }
        return lines;
    }

    private static List<NodePlanebound> duelsOf(RoguePath path) {
        return path.getNodes().stream().filter(n -> RogueDuels.rivalOf(n) != null).map(NodePlanebound.class::cast).toList();
    }

    /**
     * On 300 maps, one duel in each act. It is a stop more beside the others, which keep their places and trails; whoever can
     * enter it can enter another stop instead; and no trail crosses another.
     */
    @Test
    public void theDuelStandsBesideTheOthersAndCanAlwaysBeWalkedPast() {
        List<List<String>> plain = new ArrayList<>();
        for (long seed = 1; seed <= 300; seed++) plain.add(stops(run("Ajani", seed).getPath()));
        for (String who : List.of("Elspeth", "Kaito", "Ral")) challengeDone(who);
        for (long seed = 1; seed <= 300; seed++) {
            RogueRun run = run("Ajani", seed);
            RoguePath path = run.getPath();
            assertEquals(stops(path), plain.get((int) seed - 1), "seed " + seed + ": the duel changed another stop");
            List<NodePlanebound> duels = duelsOf(path);
            assertEquals(duels.stream().map(d -> RogueFaces.shortName(d.getRival())).toList(), List.of("Elspeth", "Kaito", "Ral"), "seed " + seed);
            assertEquals(duels.stream().map(d -> path.actOfRow(d.getRowIndex())).toList(), List.of(0, 1, 2), "seed " + seed);
            for (NodePlanebound duel : duels) {
                int row = duel.getRowIndex();
                int floor = path.floorOfRow(row);
                assertTrue(floor >= 2 && floor <= 9 && floor != 5, "floor " + floor);
                assertTrue(duel.getColumnIndex() >= 0 && duel.getColumnIndex() < 7);
                assertEquals(path.getNodesInRow(row).stream().filter(n -> n.getColumnIndex() == duel.getColumnIndex()).count(), 1);
                assertFalse(path.getReachableNodes(duel).isEmpty());
                assertNotNull(RogueDuels.duelAhead(run, duel.getRival()));
                int leading = 0;
                for (RoguePathNode below : path.getNodesInRow(row - 1)) {
                    List<RoguePathNode> next = path.getReachableNodes(below);
                    if (next.contains(duel)) {
                        leading++;
                        assertTrue(next.size() > 1, "seed " + seed + ": a stop leads only to the duel");
                    }
                }
                assertTrue(leading > 0);
                for (int r = row - 1; r <= row; r++) {
                    List<int[]> steps = new ArrayList<>();
                    for (RoguePathNode a : path.getNodesInRow(r)) {
                        for (RoguePathNode b : path.getReachableNodes(a)) steps.add(new int[] {a.getColumnIndex(), b.getColumnIndex()});
                    }
                    for (int[] a : steps) {
                        for (int[] b : steps) assertTrue((a[0] - b[0]) * (a[1] - b[1]) >= 0, "seed " + seed + ": trails cross");
                    }
                }
                assertEquals(duel.getRoguePlanebound().planeboundName(), duel.getRival());
                assertTrue(RogueConfig.loadPlaneboundDeck(duel.getRoguePlanebound()).getMain().countAll() >= 29);
            }
        }
    }

    /** With many challenges done, up to three duels in each act, on floors of their own, and no way through the act needs one. */
    @Test
    public void severalDuelsOfAnActCanAllBeWalkedPast() {
        List<List<String>> plain = new ArrayList<>();
        for (long seed = 1; seed <= 300; seed++) plain.add(stops(run("Ajani", seed).getPath()));
        List<Rival> done = RogueDuels.locked().subList(0, 12);
        done.forEach(r -> RogueMetaProgress.getInstance().recordChallengeDone(r.name()));
        int placed = 0;
        for (long seed = 1; seed <= 300; seed++) {
            RoguePath path = run("Ajani", seed).getPath();
            assertEquals(stops(path), plain.get((int) seed - 1), "seed " + seed + ": a duel changed another stop");
            List<NodePlanebound> duels = duelsOf(path);
            placed += duels.size();
            assertEquals(duels.stream().map(NodePlanebound::getRival).distinct().count(), duels.size(), "seed " + seed);
            assertEquals(duels.stream().map(RoguePathNode::getRowIndex).distinct().count(), duels.size(), "seed " + seed + ": two on a floor");
            for (int act = 0; act < 3; act++) {
                int thisAct = act;
                long here = duels.stream().filter(d -> path.actOfRow(d.getRowIndex()) == thisAct).count();
                assertTrue(here >= 1 && here <= 3, "seed " + seed + ": " + here + " duels in act " + act);
            }
            for (RoguePathNode node : path.getNodes()) {
                List<RoguePathNode> next = path.getReachableNodes(node);
                assertTrue(next.isEmpty() || next.stream().anyMatch(n -> RogueDuels.rivalOf(n) == null), "seed " + seed + ": only a duel ahead");
                if (duels.stream().noneMatch(d -> d.getRowIndex() == node.getRowIndex() || d.getRowIndex() == node.getRowIndex() + 1)) {
                    continue; // where every way meets, the trails cross without duels too
                }
                for (RoguePathNode a : path.getNodesInRow(node.getRowIndex())) {
                    for (RoguePathNode b : path.getReachableNodes(a)) {
                        for (RoguePathNode c : next) {
                            assertTrue((a.getColumnIndex() - node.getColumnIndex()) * (b.getColumnIndex() - c.getColumnIndex()) >= 0,
                                "seed " + seed + ": trails cross");
                        }
                    }
                }
            }
            for (NodePlanebound duel : duels) {
                assertTrue(path.getNodesInRow(duel.getRowIndex() - 1).stream().anyMatch(n -> RogueDuels.rivalOf(n) == null
                    && path.getReachableNodes(n).contains(duel)), "seed " + seed + ": a duel hangs on another");
            }
        }
        assertTrue(placed > 300 * 7, "few duels found a place: " + placed);
    }

    /** One battle may do several challenges. */
    @Test
    public void aRunDoesAnyNumberOfChallenges() {
        RogueRun run = run("Garruk", 4);
        run.addCardsStolen(100);
        run.addGold(5000);
        List<Rival> done = RogueDuels.stopDone(run);
        assertTrue(done.size() >= 2, done.toString());
        assertEquals(names(State.DUEL).size(), done.size());
        assertEquals(RogueDuels.announce(run, done).size(), done.size() > 3 ? 1 : done.size());
        assertEquals(RogueDuels.announce(run, RogueDuels.locked().subList(0, 4)).size(), 1);
        assertEquals(RogueDuels.active().subList(0, done.size()).stream().map(Rival::state).distinct().toList(), List.of(State.DUEL));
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
            RoguePathNode next = path.getReachableNodes(node).stream().filter(n -> RogueDuels.rivalOf(n) == null).findFirst().orElseThrow();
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
        // Oko asks for 7 stolen cards
        RogueRun run = run("Garruk", 4);
        run.addCardsStolen(6);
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
        run.setMaxLife(50);
        run.setCurrentLife(49);
        assertFalse(RogueChallenge.parse("Vigor$ 50").metInRun(run));
        run.gainLifeUpToMax(1);
        assertTrue(RogueChallenge.parse("Vigor$ 50").metInRun(run));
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

    private static void attack(RogueBattleTally tally, Player hero, Player other, int attackers) {
        com.google.common.collect.Multimap<forge.game.GameEntity, Card> map = com.google.common.collect.HashMultimap.create();
        for (int i = 0; i < attackers; i++) map.put(other, new Card(9000 + i, hero.getGame()));
        tally.onAttack(new forge.game.event.GameEventAttackersDeclared(hero, map));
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
        // an attack on every turn from the 3rd on, with 2 creatures or more
        while (hero.getTurn() < 2) hero.incrementTurn();
        attack(tally, hero, other, 1);
        assertFalse(met("AttackEveryTurn$ 2 2", tally), "one attacker is not enough");
        assertTrue(met("AttackEveryTurn$ 2", tally));
        hero.incrementTurn();
        attack(tally, hero, other, 2);
        assertTrue(met("AttackEveryTurn$ 3 2", tally));
        hero.incrementTurn();
        hero.incrementTurn();
        attack(tally, hero, other, 3);
        assertFalse(met("AttackEveryTurn$ 3 2", tally), "a turn without an attack");
        hero.addSpellCountered();
        assertEquals(tally.count(Kind.SpellsCountered), 1);
    }

    /** The duel is at the end of the map's list, after the final boss: beating the boss still ends the run. */
    @Test
    public void theFinalBossEndsARunWithDuelsOnTheMap() {
        challengeDone("Kaito");
        RogueRun run = run("Chandra", 5);
        assertFalse(duels(run).isEmpty());
        RoguePathNode boss = run.getPath().getNodesInRow(run.getPath().getMaxRow()).get(0);
        run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(boss));
        assertFalse(run.isRunComplete(), "the final boss still stands");
        boss.setCompleted(true);
        assertTrue(run.isRunComplete(), "beating the final boss ends the run");
        run.nextNode();
        assertSame(run.getCurrentNode(), boss, "nothing comes after the final boss");
        // and a duel, the last of the list, does not end it
        run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(duels(run).get(duels(run).size() - 1)));
        run.getCurrentNode().setCompleted(true);
        assertFalse(run.isRunComplete(), "a duel on the way does not end the run");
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
