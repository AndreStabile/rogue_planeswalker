package forge.gamemodes.rogue;

import forge.ai.AITest;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.*;

/** The battle summary shown after a won Rogue Planeswalker battle (14/12/2026). */
public class RogueBattleSummaryTest extends AITest {

    @Test
    public void coinPartsAddUpToTheVictoryCoins() {
        for (int spells = 0; spells <= 14; spells++) {
            for (int types = 0; types <= 4; types++) {
                for (int turns = 1; turns <= 20; turns++) {
                    for (boolean boss : new boolean[] {false, true}) {
                        Map<String, Integer> parts = RogueStandard.victoryCoinParts(spells, types, turns, boss);
                        int sum = parts.values().stream().mapToInt(Integer::intValue).sum();
                        assertEquals(Math.max(0, sum), RogueStandard.victoryCoins(spells, types, turns, boss),
                            spells + "/" + types + "/" + turns + "/" + boss);
                        assertEquals(parts.get("lblRogueStdCoinsBase"), Integer.valueOf(25));
                        assertFalse(parts.containsValue(0), parts.toString());
                    }
                }
            }
        }
        // a quick boss win with many spells: every part shows up
        Map<String, Integer> parts = RogueStandard.victoryCoinParts(12, 3, 4, true);
        assertEquals(parts.keySet(), java.util.Set.of("lblRogueStdCoinsBase", "lblRogueStdCoinsSpells",
            "lblRogueStdCoinsTypes", "lblRogueStdCoinsFast", "lblRogueStdCoinsBoss"));
        assertEquals(RogueStandard.victoryCoinParts(0, 0, 15, false).get("lblRogueStdCoinsSlow"), Integer.valueOf(-9));
    }

    @Test
    public void summaryTellsVigorCoinsRelicsAndTheNextBattle() {
        Map<String, Integer> parts = RogueStandard.victoryCoinParts(6, 2, 5, false);
        List<String> lines = RogueStandard.victorySummary("Rogue Planebound - Absorbing Man", RoguePlaneboundType.ELITE,
            20, 14, 17, 20, 57, 97, parts, List.of("Pingente: Vigor +3"), 2, "Ato 2 · Partida 4 de 9");
        String all = String.join("\n", lines);
        assertEquals(lines.size(), 6, all);
        assertTrue(lines.get(0).contains("Absorbing Man") && !lines.get(0).contains("Rogue Planebound"), all);
        assertTrue(lines.get(0).contains(RogueStandard.message("lblRogueStdTypeElite")), all);
        // Vigor now, what the battle took and what the win gave back
        assertTrue(lines.get(1).contains("17/20"), all);
        assertTrue(lines.get(1).contains(RogueStandard.message("lblRogueStdSummaryVigorLost", 6)), all);
        assertTrue(lines.get(1).contains(RogueStandard.message("lblRogueStdSummaryVigorHealed", 3)), all);
        // coins with where they came from
        assertTrue(lines.get(2).contains("57") && lines.get(2).contains("97"), all);
        // each source of coins is capitalised in the detail
        assertTrue(lines.get(2).toLowerCase(java.util.Locale.ROOT)
            .contains(RogueStandard.message("lblRogueStdCoinsFast", "+25").toLowerCase(java.util.Locale.ROOT)), all);
        assertEquals(lines.get(3), "Pingente: Vigor +3");
        assertTrue(lines.get(4).contains("2"), all);
        assertTrue(lines.get(5).contains("Ato 2 · Partida 4 de 9"), all);
        assertFalse(all.contains("lblRogue"), all);

        // a flawless win, no echoes and no next battle: only what happened
        List<String> short_ = RogueStandard.victorySummary(null, RoguePlaneboundType.BOSS, 20, 20, 20, 20, 0, 40,
            null, List.of(), 0, null);
        assertEquals(short_.size(), 1, short_.toString());
        assertTrue(short_.get(0).contains(RogueStandard.message("lblRogueStdSummaryVigorNoLoss")), short_.toString());
    }
}
