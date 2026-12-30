package forge.gamemodes.rogue.path;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueEvent;
import forge.gamemodes.rogue.RogueIO;
import forge.gamemodes.rogue.RoguePlaneboundType;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.PathUpdateContext;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The Rogue Planeswalker tower (decided 26/12/2026, after the Ascent mode of NeoForge): three acts
 * of 12 floors, climbed along six climbs that never cross, with the stops drawn by the Ascent's
 * rules, and the whole map rebuilt from its seed.
 */
public class RogueTowerMapTest extends AITest {

    private static final int FLOORS = RoguePathGenerator.TOWER_FLOORS;

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueRun newRun(long seed) {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getName().startsWith("Ajani")).findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateStandardPath(run, seed);
        return run;
    }

    /** One line per stop: row, column, what it holds and where it leads. */
    private static String layout(RoguePath path) {
        StringBuilder sb = new StringBuilder();
        for (RoguePathNode node : path.getNodes()) {
            sb.append(node.getRowIndex()).append(':').append(node.getColumnIndex()).append(' ').append(node.getType());
            if (node instanceof NodePlanebound battle) {
                sb.append(' ').append(battle.getRoguePlanebound().planeboundName()).append(' ').append(battle.getBossCurse());
            } else if (node instanceof NodeEvent event) {
                sb.append(' ').append(event.getEvent().name());
            } else if (node instanceof NodeChest chest) {
                sb.append(' ').append(chest.getChestEffects());
            }
            sb.append(" -> ").append(path.getTrail(node)).append('\n');
        }
        return sb.toString();
    }

    @Test
    public void theTowerNamesNoOpponentOnTheMap() {
        // André, 26/12/2026: the tower shows only the kind of each battle; who waits there is for relics to reveal
        RogueRun run = newRun(7);
        assertFalse(RogueStandard.mapShowsOpponents(run));
        RogueRun legacy = newRun(7);
        legacy.getPath().setFloorsPerAct(0);
        assertTrue(RogueStandard.mapShowsOpponents(legacy));
    }

    @Test
    public void eachActHasTwelveFloorsWithTheAscentStops() {
        for (long seed = 1; seed <= 30; seed++) {
            RoguePath path = newRun(seed).getPath();
            assertTrue(path.isTower());
            assertEquals(path.getFloorsPerAct(), FLOORS);
            assertEquals(path.getSeed(), seed);
            assertEquals(path.getMaxRow(), 3 * FLOORS - 1, "seed " + seed);
            for (int act = 0; act < 3; act++) {
                for (int floor = 0; floor < FLOORS; floor++) {
                    int row = act * FLOORS + floor;
                    List<RoguePathNode> nodes = path.getNodesInRow(row);
                    assertFalse(nodes.isEmpty(), "seed " + seed + " row " + row + " is empty");
                    assertTrue(nodes.size() <= RoguePathGenerator.TOWER_COLUMNS);
                    assertEquals(path.actOfRow(row), act);
                    assertEquals(path.floorOfRow(row), floor);
                    for (RoguePathNode node : nodes) {
                        String where = "seed " + seed + " act " + (act + 1) + " floor " + (floor + 1);
                        RoguePlaneboundType type = node instanceof NodePlanebound b ? b.getPlaneboundType() : null;
                        if (floor == 0) {
                            assertEquals(type, RoguePlaneboundType.NORMAL, where);
                        } else if (floor == RoguePathGenerator.TOWER_TREASURE_FLOOR) {
                            assertTrue(node instanceof NodeChest, where);
                        } else if (floor == RoguePathGenerator.TOWER_CHOICE_FLOOR) {
                            assertEquals(nodes.size(), 2, where + ": a shop or a rest");
                            assertTrue(nodes.get(0) instanceof NodeBazaar && nodes.get(1) instanceof NodeSanctum, where);
                            assertEquals(path.getReachableNodes(node), path.getNodesInRow(row + 1), where + ": taking one leads to the boss");
                        } else if (floor == FLOORS - 1) {
                            assertEquals(nodes.size(), 1, where + ": one boss");
                            assertEquals(type, RoguePlaneboundType.BOSS, where);
                            assertNotNull(((NodePlanebound) node).getBossCurse(), where + ": the curse shows from the start");
                        } else {
                            assertFalse(type == RoguePlaneboundType.BOSS, where);
                            if (floor < RoguePathGenerator.TOWER_NO_HARD_BELOW) {
                                assertFalse(type == RoguePlaneboundType.ELITE, where + ": no elite this low");
                                assertFalse(node instanceof NodeSanctum, where + ": no rest this low");
                                if (act == 0) {
                                    assertFalse(node instanceof NodeBazaar, where + ": no shop this low in act 1");
                                }
                            }
                            if (floor == RoguePathGenerator.TOWER_CHOICE_FLOOR - 1) {
                                assertFalse(node instanceof NodeSanctum || node instanceof NodeBazaar, where + ": nobody gets both in a row");
                                assertEquals(path.getReachableNodes(node), path.getNodesInRow(row + 1), where + ": every climb has the choice");
                            }
                        }
                        if (node instanceof NodeEvent event) {
                            assertTrue(event.getEvent().isStandardEvent(), where + ": " + event.getEvent());
                        }
                        if (node instanceof NodeChest chest) {
                            assertEquals(chest.getChestEffects().size(), 3, where);
                            for (ChestEffect relic : chest.getChestEffects()) {
                                assertTrue(relic.isStandardRelic() && !relic.isDarkRelic(), where + ": " + relic.getId());
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    public void theSameSeedBuildsTheSameTowerAndOthersDiffer() {
        assertEquals(layout(newRun(42).getPath()), layout(newRun(42).getPath()));
        Set<String> layouts = new HashSet<>();
        for (long seed = 100; seed < 120; seed++) {
            layouts.add(layout(newRun(seed).getPath()));
        }
        assertEquals(layouts.size(), 20, "every seed draws its own tower");
    }

    @Test
    public void climbsNeverCrossAndEveryStopIsOnAWayToTheBoss() {
        for (long seed = 1; seed <= 40; seed++) {
            RoguePath path = newRun(seed).getPath();
            for (int row = 0; row < path.getMaxRow(); row++) {
                List<int[]> edges = new ArrayList<>();
                for (RoguePathNode node : path.getNodesInRow(row)) {
                    List<RoguePathNode> next = path.getReachableNodes(node);
                    assertFalse(next.isEmpty(), "seed " + seed + " row " + row + " col " + node.getColumnIndex() + " leads nowhere");
                    for (RoguePathNode to : next) {
                        assertTrue(path.floorOfRow(row) >= RoguePathGenerator.TOWER_CHOICE_FLOOR - 1 || Math.abs(to.getColumnIndex() - node.getColumnIndex()) <= 1,
                            "seed " + seed + " row " + row + ": a climb moves at most one place a floor");
                        edges.add(new int[] {node.getColumnIndex(), to.getColumnIndex()});
                    }
                }
                if (path.floorOfRow(row) == RoguePathGenerator.TOWER_CHOICE_FLOOR - 1) {
                    continue; // every climb leads to both the shop and the rest
                }
                for (int[] a : edges) {
                    for (int[] b : edges) {
                        assertFalse(a[0] < b[0] && a[1] > b[1], "seed " + seed + " row " + row + ": climbs cross");
                    }
                }
            }
            // every stop can be reached from the foot of the tower
            Set<RoguePathNode> seen = new HashSet<>(path.getNodesInRow(0));
            Deque<RoguePathNode> todo = new ArrayDeque<>(seen);
            while (!todo.isEmpty()) {
                for (RoguePathNode next : path.getReachableNodes(todo.pop())) {
                    if (seen.add(next)) {
                        todo.push(next);
                    }
                }
            }
            assertEquals(seen.size(), path.getNodeCount(), "seed " + seed + ": some stops cannot be reached");
            // and every stop but the last boss leads on, so all of them end at a boss
            RoguePathNode last = path.getNodesInRow(path.getMaxRow()).get(0);
            for (RoguePathNode node : path.getNodes()) {
                assertTrue(node == last || !path.getReachableNodes(node).isEmpty());
            }
        }
    }

    @Test
    public void restShopAndEliteDoNotFollowTheSameKind() {
        for (long seed = 1; seed <= 60; seed++) {
            RoguePath path = newRun(seed).getPath();
            for (RoguePathNode node : path.getNodes()) {
                String kind = kindOf(node);
                if (!kind.equals("REST") && !kind.equals("SHOP") && !kind.equals("ELITE")) {
                    continue;
                }
                for (RoguePathNode next : path.getReachableNodes(node)) {
                    assertFalse(kindOf(next).equals(kind), "seed " + seed + ": " + kind + " twice in a row at row " + next.getRowIndex());
                }
            }
        }
    }

    private static String kindOf(RoguePathNode node) {
        if (node instanceof NodePlanebound b) {
            return b.getPlaneboundType() == RoguePlaneboundType.ELITE ? "ELITE" : b.getPlaneboundType().name();
        }
        return node instanceof NodeSanctum ? "REST" : node instanceof NodeBazaar ? "SHOP" : node.getType().name();
    }

    @Test
    public void everyActHasItsOwnOpponentsAndTheDrawStaysClose() {
        int battles = 0;
        int elites = 0;
        int events = 0;
        int shops = 0;
        int rests = 0;
        int drawn = 0;
        for (long seed = 1; seed <= 200; seed++) {
            RoguePath path = newRun(seed).getPath();
            for (RoguePathNode node : path.getNodes()) {
                int floor = path.floorOfRow(node.getRowIndex());
                if (node instanceof NodePlanebound battle) {
                    // each act takes its opponents from its own pool (minRow 0, 3 or 6)
                    assertEquals(battle.getRoguePlanebound().minRow() / RoguePathGenerator.STANDARD_BATTLES_PER_ACT,
                        path.actOfRow(node.getRowIndex()), battle.getRoguePlanebound().planeboundName());
                }
                if (floor == 0 || floor == RoguePathGenerator.TOWER_TREASURE_FLOOR || floor >= RoguePathGenerator.TOWER_CHOICE_FLOOR) {
                    continue;
                }
                drawn++;
                switch (kindOf(node)) {
                    case "NORMAL" -> battles++;
                    case "ELITE" -> elites++;
                    case "REST" -> rests++;
                    case "SHOP" -> shops++;
                    default -> events++;
                }
            }
        }
        // the Ascent's chances, a little bent by the no-repeat rule and the low floors
        double b = battles / (double) drawn;
        double e = events / (double) drawn;
        assertTrue(b > 0.45 && b < 0.65, "battles " + b);
        assertTrue(e > 0.17 && e < 0.28, "events " + e);
        assertTrue(elites > 0 && shops > 0 && rests > 0);
    }

    @Test
    public void difficultyReadsTheActOfTheStop() {
        RoguePath path = newRun(9).getPath();
        for (int row = 0; row <= path.getMaxRow(); row++) {
            int act = row / FLOORS;
            assertEquals(path.getDifficultyBattle(row), act * 3 + 1, "row " + row);
            assertEquals(RogueStandard.minimumDeckSize(path.getDifficultyBattle(row)), 30 + 5 * act);
        }
        for (RoguePathNode node : path.getNodes()) {
            if (node instanceof NodePlanebound battle) {
                int act = path.actOfRow(node.getRowIndex());
                int life = battle.getPlaneboundLife(path.getDifficultyBattle(node.getRowIndex()));
                int expected = 10 + 5 * act + (battle.getPlaneboundType() == RoguePlaneboundType.BOSS ? 5 : 0);
                assertEquals(life, expected, battle.getRoguePlanebound().planeboundName());
            }
        }
    }

    @Test
    public void afterAStopOnlyItsClimbsAreOpen() {
        RogueRun run = newRun(11);
        RoguePath path = run.getPath();
        RoguePathNode chosen = path.getNodesInRow(0).get(0);
        run.setCurrentNodeIndex(path.getNodes().indexOf(chosen));
        chosen.setCompleted(true);
        List<Integer> open = path.getVisibleNodesInCurrentRow(1, new PathUpdateContext());
        List<Integer> expected = new ArrayList<>();
        for (RoguePathNode n : path.getNodesInRow(1)) {
            if (path.getTrail(chosen).contains(n.getColumnIndex())) {
                expected.add(path.getNodes().indexOf(n));
            }
        }
        assertEquals(open, expected);
        assertTrue(open.size() < path.getNodesInRow(1).size() || path.getNodesInRow(1).size() == open.size());
        // the header names the act and the floor
        assertEquals(RogueStandard.progressText(run), RogueStandard.message("lblRogueStdProgressTower", 1, 2, FLOORS));
    }

    @Test
    public void theTowerSurvivesSavingAndLoading() {
        RogueRun run = newRun(5);
        run.setName("tower-test-" + System.nanoTime());
        try {
            RogueIO.saveRun(run);
            RogueRun loaded = RogueIO.loadRun(RogueIO.getRogueFile(run));
            assertNotNull(loaded);
            assertTrue(loaded.getPath().isTower());
            assertEquals(loaded.getPath().getSeed(), 5L);
            assertEquals(layout(loaded.getPath()), layout(run.getPath()));
            for (int i = 0; i < run.getPath().getNodeCount(); i++) {
                assertEquals(loaded.getPath().getReachableNodeIndices(i), run.getPath().getReachableNodeIndices(i), "node " + i);
            }
        } finally {
            RogueIO.deleteRun(run);
        }
    }

    @Test
    public void rogueCommanderKeepsItsOwnEventsAndMap() {
        for (RogueEvent event : RogueEvent.values()) {
            assertEquals(event.isAvailable(), !event.isStandardEvent(), event.name());
        }
        RogueStandard.setActive(false);
        RogueDeck commander = RogueConfig.loadRogueDecks().stream().filter(d -> !d.isStandard()).findFirst().orElseThrow();
        RogueRun run = new RogueRun(commander);
        RoguePathGenerator.generateRandomPath(run);
        assertFalse(run.getPath().isTower());
        assertEquals(run.getPath().actOfRow(3), -1);
        for (RoguePathNode node : run.getPath().getNodes()) {
            if (node instanceof NodeEvent event) {
                assertFalse(event.getEvent().isStandardEvent(), event.getEvent().name());
            }
        }
    }
}
