package forge.screens.home.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.flow.RogueStart;
import org.testng.annotations.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.testng.Assert.*;

/**
 * The "New run" banner shows an Art Card (Art Series) drawn at random each time the game opens
 * (André, 20/12/2026: "busque um set de imagens Art Card e varie a cada abertura").
 */
public class RogueArtCardsTest extends AITest {

    private static final String SAMPLE = "# comment\n"
            + "atdm|1|Ugin, Eye of the Storms|Joshua Raphael|https://cards.scryfall.io/large/front/a.jpg\n"
            + "atdm|2|Descendant of Storms|Lie Setiawan|https://cards.scryfall.io/large/front/b.jpg\n"
            + "broken line\n"
            + "adsk|10★|Plains|Someone|https://cards.scryfall.io/large/front/c.jpg|270\n"
            + "adsk|11|Odd Turn|Someone|https://cards.scryfall.io/large/front/d.jpg|45\n";

    @Test
    public void theListIsRead() throws Exception {
        List<RogueArtCards.Entry> list = RogueArtCards.parse(new StringReader(SAMPLE));
        assertEquals(list.size(), 3, "comments, broken lines and odd turns are skipped");
        assertEquals(list.get(0).turn, 0, "no turn given: the art already stands");
        assertEquals(list.get(2).turn, 270);
        assertEquals(list.get(0).name, "Ugin, Eye of the Storms");
        assertEquals(list.get(0).artist, "Joshua Raphael");
        assertEquals(list.get(2).fileName(), "adsk-10_.jpg", "file names stay safe on Windows");
    }

