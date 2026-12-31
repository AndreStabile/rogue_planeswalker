package forge.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import forge.gamemodes.rogue.RogueIO;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gui.GuiBase;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

/** Tests Rogue Planeswalker driven from a browser: the page opens, a run starts with a map, a step of the map is chosen,
 *  the run is abandoned through its question, and the Aether is raised between runs. The battles are left to the match tests. */
public class RogueWebTest extends WebHubTest {
    /** The run asks its questions through the installed GUI, as Limited does. */
    @Override
    WebGuiBase gui() {
        return (WebGuiBase) GuiBase.getInterface();
    }

    /** Connects the host and opens the mode's page, with no run saved from an earlier test. */
    private TestBrowser host() throws InterruptedException {
        final File[] saved = RogueIO.getRogueFiles();
        if (saved != null) {
            for (final File file : saved) {
                Assert.assertTrue(!file.exists() || file.delete(), "an earlier run could not be removed: " + file);
            }
        }
        final TestBrowser host = connect("host");
        sessions.onMessage(host, TestBrowser.action("claimHost"));
        Assert.assertNotNull(host.awaitMatching("hello", h -> h.get("host").getAsBoolean()));
        sessions.onMessage(host, message("setName", "name", "Host"));
        sessions.onMessage(host, TestBrowser.action("rogueOpen"));
        host.awaitMatching("hello", h -> "rogue".equals(h.get("screen").getAsString()), "the mode's page never opened");
        return host;
    }

    private static boolean hasRun(final JsonObject state) {
        return state.has("run") && !state.get("run").isJsonNull();
    }

    // Fails if the page does not offer the five planeswalkers, or a started run has no map to choose from
    @Test(timeOut = 180_000)
    public void aRunStartsWithAMap() throws Exception {
        final TestBrowser host = host();
        final JsonObject home = host.awaitMatching("rogue", s -> !s.get("busy").getAsBoolean() && !hasRun(s), "the mode's home never came");
        // the five planeswalkers, then "make my own path" (26/12/2026)
        Assert.assertEquals(home.getAsJsonArray("characters").size(), 6, "a new player does not start with five planeswalkers and the own path");
        Assert.assertTrue(home.getAsJsonArray("characters").get(5).getAsJsonObject().get("ownPath").getAsBoolean(),
                "the sixth choice is not the own path");
        Assert.assertTrue(home.has("meta"), "the page has no Aether, Codex or history");
        // Every planeswalker with more than one card has a place on the choice (André, 27/12/2026): 52, and a new player has 47 to free (28/12/2026)
        final Set<String> places = new HashSet<>();
        for (int i = 0; i < 5; i++) {
            places.add(home.getAsJsonArray("characters").get(i).getAsJsonObject().getAsJsonObject("fighter").get("who").getAsString());
        }
        Assert.assertEquals(home.getAsJsonArray("locked").size(), 47, "a planeswalker still to be freed lost its place");
        for (final JsonElement e : home.getAsJsonArray("locked")) {
            Assert.assertTrue(places.add(e.getAsJsonObject().get("who").getAsString()), "two places for one planeswalker: " + e);
            Assert.assertFalse(e.getAsJsonObject().get("unlock").getAsString().isEmpty(), "nothing says how to free it: " + e);
            Assert.assertTrue(e.getAsJsonObject().get("art").getAsString().startsWith("https://"), "no picture: " + e);
        }

        // A locked planeswalker has no number of its own, so no message can start a run with one
        sessions.onMessage(host, message("rogueStart", "character", 6));

        host.got.clear();
        sessions.onMessage(host, message("rogueStart", "character", 4));
        final JsonObject started = host.awaitMatching("rogue", s -> hasRun(s) && !s.get("busy").getAsBoolean(), "the run never started");
        final JsonObject run = started.getAsJsonObject("run");
        Assert.assertTrue(run.getAsJsonArray("nodes").size() >= 9, "the map has fewer stops than the 9 battles");
        final JsonArray selectable = run.getAsJsonArray("selectable");
        Assert.assertFalse(selectable.isEmpty(), "nothing on the map can be chosen");
        // The tower (André, 26/12/2026) shows only the kind of each battle: no opponent's name, art or colors on the map,
        // no preview line, and the button names the kind of battle
        Assert.assertTrue(run.get("floors").getAsInt() > 0, "the map is not the tower");
        for (final JsonElement e : run.getAsJsonArray("nodes")) {
            final JsonObject node = e.getAsJsonObject();
            if (Set.of("battle", "elite", "boss").contains(node.get("kind").getAsString())) {
                Assert.assertEquals(node.get("name").getAsString(), "", "a battle on the tower names its opponent");
                Assert.assertTrue(node.get("cardKey") == null || node.get("cardKey").isJsonNull(), "a battle on the tower shows art");
                Assert.assertTrue(node.getAsJsonArray("colors").isEmpty(), "a battle on the tower shows colors");
            }
        }
        Assert.assertTrue(!run.has("opponent") || run.get("opponent").isJsonNull(), "the tower previews the opponent");
        Assert.assertTrue(run.get("enter").getAsString().contains(":"), "the button names the opponent: " + run.get("enter"));

        // The game opens on its menu with a run in progress too (André, 28/12/2026), and a new run can be chosen from there
        Assert.assertFalse(run.get("id").getAsString().isEmpty(), "the page cannot tell this run from the next one");
        Assert.assertEquals(started.getAsJsonArray("locked").size(), 47, "the choice has no locked places while a run is in progress");

        // Choosing another battle of the first row makes it the current stop
        final int other = selectable.get(selectable.size() - 1).getAsInt();
        host.got.clear();
        sessions.onMessage(host, message("rogueSelect", "node", other));
        host.awaitMatching("rogue", s -> hasRun(s) && s.getAsJsonObject("run").get("current").getAsInt() == other,
                "the chosen stop did not become the current one");

        // Abandoning ends the run, after the page asked the player, and the home comes back
        host.got.clear();
        sessions.onMessage(host, TestBrowser.action("rogueAbandon"));
        host.awaitMatching("rogue", s -> !hasRun(s) && !s.get("busy").getAsBoolean(), "the abandoned run did not end");
    }

