package forge.gamemodes.rogue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import forge.deck.Deck;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;

/**
 * How a locked planeswalker is freed (André, 28/12/2026): doing the planeswalker's challenge opens a duel, which waits in a
 * stop of its own on the map, and winning the duel frees the planeswalker. Three challenges are open at a time, in the order
 * of the roster. The older way stays beside it: the first run won with each character frees the next one still locked.
 */
public final class RogueDuels {
    public static final int OPEN_AT_ONCE = 3;
    /** The floors of an act a duel may take, counted from 0: not the first ones, nor those of the last rest and the boss. */
    private static final int FIRST_FLOOR = 2;
    private static final int LAST_FLOOR = 9;
    /** Life the rival has beyond an elite of the act: simulated, a starting deck alone is weaker than an elite. */
    static final int EXTRA_LIFE = 5;

    /** CLOSED until its turn comes, OPEN while its challenge can be done, DUEL while the planeswalker waits on the map. */
    public enum State { CLOSED, OPEN, DUEL }

    /** A planeswalker still locked. */
    public record Rival(String name, int order, RogueChallenge challenge, State state) { }

    private RogueDuels() {
    }

    /** Whether the planeswalker with this place in the order is free: its duel was won, or enough characters won a run. */
    static boolean isFree(final int order, final RogueMetaProgress progress) {
        return missingWins(order, progress) <= 0;
    }

    /** How many more characters must win a run to free the planeswalker with this place, 0 when it is free. */
    static int missingWins(final int order, final RogueMetaProgress progress) {
        for (final RogueConfig.CommanderUnlock unlock : RogueConfig.getCommanderUnlocks()) {
            if (unlock.order() == order && progress.hasWonDuel(unlock.commanderName())) {
                return 0;
            }
        }
        return Math.max(0, winsNeeded(order, progress) - progress.getDistinctCharactersWon());
    }

    /** The place in the order without the planeswalkers before it that a duel freed: those take no win from the others. */
    static int winsNeeded(final int order, final RogueMetaProgress progress) {
        int needed = order;
        for (final RogueConfig.CommanderUnlock unlock : RogueConfig.getCommanderUnlocks()) {
            if (unlock.order() > 0 && unlock.order() < order && progress.hasWonDuel(unlock.commanderName())) {
                needed--;
            }
        }
        return needed;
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
        int open = 0;
        for (final RogueConfig.CommanderUnlock unlock : order) {
            State state = State.CLOSED;
            if (progress.hasDoneChallenge(unlock.commanderName())) {
                state = State.DUEL;
            } else if (unlock.challenge() != null && open < OPEN_AT_ONCE) {
                state = State.OPEN;
                open++;
            }
            rivals.add(new Rival(unlock.commanderName(), unlock.order(), unlock.challenge(), state));
        }
        return rivals;
    }

    /** The locked planeswalkers the player can act on now: the open challenges and the duels that wait. */
    public static List<Rival> active() {
        return locked().stream().filter(r -> r.state() != State.CLOSED).collect(java.util.stream.Collectors.toList());
    }

    /** What frees this planeswalker, for the choice of character: a line for the challenge or the duel, and one for the runs. */
    static String describe(final int order) {
        final Rival rival = locked().stream().filter(r -> r.order() == order).findFirst().orElse(null);
        if (rival == null) {
            return "";
        }
        final int missing = missingWins(order, RogueMetaProgress.getInstance());
        final String runs = missing > 1 ? RogueStandard.message("lblRogueStdUnlock", missing) : RogueStandard.message("lblRogueStdUnlockNext");
        final String duel = switch (rival.state()) {
            case OPEN -> RogueStandard.message("lblRogueStdChallengeOpen", rival.challenge().text());
            case DUEL -> RogueStandard.message("lblRogueStdChallengeDuel");
            case CLOSED -> RogueStandard.message("lblRogueStdChallengeClosed", OPEN_AT_ONCE);
        };
        return duel + "\n" + runs;
    }

    /** What the map says of a planeswalker the player can act on: the challenge, with how far the run is, or where the duel waits. */
    public static String mapLine(final Rival rival, final RogueRun run) {
        if (rival.state() == State.OPEN) {
            final RogueChallenge challenge = rival.challenge();
            return challenge.kind().ofRun() ? challenge.text() + " (" + Math.min(challenge.number(), challenge.runValue(run)) + "/"
                + challenge.number() + ")" : challenge.text();
        }
        final NodePlanebound duel = duelAhead(run, rival.name());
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
        for (final Rival rival : done) {
            final NodePlanebound duel = duelAhead(run, rival.name());
            lines.add(new RogueSummaryLine(forge.localinstance.skin.FSkinProp.ICO_QUEST_STAKES,
                RogueStandard.message("lblRogueStdChallengeDone", RogueFaces.shortName(rival.name())),
                duel == null ? RogueStandard.message("lblRogueStdChallengeDoneNextRun")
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

    /**
     * Puts the rivals who wait on the map of this run, at most one in each act, each in place of a battle that can still be
     * reached and can be walked around. One the player walked past comes back in the next act.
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
        final List<RoguePathNode> next = nextStops(run);
        final int lastAct = path.actOfRow(path.getMaxRow());
        for (int act = path.actOfRow(run.getCurrentNode().getRowIndex()); act <= lastAct && !waiting.isEmpty(); act++) {
            final int thisAct = act;
            if (path.getNodes().stream().anyMatch(n -> rivalOf(n) != null && path.actOfRow(n.getRowIndex()) == thisAct)) {
                continue;
            }
            final List<NodePlanebound> places = new ArrayList<>();
            for (final RoguePathNode node : reachable(path, next, null)) {
                final int floor = path.floorOfRow(node.getRowIndex());
                if (path.actOfRow(node.getRowIndex()) == act && floor >= FIRST_FLOOR && floor <= LAST_FLOOR && !next.contains(node)
                        && node instanceof NodePlanebound battle && battle.getPlaneboundType() == RoguePlaneboundType.NORMAL
                        && reachable(path, next, node).stream().anyMatch(n -> n.getRowIndex() == node.getRowIndex())) {
                    places.add(battle);
                }
            }
            if (places.isEmpty()) {
                continue;
            }
            final Rival rival = waiting.remove(0);
            final RogueDeck deck = RogueConfig.loadRogueDecks().stream()
                .filter(d -> d.isStandard() && d.getCommanderCardName().equals(rival.name())).findFirst().orElseThrow();
            final NodePlanebound place = places.get(rnd.nextInt(places.size()));
            place.setRoguePlanebound(opponent(deck, act));
            place.setRival(rival.name());
            place.setStartingLifeModification(EXTRA_LIFE);
            place.setRevealed(true);
        }
    }

    /** This rival's stop, while the player can still reach it. */
    static NodePlanebound duelAhead(final RogueRun run, final String rival) {
        if (run.getPath() == null || run.getCurrentNode() == null) {
            return null;
        }
        for (final RoguePathNode node : reachable(run.getPath(), nextStops(run), null)) {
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

    /** Every stop that can be reached from these, them included, without going through the one avoided. */
    private static Set<RoguePathNode> reachable(final RoguePath path, final Collection<RoguePathNode> from, final RoguePathNode avoided) {
        final Set<RoguePathNode> all = new LinkedHashSet<>();
        Set<RoguePathNode> row = new LinkedHashSet<>(from);
        row.remove(avoided);
        while (!row.isEmpty()) {
            all.addAll(row);
            final Set<RoguePathNode> above = new LinkedHashSet<>();
            for (final RoguePathNode node : row) {
                above.addAll(path.getReachableNodes(node));
            }
            above.remove(avoided);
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
