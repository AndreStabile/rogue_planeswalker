package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueDeckView;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.toolbox.FButton;
import forge.toolbox.FSkin;
import forge.util.ImageFetcher;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

/**
 * The run's deck, to look at (André, 26/12/2026, after the deck view of NeoForge's Ascent mode): the cards,
 * lands and average cost, how many of each type, the cards in groups by cost or by type, and a click on a card
 * to give it another art. The deck itself changes only through rewards, the shop and rests.
 */
final class RogueDeckViewer {

  private static final int COLUMNS = 8;
  private static final int CARD_W = 146;
  private static final int CARD_H = 204;
  private static final Color BACK = new Color(18, 16, 22);
  private static final Color TEXT = new Color(236, 226, 204);
  private static final Color GOLD = new Color(232, 196, 120);

  private final RogueRun run;
  private final JDialog dialog;
  private final JPanel body = new JPanel(new BorderLayout());

  private RogueDeckViewer(RogueRun run, Component parent) {
    this.run = run;
    this.dialog = new JDialog(JOptionPane.getFrameForComponent(parent),
        RogueStandard.message("lblRogueStdDeckTitle"), true);
    body.setBackground(BACK);
    dialog.setContentPane(body);
    build();
    dialog.setSize(Math.min(1400, COLUMNS * (CARD_W + 10) + 80), 860);
    dialog.setLocationRelativeTo(dialog.getOwner());
  }

  /** Opens the viewer over the map and waits until it is closed. */
  static void show(RogueRun run, Component parent) {
    if (run == null || run.getCurrentDeck() == null) {
      return;
    }
    new RogueDeckViewer(run, parent).dialog.setVisible(true);
  }

  private void build() {
    body.removeAll();
    List<PaperCard> cards = RogueDeckView.sorted(run.getCurrentDeck(), RogueDeckView.byType());

    JPanel head = new JPanel();
    head.setOpaque(false);
    head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
    head.setBorder(BorderFactory.createEmptyBorder(14, 20, 8, 20));
    head.add(centered(label(RogueStandard.message("lblRogueStdDeckTitle").toUpperCase(java.util.Locale.ROOT), 20,
        Font.BOLD, GOLD)));
    head.add(Box.createVerticalStrut(4));
    head.add(centered(label(RogueDeckView.stats(cards), 14, Font.PLAIN, TEXT)));
    head.add(centered(label(RogueDeckView.typeLine(cards), 13, Font.PLAIN, new Color(200, 190, 170))));
    head.add(Box.createVerticalStrut(6));
    JPanel order = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
    order.setOpaque(false);
    order.add(sortButton(false));
    order.add(sortButton(true));
    head.add(order);
    head.add(Box.createVerticalStrut(4));
    head.add(centered(label(RogueStandard.message("lblRogueStdDeckArtHint"), 12, Font.ITALIC,
        new Color(180, 170, 150))));
    body.add(head, BorderLayout.NORTH);

    JPanel grid = new JPanel();
    grid.setBackground(BACK);
    grid.setLayout(new BoxLayout(grid, BoxLayout.Y_AXIS));
    grid.setBorder(BorderFactory.createEmptyBorder(0, 16, 16, 16));
    Map<String, Map<PaperCard, Integer>> groups = new LinkedHashMap<>();
    for (PaperCard card : cards) {
      groups.computeIfAbsent(RogueDeckView.header(card, RogueDeckView.byType()), k -> new LinkedHashMap<>())
          .merge(card, 1, Integer::sum);
    }
    for (Map.Entry<String, Map<PaperCard, Integer>> group : groups.entrySet()) {
      int count = group.getValue().values().stream().mapToInt(Integer::intValue).sum();
      JLabel title = label(group.getKey() + "  ·  " + count, 15, Font.BOLD, GOLD);
      title.setBorder(BorderFactory.createEmptyBorder(12, 4, 6, 0));
      JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
      row.setOpaque(false);
      row.add(title);
      grid.add(row);
      JPanel tiles = new JPanel(new GridLayout(0, COLUMNS, 10, 10));
      tiles.setOpaque(false);
      for (Map.Entry<PaperCard, Integer> e : group.getValue().entrySet()) {
        tiles.add(new CardTile(e.getKey(), e.getValue(), this::choosePrinting));
      }
      // empty cells keep a short last row from stretching its cards
      for (int i = group.getValue().size(); i < COLUMNS; i++) {
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        tiles.add(filler);
      }
      JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
      wrap.setOpaque(false);
      wrap.add(tiles);
      grid.add(wrap);
    }
    JScrollPane scroll = new JScrollPane(grid);
    scroll.setBorder(null);
    scroll.getViewport().setBackground(BACK);
    scroll.getVerticalScrollBar().setUnitIncrement(32);
    body.add(scroll, BorderLayout.CENTER);

    FButton close = new FButton(RogueStandard.message("lblRogueStdDeckClose"));
    close.setPreferredSize(new Dimension(160, 36));
    close.addActionListener(e -> dialog.dispose());
    JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
    foot.setOpaque(false);
    foot.setBorder(BorderFactory.createEmptyBorder(6, 0, 12, 0));
    foot.add(close);
    body.add(foot, BorderLayout.SOUTH);
    body.revalidate();
    body.repaint();
  }

  private FButton sortButton(boolean byType) {
    FButton b = new FButton(RogueStandard.message(byType ? "lblRogueStdDeckSortType" : "lblRogueStdDeckSortCost"));
    b.setPreferredSize(new Dimension(130, 32));
    // the chosen order shows as pressed
    RogueMatchLook.colorButton(b, RogueDeckView.byType() == byType ? RogueMatchLook.BUTTON_PRIMARY
        : RogueMatchLook.BUTTON_SECONDARY, true);
    b.addActionListener(e -> {
      if (RogueDeckView.byType() != byType) {
        RogueDeckView.setByType(byType);
        build();
      }
    });
    return b;
  }

