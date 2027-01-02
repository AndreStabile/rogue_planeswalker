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
            + "atdm|1|Ugin, Eye of the Storms|Joshua Raphael|https://cards.scryfall.io/display/front/a.webp\n"
            + "atdm|2|Descendant of Storms|Lie Setiawan|https://cards.scryfall.io/display/front/b.webp\n"
            + "broken line\n"
            + "adsk|10★|Plains|Someone|https://cards.scryfall.io/display/front/c.webp|270\n"
            + "adsk|11|Odd Turn|Someone|https://cards.scryfall.io/display/front/d.webp|45\n";

    @Test
    public void theListIsRead() throws Exception {
        List<RogueArtCards.Entry> list = RogueArtCards.parse(new StringReader(SAMPLE));
        assertEquals(list.size(), 3, "comments, broken lines and odd turns are skipped");
        assertEquals(list.get(0).turn, 0, "no turn given: the art already stands");
        assertEquals(list.get(2).turn, 270);
        assertEquals(list.get(0).name, "Ugin, Eye of the Storms");
        assertEquals(list.get(0).artist, "Joshua Raphael");
        assertEquals(list.get(2).fileName(), "adsk-10_-hd.img", "file names stay safe on Windows");
    }

    @Test
    public void theShippedListHasManyArtCardsFromMagicSets() throws Exception {
        File file = new File("../forge-gui/res/rogue/ui/brand/" + RogueArtCards.LIST);
        List<RogueArtCards.Entry> list;
        try (StringReader in = new StringReader(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))) {
            list = RogueArtCards.parse(in);
        }
        assertTrue(list.size() >= 350, "Art Cards: " + list.size());
        Set<String> files = new HashSet<>();
        Set<String> sets = new HashSet<>();
        for (RogueArtCards.Entry e : list) {
            assertTrue(e.url.startsWith("https://cards.scryfall.io/display/front/"), e.toString());
            assertTrue(e.set.startsWith("a"), "an Art Series set: " + e);
            assertFalse(e.name.isEmpty() || e.artist.isEmpty(), "name and artist for the credit: " + e);
            assertTrue(files.add(e.fileName()), "one cache file per card: " + e);
            sets.add(e.set);
        }
        assertTrue(sets.size() >= 10, "sets: " + sets);
        for (RogueArtCards.Entry e : list) {
            assertTrue(e.turn == 90 || e.turn == 270, "only lying art, which fills the banner (André, 20/12): " + e);
        }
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
    public void everyPlaneswalkerHasAnArtCardOnTheCharacterChoice() throws Exception {
        File file = new File("../forge-gui/res/rogue/ui/brand/" + RogueArtCards.CHARACTERS);
        java.util.Map<String, RogueArtCards.CharacterArt> arts;
        try (StringReader in = new StringReader(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8))) {
            arts = RogueArtCards.parseCharacters(in);
        }
        int checked = 0;
        for (forge.gamemodes.rogue.RogueDeck deck : forge.gamemodes.rogue.RogueConfig.loadRogueDecks()) {
            if (!deck.isStandard()) {
                continue;
            }
            String card = deck.getStartDeck().getCommanders().get(0).getName();
            RogueArtCards.CharacterArt art = arts.get(card);
            assertNotNull(art, "an Art Card for " + card);
            // The first five show an Art Series card, the 47 to be freed a card's illustration without its frame
            boolean first = deck.getUnlockOrder() == 0;
            assertEquals(art.entry.set.startsWith("a"), first, "an Art Series card: " + art.entry);
            assertTrue(art.entry.url.startsWith("https://cards.scryfall.io/" + (first ? "display" : "art") + "/front/"), art.entry.toString());
            checked++;
        }
        assertEquals(checked, 52, "a planeswalker lost its deck");
        RogueArtCards.CharacterArt own = arts.get(forge.gamemodes.rogue.RogueOwnPath.PATH_CARD);
        assertNotNull(own, "art for the own path");
        assertEquals(own.entry.name, "Fblthp, Knows the Way", "the own path is Fblthp");
    }

    @Test
    public void aLyingArtIsCutToACardAroundItsFocus() {
        // a lying art card: once stood up it is 936 wide and 672 tall, red on the left third
        BufferedImage card = new BufferedImage(672, 936, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = card.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 624, 672, 312); // the bottom of the card becomes the left once turned clockwise
        g.dispose();
        BufferedImage up = RogueArtCards.upright(card, 270);
        assertEquals(up.getRGB(10, 300) & 0xFFFFFF, 0xFF0000, "red on the left after turning");
        BufferedImage cut = RogueArtCards.portrait(card, 270, 0.0);
        assertEquals(cut.getHeight(), 672);
        assertEquals(cut.getWidth(), Math.round(672 * 2.5f / 3.5f), "a card's shape");
        assertEquals(cut.getRGB(10, 300) & 0xFFFFFF, 0xFF0000, "focus 0 keeps the left edge");
        assertEquals(cut.getRGB(0, 0) >>> 24, 0, "round corners, like the other Art Cards");
        BufferedImage right = RogueArtCards.portrait(card, 270, 1.0);
        assertNotEquals(right.getRGB(right.getWidth() - 10, 300) & 0xFFFFFF, 0xFF0000, "focus 1 keeps the right edge");
        assertSame(RogueArtCards.portrait(card, 0, 0.5), card, "an upright Art Card stays whole");
    }

    @Test
    public void theSharperPngIsAskedForEveryScryfallDisplayWebp() {
        assertEquals(RogueArtCards.hiRes("https://cards.scryfall.io/display/front/c/f/cf51.webp?1783914999"),
                "https://cards.scryfall.io/png/front/c/f/cf51.png");
        assertNull(RogueArtCards.hiRes("https://example.com/display/front/a.webp"), "only Scryfall's addresses");
        assertNull(RogueArtCards.hiRes("https://cards.scryfall.io/png/front/a.png"), "already a PNG");
    }

    @Test
    public void aPalettePngIsTold() throws Exception {
        File dir = Files.createTempDirectory("rogue-png").toFile();
        File full = new File(dir, "full.png");
        File palette = new File(dir, "palette.png");
        javax.imageio.ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "png", full);
        javax.imageio.ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_BYTE_INDEXED), "png", palette);
        assertFalse(RogueArtCards.isPalettePng(full));
        assertTrue(RogueArtCards.isPalettePng(palette), "a 64-colour PNG bands, so the JPG is fetched instead");
        File jpg = new File(dir, "a.jpg");
        javax.imageio.ImageIO.write(new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB), "jpg", jpg);
        assertFalse(RogueArtCards.isPalettePng(jpg));
    }

    @Test
    public void theBannerArtIsScaledToTheExactScreenPixels() {
        BufferedImage art = new BufferedImage(862, 618, BufferedImage.TYPE_INT_RGB);
        BufferedImage big = RogueHubPanel.cover(art, 1650, 900);
        assertEquals(big.getWidth(), 1650);
        assertEquals(big.getHeight(), 900);
        BufferedImage small = RogueHubPanel.cover(art, 400, 220);
        assertEquals(small.getWidth(), 400);
        assertEquals(small.getHeight(), 220);
    }

    /** The screen of a freed planeswalker shows its own Art Card, for the names on the roster (André, 28/12/2026). */
    @Test
    public void freedPlaneswalkersHaveTheirArtCards() {
        Set<String> roster = new HashSet<>();
        RogueStart.roster(false).forEach(deck -> roster.add(deck.getCommanderCardName()));
        assertEquals(RogueArtCards.freed().size(), 30);
        RogueArtCards.freed().forEach((card, art) -> {
            assertTrue(roster.contains(card), "on the roster: " + card);
            assertTrue(art.entry.set.startsWith("a"), "an Art Series set: " + art.entry);
            assertEquals(art.entry.turn, 0, "it stands: " + card);
            assertTrue(RogueArtCards.characters().containsKey(card), "the choice has its own art: " + card);
        });
    }
}
