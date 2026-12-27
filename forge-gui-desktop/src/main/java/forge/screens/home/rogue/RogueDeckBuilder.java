package forge.screens.home.rogue;

import forge.ImageCache;
import forge.deck.CardPool;
import forge.gamemodes.rogue.RogueCollection;
import forge.gamemodes.rogue.RogueDeckEdits;
import forge.gamemodes.rogue.RogueDeckView;
import forge.gamemodes.rogue.RogueIO;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.util.ImageFetcher;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The run's deck editor, laid out as NeoForge's Quest deck editor (André, 26/12/2026; DeckBuilderScreen and neo.css,
 * GPLv3, AdrianLopez98/NeoForge): the run's collection as a card grid on the left, each card with how many of its
 * copies are in the deck; the deck on the right as an illustrated list with − and +, the mana curve and the deck in
 * numbers under it; "Complete", undo and done at the bottom. Cards move between the deck and the collection for free.
 */
final class RogueDeckBuilder {

  private static final int TILE_W = 146;
  private static final int TILE_H = 204;
  private static final int TILE_GAP = 12;
  private static final int ROW_H = 40;
  private static final int ROW_GAP = 4;

  private final RogueRun run;
  private final RogueDeckEdits edits;
  private final JDialog dialog;
  private final JLabel title = NeoLook.label("", RogueFonts.title(30), NeoLook.TITLE);
  private final JLabel summary = NeoLook.label("", NeoLook.font(12), NeoLook.SUMMARY);
  private final JLabel catalogueCount = NeoLook.label("", NeoLook.font(10.5f), new Color(0xb4, 0xbf, 0xca));
  private final JLabel deckCount = NeoLook.label("", NeoLook.bold(14), NeoLook.DECK_COUNT);
  private final JLabel curveTitle = NeoLook.label("", NeoLook.bold(10), NeoLook.STATS_TEXT);
  private final JLabel stats = NeoLook.label("", NeoLook.font(11.5f), new Color(0xab, 0xb8, 0xc8));
  private final JLabel types = NeoLook.label("", NeoLook.font(11.5f), new Color(0xab, 0xb8, 0xc8));
  private final JTextField search = NeoLook.input(RogueStandard.message("lblRogueStdBuilderSearch"));
  private final NeoLook.Button sortName = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderSortName"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button sortCost = new NeoLook.Button(RogueStandard.message("lblRogueStdDeckSortCost"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button showAll = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderAll"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button showOut = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderOut"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button deckByCost = new NeoLook.Button(RogueStandard.message("lblRogueStdDeckSortCost"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button deckByType = new NeoLook.Button(RogueStandard.message("lblRogueStdDeckSortType"),
      NeoLook.Button.Kind.SEGMENT);
  private final NeoLook.Button undo = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderUndo"),
      NeoLook.Button.Kind.SECONDARY);
  private final Map<Character, NeoLook.Button> colorFilters = new LinkedHashMap<>();
  private final Catalogue catalogue = new Catalogue();
  private final DeckList deckList = new DeckList();
  private final Curve curve = new Curve();
  private final Map<String, BufferedImage> art = new HashMap<>();
  private CardZoom zoom;

  private RogueDeckBuilder(RogueRun run, Component parent) {
    this.run = run;
    this.edits = new RogueDeckEdits(run);
    Window owner = SwingUtilities.getWindowAncestor(parent);
    dialog = new JDialog(owner, RogueStandard.message("lblWebRogueEditDeck"), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setUndecorated(true);
    dialog.setContentPane(build());
    zoom = CardZoom.of(dialog.getRootPane());
    Rectangle bounds = owner != null ? owner.getBounds()
        : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
    dialog.setBounds(bounds);
    dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
        JComponent.WHEN_IN_FOCUSED_WINDOW);
    refresh();
  }

  /** Opens the editor over the whole window and waits until it is closed; the run is saved on the way out. */
  static void show(RogueRun run, Component parent) {
    if (run == null || run.getCurrentDeck() == null || run.getHostedMatch() != null) {
      return;
    }
    new RogueDeckBuilder(run, parent).dialog.setVisible(true);
    RogueIO.saveRun(run);
  }

  // ------------------------------------------------------------------ layout

  private JPanel build() {
    JPanel root = new JPanel(new BorderLayout()) {
      @Override
      protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        float r = Math.max(getWidth(), getHeight());
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(getWidth() * 0.35f, 0), r,
            new float[] {0f, 0.55f, 1f}, new Color[] {NeoLook.BG_TOP, NeoLook.BG_MID, NeoLook.BG_DEEP},
            MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
      }
    };
    root.add(header(), BorderLayout.NORTH);
    JPanel columns = new JPanel(new GridBagLayout());
    columns.setOpaque(false);
    columns.setBorder(BorderFactory.createEmptyBorder(16, 24, 14, 24));
    GridBagConstraints c = new GridBagConstraints();
    c.fill = GridBagConstraints.BOTH;
    c.weighty = 1;
    c.weightx = 0.66;
    c.insets = new Insets(0, 0, 0, 14);
    columns.add(cataloguePanel(), c);
    c.weightx = 0.34;
    c.insets = new Insets(0, 0, 0, 0);
    columns.add(deckPanel(), c);
    root.add(columns, BorderLayout.CENTER);
    root.add(footer(), BorderLayout.SOUTH);
    return root;
  }

  private JPanel header() {
    JPanel head = new JPanel(new BorderLayout()) {
      @Override
      protected void paintComponent(Graphics g) {
        g.setColor(NeoLook.HEADER_LINE);
        g.fillRect(0, getHeight() - 1, getWidth(), 1);
      }
    };
    head.setOpaque(false);
    head.setBorder(BorderFactory.createEmptyBorder(18, 24, 14, 24));
    JPanel left = new JPanel();
    left.setOpaque(false);
    left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
    left.add(NeoLook.label(RogueStandard.message("lblRogueStdBuilderKicker"), NeoLook.bold(11), NeoLook.ACCENT));
    left.add(title);
    left.add(Box.createVerticalStrut(2));
    left.add(summary);
    head.add(left, BorderLayout.WEST);
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
    right.setOpaque(false);
    NeoLook.Button view = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderView"), NeoLook.Button.Kind.SECONDARY);
    view.addActionListener(e -> {
      RogueDeckViewer.show(run, dialog.getContentPane());
      refresh();
    });
    right.add(view);
    head.add(right, BorderLayout.EAST);
    return head;
  }

  private static JPanel rounded(Color fill, Color top, Color bottom, Color line) {
    JPanel p = new JPanel() {
      @Override
      protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        NeoLook.smooth(g2);
        if (fill != null) {
          g2.setColor(fill);
        } else {
          g2.setPaint(new GradientPaint(0, 0, top, 0, getHeight(), bottom));
        }
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g2.setColor(line);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g2.dispose();
      }
    };
    p.setOpaque(false);
    return p;
  }

  private JPanel cataloguePanel() {
    JPanel panel = rounded(NeoLook.CATALOGUE_BG, null, null, NeoLook.CATALOGUE_LINE);
    panel.setLayout(new BorderLayout(0, 10));
    panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));

    JPanel top = new JPanel();
    top.setOpaque(false);
    top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
    JPanel row1 = new JPanel(new BorderLayout());
    row1.setOpaque(false);
    row1.add(NeoLook.label(RogueStandard.message("lblRogueStdBuilderCollection"), NeoLook.bold(10), NeoLook.CAPTION),
        BorderLayout.WEST);
    JPanel segs = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    segs.setOpaque(false);
    segs.add(sortName);
    segs.add(sortCost);
    segs.add(Box.createHorizontalStrut(10));
    segs.add(showAll);
    segs.add(showOut);
    row1.add(segs, BorderLayout.EAST);
    top.add(row1);
    top.add(Box.createVerticalStrut(10));
    JPanel row2 = new JPanel(new BorderLayout(10, 0));
    row2.setOpaque(false);
    row2.add(search, BorderLayout.CENTER);
    JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    filters.setOpaque(false);
    for (char ch : "WUBRGC".toCharArray()) {
      NeoLook.Button f = new NeoLook.Button(String.valueOf(ch), NeoLook.Button.Kind.FILTER);
      f.addActionListener(e -> {
        f.setOn(!f.isOn());
        catalogue.rebuild();
      });
      colorFilters.put(ch, f);
      filters.add(f);
    }
    row2.add(filters, BorderLayout.EAST);
    top.add(row2);
    panel.add(top, BorderLayout.NORTH);

    sortName.setOn(true);
    sortName.addActionListener(e -> { sortName.setOn(true); sortCost.setOn(false); catalogue.rebuild(); });
    sortCost.addActionListener(e -> { sortCost.setOn(true); sortName.setOn(false); catalogue.rebuild(); });
    showAll.setOn(true);
    showAll.addActionListener(e -> { showAll.setOn(true); showOut.setOn(false); catalogue.rebuild(); });
    showOut.addActionListener(e -> { showOut.setOn(true); showAll.setOn(false); catalogue.rebuild(); });
    search.getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent e) { catalogue.rebuild(); }
      @Override public void removeUpdate(DocumentEvent e) { catalogue.rebuild(); }
      @Override public void changedUpdate(DocumentEvent e) { catalogue.rebuild(); }
    });

    panel.add(scroll(catalogue), BorderLayout.CENTER);
    JPanel bottom = new JPanel(new BorderLayout());
    bottom.setOpaque(false);
    bottom.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(0x30, 0x3a, 0x46)), BorderFactory.createEmptyBorder(6, 0, 0, 0)));
    bottom.add(catalogueCount, BorderLayout.WEST);
    JLabel hint = NeoLook.label(RogueStandard.message("lblRogueStdBuilderHint"), NeoLook.font(10.5f), NeoLook.DIM);
    bottom.add(hint, BorderLayout.EAST);
    panel.add(bottom, BorderLayout.SOUTH);
    return panel;
  }

  private JPanel deckPanel() {
    JPanel panel = rounded(null, NeoLook.DECK_TOP, NeoLook.DECK_BOTTOM, NeoLook.DECK_LINE);
    panel.setLayout(new BorderLayout(0, 8));
    panel.setBorder(BorderFactory.createEmptyBorder(14, 16, 12, 16));
    JPanel top = new JPanel();
    top.setOpaque(false);
    top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
    JPanel row1 = new JPanel(new BorderLayout());
    row1.setOpaque(false);
    row1.add(NeoLook.label(RogueStandard.message("lblRogueStdBuilderDeck"), NeoLook.bold(10), NeoLook.CAPTION), BorderLayout.WEST);
    row1.add(deckCount, BorderLayout.EAST);
    top.add(row1);
    top.add(Box.createVerticalStrut(8));
    JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    row2.setOpaque(false);
    row2.add(deckByCost);
    row2.add(deckByType);
    top.add(row2);
    panel.add(top, BorderLayout.NORTH);
    deckByCost.addActionListener(e -> { RogueDeckView.setByType(false); refresh(); });
    deckByType.addActionListener(e -> { RogueDeckView.setByType(true); refresh(); });

    panel.add(scroll(deckList), BorderLayout.CENTER);

    JPanel numbers = new JPanel();
    numbers.setOpaque(false);
    numbers.setLayout(new BoxLayout(numbers, BoxLayout.Y_AXIS));
    numbers.add(titleBar(curveTitle));
    curve.setAlignmentX(0);
    numbers.add(curve);
    numbers.add(Box.createVerticalStrut(6));
    numbers.add(titleBar(NeoLook.label(RogueStandard.message("lblRogueStdBuilderNumbers"), NeoLook.bold(10), NeoLook.STATS_TEXT)));
    JPanel numbersBody = new JPanel(new java.awt.GridLayout(2, 1));
    numbersBody.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
    numbersBody.setBackground(NeoLook.DECK_BOTTOM);
    numbersBody.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x38, 0x45, 0x55)),
        BorderFactory.createEmptyBorder(6, 10, 6, 10)));
    numbersBody.add(stats);
    numbersBody.add(types);
    numbersBody.setAlignmentX(0);
    numbers.add(numbersBody);
    panel.add(numbers, BorderLayout.SOUTH);
    return panel;
  }

  private static JPanel titleBar(JLabel label) {
    JPanel bar = new JPanel(new BorderLayout());
    bar.setBackground(NeoLook.STATS_TITLE);
    bar.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
    bar.add(label, BorderLayout.WEST);
    bar.setAlignmentX(0);
    bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
    return bar;
  }

  private JPanel footer() {
    JPanel foot = new JPanel(new BorderLayout()) {
      @Override
      protected void paintComponent(Graphics g) {
        g.setColor(NeoLook.FOOTER);
        g.fillRect(0, 0, getWidth(), getHeight());
        g.setColor(NeoLook.HEADER_LINE);
        g.fillRect(0, 0, getWidth(), 1);
      }
    };
    foot.setOpaque(false);
    foot.setBorder(BorderFactory.createEmptyBorder(10, 24, 12, 24));
    JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    left.setOpaque(false);
    NeoLook.Button complete = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderComplete"), NeoLook.Button.Kind.SECONDARY);
    complete.setToolTipText(RogueStandard.message("lblRogueStdBuilderCompleteHint"));
    complete.addActionListener(e -> complete());
    undo.addActionListener(e -> undo());
    left.add(complete);
    left.add(undo);
    foot.add(left, BorderLayout.WEST);
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    right.setOpaque(false);
    NeoLook.Button done = new NeoLook.Button(RogueStandard.message("lblRogueStdBuilderDone"), NeoLook.Button.Kind.PRIMARY);
    done.addActionListener(e -> dialog.dispose());
    right.add(done);
    foot.add(right, BorderLayout.EAST);
    return foot;
  }

  private JScrollPane scroll(JComponent view) {
    JScrollPane s = new JScrollPane(view);
    s.setBorder(null);
    s.setOpaque(false);
    s.getViewport().setOpaque(false);
    s.getVerticalScrollBar().setUnitIncrement(36);
    s.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
    NeoLook.darkScrollBar(s);
    // the wheel moves the cards away from under the pointer
    s.getVerticalScrollBar().addAdjustmentListener(e -> {
      if (zoom != null) zoom.close();
    });
    return s;
  }

  // ------------------------------------------------------------------ moves

  private CardPool main() {
    return run.getCurrentDeck().getMain();
  }

  private void putIn(PaperCard card) {
    List<Map.Entry<PaperCard, Integer>> one = List.of(Map.entry(card, 1));
    if (!edits.canAdd(one)) {
      Toolkit.getDefaultToolkit().beep();
      return;
    }
    main().add(card, 1);
    edits.added(one);
    refresh();
  }

  private void takeOut(PaperCard card) {
    if (main().count(card) == 0) {
      return;
    }
    String refusal = edits.remove(List.of(Map.entry(card, 1)), () -> main().remove(card, 1));
    if (refusal != null) {
      Toolkit.getDefaultToolkit().beep();
    }
    refresh();
  }

  private void complete() {
    List<Map.Entry<PaperCard, Integer>> lands = RogueDeckView.basicsToComplete(run);
    if (lands.isEmpty()) {
      return;
    }
    for (Map.Entry<PaperCard, Integer> e : lands) {
      main().add(e.getKey(), e.getValue());
    }
    edits.added(lands);
    refresh();
  }

  private void undo() {
    edits.undo(edit -> {
      for (Map.Entry<PaperCard, Integer> e : edit.cards()) {
        if (edit.removal()) {
          main().add(e.getKey(), e.getValue());
        } else {
          main().remove(e.getKey(), Math.min(e.getValue(), main().count(e.getKey())));
        }
      }
    });
    refresh();
  }

  private void chooseArt(PaperCard card) {
    zoom.close();
    List<PaperCard> printings = RogueDeckView.printingsOf(card);
    if (printings.size() < 2) {
      return;
    }
    RogueDeckViewer.choosePrinting(dialog, run, card, () -> {
      // the undo list names the old print, so it starts over
      edits.clear();
      refresh();
    });
  }

  private void refresh() {
    List<PaperCard> cards = RogueDeckView.sorted(run.getCurrentDeck(), RogueDeckView.byType());
    int size = RogueStandard.countMain(run.getCurrentDeck());
    int min = RogueStandard.minimumDeckSize(run, run.getCurrentBattleNumber());
    // the character's name, without the mode's "(Standard)" tag
    title.setText(run.getSelectedRogueDeck() == null ? ""
        : run.getSelectedRogueDeck().getName().replaceAll("\\s*\\([^)]*\\)$", ""));
    if (size >= min) {
      summary.setText(RogueStandard.message("lblRogueStdBuilderSummaryOk", size));
      summary.setForeground(NeoLook.SUMMARY);
    } else {
      summary.setText(RogueStandard.message("lblRogueStdBuilderSummaryShort", size, min - size, min));
      summary.setForeground(NeoLook.WARN);
    }
    deckCount.setText(RogueStandard.message("lblRogueStdBuilderCards", size));
    deckByCost.setOn(!RogueDeckView.byType());
    deckByType.setOn(RogueDeckView.byType());
    int spells = (int) cards.stream().filter(c -> !c.getRules().getType().isLand()).count();
    curveTitle.setText(RogueStandard.message("lblRogueStdBuilderCurve", spells));
    curve.values = RogueDeckView.manaCurve(cards);
    curve.repaint();
    stats.setText(RogueDeckView.stats(cards));
    types.setText(RogueDeckView.typeLine(cards));
    undo.setEnabled(edits.canUndo());
    deckList.rebuild(cards);
    catalogue.rebuild();
  }

  /** The cards moved, so another one may be under the pointer; the next mouse move finds it. */
  private void forgetHover() {
    zoom.close();
    catalogue.hover = -1;
    deckList.hover = -1;
  }

  // ------------------------------------------------------------------ images

  private BufferedImage cardImage(PaperCard card, JComponent repaint) {
    BufferedImage img = CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false), new Repaint(repaint));
    return img == null || ImageCache.isDefaultImage(img) ? null : img;
  }

  private BufferedImage artOf(PaperCard card, JComponent repaint) {
    String key = card.getImageKey(false);
    BufferedImage cached = art.get(key);
    if (cached != null) {
      return cached;
    }
    BufferedImage img = cardImage(card, repaint);
    if (img == null) {
      return null;
    }
    BufferedImage crop = NodePlaneboundPanel.cropArt(img);
    art.put(key, crop);
    return crop;
  }

  private static final class Repaint implements ImageFetcher.Callback {
    private final JComponent target;

    Repaint(JComponent target) {
      this.target = target;
    }

    @Override
    public void onImageFetched() {
      GuiBase.getInterface().invokeInEdtLater(target::repaint);
    }
  }

  // ------------------------------------------------------------------ the collection's grid

  /** One card of the catalogue: the run owns total copies (Integer.MAX_VALUE for a basic land), inDeck in the deck. */
  private record Entry(PaperCard card, int inDeck, int total) { }

  private final class Catalogue extends JComponent implements Scrollable {
    private List<Entry> entries = new ArrayList<>();
    private int hover = -1;

    Catalogue() {
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      MouseAdapter mouse = new MouseAdapter() {
        @Override
        public void mouseMoved(MouseEvent e) {
          int i = indexAt(e.getX(), e.getY());
          if (i != hover) {
            hover = i;
            if (i < 0) {
              zoom.close();
            } else {
              PaperCard card = entries.get(i).card();
              zoom.show(Catalogue.this, tile(i), () -> cardImage(card, zoom));
            }
            repaint();
          }
        }

        @Override
        public void mouseExited(MouseEvent e) {
          hover = -1;
          zoom.close();
          repaint();
        }

        @Override
        public void mouseClicked(MouseEvent e) {
          int i = indexAt(e.getX(), e.getY());
          if (i < 0) {
            return;
          }
          PaperCard card = entries.get(i).card();
          if (SwingUtilities.isRightMouseButton(e)) {
            takeOut(inDeckPrint(card));
          } else {
            putIn(card);
          }
        }
      };
      addMouseListener(mouse);
      addMouseMotionListener(mouse);
    }

    /** For a basic land, the print of that land the deck holds, so a right click takes one out. */
    private PaperCard inDeckPrint(PaperCard card) {
      if (main().count(card) > 0 || !card.getRules().getType().isBasicLand()) {
        return card;
      }
      for (Map.Entry<PaperCard, Integer> e : main()) {
        if (e.getKey().getName().equals(card.getName())) {
          return e.getKey();
        }
      }
      return card;
    }

    void rebuild() {
      CardPool kept = RogueCollection.active(run) ? RogueCollection.cards(run) : new CardPool();
      Set<PaperCard> owned = new LinkedHashSet<>();
      for (Map.Entry<PaperCard, Integer> e : main()) {
        if (!e.getKey().getRules().getType().isBasicLand()) owned.add(e.getKey());
      }
      for (Map.Entry<PaperCard, Integer> e : kept) {
        owned.add(e.getKey());
      }
      String text = search.getText().trim().toLowerCase(Locale.ROOT);
      Set<Character> colors = new LinkedHashSet<>();
      colorFilters.forEach((ch, b) -> { if (b.isOn()) colors.add(ch); });
      boolean outOnly = showOut.isOn();
      List<Entry> list = new ArrayList<>();
      for (PaperCard card : owned) {
        int inDeck = main().count(card);
        int total = inDeck + kept.count(card);
        if ((!outOnly || total > inDeck) && matches(card, text, colors)) {
          list.add(new Entry(card, inDeck, total));
        }
      }
      Comparator<Entry> order = sortCost.isOn()
          ? Comparator.comparingInt((Entry e) -> e.card().getRules().getManaCost().getCMC()).thenComparing(e -> e.card().getName())
          : Comparator.comparing((Entry e) -> e.card().getName());
      list.sort(order);
      // the basic lands last, always there to add
      Set<String> basicNames = new LinkedHashSet<>();
      for (PaperCard land : run.basicLands()) {
        if (basicNames.add(land.getName()) && matches(land, text, colors)) {
          int inDeck = 0;
          for (Map.Entry<PaperCard, Integer> e : main()) {
            if (e.getKey().getName().equals(land.getName())) inDeck += e.getValue();
          }
          list.add(new Entry(land, inDeck, Integer.MAX_VALUE));
        }
      }
      entries = list;
      forgetHover();
      int distinctOwned = 0;
      for (Entry e : list) {
        if (e.total() != Integer.MAX_VALUE) distinctOwned += e.total();
      }
      catalogueCount.setText(RogueStandard.message("lblRogueStdBuilderCards", distinctOwned));
      revalidate();
      repaint();
    }

    private boolean matches(PaperCard card, String text, Set<Character> colors) {
      if (!text.isEmpty()) {
        String rules = card.getRules().getOracleText() == null ? "" : card.getRules().getOracleText();
        String hay = (card.getName() + " " + card.getRules().getType() + " " + rules).toLowerCase(Locale.ROOT);
        if (!hay.contains(text)) return false;
      }
      if (!colors.isEmpty()) {
        String cc = RogueDeckView.colorsOf(card);
        boolean any = false;
        for (char ch : cc.toCharArray()) {
          if (colors.contains(ch)) any = true;
        }
        if (!any) return false;
      }
      return true;
    }

    private int columns() {
      return Math.max(1, (getWidth() + TILE_GAP) / (TILE_W + TILE_GAP));
    }

    private Rectangle tile(int i) {
      int cols = columns();
      return new Rectangle((i % cols) * (TILE_W + TILE_GAP), (i / cols) * (TILE_H + TILE_GAP), TILE_W, TILE_H);
    }

    private int indexAt(int x, int y) {
      int cols = columns();
      int col = x / (TILE_W + TILE_GAP);
      int row = y / (TILE_H + TILE_GAP);
      if (col >= cols || x % (TILE_W + TILE_GAP) > TILE_W || y % (TILE_H + TILE_GAP) > TILE_H) return -1;
      int i = row * cols + col;
      return i < entries.size() ? i : -1;
    }

    @Override
    public Dimension getPreferredSize() {
      int w = getParent() == null ? 900 : getParent().getWidth();
      int cols = Math.max(1, (w + TILE_GAP) / (TILE_W + TILE_GAP));
      int rows = (entries.size() + cols - 1) / cols;
      return new Dimension(w, Math.max(1, rows * (TILE_H + TILE_GAP)));
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      NeoLook.smooth(g2);
      if (entries.isEmpty()) {
        g2.setFont(NeoLook.font(13));
        g2.setColor(NeoLook.DIM);
        g2.drawString(RogueStandard.message("lblRogueStdBuilderEmpty"), 4, 24);
      }
      int cols = columns();
      Rectangle clip = g2.getClipBounds();
      for (int i = 0; i < entries.size(); i++) {
        int x = (i % cols) * (TILE_W + TILE_GAP);
        int y = (i / cols) * (TILE_H + TILE_GAP);
        if (clip != null && (y > clip.y + clip.height || y + TILE_H < clip.y)) continue;
        Entry e = entries.get(i);
        if (i == hover) {
          g2.setColor(new Color(0xd2, 0xa2, 0x62));
          g2.fillRoundRect(x - 3, y - 3, TILE_W + 6, TILE_H + 6, 16, 16);
        }
        BufferedImage img = cardImage(e.card(), this);
        if (img != null) {
          g2.drawImage(img, x, y, TILE_W, TILE_H, null);
        } else {
          g2.setColor(new Color(0x1b, 0x21, 0x2a));
          g2.fillRoundRect(x, y, TILE_W, TILE_H, 12, 12);
          g2.setColor(NeoLook.TITLE);
          g2.setFont(NeoLook.bold(12));
          g2.drawString(NeoLook.fit(e.card().getName(), g2.getFontMetrics(), TILE_W - 16), x + 8, y + 22);
        }
        // nothing left to add: the tile dims
        if (e.total() != Integer.MAX_VALUE && e.inDeck() >= e.total()) {
          g2.setColor(new Color(9, 14, 20, 110));
          g2.fillRoundRect(x, y, TILE_W, TILE_H, 12, 12);
        }
        String badge = e.total() == Integer.MAX_VALUE ? String.valueOf(e.inDeck()) : e.inDeck() + "/" + e.total();
        g2.setFont(NeoLook.bold(14));
        FontMetrics fm = g2.getFontMetrics();
        int bw = fm.stringWidth(badge) + 18;
        int bh = 26;
        int bx = x + TILE_W - bw - 8;
        int by = y + 26;
        g2.setColor(NeoLook.ACCENT);
        g2.fillRoundRect(bx, by, bw, bh, bh, bh);
        g2.setColor(NeoLook.BADGE_TEXT);
        g2.drawString(badge, bx + 9, by + (bh + fm.getAscent() - fm.getDescent()) / 2);
      }
      g2.dispose();
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 36; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return TILE_H; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
  }

  // ------------------------------------------------------------------ the deck's list

  private final class DeckList extends JComponent implements Scrollable {
    /** A header (card null) or a card row with its copies. */
    private record Line(String header, PaperCard card, int count) { }

    private List<Line> lines = new ArrayList<>();
    private int hover = -1;
    private int hoverPart = 0;

    DeckList() {
      MouseAdapter mouse = new MouseAdapter() {
        @Override
        public void mouseMoved(MouseEvent e) {
          int i = lineAt(e.getY());
          int part = i < 0 ? 0 : partAt(e.getX());
          if (i != hover || part != hoverPart) {
            boolean moved = i != hover;
            hover = i;
            hoverPart = part;
            Line l = i < 0 ? null : lines.get(i);
            setCursor(l != null && l.card() != null ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            if (l == null || l.card() == null) {
              zoom.close();
            } else if (moved) {
              zoom.show(DeckList.this, new Rectangle(0, topOf(i), getWidth(), ROW_H), () -> cardImage(l.card(), zoom));
            }
            repaint();
          }
        }

        @Override
        public void mouseExited(MouseEvent e) {
          hover = -1;
          zoom.close();
          repaint();
        }

        @Override
        public void mouseClicked(MouseEvent e) {
          int i = lineAt(e.getY());
          if (i < 0 || lines.get(i).card() == null) return;
          PaperCard card = lines.get(i).card();
          int part = partAt(e.getX());
          if (part == 1) takeOut(card);
          else if (part == 2) putIn(card);
          else chooseArt(card);
        }
      };
      addMouseListener(mouse);
      addMouseMotionListener(mouse);
    }

    void rebuild(List<PaperCard> cards) {
      List<Line> list = new ArrayList<>();
      Map<String, Map<PaperCard, Integer>> groups = new LinkedHashMap<>();
      for (PaperCard c : cards) {
        groups.computeIfAbsent(RogueDeckView.header(c, RogueDeckView.byType()), k -> new LinkedHashMap<>()).merge(c, 1, Integer::sum);
      }
      for (Map.Entry<String, Map<PaperCard, Integer>> g : groups.entrySet()) {
        int n = g.getValue().values().stream().mapToInt(Integer::intValue).sum();
        list.add(new Line(g.getKey() + " (" + n + ")", null, 0));
        g.getValue().forEach((c, count) -> list.add(new Line(null, c, count)));
      }
      lines = list;
      forgetHover();
      revalidate();
      repaint();
    }

    private int lineHeight(Line l) {
      return l.card() == null ? 30 : ROW_H + ROW_GAP;
    }

    private int topOf(int line) {
      return lines.subList(0, line).stream().mapToInt(this::lineHeight).sum();
    }

    private int lineAt(int y) {
      int top = 0;
      for (int i = 0; i < lines.size(); i++) {
        int h = lineHeight(lines.get(i));
        if (y >= top && y < top + h) return i;
        top += h;
      }
      return -1;
    }

    /** 1 is the − button, 2 the + button, 0 the rest of the row. */
    private int partAt(int x) {
      int w = getWidth();
      if (x >= w - 34 && x < w - 6) return 2;
      if (x >= w - 66 && x < w - 38) return 1;
      return 0;
    }

    @Override
    public Dimension getPreferredSize() {
      int h = 0;
      for (Line l : lines) h += lineHeight(l);
      return new Dimension(getParent() == null ? 400 : getParent().getWidth(), Math.max(1, h));
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      NeoLook.smooth(g2);
      int w = getWidth();
      int y = 0;
      CardPool kept = RogueCollection.active(run) ? RogueCollection.cards(run) : new CardPool();
      for (int i = 0; i < lines.size(); i++) {
        Line l = lines.get(i);
        if (l.card() == null) {
          g2.setFont(NeoLook.bold(11));
          g2.setColor(NeoLook.GROUP);
          g2.drawString(l.header(), 4, y + 22);
          y += 30;
          continue;
        }
        Shape row = new Shape(0, y, w - 1, ROW_H);
        g2.setColor(NeoLook.ROW);
        g2.fillRoundRect(row.x, row.y, row.w, row.h, 8, 8);
        BufferedImage a = artOf(l.card(), this);
        if (a != null) {
          // the art fills the right of the row, shaded so the name stays readable
          int aw = (int) (w * 0.62);
          int ax = w - aw;
          java.awt.Shape old = g2.getClip();
          g2.clip(new java.awt.geom.RoundRectangle2D.Float(row.x, row.y, row.w, row.h, 8, 8));
          int ih = a.getHeight() * aw / Math.max(1, a.getWidth());
          g2.drawImage(a, ax, y + (ROW_H - ih) / 3, aw, ih, null);
          g2.setPaint(new java.awt.LinearGradientPaint(ax, 0, w, 0, new float[] {0f, 0.55f, 1f},
              new Color[] {new Color(8, 14, 21, 235), new Color(8, 14, 21, 184), new Color(8, 14, 21, 72)}));
          g2.fillRect(ax, y, aw, ROW_H);
          g2.setClip(old);
        }
        if (i == hover) {
          g2.setColor(NeoLook.ACCENT);
          g2.setStroke(new BasicStroke(1f));
          g2.drawRoundRect(row.x, row.y, row.w, row.h, 8, 8);
        }
        g2.setFont(NeoLook.bold(14));
        g2.setColor(NeoLook.ROW_QTY);
        g2.drawString(String.valueOf(l.count()), 12, y + 26);
        // the pips, right before the steppers
        List<String> pips = RogueDeckView.pips(l.card());
        int px = w - 72 - pips.size() * 17;
        g2.setFont(NeoLook.bold(9));
        FontMetrics pfm = g2.getFontMetrics();
        for (String p : pips) {
          // hybrid mana is a disc split in its two colors, with no letter
          String[] halves = p.split("/");
          g2.setColor(NeoLook.pip(halves[0]));
          g2.fillOval(px, y + 12, 16, 16);
          if (halves.length > 1) {
            g2.setColor(NeoLook.pip(halves[1]));
            g2.fillArc(px, y + 12, 16, 16, -45, 180);
          } else {
            g2.setColor(new Color(0x18, 0x20, 0x2a));
            g2.drawString(p, px + (16 - pfm.stringWidth(p)) / 2, y + 12 + (16 + pfm.getAscent() - pfm.getDescent()) / 2);
          }
          px += 17;
        }
        g2.setFont(NeoLook.bold(12));
        g2.setColor(NeoLook.ROW_NAME);
        FontMetrics fm = g2.getFontMetrics();
        int nameRoom = w - 72 - pips.size() * 17 - 44;
        g2.drawString(NeoLook.fit(l.card().getName(), fm, nameRoom), 38, y + 25);
        boolean canAdd = l.card().getRules().getType().isBasicLand() || kept.count(l.card()) > 0;
        stepper(g2, w - 66, y + 7, "\u2212", true, i == hover && hoverPart == 1);
        stepper(g2, w - 34, y + 7, "+", canAdd, i == hover && hoverPart == 2);
        y += ROW_H + ROW_GAP;
      }
      g2.dispose();
    }

    private void stepper(Graphics2D g2, int x, int y, String text, boolean enabled, boolean hot) {
      g2.setColor(hot && enabled ? NeoLook.STEPPER_HOVER : NeoLook.STEPPER_BG);
      g2.fillRoundRect(x, y, 26, 26, 6, 6);
      g2.setColor(NeoLook.STEPPER_LINE);
      g2.drawRoundRect(x, y, 26, 26, 6, 6);
      g2.setFont(NeoLook.bold(14));
      FontMetrics fm = g2.getFontMetrics();
      Color c = NeoLook.STEPPER_TEXT;
      g2.setColor(enabled ? c : new Color(c.getRed(), c.getGreen(), c.getBlue(), 70));
      g2.drawString(text, x + (26 - fm.stringWidth(text)) / 2, y + (26 + fm.getAscent() - fm.getDescent()) / 2);
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return ROW_H; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return ROW_H * 6; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
  }

  private record Shape(int x, int y, int w, int h) { }

  // ------------------------------------------------------------------ the mana curve

  private static final class Curve extends JComponent {
    int[] values = new int[RogueDeckView.CURVE_SLOTS];

    Curve() {
      setPreferredSize(new Dimension(300, 96));
      setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      NeoLook.smooth(g2);
      int w = getWidth();
      int h = getHeight();
      g2.setColor(NeoLook.CURVE_BG);
      g2.fillRoundRect(0, 0, w, h, 10, 10);
      int max = 1;
      for (int v : values) max = Math.max(max, v);
      int slots = values.length;
      int slot = (w - 20) / slots;
      g2.setFont(NeoLook.font(10));
      FontMetrics fm = g2.getFontMetrics();
      for (int i = 0; i < slots; i++) {
        int bx = 10 + i * slot + 5;
        int bw = slot - 10;
        int room = h - 40;
        int bh = values[i] == 0 ? 0 : Math.max(3, values[i] * room / max);
        int by = h - 20 - bh;
        if (bh > 0) {
          g2.setPaint(new GradientPaint(0, by + bh, NeoLook.CURVE_LOW, 0, by, NeoLook.CURVE_HIGH));
          g2.fillRoundRect(bx, by, bw, bh, 4, 4);
        }
        g2.setColor(NeoLook.STATS_TEXT);
        String v = String.valueOf(values[i]);
        if (values[i] > 0) g2.drawString(v, bx + (bw - fm.stringWidth(v)) / 2, by - 3);
        String label = i == slots - 1 ? (slots - 1) + "+" : String.valueOf(i);
        g2.setColor(NeoLook.DIM);
        g2.drawString(label, bx + (bw - fm.stringWidth(label)) / 2, h - 6);
      }
      g2.dispose();
    }
  }
}
