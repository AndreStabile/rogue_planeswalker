package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.toolbox.FSkin;
import forge.util.Localizer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where the stops of a Rogue Planeswalker tower sit and how the tower is drawn (decided 26/12/2026):
 * the climb goes from the bottom of the screen to the top, one floor per row and one place per
 * column, with a landing between acts, over the map's usual background.
 */
final class RogueTowerLayout {

  static final int COLUMN = 170;
  static final int ROW = 150;
  static final int LANDING = 64;
  static final int MARGIN_TOP = 70;
  static final int MARGIN_BOTTOM = 40;
  static final int SIDE = 90;


  private RogueTowerLayout() {
  }

  static int columns() {
    return forge.gamemodes.rogue.path.RoguePathGenerator.TOWER_COLUMNS;
  }

  static int towerWidth() {
    return columns() * COLUMN + 2 * SIDE;
  }

  static int lastRow(RoguePath path) {
    int last = 0;
    for (RoguePathNode node : path.getNodes()) {
      last = Math.max(last, node.getRowIndex());
    }
    return last;
  }

  /** The vertical center of a row's tokens: row 0 at the bottom, the last row at the top. */
  static int rowCenter(RoguePath path, int row) {
    int last = lastRow(path);
    int lastAct = path.actOfRow(last);
    return MARGIN_TOP + (last - row) * ROW + (lastAct - path.actOfRow(row)) * LANDING + ROW / 2;
  }

  static Dimension preferredSize(RoguePath path) {
    return new Dimension(towerWidth(), rowCenter(path, 0) + ROW / 2 + MARGIN_BOTTOM);
  }

  static int left(int width) {
    return Math.max(0, (width - towerWidth()) / 2) + SIDE;
  }

  /** Each stop's bounds, in the order of the path's nodes. */
  static List<Rectangle> bounds(RoguePath path, List<NodePanel> panels, int width) {
    List<Rectangle> out = new ArrayList<>();
    List<RoguePathNode> nodes = path.getNodes();
    int left = left(width);
    for (int i = 0; i < nodes.size() && i < panels.size(); i++) {
      RoguePathNode node = nodes.get(i);
      NodePanel panel = panels.get(i);
      Dimension size = panel.getPreferredSize();
      int centerX = left + node.getColumnIndex() * COLUMN + COLUMN / 2;
      int tokenY = size.height / 2;
      out.add(new Rectangle(centerX - size.width / 2, rowCenter(path, node.getRowIndex()) - tokenY,
          size.width, size.height));
    }
    return out;
  }

  /** The stops the player may climb to now. */
  static Set<RoguePathNode> available(RogueRun run) {
    Set<RoguePathNode> out = new HashSet<>();
    RoguePath path = run.getPath();
    if (path == null || run.isRunComplete()) {
      return out;
    }
    RoguePathNode current = run.getCurrentNode();
    if (current == null) {
      out.addAll(path.getNodesInRow(0));
    } else if (current.isCompleted()) {
      out.addAll(path.getReachableNodes(current));
    } else {
      for (int index : path.getVisibleNodesInCurrentRow(current.getRowIndex(), null)) {
        out.add(path.getNode(index));
      }
    }
    return out;
  }

  /** The act bands, the act landings and the climbs between the stops. */
  static void paint(Graphics2D g, RogueRun run, List<NodePanel> panels, int width, int height) {
    RoguePath path = run.getPath();
    int towerLeft = Math.max(0, (width - towerWidth()) / 2);
    int towerWidth = towerWidth();

    paintActBands(g, path, towerLeft, towerWidth);

    paintLandings(g, path, towerLeft, towerWidth);
    paintClimbs(g, run, panels);
  }

  /**
   * The map's earlier look (André, 26/12/2026: keep the old background, not a tower wall): the screen's own texture
   * shows through, with a faint band behind each act.
   */
  private static void paintActBands(Graphics2D g, RoguePath path, int towerLeft, int towerWidth) {
    int last = lastRow(path);
    int acts = path.actOfRow(last) + 1;
    int floors = path.getFloorsPerAct();
    for (int act = 0; act < acts; act++) {
      int top = rowCenter(path, Math.min(last, act * floors + floors - 1)) - ROW / 2 - 10;
      int bottom = rowCenter(path, act * floors) + ROW / 2 + 8 + LANDING - 6;
      int left = towerLeft + SIDE - 40;
      int width = towerWidth - 2 * SIDE + 80;
      g.setColor(new Color(255, 255, 255, act % 2 == 1 ? 18 : 30));
      g.fillRoundRect(left, top, width, bottom - top, 24, 24);
      g.setColor(new Color(255, 255, 255, 60));
      g.setStroke(new BasicStroke(1.5f));
      g.drawRoundRect(left, top, width, bottom - top, 24, 24);
    }
  }

