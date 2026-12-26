package forge.screens.home.rogue;

import forge.localinstance.properties.ForgeConstants;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;

/**
 * The look of NeoForge's deck editor (André, 26/12/2026: "refaça todos os editores com a cara mais próxima possível
 * do NeoForge"), taken from its stylesheet (neo.css, .deck-builder, GPLv3, AdrianLopez98/NeoForge): dark slate
 * panels, a bronze accent, Segoe UI or else Inter (SIL Open Font License, bundled in res/rogue/ui/fonts).
 */
final class NeoLook {

  private NeoLook() { }

  static final Color BG_TOP = new Color(0x24, 0x2b, 0x35);
  static final Color BG_MID = new Color(0x10, 0x15, 0x1c);
  static final Color BG_DEEP = new Color(0x09, 0x0e, 0x14);
  static final Color HEADER_LINE = new Color(0x4a, 0x3c, 0x2c);
  static final Color ACCENT = new Color(0xd4, 0xa4, 0x66);
  static final Color TITLE = new Color(0xf2, 0xea, 0xdb);
  static final Color SUMMARY = new Color(0xb7, 0xc2, 0xcf);
  static final Color WARN = new Color(0xe2, 0xb7, 0x75);
  static final Color CAPTION = new Color(0xcb, 0xb9, 0x92);
  static final Color CATALOGUE_BG = new Color(10, 15, 22, 122);
  static final Color CATALOGUE_LINE = new Color(0x34, 0x39, 0x43);
  static final Color DECK_TOP = new Color(0x20, 0x2b, 0x38);
  static final Color DECK_BOTTOM = new Color(0x10, 0x17, 0x21);
  static final Color DECK_LINE = new Color(0x74, 0x60, 0x44);
  static final Color DECK_COUNT = new Color(0xf3, 0xd5, 0xa4);
  static final Color GROUP = new Color(0xca, 0xb7, 0x92);
  static final Color ROW = new Color(0x20, 0x2a, 0x35);
  static final Color ROW_NAME = new Color(0xf5, 0xf0, 0xe6);
  static final Color ROW_QTY = new Color(0xf0, 0xca, 0x8f);
  static final Color STEPPER_BG = new Color(8, 12, 18, 209);
  static final Color STEPPER_LINE = new Color(0x6b, 0x63, 0x55);
  static final Color STEPPER_TEXT = new Color(0xf4, 0xe6, 0xcc);
  static final Color STEPPER_HOVER = new Color(0x9c, 0x77, 0x3f);
  static final Color SEGMENT_BG = new Color(0x20, 0x28, 0x32);
  static final Color SEGMENT_TEXT = new Color(0xc3, 0xcb, 0xd6);
  static final Color SEGMENT_LINE = new Color(0x40, 0x4a, 0x56);
  static final Color SEGMENT_ON_BG = new Color(0x70, 0x55, 0x32);
  static final Color SEGMENT_ON_TEXT = new Color(0xff, 0xf2, 0xda);
  static final Color INPUT_BG = new Color(0x09, 0x0f, 0x17);
  static final Color INPUT_LINE = new Color(0x55, 0x60, 0x6e);
  static final Color FOOTER = new Color(0x0b, 0x11, 0x19);
  static final Color SECONDARY_LINE = new Color(0x71, 0x61, 0x49);
  static final Color SECONDARY_TEXT = new Color(0xe0, 0xd6, 0xc4);
  static final Color PRIMARY_TOP = new Color(0xed, 0xc6, 0x8a);
  static final Color PRIMARY_BOTTOM = new Color(0xbe, 0x8a, 0x45);
  static final Color PRIMARY_LINE = new Color(0xf5, 0xd6, 0x9f);
  static final Color PRIMARY_TEXT = new Color(0x16, 0x14, 0x0f);
  static final Color BADGE_TEXT = new Color(0x10, 0x15, 0x1c);
  static final Color DIM = new Color(0x8d, 0x9a, 0xab);
  static final Color CURVE_BG = new Color(0x0c, 0x13, 0x1d);
  static final Color CURVE_LOW = new Color(0x88, 0x62, 0x38);
  static final Color CURVE_HIGH = new Color(0xe3, 0xbb, 0x77);
  static final Color STATS_TITLE = new Color(0x20, 0x2c, 0x39);
  static final Color STATS_TEXT = new Color(0xd6, 0xc7, 0xad);

