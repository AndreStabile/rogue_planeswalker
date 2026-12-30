package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.card.ColorSet;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.GameRules;
import forge.game.GameType;
import forge.game.Match;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.gamemodes.limited.DraftRankCache;
import forge.gamemodes.rogue.effect.AetherEffect;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.EndlessMode;
import forge.gamemodes.rogue.effect.StandardCurse;
import forge.item.PaperCard;
import forge.model.FModel;
import forge.player.GamePlayerUtil;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI-vs-AI simulations of Rogue Standard. They do nothing unless a system property asks for them,
 * so the normal test run stays fast.
 *
 * <ul>
 *   <li>{@code -Drogue.sim.matches=N}: N single matches of each character against each opponent,
 *   with the starter deck and full Vigor (the balance table of the LEIA-ME).</li>
 *   <li>{@code -Drogue.sim.runs=N}: N whole runs per character: 9 battles over 3 acts, Vigor carried
 *   between battles, a stolen card after each win, boosters bought at the shop and a curse on each boss.</li>
 * </ul>
 * Filters: {@code -Drogue.sim.chars=ajani,liliana} (start of the character's name) and
 * {@code -Drogue.sim.types=BOSS} (opponent types, matches only). {@code -Drogue.sim.seed} changes the seed.
 * {@code -Drogue.sim.endless=N} plays the matches at Endless Level N (loop N after a won run).
 * {@code -Drogue.sim.vigor=N} starts the single matches with Vigor N instead of 20 (Aether upgrades that raise it).
 * {@code -Drogue.sim.aether=true} plays the runs with the three Aetherworks that help most to win, at their
 * top rank (3 fit at once): Zhalfirin Sanctuary, Restoration Chamber and Continuum Engine (one revive that
 * replays the lost battle).
 * Every line of the report starts with ROGUE-SIM, so it can be pulled out of the surefire output with grep.
 */
public class RogueStandardSimulation extends AITest {

    @AfterMethod
    public void tearDown() {
        RogueStandard.setActive(false);
    }

    /** Result of one simulated match, from the hero's side. */
    record MatchResult(String outcome, int heroLife, int spells, int creatureTypes, int turns) {
        boolean won() {
            return "win".equals(outcome);
        }
    }

    // ------------------------------------------------------------------ single matches

    @Test
    public void simulateMatches() {
        int games = Integer.getInteger("rogue.sim.matches", 0);
        if (games <= 0) {
            return;
        }
        Random rnd = setUp();
        int endless = Integer.getInteger("rogue.sim.endless", 0);
        int vigor = Integer.getInteger("rogue.sim.vigor", 20);
        Set<String> types = filter("rogue.sim.types");
        List<RoguePlanebound> opponents = planebounds().stream()
            .filter(pb -> types.isEmpty() || types.contains(pb.type().name().toLowerCase(Locale.ROOT)))
            .toList();
        StringBuilder report = new StringBuilder();
        Map<String, int[]> byCharType = new TreeMap<>(); // wins, losses, draws
        for (RogueDeck c : characters()) {
            for (RoguePlanebound pb : opponents) {
                for (int g = 0; g < games; g++) {
                    StandardCurse curse = pb.type() == RoguePlaneboundType.BOSS && !Boolean.getBoolean("rogue.sim.noCurses")
                        ? StandardCurse.values()[rnd.nextInt(StandardCurse.values().length)] : null;
                    MatchResult r = play(c, RogueStandard.toMatchDeck(c.getStartDeck()), vigor, pb, curse, endless, rnd);
                    report.append(String.format("ROGUE-SIM match | %s | %s | %s%s | %s | life %d | turns %d%n",
                        name(c), pb.planeboundName(), pb.type(), curse == null ? "" : " / " + curse.getDisplayName(),
                        r.outcome(), r.heroLife(), r.turns()));
                    count(byCharType, name(c) + " | " + pb.type(), r);
                    count(byCharType, name(c) + " | ALL", r);
                    count(byCharType, "ALL | " + pb.type(), r);
                }
            }
        }
        report.append("ROGUE-SIM matches summary (Endless Level " + endless + "): character | opponent type | W-L-D | hero win %\n");
        byCharType.forEach((k, t) -> report.append(String.format("ROGUE-SIM total | %s | %d-%d-%d | %.0f%%%n",
            k, t[0], t[1], t[2], 100.0 * t[0] / Math.max(1, t[0] + t[1] + t[2]))));
        System.out.println(report);
        reportChallenges();
    }

    /** -Drogue.sim.ranks=true: draft rank of each starter card and the best mono-color commons/uncommons left out. */
    @Test
    public void listRanks() {
        if (!Boolean.getBoolean("rogue.sim.ranks")) {
            return;
        }
        RogueStandard.setActive(true);
        Map<String, PaperCard> pool = new TreeMap<>();
        for (PaperCard pc : FModel.getMagicDb().getCommonCards().getAllCards(FModel.getFormats().getStandard().getFilterPrinted())) {
            if (RogueStandard.isLegal(pc) && !pc.getRules().isCustom()) pool.putIfAbsent(pc.getName(), pc);
        }
        for (RogueDeck c : characters()) {
            ColorSet colors = deckColors(c.getStartDeck());
            Set<String> in = new HashSet<>();
            double sum = 0; int n = 0;
            for (PaperCard pc : RogueStandard.toMatchDeck(c.getStartDeck()).getMain().toFlatList()) {
                if (pc.getRules().getType().isLand() || !in.add(pc.getName())) continue;
                System.out.printf("ROGUE-SIM rank | %s | in deck | %s | mv%d | %.3f%n", name(c), pc.getName(),
                    pc.getRules().getManaCost().getCMC(), rank(pc));
                sum += rank(pc); n++;
            }
            System.out.printf("ROGUE-SIM rank | %s | average | %.3f%n", name(c), sum / n);
            pool.values().stream().filter(pc -> !pc.getRules().getType().isLand() && !in.contains(pc.getName()))
                .filter(pc -> pc.getRules().getColor().equals(colors))
                .filter(pc -> pc.getRarity() == forge.card.CardRarity.Common || pc.getRarity() == forge.card.CardRarity.Uncommon)
                .sorted(Comparator.comparingDouble(RogueStandardSimulation::rank)).limit(20)
                .forEach(pc -> System.out.printf("ROGUE-SIM rank | %s | candidate | %s|%s | %s | mv%d | %.3f | %s%n", name(c), pc.getName(),
                    pc.getEdition(), pc.getRarity().name().charAt(0), pc.getRules().getManaCost().getCMC(), rank(pc),
                    String.valueOf(pc.getRules().getOracleText()).replace("\n", " ").replace("\r", "")));
        }
    }

    // ------------------------------------------------------------------ whole runs

    @Test
    public void simulateRuns() {
        int runs = Integer.getInteger("rogue.sim.runs", 0);
        if (runs <= 0) {
            return;
        }
        Random rnd = setUp();
        List<RoguePlanebound> all = planebounds();
        StringBuilder report = new StringBuilder();
        Map<String, int[]> byCharType = new TreeMap<>();
        Map<String, int[]> runTotals = new TreeMap<>(); // runs, completed, battles won, vigor deaths
        Map<Integer, Integer> endedAt = new TreeMap<>(); // battle number where a run ended (10 = completed)
        for (RogueDeck c : characters()) {
            ColorSet colors = deckColors(c.getStartDeck());
            // Aether at its best (3 active, top rank), with Rogue Standard's values
            boolean aether = Boolean.getBoolean("rogue.sim.aether");
            RogueRun probe = new RogueRun(c);
            int maxVigor = 20 + (aether ? AetherEffect.ZHALFIRIN_SANCTUARY.getValueAtRank(probe, 4) : 0);
            int winHeal = aether ? AetherEffect.RESTORATION_CHAMBER.getValueAtRank(probe, 4) : 0;
            int reviveVigor = aether ? AetherEffect.CONTINUUM_ENGINE.getValueAtRank(probe, 3) : 0;
            for (int run = 0; run < runs; run++) {
                Deck deck = RogueStandard.toMatchDeck(c.getStartDeck());
                int vigor = maxVigor;
                boolean reviveLeft = reviveVigor > 0;
                int coins = RogueStandard.STARTING_COINS;
                int battle = 0;
                int basicsAdded = 0;
                String end = "completed";
                StringBuilder path = new StringBuilder();
                runLoop:
                for (int act = 0; act < 3; act++) {
                    List<RoguePlanebound> normals = ofAct(all, act, RoguePlaneboundType.NORMAL);
                    List<RoguePlanebound> elites = ofAct(all, act, RoguePlaneboundType.ELITE);
                    Collections.shuffle(normals, rnd);
                    // battle 1 of the act: one of three normals; battle 2: two normals and an elite
                    RoguePlanebound first = normals.get(0);
                    List<RoguePlanebound> second = new ArrayList<>(List.of(normals.get(1), normals.get(2),
                        elites.get(rnd.nextInt(elites.size()))));
                    List<RoguePlanebound> order = new ArrayList<>();
                    order.add(first);
                    order.add(second.get(rnd.nextInt(second.size())));
                    order.add(ofAct(all, act, RoguePlaneboundType.BOSS).get(0));
                    for (int i = 0; i < order.size(); i++) {
                        RoguePlanebound pb = order.get(i);
                        if (pb.type() == RoguePlaneboundType.BOSS) {
                            coins = shop(deck, colors, coins, rnd, path);
                        }
                        battle++;
                        basicsAdded += fillToMinimum(deck, colors, RogueStandard.minimumDeckSize(battle));
                        StandardCurse curse = pb.type() == RoguePlaneboundType.BOSS
                            ? StandardCurse.values()[rnd.nextInt(StandardCurse.values().length)] : null;
                        MatchResult r = play(c, deck, vigor, pb, curse, 0, rnd);
                        count(byCharType, name(c) + " | " + pb.type(), r);
                        count(byCharType, "ALL | " + pb.type(), r);
                        path.append(String.format(" %d:%s(%s)=%s", battle, pb.type().name().charAt(0), vigor, r.outcome()));
                        if (!r.won() && reviveLeft) {
                            // Continuum Engine: the run goes on at its Vigor and the battle is played again
                            reviveLeft = false;
                            vigor = reviveVigor;
                            path.append(" revive");
                            r = play(c, deck, vigor, pb, curse, 0, rnd);
                            count(byCharType, name(c) + " | " + pb.type(), r);
                            count(byCharType, "ALL | " + pb.type(), r);
                            path.append(String.format(" %d:%s(%s)=%s", battle, pb.type().name().charAt(0), vigor, r.outcome()));
                        }
                        if (!r.won()) {
                            end = "lost to " + pb.planeboundName() + " (" + pb.type() + (curse == null ? "" : ", " + curse.getDisplayName()) + ")";
                            break runLoop;
                        }
                        vigor -= RogueStandard.vigorLoss(RogueStandard.startingLife(vigor), r.heroLife());
                        if (vigor <= 0) {
                            end = "Vigor 0 after beating " + pb.planeboundName();
                            runTotals.computeIfAbsent(name(c), k -> new int[4])[3]++;
                            break runLoop;
                        }
                        boolean last = battle == 9;
                        if (!last) {
                            vigor = Math.min(maxVigor, vigor + RogueStandard.victoryHeal(pb.type()) + winHeal);
                        }
                        coins += RogueStandard.victoryCoins(r.spells(), r.creatureTypes(), r.turns(),
                            pb.type() == RoguePlaneboundType.BOSS);
                        coins = steal(deck, colors, pb, coins, rnd, path);
                    }
                }
                int[] t = runTotals.computeIfAbsent(name(c), k -> new int[4]);
                t[0]++;
                boolean completed = "completed".equals(end);
                int won = completed ? 9 : battle - (end.startsWith("lost") ? 1 : 0);
                if (completed) t[1]++;
                t[2] += won;
                endedAt.merge(completed ? 10 : battle, 1, Integer::sum);
                report.append(String.format("ROGUE-SIM run | %s | %s | battles won %d | Vigor %d | coins %d | deck %d (%d basics added) |%s%n",
                    name(c), end, won, Math.max(0, vigor), coins, deck.getMain().countAll(), basicsAdded, path));
            }
        }
        report.append("ROGUE-SIM runs summary: character | runs | completed | average battles won | ended by Vigor 0\n");
        int[] sum = new int[4];
        runTotals.forEach((k, t) -> {
            report.append(String.format("ROGUE-SIM runs | %s | %d | %d (%.0f%%) | %.1f | %d%n", k, t[0], t[1],
                100.0 * t[1] / t[0], t[2] / (double) t[0], t[3]));
            for (int i = 0; i < 4; i++) sum[i] += t[i];
        });
        report.append(String.format("ROGUE-SIM runs | ALL | %d | %d (%.1f%%) | %.1f | %d%n", sum[0], sum[1],
            100.0 * sum[1] / Math.max(1, sum[0]), sum[2] / (double) Math.max(1, sum[0]), sum[3]));
        endedAt.forEach((b, n) -> report.append(String.format("ROGUE-SIM ended at | %s | %d%n",
            b == 10 ? "completed" : "battle " + b, n)));
        report.append("ROGUE-SIM matches inside runs: character | opponent type | W-L-D | hero win %\n");
        byCharType.forEach((k, t) -> report.append(String.format("ROGUE-SIM in-run | %s | %d-%d-%d | %.0f%%%n",
            k, t[0], t[1], t[2], 100.0 * t[0] / Math.max(1, t[0] + t[1] + t[2]))));
        System.out.println(report);
    }

    /**
     * Whole runs on the tower map (26/12/2026): the real generated map, climbed by a player who picks the next stop
     * at random among those its climb allows, except that it goes to a rest when one is open and its Vigor is under
     * half. Rests heal all the Vigor, shops buy boosters as in simulateRuns; events and treasures are walked past
     * (their gains are not modeled, so this errs on the hard side).
     */
    @Test
    public void simulateTowerRuns() {
        int runs = Integer.getInteger("rogue.sim.towerruns", 0);
        if (runs <= 0) {
            return;
        }
        Random rnd = setUp();
        StringBuilder report = new StringBuilder();
        Map<String, int[]> byCharType = new TreeMap<>();
        Map<String, int[]> runTotals = new TreeMap<>(); // runs, completed, battles won, vigor deaths, stops, rests, shops
        Map<String, Integer> endedAct = new TreeMap<>();
        for (RogueDeck c : characters()) {
            ColorSet colors = deckColors(c.getStartDeck());
            for (int r = 0; r < runs; r++) {
                forge.gamemodes.rogue.RogueRun run = new forge.gamemodes.rogue.RogueRun(c);
                forge.gamemodes.rogue.path.RoguePathGenerator.generateStandardPath(run, rnd.nextLong());
                forge.gamemodes.rogue.path.RoguePath map = run.getPath();
                Deck deck = RogueStandard.toMatchDeck(c.getStartDeck());
                int maxVigor = 20;
                int vigor = maxVigor;
                int coins = RogueStandard.STARTING_COINS;
                int won = 0;
                int[] t = runTotals.computeIfAbsent(name(c), k -> new int[7]);
                String end = "completed";
                StringBuilder path = new StringBuilder();
                List<forge.gamemodes.rogue.path.RoguePathNode> choices = new ArrayList<>(map.getNodesInRow(0));
                forge.gamemodes.rogue.path.RoguePathNode node = null;
                while (!choices.isEmpty()) {
                    final int v = vigor;
                    forge.gamemodes.rogue.path.RoguePathNode rest = choices.stream()
                        .filter(n -> n instanceof forge.gamemodes.rogue.path.NodeSanctum && v * 2 < maxVigor)
                        .findFirst().orElse(null);
                    node = rest != null ? rest : choices.get(rnd.nextInt(choices.size()));
                    t[4]++;
                    if (node instanceof forge.gamemodes.rogue.path.NodePlanebound battle) {
                        RoguePlanebound pb = battle.getRoguePlanebound();
                        int number = map.getDifficultyBattle(node.getRowIndex());
                        fillToMinimum(deck, colors, RogueStandard.minimumDeckSize(number));
                        StandardCurse curse = battle.getBossCurse() == null ? null : StandardCurse.fromId(battle.getBossCurse());
                        MatchResult m = play(c, deck, vigor, pb, curse, 0, rnd);
                        count(byCharType, name(c) + " | " + pb.type(), m);
                        count(byCharType, "ALL | " + pb.type(), m);
                        path.append(String.format(" %s(%d)=%s", pb.type().name().charAt(0), vigor, m.outcome()));
                        if (!m.won()) {
                            end = "lost to " + pb.planeboundName() + " (" + pb.type() + ")";
                            break;
                        }
                        won++;
                        vigor -= RogueStandard.vigorLoss(RogueStandard.startingLife(vigor), m.heroLife());
                        if (vigor <= 0) {
                            end = "Vigor 0";
                            t[3]++;
                            break;
                        }
                        vigor = Math.min(maxVigor, vigor + RogueStandard.victoryHeal(pb.type()));
                        coins += RogueStandard.victoryCoins(m.spells(), m.creatureTypes(), m.turns(),
                            pb.type() == RoguePlaneboundType.BOSS);
                        coins = steal(deck, colors, pb, coins, rnd, path);
                    } else if (node instanceof forge.gamemodes.rogue.path.NodeSanctum) {
                        t[5]++;
                        vigor = maxVigor;
                        path.append(" rest");
                    } else if (node instanceof forge.gamemodes.rogue.path.NodeBazaar) {
                        t[6]++;
                        coins = shop(deck, colors, coins, rnd, path);
                    } else {
                        path.append(' ').append(node.getType().name().toLowerCase(Locale.ROOT));
                    }
                    List<Integer> trail = map.getTrail(node);
                    List<forge.gamemodes.rogue.path.RoguePathNode> next = map.getNodesInRow(node.getRowIndex() + 1);
                    choices = trail == null ? new ArrayList<>(next) : next.stream()
                        .filter(n -> trail.contains(n.getColumnIndex())).collect(Collectors.toCollection(ArrayList::new));
                }
                t[0]++;
                boolean completed = "completed".equals(end);
                if (completed) t[1]++;
                t[2] += won;
                endedAct.merge(completed ? "completed" : "act " + (map.actOfRow(node.getRowIndex()) + 1)
                    + " floor " + (map.floorOfRow(node.getRowIndex()) + 1), 1, Integer::sum);
                report.append(String.format("ROGUE-SIM tower | %s | %s | battles won %d | Vigor %d | coins %d | deck %d |%s%n",
                    name(c), end, won, Math.max(0, vigor), coins, deck.getMain().countAll(), path));
            }
        }
        report.append("ROGUE-SIM tower summary: character | runs | completed | battles won | Vigor 0 | stops | rests | shops\n");
        runTotals.forEach((k, t) -> report.append(String.format("ROGUE-SIM towerruns | %s | %d | %d (%.0f%%) | %.1f | %d | %.1f | %.1f | %.1f%n",
            k, t[0], t[1], 100.0 * t[1] / t[0], t[2] / (double) t[0], t[3], t[4] / (double) t[0], t[5] / (double) t[0],
            t[6] / (double) t[0])));
        endedAct.forEach((k, n) -> report.append(String.format("ROGUE-SIM tower ended | %s | %d%n", k, n)));
        byCharType.forEach((k, t) -> report.append(String.format("ROGUE-SIM tower in-run | %s | %d-%d-%d | %.0f%%%n",
            k, t[0], t[1], t[2], 100.0 * t[0] / Math.max(1, t[0] + t[1] + t[2]))));
        System.out.println(report);
    }

    /**
     * -Drogue.sim.endgame=N (30/12/2026): N endgames per character, each fight of rogue.sim.fights ("1,2,3,6") on its own.
     * The player comes from a climb: rogue.sim.battles (12) stolen cards from the opponents of the runs, rogue.sim.relics (6)
     * more relics and rogue.sim.vigor of Vigor.
     */
    @Test
    public void simulateEndgame() {
        int games = Integer.getInteger("rogue.sim.endgame", 0);
        if (games <= 0) {
            return;
        }
        Random rnd = setUp();
        int vigor = Integer.getInteger("rogue.sim.vigor", 20);
        List<RoguePlanebound> all = planebounds();
        Map<String, int[]> totals = new TreeMap<>();
        for (String number : System.getProperty("rogue.sim.fights", "1,2,3,6").split(",")) {
            int fight = Integer.parseInt(number);
            for (RogueDeck c : characters()) {
                ColorSet colors = deckColors(c.getStartDeck());
                for (int g = 0; g < games; g++) {
                    RogueRun run = new RogueRun(c);
                    forge.gamemodes.rogue.path.RoguePathGenerator.generateStandardPath(run, rnd.nextLong());
                    Deck deck = RogueStandard.toMatchDeck(c.getStartDeck());
                    for (int i = 0; i < Integer.getInteger("rogue.sim.battles", 12); i++) {
                        steal(deck, colors, all.get(rnd.nextInt(all.size())), 0, rnd, new StringBuilder());
                    }
                    fillToMinimum(deck, colors, RogueStandard.minimumDeckSize(RogueEndgame.DIFFICULTY_BATTLE));
                    List<String> own = new ArrayList<>(RogueEndgame.extraRelics(run));
                    Collections.shuffle(own, rnd);
                    RoguePlanebound pb = RogueEndgame.opponent(run, fight);
                    StandardCurse curse = RogueEndgame.isRunBoss(fight) ? StandardCurse.pick(1, rnd).get(0) : null;
                    MatchResult m = play(c, deck, vigor, pb, curse, 0, new Endgame(RogueEndgame.life(fight),
                        RogueEndgame.relics(run, pb, fight), own.subList(0, Integer.getInteger("rogue.sim.relics", 6))), rnd);
                    count(totals, String.format("fight %02d | ALL", fight), m);
                    count(totals, String.format("fight %02d | %s", fight, name(c)), m);
                }
            }
        }
        StringBuilder report = new StringBuilder("ROGUE-SIM endgame: fight | character | W-L-D | hero win %\n");
        totals.forEach((k, t) -> report.append(String.format("ROGUE-SIM endgame | %s | %d-%d-%d | %.0f%%%n",
            k, t[0], t[1], t[2], 100.0 * t[0] / Math.max(1, t[0] + t[1] + t[2]))));
        System.out.println(report);
    }

    // ------------------------------------------------------------------ duels and challenges

    /**
     * -Drogue.sim.duels=N: every character of rogue.sim.chars duels each planeswalker to free (rogue.sim.rivals) N times in
     * act rogue.sim.act (1 to 3). Also how often each battle challenge is done in the battles won, whatever the opponent.
     */
    @Test
    public void simulateDuels() {
        int games = Integer.getInteger("rogue.sim.duels", 0);
        if (games <= 0) {
            return;
        }
        Random rnd = setUp();
        int act = Integer.getInteger("rogue.sim.act", 1) - 1;
        Set<String> wanted = filter("rogue.sim.rivals");
        List<RogueDeck> rivals = RogueConfig.loadRogueDecks().stream().filter(d -> d.getChallenge() != null)
            .filter(d -> wanted.isEmpty() || wanted.stream().anyMatch(f -> name(d).toLowerCase(Locale.ROOT).startsWith(f))).toList();
        Map<String, int[]> totals = new TreeMap<>();
        for (RogueDeck c : characters()) {
            for (RogueDeck rival : rivals) {
                for (int g = 0; g < games; g++) {
                    MatchResult r = play(c, RogueStandard.toMatchDeck(c.getStartDeck()), 20, RogueDuels.opponent(rival, act), null, 0, rnd);
                    count(totals, "RIVAL " + name(rival), r);
                    count(totals, "HERO " + name(c), r);
                    count(totals, "ALL", r);
                }
            }
        }
        StringBuilder report = new StringBuilder();
        totals.forEach((k, t) -> report.append(String.format("ROGUE-SIM duel | %s | %d-%d-%d | %.0f%%%n",
            k, t[0], t[1], t[2], 100.0 * t[0] / Math.max(1, t[0] + t[1] + t[2]))));
        System.out.println(report);
        reportChallenges();
    }

    /** Per character and challenge: battles won that did it, and battles won. */
    private static final Map<String, int[]> CHALLENGES = new TreeMap<>();

    private static void reportChallenges() {
        StringBuilder report = new StringBuilder();
        CHALLENGES.forEach((k, t) -> report.append(String.format("ROGUE-SIM challenge | %s | %d/%d | %.0f%%%n", k, t[0], t[1], 100.0 * t[0] / t[1])));
        System.out.println(report);
    }

    private static void readChallenges(RogueDeck c, RogueBattleTally tally) {
        for (RogueConfig.CommanderUnlock unlock : RogueConfig.getCommanderUnlocks()) {
            if (unlock.challenge() == null || unlock.challenge().kind().ofRun()) {
                continue;
            }
            int[] t = CHALLENGES.computeIfAbsent(String.format("%02d %s %s | %s", unlock.order(), RogueFaces.shortName(unlock.commanderName()),
                unlock.challenge(), name(c)), k -> new int[2]);
            t[1]++;
            if (unlock.challenge().metInBattle(tally, RoguePlaneboundType.BOSS)) {
                t[0]++;
            }
        }
    }

    // ------------------------------------------------------------------ run policy of the simulated player

    /** Shop before the boss: up to the two boosters of the stock, keeping the best-ranked cards of the deck's colors. */
    private static int shop(Deck deck, ColorSet colors, int coins, Random rnd, StringBuilder path) {
        for (int b = 0; b < 2 && coins >= RogueStandard.BOOSTER_PRICE; b++) {
            String set = RogueStandard.BOOSTER_SETS.get(rnd.nextInt(RogueStandard.BOOSTER_SETS.size()));
            List<PaperCard> keep = playable(RogueStandard.openBooster(set), deck, colors);
            if (keep.isEmpty()) {
                continue;
            }
            coins -= RogueStandard.BOOSTER_PRICE;
            List<PaperCard> taken = keep.subList(0, Math.min(3, keep.size()));
            taken.forEach(pc -> deck.getMain().add(pc));
            path.append(" shop:").append(set).append("+").append(taken.size());
        }
        return coins;
    }

    /** Takes the best-ranked card of the deck's colors among the options; one reroll for 15 if none fits. */
    private static int steal(Deck deck, ColorSet colors, RoguePlanebound pb, int coins, Random rnd, StringBuilder path) {
        int count = pb.type() == RoguePlaneboundType.NORMAL ? 3 : 5;
        for (int attempt = 0; attempt < 2; attempt++) {
            List<PaperCard> options = stealOptions(pb, count, rnd);
            List<PaperCard> fit = playable(options, deck, colors);
            if (!fit.isEmpty()) {
                deck.getMain().add(fit.get(0));
                return coins;
            }
            if (coins < RogueStandard.STEAL_REROLL_COST) {
                break;
            }
            coins -= RogueStandard.STEAL_REROLL_COST;
            path.append(" reroll");
        }
        return coins;
    }

    private static List<PaperCard> stealOptions(RoguePlanebound pb, int count, Random rnd) {
        Map<String, PaperCard> distinct = new LinkedHashMap<>();
        for (PaperCard pc : RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb)).getMain().toFlatList()) {
            if (!pc.getRules().getType().isBasicLand() && RogueStandard.isLegal(pc)) {
                distinct.putIfAbsent(pc.getName(), pc);
            }
        }
        List<PaperCard> options = new ArrayList<>(distinct.values());
        Collections.shuffle(options, rnd);
        return options.subList(0, Math.min(count, options.size()));
    }

    /** Nonland cards castable with the deck's colors, best draft rank first, under the 4-copy limit. */
    private static List<PaperCard> playable(List<PaperCard> cards, Deck deck, ColorSet colors) {
        return cards.stream()
            .filter(pc -> !pc.getRules().getType().isLand())
            .filter(pc -> colors.containsAllColorsFrom(pc.getRules().getColorIdentity().getColor()))
            .filter(pc -> deck.getMain().toFlatList().stream().filter(x -> x.getName().equals(pc.getName())).count() < 4)
            .sorted(Comparator.comparingDouble(RogueStandardSimulation::rank))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    /** Basics of the deck's color until the act's minimum (30, 35, 40) is reached. */
    private static int fillToMinimum(Deck deck, ColorSet colors, int minimum) {
        int added = 0;
        String basic = colors.hasWhite() ? "Plains" : colors.hasBlue() ? "Island" : colors.hasBlack() ? "Swamp"
            : colors.hasRed() ? "Mountain" : "Forest";
        while (deck.getMain().countAll() < minimum) {
            deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard(basic, "FDN"));
            added++;
        }
        return added;
    }

    // ------------------------------------------------------------------ one match

    /** An opponent of the endgame, and the relics the climb left the player with. */
    private record Endgame(int life, List<String> relics, List<String> heroRelics) { }

    private static MatchResult play(RogueDeck c, Deck heroDeck, int vigor, RoguePlanebound pb, StandardCurse curse,
                                    int endless, Random rnd) {
        return play(c, heroDeck, vigor, pb, curse, endless, null, rnd);
    }

    private static MatchResult play(RogueDeck c, Deck heroDeck, int vigor, RoguePlanebound pb, StandardCurse curse,
                                    int endless, Endgame endgame, Random rnd) {
        RegisteredPlayer hero = new RegisteredPlayer(new Deck(heroDeck));
        hero.setStartingLife(RogueStandard.startingLife(vigor));
        hero.setPlayer(GamePlayerUtil.createAiPlayer("Hero", 0));
        hero.addExtraCardsInCommandZone(List.of(RogueStandard.powerPlay()));
        RegisteredPlayer villain = new RegisteredPlayer(RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb)));
        // the opponent's act comes from its deck (minRow 0, 3 or 6), as on the map
        villain.setStartingLife(endgame != null ? endgame.life() : RogueStandard.opponentStartingLife(pb.minRow() / 3 * 3 + 1, pb.type())
            + EndlessMode.getLifeBonus(endless) + (pb.hasGeneratedDeck() ? RogueDuels.EXTRA_LIFE : 0));
        villain.setPlayer(GamePlayerUtil.createAiPlayer("Villain", 1));
        RogueStandard.addOpponentRelics(endgame != null ? endgame.relics() : pb.hasGeneratedDeck() ? RogueDuels.relics(pb.planeboundName())
            : RogueConfig.loadPlaneboundRelics(pb), villain);
        if (c.getStartingRelic() != null) {
            ChestEffect.fromId(c.getStartingRelic()).onMatchStart(hero, villain, null);
        }
        if (endgame != null) {
            endgame.heroRelics().forEach(id -> ChestEffect.fromId(id).onMatchStart(hero, villain, null));
        }
        if (endless > 0) {
            EndlessMode.applyToMatch(hero, villain, endless);
        }
        if (curse != null) {
            curse.apply(hero, villain, null, rnd);
        }
        GameRules rules = new GameRules(GameType.RogueCommander);
        rules.setGamesPerMatch(1);
        rules.setSimTimeout(90);
        Match match = new Match(rules, List.of(hero, villain), "RogueSim");
        Game game = match.createGame();
        game.setNoGUIUser();
        RogueBattleTally tally = new RogueBattleTally(vigor, false, false);
        tally.watch(game, p -> "Hero".equals(p.getName()));
        try {
            forge.view.TimeLimitedCodeBlock.runWithTimeout(() -> match.startGame(game), 90,
                java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            // timeout: counted as a draw below, which ends a run like a loss
        }
        int life = 0, spells = 0, turns = 99;
        Set<String> types = new HashSet<>();
        for (Player p : game.getRegisteredPlayers()) {
            if ("Hero".equals(p.getName())) {
                life = p.getLife();
                spells = p.getSpellsCastThisGame();
                turns = p.getTurn();
                for (forge.game.card.Card card : p.getCardsIn(List.of(ZoneType.Battlefield, ZoneType.Graveyard))) {
                    if (card.isCreature() && card.getOwner() == p && !card.isToken()) {
                        types.addAll(card.getType().getCreatureTypes());
                    }
                }
            }
        }
        forge.game.GameOutcome outcome = game.getOutcome();
        String result = outcome == null || outcome.isDraw() ? "draw"
            : "Hero".equals(outcome.getWinningLobbyPlayer().getName()) ? "win" : "loss";
        if ("win".equals(result)) {
            readChallenges(c, tally);
        }
        return new MatchResult(result, life, spells, types.size(), turns);
    }

    // ------------------------------------------------------------------ helpers

    private static Random setUp() {
        MyRandom.getRandom().setSeed(Long.getLong("rogue.sim.seed", 20261209L));
        RogueStandard.setActive(true);
        return MyRandom.getRandom();
    }

    private static List<RogueDeck> characters() {
        Set<String> chars = filter("rogue.sim.chars");
        return RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard)
            .filter(d -> chars.isEmpty() || chars.stream().anyMatch(f -> name(d).toLowerCase(Locale.ROOT).startsWith(f)))
            .sorted(Comparator.comparing(RogueDeck::getName)).toList();
    }

    private static List<RoguePlanebound> planebounds() {
        return RogueConfig.loadPlanebounds().stream().sorted(Comparator.comparing(RoguePlanebound::deckPath)).toList();
    }

    private static List<RoguePlanebound> ofAct(List<RoguePlanebound> all, int act, RoguePlaneboundType type) {
        return all.stream().filter(pb -> pb.type() == type && pb.minRow() / 3 == act)
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private static Set<String> filter(String property) {
        String v = System.getProperty(property, "").trim().toLowerCase(Locale.ROOT);
        return v.isEmpty() ? Set.of() : new HashSet<>(Arrays.asList(v.split("\\s*,\\s*")));
    }

    private static String name(RogueDeck c) {
        String n = c.getCommanderCardName();
        return n.startsWith("The Theorist") ? "Jace" : n.split(",")[0];
    }

    private static ColorSet deckColors(Deck deck) {
        byte mask = 0;
        for (PaperCard pc : RogueStandard.toMatchDeck(deck).getMain().toFlatList()) {
            mask |= pc.getRules().getColor().getColor();
        }
        return ColorSet.fromMask(mask);
    }

    private static double rank(PaperCard pc) {
        Double r = DraftRankCache.getRanking(pc.getName(), pc.getEdition());
        return r == null ? 0.75 : r;
    }

    private static void count(Map<String, int[]> totals, String key, MatchResult r) {
        int[] t = totals.computeIfAbsent(key, k -> new int[3]);
        t[r.won() ? 0 : "loss".equals(r.outcome()) ? 1 : 2]++;
    }
}
