package forge.screens.home.rogue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rogue Planeswalker's own booster pack picture (phase 2 of the new look, 14/12/2026): a foil pack
 * drawn in code, colored by the set, with the set code and name. It replaces the generic card frame
 * the shop showed for boosters, and needs no downloaded image.
 */
public final class BoosterArt {

  public static final int WIDTH = 488;
  public static final int HEIGHT = 680;
  private static final int CRIMP = 34;
  private static final Map<String, BufferedImage> CACHE = new ConcurrentHashMap<>();

  private BoosterArt() {
  }

  /** The pack's main color: a hue picked from the set code, so each set keeps its own color. */
  static Color setColor(String setCode) {
    String code = setCode == null ? "" : setCode.toUpperCase(Locale.ROOT);
    float hue = (Math.floorMod(code.hashCode() * 2654435761L, 360L)) / 360f;
    return Color.getHSBColor(hue, 0.62f, 0.78f);
  }

  public static BufferedImage render(String setCode, String setName, String label) {
    String key = setCode + "|" + setName + "|" + label;
    return CACHE.computeIfAbsent(key, k -> draw(setCode, setName, label));
  }

  private static BufferedImage draw(String setCode, String setName, String label) {
    BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);

    Color base = setColor(setCode);
    Color dark = base.darker().darker();
    Color light = blend(base, Color.WHITE, 0.35f);

    // body
    RoundRectangle2D body = new RoundRectangle2D.Float(8, CRIMP - 4, WIDTH - 16, HEIGHT - 2 * CRIMP + 8, 26, 26);
    g.setPaint(new GradientPaint(0, 0, light, WIDTH, HEIGHT, dark));
    g.fill(body);

    // foil sheen: soft diagonal bands
    g.setClip(body);
    for (int i = -2; i < 6; i++) {
      int x = i * 130;
      Polygon band = new Polygon(new int[] {x, x + 60, x + 60 + HEIGHT / 2, x + HEIGHT / 2},
          new int[] {0, 0, HEIGHT, HEIGHT}, 4);
      g.setColor(new Color(255, 255, 255, i % 2 == 0 ? 34 : 16));
      g.fill(band);
    }
    g.setClip(null);

    // crimped ends
    drawCrimp(g, 0, blend(light, Color.WHITE, 0.4f), dark);
    drawCrimp(g, HEIGHT - CRIMP, blend(light, Color.WHITE, 0.4f), dark);

    // border
    g.setStroke(new BasicStroke(4f));
    g.setColor(new Color(0, 0, 0, 120));
    g.draw(body);

    // emblem with the set code
    int cx = WIDTH / 2;
    int cy = 250;
    int r = 120;
    g.setColor(new Color(0, 0, 0, 90));
    g.fill(new Ellipse2D.Float(cx - r + 6, cy - r + 8, 2 * r, 2 * r));
    g.setPaint(new GradientPaint(cx, cy - r, blend(base, Color.WHITE, 0.55f), cx, cy + r, base.darker()));
    g.fill(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    g.setStroke(new BasicStroke(6f));
    g.setColor(new Color(255, 255, 255, 200));
    g.draw(new Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    String code = setCode == null ? "?" : setCode.toUpperCase(Locale.ROOT);
    Font codeFont = RogueFonts.title(code.length() > 3 ? 78 : 98);
    drawCentered(g, code, codeFont, cy + 30, Color.WHITE, true);

    // set name, up to 3 lines
    Font nameFont = RogueFonts.title(42);
    int y = 440;
    for (String line : wrap(g, setName == null ? "" : setName, nameFont, WIDTH - 70, 3)) {
      drawCentered(g, line, nameFont, y, Color.WHITE, true);
      y += 44;
    }

    // label band
    int bandY = HEIGHT - CRIMP - 92;
    g.setColor(new Color(0, 0, 0, 150));
    g.fillRect(8, bandY, WIDTH - 16, 56);
    g.setColor(new Color(255, 255, 255, 120));
    g.fillRect(8, bandY, WIDTH - 16, 3);
    g.fillRect(8, bandY + 53, WIDTH - 16, 3);
    drawCentered(g, label == null ? "BOOSTER" : label.toUpperCase(Locale.ROOT),
        RogueFonts.bold(34), bandY + 41, Color.WHITE, false);

    g.dispose();
    return img;
  }

  private static void drawCrimp(Graphics2D g, int y, Color top, Color bottom) {
    g.setPaint(new GradientPaint(0, y, top, 0, y + CRIMP, bottom));
    g.fillRect(14, y + 4, WIDTH - 28, CRIMP - 8);
    g.setColor(new Color(0, 0, 0, 70));
    g.setStroke(new BasicStroke(2f));
    for (int x = 20; x < WIDTH - 20; x += 12) {
      g.drawLine(x, y + 8, x, y + CRIMP - 8);
    }
  }

  private static void drawCentered(Graphics2D g, String text, Font font, int baseline, Color color, boolean shadow) {
    g.setFont(font);
    FontMetrics fm = g.getFontMetrics();
    int x = (WIDTH - fm.stringWidth(text)) / 2;
    if (shadow) {
      g.setColor(new Color(0, 0, 0, 160));
      g.drawString(text, x + 3, baseline + 3);
    }
    g.setColor(color);
    g.drawString(text, x, baseline);
  }

  static List<String> wrap(Graphics2D g, String text, Font font, int maxWidth, int maxLines) {
    FontMetrics fm = g.getFontMetrics(font);
    List<String> lines = new ArrayList<>();
    StringBuilder line = new StringBuilder();
    for (String word : text.split("\\s+")) {
      String candidate = line.length() == 0 ? word : line + " " + word;
      if (fm.stringWidth(candidate) <= maxWidth || line.length() == 0) {
        line.setLength(0);
        line.append(candidate);
      } else {
        lines.add(line.toString());
        line.setLength(0);
        line.append(word);
      }
    }
    if (line.length() > 0) {
      lines.add(line.toString());
    }
    if (lines.size() > maxLines) {
      List<String> cut = new ArrayList<>(lines.subList(0, maxLines));
      cut.set(maxLines - 1, cut.get(maxLines - 1) + "…");
      return cut;
    }
    return lines;
  }

  private static Color blend(Color a, Color b, float t) {
    return new Color(
        Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
        Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
        Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
  }
}
