package forge.screens.home.rogue;

import forge.game.card.CardView;
import forge.gamemodes.rogue.RogueDeck;
import forge.gui.CardPicturePanel;
import forge.item.PaperCard;
import forge.toolbox.FSkin.SkinnedPanel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/**
 * Panel for displaying a commander card in the start view. Shows the commander card and allows
 * single selection. For locked commanders, shows a card back with a lock indicator; a locked
 * Rogue Planeswalker character shows its own picture, darkened (28/12/2026).
 */
public class CommanderCardPanel extends SkinnedPanel {
  private static final ExecutorService ART = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "rogue-character-art");
    thread.setDaemon(true);
    return thread;
  });

  private final transient RogueDeck commander;
  private final PaperCard commanderCard;
  private final CardPicturePanel cardPicture;
  private boolean selected;
  private boolean highlighted;  // For locked commanders when clicked
  private boolean hovered;      // For hover effect
  private boolean dimmed;
  private final boolean locked;
  private boolean artShown;
  private transient Consumer<CommanderCardPanel> selectionCallback;

  public CommanderCardPanel(RogueDeck commander, VSubmenuRogueStart view) {
    super(null);
    this.commander = commander;
    // Get the commander card from the start deck
    this.commanderCard = commander.getCommanderCard();
    this.selected = false;
    this.locked = !commander.isUnlocked();
    this.cardPicture = new CardPicturePanel();

    setOpaque(false);
    setLayout(null); // Manual layout

    // Display commander card or card back for locked commanders
    if (locked) {
      cardPicture.setCard(CardView.getCardForUi(commanderCard).getCurrentState(), false);
    } else {
      cardPicture.setItem(commanderCard);
    }
    if (commander.isStandard()) { // a Rogue Planeswalker character
      showArtCard();
    }
    cardPicture.setOpaque(false);
    add(cardPicture);

    // Add mouse listener for selection
    addMouseListener(new MouseAdapter() {
      @Override
      public void mouseClicked(MouseEvent e) {
        if (selectionCallback != null) {
          selectionCallback.accept(CommanderCardPanel.this);
        }
      }

      @Override
      public void mouseEntered(MouseEvent e) {
        hovered = true;
        if (!locked && !forge.gamemodes.rogue.RogueOwnPath.isPlaceholder(commander)) {
          CardZoom.enter(CommanderCardPanel.this, () -> CardUtil.getZoomImage(commanderCard, false));
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        repaint();
      }

      @Override
      public void mouseExited(MouseEvent e) {
        hovered = false;
        CardZoom.exit(CommanderCardPanel.this);
        setCursor(Cursor.getDefaultCursor());
        repaint();
      }
    });

    // Add mouse wheel listener for card zoom (only for unlocked commanders)
    addMouseWheelListener(e -> {
      if (!locked && e.getWheelRotation() < 0 && view.getZoomUtil() != null) { // Scroll up to zoom
        CardZoom.exit(CommanderCardPanel.this);
        view.getZoomUtil().showZoom(commanderCard);
      }
    });
  }

  /**
   * In Rogue Planeswalker the choice shows the planeswalker's Art Card instead of the card (the
   * card itself still opens with the mouse wheel). The image is fetched once, then kept.
   */
  private void showArtCard() {
    RogueArtCards.CharacterArt art = RogueArtCards.characters().get(commanderCard.getName());
    if (art == null) {
      return;
    }
    // One at a time and off the screen's thread: there are 53 pictures, and those free to play come first
    ART.execute(() -> {
      if (!RogueArtCards.isCached(art.entry) && !RogueArtCards.fetch(art.entry)) {
        return;
      }
      try {
        BufferedImage image = ImageIO.read(RogueArtCards.fileOf(art.entry));
        if (image != null) {
          BufferedImage portrait = RogueArtCards.portrait(image, art.entry.turn, art.focus);
          BufferedImage shown = locked ? darkened(portrait) : portrait;
          SwingUtilities.invokeLater(() -> {
            artShown = true;
            cardPicture.setItem(shown);
            repaint();
          });
        }
      } catch (IOException e) {
        // a damaged file: the card itself stays
      }
    });
  }

  /** The picture of a character still locked: almost gray, and half as bright. */
  static BufferedImage darkened(BufferedImage image) {
    BufferedImage out = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        int p = image.getRGB(x, y);
        int r = p >> 16 & 255;
        int g = p >> 8 & 255;
        int b = p & 255;
        int gray = (r * 54 + g * 183 + b * 19) / 256;
        out.setRGB(x, y, p & 0xff000000 | dark(r, gray) << 16 | dark(g, gray) << 8 | dark(b, gray));
      }
    }
    return out;
  }

  private static int dark(int channel, int gray) {
    return (gray * 85 + channel * 15) * 55 / 10000;
  }

  public void setSelectionCallback(Consumer<CommanderCardPanel> callback) {
    this.selectionCallback = callback;
  }

  public void setSelected(boolean selected) {
    this.selected = selected;
    repaint();
  }

  public boolean isSelected() {
    return selected;
  }

  public void setDimmed(boolean dimmed) {
    if (this.dimmed != dimmed) {
      this.dimmed = dimmed;
      repaint();
    }
  }

  public void setHighlighted(boolean highlighted) {
    this.highlighted = highlighted;
    repaint();
  }

  public boolean isHighlighted() {
    return highlighted;
  }

  public RogueDeck getCommander() {
    return commander;
  }

  public boolean isLocked() {
    return locked;
  }

  public void refreshHiddenCardImage() {
    if (locked && !artShown) {
      cardPicture.onImageFetched();
    }
  }

  @Override
  public void setVisible(boolean visible) {
    if (!visible) {
      hovered = false;
      setCursor(Cursor.getDefaultCursor());
    }
    super.setVisible(visible);
  }

  @Override
  public void doLayout() {
    // Make card picture fill the panel
    cardPicture.setBounds(0, 0, getWidth(), getHeight());
  }

  @Override
  public void paint(Graphics g) {
    super.paint(g);

    Graphics2D g2d = (Graphics2D) g;
    int width = getWidth();
    int height = getHeight();

    // Draw selection indicators if selected (unlocked commanders)
    if (selected) {
      CardUtil.drawSelectionHighlight(g2d, width, height);
    }
    // Draw yellow/gold border if highlighted (locked commanders when clicked)
    else if (highlighted) {
      g2d.setColor(new Color(255, 215, 0));  // Gold color
      g2d.setStroke(new BasicStroke(6));
      g2d.drawRect(3, 3, width - 6, height - 6);
    }
    // Draw hover border (yellow/gold) when not selected and not highlighted
    else if (hovered) {
      g2d.setColor(new Color(255, 215, 0));  // Gold color
      g2d.setStroke(new BasicStroke(4));
      g2d.drawRect(3, 3, width - 6, height - 6);
    }

    if (dimmed) {
      g2d.setColor(new Color(70, 70, 70, 145));
      g2d.fillRect(0, 0, width, height);
    }
  }
}
