package forge.gamemodes.rogue;

import forge.StaticData;
import forge.card.ColorSet;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.item.PaperCard;
import forge.util.MyRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.apache.commons.lang3.StringUtils;

/**
 * Represents a Rogue Deck configuration: a Commander with a starting deck
 * and reward pool for progressive deck building during runs.
 */
public class RogueDeck {

    private String name;                    // Display name (e.g., "Aegar, the Freezing Flame")
    private String commanderCardName;       // Commander card name
    private Deck startDeck;                 // 40-45 card starting deck (includes commander)
    private CardPool rewardPool;            // ~100 card pool for rewards during run
    private CardPool discardedRewardPool;   // Shown reward cards that can return on reshuffle
    private boolean standardRewards;        // The reward pool is every Standard card of the deck's colors, gathered on first use
    private String description;             // Flavor text for UI
    private String themeDescription;        // Theme/archetype (e.g., "Instants/Sorceries matter")
    private String contributor;
    private int avatarIndex;                // Avatar image index
    private int sleeveIndex;                // Sleeve image index
    private String landEdition;             // Land edition code for basic lands in Deck Editor (optional)
    private boolean includeColorlessBasics; // Adds Wastes support for decks that need explicit {C} sources
    private boolean experimental;
    private boolean standard;               // Rogue Standard variant (format=standard in .meta)
    private String startingRelic;           // Rogue Standard: chest effect id granted at run start
    private RogueUnlockCondition rogueUnlockCondition;  // Unlock condition
    private transient RogueChallenge challenge;         // Rogue Standard: what opens the duel that frees it

    // Constructors
    public RogueDeck() {
        this.rewardPool = new CardPool();
        this.discardedRewardPool = new CardPool();
    }

    public RogueDeck copy() {
        RogueDeck copy = new RogueDeck();
        copy.name = name;
        copy.commanderCardName = commanderCardName;
        copy.startDeck = startDeck == null ? null : new Deck(startDeck);
        copy.rewardPool.addAll(rewardPool);
        copy.standardRewards = standardRewards;
        copy.discardedRewardPool.addAll(discardedRewardPool);
        copy.description = description;
        copy.themeDescription = themeDescription;
        copy.contributor = contributor;
        copy.avatarIndex = avatarIndex;
        copy.sleeveIndex = sleeveIndex;
        copy.landEdition = landEdition;
        copy.includeColorlessBasics = includeColorlessBasics;
        copy.experimental = experimental;
        copy.standard = standard;
        copy.startingRelic = startingRelic;
        copy.rogueUnlockCondition = rogueUnlockCondition;
        copy.challenge = challenge;
        return copy;
    }

    /**
     * Draw random cards from the reward pool for post-match rewards.
     * @param count Number of cards to draw
     * @param filter Optional predicate to filter cards (null for unfiltered)
     * @return List of random cards (may be less than count if pool is small)
     */
    public List<PaperCard> drawRewardOptions(int count, Predicate<PaperCard> filter) {
        ensureCardPools();
        if (count <= 0) return new ArrayList<>();

        // Use filtered pool if filter provided, otherwise use full pool
        CardPool poolToUse = (filter != null) ? rewardPool.getFilteredPool(filter) : rewardPool;
        if (poolToUse.countAll() < count && !discardedRewardPool.isEmpty()) {
            rewardPool.addAll(discardedRewardPool);
            discardedRewardPool.clear();
            poolToUse = (filter != null) ? rewardPool.getFilteredPool(filter) : rewardPool;
        }

        List<PaperCard> allCards = poolToUse.toFlatList();
        // the pool is read from a deck file by name, and a hidden card is still found by name
        allCards.removeIf(StaticData.instance()::isHidden);
        if (allCards.isEmpty()) {
            return new ArrayList<>();
        }
        if (allCards.size() <= count) {
            return new ArrayList<>(allCards);
        }

        // Shuffle and take first 'count' cards
        List<PaperCard> result = new ArrayList<>(allCards);
        Collections.shuffle(result, MyRandom.getRandom());
        return new ArrayList<>(result.subList(0, Math.min(count, result.size())));
    }

    /**
     * Move shown cards out of the active reward pool so they only return after a reshuffle.
     * @param cards Cards that were shown to the player
     */
    public void discardRewardOptions(Iterable<PaperCard> cards) {
        ensureCardPools();
        for (PaperCard card : cards) {
            if (rewardPool.remove(card)) {
                discardedRewardPool.add(card);
            }
        }
    }

    /**
     * Remove cards from the reward pool / discard pool
     * (used when cards are selected as rewards or given in other ways).
     * @param cards Cards to remove
     */
    public void removeFromCardPools(Iterable<PaperCard> cards) {
        ensureCardPools();
        for (PaperCard card : cards) {
            rewardPool.remove(card);
            discardedRewardPool.remove(card);
        }
    }

    private void ensureCardPools() {
        if (rewardPool == null) {
            rewardPool = new CardPool();
        }
        if (discardedRewardPool == null) {
            discardedRewardPool = new CardPool();
        }
        if (standardRewards) {
            standardRewards = false;
            ColorSet colors = getColors();
            for (PaperCard card : RogueStandard.singlesPool()) {
                if (card.getRules().getColorIdentity().hasNoColorsExcept(colors)
                        && !card.getRules().getAiHints().getRemAIDecks() && !card.getName().equals(commanderCardName)) {
                    rewardPool.add(card);
                }
            }
        }
    }

    /**
     * Offer every Standard card of the deck's colors as a reward, instead of a list of its own. The pool is gathered
     * when a run first asks for it: most decks are only read to be shown on the character choice.
     */
    void useStandardRewards() {
        standardRewards = true;
    }