    // Fails if the own path does not list themes for the colors picked, or its run does not start with a 30-card deck of the theme
    @Test(timeOut = 180_000)
    public void theOwnPathStartsARunWithAThemeDeck() throws Exception {
        final TestBrowser host = host();
        host.awaitMatching("rogue", s -> !s.get("busy").getAsBoolean() && !hasRun(s), "the mode's home never came");
        sessions.onMessage(host, message("rogueThemes", "colors", "GXG"));
        final JsonObject themes = host.awaitMatching("rogueThemes", m -> "G".equals(m.get("colors").getAsString()),
                "no themes came for green");
        boolean elf = false;
        final java.util.Set<String> kinds = new java.util.HashSet<>();
        for (final JsonElement e : themes.getAsJsonArray("themes")) {
            final JsonObject theme = e.getAsJsonObject();
            kinds.add(theme.get("kind").getAsString());
            Assert.assertEquals(theme.get("deckColors").getAsString(), "G", theme.get("id").getAsString());
            elf |= "Elf".equals(theme.get("id").getAsString());
        }
        Assert.assertTrue(elf, "green has no Elf theme");
        Assert.assertEquals(kinds, Set.of("tribe", "mechanic", "style"));

        host.got.clear();
        sessions.onMessage(host, message("rogueStartPath", "theme", "Elf", "colors", "G"));
        final JsonObject started = host.awaitMatching("rogue", s -> hasRun(s) && !s.get("busy").getAsBoolean(), "the run never started");
        Assert.assertEquals(started.getAsJsonObject("run").get("deckSize").getAsInt(), 30, "the theme deck is not 30 cards");
        Assert.assertFalse(started.getAsJsonObject("run").getAsJsonArray("relics").isEmpty(), "the run has no random relic");
        host.got.clear();
        sessions.onMessage(host, TestBrowser.action("rogueAbandon"));
        host.awaitMatching("rogue", s -> !hasRun(s) && !s.get("busy").getAsBoolean(), "the abandoned run did not end");
    }

    // Fails if a rank of an Aetherwork is not bought and turned on from the browser, or costs no Echoes
    @Test(timeOut = 180_000)
    public void theAetherIsRaisedBetweenRuns() throws Exception {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        // The progress stays on disk between test runs, and each one raises a rank
        progress.reset();
        // An abandoned run does not count as finished, so the Aether is opened as the desktop dev menu opens it
        progress.applyDevUnlocks(false, true, false, false, false, false);
        progress.addEchoes(50);
        final TestBrowser host = host();
        final JsonObject home = host.awaitMatching("rogue", s -> !hasRun(s) && s.getAsJsonObject("meta").get("open").getAsBoolean(),
                "the Aether did not open once a run counts as finished");
        final JsonObject meta = home.getAsJsonObject("meta");
        Assert.assertThrows(AssertionError.class, () -> work(home, "fatebender")); // it needs a higher Aether level
        JsonObject cheapest = null;
        for (final JsonElement e : meta.getAsJsonArray("works")) {
            final JsonObject work = e.getAsJsonObject();
            if (work.get("nextCost").getAsInt() >= 0
                    && (cheapest == null || work.get("nextCost").getAsInt() < cheapest.get("nextCost").getAsInt())) {
                cheapest = work;
            }
        }
        Assert.assertNotNull(cheapest, "no Aetherwork can be raised");
        final String id = cheapest.get("id").getAsString();
        final int rank = cheapest.get("rank").getAsInt();
        final int echoes = meta.get("echoes").getAsInt();
        final int cost = cheapest.get("nextCost").getAsInt();

        host.got.clear();
        sessions.onMessage(host, message("rogueAetherwork", "id", id, "toggle", false));
        final JsonObject raised = host.awaitMatching("rogue", s -> rankOf(s, id) == rank + 1, "the Aetherwork was not raised");
        Assert.assertEquals(raised.getAsJsonObject("meta").get("echoes").getAsInt(), echoes - cost, "the rank cost the wrong Echoes");

        final boolean wasOn = isOn(raised, id);
        host.got.clear();
        sessions.onMessage(host, message("rogueAetherwork", "id", id, "toggle", true));
        host.awaitMatching("rogue", s -> isOn(s, id) != wasOn, "the Aetherwork was not turned on or off");
    }

