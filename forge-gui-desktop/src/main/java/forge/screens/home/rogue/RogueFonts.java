package forge.screens.home.rogue;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.swing.JLabel;

import forge.localinstance.properties.ForgeConstants;
import forge.toolbox.FLabel;

/**
 * The mode's fonts, bundled in res/rogue/ui/fonts (all SIL Open Font License): titles in Grenze with
 * Source Sans 3's digits ("Rogue Title", made by tools/fontes-rogue/gerar-fontes.py), everything
 * else, numbers included, in Source Sans 3.
 */
public final class RogueFonts {
  static final String TITLE_FILE = "RogueTitle-Bold.ttf";
  static final String TEXT_FILE = "SourceSans3-Regular.ttf";
  static final String BOLD_FILE = "SourceSans3-Bold.ttf";
  /** Grenze is drawn smaller than the text font at the same size. */
  private static final float LABEL_TITLE_SCALE = 1.2f;

  private static final Graphics2D MEASURE = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();

  static {
    smoothText(MEASURE);
  }

  private static Font title;
  private static Font text;
  private static Font bold;

  private RogueFonts() {
  }

  /** The path of the text font, for the skin's base font in the standalone version. */
  public static String textFile() {
    load();
    return new File(directory(), TEXT_FILE).getPath();
  }

  public static Font title(float size) {
    load();
    return title.deriveFont(size);
  }

  public static Font text(float size) {
    load();
    return text.deriveFont(size);
  }

  static Font bold(float size) {
    load();
    return bold.deriveFont(size);
  }

  /** Sets a heading label in the title font, and returns it. */
  static FLabel asTitle(FLabel label) {
    label.setFont(title(Math.round(label.getFont().getSize2D() * LABEL_TITLE_SCALE)));
    return label;
  }

  /** The bold cut for the skin's bold text in the standalone version, so it is not a thickened regular. */
  public static Font skinFont(Font base, int style, int size) {
    if ((style & Font.BOLD) != 0 && isOwn(base)) {
      return bold(size).deriveFont(style & ~Font.BOLD);
    }
    return base.deriveFont(style, size);
  }

  /** True for the mode's bundled fonts, whose letters need fractional spacing to look even at small sizes. */
  public static boolean isOwn(Font font) {
    if (font == null) {
      return false;
    }
    String family = font.getFamily();
    return "Source Sans 3".equals(family) || "Rogue Title".equals(family);
  }

  /** Measures with the same fractional spacing that smoothText draws with. */
  public static synchronized FontMetrics metrics(Font font) {
    return MEASURE.getFontMetrics(font);
  }

  public static void smoothText(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
  }

  /** A plain label in one of the mode's fonts. */
  static final class Label extends JLabel {
    Label(String text) {
      super(text);
    }

    @Override
    public FontMetrics getFontMetrics(Font font) {
      return metrics(font);
    }

    @Override
    protected void paintComponent(Graphics g) {
      smoothText((Graphics2D) g);
      super.paintComponent(g);
    }
  }

  private static File directory() {
    return new File(ForgeConstants.RES_DIR, "rogue/ui/fonts");
  }

  private static synchronized void load() {
    if (title == null) {
      text = read(TEXT_FILE, new Font(Font.SANS_SERIF, Font.PLAIN, 1));
      bold = read(BOLD_FILE, new Font(Font.SANS_SERIF, Font.BOLD, 1));
      title = read(TITLE_FILE, new Font(Font.SERIF, Font.BOLD, 1));
    }
  }

  private static Font read(String name, Font otherwise) {
    try {
      Font font = Font.createFont(Font.TRUETYPE_FONT, new File(directory(), name));
      // labels with HTML look their font up by name
      GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
      return font;
    } catch (Exception e) {
      System.err.println("Rogue Planeswalker: can't read the font " + name + ": " + e.getMessage());
      return otherwise;
    }
  }
}
