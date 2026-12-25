package forge.screens.home.rogue;

import forge.ImageCache;
import forge.gamemodes.rogue.RogueRelicArt;
import forge.item.IPaperCard;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The art the desktop draws in a relic's card. A relic is a custom card with no picture, so Forge draws its card,
 * and this gives that card the art of the relic's Art Card. A relic drawn before its art arrived is drawn again
 * once it arrives: Forge keeps the drawn card, so the cache is emptied then.
 */
public final class RelicPictures {
  private static final Map<String, BufferedImage> ART = new ConcurrentHashMap<>();
  private static Timer redraw;

  private RelicPictures() {
  }

  /** The art of the relic the card shows, or null when it is no relic or its art has not arrived (it is fetched then). */
  public static BufferedImage art(IPaperCard card) {
    String relicId = card == null ? null : RogueRelicArt.relicIdOfCard(card.getName());
    if (relicId == null) {
      return null;
    }
    BufferedImage art = ART.get(relicId);
    if (art != null) {
      return art;
    }
    File file = RogueRelicArt.cached(relicId);
    if (file == null) {
      listen();
      RogueRelicArt.fetch(relicId, null);
      return null;
    }
    try {
      art = ImageIO.read(file);
    } catch (IOException ex) {
      return null;
    }
    if (art != null) {
      ART.put(relicId, art);
    }
    return art;
  }

  /** The line under the relic's card that names the painter, or null when it is no relic. */
  public static String credit(IPaperCard card) {
    RogueRelicArt.Entry entry = card == null ? null : RogueRelicArt.entry(RogueRelicArt.relicIdOfCard(card.getName()));
    return entry == null ? null : "Illus. " + entry.artist();
  }

  /** Starts downloading every relic's art that is missing, so the relics have art from the first match. */
  public static void prefetch() {
    listen();
    RogueRelicArt.fetchAll();
  }

  private static synchronized void listen() {
    if (redraw != null) {
      return;
    }
    // Several arrivals close together empty the cache once
    redraw = new Timer(600, e -> {
      ImageCache.clear();
      for (Window window : Window.getWindows()) {
        window.repaint();
      }
    });
    redraw.setRepeats(false);
    RogueRelicArt.addArrivalListener(relicId -> SwingUtilities.invokeLater(redraw::restart));
  }
}