  /** The mana pips: the symbol's color, and gray for generic and colorless. */
  static Color pip(String symbol) {
    if (symbol.length() == 1) {
      switch (symbol.charAt(0)) {
        case 'W': return new Color(0xf0, 0xe9, 0xc6);
        case 'U': return new Color(0x88, 0xc4, 0xe7);
        case 'B': return new Color(0xb4, 0xa6, 0xbc);
        case 'R': return new Color(0xe6, 0x98, 0x7e);
        case 'G': return new Color(0x98, 0xc7, 0xa1);
        default: break;
      }
    }
    return new Color(0xc0, 0xc6, 0xcd);
  }

  /** The color filter's ring, by its letter. */
  static Color filter(char c) {
    switch (c) {
      case 'W': return new Color(0xF5, 0xF0, 0xDC);
      case 'U': return new Color(0x7F, 0xB4, 0xDC);
      case 'B': return new Color(0xA7, 0x9E, 0xA0);
      case 'R': return new Color(0xE2, 0x8B, 0x75);
      case 'G': return new Color(0x7F, 0xBE, 0x94);
      default: return new Color(0xBD, 0xC5, 0xCC);
    }
  }

  private static Font regular;
  private static Font bold;

  private static synchronized void loadFonts() {
    if (regular != null) {
      return;
    }
    String[] families = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
    if (Arrays.asList(families).contains("Segoe UI")) {
      regular = new Font("Segoe UI", Font.PLAIN, 13);
      bold = new Font("Segoe UI", Font.BOLD, 13);
      return;
    }
    try {
      File dir = new File(ForgeConstants.RES_DIR, "rogue/ui/fonts");
      regular = Font.createFont(Font.TRUETYPE_FONT, new File(dir, "Inter-Regular.ttf"));
      bold = Font.createFont(Font.TRUETYPE_FONT, new File(dir, "Inter-Bold.ttf"));
    } catch (Exception e) {
      regular = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
      bold = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    }
  }

  static Font font(float size) {
    loadFonts();
    return regular.deriveFont(Font.PLAIN, size);
  }

  static Font bold(float size) {
    loadFonts();
    return bold.deriveFont(Font.BOLD, size);
  }

  static void smooth(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
  }

  static JLabel label(String text, Font font, Color color) {
    JLabel l = new JLabel(text);
    l.setFont(font);
    l.setForeground(color);
    return l;
  }

  /** Text that does not fit is cut with an ellipsis. */
  static String fit(String text, FontMetrics fm, int width) {
    if (fm.stringWidth(text) <= width) {
      return text;
    }
    String cut = text;
    while (cut.length() > 1 && fm.stringWidth(cut + "\u2026") > width) {
      cut = cut.substring(0, cut.length() - 1);
    }
    return cut + "\u2026";
  }

