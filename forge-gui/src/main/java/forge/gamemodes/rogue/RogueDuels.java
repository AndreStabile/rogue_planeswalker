package forge.gamemodes.rogue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import forge.deck.Deck;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.flow.RogueStart;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;

/**
 * How a locked planeswalker is freed (André, 28/12/2026): doing the planeswalker's challenge opens a duel, which waits in a
 * stop of its own on the map, and winning the duel frees the planeswalker. Every challenge is open from the first run on, and
 * a run may do any number of them (André, 30/12/2026). Winning a run frees nobody by itself.
 */
public final class RogueDuels {
    /** The floors of an act a duel may take, counted from 0: not the first ones, nor those of the last rest and the boss. */
    private static final int FIRST_FLOOR = 2;
    private static final int LAST_FLOOR = RoguePathGenerator.TOWER_CHOICE_FLOOR - 2;
    /** Duels at most on the map of one act, each on a floor of its own. The others wait for the next run or the endgame. */
    static final int ACT_DUELS = 3;
    /** Challenges done together that the player reads one by one. More than these share a line. */
    private static final int ANNOUNCED = 3;
    /** Duels at most before one boss of the endgame: those that fit side by side on a phone. The others come before the next boss. */
    static final int ENDGAME_DUELS = 3;
    /** Life the rival has beyond an elite of the act: simulated, a starting deck alone is weaker than an elite. */
    static final int EXTRA_LIFE = 5;

    /** OPEN while its challenge can be done, DUEL while the planeswalker waits on the map. */
    public enum State { OPEN, DUEL }

    /** A planeswalker still locked. */
    public record Rival(String name, int order, RogueChallenge challenge, State state) { }

    private RogueDuels() {
    }

    /** Whether the planeswalker with this place in the order is free: its duel was won, or runs freed it before duels came. */
    static boolean isFree(final int order, final RogueMetaProgress progress) {
        int before = 0;
        for (final RogueConfig.CommanderUnlock unlock : RogueConfig.getCommanderUnlocks()) {
            if (unlock.order() > 0 && unlock.order() <= order && progress.hasWonDuel(unlock.commanderName())) {
                if (unlock.order() == order) {
                    return true;
                }
                before++;
            }
        }
        return order - before <= progress.getFreedByRuns();
    }

    /** The starting deck of a planeswalker of the roster, or null when there is none for that card. */
    static RogueDeck deckOf(final String name) {
        for (final RogueDeck deck : RogueStart.roster(false)) {
            if (name.equals(deck.getCommanderCardName())) {
                return deck;
            }
        }
        return null;
    }

    /** What the screen of a freed planeswalker says under its name: what it means, and how many are free. */
    public static String freedText() {
        final int all = RogueStart.roster(false).size();
        return RogueStandard.message("lblRogueStdDuelFreedDetail") + "\n"
            + RogueStandard.message("lblRogueStdFreedCount", all - locked().size(), all);
    }

    /** Every planeswalker still locked, in the order of the roster. */
    public static List<Rival> locked() {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        final List<Rival> rivals = new ArrayList<>();
        if (progress.isDevUnlockAllCommanders()) {
            return rivals;
        }
        final List<RogueConfig.CommanderUnlock> order = new ArrayList<>();
        for (final RogueConfig.CommanderUnlock unlock : RogueConfig.getCommanderUnlocks()) {
            if (unlock.order() > 0 && !isFree(unlock.order(), progress)) {
                order.add(unlock);
            }
        }
        order.sort(java.util.Comparator.comparingInt(RogueConfig.CommanderUnlock::order));
        for (final RogueConfig.CommanderUnlock unlock : order) {
            rivals.add(new Rival(unlock.commanderName(), unlock.order(), unlock.challenge(),
                progress.hasDoneChallenge(unlock.commanderName()) ? State.DUEL : State.OPEN));
        }
        return rivals;
    }

    /** Every planeswalker still locked, those who wait for a duel first. */
    public static List<Rival> active() {
        final List<Rival> rivals = locked();
        rivals.sort(java.util.Comparator.comparing(r -> r.state() != State.DUEL));
        return rivals;
    }

    /** What frees this planeswalker, for the choice of character. */
    static String describe(final int order) {
        final Rival rival = locked().stream().filter(r -> r.order() == order).findFirst().orElse(null);
        if (rival == null) {
            return "";
        }
        return switch (rival.state()) {
            case OPEN -> RogueStandard.message("lblRogueStdChallengeOpen", rival.challenge().text());
            case DUEL -> RogueStandard.message("lblRogueStdChallengeDuel");
        };
    }

