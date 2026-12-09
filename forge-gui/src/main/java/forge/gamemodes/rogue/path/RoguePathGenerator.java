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

    /** Planebound rows per act in Rogue Standard: two route rows and the boss. */
    public static final int STANDARD_BATTLES_PER_ACT = 3;
    public static final int STANDARD_ACTS = 3;
    public static final int STANDARD_ROUTE_CHOICES = 3;

    /**
     * Rogue Standard map (GDD 1.5, 2.4, 3.2): 9 battles in 3 acts. Each act has two route rows
     * of 3 opponents (the second with one elite), a shop before the boss, and the boss, whose
     * curse shows on the map from the start. After the first and second boss, a chest offers
     * 1 of 3 dark relics. Every node reaches every node of the next row. A Planebound's act is
     * its minRow / 3 (0, 3 or 6 in the deck metadata).
     */
    static void generateStandardPath(RogueRun run) {
        currentRowIndex = 0;
        List<RoguePlanebound> all = RogueConfig.loadPlanebounds();
        List<forge.gamemodes.rogue.effect.StandardCurse> curses =
            forge.gamemodes.rogue.effect.StandardCurse.pick(STANDARD_ACTS, MyRandom.getRandom());
        List<ChestEffect> dark = ChestEffect.getAvailableDarkRelics(run);
        Collections.shuffle(dark, MyRandom.getRandom());
        int darkIndex = 0;

        List<RoguePathNode> nodes = new ArrayList<>();
        for (int act = 0; act < STANDARD_ACTS; act++) {
            List<RoguePlanebound> normals = ofAct(all, RoguePlaneboundType.NORMAL, act);
            List<RoguePlanebound> elites = ofAct(all, RoguePlaneboundType.ELITE, act);
            List<RoguePlanebound> bosses = ofAct(all, RoguePlaneboundType.BOSS, act);
            if (normals.size() < 2 * STANDARD_ROUTE_CHOICES - 1 || elites.isEmpty() || bosses.isEmpty()) {
                throw new IllegalStateException("Rogue Standard act " + (act + 1)
                    + " needs 5 normal, 1 elite and 1 boss Planebound; found "
                    + normals.size() + "/" + elites.size() + "/" + bosses.size() + ".");
            }
            shufflePlanebounds(normals);
            shufflePlanebounds(elites);
            shufflePlanebounds(bosses);

            // Route 1: three normal opponents
            List<RoguePlanebound> route = new ArrayList<>(normals.subList(0, STANDARD_ROUTE_CHOICES));
            addMixedPlanebundRow(nodes, route);
            // Route 2: two normal opponents and an elite (harder, better reward)
            route = new ArrayList<>(normals.subList(STANDARD_ROUTE_CHOICES, 2 * STANDARD_ROUTE_CHOICES - 1));
            route.add(elites.get(0));
            addMixedPlanebundRow(nodes, route);
            // Shop before the boss (GDD 3.5: after battles 2, 5 and 8)
            addSpecialNode(nodes, new NodeBazaar(), 0);
            currentRowIndex++;
            // Boss, with its curse
            addPlaneboundNode(nodes, bosses.get(0), 0);
            ((NodePlanebound) nodes.get(nodes.size() - 1)).setBossCurse(curses.get(act).getId());
            currentRowIndex++;
            // Dark relic: 1 of 3 after the first and second boss
            if (act < STANDARD_ACTS - 1 && dark.size() - darkIndex >= 3) {
                addSpecialNode(nodes, new NodeChest(dark.subList(darkIndex, darkIndex + 3)), 0);
                darkIndex += 3;
                currentRowIndex++;
            }
        }

        RoguePath path = new RoguePath(nodes);
        path.setFullyConnected(true);
        run.setPath(path);
        RogueEffectComposite.INSTANCE.afterPathGeneration(run);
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
