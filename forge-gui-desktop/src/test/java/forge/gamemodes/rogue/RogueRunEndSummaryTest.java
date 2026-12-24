package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.PaperCard;
import forge.model.FModel;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Locale;

import static org.testng.Assert.*;

/** The summary shown when a Rogue Planeswalker run ends (14/12/2026). */
public class RogueRunEndSummaryTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueRun newRun() {
        MyRandom.getRandom().setSeed(9);
        RogueStandard.setActive(true);
        RogueDeck chandra = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT).contains("chandra"))
            .findFirst().orElseThrow();
        RogueRun run = new RogueRun(chandra);
        RoguePathGenerator.generateRandomPath(run);
        return run;
    }

    @Test
    public void lostRunTellsWhoWonWhereItStoppedAndWhatWasGathered() {
        RogueRun run = newRun();
        RoguePath path = run.getPath();
        // win the first act: two battles on the way and its boss
        int won = 0;
        int bosses = 0;
        int elites = 0;
        RoguePathNode stop = null;
        for (int row = 0; row <= path.getMaxRow() && stop == null; row++) {
            RoguePathNode node = path.getNodesInRow(row).get(0);
            if (node instanceof NodePlanebound battle) {
                if (won == RogueStandard.BATTLES_PER_ACT) {
                    stop = node;
                    break;
                }
                battle.setCompleted(true);
                won++;
                if (battle.getPlaneboundType() == RoguePlaneboundType.BOSS) bosses++;
                if (battle.getPlaneboundType() == RoguePlaneboundType.ELITE) elites++;
            }
        }
        assertNotNull(stop);
        run.setCurrentNodeIndex(path.getNodes().indexOf(stop));
        PaperCard extra = FModel.getMagicDb().getCommonCards().getCard("Shock");
        run.getCurrentDeck().getMain().add(extra, 2);

        List<String> lines = RogueStandard.runEndSummary(run, false, "Rogue Planebound - Absorbing Man");
        String all = String.join("\n", lines);
        assertTrue(lines.get(0).toLowerCase(Locale.ROOT).contains("chandra"), all);
        assertTrue(lines.get(0).contains("Absorbing Man") && !lines.get(0).contains("Rogue Planebound"), all);
        assertEquals(lines.get(1), RogueStandard.message("lblRogueStdRunEndBattles", 3, 9) + " ("
            + RogueStandard.message("lblRogueStdRunEndBattlesDetail", elites, bosses) + ")", all);
        assertEquals(bosses, 1, all);
        assertTrue(lines.get(2).contains(RogueStandard.progressText(run)), all);
        assertTrue(all.contains(RogueStandard.message("lblRogueStdRunEndDeck", RogueStandard.countMain(run.getCurrentDeck()))
            + " (" + RogueStandard.message("lblRogueStdRunEndDeckAdded", 2) + ")"), all);
        // the starting relic is one of the relics gathered
        String[] start = RogueStandard.relicNameAndText(run.getSelectedRogueDeck().getStartingRelic());
        if (start != null && !run.getActiveChestEffects().isEmpty()) {
            assertTrue(all.contains(start[0]), all);
        }
        assertTrue(lines.get(lines.size() - 1).matches(".*\\d+:\\d\\d.*"), all);
        assertFalse(all.contains("lblRogue"), all);
    }

    @Test
    public void wonRunHasNoStopLine() {
        RogueRun run = newRun();
        for (RoguePathNode node : run.getPath().getNodes()) {
            if (node instanceof NodePlanebound) node.setCompleted(true);
        }
        List<String> lines = RogueStandard.runEndSummary(run, true, null);
        assertEquals(lines.get(0), RogueStandard.message("lblRogueStdRunEndWon", RogueStandard.characterName(run)));
        assertFalse(lines.get(0).contains("(Standard)"), lines.get(0));
        assertTrue(lines.get(1).startsWith(RogueStandard.message("lblRogueStdRunEndBattles", 9, 9)
            .substring(0, 10)), lines.toString());
        assertFalse(String.join("\n", lines).contains(RogueStandard.message("lblRogueStdRunEndStopped", "").trim()));
        assertTrue(RogueStandard.runEndSummary(null, true, null).isEmpty());
    }

    @Test
    public void cardsAddedCountsCopiesBeyondTheStartingDeck() {
        PaperCard shock = FModel.getMagicDb().getCommonCards().getCard("Shock");
        PaperCard bolt = FModel.getMagicDb().getCommonCards().getCard("Lightning Strike");
        Deck start = new Deck("a");
        start.getMain().add(shock, 2);
        Deck now = new Deck("b");
        now.getMain().add(shock, 3);
        now.getMain().add(bolt, 1);
        assertEquals(RogueStandard.cardsAdded(start, now), 2);
        assertEquals(RogueStandard.cardsAdded(now, start), 0);
        assertEquals(RogueStandard.cardsAdded(null, now), 4);
        assertEquals(RogueStandard.cardsAdded(start, null), 0);
    }
}
