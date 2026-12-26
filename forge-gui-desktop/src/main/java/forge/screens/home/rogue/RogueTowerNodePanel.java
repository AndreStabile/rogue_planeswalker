package forge.screens.home.rogue;

import forge.gamemodes.rogue.RoguePlaneboundType;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.localinstance.skin.FSkinProp;
import forge.toolbox.FSkin;
import forge.util.ImageFetcher;
import forge.util.Localizer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

/**
 * One stop of the Rogue Planeswalker tower map (decided 26/12/2026): a round token with the
 * stop's icon, or the opponent's art once revealed, and its name below. Battles, elites and the
 * boss show their kind even while the opponent is hidden, so a climb can be planned.
 */
final class RogueTowerNodePanel extends NodePanel implements ImageFetcher.Callback {

  static final int TOKEN = 58;
  static final int BOSS_TOKEN = 86;
  static final int WIDTH = 112;
  static final int LABEL = 30;

  /** What a stop is, for its look. */
  enum Kind { BATTLE, ELITE, BOSS, EVENT, SHOP, REST, TREASURE }

  private final Kind kind;
  private final boolean faceDown;
  private final String title;
  private boolean available;
  private transient BufferedImage art;

  RogueTowerNodePanel(RoguePathNode node, boolean faceDown, int difficultyBattle) {
    super(node);
    this.kind = kindOf(node);
    this.faceDown = faceDown;
    int token = kind == Kind.BOSS ? BOSS_TOKEN : TOKEN;
    Dimension size = new Dimension(Math.max(WIDTH, token + 20), token + LABEL + 6);
    setPreferredSize(size);
    setMinimumSize(size);
    setMaximumSize(size);
    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

    String name = kindName(kind);
    StringBuilder tip = new StringBuilder("<html>");
    if (node instanceof NodePlanebound battle) {
      if (!faceDown) {
        name = RogueStandard.displayName(battle.getRoguePlanebound().planeboundName());
        loadArt(battle);
      }
      tip.append("<b>").append(escape(name)).append("</b><br>").append(escape(kindName(kind)));
      tip.append(" · ").append(Localizer.getInstance().getMessage("lblRogueStdTowerLife",
          battle.getPlaneboundLife(difficultyBattle)));
      forge.gamemodes.rogue.effect.StandardCurse curse = battle.getBossCurse() == null ? null
          : forge.gamemodes.rogue.effect.StandardCurse.fromId(battle.getBossCurse());
      if (curse != null) {
        tip.append("<br><b>").append(escape(Localizer.getInstance().getMessage("lblRogueStdBossCurse",
            curse.getTranslatedName()))).append("</b><br>").append(escape(curse.getDescription()));
      }
    } else {
      tip.append("<b>").append(escape(name)).append("</b><br>")
          .append(escape(Localizer.getInstance().getMessage("lblRogueStdTowerTip" + camel(kind))));
    }
    this.title = name;
    setToolTipText(tip.append("</html>").toString());
  }

  static Kind kindOf(RoguePathNode node) {
    if (node instanceof NodePlanebound battle) {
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

  /** Whether the player may climb to this stop now. */
  void setAvailable(boolean available) {
    this.available = available;
    repaint();
  }

  boolean isAvailable() {
    return available;
  }

  /** The center of the token, in this panel's coordinates. */
  java.awt.Point tokenCenter() {
    int token = kind == Kind.BOSS ? BOSS_TOKEN : TOKEN;
    return new java.awt.Point(getWidth() / 2, 3 + token / 2);
  }

  private void loadArt(NodePlanebound battle) {
    try {
      PaperCard card = forge.model.FModel.getMagicDb().getCommonCards()
          .getCard(battle.getRoguePlanebound().planeboundName());
      if (card == null) {
        return;
      }
      BufferedImage image = CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false), this);
      if (image != null && !forge.ImageCache.isDefaultImage(image)) {
        art = NodePlaneboundPanel.cropArt(image);
      }
    } catch (RuntimeException e) {
      art = null;
    }
  }

  @Override
  public void onImageFetched() {
    if (node instanceof NodePlanebound battle && !faceDown) {
      GuiBase.getInterface().invokeInEdtLater(() -> {
        loadArt(battle);
        repaint();
      });
    }
  }

