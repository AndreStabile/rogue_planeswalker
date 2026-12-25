package forge.web.images;

import forge.ImageKeys;
import forge.gamemodes.rogue.RogueRelicArt;
import forge.gamemodes.rogue.RogueStandard;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.util.ImageUtil;
import forge.util.Localizer;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The pictures of Rogue Planeswalker relics for the browser. A relic is a custom card with no picture, so the server
 * draws its card: the name, the art of the relic's Art Card, the word Relic and the rules text, in the mode's dark
 * frame with aged gold lines. Desktop draws the same relic with Forge's own card renderer and the same art.
 */
public final class RelicCards {
    /** Card size, as Forge draws a card without a picture. */
    static final int W = 488;
    static final int H = 680;
    /** Bumped when the drawing changes, so a card drawn by an older version is drawn again. */
    private static final int VERSION = 1;

    private static final Color FRAME = new Color(0x0d0b09);
    private static final Color GOLD = new Color(0x9c7a45);
    private static final Color GOLD_LIGHT = new Color(0xd8b878);
    private static final Color PANEL_TOP = new Color(0x2a2118);
    private static final Color PANEL_BOTTOM = new Color(0x15100c);
    private static final Color TEXT_BOX = new Color(0x1c1610);
    private static final Color INK = new Color(0xeee2c6);
    private static final Color CREDIT = new Color(0xa38c62);

    private RelicCards() {
    }

    /** The relic a card picture key shows ("c:Rogue Relic - Serra's Aegis|???|1"), or null when it is no relic with art. */
    public static String relicId(final String imageKey) {
        if (imageKey == null || !imageKey.startsWith(ImageKeys.CARD_PREFIX) || !ImageFiles.safeKey(imageKey)) {
            return null;
        }
        if (imageKey.endsWith(ImageKeys.BACKFACE_POSTFIX)) {
            return null;
        }
        final PaperCard card = ImageUtil.getPaperCardFromImageKey(imageKey);
        return card == null ? null : RogueRelicArt.relicIdOfCard(card.getName());
    }

    /** The relic's art alone, as a sleeve or a command zone plaque shows it, or null before it is downloaded. */
    public static File art(final String relicId) {
        return RogueRelicArt.cached(relicId);
    }

    /** The relic's whole card, drawn once its art is downloaded, or null before. */
    public static File card(final String relicId) {
        final File art = RogueRelicArt.cached(relicId);
        if (art == null) {
            return null;
        }
        final String language = FModel.getPreferences().getPref(FPref.UI_LANGUAGE);
        final File card = new File(art.getParentFile(), "card-" + relicId + "-" + language + "-v" + VERSION + ".jpg");
        if (card.isFile() && card.length() > 0 && card.lastModified() >= art.lastModified()) {
            return card;
        }
        try {
            final BufferedImage drawn = draw(relicId, ImageIO.read(art));
            final File part = new File(card.getPath() + ".part");
            if (drawn == null || !ImageIO.write(drawn, "jpg", part) || !part.renameTo(card) && !(card.delete() && part.renameTo(card))) {
                part.delete();
                return null;
            }
            return card;
        } catch (final IOException | RuntimeException ex) {
            return null;
        }
    }

    /** Draws the relic's card around its art. */
    public static BufferedImage draw(final String relicId, final BufferedImage art) {
        if (art == null) {
            return null;
        }
        final String[] relic = RogueStandard.relicNameAndText(relicId);
        final RogueRelicArt.Entry entry = RogueRelicArt.entry(relicId);
        final String name = relic == null ? relicId : relic[0];
        final String text = relic == null ? "" : relic[1];
        final BufferedImage card = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = card.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(FRAME);
            g.fillRect(0, 0, W, H);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(3f));
            g.drawRoundRect(12, 12, W - 24, H - 24, 22, 22);

            // name bar
            panel(g, new RoundRectangle2D.Float(26, 26, W - 52, 46, 12, 12));
            g.setColor(INK);
            g.setFont(fit(g, name, new Font(Font.SERIF, Font.BOLD, 24), W - 80));
            drawCentredY(g, name, 40, 26 + 23);

