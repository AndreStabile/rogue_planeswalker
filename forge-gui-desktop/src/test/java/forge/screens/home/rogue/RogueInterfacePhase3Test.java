package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RoguePlaneboundType;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.localinstance.properties.ForgeConstants;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

import static org.testng.Assert.*;

/**
 * Phase 3 of the new look (14/12/2026): the match screen's own layout, the run's progress in the
 * match tab, the relics beside the battlefield and the mode's own background.
 */
public class RogueInterfacePhase3Test extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private record Cell(double x, double y, double w, double h, String sel, List<String> docs) { }

    private static List<Cell> cells(String path) throws Exception {
        List<Cell> cells = new ArrayList<>();
        NodeList list = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(path))
            .getElementsByTagName("cell");
        for (int i = 0; i < list.getLength(); i++) {
            Element e = (Element) list.item(i);
            List<String> docs = new ArrayList<>();
            NodeList d = e.getElementsByTagName("doc");
            for (int j = 0; j < d.getLength(); j++) {
                docs.add(d.item(j).getTextContent().trim());
            }
            cells.add(new Cell(Double.parseDouble(e.getAttribute("x")), Double.parseDouble(e.getAttribute("y")),
                Double.parseDouble(e.getAttribute("w")), Double.parseDouble(e.getAttribute("h")),
                e.getAttribute("sel"), docs));
        }
        return cells;
    }

    private static TreeSet<String> docs(List<Cell> cells) {
        TreeSet<String> all = new TreeSet<>();
        cells.forEach(c -> all.addAll(c.docs()));
        return all;
    }

    @Test
    public void layoutKeepsEveryPanelAndWidensTheBattlefield() throws Exception {
        List<Cell> rogue = cells(ForgeConstants.ROGUE_MATCH_LAYOUT_FILE.defaultLoc);
        List<Cell> standard = cells(ForgeConstants.MATCH_LAYOUT_FILE.defaultLoc);
        // nothing of the normal match screen goes missing
        assertEquals(docs(rogue), docs(standard));

        // the cells fill the window without gaps or overlaps
        double area = 0;
        for (Cell c : rogue) {
            assertTrue(c.x() >= 0 && c.y() >= 0 && c.x() + c.w() <= 1.0001 && c.y() + c.h() <= 1.0001, c.toString());
            area += c.w() * c.h();
            for (Cell o : rogue) {
                if (o == c) continue;
                double ix = Math.min(c.x() + c.w(), o.x() + o.w()) - Math.max(c.x(), o.x());
                double iy = Math.min(c.y() + c.h(), o.y() + o.h()) - Math.max(c.y(), o.y());
                assertFalse(ix > 1e-6 && iy > 1e-6, c + " overlaps " + o);
            }
        }
        assertEquals(area, 1.0, 1e-6);

        Cell field = rogue.stream().filter(c -> c.docs().contains("FIELD_0")).findFirst().orElseThrow();
        Cell oldField = standard.stream().filter(c -> c.docs().contains("FIELD_0")).findFirst().orElseThrow();
        assertTrue(field.w() > oldField.w(), "battlefield " + field.w() + " vs " + oldField.w());

        // the relics go into the cell that holds the dependencies report, which sits alone
        Cell relics = rogue.stream().filter(c -> c.docs().contains("REPORT_DEPENDENCIES")).findFirst().orElseThrow();
        assertEquals(relics.docs(), List.of("REPORT_DEPENDENCIES"));
    }

    /** Forge's layout reader carries a cell's "sel" over to the cells after it, so only the last one may set it. */
    @Test
    public void onlyTheLastCellChoosesItsTab() throws Exception {
        List<Cell> rogue = cells(ForgeConstants.ROGUE_MATCH_LAYOUT_FILE.defaultLoc);
        for (int i = 0; i < rogue.size() - 1; i++) {
            assertTrue(rogue.get(i).sel().isEmpty(), rogue.get(i).toString());
        }
        Cell last = rogue.get(rogue.size() - 1);
        assertEquals(last.sel(), "CARD_PICTURE");
        assertTrue(last.docs().contains("CARD_PICTURE"));
    }

    @Test
    public void matchTabShowsActBattleAndOpponentType() {
        assertEquals(RogueStandard.matchCaption(null, "A vs B (0-0)"), "A vs B (0-0)");

        MyRandom.getRandom().setSeed(3);
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT).contains("ajani"))
            .findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateRandomPath(run);
        RoguePath path = run.getPath();
        NodePlanebound boss = null;
        for (int row = path.getMaxRow(); row >= 0 && boss == null; row--) {
            for (RoguePathNode node : path.getNodesInRow(row)) {
                if (node instanceof NodePlanebound p && p.getPlaneboundType() == RoguePlaneboundType.BOSS) {
                    boss = p;
                }
            }
        }
        assertNotNull(boss);
        run.setCurrentNodeIndex(path.getNodes().indexOf(boss));

        String caption = RogueStandard.matchCaption(run, "Ajani vs Boss (0-0)");
        assertTrue(caption.startsWith(RogueStandard.progressText(run)), caption);
        assertTrue(caption.contains(RogueStandard.message("lblRogueStdTypeBoss")), caption);
        assertTrue(caption.endsWith(" | Ajani vs Boss (0-0)"), caption);
        // the tower (26/12/2026): the last boss stands on the 12th floor of act 3
        assertTrue(caption.contains("12"), caption);
    }

    @Test
    public void backgroundIsTheModesOwnWidescreenImage() throws Exception {
        File file = new File(RogueMatchLook.BACKGROUND_FILE);
        assertTrue(file.isFile(), file.getPath());
        BufferedImage img = ImageIO.read(file);
        assertTrue(img.getWidth() >= 1600, img.getWidth() + "");
        assertEquals(img.getWidth() / (double) img.getHeight(), 16 / 9.0, 0.01);
        Image loaded = RogueMatchLook.background();
        assertNotNull(loaded);
        assertSame(RogueMatchLook.background(), loaded);
    }

    @Test
    public void relicTabsAreNamedInBothLanguages() throws Exception {
        for (String lang : List.of("en-US.properties", "pt-BR.properties")) {
            Map<String, String> map = new HashMap<>();
            for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, lang).toPath(), StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (!line.startsWith("#") && eq > 0) map.put(line.substring(0, eq), line.substring(eq + 1));
            }
            for (String key : List.of("lblRogueStdYourRelics", "lblRogueStdFoeRelics")) {
                String value = map.get(key);
                assertNotNull(value, lang + " " + key);
                assertFalse(value.contains("'"), lang + " " + key);
            }
        }
        assertFalse(RogueMatchLook.relicsTabName(true).startsWith("lblRogue"));
        assertNotEquals(RogueMatchLook.relicsTabName(true), RogueMatchLook.relicsTabName(false));
    }
}
