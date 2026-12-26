package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.localinstance.properties.ForgeConstants;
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
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;

/**
 * Where the stops of a Rogue Planeswalker tower sit and how the tower is drawn (decided 26/12/2026):
 * the climb goes from the bottom of the screen to the top, one floor per row and one place per
 * column, with a landing between acts and the mode's own tower wall behind it.
 */
final class RogueTowerLayout {

  /** The tower's wall, drawn for this fork (tools/marca-rogue/gerar-torre.py). */
  static final String BACKGROUND_FILE = ForgeConstants.RES_DIR + "rogue" + File.separator + "ui"
      + File.separator + "bg_tower.jpg";

  static final int COLUMN = 112;
  static final int ROW = 94;
  static final int LANDING = 64;
  static final int MARGIN_TOP = 70;
  static final int MARGIN_BOTTOM = 40;
  static final int SIDE = 120;

  private static BufferedImage background;
  private static boolean backgroundLoaded;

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
      int tokenY = panel instanceof RogueTowerNodePanel token
          ? (token.getKind() == RogueTowerNodePanel.Kind.BOSS ? RogueTowerNodePanel.BOSS_TOKEN
              : RogueTowerNodePanel.TOKEN) / 2 + 3
          : size.height / 2;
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

  static synchronized BufferedImage background() {
    if (!backgroundLoaded) {
      backgroundLoaded = true;
      try {
        File file = new File(BACKGROUND_FILE);
        background = file.isFile() ? ImageIO.read(file) : null;
      } catch (Exception e) {
        background = null;
      }
    }
    return background;
  }

  /** The wall, the act landings and the climbs between the stops. */
  static void paint(Graphics2D g, RogueRun run, List<NodePanel> panels, int width, int height) {
    RoguePath path = run.getPath();
    int towerLeft = Math.max(0, (width - towerWidth()) / 2);
    int towerWidth = towerWidth();

    g.setColor(new Color(12, 10, 9));
    g.fillRect(0, 0, width, height);
    BufferedImage wall = background();
    if (wall != null) {
      int w = towerWidth + 2 * SIDE;
      int h = (int) Math.round(wall.getHeight() * (w / (double) wall.getWidth()));
      int x = towerLeft - SIDE;
      // stacked from the bottom, so the ground floor always shows the same stones
      for (int y = height - h; y > -h; y -= h) {
        g.drawImage(wall, x, y, w, h, null);
      }
    }

    paintLandings(g, path, towerLeft, towerWidth);
    paintClimbs(g, run, panels);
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
    if (panel instanceof RogueTowerNodePanel token) {
      Point c = token.tokenCenter();
      return new Point(panel.getX() + c.x, panel.getY() + c.y);
    }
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