  /** The other printings of a card; picking one gives all its copies that art. */
  private void choosePrinting(PaperCard card) {
    List<PaperCard> printings = RogueDeckView.printingsOf(card);
    if (printings.size() <= 1) {
      return;
    }
    JDialog picker = new JDialog(dialog, card.getName(), true);
    JPanel tiles = new JPanel(new GridLayout(0, 6, 10, 10));
    tiles.setBackground(BACK);
    tiles.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
    int copies = run.getCurrentDeck().getMain().count(card);
    for (PaperCard printing : printings) {
      CardTile tile = new CardTile(printing, 0, picked -> {
        picker.dispose();
        if (RogueDeckView.switchPrinting(run, card, picked, copies) > 0) {
          build();
        }
      });
      tile.caption = printing.getEdition() + " " + printing.getCollectorNumber();
      tile.chosen = printing.equals(card);
      tiles.add(tile);
    }
    JScrollPane scroll = new JScrollPane(tiles);
    scroll.setBorder(null);
    scroll.getVerticalScrollBar().setUnitIncrement(32);
    picker.setContentPane(scroll);
    picker.setSize(6 * (CARD_W + 10) + 60, Math.min(760, ((printings.size() + 5) / 6) * (CARD_H + 30) + 60));
    picker.setLocationRelativeTo(dialog);
    picker.setVisible(true);
  }

  private static JLabel label(String text, int size, int style, Color color) {
    JLabel l = new JLabel(text, SwingConstants.CENTER);
    l.setFont(FSkin.getRelativeFont(size).getBaseFont().deriveFont(style));
    l.setForeground(color);
    return l;
  }

  private static JComponent centered(JComponent c) {
    JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
    p.setOpaque(false);
    p.add(c);
    return p;
  }

  /** One card: its picture, how many copies, and a click for its arts. */
  private static final class CardTile extends JComponent implements ImageFetcher.Callback {
    private final PaperCard card;
    private final int copies;
    private transient BufferedImage image;
    private boolean hovered;
    String caption;
    boolean chosen;

    CardTile(PaperCard card, int copies, Consumer<PaperCard> onPick) {
      this.card = card;
      this.copies = copies;
      Dimension size = new Dimension(CARD_W, CARD_H);
      setPreferredSize(size);
      setMinimumSize(size);
      setMaximumSize(size);
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      setToolTipText(card.getName() + " · " + card.getEdition());
      load();
      addMouseListener(new MouseAdapter() {
        @Override
        public void mouseClicked(MouseEvent e) {
          if (e.getButton() == MouseEvent.BUTTON1) {
            onPick.accept(card);
          }
        }

        @Override
        public void mouseEntered(MouseEvent e) {
          hovered = true;
          repaint();
        }

        @Override
        public void mouseExited(MouseEvent e) {
          hovered = false;
          repaint();
        }
      });
    }

    private void load() {
      BufferedImage img = CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false), this);
      image = img == null || forge.ImageCache.isDefaultImage(img) ? null : img;
    }

    @Override
    public void onImageFetched() {
      GuiBase.getInterface().invokeInEdtLater(() -> {
        load();
        repaint();
      });
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      int w = getWidth();
      int h = getHeight() - (caption == null ? 0 : 18);
      if (image != null) {
        g2.drawImage(image, 0, 0, w, h, null);
      } else {
        // no picture yet: the card's name on a dark card
        g2.setColor(new Color(40, 34, 30));
        g2.fillRoundRect(0, 0, w, h, 12, 12);
        g2.setColor(TEXT);
        g2.setFont(FSkin.getRelativeBoldFont(12).getBaseFont());
        drawWrapped(g2, card.getName(), 8, 22, w - 16);
      }
      g2.setStroke(new BasicStroke(hovered || chosen ? 3f : 1f));
      g2.setColor(chosen ? new Color(255, 215, 0) : hovered ? GOLD : new Color(90, 80, 70));
      g2.drawRoundRect(1, 1, w - 3, h - 3, 12, 12);
      if (copies > 1) {
        String badge = "\u00d7" + copies;
        g2.setFont(FSkin.getRelativeBoldFont(14).getBaseFont());
        FontMetrics fm = g2.getFontMetrics();
        int bw = fm.stringWidth(badge) + 14;
        g2.setColor(new Color(10, 8, 12, 220));
        g2.fillRoundRect(w - bw - 6, h - 30, bw, 24, 12, 12);
        g2.setColor(GOLD);
        g2.drawString(badge, w - bw - 6 + 7, h - 30 + 17);
      }
      if (caption != null) {
        g2.setFont(FSkin.getRelativeFont(11).getBaseFont());
        g2.setColor(TEXT);
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(caption, (w - fm.stringWidth(caption)) / 2, getHeight() - 4);
      }
      g2.dispose();
    }

    private static void drawWrapped(Graphics2D g2, String text, int x, int y, int width) {
      FontMetrics fm = g2.getFontMetrics();
      List<String> lines = new ArrayList<>();
      StringBuilder line = new StringBuilder();
      for (String word : text.split(" ")) {
        if (line.length() > 0 && fm.stringWidth(line + " " + word) > width) {
          lines.add(line.toString());
          line.setLength(0);
        }
        line.append(line.length() == 0 ? "" : " ").append(word);
      }
      lines.add(line.toString());
      for (String l : lines) {
        g2.drawString(l, x, y);
        y += fm.getHeight();
      }
    }
  }
}
