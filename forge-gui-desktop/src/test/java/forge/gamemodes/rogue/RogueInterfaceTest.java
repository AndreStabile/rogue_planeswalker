package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.flow.RogueStart;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.localinstance.properties.ForgeConstants;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import static org.testng.Assert.*;

/**
 * Phase 1 of the new look (decided 14/12/2026): only the planeswalkers on the character screen,
 * the map header with Vigor, coins and act/battle, relic names without the "Rogue Relic - " prefix,
 * and the mode's own tutorials in English and Portuguese.
 */
public class RogueInterfaceTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static Map<String, String> props(String file) throws IOException {
        Map<String, String> map = new HashMap<>();
        for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, file).toPath(), StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (!line.startsWith("#") && eq > 0) map.put(line.substring(0, eq), line.substring(eq + 1));
        }
        return map;
    }

    private static RogueDeck standardDeck(String name) {
        return RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT).contains(name))
            .findFirst().orElseThrow(() -> new AssertionError("no deck " + name));
    }

    @Test
    public void characterScreenOffersOnlyThePlaneswalkersWithTheFirstFiveFree() {
        List<RogueDeck> roster = RogueStart.roster(false);
        assertEquals(roster.size(), 52, roster.toString());
        assertEquals(roster.stream().filter(RogueDeck::isUnlocked).count(), 5, roster.toString());
        for (RogueDeck deck : roster) {
            assertTrue(deck.isStandard(), deck.getName());
        }
    }

    @Test
    public void characterTextShowsRelicVigorAndCoinsWithoutTheOldPrefix() {
        for (String name : List.of("ajani", "jace", "liliana", "chandra", "garruk")) {
            RogueDeck deck = standardDeck(name);
            assertFalse(deck.getDescription().startsWith("Rogue Standard"), deck.getDescription());
            String summary = RogueStandard.characterSummary(deck);
            String[] relic = RogueStandard.relicNameAndText(deck.getStartingRelic());
            assertNotNull(relic, name);
            assertFalse(relic[0].startsWith("Rogue"), relic[0]);
            assertTrue(summary.contains(relic[0]), summary);
            assertTrue(summary.contains("20") && summary.contains("40"), summary);
        }
    }

    @Test
    public void relicNamesLoseThePrefix() {
        assertEquals(RogueStandard.displayName("Rogue Relic - Benalish War-Banner"), "Benalish War-Banner");
        assertEquals(RogueStandard.displayName("Zidane, Tantalus Thief"), "Zidane, Tantalus Thief");
        assertEquals(RogueStandard.displayName(null), "");
    }

    @Test
    public void actsFollowTheBattleNumber() {
        int[] expected = {1, 1, 1, 1, 2, 2, 2, 3, 3, 3, 3};
        for (int battle = 0; battle <= 10; battle++) {
            assertEquals(RogueStandard.actOf(battle), expected[battle], "battle " + battle);
        }
    }

    /** Climbs a whole tower: the header names the act and the floor of the stop ahead. */
    @Test
    public void headerCountsTheFloorAheadAlongTheWholeTower() {
        for (int seed = 0; seed < 10; seed++) {
            RogueStandard.setActive(true);
            RogueRun run = new RogueRun(standardDeck("ajani"));
            RoguePathGenerator.generateStandardPath(run, seed);
            RoguePath path = run.getPath();
            int floors = path.getFloorsPerAct();
            assertEquals(RogueStandard.progressText(run), RogueStandard.message("lblRogueStdProgressTower", 1, 1, floors));
            RoguePathNode node = path.getNodesInRow(0).get(0);
            for (int row = 0; row <= path.getMaxRow(); row++) {
                run.setCurrentNodeIndex(path.getNodes().indexOf(node));
                String here = RogueStandard.message("lblRogueStdProgressTower", row / floors + 1, row % floors + 1, floors);
                assertEquals(RogueStandard.progressText(run), here, "seed " + seed + " row " + row);
                node.setCompleted(true);
                if (row < path.getMaxRow()) {
                    int next = row + 1;
                    assertEquals(RogueStandard.progressText(run),
                        RogueStandard.message("lblRogueStdProgressTower", next / floors + 1, next % floors + 1, floors));
                    node = path.getReachableNodes(node).get(0);
                }
            }
            // after the last boss the header stays on the top floor
            assertEquals(RogueStandard.progressText(run), RogueStandard.message("lblRogueStdProgressTower", 3, floors, floors));
        }
    }

    /** Every tutorial has its own text in both languages, with the same chunks, and no stray apostrophes. */
    @Test
    public void tutorialsAreTranslatedInBothLanguages() throws IOException {
        Map<String, String> en = props("en-US.properties");
        Map<String, String> pt = props("pt-BR.properties");
        TreeSet<String> enKeys = new TreeSet<>();
        TreeSet<String> ptKeys = new TreeSet<>();
        en.keySet().stream().filter(k -> k.startsWith(RogueTutorial.KEY_PREFIX)).forEach(enKeys::add);
        pt.keySet().stream().filter(k -> k.startsWith(RogueTutorial.KEY_PREFIX)).forEach(ptKeys::add);
        assertEquals(ptKeys, enKeys);
        for (RogueTutorial tutorial : RogueTutorial.values()) {
            String id = RogueTutorial.KEY_PREFIX + tutorial.name();
            assertTrue(enKeys.contains(id + "_title"), id);
            assertTrue(enKeys.contains(id + "_1"), id);
        }
        for (String key : enKeys) {
            for (String value : List.of(en.get(key), pt.get(key))) {
                // MessageFormat drops a single ASCII apostrophe and everything after it
                assertFalse(value.contains("'"), key);
                assertFalse(value.contains("{"), key);
                // the mode's tutorials talk about Rogue Planeswalker, not Commander or Planechase
                assertFalse(value.contains("Commander,") || value.contains("Planar Die") || value.contains("Gold"), key);
            }
        }
    }

    @Test
    public void tutorialTextComesFromTheLanguageFiles() {
        List<String> chunks = RogueTutorial.MAP_NAVIGATION.getMessageChunks();
        assertEquals(chunks.size(), 4);
        assertTrue(chunks.get(0).contains("Rogue Planeswalker"), chunks.get(0));
        assertFalse(String.join(" ", chunks).contains("Planechase"));
    }

    @Test
    public void goldIsCalledCoins() throws IOException {
        Map<String, String> en = props("en-US.properties");
        Map<String, String> pt = props("pt-BR.properties");
        assertEquals(en.get("lblRogueGoldTotal"), "Coins: {0}");
        assertEquals(pt.get("lblRogueGoldTotal"), "Moedas: {0}");
        for (Map.Entry<String, String> e : pt.entrySet()) {
            if (e.getKey().startsWith("lblRogueGold") || e.getKey().equals("lblRogueMaxGold")) {
                assertFalse(e.getValue().toLowerCase(Locale.ROOT).contains("ouro"), e.getKey());
            }
        }
    }
}
