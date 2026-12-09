package forge.gamemodes.rogue.effect;

import forge.item.PaperCard;
import java.util.ArrayList;
import java.util.List;

/**
 * Mutable context for onCardReward triggers.
 * Effects accumulate into this object; the caller reads the final state.
 */
public class CardRewardContext {
    public int maxPicks;
    public int nonMythicCardCountAdjustment;
    public int additionalNonMythicCards;
    public int nonMythicCardReplacementCount;
    public String title;
    public List<PaperCard> rewardCards = new ArrayList<>();
    public List<PaperCard> nonMythicCardReplacementCandidates = new ArrayList<>();
    /** Custom rewards only: draws new options when the player pays to reroll; null means no reroll. */
    public java.util.function.Supplier<List<PaperCard>> rerollOptions;
    /** Price of each reroll of a custom reward, in gold. */
    public int rerollCost;
    /** Label of the custom reroll button, with the price already in it. */
    public String rerollLabel;

    public CardRewardContext(int basePicks) {
        this.maxPicks = basePicks;
    }
}
