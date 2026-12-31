package forge.gamemodes.rogue;

import forge.gui.GuiBase;
import forge.gui.interfaces.IGuiBase;
import forge.net.HeadlessGuiDesktop;
import forge.ai.AITest;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.path.NodeBazaar;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.NodeSanctum;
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
import java.util.stream.Collectors;

import static org.testng.Assert.*;

/** One boss after another once the run is won, each with 10 more life and one more relic (André, 30/12/2026). */
public class RogueEndgameTest extends AITest {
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

    /** A run whose final boss just fell. */
    private static RogueRun wonRun(long seed) {
        RogueRun run = new RogueRun(character("Ajani"));
        run.setName("endgame-test");
        RoguePathGenerator.generateStandardPath(run, seed);
        RoguePathNode last = run.getPath().getNodesInRow(run.getPath().getMaxRow()).get(0);
        run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(last));
        last.setCompleted(true);
        return run;
    }

    private static NodePlanebound boss(RogueRun run) {
        return run.getPath().getNodes().stream().filter(n -> n instanceof NodePlanebound && RogueDuels.rivalOf(n) == null)
            .map(NodePlanebound.class::cast).findFirst().orElseThrow();
    }

    private static void beat(RogueRun run, NodePlanebound node) {
        run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(node));
        node.setCompleted(true);
        RogueEndgame.bossBeaten(run, node);
    }

    @Test
    public void eachFightIsHarderAndEveryThirdOneIsARunsBoss() {
        for (long seed = 1; seed <= 40; seed++) {
            RogueRun run = wonRun(seed);
            List<String> met = new ArrayList<>();
            for (int fight = 1; fight <= 30; fight++) {
                assertTrue(RogueEndgame.awaitsChoice(run));
                RogueEndgame.Offer offer = RogueEndgame.offer(run);
                RogueEndgame.begin(run);
                assertFalse(run.isRunComplete());
                NodePlanebound boss = boss(run);
                String name = boss.getRoguePlanebound().planeboundName();
                RoguePlaneboundType inRuns = RogueConfig.loadPlanebounds().stream()
                    .filter(p -> p.equals(boss.getRoguePlanebound())).findFirst().orElseThrow().type();
                assertEquals(inRuns, fight % 3 == 0 ? RoguePlaneboundType.BOSS : RoguePlaneboundType.ELITE, "fight " + fight);
                assertEquals(boss.getPlaneboundType(), RoguePlaneboundType.BOSS);
                assertEquals(boss.getBossCurse() != null, fight % 3 == 0);
                int life = boss.getPlaneboundLife(run.getPath().getDifficultyBattle(boss.getRowIndex()));
                assertEquals(life, 25 + 10 * fight);
                assertEquals(boss.getRelics().size(), 3 + fight, "relics of fight " + fight);
                assertEquals(new HashSet<>(boss.getRelics()).size(), 3 + fight);
                // the player was told about this very fight
                assertEquals(List.of(offer.fight(), offer.opponent(), offer.life(), offer.relics()), List.of(fight, name, life, 3 + fight));
                assertTrue(met.isEmpty() || !met.get(met.size() - 1).equals(name), "the same boss twice in a row");
                met.add(name);
                // a shop or a rest, then the boss
                assertEquals(run.getPath().getNodeCount(), 3);
                assertEquals(open(run), Set.copyOf(run.getPath().getNodesInRow(0)));
                assertTrue(run.getPath().getNode(0) instanceof NodeBazaar && run.getPath().getNode(1) instanceof NodeSanctum);
                beat(run, boss);
                assertEquals(run.getEndgameWins(), fight);
            }
            assertEquals(new HashSet<>(met.subList(0, 9)).size(), 9, "nine opponents before one comes back");
        }
    }

    @Test
    public void everyExtraRelicHasAnEmblem() {
        RogueRun run = wonRun(3);
        List<String> extra = RogueEndgame.extraRelics(run);
        assertEquals(extra.size(), 54);
        assertEquals(new HashSet<>(extra).size(), extra.size());
        for (String id : extra) {
            assertNotNull(ChestEffect.fromId(id).getEffectCardReference(), id);
        }
    }

    @Test
    public void theVigorIsRestoredOnceAndTheTowerIsKept() {
        RogueRun run = wonRun(4);
        run.setCurrentLife(3);
        RogueEndgame.begin(run);
        assertEquals(run.getCurrentLife(), run.getMaxLife());
        assertTrue(run.getTrail().isTower());
        run.setCurrentLife(5);
        beat(run, boss(run));
        RogueEndgame.begin(run);
        assertEquals(run.getCurrentLife(), 5);
        assertTrue(run.getTrail().isTower());
        assertEquals(RogueStandard.progressText(run), RogueStandard.message("lblRogueStdProgressEndgame", 2));
    }

    /** The duels come first, then a shop or a rest, then the boss, and no duel has to be fought (André, 30/12/2026). */
    @Test
    public void theDuelsComeBeforeTheShopAndTheBoss() {
        for (String who : List.of("Elspeth", "Kaito", "Ral", "Kaya")) {
            RogueMetaProgress.getInstance().recordChallengeDone(character(who).getCommanderCardName());
        }
        RogueRun run = wonRun(6);
        RogueEndgame.begin(run);
        RoguePath path = run.getPath();
        List<RoguePathNode> duels = path.getNodesInRow(0);
        assertEquals(duels.size(), 3, "at most three duels before one boss");
        assertTrue(duels.stream().allMatch(d -> RogueDuels.rivalOf(d) != null));
        RoguePathNode shop = path.getNodesInRow(1).get(0);
        assertTrue(shop instanceof NodeBazaar);
        RoguePathNode rest = path.getNodesInRow(1).get(1);
        assertTrue(rest instanceof NodeSanctum);
        assertEquals(path.getNodesInRow(1).size(), 2);
        assertEquals(path.getNodesInRow(2), List.of(boss(run)));
        assertEquals(RogueDuels.mapLine(rival("Elspeth"), run), RogueStandard.message("lblRogueStdDuelBeforeBoss"));
        assertEquals(RogueDuels.mapLine(rival("Kaya"), run), RogueStandard.message("lblRogueStdDuelNextBoss"));
        assertFalse(path.isFaceDown(run, shop), "the map shows the shop from the start");
        // every duel, the shop and the rest are open, the boss is not
        assertEquals(open(run), Set.of(duels.get(0), duels.get(1), duels.get(2), shop, rest));

        // one duel won: the next one, the shop or the rest
        NodePlanebound first = (NodePlanebound) run.getCurrentNode();
        assertSame(first, duels.get(0));
        beat(run, first);
        assertNotNull(RogueDuels.duelWon(run, first));
        assertFalse(run.isRunComplete());
        assertEquals(run.getEndgameWins(), 0);
        run.nextNode();
        assertSame(run.getCurrentNode(), duels.get(1));
        assertEquals(open(run), Set.of(duels.get(1), duels.get(2), shop, rest));

        // the other two are left behind: after the rest only the boss is open, and the shop is lost
        run.setCurrentNodeIndex(path.getNodes().indexOf(rest));
        assertEquals(open(run), Set.of(duels.get(1), duels.get(2), shop, rest));
        rest.setCompleted(true);
        run.nextNode();
        assertSame(run.getCurrentNode(), boss(run));
        assertEquals(open(run), Set.of(boss(run)));
        beat(run, boss(run));
        assertTrue(RogueEndgame.awaitsChoice(run));
        // those left behind come back before the next boss
        RogueEndgame.begin(run);
        assertEquals(run.getPath().getNodesInRow(0).stream().map(RogueDuels::rivalOf).map(RogueFaces::shortName).toList(),
            List.of("Kaito", "Ral", "Kaya"));
    }

    private static RogueDuels.Rival rival(String who) {
        return RogueDuels.active().stream().filter(r -> RogueFaces.shortName(r.name()).equals(who)).findFirst().orElseThrow();
    }

    private static Set<RoguePathNode> open(RogueRun run) {
        return run.getPath().getVisibleNodesInCurrentRow(run.getCurrentNode().getRowIndex(), null).stream()
            .map(run.getPath()::getNode).collect(Collectors.toSet());
    }

    @Test
    public void losingInTheEndgameStillCountsAsAVictory() {
        RogueRun run = wonRun(8);
        RogueEndgame.begin(run);
        beat(run, boss(run));
        RogueEndgame.begin(run);
        assertTrue(RogueEndgame.isTrailWon(run));
        RogueMetaProgress progress = RogueMetaProgress.getInstance();
        int won = progress.getTotalRunsWon();
        run.setCurrentLife(0);
        // the won run unlocks achievements, and their trophies need a skin that only the real window loads: other tests leave
        // a real GuiDesktop behind
        IGuiBase previous = GuiBase.getInterface();
        GuiBase.setInterface(new HeadlessGuiDesktop());
        try {
            RogueWinLoseController.finalizeRunDefeat(run, "Bonny Pall, Clearcutter");
        } finally {
            GuiBase.setInterface(previous);
        }
        assertEquals(progress.getTotalRunsWon(), won + 1);
        RogueRunHistoryEntry entry = progress.getRunHistory().get(progress.getRunHistory().size() - 1);
        assertEquals(entry.getShownOutcome(), "VICTORY");
        assertEquals(entry.getEndgameWins(), 1);
        assertFalse(entry.getPath().isEmpty(), "the climb is in the history");
        assertEquals(progress.getEndgameRecord(run.getStartingCommanderName()), 1);
        RogueIO.deleteRun(run);
    }

    @Test
    public void theEndgameIsKeptWhenSaved() throws Exception {
        RogueRun run = wonRun(9);
        RogueEndgame.begin(run);
        String boss = boss(run).getRoguePlanebound().planeboundName();
        RogueIO.saveRun(run);
        try {
            RogueRun loaded = RogueIO.loadRun(RogueIO.getRogueFile(run));
            assertTrue(RogueEndgame.isOn(loaded));
            assertEquals(boss(loaded).getRoguePlanebound().planeboundName(), boss);
            assertEquals(boss(loaded).getRelics(), boss(run).getRelics());
            assertEquals(RogueEndgame.offer(loaded), RogueEndgame.offer(run));
            assertTrue(loaded.getTrail().isTower());
        } finally {
            RogueIO.deleteRun(run);
        }
    }
}
