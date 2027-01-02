package forge.web.match;

import forge.game.card.CardView;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventShuffle;
import forge.game.player.PlayerView;
import forge.game.zone.ZoneType;
import forge.game.zone.ZoneView;
import forge.trackable.TrackableProperty;
import forge.trackable.TrackableTypes;
import forge.trackable.Tracker;
import org.testng.Assert;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

/** What the page may keep showing of an opponent's hand. Each case is something an attentive player would or would not know. */
public class KnownHandTest {
    private Tracker tracker;
    private PlayerView opponent;
    private KnownHand hand;
    private CardView bear;
    private CardView shock;

    @BeforeMethod
    public void deal() {
        tracker = new Tracker();
        opponent = new PlayerView(7, tracker);
        hand = new KnownHand();
        bear = card(51, "Grizzly Bears", ZoneType.Hand);
        shock = card(52, "Shock", ZoneType.Hand);
    }

    private CardView card(final int id, final String name, final ZoneType zone) {
        final CardView card = new CardView(id, tracker, name);
        card.set(TrackableProperty.Owner, opponent);
        card.set(TrackableProperty.Zone, zone);
        tracker.putObj(TrackableTypes.CardViewType, id, card);
        return card;
    }

    private void move(final CardView card, final ZoneType from, final ZoneType to) {
        card.set(TrackableProperty.Zone, to);
        hand.receive(new GameEventCardChangeZone(card, new ZoneView(opponent, from), new ZoneView(opponent, to)), tracker);
    }

    @Test
    public void aCardShownInTheHandStaysKnownAndOthersDoNot() {
        hand.note(bear);
        Assert.assertTrue(hand.knows(bear));
        Assert.assertFalse(hand.knows(shock));
    }

    @Test
    public void playingOrDiscardingACardKeepsTheRestKnown() {
        hand.note(bear);
        hand.note(shock);
        move(shock, ZoneType.Hand, ZoneType.Stack);
        Assert.assertTrue(hand.knows(bear));
        final CardView land = card(53, "Forest", ZoneType.Hand);
        move(land, ZoneType.Hand, ZoneType.Graveyard);
        Assert.assertTrue(hand.knows(bear));
    }

    @Test
    public void aCardPutBackUnseenMakesTheWholeHandUnknown() {
        hand.note(bear);
        move(shock, ZoneType.Hand, ZoneType.Library);
        Assert.assertFalse(hand.knows(bear));
    }

    @Test
    public void aFaceDownCardMakesTheWholeHandUnknown() {
        for (final ZoneType to : new ZoneType[] {ZoneType.Stack, ZoneType.Battlefield, ZoneType.Exile}) {
            deal();
            hand.note(bear);
            shock.set(TrackableProperty.Facedown, true);
            move(shock, ZoneType.Hand, to);
            Assert.assertFalse(hand.knows(bear), "after a face-down card went to " + to);
        }
    }

    @Test
    public void aCardExiledFaceUpKeepsTheRestKnown() {
        hand.note(bear);
        move(shock, ZoneType.Hand, ZoneType.Exile);
        Assert.assertTrue(hand.knows(bear));
    }

    @Test
    public void aCardReturnedFromTheBattlefieldIsKnownAndADrawnOneIsNot() {
        final CardView returned = card(53, "Serra Angel", ZoneType.Battlefield);
        move(returned, ZoneType.Battlefield, ZoneType.Hand);
        Assert.assertTrue(hand.knows(returned));
        final CardView drawn = card(54, "Opt", ZoneType.Library);
        move(drawn, ZoneType.Library, ZoneType.Hand);
        Assert.assertFalse(hand.knows(drawn));
    }

    @Test
    public void aLibraryCardShownAndTakenIsKnownUnlessTheLibraryIsShuffledFirst() {
        final CardView found = card(53, "Serra Angel", ZoneType.Library);
        hand.note(found);
        move(found, ZoneType.Library, ZoneType.Hand);
        Assert.assertTrue(hand.knows(found));
        final CardView lost = card(54, "Opt", ZoneType.Library);
        hand.note(lost);
        hand.receive(new GameEventShuffle(opponent), tracker);
        move(lost, ZoneType.Library, ZoneType.Hand);
        Assert.assertFalse(hand.knows(lost));
    }

    @Test
    public void aKnownCardThatLeavesAndIsDrawnAgainIsUnknown() {
        hand.note(bear);
        move(bear, ZoneType.Hand, ZoneType.Library);
        move(bear, ZoneType.Library, ZoneType.Hand);
        Assert.assertFalse(hand.knows(bear));
    }
}