  static JTextField input(String prompt) {
    JTextField f = new JTextField() {
      @Override
      protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (getText().isEmpty() && !isFocusOwner()) {
          Graphics2D g2 = (Graphics2D) g.create();
          smooth(g2);
          g2.setColor(DIM);
          g2.setFont(getFont());
          g2.drawString(prompt, getInsets().left, (getHeight() + g2.getFontMetrics().getAscent()) / 2 - 2);
          g2.dispose();
        }
      }
    };
    f.setFont(font(13));
    f.setForeground(TITLE);
    f.setCaretColor(TITLE);
    f.setBackground(INPUT_BG);
    f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(INPUT_LINE),
        BorderFactory.createEmptyBorder(8, 12, 8, 12)));
    return f;
  }

  /** NeoForge's buttons: primary (bronze gradient), secondary (outlined), segment (on or off) and the round color
   *  filter. */
  static final class Button extends JButton {
    enum Kind { PRIMARY, SECONDARY, SEGMENT, FILTER, STEPPER }

    private final Kind kind;
    private boolean on;
    private boolean hover;

    Button(String text, Kind kind) {
      super(text);
      this.kind = kind;
      setContentAreaFilled(false);
      setBorderPainted(false);
      setFocusPainted(false);
      setOpaque(false);
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      setFont(kind == Kind.PRIMARY || kind == Kind.FILTER || kind == Kind.STEPPER ? bold(kind == Kind.PRIMARY ? 13 : 14)
          : font(kind == Kind.SEGMENT ? 11.5f : 12));
      addMouseListener(new MouseAdapter() {
        @Override
        public void mouseEntered(MouseEvent e) {
          hover = true;
          repaint();
        }

        @Override
        public void mouseExited(MouseEvent e) {
          hover = false;
          repaint();
        }
      });
    }

    void setOn(boolean value) {
      on = value;
      repaint();
    }

    boolean isOn() {
      return on;
    }

    @Override
    public Dimension getPreferredSize() {
      FontMetrics fm = getFontMetrics(getFont());
      int w = fm.stringWidth(getText());
      switch (kind) {
        case PRIMARY: return new Dimension(w + 48, 38);
        case SEGMENT: return new Dimension(w + 20, 30);
        case FILTER: return new Dimension(34, 34);
        case STEPPER: return new Dimension(26, 26);
        default: return new Dimension(w + 26, 32);
      }
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      smooth(g2);
      int w = getWidth();
      int h = getHeight();
      boolean enabled = isEnabled();
      Color text;
      switch (kind) {
        case PRIMARY:
          g2.setPaint(hover && enabled ? new Color(0xf1, 0xce, 0x93) : new GradientPaint(0, 0, PRIMARY_TOP, 0, h, PRIMARY_BOTTOM));
          g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
          g2.setColor(PRIMARY_LINE);
          g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
          text = PRIMARY_TEXT;
          break;
        case SEGMENT:
          g2.setColor(on ? SEGMENT_ON_BG : SEGMENT_BG);
          g2.fillRoundRect(0, 0, w - 1, h - 1, 8, 8);
          g2.setColor(on ? ACCENT : hover ? DIM : SEGMENT_LINE);
          g2.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
          text = on ? SEGMENT_ON_TEXT : SEGMENT_TEXT;
          break;
        case FILTER: {
          Color ring = filter(getText().charAt(0));
          g2.setColor(on ? new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), 60) : new Color(0x20, 0x28, 0x32));
          g2.fillOval(1, 1, w - 3, h - 3);
          g2.setStroke(new BasicStroke(on ? 2.2f : 1.2f));
          g2.setColor(ring);
          g2.drawOval(1, 1, w - 3, h - 3);
          text = ring;
          break;
        }
        case STEPPER:
          g2.setColor(hover && enabled ? STEPPER_HOVER : STEPPER_BG);
          g2.fillRoundRect(0, 0, w - 1, h - 1, 6, 6);
          g2.setColor(STEPPER_LINE);
          g2.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);
          text = STEPPER_TEXT;
          break;
        default:
          g2.setColor(hover && enabled ? DIM : SECONDARY_LINE);
          g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
          text = hover && enabled ? TITLE : SECONDARY_TEXT;
          break;
      }
      if (!enabled) {
        text = new Color(text.getRed(), text.getGreen(), text.getBlue(), 90);
      }
      g2.setFont(getFont());
      g2.setColor(text);
      FontMetrics fm = g2.getFontMetrics();
      String label = getText();
      g2.drawString(label, (w - fm.stringWidth(label)) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
      g2.dispose();
    }
  }

  /** A thin dark scroll bar with a bronze thumb, as the editor's lists. */
  static void darkScrollBar(javax.swing.JScrollPane pane) {
    javax.swing.JScrollBar bar = pane.getVerticalScrollBar();
    bar.setOpaque(false);
    bar.setPreferredSize(new Dimension(10, 0));
    bar.setUI(new javax.swing.plaf.basic.BasicScrollBarUI() {
      @Override
      protected void paintTrack(Graphics g, javax.swing.JComponent c, java.awt.Rectangle r) {
        // no track: the panel shows through
      }

      @Override
      protected void paintThumb(Graphics g, javax.swing.JComponent c, java.awt.Rectangle r) {
        if (r.isEmpty()) {
          return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        smooth(g2);
        g2.setColor(new Color(212, 164, 102, isDragging ? 200 : 110));
        g2.fillRoundRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4, 6, 6);
        g2.dispose();
      }

      @Override
      protected JButton createDecreaseButton(int orientation) {
        return zero();
      }

      @Override
      protected JButton createIncreaseButton(int orientation) {
        return zero();
      }

      private JButton zero() {
        JButton b = new JButton();
        b.setPreferredSize(new Dimension(0, 0));
        b.setMinimumSize(new Dimension(0, 0));
        b.setMaximumSize(new Dimension(0, 0));
        return b;
      }
    });
  }
}
