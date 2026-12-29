package forge.screens.home.rogue;

import forge.gamemodes.rogue.RoguePlaneboundType;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.localinstance.skin.FSkinProp;
import forge.toolbox.FSkin;
import forge.util.Localizer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

/**
 * One stop of the Rogue Planeswalker tower map, as a card like the map's earlier stops (André, 26/12/2026): a picture
 * area with the stop's icon, its kind below and, for battles, the opponent's life. Battles never show the opponent's
 * art, name or colors on the map: that is left for relics that reveal it. A duel is the exception: it shows the planeswalker
 * the player can free there (28/12/2026).
 */
final class RogueTowerNodePanel extends NodePanel {

  static final int CARD_WIDTH = 150;
  static final int CARD_HEIGHT = 116;
  static final int BOSS_WIDTH = 190;
  static final int BOSS_HEIGHT = 136;
  private static final int PICTURE = 64;
  private static final int ARC = 16;

  /** What a stop is, for its look. */
  enum Kind { BATTLE, ELITE, BOSS, DUEL, EVENT, SHOP, REST, TREASURE }

  private final Kind kind;
  private final String title;
  private final String detail;
  private boolean available;
  private java.awt.image.BufferedImage face;

  RogueTowerNodePanel(RoguePathNode node, int difficultyBattle) {
    super(node);
    this.kind = kindOf(node);
    Dimension size = kind == Kind.BOSS ? new Dimension(BOSS_WIDTH, BOSS_HEIGHT) : new Dimension(CARD_WIDTH, CARD_HEIGHT);
    setPreferredSize(size);
    setMinimumSize(size);
    setMaximumSize(size);
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

    Localizer loc = Localizer.getInstance();
    String rival = forge.gamemodes.rogue.RogueDuels.rivalOf(node);
    String rivalName = rival == null ? "" : forge.gamemodes.rogue.RogueFaces.shortName(rival);
    this.face = rival == null ? null : face(rival, true);
    this.title = rival == null ? kindName(kind) : kindName(kind) + ": " + rivalName;
    StringBuilder tip = new StringBuilder("<html><b>").append(escape(title)).append("</b><br>");
    if (node instanceof NodePlanebound battle) {
      this.detail = "\u2665 " + battle.getPlaneboundLife(difficultyBattle);
      tip.append(escape(loc.getMessage("lblRogueStdTowerTip" + camel(kind), rivalName))).append("<br>")
          .append(escape(loc.getMessage("lblRogueStdTowerLife", battle.getPlaneboundLife(difficultyBattle))));
      forge.gamemodes.rogue.effect.StandardCurse curse = battle.getBossCurse() == null ? null
          : forge.gamemodes.rogue.effect.StandardCurse.fromId(battle.getBossCurse());
      if (curse != null) {
        tip.append("<br><b>").append(escape(loc.getMessage("lblRogueStdBossCurse", curse.getTranslatedName())))
            .append("</b><br>").append(escape(curse.getDescription()));
      }
    } else {
      this.detail = null;
      tip.append(escape(loc.getMessage("lblRogueStdTowerTip" + camel(kind))));
    }
    setToolTipText(RogueUIHelper.withSymbols(tip.append("</html>").toString()));
  }

  static Kind kindOf(RoguePathNode node) {
    if (node instanceof NodePlanebound battle) {
      if (battle.getRival() != null) {
        return Kind.DUEL;
      }
      RoguePlaneboundType type = battle.getPlaneboundType();
      return type == RoguePlaneboundType.BOSS ? Kind.BOSS
          : type == RoguePlaneboundType.ELITE ? Kind.ELITE : Kind.BATTLE;
    }
    return switch (node.getType()) {
      case EVENT -> Kind.EVENT;
      case BAZAAR -> Kind.SHOP;
      case SANCTUM -> Kind.REST;
      default -> Kind.TREASURE;
    };
  }

