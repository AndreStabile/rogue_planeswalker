package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.List;

import static org.testng.Assert.*;

/** What the map shows of a revealed opponent before the battle (14/12/2026): colors and relics. */
public class RogueOpponentPreviewTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static List<RoguePlanebound> standardOpponents() {
        RogueStandard.setActive(true);
        return RogueConfig.loadPlanebounds().stream()
            .filter(pb -> RogueConfig.loadPlaneboundDeck(pb) != null)
            .toList();
    }

    @Test
    public void everyOpponentHasColorsInWubrgOrder() {
        List<RoguePlanebound> all = standardOpponents();
        assertFalse(all.isEmpty());
        List<String> order = List.of("W", "U", "B", "R", "G");
        for (RoguePlanebound pb : all) {
            Deck deck = RogueConfig.loadPlaneboundDeck(pb);
            List<String> colors = RogueStandard.deckColors(deck);
            assertFalse(colors.isEmpty(), pb.planeboundName());
            for (int i = 1; i < colors.size(); i++) {
                assertTrue(order.indexOf(colors.get(i - 1)) < order.indexOf(colors.get(i)), pb.planeboundName() + " " + colors);
            }
        }
        assertEquals(RogueStandard.deckColors(null), List.of());
    }

    @Test
    public void bossesShowTheirThreeRelicsWithText() {
        RoguePlanebound boss = standardOpponents().stream()
            .filter(pb -> pb.type() == RoguePlaneboundType.BOSS)
            .findFirst().orElseThrow();
        List<String> relics = RogueConfig.loadPlaneboundRelics(boss);
        assertEquals(relics.size(), 3, boss.planeboundName());
        String html = RogueStandard.opponentPreview(RogueStandard.deckColors(RogueConfig.loadPlaneboundDeck(boss)), relics);
        assertTrue(html.startsWith("<html>") && html.endsWith("</html>"));
        assertTrue(html.contains(RogueStandard.message("lblRogueStdPreviewRelics", 3)), html);
        for (String id : relics) {
            String[] relic = RogueStandard.relicNameAndText(id);
            assertNotNull(relic, id);
            assertTrue(html.contains(relic[0].replace("&", "&amp;")), html);
        }
        assertFalse(html.contains("lblRogue"), html);
    }

    @Test
    public void mapLineNamesTheOpponentItsColorsAndRelics() {
        RoguePlanebound boss = standardOpponents().stream()
            .filter(pb -> pb.type() == RoguePlaneboundType.BOSS)
            .findFirst().orElseThrow();
        List<String> relics = RogueConfig.loadPlaneboundRelics(boss);
        String line = RogueStandard.opponentPreviewLine(boss.planeboundName(), List.of("B", "G"), relics);
        assertTrue(line.contains(RogueStandard.displayName(boss.planeboundName())), line);
        assertTrue(line.contains(RogueStandard.message("lblRogueStdColorB") + ", " + RogueStandard.message("lblRogueStdColorG")), line);
        for (String id : relics) {
            assertTrue(line.contains(RogueStandard.relicNameAndText(id)[0]), line);
        }
        assertFalse(line.contains("lblRogue") || line.contains("Rogue Relic"), line);
        assertTrue(RogueStandard.opponentPreviewLine("X", List.of(), List.of())
            .contains(RogueStandard.message("lblRogueStdPreviewNoRelics")));
    }

    @Test
    public void previewWithoutRelicsOrColorsSaysSo() {
        String html = RogueStandard.opponentPreview(List.of(), List.of());
        assertTrue(html.contains(RogueStandard.message("lblRogueStdColorless")), html);
        assertTrue(html.contains(RogueStandard.message("lblRogueStdPreviewNoRelics")), html);
        String two = RogueStandard.opponentPreview(List.of("U", "R"), List.of());
        assertTrue(two.contains(RogueStandard.message("lblRogueStdColorU") + ", " + RogueStandard.message("lblRogueStdColorR")), two);
    }
}