  static Color ringColor(Kind kind) {
    return switch (kind) {
      case BATTLE -> new Color(176, 132, 82);
      case ELITE -> new Color(232, 186, 74);
      case BOSS -> new Color(236, 96, 52);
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
    int token = kind == Kind.BOSS ? BOSS_TOKEN : TOKEN;
    int x = (getWidth() - token) / 2;
    int y = 3;
    boolean dim = isCompleted || !available && !isSelected;
    Color ring = ringColor(kind);

    if (available || isSelected || isHovered) {
      // a glow behind the stops the player can climb to
      for (int i = 10; i > 0; i -= 2) {
        g2.setColor(new Color(ring.getRed(), ring.getGreen(), ring.getBlue(), isHovered ? 34 : 22));
        g2.fill(new Ellipse2D.Double(x - i, y - i, token + 2 * i, token + 2 * i));
      }
    }

    Shape circle = new Ellipse2D.Double(x, y, token, token);
    g2.setPaint(new GradientPaint(x, y, new Color(52, 44, 38), x, y + token, new Color(18, 15, 13)));
    g2.fill(circle);
    if (art != null) {
      Graphics2D clip = (Graphics2D) g2.create();
      clip.clip(circle);
      double scale = Math.max(token / (double) art.getWidth(), token / (double) art.getHeight());
      int w = (int) Math.round(art.getWidth() * scale);
      int h = (int) Math.round(art.getHeight() * scale);
      clip.drawImage(art, x + (token - w) / 2, y + (token - h) / 2, w, h, null);
      clip.dispose();
    } else {
      int size = (int) (token * 0.56);
      FSkin.drawImage(g2, FSkin.getImage(icon(kind)), x + (token - size) / 2, y + (token - size) / 2, size, size);
      if (faceDown && node instanceof NodePlanebound) {
        g2.setFont(FSkin.getRelativeBoldFont(14).getBaseFont());
        g2.setColor(new Color(240, 228, 200));
        g2.drawString("?", x + token - 15, y + token - 6);
      }
    }
    if (dim) {
      g2.setColor(new Color(10, 8, 6, isCompleted ? 150 : 110));
      g2.fill(circle);
    }

    float stroke = isSelected ? 4f : available || isHovered ? 3f : 2f;
    g2.setStroke(new BasicStroke(stroke));
    g2.setColor(isSelected ? new Color(70, 120, 255) : isHovered ? new Color(255, 215, 0)
        : dim ? ring.darker().darker() : ring);
    g2.draw(new Ellipse2D.Double(x + stroke / 2, y + stroke / 2, token - stroke, token - stroke));

    if (isCompleted) {
      int c = 20;
      int cx = x + token - c + 2;
      int cy = y - 2;
      g2.setColor(new Color(60, 170, 90));
      g2.fillOval(cx, cy, c, c);
      g2.setColor(Color.WHITE);
      g2.setStroke(new BasicStroke(2f));
      g2.drawPolyline(new int[] {cx + 5, cx + 9, cx + 15}, new int[] {cy + 10, cy + 14, cy + 6}, 3);
    }

    Font font = FSkin.getRelativeBoldFont(kind == Kind.BOSS ? 13 : 11).getBaseFont();
    g2.setFont(font);
    FontMetrics fm = g2.getFontMetrics();
    String text = fit(title, fm, getWidth() - 4);
    int tx = (getWidth() - fm.stringWidth(text)) / 2;
    int ty = y + token + fm.getAscent() + 3;
    g2.setColor(new Color(0, 0, 0, 170));
    g2.drawString(text, tx + 1, ty + 1);
    g2.setColor(dim ? new Color(170, 160, 145) : new Color(242, 230, 205));
    g2.drawString(text, tx, ty);
    g2.dispose();
  }

  private static String fit(String text, FontMetrics fm, int width) {
    if (fm.stringWidth(text) <= width) {
      return text;
    }
    String t = text;
    while (t.length() > 1 && fm.stringWidth(t + "…") > width) {
      t = t.substring(0, t.length() - 1);
    }
    return t + "…";
  }

  private static String escape(String text) {
    return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
