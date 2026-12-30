package forge.gamemodes.rogue.path;

import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.effect.PathUpdateContext;
import forge.gamemodes.rogue.effect.RogueEffectComposite;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Represents the path (sequence of nodes) in a Rogue Commander run.
 * For MVP, paths are linear (no branching).
 */
public class RoguePath {

    private List<RoguePathNode> nodes;
    /** Rogue Standard (GDD map): every node reaches every node of the next row. */
    private boolean fullyConnected;

    /**
     * Rogue Standard tower map (decided 26/12/2026, after NeoForge's Ascent): the floors of each act,
     * 0 for maps saved before it. Rows count floors from the bottom, act after act.
     */
    private int floorsPerAct;
    /** The seed the tower map was drawn from: the same seed draws the same map. */
    private long seed;

    public int getFloorsPerAct() {
        return floorsPerAct;
    }

    public void setFloorsPerAct(int floorsPerAct) {
        this.floorsPerAct = floorsPerAct;
    }

    /** Whether this is the Rogue Standard tower map, with acts of {@link #getFloorsPerAct()} floors. */
    public boolean isTower() {
        return floorsPerAct > 0;
    }

    /** Rogue Planeswalker's endgame: the number of the fight this small map leads to, 0 on any other map. */
    private int endgameFight;

    public int getEndgameFight() {
        return endgameFight;
    }

    public void setEndgameFight(int endgameFight) {
        this.endgameFight = endgameFight;
    }

    public boolean isEndgame() {
        return endgameFight > 0;
    }

    /** Whether this stop is on the map's last row: nothing comes after it. The last of the list can be a duel on the way. */
    public boolean isEnd(RoguePathNode node) {
        return node != null && node.getRowIndex() >= getMaxRow();
    }

    public long getSeed() {
        return seed;
    }

    public void setSeed(long seed) {
        this.seed = seed;
    }

    public boolean isFullyConnected() {
        return fullyConnected;
    }

    public void setFullyConnected(boolean fullyConnected) {
        this.fullyConnected = fullyConnected;
    }

    /**
     * Rogue Standard trails: for a node ("row:column"), the columns of the next row it leads to.
     * A node without an entry follows the other rules below. Null in saves made before trails.
     */
    private TreeMap<String, ArrayList<Integer>> trails;

    /** Makes the node at row and column lead only to these columns of the next row. */
    public void setTrail(int row, int column, List<Integer> nextColumns) {
        if (trails == null) {
            trails = new TreeMap<>();
        }
        trails.put(trailKey(row, column), new ArrayList<>(nextColumns));
    }

    /** The columns of the next row this node leads to, or null when it has no trail of its own. */
    public List<Integer> getTrail(RoguePathNode node) {
        return trails == null || node == null ? null : trails.get(trailKey(node.getRowIndex(), node.getColumnIndex()));
    }

    private static String trailKey(int row, int column) {
        return row + ":" + column;
    }

    public RoguePath(List<RoguePathNode> nodes) {
        this.nodes = nodes != null ? nodes : new ArrayList<>();
    }

    public RoguePathNode getNode(int index) {
        if (index >= 0 && index < nodes.size()) {
            return nodes.get(index);
        }
        return null;
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public List<RoguePathNode> getNodes() {
        return nodes;
    }

    public void setNodes(List<RoguePathNode> nodes) {
        this.nodes = nodes;
    }

    public void replaceNodes(Predicate<RoguePathNode> filter, Supplier<? extends RoguePathNode> replacementFactory) {
        if (filter == null || replacementFactory == null) {
            return;
        }

        for (int i = 0; i < nodes.size(); i++) {
            RoguePathNode node = nodes.get(i);
            if (!filter.test(node)) {
                continue;
            }

            RoguePathNode replacement = replacementFactory.get();
            if (replacement != null) {
                replacement.setRowIndex(node.getRowIndex());
                replacement.setColumnIndex(node.getColumnIndex());
                replacement.setCompleted(node.isCompleted());
                nodes.set(i, replacement);
            }
        }
    }

    public void updateNodes(Predicate<RoguePathNode> filter, Consumer<RoguePathNode> updater) {
        if (filter == null || updater == null) {
            return;
        }

        for (RoguePathNode node : nodes) {
            if (filter.test(node)) {
                updater.accept(node);
            }
        }
    }

    public void updatePlanebounds(Predicate<NodePlanebound> filter, Consumer<NodePlanebound> updater) {
        if (filter == null || updater == null) {
            return;
        }

        for (RoguePathNode node : nodes) {
            if (node instanceof NodePlanebound planebound && filter.test(planebound)) {
                updater.accept(planebound);
            }
        }
    }

    public Set<String> getAssignedPlaneNamesBefore(int nodeIndex) {
        return getAssignedPlaneNames(nodeIndex, null);
    }

    public Set<String> getAssignedPlaneNamesExcept(NodePlanebound excluded) {
        return getAssignedPlaneNames(nodes.size(), excluded);
    }

    private Set<String> getAssignedPlaneNames(int endExclusive, NodePlanebound excluded) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (int i = 0; i < endExclusive; i++) {
            if (nodes.get(i) instanceof NodePlanebound node && node != excluded) {
                String planeName = node.getRoguePlanebound().planeName();
                if (planeName != null) {
                    names.add(planeName);
                }
            }
        }
        return names;
    }

