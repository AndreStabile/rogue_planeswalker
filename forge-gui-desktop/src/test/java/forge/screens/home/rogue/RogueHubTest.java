package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.flow.RogueStart;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.*;

/**
 * The standalone version's home screen (20/12/2026), after André's reference screens: tabs on
 * top, a large banner, three shortcut banners, progress medallions and a Play button.
 */
public class RogueHubTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueHubPanel paintedPanel(RogueHubPanel.State state) {
        RogueHubPanel panel = new RogueHubPanel();
        panel.setState(state);
        panel.setSize(1400, 820);
        BufferedImage img = new BufferedImage(1400, 820, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        panel.paint(g);
        g.dispose();
        return panel;
    }

    private static RogueHubPanel.State newPlayerState() {
        return RogueHub.state(null, RogueMetaProgress.getInstance(), RogueStart.roster(false));
    }

    @Test
    public void everyPartLeadsToItsScreen() {
        assertEquals(RogueHub.destination(RogueHubPanel.Target.PLAY, false), "HOME_ROGUESTART");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.PLAY, true), "HOME_ROGUEMAP",
                "with a run in progress, Play continues it");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.HERO, true), "HOME_ROGUEMAP");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.NEW_RUN, true), "HOME_ROGUESTART");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.CODEX, false), "HOME_ROGUESTATS");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.AETHER, false), "HOME_ROGUEAETHER");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.HISTORY, false), "HOME_ROGUEHISTORY");
        assertEquals(RogueHub.destination(RogueHubPanel.Target.SETTINGS, false), "HOME_PREFERENCES");
        assertNull(RogueHub.destination(RogueHubPanel.Target.HOME, false), "Home is this screen");
    }

    @Test
    public void summaryLinesBecomeSentences() {
        assertEquals(RogueHub.oneParagraph("Relíquia: +1/+0\nComeça com 20 de Vigor\n"),
                "Relíquia: +1/+0. Começa com 20 de Vigor.");
        assertEquals(RogueHub.oneParagraph("Pronto."), "Pronto.");
    }

    @Test
    public void destinationsAreRealScreens() throws Exception {
        String docs = new String(Files.readAllBytes(new File("src/main/java/forge/gui/framework/EDocID.java").toPath()),
                StandardCharsets.UTF_8);
        for (RogueHubPanel.Target t : RogueHubPanel.Target.values()) {
            for (boolean running : new boolean[] {false, true}) {
                String name = RogueHub.destination(t, running);
                if (name != null) {
                    assertTrue(docs.contains("    " + name + " ("), name + " is not an EDocID");
                }
            }
        }
    }

    @Test
    public void newPlayerSeesThePlaneswalkersAndNoRun() {
        RogueHubPanel.State state = newPlayerState();
        assertNull(state.runCard);
        assertEquals(state.roster.size(), 5, "Ajani, Jace, Liliana, Chandra and Garruk");
        assertEquals(state.walkers, 53, "all 52 planeswalkers and \"make my own path\"");
        for (String[] entry : state.roster) {
            assertFalse(entry[1].isEmpty());
            assertFalse(entry[2].contains("\n"), "the banner's text is one paragraph");
            assertTrue(entry[2].endsWith("."), entry[2]);
        }
    }

    @Test
    public void runInProgressIsShownOnTheBanner() {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
                .filter(d -> d.isStandard() && d.getCommanderCardName().startsWith("Ajani"))
                .findFirst().orElseThrow(AssertionError::new);
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateRandomPath(run);
        RogueHubPanel.State state = RogueHub.state(run, RogueMetaProgress.getInstance(), RogueStart.roster(false));
        assertTrue(state.runCard.startsWith("Ajani"), state.runCard);
        assertTrue(state.runLine.contains("20/20"), "Vigor in the line: " + state.runLine);

        RogueHubPanel panel = paintedPanel(state);
        assertEquals(panel.heroCard(), state.runCard, "the banner shows the run's planeswalker");
    }

    @Test
    public void clicksDoWhatTheScreenShows() {
        RogueHubPanel.State state = newPlayerState();
        state.tabsUnlocked = false;
        RogueHubPanel panel = paintedPanel(state);
        List<String> opened = new ArrayList<>();
        panel.setActions((target, card) -> opened.add(target + ":" + card));

        Rectangle play = panel.boundsOf(RogueHubPanel.Target.PLAY);
        assertNotNull(play);
        assertTrue(play.x > 1000 && play.y > 700, "the call sits bottom right: " + play);
        assertEquals(panel.targetAt(play.x + play.width / 2, play.y + play.height / 2), RogueHubPanel.Target.PLAY);
        assertNull(panel.heroCard(), "with no run the banner is the New run call, not one planeswalker");

        panel.click(RogueHubPanel.Target.CODEX);
        assertTrue(opened.isEmpty(), "Codex is locked until the first run ends");

        panel.click(RogueHubPanel.Target.HERO);
        panel.click(RogueHubPanel.Target.PLAY);
        assertEquals(opened, List.of("HERO:null", "PLAY:null"), "both open the character choice for a new run");

        state.tabsUnlocked = true;
        panel.click(RogueHubPanel.Target.CODEX);
        assertEquals(opened.get(2), "CODEX:null");
    }

    @Test
    public void browserVersionOpensFromTheTopBar() throws Exception {
        RogueHubPanel.State state = newPlayerState();
        assertNull(paintedPanel(state).boundsOf(RogueHubPanel.Target.BROWSER), "no button without the browser version");
        state.browser = true;
        RogueHubPanel panel = paintedPanel(state);
        List<String> opened = new ArrayList<>();
        panel.setActions((target, card) -> opened.add(target.name()));
        Rectangle button = panel.boundsOf(RogueHubPanel.Target.BROWSER);
        assertTrue(button.x > panel.boundsOf(RogueHubPanel.Target.HISTORY).getMaxX(), "clear of the tabs: " + button);
        panel.click(panel.targetAt(button.x + button.width / 2, button.y + button.height / 2));
        assertEquals(opened, List.of("BROWSER"));

        List<String> command = BrowserVersion.command(new File(System.getProperty("java.home")));
        assertTrue(new File(command.get(0)).isFile() || new File(command.get(0) + ".exe").isFile(), command.get(0));
        assertTrue(command.contains("-Drogue.planeswalker=true"), "only the Rogue Planeswalker in the page's menu");
        assertEquals(command.subList(command.size() - 2, command.size()), List.of("-jar", "forge-web.jar"));
        String workflow = new String(Files.readAllBytes(new File("../.github/workflows/pacote-windows.yml").toPath()),
                StandardCharsets.UTF_8);
        assertTrue(workflow.contains("$D/jogo/" + BrowserVersion.JAR), "the package puts it next to forge.jar");
    }

    @Test
    public void everyTextHasPortugueseAndEnglish() throws Exception {
        String code = new String(Files.readAllBytes(new File("src/main/java/forge/screens/home/rogue/RogueHubPanel.java")
                .toPath()), StandardCharsets.UTF_8)
                + new String(Files.readAllBytes(new File("src/main/java/forge/screens/home/rogue/VSubmenuRogueHub.java")
                .toPath()), StandardCharsets.UTF_8)
                + new String(Files.readAllBytes(new File("src/main/java/forge/screens/home/rogue/BrowserVersion.java")
                .toPath()), StandardCharsets.UTF_8);
        String pt = new String(Files.readAllBytes(new File("../forge-gui/res/languages/pt-BR.properties").toPath()),
                StandardCharsets.UTF_8);
        String en = new String(Files.readAllBytes(new File("../forge-gui/res/languages/en-US.properties").toPath()),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"(lblRogue[A-Za-z]+)\"").matcher(code);
        int keys = 0;
        while (m.find()) {
            keys++;
            assertTrue(pt.contains("\n" + m.group(1) + "="), "pt-BR: " + m.group(1));
            assertTrue(en.contains("\n" + m.group(1) + "="), "en-US: " + m.group(1));
        }
        assertTrue(keys >= 15, "keys found: " + keys);
    }
}
