package forge.gamemodes.rogue;

import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.StandardCurse;
import forge.gamemodes.rogue.path.NodeBazaar;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.NodeSanctum;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Rogue Planeswalker's endgame (André, 30/12/2026): once the final boss falls, the player may face one boss after another, for as
 * long as the Vigor lasts. The opponents are the legendary creatures that guard a run, its elites, and every third one is a run's
 * boss. Each fight adds 10 life and one more relic to the opponent. The planeswalkers who wait for a duel come first, then the choice between a shop
 * and a rest, then the boss.
 *
 * <p>Everything is drawn from the seed of the run, so that the boss the player is told about is the one who comes.</p>
 */
public final class RogueEndgame {
    /** Life each fight adds to the opponent's, over a run's final boss. */
    public static final int LIFE_STEP = 10;
    /** Every this many fights, a run's boss. */
    public static final int RUN_BOSS_EVERY = 3;
    /** The relics of a run's boss: what every opponent here has before the extra ones. */
    public static final int BASE_RELICS = 3;
    /** The battle number the difficulty rules read here: the third act's. */
    public static final int DIFFICULTY_BATTLE = 7;

    /** Relics an opponent makes use of with any deck. The first ones the opponent gets alternate between the two lists. */
    private static final List<String> LIGHT = List.of(
        "std_relic_shard_of_the_blackblade", "std_relic_fragment_of_the_celestus", "std_relic_mardu_war_drum", "std_relic_serras_aegis",
        "std_relic_kor_hedge_charm", "std_relic_watch_of_the_thraben_gate", "std_relic_gaeas_lifeseed", "std_relic_lens_of_meletis",
        "std_relic_page_of_tamiyos_journal", "std_relic_boros_battle_standard", "std_relic_akroan_medal_of_valor",
        "std_relic_yavimaya_seedpod", "std_relic_orzhov_debt_ledger", "std_relic_neo_bone_rattle", "std_relic_neo_copper_ring",
        "std_relic_neo_hunters_charm", "std_relic_neo_lucky_coin", "std_relic_neo_pilgrims_chalice", "std_relic_neo_recruiters_pennant",
        "std_relic_neo_sharpened_fang", "std_relic_neo_smiths_blessing", "std_relic_neo_stampede_idol", "std_relic_neo_swiftfoot_anklet",
        "std_relic_neo_vanguards_gauntlet", "std_relic_neo_wanderers_compass", "std_relic_neo_whetstone_sigil",
        "std_relic_neo_mossgrown_sigil", "std_relic_neo_warden_seal");
    private static final List<String> STRONG = List.of(
        "std_relic_neo_ascendant_geode", "std_relic_neo_banner_of_legions", "std_relic_neo_berserkers_mask", "std_relic_neo_crown_of_ascent",
        "std_relic_neo_ember_totem", "std_relic_neo_font_of_souls", "std_relic_neo_hourglass_of_kings", "std_relic_neo_kindling_blade",
        "std_relic_neo_oracle_lens", "std_relic_neo_phoenix_heart", "std_relic_neo_chalice_of_ages", "std_relic_neo_serpent_coil",
        "std_relic_neo_stoneheart_idol", "std_relic_neo_sunlit_aegis", "std_relic_neo_titans_grasp", "std_relic_neo_warlords_standard",
        "std_relic_neo_whispering_debt", "std_relic_neo_widows_toll", "std_relic_neo_windrider_cloak", "std_relic_neo_wellspring_stone",
        "std_relic_neo_pilgrims_ward");
    /** Only after the others. */
    private static final List<String> LEGENDARY = List.of(
        "std_relic_neo_the_infinite_tome", "std_relic_neo_wings_of_the_ascended", "std_relic_neo_crown_of_the_eternal",
        "std_relic_neo_heart_of_the_mountain", "std_relic_neo_aegis_eternal");

    private RogueEndgame() { }

    /** What the player does after the final boss, and after each fight of the endgame. */
    public enum Ending { MENU, NEW_RUN, NEXT_BOSS }

    /** What the player is told before choosing: the fight that would come, and how the endgame goes. */
    public record Offer(int fight, String opponent, boolean runBoss, int life, int relics, int beaten, int record, boolean entering) {
        /** The line under "Face a new boss". */
        public String text() {
            return RogueStandard.message(runBoss ? "lblRogueStdEndgameNextRunBoss" : "lblRogueStdEndgameNextBoss",
                RogueStandard.displayName(opponent), life, relics);
        }