    public void updateNextPlaneboundRows(int startRowExclusive, int planeboundRowCount,
                                         Consumer<NodePlanebound> updater) {
        if (updater == null || planeboundRowCount <= 0) {
            return;
        }

        List<Integer> targetRows = new ArrayList<>();
        for (int row = startRowExclusive + 1; targetRows.size() < planeboundRowCount && row <= getMaxRow(); row++) {
            boolean hasPlanebound = getNodesInRow(row).stream()
                .anyMatch(NodePlanebound.class::isInstance);
            if (hasPlanebound) {
                targetRows.add(row);
            }
        }

        if (targetRows.isEmpty()) {
            return;
        }

        updatePlanebounds(node -> targetRows.contains(node.getRowIndex()), updater);
    }

    // Path queries
    public boolean isComplete() {
        return nodes.stream().allMatch(RoguePathNode::isCompleted);
    }

    public int getCompletedCount() {
        return (int) nodes.stream().filter(RoguePathNode::isCompleted).count();
    }

    /**
     * Get all nodes in a specific row.
     * @param rowIndex The row index to filter by
     * @return List of nodes in the specified row
     */
    public List<RoguePathNode> getNodesInRow(int rowIndex) {
        List<RoguePathNode> rowNodes = new ArrayList<>();
        for (RoguePathNode node : nodes) {
            if (node.getRowIndex() == rowIndex) {
                rowNodes.add(node);
            }
        }
        // order nodes by columnIndes ascending
        rowNodes.sort(Comparator.comparingInt(RoguePathNode::getColumnIndex));

        return rowNodes;
    }

    /**
     * Get the maximum row index in the path.
     * @return Highest rowIndex value
     */
    public int getMaxRow() {
        int maxRow = 0;
        for (RoguePathNode node : nodes) {
            if (node.getRowIndex() > maxRow) {
                maxRow = node.getRowIndex();
            }
        }
        return maxRow;
    }

    /**
     * Calculate which nodes in the next row are reachable from the given node.
     * Reachability rules:
     * - Single node in row: connects to ALL nodes in next row
     * - Multi-node row: first/last nodes connect to first/last in next row, middle nodes connect to adjacent (±1)
     *
     * @param fromNode The node to check reachability from
     * @return List of reachable nodes in the next row
     */
    public List<RoguePathNode> getReachableNodes(RoguePathNode fromNode) {
        if (fromNode == null) {
            return new ArrayList<>();
        }

        List<RoguePathNode> currentRowNodes = getNodesInRow(fromNode.getRowIndex());
        List<RoguePathNode> nextRowNodes = getNodesInRow(fromNode.getRowIndex() + 1);
        if (currentRowNodes.isEmpty() || nextRowNodes.isEmpty()) {
            return new ArrayList<>();
        }

        List<Integer> trail = getTrail(fromNode);
        if (trail != null) {
            List<RoguePathNode> reachable = new ArrayList<>();
            for (RoguePathNode node : nextRowNodes) {
                if (trail.contains(node.getColumnIndex())) {
                    reachable.add(node);
                }
            }
            return reachable;
        }

        if (currentRowNodes.size() == 1 || fullyConnected) {
            return nextRowNodes;
        }

        List<RoguePathNode> reachable = new ArrayList<>();
        int fromCol = fromNode.getColumnIndex();
        int minCol = currentRowNodes.get(0).getColumnIndex();
        int maxCol = currentRowNodes.get(currentRowNodes.size() - 1).getColumnIndex();

        if (fromCol == minCol) {
            addReachableFromLeftEdge(currentRowNodes, nextRowNodes, reachable);
        } else if (fromCol == maxCol) {
            addReachableFromRightEdge(currentRowNodes, nextRowNodes, reachable);
        } else {
            addReachableFromMiddle(fromCol, currentRowNodes, nextRowNodes, reachable);
        }

        return reachable;
    }