  private static void paintLandings(Graphics2D g, RoguePath path, int towerLeft, int towerWidth) {
    int last = lastRow(path);
    int acts = path.actOfRow(last) + 1;
    int floors = path.getFloorsPerAct();
    Font font = FSkin.getRelativeBoldFont(18).getBaseFont();
    Font small = font.deriveFont(Font.PLAIN, 12f);
    Localizer loc = Localizer.getInstance();
    for (int act = 0; act < acts; act++) {
      int bottomRow = act * floors;
      int y = rowCenter(path, bottomRow) + ROW / 2 + 8;
      // a stone landing at the foot of each act
      int lx = towerLeft + SIDE - 30;
      int lw = towerWidth - 2 * SIDE + 60;
      g.setPaint(new GradientPaint(0, y, new Color(70, 52, 36, 230), 0, y + 18, new Color(28, 22, 18, 230)));
      g.fillRect(lx, y, lw, 18);
      g.setColor(new Color(176, 132, 82));
      g.setStroke(new BasicStroke(2f));
      g.drawLine(lx, y, lx + lw, y);
      String label = loc.getMessage("lblRogueStdActLabel", act + 1);
      g.setFont(font);
      FontMetrics fm = g.getFontMetrics();
      int tx = towerLeft + SIDE + (towerWidth - 2 * SIDE - fm.stringWidth(label)) / 2;
      int ty = y + 18 + fm.getAscent() + 4;
      if (act == 0) {
        ty = y + 18 + fm.getAscent() + 2;
      }
      g.setColor(new Color(0, 0, 0, 180));
      g.drawString(label, tx + 1, ty + 1);
      g.setColor(new Color(232, 196, 120));
      g.drawString(label, tx, ty);
      g.setFont(small);
      String sub = loc.getMessage("lblRogueStdTowerFloors", floors);
      FontMetrics sm = g.getFontMetrics();
      g.setColor(new Color(220, 206, 180, 190));
      g.drawString(sub, towerLeft + SIDE + (towerWidth - 2 * SIDE - sm.stringWidth(sub)) / 2, ty + 15);
    }
  }

  private static void paintClimbs(Graphics2D g, RogueRun run, List<NodePanel> panels) {
    RoguePath path = run.getPath();
    List<RoguePathNode> nodes = path.getNodes();
    Set<RoguePathNode> available = available(run);
    RoguePathNode current = run.getCurrentNode();
    for (int i = 0; i < nodes.size() && i < panels.size(); i++) {
      RoguePathNode from = nodes.get(i);
      Point a = center(panels.get(i));
      for (int to : path.getReachableNodeIndices(i)) {
        if (to >= panels.size()) {
          continue;
        }
        RoguePathNode target = nodes.get(to);
        // the boss of an act leads to the whole floor above; drawn faint, it would cross every climb
        if (path.getNodesInRow(from.getRowIndex()).size() == 1 && path.floorOfRow(from.getRowIndex())
            == path.getFloorsPerAct() - 1) {
          continue;
        }
        Point b = center(panels.get(to));
        boolean walked = from.isCompleted() && target.isCompleted();
        boolean next = from == current && from.isCompleted() && available.contains(target);
        Color color = next ? new Color(255, 196, 96, 235) : walked ? new Color(214, 160, 90, 220)
            : new Color(150, 128, 104, 120);
        g.setColor(color);
        g.setStroke(new BasicStroke(next ? 3.2f : walked ? 3f : 2f, BasicStroke.CAP_ROUND,
            BasicStroke.JOIN_ROUND, 1f, walked || next ? null : new float[] {6f, 6f}, 0f));
        g.drawLine(a.x, a.y, b.x, b.y);
      }
    }
  }

  private static Point center(NodePanel panel) {
    return new Point(panel.getX() + panel.getWidth() / 2, panel.getY() + panel.getHeight() / 2);
  }

  /** The area to scroll to: the stops ahead, or the current one. */
  static Rectangle focus(RogueRun run, List<NodePanel> panels) {
    Rectangle focus = null;
    Set<RoguePathNode> available = available(run);
    RoguePathNode current = run.getCurrentNode();
    for (NodePanel panel : panels) {
      if (available.contains(panel.getNode()) || panel.getNode() == current) {
        Rectangle r = panel.getBounds();
        focus = focus == null ? new Rectangle(r) : focus.union(r);
      }
    }
    if (focus != null) {
      focus.grow(0, ROW);
    }
    return focus;
  }
}