    /** What the map says of a planeswalker the player can act on: the challenge, with how far the run is, or where the duel waits. */
    public static String mapLine(final Rival rival, final RogueRun run) {
        if (rival.state() == State.OPEN) {
            final RogueChallenge challenge = rival.challenge();
            return challenge.kind().ofRun() ? challenge.text() + " (" + Math.min(challenge.number(), challenge.runValue(run)) + "/"
                + challenge.number() + ")" : challenge.text();
        }
        final NodePlanebound duel = duelAhead(run, rival.name());
        if (RogueEndgame.isOn(run)) {
            return RogueStandard.message(duel == null ? "lblRogueStdDuelNextBoss" : "lblRogueStdDuelBeforeBoss");
        }
        return duel == null ? RogueStandard.message("lblRogueStdDuelNotHere") : RogueStandard.message("lblRogueStdChallengeDoneOnMap",
            run.getPath().actOfRow(duel.getRowIndex()) + 1, run.getPath().floorOfRow(duel.getRowIndex()) + 1);
    }

    // ---- challenges ----

    /** Marks the open challenges this won battle did, and gives back whose they are. */
    static List<Rival> battleWon(final RogueRun run, final RogueBattleTally tally, final RoguePlaneboundType opponent) {
        return complete(run, challenge -> challenge.metInBattle(tally, opponent));
    }

    /** Marks the open challenges read from the run that it has reached, and gives back whose they are. */
    public static List<Rival> stopDone(final RogueRun run) {
        return complete(run, challenge -> challenge.metInRun(run));
    }

    /** After a stop: the run's challenges are read, the rivals who wait get their place, and the player hears what changed. */
    public static List<RogueSummaryLine> afterStop(final RogueRun run) {
        final List<Rival> done = stopDone(run);
        place(run, forge.util.MyRandom.getRandom());
        return announce(run, done);
    }

    private static List<Rival> complete(final RogueRun run, final Predicate<RogueChallenge> met) {
        final List<Rival> done = new ArrayList<>();
        if (run == null || !run.isStandard() || run.isCustomRun()) {
            return done;
        }
        for (final Rival rival : locked()) {
            if (rival.state() == State.OPEN && met.test(rival.challenge())) {
                RogueMetaProgress.getInstance().recordChallengeDone(rival.name());
                done.add(rival);
            }
        }
        return done;
    }

    /** What the player reads when a challenge is done: whose it is, and where the duel waits. */
    static List<RogueSummaryLine> announce(final RogueRun run, final List<Rival> done) {
        final List<RogueSummaryLine> lines = new ArrayList<>();
        if (done.size() > ANNOUNCED) {
            lines.add(new RogueSummaryLine(forge.localinstance.skin.FSkinProp.ICO_QUEST_STAKES,
                RogueStandard.message("lblRogueStdChallengesDone", done.size()),
                done.stream().map(r -> RogueFaces.shortName(r.name())).collect(Collectors.joining(", ")) + ". "
                    + RogueStandard.message("lblRogueStdChallengesDoneDetail")));
            return lines;
        }
        for (final Rival rival : done) {
            final NodePlanebound duel = duelAhead(run, rival.name());
            lines.add(new RogueSummaryLine(forge.localinstance.skin.FSkinProp.ICO_QUEST_STAKES,
                RogueStandard.message("lblRogueStdChallengeDone", RogueFaces.shortName(rival.name())),
                RogueEndgame.isOn(run) && duel != null ? RogueStandard.message("lblRogueStdDuelBeforeBoss")
                    : duel == null ? RogueStandard.message(run != null && run.getPath() != null && (RogueEndgame.isOn(run)
                        || run.isRunComplete()) ? "lblRogueStdDuelNextBoss" : "lblRogueStdChallengeDoneNextRun")
                    : RogueStandard.message("lblRogueStdChallengeDoneOnMap", run.getPath().actOfRow(duel.getRowIndex()) + 1,
                        run.getPath().floorOfRow(duel.getRowIndex()) + 1)));
        }
        return lines;
    }

    // ---- the duel on the map ----

    /** The rival of this stop, by the name of the planeswalker's card, or null when it is not a duel. */
    public static String rivalOf(final RoguePathNode node) {
        return node instanceof NodePlanebound battle ? battle.getRival() : null;
    }

    /** The planeswalker as an opponent: the starting deck, in the place of an elite of the act. */
    static RoguePlanebound opponent(final RogueDeck deck, final int act) {
        return RoguePlanebound.rival(new Deck(deck.getStartDeck()), deck.getCommanderCardName(), act * 3);
    }