    private void addReachableFromLeftEdge(List<RoguePathNode> currentRowNodes,
                                          List<RoguePathNode> nextRowNodes,
                                          List<RoguePathNode> reachable) {
        if (nextRowNodes.size() <= currentRowNodes.size()) {
            addNodeAtColumn(nextRowNodes, 0, reachable);
            return;
        }

        addNodesAtColumns(nextRowNodes, reachable, 0, 1);
    }

    private void addReachableFromRightEdge(List<RoguePathNode> currentRowNodes,
                                           List<RoguePathNode> nextRowNodes,
                                           List<RoguePathNode> reachable) {
        if (nextRowNodes.size() <= currentRowNodes.size()) {
            reachable.add(nextRowNodes.get(nextRowNodes.size() - 1));
            return;
        }

        int lastColumn = nextRowNodes.size() - 1;
        addNodesAtColumns(nextRowNodes, reachable, lastColumn, lastColumn - 1);
    }

    private void addReachableFromMiddle(int fromCol, List<RoguePathNode> currentRowNodes,
                                        List<RoguePathNode> nextRowNodes,
                                        List<RoguePathNode> reachable) {
        if (nextRowNodes.size() == currentRowNodes.size()) {
            addNodeAtColumn(nextRowNodes, fromCol, reachable);
            return;
        }

        int indexShift = getMiddleIndexShift(currentRowNodes, nextRowNodes);
        boolean sameParity = currentRowNodes.size() % 2 == nextRowNodes.size() % 2;

        for (RoguePathNode node : nextRowNodes) {
            int toCol = node.getColumnIndex() + indexShift;
            if (toCol == fromCol || (!sameParity && toCol - fromCol == 1)) {
                reachable.add(node);
            }
        }
    }

    private int getMiddleIndexShift(List<RoguePathNode> currentRowNodes,
                                    List<RoguePathNode> nextRowNodes) {
        if (nextRowNodes.size() >= currentRowNodes.size()) {
            return 0;
        }

        double middleIndexCurrent = currentRowNodes.size() / 2.0;
        double middleIndexNext = nextRowNodes.size() / 2.0;
        return (int) Math.round(middleIndexCurrent - middleIndexNext);
    }

    private void addNodeAtColumn(List<RoguePathNode> rowNodes, int column,
                                 List<RoguePathNode> target) {
        rowNodes.stream()
            .filter(node -> node.getColumnIndex() == column)
            .findFirst()
            .ifPresent(target::add);
    }

    private void addNodesAtColumns(List<RoguePathNode> rowNodes, List<RoguePathNode> target,
                                   int firstColumn, int secondColumn) {
        for (RoguePathNode node : rowNodes) {
            int column = node.getColumnIndex();
            if (column == firstColumn || column == secondColumn) {
                target.add(node);
            }
        }
    }

    /**
     * Get indices of nodes reachable from the node at the given index.
     * This is the index-based version for UI usage.
     *
     * @param fromNodeIndex The index of the node to check reachability from
     * @return List of indices of reachable nodes
     */
    public List<Integer> getReachableNodeIndices(int fromNodeIndex) {
        if (fromNodeIndex < 0 || fromNodeIndex >= nodes.size()) {
            return new ArrayList<>();
        }

        RoguePathNode fromNode = nodes.get(fromNodeIndex);
        List<RoguePathNode> reachableNodes = getReachableNodes(fromNode);

        List<Integer> indices = new ArrayList<>();
        for (RoguePathNode node : reachableNodes) {
            int index = nodes.indexOf(node);
            if (index >= 0) {
                indices.add(index);
            }
        }

        return indices;
    }