  /** The art of the rival's card, or null until it is on the disk. */
  private java.awt.image.BufferedImage face(String rival, boolean fetch) {
    forge.item.PaperCard card = forge.gamemodes.rogue.RogueFaces.card(rival);
    if (card == null) {
      return null;
    }
    // fetch at most once, so a missing image cannot loop
    java.awt.image.BufferedImage image = fetch
        ? CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false), () -> javax.swing.SwingUtilities.invokeLater(() -> {
          face = face(rival, false);
          repaint();
        }))
        : forge.ImageCache.getCardOriginalImageInfo(card.getImageKey(false), true).getLeft();
    return image == null ? null : NodePlaneboundPanel.cropArt(image);
  }

  static String kindName(Kind kind) {
    return Localizer.getInstance().getMessage("lblRogueStdTowerKind" + camel(kind));
  }

  /** BATTLE as Battle, for the interface keys. */
  private static String camel(Kind kind) {
    return kind.name().charAt(0) + kind.name().substring(1).toLowerCase(java.util.Locale.ROOT);
  }

  Kind getKind() {
    return kind;
  }

  String getTitle() {
    return title;
  }

  /** Whether the player may climb to this stop now. */
  void setAvailable(boolean available) {
    this.available = available;
    repaint();
  }

  boolean isAvailable() {
    return available;
  }

  static Color ringColor(Kind kind) {
    return switch (kind) {
      case BATTLE -> new Color(176, 132, 82);
      case ELITE -> new Color(232, 186, 74);
      case BOSS -> new Color(236, 96, 52);
      case DUEL -> new Color(255, 111, 156);
      case EVENT -> new Color(150, 118, 240);
      case SHOP -> new Color(214, 176, 92);
      case REST -> new Color(244, 142, 54);
      case TREASURE -> new Color(86, 140, 255);
    };
  }

  private static FSkinProp icon(Kind kind) {
    return switch (kind) {
      case BATTLE -> FSkinProp.ICO_QUEST_BIG_SWORD;
      case ELITE -> FSkinProp.ICO_QUEST_BIG_AXE;
      case BOSS -> FSkinProp.ICO_QUEST_BIG_SHIELD;
      case DUEL -> FSkinProp.ICO_QUEST_BIG_STAKES;
      case EVENT -> FSkinProp.ICO_QUEST_BIG_BOOK;
      case SHOP -> FSkinProp.ICO_QUEST_BIG_COIN;
      case REST -> FSkinProp.ICO_QUEST_BIG_ELIXIR;
      case TREASURE -> FSkinProp.ICO_QUEST_BIG_HOUSE;
    };
  }

  @Override
  public void paint(Graphics g) {
    Graphics2D g2 = (Graphics2D) g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    int w = getWidth();
    int h = getHeight();
    boolean dim = isCompleted || !available && !isSelected;
    Color ring = ringColor(kind);

    // the card, as the map's stops were before the tower
    RoundRectangle2D card = new RoundRectangle2D.Double(1, 1, w - 3, h - 3, ARC, ARC);
    g2.setColor(new Color(22, 20, 26, 235));
    g2.fill(card);

    // the picture area: the stop's icon on a soft glow of its color
    int pad = 6;
    int picH = kind == Kind.BOSS ? PICTURE + 14 : PICTURE;
    RoundRectangle2D picture = new RoundRectangle2D.Double(pad, pad, w - 2 * pad, picH, ARC - 6, ARC - 6);
    g2.setPaint(new java.awt.RadialGradientPaint(w / 2f, pad + picH / 2f, w / 2f, new float[] {0f, 1f},
        new Color[] {new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), 90), new Color(26, 22, 34)}));
    g2.fill(picture);
    if (face != null) {
      java.awt.Shape clip = g2.getClip();
      g2.clip(picture);
      int faceW = w - 2 * pad;
      int faceH = Math.max(picH, face.getHeight() * faceW / face.getWidth());
      g2.drawImage(face, pad, pad - (faceH - picH) / 4, faceW, faceH, null);
      g2.setClip(clip);
    } else {
      int size = (int) (picH * 0.78);
      FSkin.drawImage(g2, FSkin.getImage(icon(kind)), (w - size) / 2, pad + (picH - size) / 2, size, size);
    }

    Font font = FSkin.getRelativeBoldFont(kind == Kind.BOSS ? 14 : 12).getBaseFont();
    g2.setFont(font);
    FontMetrics fm = g2.getFontMetrics();
    int ty = pad + picH + fm.getAscent() + 4;
    String text = fit(title, fm, w - 10);
    g2.setColor(kind == Kind.ELITE || kind == Kind.BOSS || kind == Kind.DUEL ? ring.brighter() : new Color(240, 230, 210));
    g2.drawString(text, (w - fm.stringWidth(text)) / 2, ty);
    if (detail != null) {
      Font small = font.deriveFont(Font.PLAIN, font.getSize2D() - 1f);
      g2.setFont(small);
      FontMetrics sm = g2.getFontMetrics();
      g2.setColor(new Color(240, 110, 110));
      g2.drawString(detail, (w - sm.stringWidth(detail)) / 2, ty + sm.getHeight());
    }

    if (dim) {
      g2.setColor(new Color(8, 6, 10, isCompleted ? 150 : 105));
      g2.fill(card);
    }
    if (available || isHovered) {
      for (int i = 1; i <= 3; i++) {
        g2.setColor(new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), 50 - 12 * i));
        g2.setStroke(new BasicStroke(2f + 2 * i));
        g2.draw(card);
      }
    }
    float stroke = isSelected ? 3.5f : available || isHovered ? 2.5f : 1.5f;
    g2.setStroke(new BasicStroke(stroke));
    g2.setColor(isSelected ? new Color(255, 215, 0) : isHovered ? new Color(255, 230, 150)
        : dim ? new Color(120, 110, 100, 160) : ring);
    g2.draw(card);

    if (isCompleted) {
      int c = 22;
      int cx = w - c - 4;
      int cy = 4;
      g2.setColor(new Color(60, 170, 90));
      g2.fillOval(cx, cy, c, c);
      g2.setColor(Color.WHITE);
      g2.setStroke(new BasicStroke(2f));
      g2.drawPolyline(new int[] {cx + 6, cx + 10, cx + 16}, new int[] {cy + 11, cy + 15, cy + 7}, 3);
    }
    g2.dispose();
  }

  private static String fit(String text, FontMetrics fm, int width) {
    if (fm.stringWidth(text) <= width) {
      return text;
    }
    String t = text;
    while (t.length() > 1 && fm.stringWidth(t + "\u2026") > width) {
      t = t.substring(0, t.length() - 1);
    }
    return t + "\u2026";
  }

  private static String escape(String text) {
    return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
