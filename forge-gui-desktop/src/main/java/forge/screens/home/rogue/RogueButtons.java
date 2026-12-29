package forge.screens.home.rogue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.TexturePaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import org.tinylog.Logger;

import forge.Singletons;
import forge.localinstance.properties.ForgeConstants;
import forge.gui.framework.FScreen;
import forge.toolbox.FButton;

/**
 * The buttons of the mode outside the match, after MTG Arena's (André, 29/12/2026): the main action is a pill of liquid
 * light, the others are black with a thread of silver. Orange everywhere, cobalt and steel on the deck screens. The page of
 * the browser version draws the same in rogue-buttons.css; the textures come from tools/botoes-rogue/gerar-texturas.py.
 */
public final class RogueButtons {

  /** The two color sets: orange as Arena's "Play", blue as its "Edit Deck". */
  enum Tone {
    ORANGE("orange", new Color(0x2a, 0x12, 0x06), new Color(0xff, 0x6a, 0x13), new Color(0xff, 0xf0, 0xc8), new Color(0xff, 0xc2, 0x1f)),
    BLUE("blue", new Color(0x0c, 0x10, 0x40), new Color(0x3f, 0x51, 0xff), new Color(0xdf, 0xe8, 0xff), new Color(0x9f, 0xc4, 0xff));

    private final String file;
    private final Color shade;
    private final Color lit;
    private final Color hot;
    private final Color core;

    Tone(String file, Color shade, Color lit, Color hot, Color core) {
      this.file = file;
      this.shade = shade;
      this.lit = lit;
      this.hot = hot;
      this.core = core;
    }
  }

  /** What a skin button is for, when it is not a plain one. */
  enum Role { PRIMARY, DANGER }

  private static final String ROLE = "rogue.buttonRole";

  /** The halo pictures: a pill 100 px high with this much glow around it. */
  private static final int WIDE_MARGIN = 48;
  private static final int TIGHT_MARGIN = 20;
  /** The share of a button's height left free around a pill that has to keep its glow inside the button. */
  private static final float TIGHT_SHARE = 0.115f;
  /** From this height on a button holds more than a line of text, and gets rounded corners instead of round ends. */
  private static final int TALL = 58;

  private static final Color SILVER = new Color(0xb9, 0xc2, 0xc6);
  private static final Color SILVER_TOP = new Color(0xf4, 0xf7, 0xf8);
  private static final Color BLACK = new Color(6, 6, 8, 235);
  private static final Color BLACK_OVER = new Color(34, 33, 38, 240);
  private static final Color DANGER_LINE = new Color(0xe0, 0x54, 0x43);
  private static final Color DANGER_TEXT = new Color(0xff, 0xb0, 0xa3);
  private static final Color TEXT = Color.WHITE;

  private static final Map<String, BufferedImage> PICTURES = new HashMap<>();
  private static final Map<String, BufferedImage> SCALED = new HashMap<>();
  private static boolean installed;
  /** The battle is over and its result is on screen, over the board. */
  private static boolean resultShown;

  private RogueButtons() {
  }

  /** Gives every skin button outside the match this look. Only the version that holds nothing but this mode calls it. */
  public static void install() {
    installed = true;
    FButton.setLook(RogueButtons::paint);
  }

  public static boolean isInstalled() {
    return installed;
  }

  /** The main action of a dialog or of a screen. */
  public static void markPrimary(FButton button) {
    button.putClientProperty(ROLE, Role.PRIMARY);
  }

  /** One of the other actions, although the dialog opens with the focus on it. */
  static void markPlain(FButton button) {
    button.putClientProperty(ROLE, null);
  }

  /** The colors the mode gives its buttons (RogueMatchLook) already say which is the main one and which gives up. */
  static Role role(Color accent, Role marked) {
    if (RogueMatchLook.BUTTON_PRIMARY.equals(accent)) {
      return Role.PRIMARY;
    }
    if (RogueMatchLook.BUTTON_DANGER.equals(accent)) {
      return Role.DANGER;
    }
    return marked;
  }

  static void setResultShown(boolean shown) {
    resultShown = shown;
  }

  /** The match keeps its own buttons, until its result is shown. */
  private static boolean isMatchRunning() {
    if (resultShown || Singletons.getControl() == null) {
      return false;
    }
    FScreen screen = Singletons.getControl().getCurrentScreen();
    return screen != null && screen.isMatchScreen();
  }

  // ------------------------------------------------------------------ the skin's button

