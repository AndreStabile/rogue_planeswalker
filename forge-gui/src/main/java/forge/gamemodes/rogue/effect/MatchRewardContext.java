package forge.gamemodes.rogue.effect;

/**
 * Mutable context for onBeforeRewards triggers.
 * Effects can modify the overall reward package after a match win.
 */
public class MatchRewardContext {
    public boolean skipRewards;
    public int goldRewardAdjustment;
    /** Rogue Standard: extra coins in the GDD scale, converted to gold with the table (see RogueStandard). */
    public int standardCoins;
    public int nonMythicCardCountAdjustment;
}
