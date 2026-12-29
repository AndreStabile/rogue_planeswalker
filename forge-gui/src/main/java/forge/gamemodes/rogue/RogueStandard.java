package forge.gamemodes.rogue;

import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.GameFormat;
import forge.gamemodes.rogue.effect.SanctumContext;
import forge.item.PaperCard;
import forge.model.FModel;

import forge.localinstance.skin.FSkinProp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * "Rogue Standard": a variant of Rogue Commander played with the current Standard pool
 * (Universes Beyond included), 60-card style rules (4 copies) and a persistent Vigor
 * total in place of persistent life.
 *
 * Rules (from the Rogue MtG GDD):
 *   - Vigor 1..20 is stored in the run's current life; Max Vigor is the run's max life.
 *   - Match starting life = 10 + Vigor / 2.
 *   - After a match, Vigor loss = starting life - final life (1 for 1, like Magic life), never negative.
 *   - Map (GDD): 3 acts of 3 battles (2 route battles + boss), 9 battles in all.
 *   - Deck minimum by battle number n (1-based): 30 (battles 1-3), 35 (4-6), 40 (7-9),
 *     with no land ratio required (decided 13/12/2026). Basic lands are free.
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
        return Math.max(0, damage);
    }

    /**
     * Echoes for a won battle (GDD 3.11 and 3.12): the type's Echoes times (1 + loop), so a loop pays
     * double, the next one triple, and the loops feed the Aether's permanent upgrades.
     */
    public static int echoReward(RoguePlaneboundType type, int loop) {
        return type.getEchoReward() * (1 + Math.max(0, loop));
    }

    /** Opponent life in the first act (decided 13/12/2026). */
    public static final int OPPONENT_FIRST_LIFE = 10;
    /** Opponent life added in each later act, and the boss's extra life over its act. */
    public static final int OPPONENT_LIFE_STEP = 5;

    /**
     * Opponents' life grows act by act (decided 13/12/2026): normals and elites start at 10 in act 1,
     * 15 in act 2 and 20 in act 3; each act's boss has 5 more (15, 20, 25). battleNumber is 1-based;
     * battles past the 9th (Endless loops) keep the third act's base, and the loop bonus is added on
     * top by {@link forge.gamemodes.rogue.effect.EndlessMode}.
     */
    public static int opponentStartingLife(int battleNumber, RoguePlaneboundType type) {
        int act = (Math.max(1, Math.min(9, battleNumber)) - 1) / 3;
        int life = OPPONENT_FIRST_LIFE + OPPONENT_LIFE_STEP * act;
        return type == RoguePlaneboundType.BOSS ? life + OPPONENT_LIFE_STEP : life;
    }

    /** Vigor restored after a won battle: +3, or +8 after an elite or boss (decided 10/12/2026). */
    public static int victoryHeal(RoguePlaneboundType type) {
        return type == RoguePlaneboundType.ELITE || type == RoguePlaneboundType.BOSS ? 8 : 3;
    }

    public static final String BLACK_MARKET_SEAL = "std_dark_caldaia_black_market_seal";

    /** Victory heal with the run's relics: the Caldaia Black Market Seal stops boss heals. */
    public static int victoryHeal(RogueRun run, RoguePlaneboundType type) {
        if (type == RoguePlaneboundType.BOSS && run != null && run.hasRunEffect(BLACK_MARKET_SEAL)) {
            return 0;
        }
        return victoryHeal(type);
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

    public static final String PURSE_OF_THE_BROKERS = "std_dark_purse_of_the_brokers";

    public static int stealOptionCount(RogueRun run, RoguePlaneboundType type) {
        int count = type == RoguePlaneboundType.NORMAL ? 3 : 5;
        if (run != null && run.hasRunEffect(BOUNTY_MAP)) count++;
        if (run != null && run.hasRunEffect(PURSE_OF_THE_BROKERS)) count--;
        return Math.max(1, count);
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

    /** GDD 3.4: rerolling the three stolen-card options costs 15 coins, every time. */
    public static final int STEAL_REROLL_COST = 15;

    /** Lets the player pay {@link #STEAL_REROLL_COST} for new options from the same defeated deck. */
    public static void addStealReroll(forge.gamemodes.rogue.effect.CardRewardContext steal, RogueRun run,
                                      Deck defeated, int count, java.util.Random rnd) {
        int cost = (int) Math.round(STEAL_REROLL_COST / COINS_PER_GOLD);
        steal.rerollCost = cost;
        steal.rerollLabel = message("lblRogueStdStealReroll", cost);
        steal.rerollOptions = () -> stealOptions(run, defeated, count, rnd);
    }

    // --- Coins (GDD 3.4) ----------------------------------------------------------------------

    /**
     * Rogue Standard keeps the run's gold in GDD coins (1 gold = 1 coin), since its shop uses the
     * GDD prices (booster 35, singles 12 to 40, relics 60 to 150).
     */
    public static final double COINS_PER_GOLD = 1;
    /** Coins at the start of a run, so the first shop (after battle 2) has about 110 (GDD 3.4). */
    public static final int STARTING_COINS = 40;
    public static final String TREASURY_OF_THE_OBZEDAT = "std_dark_treasury_of_the_obzedat";

    /** Coins for a victory with the run's relics: the Treasury of the Obzedat adds 50%, rounded down. */
    public static int victoryCoins(RogueRun run, int coins) {
        return run != null && run.hasRunEffect(TREASURY_OF_THE_OBZEDAT) ? coins * 3 / 2 : coins;
    }

    public static int victoryCoins(int spellsCast, int creatureTypes, int yourTurns, boolean boss) {
        int coins = 0;
        for (int part : victoryCoinParts(spellsCast, creatureTypes, yourTurns, boss).values()) {
            coins += part;
        }
        return Math.max(0, coins);
    }

    /**
     * The parts of a victory's coins (GDD 3.4), by the interface key that names each one:
     * the base, spells cast, creature types, a quick win (or a slow one) and the boss bonus.
     * Parts worth nothing are left out, except the base.
     */
    public static Map<String, Integer> victoryCoinParts(int spellsCast, int creatureTypes, int yourTurns, boolean boss) {
        Map<String, Integer> parts = new java.util.LinkedHashMap<>();
        parts.put("lblRogueStdCoinsBase", 25);
        int spells = (spellsCast >= 6 ? 4 : 0) + (spellsCast >= 9 ? 6 : 0) + (spellsCast >= 12 ? 10 : 0);
        if (spells > 0) parts.put("lblRogueStdCoinsSpells", spells);
        int types = (creatureTypes >= 2 ? 3 : 0) + (creatureTypes >= 3 ? 8 : 0);
        if (types > 0) parts.put("lblRogueStdCoinsTypes", types);
        int speed = yourTurns <= 4 ? 40 : yourTurns <= 5 ? 25 : yourTurns <= 6 ? 12 : 0;
        if (yourTurns > 12) speed = -3 * (yourTurns - 12);
        if (speed != 0) parts.put(speed > 0 ? "lblRogueStdCoinsFast" : "lblRogueStdCoinsSlow", speed);
        if (boss) parts.put("lblRogueStdCoinsBoss", 20);
        return parts;
    }

    /**
     * The summary of a won battle, one line each: the opponent, Vigor (what the battle cost and
     * what the win gave back), the coins and where they came from, the relics that acted, the
     * Echoes and the next battle.
     */
    public static List<String> victorySummary(String opponent, RoguePlaneboundType type, int vigorBefore,
            int vigorAfterBattle, int vigorNow, int maxVigor, int coins, int coinsTotal,
            Map<String, Integer> coinParts, List<String> effects, int echoes, String next) {
        return RogueSummaryLine.texts(victorySummaryLines(opponent, type, vigorBefore, vigorAfterBattle, vigorNow,
            maxVigor, coins, coinsTotal, coinParts, effects, echoes, next));
    }

    /** {@link #victorySummary} with an icon per line, the same icons as the map's top bar. */
    public static List<RogueSummaryLine> victorySummaryLines(String opponent, RoguePlaneboundType type, int vigorBefore,
            int vigorAfterBattle, int vigorNow, int maxVigor, int coins, int coinsTotal,
            Map<String, Integer> coinParts, List<String> effects, int echoes, String next) {
        List<RogueSummaryLine> lines = new ArrayList<>();
        if (opponent != null && !opponent.isEmpty()) {
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_BIG_SWORD,
                message("lblRogueStdSummaryOpponent", displayName(opponent)),
                message("lblRogueStdSummaryOpponentType", message(typeKey(type)))));
        }
        List<String> vigorParts = new ArrayList<>();
        int lost = Math.max(0, vigorBefore - vigorAfterBattle);
        int healed = Math.max(0, vigorNow - vigorAfterBattle);
        vigorParts.add(lost > 0 ? message("lblRogueStdSummaryVigorLost", lost) : message("lblRogueStdSummaryVigorNoLoss"));
        if (healed > 0) {
            vigorParts.add(message("lblRogueStdSummaryVigorHealed", healed));
        }
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_LIFE,
            message("lblRogueStdSummaryVigor", vigorNow, maxVigor), String.join(" · ", vigorParts)));
        if (coins > 0) {
            List<String> parts = new ArrayList<>();
            if (coinParts != null) {
                for (Map.Entry<String, Integer> part : coinParts.entrySet()) {
                    parts.add(capitalize(message(part.getKey(), (part.getValue() > 0 ? "+" : "") + part.getValue())));
                }
            }
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_COIN, message("lblRogueStdSummaryCoins", coins, coinsTotal),
                String.join(" · ", parts)));
        }
        if (effects != null) {
            for (String effect : effects) {
                lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_CHARM, effect));
            }
        }
        if (echoes > 0) {
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_GOLD, message("lblRogueStdSummaryEchoes", echoes),
                message("lblRogueStdSummaryEchoesHint")));
        }
        if (next != null && !next.isEmpty()) {
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_MAP, message("lblRogueStdSummaryNext", next)));
        }
        return lines;
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : text.substring(0, 1).toUpperCase() + text.substring(1);
    }

    public static int coinsToGold(int coins) {
        return (int) Math.round(coins / COINS_PER_GOLD);
    }


    // --- Shop (GDD 3.5): 2 boosters, 4 singles and 3 relics; prices in coins ------------------

    public static final int BOOSTER_PRICE = 35;
    public static final int SHOP_BOOSTERS = 2;

    /**
     * A rest reached with full Vigor (decided 26/12/2026) gives one of two bonuses instead: a higher
     * maximum, or coins. The mana fountain's trade, 40 coins for 3 of maximum Vigor, sets their worth.
     */
    public static final int REST_MAX_VIGOR = 3;
    public static final int REST_COINS = 40;
    private static final String REST_MAX_VIGOR_ID = "std_rest_max_vigor";
    private static final String REST_COINS_ID = "std_rest_coins";

    /** Adds the two bonuses to the rest's choices when the run has full Vigor. */
    public static void addFullVigorRestChoices(SanctumContext rest, RogueRun run) {
        if (run.getCurrentLife() < run.getMaxLife()) {
            return;
        }
        rest.extraChoices.add(new SanctumContext.SanctumChoice(REST_MAX_VIGOR_ID, message("lblRogueStdRestMaxVigor"),
            message("lblRogueStdRestMaxVigorText", REST_MAX_VIGOR, run.getMaxLife() + REST_MAX_VIGOR)));
        rest.extraChoices.add(new SanctumContext.SanctumChoice(REST_COINS_ID, message("lblRogueStdRestCoins"),
            message("lblRogueStdRestCoinsText", REST_COINS)));
    }

    /** Gives the bonus chosen at a rest; false when the choice is not one of the two. */
    public static boolean takeFullVigorRest(SanctumContext.SanctumChoice choice, RogueRun run) {
        if (REST_MAX_VIGOR_ID.equals(choice.id())) {
            run.addMaxLife(REST_MAX_VIGOR);
            run.setCurrentLife(run.getMaxLife());
            return true;
        }
        if (REST_COINS_ID.equals(choice.id())) {
            run.addGold(REST_COINS);
            return true;
        }
        return false;
    }

    public static final int SHOP_SINGLES = 4;
    public static final int SHOP_RELICS = 3;
    public static final int REROLL_BASE = 10;
    public static final int REROLL_STEP = 5;
    public static final String BOOSTER_CARD_PREFIX = "Rogue Booster - ";
    public static final String REBATE_TICKET = "std_relic_obscura_rebate_ticket";
    public static final String CURIO_STAMP = "std_relic_ravnican_curio_stamp";
    public static final String OMENPATH_PASS = "std_relic_omenpath_travelers_pass";

    /** Standard sets whose booster the shop can sell (BIG has none). Order: oldest first. */
    public static final java.util.List<String> BOOSTER_SETS = java.util.List.of(
        "WOE", "LCI", "MKM", "OTJ", "BLB", "DSK", "FDN", "DFT", "TDM", "FIN", "EOE", "SPM", "TLA",
        "ECL", "TMT", "SOS", "MSH", "HOB", "FRA", "TRK");

    /** Single card prices: common 12, uncommon 15, rare 25, mythic 40. */
    public static int singlePrice(PaperCard card) {
        switch (card.getRarity()) {
            case Common: return 12;
            case Rare: return 25;
            case MythicRare: return 40;
            default: return 15;
        }
    }

    /** GDD relic prices (table 03-reliquias-mvp.json), dark relics are never sold. */
    private static final Map<String, Integer> RELIC_PRICES = Map.ofEntries(
        Map.entry("std_relic_shard_of_the_blackblade", 130), Map.entry("std_relic_fragment_of_the_celestus", 140),
        Map.entry("std_relic_banner_of_kytheons_irregulars", 90), Map.entry("std_relic_echo_of_nyx", 100),
        Map.entry("std_relic_mardu_war_drum", 70), Map.entry("std_relic_boros_battle_standard", 95),
        Map.entry("std_relic_teachings_of_keral_keep", 135), Map.entry("std_relic_garruks_hunting_horn", 60),
        Map.entry("std_relic_akroan_medal_of_valor", 95), Map.entry("std_relic_benalish_war_banner", 70),
        Map.entry("std_relic_shattered_hedron", 90), Map.entry("std_relic_serras_aegis", 70),
        Map.entry("std_relic_kor_hedge_charm", 110), Map.entry("std_relic_watch_of_the_thraben_gate", 60),
        Map.entry("std_relic_dragonlords_ward", 90), Map.entry("std_relic_ikorian_behemoth_hide", 90),
        Map.entry("std_relic_vial_of_shadowmoor_mist", 75), Map.entry("std_relic_shard_of_the_mightstone", 140),
        Map.entry("std_relic_page_of_tamiyos_journal", 110), Map.entry("std_relic_lens_of_meletis", 70),
        Map.entry("std_relic_yavimaya_seedpod", 130), Map.entry("std_relic_shard_of_the_conflux", 60),
        Map.entry("std_relic_biblioplex_quill", 105), Map.entry("std_relic_orzhov_debt_ledger", 70),
        Map.entry("std_relic_ankh_of_amonkhet", 90), Map.entry("std_relic_arclight_feather", 95),
        Map.entry("std_relic_sultai_jade_pendant", 90), Map.entry("std_relic_gaeas_lifeseed", 70),
        Map.entry("std_relic_rakdos_escape_clause", 60), Map.entry("std_relic_ugins_scale", 200),
        Map.entry("std_relic_ghirapur_merchant_urn", 60), Map.entry("std_relic_obscura_rebate_ticket", 60),
        Map.entry("std_relic_ravnican_curio_stamp", 90), Map.entry("std_relic_azorius_efficiency_writ", 60),
        Map.entry("std_relic_capenna_family_coin", 90), Map.entry("std_relic_thunder_junction_bounty_map", 65),
        Map.entry("std_relic_quandrix_reduction_primer", 95), Map.entry("std_relic_omenpath_travelers_pass", 60));

    /** NeoForge relics whose price is not the one of their rarity (André, 28/12/2026). */
    private static final Map<String, Integer> NEO_PRICES = Map.of("std_relic_neo_pathfinders_map", 150);

    public static int relicPrice(String relicId) {
        Integer own = NEO_PRICES.get(relicId);
        if (own != null) {
            return own;
        }
        RogueNeoRelics.Entry neo = RogueNeoRelics.entry(relicId);
        if (neo != null) {
            return RogueNeoRelics.price(neo.rarity());
        }
        return RELIC_PRICES.getOrDefault(relicId, 100);
    }

    public static int rerollPrice(int rerollsDone) {
        return REROLL_BASE + REROLL_STEP * Math.max(0, rerollsDone);
    }

    /** Display card of a relic: the emblem card, or the text-only card with the same name. */
    public static PaperCard relicCard(forge.gamemodes.rogue.effect.ChestEffect relic) {
        PaperCard card = relic.getEffectCard();
        return card != null ? card : RogueConfig.getCard("Rogue Relic - " + relic.getDisplayName(), null, 0);
    }

    /** Display card of a set's booster ("Rogue Booster - <set name>"). */
    public static PaperCard boosterCard(String setCode) {
        forge.card.CardEdition edition = FModel.getMagicDb().getEditions().get(setCode);
        return edition == null ? null : RogueConfig.getCard(BOOSTER_CARD_PREFIX + edition.getName(), null, 0);
    }

    /** Set code of a booster display card, or null. */
    public static String boosterSet(PaperCard card) {
        if (card == null || !card.getName().startsWith(BOOSTER_CARD_PREFIX)) {
            return null;
        }
        String setName = card.getName().substring(BOOSTER_CARD_PREFIX.length());
        for (String code : BOOSTER_SETS) {
            forge.card.CardEdition edition = FModel.getMagicDb().getEditions().get(code);
            if (edition != null && edition.getName().equals(setName)) {
                return code;
            }
        }
        return null;
    }

    /** Opens a Play Booster of the set; only cards a run may use come out (Special Guests outside Standard and basics stay in). */
    public static java.util.List<PaperCard> openBooster(String setCode) {
        forge.card.CardEdition edition = FModel.getMagicDb().getEditions().get(setCode);
        java.util.List<PaperCard> cards = new java.util.ArrayList<>();
        if (edition == null || edition.getBoosterTemplate() == null) {
            return cards;
        }
        forge.item.BoosterPack pack = new forge.item.BoosterPack(edition.getName(), edition.getBoosterTemplate());
        for (PaperCard pc : pack.getCards()) {
            if (!pc.getRules().getType().isBasicLand() && isLegal(pc)) {
                // a foil is the same card in play, and apart from its regular print it would be a second entry in the deck editors
                cards.add(pc.getUnFoiled());
            }
        }
        return cards;
    }

    private static volatile java.util.List<PaperCard> singlesPool;

    /** One Standard printing per legal nonbasic card name. */
    public static java.util.List<PaperCard> singlesPool() {
        java.util.List<PaperCard> pool = singlesPool;
        if (pool == null) {
            Map<String, PaperCard> byName = new java.util.TreeMap<>();
            for (PaperCard pc : FModel.getMagicDb().getCommonCards().getUniqueCards()) {
                if (!pc.getRules().getType().isBasicLand() && isLegal(pc)) {
                    byName.putIfAbsent(pc.getName(), pc);
                }
            }
            pool = java.util.List.copyOf(byName.values());
            singlesPool = pool;
        }
        return pool;
    }

    /** A random single: common 40%, uncommon 35%, rare 20%, mythic 5%. */
    public static PaperCard randomSingle(java.util.Random rnd, Predicate<PaperCard> allowed) {
        double roll = rnd.nextDouble();
        forge.card.CardRarity rarity = roll < 0.40 ? forge.card.CardRarity.Common
            : roll < 0.75 ? forge.card.CardRarity.Uncommon
            : roll < 0.95 ? forge.card.CardRarity.Rare : forge.card.CardRarity.MythicRare;
        return randomOfRarityAtMost(rnd, rarity, allowed, true);
    }

    private static int rarityRank(forge.card.CardRarity r) {
        switch (r) {
            case Common: return 0;
            case Uncommon: return 1;
            case Rare: return 2;
            case MythicRare: return 3;
            default: return 1;
        }
    }

    /** Random legal card of exactly that rarity (exact) or of that rarity or lower. */
    public static PaperCard randomOfRarityAtMost(java.util.Random rnd, forge.card.CardRarity rarity,
                                                 Predicate<PaperCard> allowed, boolean exact) {
        java.util.List<PaperCard> candidates = new java.util.ArrayList<>();
        int max = rarityRank(rarity);
        for (PaperCard pc : singlesPool()) {
            int rank = rarityRank(pc.getRarity());
            if ((exact ? rank == max : rank <= max) && (allowed == null || allowed.test(pc))) {
                candidates.add(pc);
            }
        }
        return candidates.isEmpty() ? null : candidates.get(rnd.nextInt(candidates.size()));
    }

    // --- Deck size -----------------------------------------------------------------------

    public static final String UGINS_SCALE = "std_relic_ugins_scale";
    public static final String QUANDRIX_PRIMER = "std_relic_quandrix_reduction_primer";

    /** Minimum deck size for this run, with relics that lower it. */
    public static final String VOW_OF_THE_ONE_SPARK = "std_dark_vow_of_the_one_spark";

    public static int minimumDeckSize(RogueRun run, int battleNumber) {
        int min = minimumDeckSize(battleNumber);
        if (run != null && run.hasRunEffect(QUANDRIX_PRIMER)) min -= 5;
        if (run != null && run.hasRunEffect(VOW_OF_THE_ONE_SPARK)) min -= 10;
        return min;
    }

    /** GDD 2.4: 30 in battles 1 to 3, 35 in 4 to 6, 40 in 7 to 9. */
    public static int minimumDeckSize(int battleNumber) {
        int n = Math.max(1, battleNumber);
        return Math.min(40, 30 + 5 * ((n - 1) / 3));
    }

    /** Copies of a nonbasic card a deck may hold: 4, or 1 with the Vow of the One Spark. */
    public static int maxCopies(RogueRun run) {
        return run != null && run.hasRunEffect(VOW_OF_THE_ONE_SPARK) ? 1 : MAX_COPIES;
    }

    /** Whole match deck, signature card included, sideboard excluded. */
    public static int countMain(Deck deck) {
        int total = deck.getMain().countAll();
        CardPool commanders = deck.get(DeckSection.Commander);
        if (commanders == null) {
            return total;
        }
        for (java.util.Map.Entry<PaperCard, Integer> e : commanders) {
            // "make my own path" has a placeholder in place of a planeswalker: not a card of the deck
            if (!RogueOwnPath.isPathCard(e.getKey())) {
                total += e.getValue();
            }
        }
        return total;
    }


    /** Null when the deck may be played, otherwise a short reason in the interface language. */
    public static String validateDeck(Deck deck, int battleNumber) {
        return validateDeck(null, deck, battleNumber);
    }

    public static String validateDeck(RogueRun run, Deck deck, int battleNumber) {
        int size = countMain(deck);
        int min = minimumDeckSize(run, battleNumber);
        if (size < min) {
            return message("lblRogueStdDeckTooSmall", size, min);
        }
        int maxCopies = maxCopies(run);
        Map<String, Integer> copies = new java.util.HashMap<>();
        for (PaperCard pc : toMatchDeck(deck).getMain().toFlatList()) {
            if (!pc.getRules().getType().isBasicLand()) {
                copies.merge(pc.getName(), 1, Integer::sum);
            }
        }
        for (Map.Entry<String, Integer> e : copies.entrySet()) {
            if (e.getValue() > maxCopies) {
                return message("lblRogueStdDeckTooManyCopies", e.getKey(), e.getValue(), maxCopies);
            }
        }
        return null;
    }

    // --- Interface (decided 14/12/2026: phase 1 of the new look) --------------------------

    /** Battles in a run's map: 9 (3 acts of 3). */
    public static final int BATTLES = 9;
    public static final int BATTLES_PER_ACT = 3;

    /** The act (1 to 3) of a 1-based battle number; Endless loops stay in the third act. */
    public static int actOf(int battleNumber) {
        return (Math.max(1, Math.min(BATTLES, battleNumber)) - 1) / BATTLES_PER_ACT + 1;
    }

    /**
     * The 1-based number of the next battle to play: the current node's battle while it is not won,
     * otherwise the one after it. Shops and chests count as the way to the next battle.
     */
    public static int nextBattleNumber(RogueRun run) {
        if (run == null || run.getPath() == null || run.getCurrentNode() == null) {
            return 1;
        }
        forge.gamemodes.rogue.path.RoguePathNode node = run.getCurrentNode();
        int upToHere = run.getPath().countPlaneboundRowsUpTo(node.getRowIndex());
        boolean battleAhead = node instanceof forge.gamemodes.rogue.path.NodePlanebound && !node.isCompleted();
        return Math.max(1, battleAhead ? upToHere : upToHere + 1);
    }

    /**
     * Where a tower run stands: the 0-based global row of the next stop to play (the current stop
     * while it is not done, otherwise the floor above it). -1 when the run has no tower map.
     */
    public static int nextTowerRow(RogueRun run) {
        if (run == null || run.getPath() == null || !run.getPath().isTower()) {
            return -1;
        }
        forge.gamemodes.rogue.path.RoguePathNode node = run.getCurrentNode();
        if (node == null) {
            return 0;
        }
        int last = run.getPath().getNodes().stream().mapToInt(forge.gamemodes.rogue.path.RoguePathNode::getRowIndex).max().orElse(0);
        return Math.min(last, node.isCompleted() ? node.getRowIndex() + 1 : node.getRowIndex());
    }

    /** The map header's "Act 1 - Battle 2 of 9" text, or "Act 1 · Floor 3 of 12" on a tower. */
    public static String progressText(RogueRun run) {
        int towerRow = nextTowerRow(run);
        if (towerRow >= 0) {
            forge.gamemodes.rogue.path.RoguePath path = run.getPath();
            return message("lblRogueStdProgressTower", path.actOfRow(towerRow) + 1, path.floorOfRow(towerRow) + 1,
                path.getFloorsPerAct());
        }
        int battle = Math.min(BATTLES, nextBattleNumber(run));
        return message("lblRogueStdProgress", actOf(battle), battle, BATTLES);
    }

    /**
     * One line that tells a run apart from others: the character, and for a Rogue Planeswalker
     * run where it stands and its Vigor ("Ajani: Act 2 · Battle 4 of 9, Vigor 14/20").
     */
    public static String runSummary(RogueRun run) {
        if (run == null) {
            return "";
        }
        String name = characterName(run);
        if (!run.isStandard()) {
            return name;
        }
        return message("lblRogueStdRunSummary", name, progressText(run), run.getCurrentLife(), run.getMaxLife());
    }

    /**
     * The colors of a deck's main cards, in WUBRG order, as their one-letter codes ("W", "U", ...).
     * Lands and colorless cards add nothing.
     */
    public static List<String> deckColors(Deck deck) {
        List<String> colors = new ArrayList<>();
        if (deck == null) {
            return colors;
        }
        int mask = 0;
        for (Map.Entry<PaperCard, Integer> entry : deck.getMain()) {
            mask |= entry.getKey().getRules().getColor().getColor();
        }
        for (byte color : forge.card.MagicColor.WUBRG) {
            if ((mask & color) != 0) {
                colors.add(forge.card.MagicColor.toShortString(color));
            }
        }
        return colors;
    }

    /**
     * Whether the map names the opponents of its battles (art, name, colors). On the tower (André, 26/12/2026) it
     * does not: a battle shows only its kind and life, and seeing who waits there is left for relics that reveal it.
     */
    public static boolean mapShowsOpponents(RogueRun run) {
        return run == null || run.getPath() == null || !run.getPath().isTower();
    }

    /**
     * What the map tells about a revealed opponent before the battle, as HTML for a tooltip: its
     * colors and each relic it brings, with its text. Its curse, if it is a boss, has its own mark.
     */
    public static String opponentPreview(List<String> colors, List<String> relicIds) {
        StringBuilder html = new StringBuilder("<html>");
        String names = colors == null || colors.isEmpty() ? message("lblRogueStdColorless")
            : String.join(", ", colors.stream().map(RogueStandard::colorName).collect(Collectors.toList()));
        html.append("<b>").append(message("lblRogueStdPreviewColors", names)).append("</b>");
        List<String> relics = relicIds == null ? List.of() : relicIds;
        html.append("<br><b>").append(relics.isEmpty() ? message("lblRogueStdPreviewNoRelics")
            : message("lblRogueStdPreviewRelics", relics.size())).append("</b>");
        for (String id : relics) {
            String[] relic = relicNameAndText(id);
            if (relic != null) {
                html.append("<br>• <b>").append(escapeHtml(relic[0])).append("</b>: ").append(escapeHtml(relic[1]));
            }
        }
        return html.append("</html>").toString();
    }

    /**
     * The map's line about the chosen opponent: its name, colors and relic names
     * ("Next opponent: Katara · white, blue · Relics: A, B").
     */
    public static String opponentPreviewLine(String opponent, List<String> colors, List<String> relicIds) {
        String names = colors == null || colors.isEmpty() ? message("lblRogueStdColorless")
            : String.join(", ", colors.stream().map(RogueStandard::colorName).collect(Collectors.toList()));
        List<String> relicNames = new ArrayList<>();
        for (String id : relicIds == null ? List.<String>of() : relicIds) {
            String[] relic = relicNameAndText(id);
            if (relic != null) {
                relicNames.add(relic[0]);
            }
        }
        String relics = relicNames.isEmpty() ? message("lblRogueStdPreviewNoRelics")
            : message("lblRogueStdPreviewRelicNames", String.join(", ", relicNames));
        return message("lblRogueStdPreviewLine", displayName(opponent), names, relics);
    }

    /**
     * The summary of a finished Rogue Planeswalker run, one line each: the character and the
     * result, the battles won (with elites and bosses), where it stopped, Vigor and coins at the
     * end, the relics gathered, the cards added to the deck and the time played.
     */
    public static List<String> runEndSummary(RogueRun run, boolean won, String defeatedBy) {
        return RogueSummaryLine.texts(runEndSummaryLines(run, won, defeatedBy));
    }

    /** {@link #runEndSummary} with an icon per line. */
    public static List<RogueSummaryLine> runEndSummaryLines(RogueRun run, boolean won, String defeatedBy) {
        List<RogueSummaryLine> lines = new ArrayList<>();
        if (run == null) {
            return lines;
        }
        String character = characterName(run);
        lines.add(won ? new RogueSummaryLine(FSkinProp.IMG_SPECIAL_TROPHY, message("lblRogueStdRunEndWon", character))
            : new RogueSummaryLine(FSkinProp.ICO_QUEST_BIG_SWORD,
                message("lblRogueStdRunEndLost", character, displayName(defeatedBy == null ? "" : defeatedBy))));

        int battles = 0;
        int elites = 0;
        int bosses = 0;
        if (run.getPath() != null) {
            for (forge.gamemodes.rogue.path.RoguePathNode node : run.getPath().getNodes()) {
                if (node instanceof forge.gamemodes.rogue.path.NodePlanebound battle && battle.isCompleted()) {
                    battles++;
                    if (battle.getPlaneboundType() == RoguePlaneboundType.ELITE) elites++;
                    if (battle.getPlaneboundType() == RoguePlaneboundType.BOSS) bosses++;
                }
            }
        }
        RogueDeck freed = won ? justFreed(run) : null;
        if (freed != null) {
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_STAKES, message("lblRogueStdRunEndFreed", RogueFaces.shortName(freed.getCommanderCardName())),
                freed.getThemeDescription()));
        }
        boolean tower = run.getPath() != null && run.getPath().isTower();
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_BIG_SHIELD,
            tower ? message("lblRogueStdRunEndBattlesTower", battles) : message("lblRogueStdRunEndBattles", battles, BATTLES),
            message("lblRogueStdRunEndBattlesDetail", elites, bosses)));
        if (!won) {
            lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_MAP, message("lblRogueStdRunEndStopped", progressText(run))));
        }
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_LIFE,
            message("lblRogueStdRunEndVigor", run.getCurrentLife(), run.getMaxLife())));
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_COIN, message("lblRogueStdRunEndCoins", run.getCurrentGold())));

        List<String> relics = new ArrayList<>();
        for (forge.gamemodes.rogue.effect.RogueEffect effect : run.getActiveChestEffects()) {
            String[] relic = relicNameAndText(effect.getId());
            if (relic != null) {
                relics.add(relic[0]);
            }
        }
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_CHARM, relics.isEmpty() ? message("lblRogueStdPreviewNoRelics")
            : message("lblRogueStdPreviewRelicNames", String.join(", ", relics))));

        int added = cardsAdded(run.getSelectedRogueDeck() == null ? null : run.getSelectedRogueDeck().getStartDeck(),
            run.getCurrentDeck());
        lines.add(new RogueSummaryLine(FSkinProp.ICO_DECKLIST,
            message("lblRogueStdRunEndDeck", run.getCurrentDeck() == null ? 0 : countMain(run.getCurrentDeck())),
            message("lblRogueStdRunEndDeckAdded", added)));

        long seconds = run.getRunTimeMillis() / 1000;
        lines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_NOTES, message("lblRogueStdRunEndTime", seconds / 3600 > 0
            ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format("%d:%02d", seconds / 60, seconds % 60))));
        return lines;
    }

    /** The planeswalker this won run has just freed: only the first win of each character frees one. */
    static RogueDeck justFreed(RogueRun run) {
        RogueMetaProgress progress = RogueMetaProgress.getInstance();
        if (run.isCustomRun() || progress.isDevUnlockAllCommanders()
                || progress.getRunsWonWithCommander(run.getStartingCommanderName()) != 1) {
            return null;
        }
        int won = progress.getDistinctCharactersWon();
        return RogueConfig.loadRogueDecks().stream().filter(deck -> deck.isStandard() && won > 0 && deck.getUnlockOrder() > 0
                && !progress.hasWonDuel(deck.getCommanderCardName()) && RogueDuels.winsNeeded(deck.getUnlockOrder(), progress) == won)
            .findFirst().orElse(null);
    }

    /** The run's character as the map header names it: the planeswalker card's translated name. */
    public static String characterName(RogueRun run) {
        if (run == null) {
            return "";
        }
        RogueRun.CommanderDisplay commander = run.getCommanderDisplay();
        if (commander != null && commander.name() != null && !commander.name().isEmpty()) {
            return displayName(commander.name());
        }
        String name = run.getSelectedRogueDeck() != null ? run.getSelectedRogueDeck().getName() : run.getDisplayName();
        return displayName(name == null ? "" : name);
    }

    /** How many main-deck cards the current deck has beyond the starting one (copy by copy). */
    public static int cardsAdded(Deck start, Deck now) {
        if (now == null) {
            return 0;
        }
        Map<String, Integer> startCounts = new java.util.HashMap<>();
        if (start != null) {
            for (Map.Entry<PaperCard, Integer> e : start.getMain()) {
                startCounts.merge(e.getKey().getName(), e.getValue(), Integer::sum);
            }
        }
        int added = 0;
        Map<String, Integer> nowCounts = new java.util.HashMap<>();
        for (Map.Entry<PaperCard, Integer> e : now.getMain()) {
            nowCounts.merge(e.getKey().getName(), e.getValue(), Integer::sum);
        }
        for (Map.Entry<String, Integer> e : nowCounts.entrySet()) {
            added += Math.max(0, e.getValue() - startCounts.getOrDefault(e.getKey(), 0));
        }
        return added;
    }

    /** A color's name from its one-letter code. */
    public static String colorName(String code) {
        return switch (code) {
            case "W" -> message("lblRogueStdColorW");
            case "U" -> message("lblRogueStdColorU");
            case "B" -> message("lblRogueStdColorB");
            case "R" -> message("lblRogueStdColorR");
            case "G" -> message("lblRogueStdColorG");
            default -> message("lblRogueStdColorless");
        };
    }

    private static String escapeHtml(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\n", "<br>");
    }

    /** The interface key of an opponent type's name: Normal, Elite or Boss. */
    public static String typeKey(RoguePlaneboundType type) {
        if (type == null) {
            return "lblRogueStdTypeNormal";
        }
        return switch (type) {
            case ELITE -> "lblRogueStdTypeElite";
            case BOSS -> "lblRogueStdTypeBoss";
            default -> "lblRogueStdTypeNormal";
        };
    }

    /**
     * The match tab's caption in a Rogue Planeswalker run: where the run is and what kind of
     * opponent this is, before the game's own title ("Act 1 · Battle 2 of 9 · Elite | A vs B (0-0)").
     */
    public static String matchCaption(RogueRun run, String gameTitle) {
        String title = gameTitle == null ? "" : gameTitle;
        if (run == null) {
            return title;
        }
        StringBuilder caption = new StringBuilder(progressText(run));
        if (run.getCurrentNode() instanceof forge.gamemodes.rogue.path.NodePlanebound battle
                && battle.getPlaneboundType() != null) {
            caption.append(" · ").append(message(typeKey(battle.getPlaneboundType())));
        }
        if (!title.isEmpty()) {
            caption.append(" | ").append(title);
        }
        return caption.toString();
    }

    /**
     * A relic, booster or opponent card's name as the player reads it: translated to the interface
     * language, and without the "Rogue Relic - " / "Relíquia - " prefix of the mode's own cards.
     */
    public static String displayName(String cardName) {
        if (cardName == null) {
            return "";
        }
        String name = cardName;
        try {
            name = forge.util.CardTranslation.getTranslatedName(cardName);
        } catch (RuntimeException e) {
            // no translation loaded (unit tests)
        }
        if (name == null || name.isEmpty()) {
            name = cardName;
        }
        int dash = name.indexOf(" - ");
        return cardName.startsWith("Rogue ") && dash > 0 ? name.substring(dash + 3) : name;
    }

    /** Vigor at the start of a run, before Aether upgrades. */
    public static final int STARTING_VIGOR = 20;

    /** A relic's name and rules text as the player reads them, or null for an unknown relic id. */
    public static String[] relicNameAndText(String relicId) {
        forge.gamemodes.rogue.effect.ChestEffect relic = relicId == null ? null
            : forge.gamemodes.rogue.effect.ChestEffect.fromId(relicId);
        if (relic == null) {
            return null;
        }
        // relics that act in the shop have no effect card, but still have a card that carries their translation
        PaperCard card = relicCard(relic);
        String name = card != null ? displayName(card.getName()) : relic.getDisplayName();
        String text = card != null ? displayText(card) : relic.getRawDescription();
        return new String[] {name, text == null ? "" : text.trim()};
    }

    /** The character screen's extra lines: starting relic, Vigor and coins. */
    public static String characterSummary(RogueDeck deck) {
        if (deck == null || !deck.isStandard()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        String[] relic = relicNameAndText(deck.getStartingRelic());
        if (relic != null) {
            String text = relic[1].replace("\n", " ");
            if (text.endsWith(".")) {
                text = text.substring(0, text.length() - 1);
            }
            sb.append(message("lblRogueStdStartingRelic", relic[0], text));
        } else if (RogueOwnPath.PATH_CARD.equals(deck.getCommanderCardName())) {
            sb.append(message("lblRogueStdPathRelic"));
        }
        if (sb.length() > 0) {
            sb.append("\n");
        }
        sb.append(message("lblRogueStdStartingStats", STARTING_VIGOR, STARTING_COINS));
        return sb.toString();
    }

    /** A relic or opponent card's rules text in the interface language. */
    public static String displayText(PaperCard card) {
        if (card == null) {
            return "";
        }
        try {
            String text = forge.util.CardTranslation.getTranslatedOracle(card.getName());
            if (text != null && !text.isEmpty()) {
                return text.replace("\\n", "\n");
            }
        } catch (RuntimeException e) {
            // no translation loaded (unit tests)
        }
        return card.getRules() == null ? "" : card.getRules().getOracleText().replace("\\n", "\n");
    }

    /** Localized text; English fallback when the key is missing (as in unit tests without a UI). */
    public static String message(String key, Object... args) {
        try {
            forge.util.Localizer localizer = forge.util.Localizer.getInstance();
            String text = localizer == null ? null : localizer.getMessage(key, args);
            if (text != null && !text.startsWith("INVALID PROPERTY")) {
                return text;
            }
        } catch (RuntimeException e) {
            // fall through
        }
        return key + java.util.Arrays.toString(args);
    }

    /**
     * The deck used in a match: the signature (Commander section) card moves into the main deck,
     * so the game runs without Commander rules.
     */
    public static Deck toMatchDeck(Deck deck) {
        Deck copy = new Deck(deck);
        // the run's collection lives in the sideboard and stays out of the match
        if (copy.has(DeckSection.Sideboard)) {
            copy.get(DeckSection.Sideboard).clear();
        }
        CardPool commanders = copy.get(DeckSection.Commander);
        if (commanders != null && !commanders.isEmpty()) {
            for (java.util.Map.Entry<PaperCard, Integer> e : commanders) {
                if (!RogueOwnPath.isPathCard(e.getKey())) {
                    copy.getMain().add(e.getKey(), e.getValue());
                }
            }
            commanders.clear();
        }
        return copy;
    }
}