    /**
     * Get indices of visible nodes in the current row based on last completed node in previous row.
     * At the start (first row), all nodes in current row are visible.
     * For subsequent rows, only nodes reachable from the completed node in previous row are visible.
     *
     * @param currentRow The current row index
     * @return List of indices of visible nodes in current row
     */
    public List<Integer> getVisibleNodesInCurrentRow(int currentRow, PathUpdateContext pathCtx) {
        if (isEndgame()) {
            return getOpenEndgameStops(currentRow);
        }
        if (pathCtx != null && pathCtx.allowAllNodesInCurrentRow) {
            return getNodeIndicesInRow(currentRow);
        }

        Integer lastCompletedInPrevRow = getCompletedNodeIndexInRow(currentRow - 1);
        if (lastCompletedInPrevRow != null) {
            return getReachableNodeIndices(lastCompletedInPrevRow);
        }

        return getNodeIndicesInRow(currentRow);
    }

    private static boolean isDuel(RoguePathNode node) {
        return node instanceof NodePlanebound battle && battle.getRival() != null;
    }

    /** The endgame's duels can be fought in any order or left behind: until the shop or the rest is taken, all of them and those two are open. */
    private List<Integer> getOpenEndgameStops(int currentRow) {
        List<Integer> open = getNodeIndicesInRow(currentRow);
        List<RoguePathNode> duels = getNodesInRow(0).stream().filter(RoguePath::isDuel).collect(Collectors.toList());
        if (duels.isEmpty() || currentRow > 1 || getNodesInRow(1).stream().anyMatch(RoguePathNode::isCompleted)) {
            return open;
        }
        open = new ArrayList<>(getNodeIndicesInRow(0));
        open.removeIf(index -> nodes.get(index).isCompleted());
        open.addAll(getNodeIndicesInRow(1));
        return open;
    }

    /** After a duel of the endgame, the next one of its row, or null. */
    public Integer nextDuelBeside(RoguePathNode node) {
        if (!isEndgame() || !isDuel(node)) {
            return null;
        }
        return getNodesInRow(node.getRowIndex()).stream().filter(n -> n != node && !n.isCompleted()).map(nodes::indexOf).findFirst().orElse(null);
    }

    public List<Integer> getVisibleNodesInFuturePlaneboundRows(int currentRow,
                                                               PathUpdateContext pathCtx) {
        if (pathCtx == null || pathCtx.additionalVisiblePlaneboundRows <= 0) {
            return new ArrayList<>();
        }

        Set<Integer> visibleIndices = new LinkedHashSet<>();
        List<Integer> frontier = getVisibleNodesInCurrentRow(currentRow, pathCtx);
        int visiblePlaneboundRows = 0;

        for (int row = currentRow + 1;
             visiblePlaneboundRows < pathCtx.additionalVisiblePlaneboundRows && row <= getMaxRow();
             row++) {
            frontier = getReachableNodeIndicesInRow(frontier, row);
            if (frontier.isEmpty()) {
                break;
            }

            List<Integer> visiblePlaneboundsInRow = getPlaneboundIndices(frontier);
            if (!visiblePlaneboundsInRow.isEmpty()) {
                visibleIndices.addAll(visiblePlaneboundsInRow);
                visiblePlaneboundRows++;
            }
        }

        return new ArrayList<>(visibleIndices);
    }

    public boolean isFaceDown(RogueRun run, RoguePathNode node) {
        // the endgame shows its whole round: the player chooses between the duels and the shop
        if (isEndgame() || node instanceof NodePlanebound planebound && planebound.isRevealed()) {
            return false;
        }

        RoguePathNode currentNode = run.getCurrentNode();
        int currentRow = currentNode != null ? currentNode.getRowIndex() : 0;
        int nodeIndex = nodes.indexOf(node);
        int row = node.getRowIndex();
        if (row < currentRow) {
            // Use reachability for that row without applying the current effects
            return !getVisibleNodesInCurrentRow(row, new PathUpdateContext()).contains(nodeIndex);
        }

        // Check wound effects (e.g. Wounded Eye hides planes)
        PathUpdateContext pathCtx = new PathUpdateContext();
        RogueEffectComposite.INSTANCE.onPathUpdate(pathCtx, run);
        if (pathCtx.hidePlanes && node instanceof NodePlanebound && !node.isCompleted()) {
            return true;
        }
        List<Integer> visibleNodes = row == currentRow
            ? getVisibleNodesInCurrentRow(currentRow, pathCtx)
            : getVisibleNodesInFuturePlaneboundRows(currentRow, pathCtx);
        return !visibleNodes.contains(nodeIndex);
    }

