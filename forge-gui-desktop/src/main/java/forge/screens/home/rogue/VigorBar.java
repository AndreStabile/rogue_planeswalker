package forge.screens.home.rogue;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JComponent;

/** The run's Vigor on the map (André, 26/12/2026: it was not clear there): a red bar as full as the Vigor left, with the numbers on it. */
final class VigorBar extends JComponent {
  private static final Color EMPTY = new Color(0x2A, 0x11, 0x10);
  private static final Color FULL = new Color(0xA3, 0x2C, 0x27);
  private static final Color EDGE = new Color(0xC2, 0x45, 0x3D);

  private String text = "";
  private int current;
  private int max = 1;

  VigorBar() {
    setPreferredSize(new Dimension(190, 28));
  }

  void set(int currentVigor, int maxVigor, String label) {
    current = currentVigor;
    max = Math.max(1, maxVigor);
    text = "\u2665 " + label;
    repaint();
  }

  /** How much of the bar is filled, from 0 to 1. */
  double fill() {
    return Math.max(0, Math.min(1, current / (double) max));
  }

  @Override
  protected void paintComponent(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    NeoLook.smooth(g2);
    int w = getWidth() - 1;
    int h = getHeight() - 1;
    RoundRectangle2D shape = new RoundRectangle2D.Float(0, 0, w, h, h, h);
    g2.setColor(EMPTY);
    g2.fill(shape);
    Graphics2D filled = (Graphics2D) g2.create();
    filled.clipRect(0, 0, (int) Math.round(w * fill()), h + 1);
    filled.setColor(FULL);
    filled.fill(shape);
    filled.dispose();
    g2.setColor(EDGE);
    g2.draw(shape);
    Font font = RogueFonts.bold(16);
    g2.setFont(font);
    FontMetrics fm = g2.getFontMetrics();
    int x = (w - fm.stringWidth(text)) / 2;
    int y = (h - fm.getHeight()) / 2 + fm.getAscent();
    g2.setColor(new Color(0, 0, 0, 170));
    g2.drawString(text, x + 1, y + 1);
    g2.setColor(Color.WHITE);
    g2.drawString(text, x, y);
    g2.dispose();
  }
}