    /** Its place in the order the Rogue Planeswalker characters are freed: 0 for those free from the start. */
    public int getUnlockOrder() {
        return rogueUnlockCondition == null ? 0 : rogueUnlockCondition.getDuelOrder();
    }

    /** The feat that opens the duel for this character while it is locked, or null. */
    public RogueChallenge getChallenge() {
        return challenge;
    }

    void setChallenge(RogueChallenge challenge) {
        this.challenge = challenge;
    }

    /** The colors the starting deck's lands make. A hybrid card, which one color can pay, adds none of its own. */
    public ColorSet getColors() {
        int colors = 0;
        for (Map.Entry<PaperCard, Integer> card : startDeck.getAllCardsInASinglePool()) {
            if (card.getKey().getRules().getType().isLand()) {
                colors |= card.getKey().getRules().getColorIdentity().getColor();
            }
        }
        return ColorSet.fromMask(colors);
    }

    // Getters and Setters
    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCommanderCardName() {
        return commanderCardName;
    }

    public PaperCard getCommanderCard() {
        List<PaperCard> commanders = startDeck.getCommanders();
        return commanders.stream()
            .filter(card -> card.getName().equals(commanderCardName))
            .findFirst()
            .orElseGet(() -> commanders.get(0));
    }

    public void setCommanderCardName(String commanderCardName) {
        this.commanderCardName = commanderCardName;
    }

    public Deck getStartDeck() {
        return startDeck;
    }

    public void setStartDeck(Deck startDeck) {
        this.startDeck = startDeck;
    }

    public void setRewardPool(CardPool rewardPool) {
        this.rewardPool = rewardPool;
        if (discardedRewardPool == null) {
            discardedRewardPool = new CardPool();
        }
    }

    public List<PaperCard> getRewardPoolCards() {
        ensureCardPools();
        return new ArrayList<>(rewardPool.toFlatList());
    }

    public String getDescription() {
        return standard ? localizedStandardText("lblRogueStdDesc_", description) : description;
    }

    /** Who the character is and what it lived through, from Magic's story (André, 30/12/2026). Null for a character without one. */
    public String getStory() {
        return storyText("lblRogueStdLore_");
    }

    /** Why this character climbs the tower, as told by someone who watched it. Null for a character without one. */
    public String getMotive() {
        return storyText("lblRogueStdMotive_");
    }

    private String storyText(String prefix) {
        return standard || RogueOwnPath.isPlaceholder(this) ? localizedStandardText(prefix, null) : null;
    }

    /** Rogue Standard characters have their texts in the language files (English and Portuguese). */
    private String localizedStandardText(String prefix, String fallback) {
        String name = getCommanderCardName();
        if (name == null) {
            return fallback;
        }
        String key = prefix + name.replaceAll("[^A-Za-z0-9]", "");
        String text = RogueStandard.message(key);
        return text.startsWith(key) ? fallback : text;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getThemeDescription() {
        return standard ? localizedStandardText("lblRogueStdTheme_", themeDescription) : themeDescription;
    }

    public void setThemeDescription(String themeDescription) {
        this.themeDescription = themeDescription;
    }

    public String getContributor() {
        return contributor;
    }

    public void setContributor(String contributor) {
        this.contributor = StringUtils.stripToNull(contributor);
    }

    public int getAvatarIndex() {
        return avatarIndex;
    }

    public void setAvatarIndex(int avatarIndex) {
        this.avatarIndex = avatarIndex;
    }

    public int getSleeveIndex() {
        return sleeveIndex;
    }

    public void setSleeveIndex(int sleeveIndex) {
        this.sleeveIndex = sleeveIndex;
    }

    public String getLandEdition() {
        return landEdition;
    }

    public void setLandEdition(String landEdition) {
        this.landEdition = landEdition;
    }

    public boolean shouldIncludeColorlessBasics() {
        return includeColorlessBasics;
    }

    public void setIncludeColorlessBasics(boolean includeColorlessBasics) {
        this.includeColorlessBasics = includeColorlessBasics;
    }

    public boolean isExperimental() {
        return experimental;
    }

    public void setExperimental(boolean experimental) {
        this.experimental = experimental;
    }

    public RogueUnlockCondition getUnlockCondition() {
        return rogueUnlockCondition;
    }

    public void setUnlockCondition(RogueUnlockCondition rogueUnlockCondition) {
        this.rogueUnlockCondition = rogueUnlockCondition;
    }

    /**
     * Check if this commander is unlocked and available for selection.
     * A commander is unlocked if:
     * - It has no unlock condition (always available)
     * - Its unlock condition evaluates to true
     * @return true if the commander can be selected
     */
    public boolean isUnlocked() {
        return RogueUnlockCondition.isUnlocked(rogueUnlockCondition);
    }

    /**
     * Get the description of the unlock requirement for display.
     * @return Human-readable unlock requirement, or null if always available
     */
    public String getUnlockDescription() {
        if (rogueUnlockCondition == null || (
            rogueUnlockCondition.isDefault() && !rogueUnlockCondition.isAlwaysLocked())) {
            return null;
        }
        return rogueUnlockCondition.getDescription();
    }

    @Override
    public String toString() {
        return name + " (" + commanderCardName + ")";
    }

    public boolean isStandard() {
        return standard;
    }

    public void setStandard(boolean standard) {
        this.standard = standard;
    }

    public String getStartingRelic() {
        return startingRelic;
    }

    public void setStartingRelic(String startingRelic) {
        this.startingRelic = startingRelic;
    }
}