    @Test
    public void theShippedListHasManyArtCardsFromMagicSets() throws Exception {
        File file = new File("../forge-gui/res/rogue/ui/brand/" + RogueArtCards.LIST);
        List<RogueArtCards.Entry> list;
        try (StringReader in = new StringReader(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))) {
            list = RogueArtCards.parse(in);
        }
        assertTrue(list.size() >= 500, "Art Cards: " + list.size());
        Set<String> files = new HashSet<>();
        Set<String> sets = new HashSet<>();
        for (RogueArtCards.Entry e : list) {
            assertTrue(e.url.startsWith("https://cards.scryfall.io/large/front/"), e.toString());
            assertTrue(e.set.startsWith("a"), "an Art Series set: " + e);
            assertFalse(e.name.isEmpty() || e.artist.isEmpty(), "name and artist for the credit: " + e);
            assertTrue(files.add(e.fileName()), "one cache file per card: " + e);
            sets.add(e.set);
        }
        assertTrue(sets.size() >= 10, "sets: " + sets);
        long sideways = list.stream().filter(e -> e.turn != 0).count();
        assertTrue(sideways > list.size() / 3, "most Art Cards print the art sideways: " + sideways);
        assertFalse(sets.contains("aspm") || sets.contains("atla"), "no Universes Beyond on the banner");
    }

    @Test
    public void eachOpeningDrawsAnotherCard() throws Exception {
        List<RogueArtCards.Entry> list = RogueArtCards.parse(new StringReader(SAMPLE));
        Set<String> shown = new HashSet<>();
        Random rnd = new Random(7);
        for (int i = 0; i < 30; i++) {
            shown.add(RogueArtCards.choose(list, rnd, e -> true).show.name);
        }
        assertEquals(shown.size(), 3, "every card comes up across openings");
    }

    @Test
    public void aCachedCardShowsAtOnceAndANewOneIsFetched() throws Exception {
        List<RogueArtCards.Entry> list = RogueArtCards.parse(new StringReader(SAMPLE));
        for (int seed = 0; seed < 20; seed++) {
            // only Ugin is cached
            RogueArtCards.Choice c = RogueArtCards.choose(list, new Random(seed), e -> e.number.equals("1"));
            assertNotNull(c.show, "something cached shows at once");
            assertEquals(c.show.number, "1");
            if (c.fetch != null) {
                assertNotEquals(c.fetch.number, "1", "only a card not yet cached is fetched");
            }
        }
        RogueArtCards.Choice first = RogueArtCards.choose(list, new Random(1), e -> false);
        assertNull(first.show, "first opening: nothing cached yet");
        assertNotNull(first.fetch, "so the drawn card is fetched and shows when it arrives");
        RogueArtCards.Choice none = RogueArtCards.choose(List.of(), new Random(1), e -> true);
        assertNull(none.show);
        assertNull(none.fetch);
    }

    @Test
    public void aFewMoreAreFetchedEachOpening() throws Exception {
        List<RogueArtCards.Entry> list = RogueArtCards.parse(new StringReader(SAMPLE));
        RogueArtCards.Entry drawn = list.get(1);
        List<RogueArtCards.Entry> more = RogueArtCards.more(list, new Random(3), e -> e.number.equals("1"), drawn, 4);
        assertEquals(more.size(), 1, "only Plains is left: Ugin is cached and Descendant is already drawn");
        assertEquals(more.get(0).name, "Plains");
    }

    @Test
    public void sidewaysArtIsStoodUp() {
        // a portrait card with a red mark at its top left corner
        BufferedImage card = new BufferedImage(60, 80, BufferedImage.TYPE_INT_RGB);
        card.setRGB(0, 0, 0xFF0000);
        BufferedImage ccw = RogueArtCards.upright(card, 90);
        assertEquals(ccw.getWidth(), 80);
        assertEquals(ccw.getHeight(), 60);
        assertEquals(ccw.getRGB(0, 59) & 0xFFFFFF, 0xFF0000, "turned counter-clockwise: top left goes bottom left");
        BufferedImage cw = RogueArtCards.upright(card, 270);
        assertEquals(cw.getRGB(79, 0) & 0xFFFFFF, 0xFF0000, "turned clockwise: top left goes top right");
        assertSame(RogueArtCards.upright(card, 0), card);
    }

    @Test
    public void aLandscapeArtFillsTheWholeBanner() {
        RogueHubPanel panel = new RogueHubPanel();
        panel.setState(RogueHub.state(null, RogueMetaProgress.getInstance(), RogueStart.roster(false)));
        panel.setSize(1400, 820);
        BufferedImage art = new BufferedImage(936, 672, BufferedImage.TYPE_INT_RGB);
        Graphics2D ag = art.createGraphics();
        ag.setColor(new Color(250, 20, 200));
        ag.fillRect(0, 0, 936, 672);
        ag.dispose();
        panel.setArtCard(art, "Pillage the Bog", "Forrest Imel");
        BufferedImage screen = new BufferedImage(1400, 820, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = screen.createGraphics();
        panel.paint(g);
        g.dispose();
        Rectangle hero = panel.boundsOf(RogueHubPanel.Target.HERO);
        for (int x : new int[] {hero.x + 30, hero.x + hero.width / 2, hero.x + hero.width - 30}) {
            Color c = new Color(screen.getRGB(x, hero.y + 40));
            assertTrue(c.getRed() > 230 && c.getGreen() < 40 && c.getBlue() > 180, "the art reaches x=" + x + ": " + c);
        }
    }

    @Test
    public void theArtCardStandsWholeOnTheRightOfTheBanner() {
        Rectangle banner = new Rectangle(20, 90, 900, 560);
        Rectangle slot = RogueHubPanel.artCardSlot(banner, 672, 936);
        assertTrue(banner.contains(slot), "inside the banner: " + slot);
        assertTrue(slot.x > banner.x + banner.width / 2, "on the right half: " + slot);
        assertEquals(slot.width / (double) slot.height, 672 / 936.0, 0.01, "not stretched");

        Rectangle wide = RogueHubPanel.artCardSlot(new Rectangle(0, 0, 400, 900), 672, 936);
        assertTrue(wide.width <= 180, "never more than 45% of a narrow banner: " + wide);
    }

    @Test
    public void theBannerShowsTheArtCardAndStaysClickable() {
        RogueHubPanel panel = new RogueHubPanel();
        panel.setState(RogueHub.state(null, RogueMetaProgress.getInstance(), RogueStart.roster(false)));
        panel.setSize(1400, 820);
        BufferedImage card = new BufferedImage(672, 936, BufferedImage.TYPE_INT_RGB);
        Graphics2D cg = card.createGraphics();
        cg.setColor(new Color(250, 20, 200)); // a colour nothing else on the screen uses
        cg.fillRect(0, 0, 672, 936);
        cg.dispose();
        panel.setArtCard(card, "Ugin, Eye of the Storms", "Joshua Raphael");
        assertTrue(panel.hasArtCard());

        BufferedImage screen = new BufferedImage(1400, 820, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = screen.createGraphics();
        panel.paint(g);
        g.dispose();
        Rectangle hero = panel.boundsOf(RogueHubPanel.Target.HERO);
        Rectangle slot = RogueHubPanel.artCardSlot(hero, 672, 936);
        Color mid = new Color(screen.getRGB(slot.x + slot.width / 2, slot.y + slot.height - 20));
        assertTrue(mid.getRed() > 230 && mid.getGreen() < 40 && mid.getBlue() > 180,
                "the card is drawn whole, over the caption too: " + mid);
        assertEquals(panel.targetAt(slot.x + 10, slot.y + 10), RogueHubPanel.Target.HERO,
                "clicking the card is clicking the banner");
    }
}
