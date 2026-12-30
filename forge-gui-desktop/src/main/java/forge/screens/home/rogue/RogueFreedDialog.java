package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueDeckView;
import forge.gamemodes.rogue.RogueDuels;
import forge.gamemodes.rogue.RogueFaces;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.awt.ManaText;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.item.PaperCard;
import forge.util.Localizer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import net.miginfocom.swing.MigLayout;

/**
 * The planeswalker a won duel has just freed (André, 28/12/2026): its art fills one side, and the other says how its
 * deck plays, its starting relic and its card. It opens over the battle's result.
 */
public final class RogueFreedDialog {
  private static final int WIDTH = 1080;
  private static final int HEIGHT = 740;
  private static final int ART_WIDTH = 460;
  private static final int TEXT_WIDTH = 540;
  private static final int CARD_WIDTH = 74;

  private RogueFreedDialog() {
  }

  /** Opens the screen and waits until it is closed. */
  public static void show(RogueDeck deck, Component parent) {
    JDialog dialog = new JDialog(JOptionPane.getFrameForComponent(parent), RogueStandard.message("lblRogueStdFreedTitle"), true);
    dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
    dialog.setContentPane(content(deck, dialog));
    dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
        JComponent.WHEN_IN_FOCUSED_WINDOW);
    dialog.pack();
    dialog.setResizable(false);
    dialog.setLocationRelativeTo(dialog.getOwner());
    dialog.setVisible(true);
  }

  private static JPanel content(RogueDeck deck, JDialog dialog) {
    String card = deck.getCommanderCardName();
    String colors = colors(deck);
    Color aura = colors.isEmpty() ? NeoLook.ACCENT : NeoLook.filter(colors.charAt(0));
    JPanel root = new JPanel(new MigLayout("insets 0, gap 0", "[" + ART_WIDTH + "!][grow, fill]", "[grow, fill]")) {
      @Override
      protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setPaint(new GradientPaint(ART_WIDTH, 0, mix(aura, 0.30f), getWidth(), getHeight(), NeoLook.BG_DEEP));
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.dispose();
      }
    };
    // a short screen keeps the story and the cards, and leaves out how the deck plays
    int room = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height - 70;
    boolean brief = room < HEIGHT && deck.getStory() != null;
    root.setPreferredSize(new Dimension(WIDTH, Math.min(HEIGHT, Math.max(560, room))));
    root.setBorder(BorderFactory.createLineBorder(NeoLook.ACCENT, 2));
    root.add(new Art(deck, aura), "grow");

    JPanel text = new JPanel(new MigLayout("insets 24 30 22 30, wrap, gap 0, ay center", "[" + TEXT_WIDTH + "!]"));
    text.setOpaque(false);
    text.add(NeoLook.label(RogueStandard.message("lblRogueStdFreedTitle"), RogueFonts.title(36), aura));
    JPanel tags = new JPanel(new MigLayout("insets 0, gap 10", "", "[center]"));
    tags.setOpaque(false);
    if (!colors.isEmpty()) {
      tags.add(new Pips(colors));
    }
    if (deck.getThemeDescription() != null) {
      tags.add(NeoLook.label(deck.getThemeDescription().replace(", ", "  \u00b7  "), NeoLook.bold(14), NeoLook.CAPTION));
    }
    text.add(tags, "gaptop 8");
    if (deck.getStory() != null) {
      text.add(wrapped(deck.getStory(), 16, NeoLook.TITLE, TEXT_WIDTH), "gaptop 10");
    }
    if (deck.getMotive() != null) {
      text.add(NeoLook.label(RogueStandard.message("lblRogueStdWhy"), NeoLook.font(13), NeoLook.CAPTION), "gaptop 8");
      JLabel motive = wrapped(deck.getMotive(), 18, NeoLook.DECK_COUNT, TEXT_WIDTH);
      motive.setFont(RogueFonts.title(19));
      text.add(motive);
    }
    if (!brief) {
      text.add(wrapped(deck.getDescription(), deck.getStory() == null ? 17 : 14, NeoLook.TITLE, TEXT_WIDTH), "gaptop 10");
    }
    PaperCard walker = deck.getCommanderCard();
    List<PaperCard> cards = new ArrayList<>(RogueDeckView.sorted(deck.getStartDeck(), true));
    if (walker != null) {
      cards.add(walker); // it is shuffled into the deck when a battle starts
    }
    if (!brief) {
      text.add(wrapped(RogueDeckView.stats(cards), 14, NeoLook.SUMMARY, TEXT_WIDTH), "gaptop 12");
      text.add(wrapped(RogueDeckView.typeLine(cards), 14, NeoLook.SUMMARY, TEXT_WIDTH), "gaptop 2");
    }

    ChestEffect relic = deck.getStartingRelic() == null ? null : ChestEffect.fromId(deck.getStartingRelic());
    PaperCard relicCard = relic == null ? null : RogueStandard.relicCard(relic);
    String[] relicText = RogueStandard.relicNameAndText(deck.getStartingRelic());
    if (relicCard != null && relicText != null) {
      text.add(cardRow(relicCard, "lblWebRogueFightRelic", relicText[0], relicText[1]), "growx, gaptop 14");
    }
    if (walker != null) {
      text.add(cardRow(walker, "lblWebRogueFightCard", RogueStandard.displayName(card), null), "growx, gaptop 8");
    }
    text.add(wrapped(RogueDuels.freedText(), 14, NeoLook.CAPTION, TEXT_WIDTH), "gaptop 14");
    NeoLook.Button close = new NeoLook.Button(Localizer.getInstance().getMessage("lblContinue"), NeoLook.Button.Kind.PRIMARY,
        RogueButtons.Tone.ORANGE);
    close.addActionListener(e -> dialog.dispose());
    dialog.getRootPane().setDefaultButton(close);
    text.add(close, "gaptop 14");
    root.add(text, "grow");
    return root;
  }

  /** A small picture of the card, which opens large under the mouse, with its name and what it does. */
  private static JPanel cardRow(PaperCard card, String heading, String name, String rules) {
    JPanel row = new JPanel(new MigLayout("insets 8, gap 12 0", "[" + CARD_WIDTH + "!][grow, fill]", "[center]"));
    row.setBackground(new Color(0, 0, 0, 130));
    row.setOpaque(false);
    row.setBorder(BorderFactory.createLineBorder(NeoLook.DECK_LINE));
    row.add(new Thumb(() -> CardUtil.getZoomImage(card, false)));
    JPanel words = new JPanel(new MigLayout("insets 0, wrap, gap 0 2"));
    words.setOpaque(false);
    int width = TEXT_WIDTH - CARD_WIDTH - 40;
    words.add(NeoLook.label(Localizer.getInstance().getMessage(heading), NeoLook.font(12), NeoLook.CAPTION));
    words.add(NeoLook.label(name, NeoLook.bold(15), NeoLook.DECK_COUNT));
    if (rules != null) {
      words.add(wrapped(rules, 14, NeoLook.TITLE, width));
    }
    row.add(words);
    return row;
  }

  private static JLabel wrapped(String text, float size, Color color, int width) {
    String html = text.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>");
    JLabel label = NeoLook.label("", NeoLook.font(size), color);
    label.setText("<html><div style='width:" + Math.round(width / 1.34f) + "px'>" + RogueUIHelper.withSymbols(html) + "</div></html>");
    return label;
  }

  private static String colors(RogueDeck deck) {
    StringBuilder out = new StringBuilder();
    for (byte color : forge.card.MagicColor.WUBRG) {
      if (deck.getColors().hasAnyColor(color)) {
        out.append(forge.card.MagicColor.toShortString(color));
      }
    }
    return out.toString();
  }

  private static Color mix(Color color, float part) {
    Color deep = NeoLook.BG_DEEP;
    return new Color(Math.round(deep.getRed() + (color.getRed() - deep.getRed()) * part),
        Math.round(deep.getGreen() + (color.getGreen() - deep.getGreen()) * part),
        Math.round(deep.getBlue() + (color.getBlue() - deep.getBlue()) * part));
  }

  /** The planeswalker's art, cut to the side it fills, with its name over the lower end. */
  private static final class Art extends JComponent {
    private final RogueDeck deck;
    private final Color aura;
    private final RogueArtCards.CharacterArt art;
    private transient BufferedImage image;

    Art(RogueDeck deck, Color aura) {
      this.deck = deck;
      this.aura = aura;
      String card = deck.getCommanderCardName();
      art = RogueArtCards.freed().getOrDefault(card, RogueArtCards.characters().get(card));
      if (art == null) {
        return;
      }
      Thread loader = new Thread(() -> {
        if (!RogueArtCards.isCached(art.entry) && !RogueArtCards.fetch(art.entry)) {
          return;
        }
        try {
          BufferedImage read = ImageIO.read(RogueArtCards.fileOf(art.entry));
          SwingUtilities.invokeLater(() -> {
            image = read == null ? null : RogueArtCards.upright(read, art.entry.turn);
            repaint();
          });
        } catch (IOException e) {
          // a damaged file: the name stands alone
        }
      }, "Rogue freed art");
      loader.setDaemon(true);
      loader.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      NeoLook.smooth(g2);
      int w = getWidth();
      int h = getHeight();
      g2.setColor(mix(aura, 0.18f));
      g2.fillRect(0, 0, w, h);
      if (image != null) {
        // a little larger than the place, which hides an Art Card's round corners and the edge of a card's frame
        double scale = 1.08 * Math.max((double) w / image.getWidth(), (double) h / image.getHeight());
        boolean stands = image.getHeight() > image.getWidth();
        double focus = stands ? 0.5 : art.focus;
        int iw = (int) Math.ceil(image.getWidth() * scale);
        int ih = (int) Math.ceil(image.getHeight() * scale);
        int x = (int) Math.max(w - iw, Math.min(0, w / 2.0 - focus * iw));
        g2.drawImage(image, x, (int) Math.round((h - ih) * (stands ? art.focus : 0.14)), iw, ih, null);
      }
      g2.setPaint(new GradientPaint(0, h * 0.55f, new Color(9, 8, 10, 0), 0, h * 0.95f, new Color(9, 8, 10, 235)));
      g2.fillRect(0, 0, w, h);
      String who = RogueFaces.shortName(deck.getCommanderCardName());
      float size = 88;
      while (size > 40 && g2.getFontMetrics(RogueFonts.title(size)).stringWidth(who) > w - 48) {
        size -= 4;
      }
      g2.setFont(RogueFonts.title(size));
      g2.setColor(new Color(0, 0, 0, 170));
      g2.drawString(who, 27, h - 66);
      g2.setColor(new Color(0xff, 0xf4, 0xda));
      g2.drawString(who, 24, h - 69);
      g2.setFont(NeoLook.bold(15));
      g2.setColor(NeoLook.DECK_COUNT);
      g2.drawString(NeoLook.fit(RogueStandard.displayName(deck.getCommanderCardName()), g2.getFontMetrics(), w - 48), 26, h - 32);
      if (image != null && art != null) {
        g2.setFont(NeoLook.font(11));
        g2.setColor(NeoLook.CAPTION);
        String credit = RogueStandard.message(art.entry.url.contains("/art_crop/") ? "lblRogueCardArtCredit" : "lblRogueHubArtCredit",
            art.entry.name, art.entry.artist);
        g2.drawString(NeoLook.fit(credit, g2.getFontMetrics(), w - 48), 26, h - 12);
      }
      g2.dispose();
    }
  }

  private static final class Pips extends JComponent {
    private static final int SIZE = 24;
    private final String colors;

    Pips(String colors) {
      this.colors = colors;
      setPreferredSize(new Dimension(colors.length() * (SIZE + 4), SIZE));
    }

    @Override
    protected void paintComponent(Graphics g) {
      Graphics2D g2 = (Graphics2D) g.create();
      NeoLook.smooth(g2);
      for (int i = 0; i < colors.length(); i++) {
        ManaText.drawSymbol(g2, colors.substring(i, i + 1), i * (SIZE + 4), 0, SIZE);
      }
      g2.dispose();
    }
  }

  private static final class Thumb extends JComponent {
    private final transient Supplier<BufferedImage> card;

    Thumb(Supplier<BufferedImage> card) {
      this.card = card;
      setPreferredSize(new Dimension(CARD_WIDTH, Math.round(CARD_WIDTH * 1.4f)));
      addMouseListener(new MouseAdapter() {
        @Override
        public void mouseEntered(MouseEvent e) {
          CardZoom.enter(Thumb.this, card);
        }

        @Override
        public void mouseExited(MouseEvent e) {
          CardZoom.exit(Thumb.this);
        }
      });
    }

    @Override
    protected void paintComponent(Graphics g) {
      BufferedImage picture = card.get();
      if (picture != null) {
        Graphics2D g2 = (Graphics2D) g.create();
        NeoLook.smooth(g2);
        g2.drawImage(picture, 0, 0, getWidth(), getHeight(), null);
        g2.dispose();
      }
    }
  }
}