    /** The relics the rival brings to the duel: the one the planeswalker starts a run with. */
    public static List<String> relics(final String rival) {
        for (final RogueDeck deck : RogueConfig.loadRogueDecks()) {
            if (deck.isStandard() && deck.getCommanderCardName().equals(rival) && deck.getStartingRelic() != null) {
                return List.of(deck.getStartingRelic());
            }
        }
        return List.of();
    }

    /** A free place beside the stops of a floor, with the stops below that will lead to it and those above it leads to. */
    private record Place(int row, int column, List<RoguePathNode> from, List<Integer> to) { }

    /**
     * Puts the rivals who wait on the map of this run: one in each act, then a second and a third. The duel is a stop more, beside those of its
     * floor: nothing leaves the map for it, and every stop that leads to it leads to another one too, so the player can always
     * walk past it (André, 28/12/2026). One the player walked past comes back in the next act.
     */
    public static void place(final RogueRun run, final Random rnd) {
        final RoguePath path = run == null ? null : run.getPath();
        if (path == null || !path.isTower() || !run.isStandard() || run.isCustomRun() || run.getCurrentNode() == null) {
            return;
        }
        final List<Rival> waiting = new ArrayList<>(locked());
        waiting.removeIf(r -> r.state() != State.DUEL || duelAhead(run, r.name()) != null);
        if (waiting.isEmpty()) {
            return;
        }
        final int lastAct = path.actOfRow(path.getMaxRow());
        final int firstAct = path.actOfRow(run.getCurrentNode().getRowIndex());
        for (int turn = 0; turn < ACT_DUELS * (lastAct - firstAct + 1) && !waiting.isEmpty(); turn++) {
            final int act = firstAct + turn % (lastAct - firstAct + 1);
            final Set<String> here = path.getNodes().stream().filter(n -> rivalOf(n) != null && path.actOfRow(n.getRowIndex()) == act)
                .map(RogueDuels::rivalOf).collect(Collectors.toSet());
            // one the player walked past does not come back in the same act
            final Rival rival = waiting.stream().filter(r -> !here.contains(r.name())).findFirst().orElse(null);
            if (rival == null || here.size() > turn / (lastAct - firstAct + 1)) {
                continue;
            }
            final List<RoguePathNode> starts = act == firstAct ? nextStops(run) : path.getNodesInRow(act * path.getFloorsPerAct());
            final Place place = choosePlace(path, act, starts, rnd);
            if (place == null) {
                continue;
            }
            waiting.remove(rival);
            final NodePlanebound duel = duel(rival, act);
            duel.setRowIndex(place.row());
            duel.setColumnIndex(place.column());
            // at the end of the list: the run remembers its stop by its index
            path.getNodes().add(duel);
            path.setTrail(place.row(), place.column(), place.to());
            for (final RoguePathNode from : place.from()) {
                final List<Integer> next = new ArrayList<>(path.getTrail(from));
                next.add(place.column());
                path.setTrail(from.getRowIndex(), from.getColumnIndex(), next);
            }
        }
    }