    /** Planes stay revealed. Returns the ones that were not revealed before. */
    public List<NodePlanebound> revealVisible(RogueRun run) {
        List<NodePlanebound> newlyRevealed = new ArrayList<>();
        updatePlanebounds(plane -> !plane.isRevealed() && !isFaceDown(run, plane), plane -> {
            plane.setRevealed(true);
            newlyRevealed.add(plane);
        });
        return newlyRevealed;
    }

    private List<Integer> getReachableNodeIndicesInRow(List<Integer> fromNodeIndices, int row) {
        Set<Integer> reachableInRow = new LinkedHashSet<>();
        for (Integer fromNodeIndex : fromNodeIndices) {
            for (Integer reachableIndex : getReachableNodeIndices(fromNodeIndex)) {
                if (nodes.get(reachableIndex).getRowIndex() == row) {
                    reachableInRow.add(reachableIndex);
                }
            }
        }
        return new ArrayList<>(reachableInRow);
    }

    private List<Integer> getPlaneboundIndices(List<Integer> nodeIndices) {
        List<Integer> planeboundIndices = new ArrayList<>();
        for (Integer nodeIndex : nodeIndices) {
            if (nodes.get(nodeIndex) instanceof NodePlanebound) {
                planeboundIndices.add(nodeIndex);
            }
        }
        return planeboundIndices;
    }

    private List<Integer> getNodeIndicesInRow(int row) {
        List<Integer> rowIndices = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).getRowIndex() == row) {
                rowIndices.add(i);
            }
        }
        return rowIndices;
    }

    private Integer getCompletedNodeIndexInRow(int row) {
        if (row < 0) {
            return null;
        }

        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).getRowIndex() == row && nodes.get(i).isCompleted()) {
                return i;
            }
        }
        return null;
    }

    /**
     * Count how many Planebound rows exist up to and including the given row.
     * Only counts rows that contain at least one NodePlanebound.
     * Used for calculating opponent life (life should only increase with Plane rows, not Sanctum/Bazaar).
     *
     * @param upToRow The row index to count up to (inclusive)
     * @return Number of Planebound rows from 0 to upToRow
     */
    public int countPlaneboundRowsUpTo(int upToRow) {
        int count = 0;
        for (int row = 0; row <= upToRow; row++) {
            List<RoguePathNode> rowNodes = getNodesInRow(row);
            // Check if this row contains any Planebound nodes
            boolean hasPlaneboundNode = rowNodes.stream()
                .anyMatch(NodePlanebound.class::isInstance);
            if (hasPlaneboundNode) {
                count++;
            }
        }
        return count;
    }

    /** The 0-based act of a row in a tower map, or -1 on any other map. */
    public int actOfRow(int row) {
        return isTower() ? Math.max(0, row) / floorsPerAct : -1;
    }

    /** The 0-based floor of a row inside its act in a tower map, or -1 on any other map. */
    public int floorOfRow(int row) {
        return isTower() ? Math.max(0, row) % floorsPerAct : -1;
    }

    /**
     * The battle number the mode's difficulty rules read for a stop on this row (opponent life,
     * smallest deck, which opponents may appear). On a tower every stop of an act reads as the
     * act's first battle (1, 4 or 7), so an act is as hard as its three battles were on the old map;
     * on any other map it is the number of battle rows up to the row.
     */
    public int getDifficultyBattle(int row) {
        if (isEndgame()) {
            return forge.gamemodes.rogue.RogueEndgame.DIFFICULTY_BATTLE;
        }
        return isTower() ? actOfRow(row) * 3 + 1 : countPlaneboundRowsUpTo(row);
    }

    @Override
    public String toString() {
        return "Path with " + nodes.size() + " nodes (" + getCompletedCount() + " completed)";
    }
}
