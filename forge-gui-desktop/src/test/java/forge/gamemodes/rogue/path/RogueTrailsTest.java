package forge.gamemodes.rogue.path;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueIO;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.effect.PathUpdateContext;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * Rogue Planeswalker trails (decided 20/12/2026): the route rows change every run, and between
 * the two route rows of an act an opponent leads only to some opponents of the next row, along
 * trails that do not cross.
 */
public class RogueTrailsTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueRun newRun() {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getName().startsWith("Ajani")).findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateRandomPath(run);
        return run;
    }

    /** Checks the trails between two rows: no crossing, every node in and out, at most two each way. */
    private static void assertGoodTrails(List<List<Integer>> trails, int to, String what) {
        int[] in = new int[to];
        int lastMax = 0;
        for (int i = 0; i < trails.size(); i++) {
            List<Integer> t = trails.get(i);
            assertFalse(t.isEmpty(), what + ": node " + i + " leads nowhere");
            for (int j = 1; j < t.size(); j++) {
                assertEquals((int) t.get(j), t.get(j - 1) + 1, what + ": trails of node " + i + " are next to each other");
            }
            // no crossing: this node's leftmost trail is not left of the previous node's rightmost
            assertTrue(t.get(0) >= lastMax, what + ": trails cross at node " + i);
            lastMax = t.get(t.size() - 1);
            for (int c : t) {
                in[c]++;
            }
            if (to <= 2 * trails.size() && trails.size() <= 2 * to) {
                assertTrue(t.size() <= RoguePathGenerator.STANDARD_MAX_TRAILS, what + ": node " + i + " has " + t.size());
            }
        }
        for (int c = 0; c < to; c++) {
            assertTrue(in[c] >= 1, what + ": node " + c + " of the next row is never reached");
            if (trails.size() <= 2 * to && to <= 2 * trails.size()) {
                assertTrue(in[c] <= RoguePathGenerator.STANDARD_MAX_TRAILS, what + ": node " + c + " is reached " + in[c] + " times");
            }
        }
    }

    @Test
    public void trailsNeverCrossAndReachEveryNode() {
        Random random = new Random(7);
        for (int from = 2; from <= 4; from++) {
            for (int to = 2; to <= 4; to++) {
                for (int k = 0; k < 200; k++) {
                    assertGoodTrails(RoguePathGenerator.trailColumns(from, to, random), to, from + "->" + to);
                }
            }
        }
    }

    @Test
    public void routeWidthsUseTwoToFourOpponentsAndFitTheAct() {
        Random random = new Random(3);
        Set<String> seen = new HashSet<>();
        for (int k = 0; k < 500; k++) {
            int[] w = RoguePathGenerator.routeWidths(6, random);
            assertTrue(w[0] >= 2 && w[0] <= 4 && w[1] >= 2 && w[1] <= 4);
            assertTrue(w[0] + w[1] - 1 <= 6, "uses more normal opponents than the act has");
            seen.add(w[0] + "x" + w[1]);
        }
        assertEquals(seen.size(), 8, "every fitting shape shows up: " + seen);
        // with only 3 normal opponents, both rows have 2
        int[] w = RoguePathGenerator.routeWidths(3, random);
        assertEquals(w[0], 2);
        assertEquals(w[1], 2);
    }

    @Test
    public void eachRunHasItsOwnMapAndTrailsLimitTheChoice() {
        Set<String> layouts = new HashSet<>();
        int limited = 0;
        for (int seed = 0; seed < 40; seed++) {
            MyRandom.getRandom().setSeed(seed);
            RogueRun run = newRun();
            RoguePath path = run.getPath();
            StringBuilder layout = new StringBuilder();
            for (int row = 0; row <= path.getMaxRow(); row++) {
                List<RoguePathNode> nodes = path.getNodesInRow(row);
                layout.append(nodes.size());
                List<RoguePathNode> next = path.getNodesInRow(row + 1);
                for (RoguePathNode n : nodes) {
                    List<Integer> trail = path.getTrail(n);
                    if (trail != null) {
                        layout.append(trail);
                        if (path.getReachableNodes(n).size() < next.size()) {
                            limited++;
                        }
                    } else if (!next.isEmpty()) {
                        // only rows of one node, or rows leading to one node, are open to all
                        assertTrue(nodes.size() == 1 || next.size() == 1, "row " + row + " has no trails");
                        assertEquals(path.getReachableNodes(n).size(), next.size());
                    }
                }
                layout.append('|');
            }
            // the trails stored on the path are good trails
            for (int row = 0; row < path.getMaxRow(); row++) {
                List<RoguePathNode> nodes = path.getNodesInRow(row);
                if (!nodes.isEmpty() && path.getTrail(nodes.get(0)) != null) {
                    List<List<Integer>> trails = new ArrayList<>();
                    for (RoguePathNode n : nodes) trails.add(path.getTrail(n));
                    assertGoodTrails(trails, path.getNodesInRow(row + 1).size(), "seed " + seed + " row " + row);
                }
            }
            layouts.add(layout.toString());
        }
        assertTrue(layouts.size() >= 35, "maps repeat too much: " + layouts.size() + " different in 40 runs");
        assertTrue(limited > 100, "trails should usually close off part of the next row: " + limited);
    }

    @Test
    public void afterABattleOnlyTheTrailsAreOpen() {
        MyRandom.getRandom().setSeed(11);
        RogueRun run = newRun();
        RoguePath path = run.getPath();
        List<RoguePathNode> first = path.getNodesInRow(0);
        RoguePathNode chosen = first.get(first.size() - 1);
        chosen.setCompleted(true);
        List<Integer> open = path.getVisibleNodesInCurrentRow(1, new PathUpdateContext());
        List<Integer> expected = new ArrayList<>();
        for (RoguePathNode n : path.getNodesInRow(1)) {
            if (path.getTrail(chosen).contains(n.getColumnIndex())) expected.add(path.getNodes().indexOf(n));
        }
        assertEquals(open, expected);
        // an effect that opens the whole row still does
        PathUpdateContext all = new PathUpdateContext();
        all.allowAllNodesInCurrentRow = true;
        assertEquals(path.getVisibleNodesInCurrentRow(1, all).size(), path.getNodesInRow(1).size());
    }

    @Test
    public void trailsSurviveSavingAndLoading() {
        MyRandom.getRandom().setSeed(5);
        RogueRun run = newRun();
        run.setName("trails-test-" + System.nanoTime());
        try {
            RogueIO.saveRun(run);
            RogueRun loaded = RogueIO.loadRun(RogueIO.getRogueFile(run));
            assertNotNull(loaded);
            for (int i = 0; i < run.getPath().getNodeCount(); i++) {
                assertEquals(loaded.getPath().getReachableNodeIndices(i), run.getPath().getReachableNodeIndices(i), "node " + i);
            }
        } finally {
            RogueIO.deleteRun(run);
        }
    }
}
