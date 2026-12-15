package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.localinstance.skin.FSkinProp;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.testng.Assert.*;

/** Each line of the result summaries carries an icon, the same ones as the map's top bar (15/12/2026). */
public class RogueSummaryIconsTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    @Test
    public void victoryLinesHaveTheTopBarIcons() {
        Map<String, Integer> parts = new LinkedHashMap<>();
        parts.put("lblRogueStdCoinsBase", 25);
        List<RogueSummaryLine> lines = RogueStandard.victorySummaryLines("Absorbing Man", RoguePlaneboundType.NORMAL,
            20, 17, 20, 20, 25, 65, parts, List.of("Relic did something"), 2, "Ato 1");
        assertEquals(lines.size(), 6);
        assertEquals(lines.get(0).getIcon(), FSkinProp.ICO_QUEST_BIG_SWORD, "opponent");
        assertEquals(lines.get(1).getIcon(), FSkinProp.ICO_QUEST_LIFE, "Vigor, as in the top bar");
        assertEquals(lines.get(2).getIcon(), FSkinProp.ICO_QUEST_COIN, "coins, as in the top bar");
        assertEquals(lines.get(3).getIcon(), FSkinProp.ICO_QUEST_CHARM, "relic effects, as in the preview");
        assertEquals(lines.get(4).getIcon(), FSkinProp.ICO_QUEST_GOLD, "Echoes, as in the top bar");
        assertEquals(lines.get(5).getIcon(), FSkinProp.ICO_QUEST_MAP, "next battle, as the progress in the top bar");
        // the texts are the same as the plain summary's
        assertEquals(RogueSummaryLine.texts(lines), RogueStandard.victorySummary("Absorbing Man",
            RoguePlaneboundType.NORMAL, 20, 17, 20, 20, 25, 65, parts, List.of("Relic did something"), 2, "Ato 1"));
    }

    @Test
    public void runEndLinesAllHaveIcons() {
        RogueStandard.setActive(true);
        RogueDeck deck = RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard).findFirst().orElseThrow();
        RogueRun run = new RogueRun(deck);
        forge.gamemodes.rogue.path.RoguePathGenerator.generateRandomPath(run);
        for (boolean won : new boolean[]{true, false}) {
            List<RogueSummaryLine> lines = RogueStandard.runEndSummaryLines(run, won, "Rogue Planebound - Absorbing Man");
            assertFalse(lines.isEmpty());
            for (RogueSummaryLine line : lines) {
                assertNotNull(line.getIcon(), "icon for " + line.getText());
            }
            assertEquals(lines.get(0).getIcon(), won ? FSkinProp.IMG_SPECIAL_TROPHY : FSkinProp.ICO_QUEST_BIG_SWORD);
            assertEquals(RogueSummaryLine.texts(lines), RogueStandard.runEndSummary(run, won, "Rogue Planebound - Absorbing Man"));
        }
    }
}
