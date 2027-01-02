package forge.web.match;

import forge.game.card.CardView;
import forge.game.event.GameEvent;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventShuffle;
import forge.game.event.GameEventSpellResolved;
import forge.game.event.GameEventTurnPhase;
import forge.game.player.PlayerView;
import forge.game.zone.ZoneType;
import forge.trackable.TrackableTypes;
import forge.trackable.Tracker;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The cards in an opponent's hand that this player has already seen, for example after a Thoughtseize. The engine lets a player
 * look only while the effect lasts, so this remembers it. The rules are those of NeoForge's KnownHand (GPLv3).
 * It must never show what an attentive player could not know, so it forgets when in doubt:
 * <ul>
 *   <li>A card is known once it is shown in a hand, or goes to a hand from a zone everyone sees.</li>
 *   <li>A card shown in a library is known only if the same effect puts it in the hand, with no shuffle in between.</li>
 *   <li>When a card leaves a hand and nobody saw which one it was, all of that hand is forgotten.</li>
 * </ul>
 */
final class KnownHand {
    /** The id of each known card, with the id of the player whose hand holds it. */
    private final Map<Integer, Integer> known = new ConcurrentHashMap<>();
    /** Cards shown in a library by the effect that is resolving. */
    private final Set<Integer> shownInLibrary = ConcurrentHashMap.newKeySet();

    void clear() {
        known.clear();
        shownInLibrary.clear();
    }

    /** This player has just been shown the card. */
    void note(final CardView card) {
        if (card.getZone() == ZoneType.Hand) {
            remember(card);
        } else if (card.getZone() == ZoneType.Library) {
            shownInLibrary.add(card.getId());
        }
    }

    boolean knows(final CardView card) {
        return card.getZone() == ZoneType.Hand && known.containsKey(card.getId());
    }

    private void remember(final CardView card) {
        final PlayerView owner = card.getOwner();
        if (owner != null) {
            known.put(card.getId(), owner.getId());
        }
    }

    /** Called for each event in order, once the tracker holds the state after the events. */
    void receive(final GameEvent event, final Tracker tracker) {
        if (event instanceof GameEventCardChangeZone move && move.card() != null) {
            moved(move, tracker);
        } else if (event instanceof GameEventShuffle || event instanceof GameEventSpellResolved || event instanceof GameEventTurnPhase) {
            shownInLibrary.clear();
        }
    }

    private void moved(final GameEventCardChangeZone move, final Tracker tracker) {
        final int id = move.card().getId();
        final ZoneType from = move.from() == null ? null : move.from().zoneType();
        final ZoneType to = move.to() == null ? null : move.to().zoneType();
        final boolean shown = shownInLibrary.remove(id);
        if (from == ZoneType.Hand && to != ZoneType.Hand) {
            known.remove(id);
            final CardView now = tracker == null ? null : tracker.getObj(TrackableTypes.CardViewType, id);
            final PlayerView holder = move.from().player();
            if (holder != null && !leftInSight(move.card(), now, to)) {
                known.values().removeIf(owner -> owner == holder.getId());
            }
        }
        if (to == ZoneType.Hand && from != ZoneType.Hand) {
            final boolean seen = from == ZoneType.Library ? shown
                    : from == ZoneType.Battlefield || from == ZoneType.Graveyard || from == ZoneType.Stack || from == ZoneType.Command;
            if (seen && move.to().player() != null) {
                known.put(id, move.to().player().getId());
            } else {
                known.remove(id);
            }
        }
    }

    /** Whether everyone saw which card left the hand. */
    private static boolean leftInSight(final CardView moved, final CardView now, final ZoneType to) {
        if (to == ZoneType.Graveyard || to == ZoneType.Command) {
            return true;
        }
        if (moved.isFaceDown() || now == null || now.isFaceDown()) {
            return false;
        }
        // An effect can turn an exiled card face down after it moves, so exile counts only while the card still lies there face up
        return to == ZoneType.Stack || to == ZoneType.Battlefield || (to == ZoneType.Exile && now.getZone() == ZoneType.Exile);
    }
}