  private static boolean paint(FButton button, Graphics2D g, boolean hovered) {
    if (isMatchRunning()) {
      return false;
    }
    Graphics2D g2 = (Graphics2D) g.create();
    NeoLook.smooth(g2);
    boolean enabled = button.isEnabled();
    boolean over = enabled && (hovered || button.isFocusOwner());
    boolean pressed = enabled && button.getModel().isPressed();
    Role role = role(button.getAccent(), (Role) button.getClientProperty(ROLE));
    int w = button.getWidth();
    int h = button.getHeight();
    if (!enabled) {
      g2.setComposite(AlphaComposite.SrcOver.derive(0.42f));
    }
    Color text = TEXT;
    Color shade = null;
    Font font = button.getFont();
    if (button.isToggled()) {
      litPanel(g2, 0, 0, w, h, Math.min(h, 16), Tone.ORANGE);
    } else if (role == Role.PRIMARY && h < TALL) {
      float m = h * TIGHT_SHARE;
      pill(g2, m, m, w - 2 * m, h - 2 * m, Tone.ORANGE, false, over && !pressed, enabled);
      font = RogueFonts.title((h - 2 * m) * 0.56f);
      shade = Tone.ORANGE.shade;
    } else {
      // the outline keeps the height of the lit pill beside it
      float m = h < TALL ? Math.max(1f, h * TIGHT_SHARE * 0.6f) : 1f;
      outline(g2, m, m, w - 2 * m, h - 2 * m, Tone.ORANGE, over, role == Role.DANGER);
      if (role == Role.DANGER) {
        text = DANGER_TEXT;
      }
    }
    label(g2, button, font, text, shade, pressed ? 1 : 0);
    g2.dispose();
    return true;
  }

  /** The text, cut only if a smaller size does not help. A price drawn as an icon stays; the skin's small pictures go. */
  private static void label(Graphics2D g, FButton button, Font font, Color color, Color shade, int push) {
    String text = button.getText() == null ? "" : button.getText();
    javax.swing.Icon icon = button.getIcon() instanceof ImageIcon ? null : button.getIcon();
    if (text.isEmpty() && icon == null) {
      return;
    }
    int iconRoom = icon == null ? 0 : icon.getIconWidth() + 8;
    int room = button.getWidth() - iconRoom - Math.min(24, button.getHeight() / 2);
    Font used = font;
    FontMetrics fm = g.getFontMetrics(used);
    while (fm.stringWidth(text) > room && used.getSize2D() > 10) {
      used = used.deriveFont(used.getSize2D() - 0.5f);
      fm = g.getFontMetrics(used);
    }
    String shown = NeoLook.fit(text, fm, room);
    g.setFont(used);
    int x = (button.getWidth() - fm.stringWidth(shown) - iconRoom) / 2;
    write(g, shown, x, baseline(button.getHeight(), fm) + push, color, shade);
    if (icon != null) {
      icon.paintIcon(button, g, x + fm.stringWidth(shown) + 8, (button.getHeight() - icon.getIconHeight()) / 2 + push);
    }
  }

  static int baseline(int height, FontMetrics fm) {
    return Math.round((height + fm.getAscent() - fm.getDescent()) / 2f);
  }

  /** Text with Arena's hard shadow under it, when shade is not null. */
  static void write(Graphics2D g, String text, float x, float y, Color color, Color shade) {
    if (shade != null) {
      g.setColor(new Color(shade.getRed(), shade.getGreen(), shade.getBlue(), 110));
      g.drawString(text, x - 0.8f, y + 0.6f);
      g.drawString(text, x + 1.4f, y + 2.2f);
      g.setColor(shade);
      g.drawString(text, x + 0.6f, y + 1.3f);
    }
    g.setColor(color);
    g.drawString(text, x, y);
  }

  // ------------------------------------------------------------------ the shapes

  /** The main action: liquid light in a pill, with its thread and glow. A wide glow reaches almost half the height out. */
  static void pill(Graphics2D g, float x, float y, float w, float h, Tone tone, boolean wide, boolean over, boolean enabled) {
    if (w <= 0 || h <= 0) {
      return;
    }
    Shape shape = new RoundRectangle2D.Float(x, y, w, h, h, h);
    BufferedImage light = cover(tone, Math.round(w), Math.round(h));
    if (light == null) {
      g.setPaint(new GradientPaint(0, y, tone.core, 0, y + h, tone.lit));
    } else {
      g.setPaint(new TexturePaint(light, new Rectangle2D.Float(x, y, w, h)));
    }
    g.fill(shape);
    if (over) {
      g.setColor(new Color(255, 255, 255, 38));
      g.fill(shape);
    }
    BufferedImage halo = picture(tone.file + (wide ? "-halo.png" : "-halo-tight.png"));
    if (halo == null) {
      g.setColor(tone.hot);
      g.draw(shape);
    } else if (enabled) {
      nineSlice(g, halo, wide ? WIDE_MARGIN : TIGHT_MARGIN, x, y, w, h);
    }
  }