            // art, filling its box and cut evenly at the sides or the top and bottom
            final int ax = 30;
            final int ay = 80;
            final int aw = W - 60;
            final int ah = 310;
            final double scale = Math.max((double) aw / art.getWidth(), (double) ah / art.getHeight());
            final int dw = (int) Math.ceil(art.getWidth() * scale);
            final int dh = (int) Math.ceil(art.getHeight() * scale);
            final Shape clip = g.getClip();
            g.clipRect(ax, ay, aw, ah);
            g.drawImage(art, ax + (aw - dw) / 2, ay + (ah - dh) / 2, dw, dh, null);
            g.setClip(clip);
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(2f));
            g.drawRect(ax, ay, aw, ah);

            // type bar
            panel(g, new RoundRectangle2D.Float(26, 398, W - 52, 36, 10, 10));
            g.setColor(GOLD_LIGHT);
            g.setFont(new Font(Font.SERIF, Font.BOLD, 19));
            drawCentredY(g, Localizer.getInstance().getMessage("lblRogueStdRelicType"), 40, 398 + 18);

            // rules text
            final int tx = 30;
            final int ty = 442;
            final int tw = W - 60;
            final int th = 176;
            g.setColor(TEXT_BOX);
            g.fillRoundRect(tx, ty, tw, th, 10, 10);
            g.setColor(GOLD.darker());
            g.setStroke(new BasicStroke(1.5f));
            g.drawRoundRect(tx, ty, tw, th, 10, 10);
            drawRules(g, text, tx + 14, ty + 12, tw - 28, th - 20);

            // credit
            if (entry != null) {
                g.setColor(CREDIT);
                g.setFont(fit(g, credit(entry), new Font(Font.SANS_SERIF, Font.PLAIN, 13), W - 70));
                drawCentredY(g, credit(entry), 36, 646);
            }
        } finally {
            g.dispose();
        }
        return card;
    }

    static String credit(final RogueRelicArt.Entry entry) {
        return "Illus. " + entry.artist() + " · Art Card: " + entry.artCard();
    }

    private static void panel(final Graphics2D g, final RoundRectangle2D.Float shape) {
        g.setPaint(new GradientPaint(0, shape.y, PANEL_TOP, 0, shape.y + shape.height, PANEL_BOTTOM));
        g.fill(shape);
        g.setColor(GOLD);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(shape);
    }

    private static void drawCentredY(final Graphics2D g, final String text, final int x, final int centreY) {
        final FontMetrics fm = g.getFontMetrics();
        g.drawString(text, x, centreY + (fm.getAscent() - fm.getDescent()) / 2);
    }

    /** The font made smaller until the text fits the width. */
    private static Font fit(final Graphics2D g, final String text, final Font font, final int width) {
        Font f = font;
        while (f.getSize() > 10 && g.getFontMetrics(f).stringWidth(text) > width) {
            f = f.deriveFont((float) f.getSize() - 1);
        }
        return f;
    }

    /** The rules text, wrapped in its box, its font made smaller until all of it fits. */
    private static void drawRules(final Graphics2D g, final String text, final int x, final int y, final int width, final int height) {
        g.setColor(INK);
        for (int size = 20; size >= 11; size--) {
            final Font font = new Font(Font.SANS_SERIF, Font.PLAIN, size);
            final FontMetrics fm = g.getFontMetrics(font);
            final List<String> lines = wrap(text, fm, width);
            final int lineHeight = fm.getHeight();
            final int paragraphGap = size / 2;
            int total = 0;
            for (final String line : lines) {
                total += line.isEmpty() ? paragraphGap : lineHeight;
            }
            if (total <= height || size == 11) {
                g.setFont(font);
                int baseline = y + fm.getAscent();
                for (final String line : lines) {
                    if (line.isEmpty()) {
                        baseline += paragraphGap;
                        continue;
                    }
                    g.drawString(line, x, baseline);
                    baseline += lineHeight;
                }
                return;
            }
        }
    }

    /** Words broken into lines that fit the width. A new paragraph starts after an empty line. */
    static List<String> wrap(final String text, final FontMetrics fm, final int width) {
        final List<String> lines = new ArrayList<>();
        final String[] paragraphs = text.replace("\\n", "\n").split("\n");
        for (int p = 0; p < paragraphs.length; p++) {
            if (p > 0) {
                lines.add("");
            }
            final StringBuilder line = new StringBuilder();
            for (final String word : paragraphs[p].trim().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                final String tried = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && fm.stringWidth(tried) > width) {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(tried);
                }
            }
            if (line.length() > 0) {
                lines.add(line.toString());
            }
        }
        return lines;
    }
}
