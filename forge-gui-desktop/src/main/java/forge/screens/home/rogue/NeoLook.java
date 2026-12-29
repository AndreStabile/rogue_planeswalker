package forge.screens.home.rogue;

import forge.gamemodes.rogue.awt.ManaText;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextField;

/**
 * The look of NeoForge's deck editor (André, 26/12/2026: "refaça todos os editores com a cara mais próxima possível
 * do NeoForge"), taken from its stylesheet (neo.css, .deck-builder, GPLv3, AdrianLopez98/NeoForge): dark slate
 * panels, a bronze accent, with the mode's own fonts (RogueFonts).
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
  static final Color SEGMENT_TEXT = new Color(0xc3, 0xcb, 0xd6);
  static final Color INPUT_BG = new Color(0x09, 0x0f, 0x17);
  static final Color INPUT_LINE = new Color(0x55, 0x60, 0x6e);
  static final Color FOOTER = new Color(0x0b, 0x11, 0x19);
  static final Color BADGE_TEXT = new Color(0x10, 0x15, 0x1c);
  static final Color DIM = new Color(0x8d, 0x9a, 0xab);
  static final Color CURVE_BG = new Color(0x0c, 0x13, 0x1d);
  static final Color CURVE_LOW = new Color(0x88, 0x62, 0x38);
  static final Color CURVE_HIGH = new Color(0xe3, 0xbb, 0x77);
  static final Color STATS_TITLE = new Color(0x20, 0x2c, 0x39);
  static final Color STATS_TEXT = new Color(0xd6, 0xc7, 0xad);

  /** The color of a mana letter, by its letter. */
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

  /** Source Sans 3 is drawn smaller than the Segoe UI the sizes of this look were chosen for. */
  private static final float TEXT_SCALE = 1.08f;

  static Font font(float size) {
    return RogueFonts.text(size * TEXT_SCALE);
  }

  static Font bold(float size) {
    return RogueFonts.bold(size * TEXT_SCALE);
  }

  static void smooth(Graphics2D g) {
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
  }

  static JLabel label(String text, Font font, Color color) {
    JLabel l = new RogueFonts.Label(text);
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

  /** The buttons of the deck screens, in RogueButtons' look: the lit main action, the steel ones, the options that light
   *  up from below, the round color filter and the outlined themes. */
  static final class Button extends JButton {
    /** The room around the main action for its glow. */
    private static final int GLOW = 6;

    enum Kind { PRIMARY, SECONDARY, SEGMENT, FILTER, STEPPER, CHIP }

    private final Kind kind;
    private final RogueButtons.Tone tone;
    private boolean on;
    private boolean hover;

    Button(String text, Kind kind) {
      this(text, kind, RogueButtons.Tone.BLUE);
    }

    Button(String text, Kind kind, RogueButtons.Tone tone) {
      super(text);
      this.kind = kind;
      this.tone = tone;
      setContentAreaFilled(false);
      setBorderPainted(false);
      setFocusPainted(false);
      setOpaque(false);
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      switch (kind) {
        case PRIMARY: setFont(RogueFonts.title(19)); break;
        case FILTER: case STEPPER: setFont(bold(14)); break;
        case SECONDARY: setFont(bold(12.5f)); break;
        default: setFont(bold(11.5f)); break;
      }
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
    public FontMetrics getFontMetrics(Font font) {
      return RogueFonts.metrics(font);
    }

    @Override
    public Dimension getPreferredSize() {
      FontMetrics fm = getFontMetrics(getFont());
      int w = fm.stringWidth(getText());
      switch (kind) {
        case PRIMARY: return new Dimension(w + 2 * (GLOW + 26), 36 + 2 * GLOW);
        case SEGMENT: return new Dimension(w + 20, 30);
        case CHIP: return new Dimension(w + 26, 30);
        case FILTER: return new Dimension(38, 38);
        case STEPPER: return new Dimension(26, 26);
        default: return new Dimension(w + 40, 36);
      }
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      smooth(g2);
      int w = getWidth();
      int h = getHeight();
      boolean enabled = isEnabled();
      boolean over = hover && enabled;
      Color text = Color.WHITE;
      Color shade = null;
      if (!enabled && kind != Kind.FILTER) {
        g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(0.42f));
      }
      switch (kind) {
        case PRIMARY:
          RogueButtons.pill(g2, GLOW, GLOW, w - 2 * GLOW, h - 2 * GLOW, tone, false, over, enabled);
          shade = RogueButtons.shade(tone);
          break;
        case SEGMENT:
          if (on) {
            RogueButtons.litPanel(g2, 0, 0, w, h, 8, tone);
          } else {
            RogueButtons.darkPanel(g2, 0, 0, w, h, 8, over);
            text = SEGMENT_TEXT;
          }
          break;
        case CHIP:
          if (on) {
            RogueButtons.chosenPill(g2, 0, 0, w, h, tone);
          } else {
            RogueButtons.outline(g2, 0, 0, w, h, RogueButtons.Tone.ORANGE, over, false);
          }
          break;
        case FILTER: {
          // the color's mana symbol, dim until chosen, with a ring of fire once it is
          int size = Math.min(w, h);
          Graphics2D dim = (Graphics2D) g2.create();
          dim.setComposite(java.awt.AlphaComposite.SrcOver.derive(!enabled ? 0.3f : on ? 1f : hover ? 0.85f : 0.55f));
          ManaText.drawSymbol(dim, getText(), 5, 5, size - 10);
          dim.dispose();
          if (on) {
            RogueButtons.fireRing(g2, 0, 0, size);
          }
          g2.dispose();
          return;
        }
        case STEPPER:
          RogueButtons.step(g2, 0, 0, w, h, over);
          break;
        default:
          RogueButtons.outline(g2, 0, 0, w, h, tone, over, false);
          break;
      }
      g2.setFont(getFont());
      FontMetrics fm = g2.getFontMetrics();
      String label = fit(getText(), fm, w - 8);
      RogueButtons.write(g2, label, (w - fm.stringWidth(label)) / 2f, RogueButtons.baseline(h, fm), text, shade);
      g2.dispose();
    }
  }

  /** One line of text with mana symbols such as {W} as pictures. */
  static final class SymbolLabel extends JLabel {
    SymbolLabel(Font font, Color color) {
      super(" ");
      setFont(font);
      setForeground(color);
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      smooth(g2);
      g2.setFont(getFont());
      g2.setColor(getForeground());
      FontMetrics fm = g2.getFontMetrics();
      ManaText.draw(g2, getText(), 0, (getHeight() + fm.getAscent() - fm.getDescent()) / 2f);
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