  /** The halo picture around the pill: its two round ends keep their shape and the middle stretches. */
  private static void nineSlice(Graphics2D g, BufferedImage halo, int margin, float x, float y, float w, float h) {
    int ih = halo.getHeight();
    int iw = halo.getWidth();
    float scale = h / (ih - 2f * margin);
    float m = margin * scale;
    int cap = margin + (ih - 2 * margin) / 2;
    int top = Math.round(y - m);
    int bottom = Math.round(y + h + m);
    int left = Math.round(x - m);
    int right = Math.round(x + w + m);
    int end = Math.round(cap * scale);
    if (right - left < 2 * end) {
      end = (right - left) / 2;
    }
    g.drawImage(halo, left, top, left + end, bottom, 0, 0, cap, ih, null);
    g.drawImage(halo, left + end, top, right - end, bottom, cap, 0, iw - cap, ih, null);
    g.drawImage(halo, right - end, top, right, bottom, iw - cap, 0, iw, ih, null);
  }

  /** The other actions: black with a silver thread, or steel on the deck screens. */
  static void outline(Graphics2D g, float x, float y, float w, float h, Tone tone, boolean over, boolean danger) {
    float arc = h < TALL ? h : 22;
    Shape shape = new RoundRectangle2D.Float(x + 0.6f, y + 0.6f, w - 1.2f, h - 1.2f, arc, arc);
    if (tone == Tone.BLUE) {
      steel(g, shape, y, h, over);
      return;
    }
    g.setColor(over ? BLACK_OVER : BLACK);
    g.fill(shape);
    g.setStroke(new BasicStroke(1.3f));
    if (danger) {
      g.setColor(over ? DANGER_TEXT : DANGER_LINE);
    } else {
      g.setPaint(over ? SILVER_TOP : new GradientPaint(0, y, SILVER_TOP, 0, y + h, SILVER));
    }
    g.draw(shape);
  }

  private static void steel(Graphics2D g, Shape shape, float y, float h, boolean over) {
    g.setPaint(new LinearGradientPaint(0, y, 0, y + h, new float[] {0f, 0.3f, 0.56f, 1f}, over
        ? new Color[] {new Color(0xa3, 0xb9, 0xbf), new Color(0x66, 0x7a, 0x81), new Color(0x2b, 0x36, 0x3b), new Color(0x14, 0x1b, 0x1e)}
        : new Color[] {new Color(0x7d, 0x91, 0x97), new Color(0x4c, 0x5b, 0x60), new Color(0x1c, 0x23, 0x26), new Color(0x0b, 0x0f, 0x11)}));
    g.fill(shape);
    g.setStroke(new BasicStroke(1.2f));
    g.setPaint(new LinearGradientPaint(0, y, 0, y + h, new float[] {0f, 0.5f, 1f},
        new Color[] {new Color(0xc4, 0xd3, 0xd6), new Color(0x6f, 0x8a, 0x8c), new Color(0x5c, 0x84, 0x82)}));
    g.draw(shape);
  }

  /** The + and − beside a card: a small square of steel. */
  static void step(Graphics2D g, float x, float y, float w, float h, boolean over) {
    steel(g, new RoundRectangle2D.Float(x + 0.6f, y + 0.6f, w - 1.2f, h - 1.2f, 8, 8), y, h, over);
  }

  /** An open tab or a chosen option: lit from below, with a line of white heat at its foot. */
  static void litPanel(Graphics2D g, float x, float y, float w, float h, float arc, Tone tone) {
    Shape shape = new RoundRectangle2D.Float(x, y, w, h, arc, arc);
    Graphics2D c = (Graphics2D) g.create();
    c.setPaint(new LinearGradientPaint(0, y, 0, y + h, new float[] {0f, 0.6f, 1f},
        new Color[] {new Color(0x5a, 0x59, 0x62), new Color(0x35, 0x34, 0x3b), new Color(0x22, 0x20, 0x26)}));
    c.fill(shape);
    c.clip(shape);
    c.setPaint(new RadialGradientPaint(new Rectangle2D.Float(x - w * 0.08f, y + h * 0.35f, w * 1.16f, h * 1.3f), new float[] {0f, 0.45f, 1f},
        new Color[] {alpha(tone.core, 235), alpha(tone.lit, 190), alpha(tone.lit, 0)}, java.awt.MultipleGradientPaint.CycleMethod.NO_CYCLE));
    c.fill(new Rectangle2D.Float(x, y, w, h));
    c.setColor(tone.hot);
    c.fill(new Rectangle2D.Float(x, y + h - 2.5f, w, 2.5f));
    c.dispose();
  }