    private static NodePlanebound duel(final Rival rival, final int act) {
        final RogueDeck deck = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getCommanderCardName().equals(rival.name())).findFirst().orElseThrow();
        final NodePlanebound duel = new NodePlanebound(opponent(deck, act));
        duel.setRival(rival.name());
        duel.setStartingLifeModification(EXTRA_LIFE);
        duel.setRevealed(true);
        return duel;
    }

    /** The planeswalkers who wait for a duel, as strong as in the last act, to come before a boss of the endgame. */
    static List<NodePlanebound> endgameDuels(final RogueRun run) {
        if (!run.isStandard() || run.isCustomRun()) {
            return List.of();
        }
        return locked().stream().filter(r -> r.state() == State.DUEL).limit(ENDGAME_DUELS).map(r -> duel(r, 2)).collect(Collectors.toList());
    }

    /** Where the duel of this act goes: a place at least half as many ways lead to as to the best one, or null when there is none. */
    private static Place choosePlace(final RoguePath path, final int act, final List<RoguePathNode> starts, final Random rnd) {
        for (int step = 1; step <= 2; step++) {
            final List<Place> places = new ArrayList<>();
            final Set<RoguePathNode> reachable = reachable(path, starts);
            for (int floor = FIRST_FLOOR; floor <= LAST_FLOOR; floor++) {
                if (floor == RoguePathGenerator.TOWER_TREASURE_FLOOR) {
                    continue;
                }
                final int row = act * path.getFloorsPerAct() + floor;
                for (int column = 0; column < RoguePathGenerator.TOWER_COLUMNS; column++) {
                    final Place place = placeAt(path, row, column, step, reachable);
                    if (place != null) {
                        places.add(place);
                    }
                }
            }
            if (places.isEmpty()) {
                continue;
            }
            final List<Set<RoguePathNode>> ways = new ArrayList<>();
            for (final RoguePathNode start : starts) {
                ways.add(reachable(path, List.of(start)));
            }
            final java.util.function.ToLongFunction<Place> leading =
                place -> ways.stream().filter(way -> place.from().stream().anyMatch(way::contains)).count();
            final long best = places.stream().mapToLong(leading).max().orElse(0);
            places.removeIf(place -> leading.applyAsLong(place) * 2 < best);
            return places.get(rnd.nextInt(places.size()));
        }
        return null;
    }

    /** The place in this row and column, linked to the stops at most step columns away without crossing a trail, or null. */
    private static Place placeAt(final RoguePath path, final int row, final int column, final int step, final Set<RoguePathNode> reachable) {
        // one duel on a floor, so that the player can walk past every one of them
        if (path.getNodesInRow(row).stream().anyMatch(n -> n.getColumnIndex() == column || rivalOf(n) != null)) {
            return null;
        }
        final List<RoguePathNode> from = new ArrayList<>();
        for (final RoguePathNode below : path.getNodesInRow(row - 1)) {
            if (reachable.contains(below) && path.getTrail(below) != null && !path.getReachableNodes(below).isEmpty()
                    && Math.abs(below.getColumnIndex() - column) <= step && !crosses(path, row - 1, below.getColumnIndex(), column)) {
                from.add(below);
            }
        }
        final List<Integer> to = new ArrayList<>();
        boolean past = false;
        for (final RoguePathNode above : path.getNodesInRow(row + 1)) {
            if (Math.abs(above.getColumnIndex() - column) <= step && !crosses(path, row, column, above.getColumnIndex())) {
                to.add(above.getColumnIndex());
                past |= rivalOf(above) == null;
            }
        }
        // a duel neither hangs on another duel nor leads only to one
        return !past || from.stream().allMatch(n -> rivalOf(n) != null) ? null : new Place(row, column, from, to);
    }

    /** Whether a step from this column of the row to that one of the next would cross a trail of the map. */
    private static boolean crosses(final RoguePath path, final int row, final int from, final int to) {
        for (final RoguePathNode node : path.getNodesInRow(row)) {
            for (final RoguePathNode next : path.getReachableNodes(node)) {
                if ((node.getColumnIndex() - from) * (next.getColumnIndex() - to) < 0) {
                    return true;
                }
            }
        }
        return false;
    }

    /** This rival's stop, while the player can still reach it. */
    static NodePlanebound duelAhead(final RogueRun run, final String rival) {
        if (run.getPath() == null || run.getCurrentNode() == null) {
            return null;
        }
        for (final RoguePathNode node : reachable(run.getPath(), nextStops(run))) {
            if (rival.equals(rivalOf(node)) && !node.isCompleted()) {
                return (NodePlanebound) node;
            }
        }
        return null;
    }

    /** The stops the player can enter now, or after the one just finished. */
    private static List<RoguePathNode> nextStops(final RogueRun run) {
        final RoguePath path = run.getPath();
        final RoguePathNode current = run.getCurrentNode();
        if (current.isCompleted()) {
            return path.getReachableNodes(current);
        }
        final List<RoguePathNode> stops = new ArrayList<>();
        for (final int index : path.getVisibleNodesInCurrentRow(current.getRowIndex(), null)) {
            stops.add(path.getNode(index));
        }
        return stops;
    }

    /** Every stop that can be reached from these, them included. */
    private static Set<RoguePathNode> reachable(final RoguePath path, final Collection<RoguePathNode> from) {
        final Set<RoguePathNode> all = new LinkedHashSet<>();
        Set<RoguePathNode> row = new LinkedHashSet<>(from);
        while (!row.isEmpty()) {
            all.addAll(row);
            final Set<RoguePathNode> above = new LinkedHashSet<>();
            for (final RoguePathNode node : row) {
                above.addAll(path.getReachableNodes(node));
            }
            row = above;
        }
        return all;
    }

    /** Frees the planeswalker beaten in this stop. Gives back the name of its card, or null when nobody is freed by it. */
    static String duelWon(final RogueRun run, final RoguePathNode node) {
        final String rival = rivalOf(node);
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        if (rival == null || run.isCustomRun() || locked().stream().noneMatch(r -> r.name().equals(rival))) {
            return null;
        }
        progress.recordDuelWon(rival);
        return rival;
    }
}
