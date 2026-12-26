package forge.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import forge.gamemodes.rogue.RogueIO;
import forge.gui.GuiBase;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.io.File;

/** The run's deck edited from the browser between battles (André, 24/12/2026): basic lands go in and out freely, and
 *  since 26/12/2026 other cards too, kept in the run's collection when they leave; the last change can be undone. */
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

    // Fails if a basic land cannot be added and undone, or a card taken out is not kept in the collection and cannot go back in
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

        // Taking out another card is free and keeps it in the run's collection (26/12/2026), and it goes back in
        Assert.assertTrue(deck.get("free").getAsBoolean(), "the mode's deck edits are not free");
        Assert.assertEquals(deck.getAsJsonArray("collection").size(), 0, "a new run starts with a collection");
        final String spell = first(deck, "cards", false).get("key").getAsString();
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", -1));
        final JsonObject out = host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size - 1,
                "the card was not taken out");
        final JsonArray kept = deck(out).getAsJsonArray("collection");
        Assert.assertEquals(kept.size(), 1, "the card taken out was not kept");
        Assert.assertEquals(kept.get(0).getAsJsonObject().get("key").getAsString(), spell);
        Assert.assertEquals(deck(out).get("credits").getAsInt(), 0);
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", 1));
        final JsonObject after = host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size,
                "the card did not go back in");
        Assert.assertEquals(deck(after).getAsJsonArray("collection").size(), 0, "the card stayed in the collection");
        // a card the collection does not hold cannot go in
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", 1));
        sessions.onMessage(host, TestBrowser.action("rogueDeckUndo"));
        final JsonObject undone = host.awaitMatching("rogue", s -> hasRun(s) && deck(s).getAsJsonArray("collection").size() == 1,
                "undoing the return did not keep the card again");
        Assert.assertEquals(deck(undone).get("size").getAsInt(), size - 1, "a card went in that the collection did not hold");
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", 1));
        host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size, "the card did not go back in");

        // "Complete" puts basic lands in up to the battle's minimum, and is undone (26/12/2026, as NeoForge's editor)
        final int minimum = deck.get("minimum").getAsInt();
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", -1));
        host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size - 1, "the card was not taken out");
        if (size - 1 < minimum) {
            host.got.clear();
            sessions.onMessage(host, TestBrowser.action("rogueDeckComplete"));
            final JsonObject full = host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == minimum,
                    "Complete did not bring the deck to the minimum");
            Assert.assertTrue(deck(full).get("curve").getAsJsonArray().size() == 8, "the mana curve has not 8 columns");
            host.got.clear();
            sessions.onMessage(host, TestBrowser.action("rogueDeckUndo"));
            host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size - 1, "Complete was not undone");
        }
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckEdit", "card", spell, "amount", 1));
        host.awaitMatching("rogue", s -> hasRun(s) && deck(s).get("size").getAsInt() == size, "the card did not go back in");
        Assert.assertFalse(first(deck, "cards", false).getAsJsonArray("pips").isEmpty(), "a spell came without its mana symbols");

        // The counts on top, the cards dearest first under their headers, and another art for a card
        theDeckShowsItsCountsAndCardsChangeArt(host, deck);

        // The run is abandoned, so the tests after this one start between runs
        host.got.clear();
        sessions.onMessage(host, TestBrowser.action("rogueAbandon"));
        host.awaitMatching("rogue", s -> !hasRun(s) && !s.get("busy").getAsBoolean(), "the run was not abandoned");
    }

    // Fails if the deck view has no counts or headers, the cards are not dearest first, or a card cannot change its art
    // (called by the test above with its run, since one browser hosts the mode at a time)
    private void theDeckShowsItsCountsAndCardsChangeArt(final TestBrowser host, final JsonObject deck) throws InterruptedException {
        int inMain = 0;
        for (final JsonElement e : deck.getAsJsonArray("cards")) {
            inMain += e.getAsJsonObject().get("count").getAsInt();
        }
        // the signature card is not in the main deck, so the line counts one less than the size
        Assert.assertTrue(deck.get("stats").getAsString().startsWith(inMain + " "), deck.get("stats").getAsString());
        Assert.assertFalse(deck.get("typeLine").getAsString().isEmpty());
        int last = Integer.MAX_VALUE;
        JsonObject changeable = null;
        for (final JsonElement e : deck.getAsJsonArray("cards")) {
            final JsonObject card = e.getAsJsonObject();
            Assert.assertFalse(card.get("costGroup").getAsString().isEmpty());
            Assert.assertFalse(card.get("typeGroup").getAsString().isEmpty());
            if (!card.get("basic").getAsBoolean()) {
                Assert.assertTrue(card.get("cmc").getAsInt() <= last, "the cards are not dearest first");
                last = card.get("cmc").getAsInt();
                if (changeable == null && card.get("printings").getAsInt() > 1) {
                    changeable = card;
                }
            }
        }
        Assert.assertNotNull(changeable, "no card of the starting deck has another art");
        final String key = changeable.get("key").getAsString();
        final int copies = changeable.get("count").getAsInt();
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckPrintings", "card", key));
        final JsonObject printings = host.awaitMatching("roguePrintings", p -> key.equals(p.get("card").getAsString()), "no arts came");
        String other = null;
        for (final JsonElement e : printings.getAsJsonArray("printings")) {
            if (!key.equals(e.getAsJsonObject().get("key").getAsString())) {
                other = e.getAsJsonObject().get("key").getAsString();
                break;
            }
        }
        Assert.assertNotNull(other);
        final String to = other;
        host.got.clear();
        sessions.onMessage(host, message("rogueDeckArt", "card", key, "to", to));
        final JsonObject changed = host.awaitMatching("rogue", s -> {
            if (!hasRun(s)) {
                return false;
            }
            for (final JsonElement e : deck(s).getAsJsonArray("cards")) {
                if (to.equals(e.getAsJsonObject().get("key").getAsString())) {
                    return true;
                }
            }
            return false;
        }, "the card did not take the new art");
        Assert.assertEquals(deck(changed).get("size").getAsInt(), deck.get("size").getAsInt(), "changing art changed the deck size");
        for (final JsonElement e : deck(changed).getAsJsonArray("cards")) {
            if (to.equals(e.getAsJsonObject().get("key").getAsString())) {
                Assert.assertEquals(e.getAsJsonObject().get("count").getAsInt(), copies, "not every copy took the new art");
            }
            Assert.assertNotEquals(e.getAsJsonObject().get("key").getAsString(), key, "a copy kept the old art");
        }
    }
}
