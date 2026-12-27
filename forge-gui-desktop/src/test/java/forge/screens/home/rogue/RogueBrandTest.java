package forge.screens.home.rogue;

import forge.ai.AITest;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.testng.Assert.*;

/**
 * The standalone Rogue Planeswalker (20/12/2026): a launcher that opens straight into the mode,
 * hides Forge's other modes and the mode's other run types, and has its own look.
 */
public class RogueBrandTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueBrand.setDirectForTesting(null);
        System.clearProperty(RogueBrand.PROPERTY);
    }

    @Test
    public void switchFollowsTheLauncherProperty() {
        System.clearProperty(RogueBrand.PROPERTY);
        assertFalse(RogueBrand.isDirect(), "plain Forge must keep its own look");
        System.setProperty(RogueBrand.PROPERTY, "true");
        assertTrue(RogueBrand.isDirect());
        RogueBrand.setDirectForTesting(false);
        assertFalse(RogueBrand.isDirect());
    }

    @Test
    public void brandImagesLoad() {
        BufferedImage emblem = RogueBrand.image(RogueBrand.EMBLEM);
        assertNotNull(emblem, "emblem.png");
        assertEquals(emblem.getWidth(), emblem.getHeight());
        assertTrue(emblem.getColorModel().hasAlpha(), "the emblem sits on the sidebar: needs transparency");

        BufferedImage wordmark = RogueBrand.image(RogueBrand.WORDMARK);
        assertNotNull(wordmark, "wordmark.png");
        assertTrue(wordmark.getWidth() <= 200, "the name must fit the 200px sidebar: " + wordmark.getWidth());

        BufferedImage splash = RogueBrand.image(RogueBrand.SPLASH);
        assertNotNull(splash, "splash.png");
        assertEquals(splash.getWidth(), 450, "Forge's splash window is 450x450");
        assertEquals(splash.getHeight(), 450);

        BufferedImage background = RogueBrand.image(RogueBrand.BACKGROUND);
        assertNotNull(background, "bg_home.jpg");
        assertTrue(background.getWidth() >= 1600);

        assertNull(RogueBrand.image("nao-existe.png"), "a missing file falls back, it does not throw");
    }

    @Test
    public void backgroundCoversAnySizeWithoutFailing() {
        BufferedImage canvas = new BufferedImage(300, 700, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = canvas.createGraphics();
        RogueBrand.paintBackground(g, 300, 700);
        RogueBrand.paintBackground(g, 0, 0);
        g.dispose();
        // the corners are painted (not left black from the empty canvas everywhere)
        int painted = 0;
        for (int y = 0; y < 700; y += 50) {
            for (int x = 0; x < 300; x += 50) {
                if ((canvas.getRGB(x, y) & 0xFFFFFF) != 0) {
                    painted++;
                }
            }
        }
        assertTrue(painted > 20, "background painted: " + painted);
    }

    @Test
    public void windowsPackageOpensTheStandaloneVersion() throws Exception {
        String pom = new String(Files.readAllBytes(new File("pom.xml").toPath()), StandardCharsets.UTF_8);
        int exec = pom.indexOf("<id>l4j-rogue</id>");
        assertTrue(exec > 0, "the launch4j execution for Rogue Planeswalker.exe");
        String rogueExe = pom.substring(exec, pom.indexOf("</execution>", exec));
        assertTrue(rogueExe.contains("-Drogue.planeswalker=true"), "the exe turns the standalone version on");
        assertTrue(rogueExe.contains("<jar>jogo/forge-web.jar</jar>"), "the jar sits in the package's jogo folder");
        assertTrue(rogueExe.contains("<preCp>forge-web.jar</preCp>"), "the exe enters the jogo folder before reading the classpath");
        assertTrue(rogueExe.contains("<mainClass>forge.web.WebMain</mainClass>"), "the exe opens the browser version");
        assertTrue(rogueExe.contains("<chdir>jogo</chdir>"), "Forge looks for res/ next to the jar");
        assertTrue(rogueExe.contains("<path>jre</path>"), "uses the Java bundled in the package");
        assertTrue(rogueExe.contains("rogue-planeswalker.ico"), "its own icon");
        assertTrue(new File("src/main/config/rogue-planeswalker.ico").isFile());

        String completo = new String(Files.readAllBytes(new File("../windows/Forge completo.bat").toPath()),
                StandardCharsets.UTF_8);
        assertFalse(completo.contains("rogue.planeswalker"), "Forge completo.bat keeps every mode");

        String workflow = new String(Files.readAllBytes(new File("../.github/workflows/pacote-windows.yml").toPath()),
                StandardCharsets.UTF_8);
        assertTrue(workflow.contains("-Drogue.exe.skip=false"), "the package build makes the exe");
        assertTrue(workflow.contains("Rogue Planeswalker.exe"), "and copies it into the package");
        assertFalse(workflow.contains("Jogar.bat") || workflow.contains("Jogar no navegador.bat"),
                "one executable only: the browser version opens from inside the game");
    }
}
