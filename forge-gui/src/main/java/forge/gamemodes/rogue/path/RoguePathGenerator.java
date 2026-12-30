package forge.gamemodes.rogue.path;

import com.google.common.collect.ImmutableList;
import forge.gamemodes.rogue.*;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.RogueEffectComposite;
import forge.util.MyRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Generates paths for Rogue Commander runs.
 * Creates randomized encounters from available Planebound configurations.
 */
public class RoguePathGenerator {
    private RoguePathGenerator() {
    }


    private static int currentRowIndex;

  /**
     * Generate a random path with multiple planes per row.
    */
    public static void generateRandomPath(RogueRun run) {
        if (run.isStandard()) {
            generateStandardPath(run);
            return;
        }
        currentRowIndex = 0;
        int planeboundRow = 1;
        int eventIndex = 0;
        int lootIndex = 0;

        List<RoguePlanebound> availablePlanebounds = RogueConfig.loadPlanebounds();
        List<RogueEvent> events = new ArrayList<>();
        for (RogueEvent e : RogueEvent.values()) {
            if (e.isAvailable()) events.add(e);
        }
        List<ChestEffect> chestEffect = new ArrayList<>(ImmutableList.copyOf(ChestEffect.values()));
        chestEffect.removeIf(effect -> effect.isStandardRelic() && !run.isStandard());

        // Split planebounds into normal, elite and boss lists
        List<RoguePlanebound> normalPlanebounds = getPlaneboundsOfType(
            availablePlanebounds, RoguePlaneboundType.NORMAL);
        List<RoguePlanebound> elitePlanebounds = getPlaneboundsOfType(
          availablePlanebounds, RoguePlaneboundType.ELITE);
        List<RoguePlanebound> bossPlanebounds = getPlaneboundsOfType(
            availablePlanebounds, RoguePlaneboundType.BOSS);

        // Validate Event and Chest content; Planebound availability is checked at selection.
        validateSize(7, events.size());
        validateSize(10, chestEffect.size());

        // Shuffle lists for randomization
        shufflePlanebounds(normalPlanebounds);
        shufflePlanebounds(elitePlanebounds);
        shufflePlanebounds(bossPlanebounds);
        shuffleEvents(events);
        shuffleChestLoot(chestEffect);

        // Create nodes for the path
        List<RoguePathNode> nodes = new ArrayList<>();

        // Row 0: NORMAL planes
        addNormalPlanebundRow(nodes, normalPlanebounds, createRandomNodeCount(2, 4), planeboundRow++);

        // Row 1: Special Nodes (with higher chance for Event)
        List<RoguePathNode> specialNodes = new ArrayList<>();
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeChest(ImmutableList.of(
            chestEffect.get(lootIndex++),
            chestEffect.get(lootIndex++))));

        addSpecialNodesRow(nodes, specialNodes, createRandomNodeCount(2, 4));

        // Row 2: NORMAL planes
        addNormalPlanebundRow(nodes, normalPlanebounds, createRandomNodeCount(2, 4), planeboundRow++);