    // Fails if a summary line's icon cannot be served to the page, or the route serves sprites that are not icons
    @Test
    public void theSummaryIconsAreServed() {
        for (final String icon : new String[] {"ICO_QUEST_BIG_SWORD", "ICO_QUEST_LIFE", "ICO_QUEST_COIN", "ICO_QUEST_CHARM",
                "ICO_QUEST_GOLD", "ICO_QUEST_MAP", "ICO_QUEST_BIG_SHIELD", "ICO_DECKLIST", "ICO_QUEST_NOTES", "IMG_SPECIAL_TROPHY"}) {
            final byte[] png = forge.web.images.SkinSprites.iconPng(icon);
            Assert.assertNotNull(png, "no picture for " + icon);
            Assert.assertEquals(png[1], (byte) 'P', icon + " is not a PNG");
        }
        Assert.assertNull(forge.web.images.SkinSprites.iconPng("IMG_ABILITY_COMMANDER"), "the icon route served a non-icon");
        Assert.assertNull(forge.web.images.SkinSprites.iconPng("NOT_A_PROP"));
    }

    // Fails if a relic's card is not drawn around its Art Card's art, or a card that is no relic is taken for one
    @Test
    public void aRelicIsDrawnAroundItsArt() throws Exception {
        final forge.gamemodes.rogue.effect.ChestEffect aegis = forge.gamemodes.rogue.effect.ChestEffect.STD_RELIC_SERRAS_AEGIS;
        final String key = forge.gamemodes.rogue.RogueStandard.relicCard(aegis).getImageKey(false);
        Assert.assertEquals(forge.web.images.RelicCards.relicId(key), aegis.getId(), key);
        Assert.assertNull(forge.web.images.RelicCards.relicId("c:Plains|FDN|1"));

        final java.awt.image.BufferedImage red = new java.awt.image.BufferedImage(626, 457, java.awt.image.BufferedImage.TYPE_INT_RGB);
        final java.awt.Graphics2D g = red.createGraphics();
        g.setColor(java.awt.Color.RED);
        g.fillRect(0, 0, 626, 457);
        g.dispose();
        final java.awt.image.BufferedImage drawn = forge.web.images.RelicCards.draw(aegis.getId(), red);
        Assert.assertEquals(drawn.getWidth(), 488);
        Assert.assertEquals(drawn.getHeight(), 680);
        final java.awt.Color middle = new java.awt.Color(drawn.getRGB(244, 235));
        Assert.assertTrue(middle.getRed() > 200 && middle.getGreen() < 60, "the art box does not show the art: " + middle);
        final java.awt.Color text = new java.awt.Color(drawn.getRGB(60, 600));
        Assert.assertTrue(text.getRed() < 100, "the art covers the rules text: " + text);

        // once the art is saved, the card the browser asks for is drawn and kept
        final File art = forge.gamemodes.rogue.RogueRelicArt.file(aegis.getId());
        final boolean existed = art.isFile();
        Assert.assertTrue(art.getParentFile().isDirectory() || art.getParentFile().mkdirs());
        if (!existed) {
            Assert.assertTrue(javax.imageio.ImageIO.write(red, "jpg", art));
        }
        try {
            final File card = forge.web.images.RelicCards.card(aegis.getId());
            Assert.assertNotNull(card, "the relic's card was not drawn");
            Assert.assertEquals(javax.imageio.ImageIO.read(card).getWidth(), 488);
        } finally {
            if (!existed) {
                Assert.assertTrue(art.delete());
            }
        }
    }

    // Fails if a booster for sale is not given its set's booster picture, with the file's extension the download needs
    @Test
    public void aBoosterForSaleShowsItsPicture() {
        Assert.assertEquals(WebGuiBase.boosterPicture("b:OTJ"), "b:OTJ.png");
        // the set says one picture and the list has several, and the other way round
        Assert.assertEquals(WebGuiBase.boosterPicture("b:TMT"), "b:TMT_1.png");
        Assert.assertEquals(WebGuiBase.boosterPicture("b:LCI_1"), "b:LCI.png");
    }

    private static JsonObject work(final JsonObject state, final String id) {
        for (final JsonElement e : state.getAsJsonObject("meta").getAsJsonArray("works")) {
            if (id.equals(e.getAsJsonObject().get("id").getAsString())) {
                return e.getAsJsonObject();
            }
        }
        throw new AssertionError("no Aetherwork " + id);
    }

    private static int rankOf(final JsonObject state, final String id) {
        return work(state, id).get("rank").getAsInt();
    }

    private static boolean isOn(final JsonObject state, final String id) {
        return work(state, id).get("active").getAsBoolean();
    }
}