        /** What the question says over its options. */
        public String story() {
            return (entering ? RogueStandard.message("lblRogueStdEndgameStory")
                : RogueStandard.message("lblRogueStdEndgameBeaten", beaten, Math.max(beaten, record)))
                + "\n" + RogueStandard.message("lblRogueStdEndgameEnds");
        }
    }

    /** Whether the run is in its endgame: its tower is behind it. */
    public static boolean isOn(final RogueRun run) {
        return run != null && run.getPath() != null && run.getPath().isEndgame();
    }

    /** Whether the run was won already: whatever happens now, it counts as a victory. */
    public static boolean isTrailWon(final RogueRun run) {
        return run != null && run.getPath() != null && (isOn(run) || run.getEndlessLevel() > 0 || run.isStandard() && run.isRunComplete());
    }

    /** Whether the player owes an answer: the final boss or a boss of the endgame fell, and nothing was chosen yet. */
    public static boolean awaitsChoice(final RogueRun run) {
        return run != null && run.isStandard() && run.getPath() != null && !run.isCustomRun() && run.isRunComplete()
            && !run.isRunWon() && !run.isRunFailed();
    }

    /** The number of the next boss, from 1. */
    public static int nextFight(final RogueRun run) {
        return run.getEndgameWins() + 1;
    }

    public static boolean isRunBoss(final int fight) {
        return fight % RUN_BOSS_EVERY == 0;
    }

    /** The opponent's extra life, over a run's final boss. */
    public static int extraLife(final int fight) {
        return LIFE_STEP * fight;
    }

    public static int life(final int fight) {
        return RogueStandard.opponentStartingLife(DIFFICULTY_BATTLE, RoguePlaneboundType.BOSS) + extraLife(fight);
    }

    /** The Echoes of a fight grow with each run's boss beaten, as the old loops did. */
    public static int echoLoop(final int fight) {
        return (fight + RUN_BOSS_EVERY - 1) / RUN_BOSS_EVERY;
    }

    private static Random random(final RogueRun run, final int salt) {
        // the tower's seed, before the endgame and all through it
        final long seed = (run.getTrail() != null ? run.getTrail() : run.getPath()).getSeed();
        return new Random((seed != 0 ? seed : String.valueOf(run.getName()).hashCode()) * 31 + salt);
    }

    /** Who comes in this fight: nobody comes back before all the others of its kind have come. */
    public static RoguePlanebound opponent(final RogueRun run, final int fight) {
        final boolean runBoss = isRunBoss(fight);
        final RoguePlaneboundType type = runBoss ? RoguePlaneboundType.BOSS : RoguePlaneboundType.ELITE;
        final List<RoguePlanebound> all = RogueConfig.loadPlanebounds().stream().filter(p -> p.type() == type)
            .sorted(Comparator.comparing(RoguePlanebound::deckPath)).collect(Collectors.toCollection(ArrayList::new));
        // the place of this fight among those of its kind, from 0
        final int place = runBoss ? fight / RUN_BOSS_EVERY - 1 : fight - 1 - (fight - 1) / RUN_BOSS_EVERY;
        final int round = place / all.size();
        final List<RoguePlanebound> order = shuffled(run, all, runBoss, round);
        if (round > 0) {
            // the last of a round does not open the next one
            final List<RoguePlanebound> before = shuffled(run, all, runBoss, round - 1);
            if (before.get(before.size() - 1).equals(order.get(0))) {
                Collections.swap(order, 0, order.size() - 1);
            }
        }
        return order.get(place % all.size()).asBoss();
    }

    private static List<RoguePlanebound> shuffled(final RogueRun run, final List<RoguePlanebound> all, final boolean runBoss, final int round) {
        final List<RoguePlanebound> order = new ArrayList<>(all);
        Collections.shuffle(order, random(run, 1000 * round + (runBoss ? 1 : 2)));
        return order;
    }

    /** The relics of the opponent of this fight: its own, and extra ones up to 3 plus one for each fight. */
    public static List<String> relics(final RogueRun run, final RoguePlanebound opponent, final int fight) {
        final List<String> relics = new ArrayList<>(RogueConfig.loadPlaneboundRelics(opponent));
        final int total = Math.max(relics.size(), BASE_RELICS) + fight;
        for (final String id : extraRelics(run)) {
            if (relics.size() >= total) {
                break;
            }
            if (!relics.contains(id)) {
                relics.add(id);
            }
        }
        return relics;
    }

