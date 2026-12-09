package forge.gamemodes.rogue;

import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.GameFormat;
import forge.item.PaperCard;
import forge.model.FModel;

import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * "Rogue Standard": a variant of Rogue Commander played with the current Standard pool
 * (Universes Beyond included), 60-card style rules (4 copies) and a persistent Vigor
 * total in place of persistent life.
 *
 * Rules (from the Rogue MtG GDD):
 *   - Vigor 1..20 is stored in the run's current life; Max Vigor is the run's max life.
 *   - Match starting life = 10 + Vigor / 2.
 *   - After a match, Vigor loss = ceil((starting life - final life) / 3), never negative.
 *   - Deck minimum by battle number n (1-based): 30 + 5 * floor((n - 1) / 2), capped at 40,
 *     with at least 55% nonland cards. Basic lands are free.
 *
 * A Rogue deck opts in with {@code format=standard} in its .meta file; a Planebound with
 * {@code format=standard} in its [metadata] section. The active format is a static flag set
 * whenever a run starts or loads, because Planebound lists are loaded statically.
 */
public final class RogueStandard {
    public static final String FORMAT_ID = "standard";
    public static final int MAX_COPIES = 4;
    public static final String POWER_PLAY = "Power Play";

    /** The conspiracy Power Play ("You are the starting player"), which lives with the variant cards. */
    public static PaperCard powerPlay() {
        PaperCard card = FModel.getMagicDb().getVariantCards().getCard(POWER_PLAY);
        return card != null ? card : FModel.getMagicDb().getCommonCards().getCard(POWER_PLAY);
    }
    public static final double MIN_NONLAND_RATIO = 0.55;

    /** Cards banned for the roguelike in addition to Standard's own banlist. */
    public static final Set<String> RUN_BANS = Set.of(
        "Bloodthirsty Conqueror",      // infinite drain with Marauding Blight-Priest / Enduring Tenacity
        "Extrapolate the Impossible",
        "Herald of Eternal Dawn"
    );

    private static volatile boolean active;

    private RogueStandard() {
    }

    public static boolean isActive() {
        return active;
    }

    public static void setActive(boolean value) {
        active = value;
    }

    /** Sets the active format from the run's selected deck. */
    public static void activateFor(RogueRun run) {
        active = run != null && run.getSelectedRogueDeck() != null && run.getSelectedRogueDeck().isStandard();
    }

    public static boolean isFormat(String format) {
        return FORMAT_ID.equalsIgnoreCase(format == null ? "" : format.trim());
    }

    private static GameFormat standardFormat() {
        return FModel.getFormats().getStandard();
    }

    /** Standard-legal (any printing in a Standard set, not banned) and not banned for runs. */
    public static boolean isLegal(PaperCard card) {
        if (card == null || RUN_BANS.contains(card.getName())) {
            return false;
        }
        GameFormat standard = standardFormat();
        return standard != null && standard.getFilterRules().test(card);
    }

    public static Predicate<PaperCard> legalPredicate() {
        return RogueStandard::isLegal;
    }

    // --- Vigor ---------------------------------------------------------------------------

    public static int startingLife(int vigor) {
        return 10 + Math.max(0, vigor) / 2;
    }

    public static int vigorLoss(int startingLife, int finalLife) {
        int damage = startingLife - finalLife;
        return damage <= 0 ? 0 : (damage + 2) / 3;
    }

    /** Opponents play a normal 20-life game; the boss gets 25. */
    public static int opponentStartingLife(RoguePlaneboundType type) {
        return type == RoguePlaneboundType.BOSS ? 25 : 20;
    }

    /** Vigor restored after a won battle: +2, or +6 after an elite or boss. */
    public static int victoryHeal(RoguePlaneboundType type) {
        return type == RoguePlaneboundType.ELITE || type == RoguePlaneboundType.BOSS ? 6 : 2;
    }

    /** Puts the opponent's relic emblems in its command zone. Only relics with an emblem card apply. */
    public static void addOpponentRelics(java.util.List<String> relicIds, forge.game.player.RegisteredPlayer ai) {
        for (String id : relicIds) {
            forge.gamemodes.rogue.effect.ChestEffect relic = forge.gamemodes.rogue.effect.ChestEffect.fromId(id);
            if (relic != null && relic.getEffectCardReference() != null) {
                relic.addEffectCardToCommandZone(ai);
            }
        }
    }

    // --- Rewards (GDD 2.1: choose 1 of 3 cards from the defeated deck, 5 after an elite or boss) --------

    public static final String BOUNTY_MAP = "std_relic_thunder_junction_bounty_map";

    public static int stealOptionCount(RogueRun run, RoguePlaneboundType type) {
        int count = type == RoguePlaneboundType.NORMAL ? 3 : 5;
        return run != null && run.hasRunEffect(BOUNTY_MAP) ? count + 1 : count;
    }

