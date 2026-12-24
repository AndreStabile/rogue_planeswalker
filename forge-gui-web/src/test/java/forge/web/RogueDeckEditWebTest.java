package forge.web;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import forge.gamemodes.rogue.RogueIO;
import forge.gui.GuiBase;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.File;

/** The run's deck edited from the browser between battles (André, 24/12/2026), with the desktop editor's rules:
 *  basic lands go in and out freely, any other card costs a removal credit, and the last change can be undone. */
public class RogueDeckEditWebTest extends WebHubTest {
    @Override
    WebGuiBase gui() {
        return (WebGuiBase) GuiBase.getInterface();
    }

    private static JsonObject deck(final JsonObject state) {
        return state.getAsJsonObject("run").getAsJsonObject("deck");
    }

    private static boolean hasRun(final JsonObject state) {
        return state.has("run") && !state.get("run").isJsonNull();
    }

    private static JsonObject first(final JsonObject deck, final String list, final boolean basic) {
        for (final JsonElement e : deck.getAsJsonArray(list)) {
            if (e.getAsJsonObject().get("basic").getAsBoolean() == basic) {
                return e.getAsJsonObject();
            }
        }
        throw new AssertionError("no " + (basic ? "basic land" : "card") + " in " + list);
    }

    // Fails if a basic land cannot be added and undone, or a card that is not a basic land can be taken out with no removal credit
    @Test(timeOut = 180_000)
    public void theDeckIsEditedBetweenBattles() throws Exception {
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
        sessions.onMessage(host, message("rogueStart", "character", 0));
        final JsonObject started = host.awaitMatching("rogue", s -> hasRun(s) && !s.get("busy").getAsBoolean(), "no run started");
        final JsonObject deck = deck(started);
        Assert.assertTrue(deck.get("editable").getAsBoolean(), "the deck cannot be edited on the map");
        Assert.assertFalse(deck.get("canUndo").getAsBoolean());
        final int size = deck.get("size").getAsInt();
        final int credits = deck.get("credits").getAsInt();
        Assert.assertEquals(credits, 0, "a new run starts with removal credits");
        Assert.assertTrue(deck.getAsJsonArray("basics").size() > 0, "no basic lands to add");

        // A basic land goes in, and the change is undone
        final String land = deck.getAsJsonArray("basics").get(0).getAsJsonObject().get("key").getAsString();
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", land, "amount", 1));
        final JsonObject added = host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size + 1,
                "the basic land was not added");
        Assert.assertTrue(deck(added).get("canUndo").getAsBoolean(), "the addition cannot be undone");
        host.got.clear();
        sessions.onMessage(host, TestBrowser.action("rogueDeckUndo"));
        host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size, "the addition was not undone");

        // Taking out another card costs a removal credit, and there is none
        final String spell = first(deck, "cards", false).get("key").getAsString();
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", -1));
        final JsonObject refused = host.awaitMatching("rogueAsk", a -> true, "taking out a card with no removal credit said nothing");
        Assert.assertEquals(refused.get("kind").getAsString(), "info");
        host.got.clear();
        final JsonObject answer = message("rogueAnswer", "id", refused.get("id").getAsInt(), "reroll", false, "skip", true);
        answer.add("picks", new com.google.gson.JsonArray());
        sessions.onMessage(host, answer);
        final JsonObject after = host.awaitMatching("rogue", RogueDeckEditWebTest::hasRun, "no state after the refusal");
        Assert.assertEquals(deck(after).get("size").getAsInt(), size, "a card was taken out with no removal credit");
        Assert.assertEquals(deck(after).get("credits").getAsInt(), 0);

        // The run is abandoned, so the tests after this one start between runs
        host.got.clear();
        sessions.onMessage(host, TestBrowser.action("rogueAbandon"));
        host.awaitMatching("rogue", s -> !hasRun(s) && !s.get("busy").getAsBoolean(), "the run was not abandoned");
    }

}
