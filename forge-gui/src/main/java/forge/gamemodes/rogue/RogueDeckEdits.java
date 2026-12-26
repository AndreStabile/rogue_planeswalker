package forge.gamemodes.rogue;

import forge.item.PaperCard;
import forge.util.Localizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Removal credits, the run's collection and undo for editing a run's deck. The client moves the cards in the deck
 *  itself, through the callbacks; the collection is kept here. */
public final class RogueDeckEdits {

    public record Edit(boolean removal, List<Map.Entry<PaperCard, Integer>> cards, int cost) { }

    private final RogueRun run;
    private final Deque<Edit> edits = new ArrayDeque<>();

    public RogueDeckEdits(RogueRun run) {
        this.run = run;
    }

    /** Cards the client put into the deck. In a run with a collection they come out of it (see canAdd). */
    public void added(Iterable<Map.Entry<PaperCard, Integer>> cards) {
        List<Map.Entry<PaperCard, Integer>> list = copy(cards);
        for (Map.Entry<PaperCard, Integer> entry : list) {
            RogueCollection.taken(run, entry.getKey(), entry.getValue());
        }
        edits.push(new Edit(false, list, 0));
        RogueIO.saveRun(run);
    }

    /** Whether the cards may go into the deck: basic lands always; other cards only from the run's collection. */
    public boolean canAdd(Iterable<Map.Entry<PaperCard, Integer>> cards) {
        for (Map.Entry<PaperCard, Integer> entry : cards) {
            if (!RogueCollection.canAdd(run, entry.getKey(), entry.getValue())) {
                return false;
            }
        }
        return true;
    }

    /** Null when the cards were removed; otherwise why not, and nothing changed. With a collection, the cards are
     *  kept there and removing costs nothing. */
    public String remove(Iterable<Map.Entry<PaperCard, Integer>> cards, Runnable moveCards) {
        boolean free = RogueCollection.active(run);
        int cost = free ? 0 : RogueRun.removalCost(cards);
        if (cost > run.getRemovalCredits()) {
            return Localizer.getInstance().getMessage("lblRogueRemovalLimitHint");
        }
        List<Map.Entry<PaperCard, Integer>> list = copy(cards);
        moveCards.run();
        for (Map.Entry<PaperCard, Integer> entry : list) {
            RogueCollection.kept(run, entry.getKey(), entry.getValue());
        }
        run.setRemovalCredits(run.getRemovalCredits() - cost);
        edits.push(new Edit(true, list, cost));
        RogueIO.saveRun(run);
        return null;
    }

    public boolean canUndo() {
        return !edits.isEmpty();
    }

    /** The client puts the cards back: adds them after a removal, takes them out after an addition. */
    public void undo(Consumer<Edit> moveCards) {
        if (edits.isEmpty()) {
            return;
        }
        Edit edit = edits.pop();
        moveCards.accept(edit);
        for (Map.Entry<PaperCard, Integer> entry : edit.cards()) {
            if (edit.removal()) {
                RogueCollection.taken(run, entry.getKey(), entry.getValue());
            } else {
                RogueCollection.kept(run, entry.getKey(), entry.getValue());
            }
        }
        run.setRemovalCredits(run.getRemovalCredits() + edit.cost());
        RogueIO.saveRun(run);
    }

    public void clear() {
        edits.clear();
    }

    private static List<Map.Entry<PaperCard, Integer>> copy(Iterable<Map.Entry<PaperCard, Integer>> cards) {
        List<Map.Entry<PaperCard, Integer>> list = new ArrayList<>();
        for (Map.Entry<PaperCard, Integer> entry : cards) {
            list.add(entry);
        }
        return list;
    }
}