    /** Distinct nonbasic cards of the defeated deck (signature card included) that the run may add. */
    public static java.util.List<PaperCard> stealOptions(RogueRun run, Deck defeated, int count, java.util.Random rnd) {
        java.util.Map<String, PaperCard> distinct = new java.util.LinkedHashMap<>();
        for (PaperCard pc : toMatchDeck(defeated).getMain().toFlatList()) {
            if (!pc.getRules().getType().isBasicLand() && isLegal(pc)) {
                distinct.putIfAbsent(pc.getName(), pc);
            }
        }
        java.util.List<PaperCard> options = new java.util.ArrayList<>(run.filterAddableCardsToDeck(distinct.values()));
        java.util.Collections.shuffle(options, rnd);
        return new java.util.ArrayList<>(options.subList(0, Math.min(count, options.size())));
    }

    // --- Coins (GDD 3.4), converted to Forge gold ------------------------------------------

    /** GDD coins per Forge gold: a Trait costs 8 gold, a GDD relic about 100 coins. */
    public static final double COINS_PER_GOLD = 12.5;

    public static int victoryCoins(int spellsCast, int creatureTypes, int yourTurns, boolean boss) {
        int coins = 25;
        if (spellsCast >= 6) coins += 4;
        if (spellsCast >= 9) coins += 6;
        if (spellsCast >= 12) coins += 10;
        if (creatureTypes >= 2) coins += 3;
        if (creatureTypes >= 3) coins += 8;
        if (yourTurns <= 4) coins += 40;
        else if (yourTurns <= 5) coins += 25;
        else if (yourTurns <= 6) coins += 12;
        if (yourTurns > 12) coins -= 3 * (yourTurns - 12);
        if (boss) coins += 20;
        return Math.max(0, coins);
    }

    public static int coinsToGold(int coins) {
        return (int) Math.round(coins / COINS_PER_GOLD);
    }

    // --- Deck size -----------------------------------------------------------------------

    public static final String UGINS_SCALE = "std_relic_ugins_scale";
    public static final String QUANDRIX_PRIMER = "std_relic_quandrix_reduction_primer";

    /** Minimum deck size for this run, with relics that lower it. */
    public static int minimumDeckSize(RogueRun run, int battleNumber) {
        int min = minimumDeckSize(battleNumber);
        return run != null && run.hasRunEffect(QUANDRIX_PRIMER) ? min - 5 : min;
    }

    public static int minimumDeckSize(int battleNumber) {
        int n = Math.max(1, battleNumber);
        return Math.min(40, 30 + 5 * ((n - 1) / 2));
    }

    /** Whole match deck, signature card included, sideboard excluded. */
    public static int countMain(Deck deck) {
        int total = deck.getMain().countAll();
        CardPool commanders = deck.get(DeckSection.Commander);
        return commanders == null ? total : total + commanders.countAll();
    }

    public static int countNonland(Deck deck) {
        int count = 0;
        for (Map.Entry<PaperCard, Integer> e : deck.getMain()) {
            if (!e.getKey().getRules().getType().isLand()) {
                count += e.getValue();
            }
        }
        CardPool commanders = deck.get(DeckSection.Commander);
        if (commanders != null) {
            for (Map.Entry<PaperCard, Integer> e : commanders) {
                if (!e.getKey().getRules().getType().isLand()) {
                    count += e.getValue();
                }
            }
        }
        return count;
    }

    /** Null when the deck may be played, otherwise a short reason in Portuguese. */
    public static String validateDeck(Deck deck, int battleNumber) {
        return validateDeck(null, deck, battleNumber);
    }

    public static String validateDeck(RogueRun run, Deck deck, int battleNumber) {
        int size = countMain(deck);
        int min = minimumDeckSize(run, battleNumber);
        if (size < min) {
            return "O deck tem " + size + " cartas; esta batalha exige no mínimo " + min + ".";
        }
        int nonland = countNonland(deck);
        int minNonland = (int) Math.ceil(size * MIN_NONLAND_RATIO);
        if (nonland < minNonland) {
            return "O deck tem " + nonland + " mágicas (não-terrenos) de " + size
                + "; o mínimo é 55% (" + minNonland + ").";
        }
        return null;
    }

    /**
     * The deck used in a match: the signature (Commander section) card moves into the main deck,
     * so the game runs without Commander rules.
     */
    public static Deck toMatchDeck(Deck deck) {
        Deck copy = new Deck(deck);
        CardPool commanders = copy.get(DeckSection.Commander);
        if (commanders != null && !commanders.isEmpty()) {
            copy.getMain().addAll(commanders);
            commanders.clear();
        }
        return copy;
    }
}