  /** A tab or an option that is not chosen. */
  static void darkPanel(Graphics2D g, float x, float y, float w, float h, float arc, boolean over) {
    Shape shape = new RoundRectangle2D.Float(x + 0.5f, y + 0.5f, w - 1, h - 1, arc, arc);
    g.setPaint(new GradientPaint(0, y, over ? new Color(0x43, 0x43, 0x4b) : new Color(0x2f, 0x2f, 0x36), 0, y + h, new Color(0x19, 0x19, 0x1e)));
    g.fill(shape);
    g.setStroke(new BasicStroke(1f));
    g.setColor(new Color(0x4a, 0x4a, 0x53));
    g.draw(shape);
  }

  /** A chosen pill among many, such as a theme: its thread takes the light of the tone. */
  static void chosenPill(Graphics2D g, float x, float y, float w, float h, Tone tone) {
    Shape shape = new RoundRectangle2D.Float(x + 1.5f, y + 1.5f, w - 3, h - 3, h - 3, h - 3);
    g.setPaint(new GradientPaint(0, y, new Color(8, 8, 14), 0, y + h, alpha(tone.lit, 150)));
    g.fill(shape);
    g.setColor(alpha(tone.lit, 150));
    g.setStroke(new BasicStroke(3f));
    g.draw(shape);
    g.setColor(tone.hot);
    g.setStroke(new BasicStroke(1.3f));
    g.draw(shape);
  }

  /** The ring of fire round a chosen mana symbol, which reaches a few pixels out of the symbol. */
  static void fireRing(Graphics2D g, float x, float y, float size) {
    g.setColor(new Color(255, 106, 19, 70));
    g.setStroke(new BasicStroke(5f));
    g.draw(new Ellipse2D.Float(x + 2.5f, y + 2.5f, size - 5, size - 5));
    g.setColor(new Color(0xff, 0x8a, 0x1f));
    g.setStroke(new BasicStroke(2.6f));
    g.draw(new Ellipse2D.Float(x + 2.5f, y + 2.5f, size - 5, size - 5));
    g.setColor(new Color(0xff, 0xd3, 0x4d));
    g.setStroke(new BasicStroke(1.2f));
    g.draw(new Ellipse2D.Float(x + 3f, y + 3f, size - 6, size - 6));
  }

  static Color shade(Tone tone) {
    return tone.shade;
  }

  static Color hot(Tone tone) {
    return tone.hot;
  }

  private static Color alpha(Color c, int a) {
    return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
  }

  // ------------------------------------------------------------------ the textures

  /** The light of a tone cut to a size, as the page's background-size: cover. Null if the file is missing. */
  private static synchronized BufferedImage cover(Tone tone, int w, int h) {
    BufferedImage light = picture(tone.file + ".jpg");
    if (light == null || w < 1 || h < 1) {
      return null;
    }
    String key = tone.file + w + "x" + h;
    BufferedImage done = SCALED.get(key);
    if (done == null) {
      if (SCALED.size() > 60) {
        SCALED.clear(); // a window dragged to many sizes
      }
      double scale = Math.max((double) w / light.getWidth(), (double) h / light.getHeight());
      int sw = (int) Math.round(w / scale);
      int sh = (int) Math.round(h / scale);
      int sx = (light.getWidth() - sw) / 2;
      int sy = (light.getHeight() - sh) / 2;
      done = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = done.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      g.drawImage(light, 0, 0, w, h, sx, sy, sx + sw, sy + sh, null);
      g.dispose();
      SCALED.put(key, done);
    }
    return done;
  }

  private static synchronized BufferedImage picture(String name) {
    if (!PICTURES.containsKey(name)) {
      BufferedImage image = null;
      File file = new File(ForgeConstants.RES_DIR + "rogue" + File.separator + "ui" + File.separator + "buttons", name);
      try {
        image = ImageIO.read(file);
      } catch (IOException e) {
        Logger.warn(e, "Could not read the button picture {}", file);
      }
      PICTURES.put(name, image);
    }
    return PICTURES.get(name);
  }
}