    /** The relics the opponent of this battle brings, whatever kind of battle it is. */
    public static List<String> relicsOf(final NodePlanebound battle) {
        return battle.getRelics() != null ? battle.getRelics()
            : battle.getRival() != null ? RogueDuels.relics(battle.getRival())
            : RogueConfig.loadPlaneboundRelics(battle.getRoguePlanebound());
    }

    /** The extra relics of this run in the order the opponents get them: each fight keeps those of the one before. */
    static List<String> extraRelics(final RogueRun run) {
        final Random rnd = random(run, 7);
        final List<String> light = new ArrayList<>(LIGHT);
        final List<String> strong = new ArrayList<>(STRONG);
        final List<String> legendary = new ArrayList<>(LEGENDARY);
        Collections.shuffle(light, rnd);
        Collections.shuffle(strong, rnd);
        Collections.shuffle(legendary, rnd);
        final List<String> order = new ArrayList<>();
        for (int i = 0; i < Math.max(light.size(), strong.size()); i++) {
            if (i < light.size()) {
                order.add(light.get(i));
            }
            if (i < strong.size()) {
                order.add(strong.get(i));
            }
        }
        order.addAll(legendary);
        order.removeIf(id -> ChestEffect.fromId(id) == null || ChestEffect.fromId(id).getEffectCardReference() == null);
        return order;
    }

    public static Offer offer(final RogueRun run) {
        final int fight = nextFight(run);
        final RoguePlanebound opponent = opponent(run, fight);
        return new Offer(fight, opponent.planeboundName(), isRunBoss(fight), life(fight), relics(run, opponent, fight).size(),
            run.getEndgameWins(), RogueMetaProgress.getInstance().getEndgameRecord(run.getStartingCommanderName()), !isOn(run));
    }

    /**
     * Sets up the next fight: the planeswalkers who wait for a duel, a shop or a rest, then the boss (André, 30/12/2026).
     * Entering the endgame restores all the Vigor, once.
     */
    public static void begin(final RogueRun run) {
        if (!isOn(run)) {
            run.setTrail(run.getPath());
            run.setCurrentLife(run.getMaxLife());
        }
        final int fight = nextFight(run);
        final List<RoguePathNode> nodes = new ArrayList<>();
        int row = 0;
        // the duels stand side by side, and none has to be fought: from their row the shop and the rest can be chosen too (RoguePath)
        final List<NodePlanebound> duels = RogueDuels.endgameDuels(run);
        for (final NodePlanebound duel : duels) {
            nodes.add(at(duel, row, duels.indexOf(duel)));
        }
        if (!duels.isEmpty()) {
            row++;
        }
        // the player takes one of the two, never both
        nodes.add(at(new NodeBazaar(), row, 0));
        nodes.add(at(new NodeSanctum(), row++, 1));
        final RoguePlanebound opponent = opponent(run, fight);
        final NodePlanebound boss = new NodePlanebound(opponent);
        boss.setStartingLifeModification(extraLife(fight));
        boss.setRelics(relics(run, opponent, fight));
        boss.setRevealed(true);
        if (isRunBoss(fight)) {
            boss.setBossCurse(StandardCurse.pick(1, random(run, 50 + fight)).get(0).getId());
        }
        nodes.add(at(boss, row, 0));
        final RoguePath path = new RoguePath(nodes);
        path.setFullyConnected(true);
        path.setEndgameFight(fight);
        run.setPath(path);
        run.setCurrentNodeIndex(0);
    }

    private static RoguePathNode at(final RoguePathNode node, final int row, final int column) {
        node.setRowIndex(row);
        node.setColumnIndex(column);
        return node;
    }

    /** Counts the boss just beaten, and answers whether there was one: a duel does not count. */
    public static boolean bossBeaten(final RogueRun run, final RoguePathNode node) {
        if (!isOn(run) || !(node instanceof NodePlanebound) || RogueDuels.rivalOf(node) != null || run.getEndgameWins() >= run.getPath().getEndgameFight()) {
            return false;
        }
        run.setEndgameWins(run.getPath().getEndgameFight());
        RogueMetaProgress.getInstance().recordEndgame(run.getStartingCommanderName(), run.getEndgameWins());
        return true;
    }
}
