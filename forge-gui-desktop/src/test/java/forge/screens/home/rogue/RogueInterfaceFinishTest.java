package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.localinstance.properties.ForgeConstants;
import forge.toolbox.FSkin;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.testng.Assert.*;

/**
 * The interface's finishing round (14/12/2026): the new-run warning names the run that would be
 * lost, the victory messages speak of Vigor, and the fork's own background texture.
 */
public class RogueInterfaceFinishTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static Map<String, String> props(String file) throws Exception {
        Map<String, String> map = new HashMap<>();
        for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, file).toPath(), StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (!line.startsWith("#") && eq > 0) map.put(line.substring(0, eq), line.substring(eq + 1));
        }
        return map;
    }

    @Test
    public void runSummaryNamesTheCharacterWhereTheRunIsAndItsVigor() {
        assertEquals(RogueStandard.runSummary(null), "");
        MyRandom.getRandom().setSeed(5);
        RogueStandard.setActive(true);
        RogueDeck jace = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT).contains("theorist"))
            .findFirst().orElseThrow();
        RogueRun run = new RogueRun(jace);
        RoguePathGenerator.generateRandomPath(run);
        String summary = RogueStandard.runSummary(run);
        assertTrue(summary.contains(RogueStandard.progressText(run)), summary);
        assertTrue(summary.contains("Vigor " + run.getCurrentLife() + "/" + run.getMaxLife()), summary);
        assertTrue(summary.toLowerCase(Locale.ROOT).contains("theorist"), summary);
        assertFalse(summary.startsWith("Rogue"), summary);
    }

    @Test
    public void newRunWarningAndVigorMessagesExistInBothLanguages() throws Exception {
        for (String lang : List.of("en-US.properties", "pt-BR.properties")) {
            Map<String, String> map = props(lang);
            assertTrue(map.get("lblRogueStdAbandonForNewRun").contains("{0}"), lang);
            assertTrue(map.get("lblRogueStdRunSummary").contains("Vigor {2}/{3}"), lang);
            assertEquals(map.get("lblRogueStdVigorGained"), "Vigor +{0}", lang);
            assertEquals(map.get("lblRogueStdVigorGainedBy"), "{0}: Vigor +{1}", lang);
            for (String key : List.of("lblRogueStdAbandonForNewRun", "lblRogueStdRunSummary")) {
                assertFalse(map.get(key).contains("'"), lang + " " + key);
            }
        }
    }

    @Test
    public void hiddenOpponentsGetTheModesOwnPicture() {
        BufferedImage art = RogueMatchLook.hiddenOpponentArt();
        assertNotNull(art);
        // same shape as a map node (250x180)
        assertEquals(art.getWidth() / (double) art.getHeight(), 250 / 180.0, 0.01);
        assertSame(RogueMatchLook.hiddenOpponentArt(), art);
        // the question mark in the middle is light on the dark picture
        int middle = art.getRGB(art.getWidth() / 2, art.getHeight() / 2);
        int corner = art.getRGB(5, 5);
        int lightMiddle = 0;
        for (int dy = -40; dy <= 40; dy += 4) {
            for (int dx = -30; dx <= 30; dx += 4) {
                int rgb = art.getRGB(art.getWidth() / 2 + dx, art.getHeight() / 2 + dy);
                if (((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255) > 450) lightMiddle++;
            }
        }
        assertTrue(lightMiddle > 5, "light pixels " + lightMiddle + " " + Integer.toHexString(middle));
        assertTrue((((corner >> 16) & 255) + ((corner >> 8) & 255) + (corner & 255)) < 200);
    }

    @Test
    public void backgroundTextureIsTheForksOwnTile() throws Exception {
        File file = new File(FSkin.ROGUE_TEXTURE_FILE);
        assertTrue(file.isFile(), file.getPath());
        BufferedImage tile = ImageIO.read(file);
        assertEquals(tile.getWidth(), tile.getHeight());
        assertTrue(tile.getWidth() >= 256);
        // a dark tile, so text on top of it stays readable
        long sum = 0;
        for (int y = 0; y < tile.getHeight(); y += 8) {
            for (int x = 0; x < tile.getWidth(); x += 8) {
                int rgb = tile.getRGB(x, y);
                sum += ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
            }
        }
        double mean = sum / 3.0 / ((tile.getWidth() / 8) * (tile.getHeight() / 8));
        assertTrue(mean < 60, "mean brightness " + mean);
    }
}