        // Row 3: Special Nodes (with higher chance for Sanctum)
        specialNodes = new ArrayList<>();
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeChest(ImmutableList.of(
            chestEffect.get(lootIndex++),
            chestEffect.get(lootIndex++))));

        addSpecialNodesRow(nodes, specialNodes, createRandomNodeCount(2, 4));

        // Row 4: NORMAL / ELITE planes
        List<RoguePlanebound> planeboundNodes = new ArrayList<>();
        planeboundNodes.add(selectPlanebound(normalPlanebounds, RoguePlaneboundType.NORMAL, planeboundRow));
        planeboundNodes.add(selectPlanebound(elitePlanebounds, RoguePlaneboundType.ELITE, planeboundRow));
        planeboundNodes.add(selectPlanebound(normalPlanebounds, RoguePlaneboundType.NORMAL, planeboundRow));

        if (MyRandom.getRandom().nextBoolean()) {
            planeboundNodes.add(selectPlanebound(elitePlanebounds, RoguePlaneboundType.ELITE, planeboundRow));
        }
        addMixedPlanebundRow(nodes, planeboundNodes);
        planeboundRow++;

        // Row 5: Special Nodes (with higher chance for Bazaar)
        specialNodes = new ArrayList<>();
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeChest(ImmutableList.of(
            chestEffect.get(lootIndex++),
            chestEffect.get(lootIndex++))));

        addSpecialNodesRow(nodes, specialNodes, createRandomNodeCount(2, 4));

        // Row 6: NORMAL / ELITE planes
        planeboundNodes = new ArrayList<>();

        int randomPlanecount  = createRandomNodeCount(2, 3);
        for  (int i = 0; i < randomPlanecount; i++) {
            planeboundNodes.add(selectPlanebound(normalPlanebounds, RoguePlaneboundType.NORMAL, planeboundRow));
        }

        if (MyRandom.getRandom().nextBoolean()) {
            planeboundNodes.add(selectPlanebound(elitePlanebounds, RoguePlaneboundType.ELITE, planeboundRow));
        }
        addMixedPlanebundRow(nodes, planeboundNodes);
        planeboundRow++;

        // Row 7: Special Nodes (with higher chance for Event)
        specialNodes = new ArrayList<>();
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeEvent(events.get(eventIndex++)));
        specialNodes.add(new NodeChest(ImmutableList.of(
            chestEffect.get(lootIndex++),
            chestEffect.get(lootIndex++))));

        addSpecialNodesRow(nodes, specialNodes, createRandomNodeCount(2, 4));

        // Row 8: NORMAL planes
        addNormalPlanebundRow(nodes, normalPlanebounds, createRandomNodeCount(2, 3), planeboundRow++);

        // Row 9: Special Nodes (no higher chance for any type)
        specialNodes = new ArrayList<>();
        specialNodes.add(new NodeSanctum());
        specialNodes.add(new NodeBazaar());
        specialNodes.add(new NodeEvent(events.get(eventIndex)));
        specialNodes.add(new NodeChest(ImmutableList.of(
            chestEffect.get(lootIndex++),
            chestEffect.get(lootIndex))));

        addSpecialNodesRow(nodes, specialNodes, createRandomNodeCount(2, 3));

        // Row 10: BOSS plane
        addPlaneboundNode(nodes, selectPlanebound(bossPlanebounds, RoguePlaneboundType.BOSS, planeboundRow), 0);

        // Create path and set on run
        run.setPath(new RoguePath(nodes));
        ensureSideNodeTypes(run.getPath(), events, chestEffect);

        // Apply post-generation effects (e.g. swap Normal nodes to Elite)
        RogueEffectComposite.INSTANCE.afterPathGeneration(run);
    }

    /** Act of a Planebound in the deck metadata: minRow 0, 3 or 6 (three battles an act). */
    public static final int STANDARD_BATTLES_PER_ACT = 3;
    public static final int STANDARD_ACTS = 3;

    // --- Rogue Standard tower map (decided 26/12/2026, after the Ascent mode of NeoForge) --------
    /** Floors of an act, the boss on the last. */
    public static final int TOWER_FLOORS = 12;
    /** Places across a floor. */
    public static final int TOWER_COLUMNS = 7;
    /** Climbs drawn from the bottom of each act to the choice before its boss. */
    public static final int TOWER_CLIMBS = 6;
    /** The floor (0-based) of the act's treasure. */
    public static final int TOWER_TREASURE_FLOOR = 5;
    /** The floor (0-based) right before the boss: a shop and a rest, and the player takes one of them, never both (André, 30/12/2026). */
    public static final int TOWER_CHOICE_FLOOR = TOWER_FLOORS - 2;
    /** No elite or rest below this floor (0-based). */
    public static final int TOWER_NO_HARD_BELOW = 4;
    /** Chances (%) of a drawn floor's stop: event, shop, rest, and elite 8 + 4 per act; battle is the rest. */
    public static final int TOWER_EVENT_CHANCE = 22;
    public static final int TOWER_SHOP_CHANCE = 8;
    public static final int TOWER_REST_CHANCE = 10;
    public static final int TOWER_ELITE_BASE = 8;
    public static final int TOWER_ELITE_PER_ACT = 4;

    /** What a stop of the tower holds, before the stop itself is made. */
    enum TowerKind { BATTLE, ELITE, EVENT, SHOP, REST, TREASURE, BOSS }

    /** One place of an act's tower: its floor (0-based in the act), column and where it leads. */
    static final class TowerSpot {
        final int floor;
        final int column;
        TowerKind kind = TowerKind.BATTLE;
        final java.util.TreeSet<Integer> next = new java.util.TreeSet<>();
        final List<TowerSpot> parents = new ArrayList<>();

        TowerSpot(int floor, int column) {
            this.floor = floor;
            this.column = column;
        }
    }

    /**
     * One act of the tower: {@link #TOWER_CLIMBS} climbs carved from the bottom floor to floor
     * 9, each moving at most one column a floor and never crossing another climb. All of them lead to
     * both the shop and the rest of floor 10, and those to the boss. Floor 0 is all battles, floor 5
     * treasure; the others are drawn (no elite or rest below floor 4, no rest, shop or elite right
     * after the same kind, and neither a rest nor a shop on floor 9, so that nobody gets both in a row).
     * The same seed and act always draw the same act.
     */
    static List<List<TowerSpot>> drawTowerAct(long seed, int act) {
        java.util.Random rnd = new java.util.Random(seed * 31L + act);
        List<java.util.Map<Integer, TowerSpot>> floors = new ArrayList<>();
        for (int f = 0; f < TOWER_FLOORS; f++) {
            floors.add(new java.util.TreeMap<>());
        }
        for (int climb = 0; climb < TOWER_CLIMBS; climb++) {
            int column = rnd.nextInt(TOWER_COLUMNS);
            TowerSpot previous = spotAt(floors, 0, column);
            for (int f = 1; f < TOWER_CHOICE_FLOOR; f++) {
                List<Integer> moves = new ArrayList<>(List.of(-1, 0, 1));
                Collections.shuffle(moves, rnd);
                int chosen = column;
                for (int move : moves) {
                    int to = column + move;
                    if (to < 0 || to >= TOWER_COLUMNS || crosses(floors, f - 1, column, to)) {
                        continue;
                    }
                    chosen = to;
                    break;
                }
                TowerSpot current = spotAt(floors, f, chosen);
                link(previous, current);
                previous = current;
                column = chosen;
            }
        }
        TowerSpot boss = spotAt(floors, TOWER_FLOORS - 1, TOWER_COLUMNS / 2);
        boss.kind = TowerKind.BOSS;
        TowerSpot shop = spotAt(floors, TOWER_CHOICE_FLOOR, TOWER_COLUMNS / 2 - 1);
        shop.kind = TowerKind.SHOP;
        TowerSpot rest = spotAt(floors, TOWER_CHOICE_FLOOR, TOWER_COLUMNS / 2 + 1);
        rest.kind = TowerKind.REST;
        for (TowerSpot below : floors.get(TOWER_CHOICE_FLOOR - 1).values()) {
            link(below, shop);
            link(below, rest);
        }
        link(shop, boss);
        link(rest, boss);

        for (int f = 0; f < TOWER_CHOICE_FLOOR; f++) {
            for (TowerSpot spot : floors.get(f).values()) {
                if (f == 0) {
                    spot.kind = TowerKind.BATTLE;
                } else if (f == TOWER_TREASURE_FLOOR) {
                    spot.kind = TowerKind.TREASURE;
                } else {
                    spot.kind = rollTowerKind(rnd, f, act, spot);
                }
            }
        }
        List<List<TowerSpot>> out = new ArrayList<>();
        for (java.util.Map<Integer, TowerSpot> floor : floors) {
            out.add(new ArrayList<>(floor.values()));
        }
        return out;
    }

    private static TowerSpot spotAt(List<java.util.Map<Integer, TowerSpot>> floors, int floor, int column) {
        return floors.get(floor).computeIfAbsent(column, c -> new TowerSpot(floor, c));
    }

    private static void link(TowerSpot from, TowerSpot to) {
        if (from.next.add(to.column)) {
            to.parents.add(from);
        }
    }

    /** Whether a step from (floor, from) to (floor + 1, to) would cross a step already drawn. */
    private static boolean crosses(List<java.util.Map<Integer, TowerSpot>> floors, int floor, int from, int to) {
        if (from == to) {
            return false;
        }
        TowerSpot neighbour = floors.get(floor).get(to);
        return neighbour != null && neighbour.next.contains(from);
    }

    private static TowerKind rollTowerKind(java.util.Random rnd, int floor, int act, TowerSpot spot) {
        TowerKind kind = TowerKind.BATTLE;
        for (int attempt = 0; attempt < 8; attempt++) {
            kind = weightedTowerKind(rnd, floor, act);
            if (!repeatsParent(spot, kind)) {
                return kind;
            }
        }
        return repeatsParent(spot, kind) ? TowerKind.BATTLE : kind;
    }

    private static TowerKind weightedTowerKind(java.util.Random rnd, int floor, int act) {
        boolean hard = floor >= TOWER_NO_HARD_BELOW;
        int elite = hard ? TOWER_ELITE_BASE + TOWER_ELITE_PER_ACT * (act + 1) : 0;
        boolean beforeChoice = floor == TOWER_CHOICE_FLOOR - 1;
        int rest = hard && !beforeChoice ? TOWER_REST_CHANCE : 0;
        int shop = (act > 0 || hard) && !beforeChoice ? TOWER_SHOP_CHANCE : 0;
        int event = TOWER_EVENT_CHANCE;
        int battle = 100 - elite - rest - shop - event;
        int roll = rnd.nextInt(100);
        if ((roll -= battle) < 0) {
            return TowerKind.BATTLE;
        }
        if ((roll -= event) < 0) {
            return TowerKind.EVENT;
        }
        if ((roll -= shop) < 0) {
            return TowerKind.SHOP;
        }
        if ((roll -= rest) < 0) {
            return TowerKind.REST;
        }
        return TowerKind.ELITE;
    }

    /** Rest, shop and elite do not follow the same kind; battles and events may. */
    private static boolean repeatsParent(TowerSpot spot, TowerKind kind) {
        if (kind == TowerKind.BATTLE || kind == TowerKind.EVENT) {
            return false;
        }
        for (TowerSpot parent : spot.parents) {
            if (parent.kind == kind) {
                return true;
            }
        }
        return false;
    }

    /**
     * Rogue Standard map (decided 26/12/2026, after the Ascent mode of NeoForge): a tower of three
     * acts, each of {@link #TOWER_FLOORS} floors climbed from the bottom along climbs that never
     * cross. Battles, elites, events, shops, rests and a treasure floor lead to the act's boss,
     * whose curse shows from the start. The whole map, its opponents included, comes from one seed.
     */
    static void generateStandardPath(RogueRun run) {
        generateStandardPath(run, MyRandom.getRandom().nextLong());
    }

    public static void generateStandardPath(RogueRun run, long seed) {
        currentRowIndex = 0;
        java.util.Random rnd = new java.util.Random(seed);
        List<RoguePlanebound> all = RogueConfig.loadPlanebounds();
        List<forge.gamemodes.rogue.effect.StandardCurse> curses =
            forge.gamemodes.rogue.effect.StandardCurse.pick(STANDARD_ACTS, rnd);
        List<ChestEffect> treasure = new ArrayList<>();
        for (ChestEffect effect : ChestEffect.getAvailableEffects(run, null)) {
            if (effect.isStandardRelic()) {
                treasure.add(effect);
            }
        }
        Collections.shuffle(treasure, rnd);
        List<RogueEvent> events = new ArrayList<>();
        for (RogueEvent e : RogueEvent.values()) {
            if (e.isStandardEvent()) {
                events.add(e);
            }
        }

        List<RoguePathNode> nodes = new ArrayList<>();
        java.util.Map<String, List<Integer>> trails = new java.util.LinkedHashMap<>();
        for (int act = 0; act < STANDARD_ACTS; act++) {
            List<RoguePlanebound> normals = ofAct(all, RoguePlaneboundType.NORMAL, act);
            List<RoguePlanebound> elites = ofAct(all, RoguePlaneboundType.ELITE, act);
            List<RoguePlanebound> bosses = ofAct(all, RoguePlaneboundType.BOSS, act);
            if (normals.isEmpty() || elites.isEmpty() || bosses.isEmpty()) {
                throw new IllegalStateException("Rogue Standard act " + (act + 1)
                    + " needs a normal, an elite and a boss Planebound; found "
                    + normals.size() + "/" + elites.size() + "/" + bosses.size() + ".");
            }
            Collections.shuffle(normals, rnd);
            Collections.shuffle(elites, rnd);
            Collections.shuffle(bosses, rnd);
            Collections.shuffle(events, rnd);
            // NeoForge's relics keep their rarity: boss relics from act 2, a legendary one now and then
            List<ChestEffect> actTreasure = forge.gamemodes.rogue.RogueNeoRelics.drawForAct(treasure, act, 3, rnd);

            List<List<TowerSpot>> floors = drawTowerAct(seed, act);
            java.util.Map<TowerSpot, RoguePlanebound> opponents = new java.util.HashMap<>();
            int normalTurn = 0;
            int eliteTurn = 0;
            int eventTurn = 0;
            for (List<TowerSpot> floor : floors) {
                java.util.Set<RoguePlanebound> onFloor = new java.util.HashSet<>();
                for (TowerSpot spot : floor) {
                    int row = act * TOWER_FLOORS + spot.floor;
                    RoguePathNode node;
                    switch (spot.kind) {
                        case BATTLE, ELITE -> {
                            List<RoguePlanebound> pool = spot.kind == TowerKind.ELITE ? elites : normals;
                            int turn = spot.kind == TowerKind.ELITE ? eliteTurn : normalTurn;
                            RoguePlanebound pick = pool.get(turn % pool.size());
                            // not the opponent just fought on the way here, nor one already on this floor
                            for (int tries = 0; tries < pool.size(); tries++) {
                                RoguePlanebound candidate = pool.get((turn + tries) % pool.size());
                                boolean seen = onFloor.contains(candidate);
                                for (TowerSpot parent : spot.parents) {
                                    seen |= candidate.equals(opponents.get(parent));
                                }
                                if (!seen) {
                                    pick = candidate;
                                    turn += tries;
                                    break;
                                }
                            }
                            if (spot.kind == TowerKind.ELITE) {
                                eliteTurn = turn + 1;
                            } else {
                                normalTurn = turn + 1;
                            }
                            opponents.put(spot, pick);
                            onFloor.add(pick);
                            node = new NodePlanebound(pick);
                        }
                        case BOSS -> {
                            NodePlanebound boss = new NodePlanebound(bosses.get(0));
                            boss.setBossCurse(curses.get(act).getId());
                            node = boss;
                        }
                        case EVENT -> node = events.isEmpty() ? new NodeSanctum()
                            : new NodeEvent(events.get(eventTurn++ % events.size()));
                        case SHOP -> node = new NodeBazaar();
                        case REST -> node = new NodeSanctum();
                        case TREASURE -> node = actTreasure.size() >= 3 ? new NodeChest(actTreasure) : new NodeChest();
                        default -> throw new IllegalStateException(spot.kind.name());
                    }
                    node.setRowIndex(row);
                    node.setColumnIndex(spot.column);
                    nodes.add(node);
                    if (spot.kind != TowerKind.BOSS) {
                        trails.put(row + ":" + spot.column, new ArrayList<>(spot.next));
                    }
                }
            }
        }

        RoguePath path = new RoguePath(nodes);
        // the boss, alone on its floor, leads to every place of the next act's bottom floor
        path.setFloorsPerAct(TOWER_FLOORS);
        path.setSeed(seed);
        for (java.util.Map.Entry<String, List<Integer>> trail : trails.entrySet()) {
            String[] key = trail.getKey().split(":");
            path.setTrail(Integer.parseInt(key[0]), Integer.parseInt(key[1]), trail.getValue());
        }
        run.setPath(path);
        RogueEffectComposite.INSTANCE.afterPathGeneration(run);
        forge.gamemodes.rogue.RogueDuels.place(run, rnd);
    }

    /** Planebounds of one type in one act (act = minRow / 3). */
    static List<RoguePlanebound> ofAct(List<RoguePlanebound> all, RoguePlaneboundType type, int act) {
        List<RoguePlanebound> list = new ArrayList<>();
        for (RoguePlanebound pb : all) {
            if (pb.type() == type && Math.min(STANDARD_ACTS - 1, pb.minRow() / STANDARD_BATTLES_PER_ACT) == act) {
                list.add(pb);
            }
        }
        return list;
    }

    static void ensureSideNodeTypes(RoguePath path, List<RogueEvent> events,
                                    List<ChestEffect> chestEffects) {
        List<Class<? extends RoguePathNode>> sideTypes = ImmutableList.of(
            NodeBazaar.class, NodeSanctum.class, NodeEvent.class, NodeChest.class);

        for (Class<? extends RoguePathNode> missingType : sideTypes) {
            if (path.getNodes().stream().anyMatch(missingType::isInstance)) {
                continue;
            }

            RoguePathNode donor = chooseMostCommonSideNode(path, sideTypes);
            path.replaceNodes(node -> node == donor,
                () -> createSideNode(missingType, events, chestEffects));
        }
    }

    private static RoguePathNode chooseMostCommonSideNode(RoguePath path,
            List<Class<? extends RoguePathNode>> sideTypes) {
        List<List<RoguePathNode>> groups = sideTypes.stream()
            .map(type -> path.getNodes().stream().filter(type::isInstance).collect(Collectors.toList()))
            .collect(Collectors.toList());
        int highestCount = groups.stream().mapToInt(List::size).max().orElse(0);
        if (highestCount < 2) {
            throw new IllegalStateException("Not enough side nodes to include every type.");
        }

        List<RoguePathNode> donors = groups.stream()
            .filter(group -> group.size() == highestCount)
            .flatMap(List::stream)
            .collect(Collectors.toList());
        return donors.get(MyRandom.getRandom().nextInt(donors.size()));
    }

    private static RoguePathNode createSideNode(Class<? extends RoguePathNode> type,
            List<RogueEvent> events, List<ChestEffect> chestEffects) {
        if (type == NodeBazaar.class) {
            return new NodeBazaar();
        }
        if (type == NodeSanctum.class) {
            return new NodeSanctum();
        }
        if (type == NodeEvent.class) {
            return new NodeEvent(events.get(0));
        }
        if (type == NodeChest.class) {
            return new NodeChest(ImmutableList.of(chestEffects.get(0), chestEffects.get(1)));
        }
        throw new IllegalArgumentException("Unsupported side node type: " + type);
    }

    private static void validateSize(int required, int size) {
        if (size < required) {
            throw new IllegalStateException(
                "Not enough available node content for Path (Events / Chest Loot).");
        }
    }

    private static RoguePlanebound selectPlanebound(List<RoguePlanebound> planebounds,
        RoguePlaneboundType type, int planeboundRow) {
        for (int i = 0; i < planebounds.size(); i++) {
            if (planebounds.get(i).minRow() <= planeboundRow) {
                return planebounds.remove(i);
            }
        }
        throw new IllegalStateException("No eligible " + type
            + " Planebound available for Planebound row " + planeboundRow + ".");
    }

    private static void addNormalPlanebundRow(List<RoguePathNode> allNodes,
        List<RoguePlanebound> planebounds, int columnCount, int planeboundRow) {
        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            addPlaneboundNode(allNodes,
                selectPlanebound(planebounds, RoguePlaneboundType.NORMAL, planeboundRow), columnIndex);
        }
        currentRowIndex++;
    }

    private static void addMixedPlanebundRow(List<RoguePathNode> allNodes,
        List<RoguePlanebound> mixedPlanebounds) {
        //shuffle the planebound nodes to randomize their order
        Collections.shuffle(mixedPlanebounds, MyRandom.getRandom());

        for (int columnIndex = 0; columnIndex < mixedPlanebounds.size(); columnIndex++) {
            addPlaneboundNode(allNodes, mixedPlanebounds.get(columnIndex), columnIndex);
        }
        currentRowIndex++;
    }

    private static void addSpecialNodesRow(List<RoguePathNode> allNodes,
        List<RoguePathNode> specialNodes, int columnCount) {
        //shuffle the special nodes to randomize their order
        Collections.shuffle(specialNodes, MyRandom.getRandom());

        for (int columnIndex = 0; columnIndex < columnCount; columnIndex++) {
            addSpecialNode(allNodes, specialNodes.get(columnIndex), columnIndex);
        }
        currentRowIndex++;
    }

    private static void addPlaneboundNode(List<RoguePathNode> nodes,
        RoguePlanebound planebound, int columnIndex) {
        NodePlanebound node = new NodePlanebound(planebound);
        node.setRowIndex(currentRowIndex);
        node.setColumnIndex(columnIndex);
        nodes.add(node);
    }

    private static void addSpecialNode(List<RoguePathNode> nodes,
        RoguePathNode specialNode, int columnIndex) {
        specialNode.setRowIndex(currentRowIndex);
        specialNode.setColumnIndex(columnIndex);
        nodes.add(specialNode);
    }

    private static List<RoguePlanebound> getPlaneboundsOfType(
        List<RoguePlanebound> allPlanebounds, RoguePlaneboundType type) {
        List<RoguePlanebound> filtered = new ArrayList<>();
        for (RoguePlanebound planebound : allPlanebounds) {
            if (planebound.type() == type) {
                filtered.add(planebound);
            }
        }
        return filtered;
    }

    private static int createRandomNodeCount(int min, int max) {
        return MyRandom.getRandom().nextInt(max - min + 1) + min;
    }

    private static void shufflePlanebounds(List<RoguePlanebound> planebounds) {
        Collections.shuffle(planebounds, MyRandom.getRandom());
    }

    private static void shuffleEvents(List<RogueEvent> events) {
        Collections.shuffle(events, MyRandom.getRandom());
    }

    private static void shuffleChestLoot(List<ChestEffect> loots) {
        Collections.shuffle(loots, MyRandom.getRandom());
    }
}
