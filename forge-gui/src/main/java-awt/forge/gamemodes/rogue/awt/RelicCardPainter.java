package forge.gamemodes.rogue.awt;

import forge.gamemodes.rogue.RogueNeoRelics;
import forge.gamemodes.rogue.RogueRelicArt;
import forge.gamemodes.rogue.RogueStandard;
import forge.localinstance.properties.ForgeConstants;
import forge.util.Localizer;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Draws a Rogue Planeswalker relic as a Magic artifact card, in the mode's dark metal and aged gold. The program and
 * the web server both draw with it, so a relic looks the same in each. It needs java.awt, which phones lack: this
 * folder is compiled by forge-gui-desktop and forge-gui-web, and is no part of forge-gui.
 */
public final class RelicCardPainter {
    /** The card's size at scale 1. */
    public static final int W = 488;
    public static final int H = 680;
    /** Raise it when the drawing changes, so that saved cards are drawn again. */
    public static final int VERSION = 2;

    private static final Color BORDER = new Color(0x0d0b09);
    private static final Color GOLD = new Color(0x9c7a45);
    private static final Color GOLD_LIGHT = new Color(0xd8b878);
    private static final Color METAL_TOP = new Color(0x4b3b27);
    private static final Color METAL_BOTTOM = new Color(0x211911);
    private static final Color BAR_TOP = new Color(0x3a2d1e);
    private static final Color BAR_BOTTOM = new Color(0x17110c);
    private static final Color TEXT_TOP = new Color(0x231b13);
    private static final Color TEXT_BOTTOM = new Color(0x17120d);
    private static final Color INK = new Color(0xeee2c6);
    private static final Color CREDIT = new Color(0xa38c62);

    private static final Rectangle2D.Float ART = new Rectangle2D.Float(37, 79, 414, 302);
    private static final Rectangle2D.Float TEXT = new Rectangle2D.Float(37, 425, 414, 194);

    private static final float RULES_WIDTH = TEXT.width - 34;
    /** Heights within the rules text, in font sizes. */
    private static final float LINE_HEIGHT = 1.18f;
    private static final float PARAGRAPH_GAP = 0.5f;

    private static Font title;
    private static Font text;
    private static Font bold;

    private RelicCardPainter() {
    }

    /** The relic's card. Without art (it has not arrived yet) the art box stays dark. */
    public static BufferedImage draw(final String relicId, final BufferedImage art, final float scale) {
        final BufferedImage card = new BufferedImage(Math.round(W * scale), Math.round(H * scale), BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = card.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.scale(scale, scale);
            paint(g, relicId, art);
        } finally {
            g.dispose();
        }
        return card;
    }

    private static void paint(final Graphics2D g, final String relicId, final BufferedImage art) {
        loadFonts();
        final String[] relic = RogueStandard.relicNameAndText(relicId);
        final String name = relic == null ? relicId : relic[0];
        final String rules = relic == null ? "" : relic[1];
        final RogueNeoRelics.Entry neo = RogueNeoRelics.entry(relicId);
        final boolean legendary = neo != null && neo.rarity() == RogueNeoRelics.Rarity.LEGENDARY;

        g.setColor(BORDER);
        g.fill(new RoundRectangle2D.Float(0, 0, W, H, 44, 44));
        frame(g);
        if (legendary) {
            crown(g);
        }
        art(g, trimmed(art, RogueRelicArt.entry(relicId)));

        final Shape nameBar = bar(27, 32, 434, 44);
        plate(g, nameBar);
        g.setColor(INK);
        g.setFont(fit(g, name, title.deriveFont(29f), 398));
        drawCentredY(g, name, 45, 54);

        final Shape typeBar = bar(27, 383, 434, 39);
        plate(g, typeBar);
        final String type = Localizer.getInstance().getMessage(legendary ? "lblRogueStdRelicLegendaryTypeLine" : "lblRogueStdRelicTypeLine");
        g.setColor(GOLD_LIGHT);
        g.setFont(fit(g, type, title.deriveFont(23f), 355));
        drawCentredY(g, type, 45, 402.5f);
        gem(g, 434, 402.5f, 13, rarityColor(relicId, neo));

        textBox(g);
        drawRules(g, rules);

        final RogueRelicArt.Entry entry = RogueRelicArt.entry(relicId);
        if (entry != null) {
            final String painter = "Illus. " + entry.artist();
            final String source = "Art Card: " + entry.artCard();
            g.setColor(GOLD_LIGHT);
            g.setFont(fit(g, painter, bold.deriveFont(13f), 420));
            drawCentredY(g, painter, 34, 644);
            g.setColor(CREDIT);
            g.setFont(fit(g, source, text.deriveFont(12f), 420));
            drawCentredY(g, source, 34, 660);
        }
    }

    /** The metal plate all else sits on: worn, engraved, and rounded at the foot as a Magic frame is. */
    private static void frame(final Graphics2D g) {
        final Path2D.Float plate = new Path2D.Float();
        plate.moveTo(28, 20);
        plate.lineTo(460, 20);
        plate.quadTo(468, 20, 468, 28);
        plate.lineTo(468, 596);
        plate.curveTo(468, 618, 456, 632, 436, 632);
        plate.lineTo(52, 632);
        plate.curveTo(32, 632, 20, 618, 20, 596);
        plate.lineTo(20, 28);
        plate.quadTo(20, 20, 28, 20);
        plate.closePath();
        g.setPaint(new GradientPaint(0, 20, METAL_TOP, 0, 632, METAL_BOTTOM));
        g.fill(plate);

        final Shape clip = g.getClip();
        g.clip(plate);
        // light falling across the metal
        g.setPaint(new GradientPaint(20, 20, alpha(GOLD_LIGHT, 60), 250, 330, alpha(GOLD_LIGHT, 0)));
        g.fill(plate);
        // brushed scratches, always the same ones
        final Random random = new Random(7);
        g.setStroke(new BasicStroke(0.7f));
        for (int i = 0; i < 700; i++) {
            final float x = 10 + random.nextFloat() * 460;
            final float y = 20 + random.nextFloat() * 612;
            final float length = 8 + random.nextFloat() * 50;
            g.setColor(random.nextBoolean() ? alpha(GOLD_LIGHT, 10 + random.nextInt(18)) : alpha(Color.BLACK, 20 + random.nextInt(40)));
            g.draw(new Line2D.Float(x, y, x + length, y + length * 0.12f));
        }
        g.setClip(clip);

        // a bevel: a dark line outside, a gold one inside it
        g.setColor(alpha(Color.BLACK, 200));
        g.setStroke(new BasicStroke(3.5f));
        g.draw(plate);
        g.setPaint(new GradientPaint(0, 20, GOLD_LIGHT, 0, 632, GOLD.darker()));
        g.setStroke(new BasicStroke(1.6f));
        g.draw(plate);

        // rivets, beside the text box's foot
        for (final float x : new float[] {28.5f, 459.5f}) {
            for (final float y : new float[] {440, 522, 604}) {
                rivet(g, x, y);
            }
        }
    }

    private static void rivet(final Graphics2D g, final float x, final float y) {
        g.setPaint(new RadialGradientPaint(x - 1, y - 1, 4, new float[] {0, 1}, new Color[] {GOLD_LIGHT, METAL_BOTTOM}));
        g.fill(new Ellipse2D.Float(x - 3, y - 3, 6, 6));
    }

    /** A legendary relic's crown, over the name bar as legendary cards have. */
    private static void crown(final Graphics2D g) {
        final Path2D.Float crown = new Path2D.Float();
        crown.moveTo(18.5f, 84);
        crown.lineTo(18.5f, 18);
        crown.quadTo(62, 25, 92, 10);
        crown.quadTo(150, 25, 206, 18);
        crown.quadTo(232, 16, 244, 5);
        crown.quadTo(256, 16, 282, 18);
        crown.quadTo(338, 25, 396, 10);
        crown.quadTo(426, 25, 469.5f, 18);
        crown.lineTo(469.5f, 84);
        crown.quadTo(462, 62, 440, 56);
        crown.lineTo(48, 56);
        crown.quadTo(26, 62, 18.5f, 84);
        crown.closePath();
        g.setPaint(new GradientPaint(0, 8, GOLD_LIGHT, 0, 80, new Color(0x6b5130)));
        g.fill(crown);
        g.setColor(BORDER);
        g.setStroke(new BasicStroke(1.5f));
        g.draw(crown);
    }

    /** A bar with ends that bow outwards, as the name and type lines of a Magic card have. */
    private static Shape bar(final float x, final float y, final float w, final float h) {
        final float bow = 7;
        final Path2D.Float bar = new Path2D.Float();
        bar.moveTo(x + bow, y);
        bar.lineTo(x + w - bow, y);
        bar.curveTo(x + w + 1, y + h * 0.25f, x + w + 1, y + h * 0.75f, x + w - bow, y + h);
        bar.lineTo(x + bow, y + h);
        bar.curveTo(x - 1, y + h * 0.75f, x - 1, y + h * 0.25f, x + bow, y);
        bar.closePath();
        return bar;
    }

    private static void plate(final Graphics2D g, final Shape shape) {
        final Rectangle2D box = shape.getBounds2D();
        final float top = (float) box.getY();
        final float bottom = (float) box.getMaxY();
        g.setColor(alpha(Color.BLACK, 130));
        g.fill(AffineTransform.getTranslateInstance(0, 3).createTransformedShape(shape));
        g.setPaint(new GradientPaint(0, top, BAR_TOP, 0, bottom, BAR_BOTTOM));
        g.fill(shape);
        // light on the upper edge
        final Area edge = new Area(shape);
        edge.subtract(new Area(AffineTransform.getTranslateInstance(0, 2.5).createTransformedShape(shape)));
        g.setColor(alpha(GOLD_LIGHT, 90));
        g.fill(edge);
        g.setColor(BORDER);
        g.setStroke(new BasicStroke(3.4f));
        g.draw(shape);
        g.setPaint(new GradientPaint(0, top, GOLD_LIGHT, 0, bottom, GOLD));
        g.setStroke(new BasicStroke(1.7f));
        g.draw(shape);
    }

    /** The art without the piece of card frame that a few pictures have at the top or foot. */
    private static BufferedImage trimmed(final BufferedImage art, final RogueRelicArt.Entry entry) {
        if (art == null || entry == null || entry.trimTop() + entry.trimBottom() == 0) {
            return art;
        }
        final int top = art.getHeight() * entry.trimTop() / 100;
        return art.getSubimage(0, top, art.getWidth(), art.getHeight() - top - art.getHeight() * entry.trimBottom() / 100);
    }

    /** The art fills its box, cut evenly at the sides or the top and bottom. */
    private static void art(final Graphics2D g, final BufferedImage art) {
        g.setColor(BORDER);
        g.fill(ART);
        if (art != null) {
            final double fill = Math.max(ART.width / art.getWidth(), ART.height / art.getHeight());
            final double dw = art.getWidth() * fill;
            final double dh = art.getHeight() * fill;
            final Shape clip = g.getClip();
            g.clip(ART);
            final AffineTransform place = AffineTransform.getTranslateInstance(ART.x + (ART.width - dw) / 2, ART.y + (ART.height - dh) / 2);
            place.scale(fill, fill);
            g.drawImage(art, place, null);
            g.setClip(clip);
        }
        sunken(g, ART);
    }

    private static void textBox(final Graphics2D g) {
        g.setPaint(new GradientPaint(0, TEXT.y, TEXT_TOP, 0, TEXT.y + TEXT.height, TEXT_BOTTOM));
        g.fill(TEXT);
        // the mode's gem as a watermark
        final Composite solid = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.07f));
        gem(g, (float) TEXT.getCenterX(), (float) TEXT.getCenterY(), 80, GOLD_LIGHT);
        g.setComposite(solid);
        sunken(g, TEXT);
    }

    private static void sunken(final Graphics2D g, final Rectangle2D.Float box) {
        g.setColor(BORDER);
        g.setStroke(new BasicStroke(4f));
        g.draw(box);
        g.setPaint(new GradientPaint(0, box.y, GOLD.darker(), 0, box.y + box.height, GOLD_LIGHT));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(box);
    }

    /** The mode's own set symbol, a cut gem, in the color of the relic's rarity. */
    private static void gem(final Graphics2D g, final float x, final float y, final float r, final Color color) {
        final Path2D.Float gem = new Path2D.Float();
        gem.moveTo(x, y - r);
        gem.lineTo(x + r * 0.78f, y - r * 0.32f);
        gem.lineTo(x + r * 0.5f, y + r * 0.62f);
        gem.lineTo(x, y + r);
        gem.lineTo(x - r * 0.5f, y + r * 0.62f);
        gem.lineTo(x - r * 0.78f, y - r * 0.32f);
        gem.closePath();
        g.setPaint(new GradientPaint(x - r, y - r, color.brighter(), x + r, y + r, color.darker()));
        g.fill(gem);
        g.setColor(BORDER);
        g.setStroke(new BasicStroke(Math.max(1f, r * 0.08f)));
        g.draw(new Line2D.Float(x - r * 0.78f, y - r * 0.32f, x, y));
        g.draw(new Line2D.Float(x + r * 0.78f, y - r * 0.32f, x, y));
        g.draw(new Line2D.Float(x, y, x, y + r));
        g.setStroke(new BasicStroke(Math.max(1.2f, r * 0.1f)));
        g.draw(gem);
    }

    /** From bronze (common) through gold (rare) and ember (boss) to flame (legendary), and violet for the dark relics. */
    private static Color rarityColor(final String relicId, final RogueNeoRelics.Entry neo) {
        if (relicId.startsWith("std_dark_")) {
            return new Color(0x8a63c9);
        }
        if (neo == null) {
            return CREDIT;
        }
        switch (neo.rarity()) {
        case RARE:
            return new Color(0xe3bd62);
        case BOSS:
            return new Color(0xb8432a);
        case LEGENDARY:
            return new Color(0xf08a24);
        default:
            return CREDIT;
        }
    }

    private static Color alpha(final Color color, final int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    private static synchronized void loadFonts() {
        if (title == null) {
            text = font("SourceSans3-Regular.ttf", new Font(Font.SANS_SERIF, Font.PLAIN, 1));
            bold = font("SourceSans3-Bold.ttf", new Font(Font.SANS_SERIF, Font.BOLD, 1));
            title = font("RogueTitle-Bold.ttf", new Font(Font.SERIF, Font.BOLD, 1));
        }
    }

    private static Font font(final String file, final Font otherwise) {
        try {
            return Font.createFont(Font.TRUETYPE_FONT, new File(ForgeConstants.RES_DIR, "rogue/ui/fonts/" + file));
        } catch (final IOException | FontFormatException ex) {
            return otherwise;
        }
    }

    private static void drawCentredY(final Graphics2D g, final String line, final float x, final float centreY) {
        // centred on the capitals, so that names with and without descenders sit alike
        final float capital = (float) g.getFont().createGlyphVector(g.getFontRenderContext(), "H").getVisualBounds().getHeight();
        g.drawString(line, x, centreY + capital / 2);
    }

    /** The font made smaller until the text fits the width. */
    private static Font fit(final Graphics2D g, final String line, final Font font, final int width) {
        Font f = font;
        while (f.getSize2D() > 9 && g.getFontMetrics(f).stringWidth(line) > width) {
            f = f.deriveFont(f.getSize2D() - 0.5f);
        }
        return f;
    }

    /** The rules text, wrapped and centred in its box's height, its font made smaller until all of it fits. */
    private static void drawRules(final Graphics2D g, final String rules) {
        final int size = rulesSize(g, rules);
        final Font font = text.deriveFont((float) size);
        g.setFont(font);
        g.setColor(INK);
        final List<String> lines = wrap(rules, g.getFontMetrics(font), RULES_WIDTH);
        float baseline = (float) TEXT.getCenterY() - height(lines, size) / 2 + size * 0.92f;
        for (final String line : lines) {
            if (line.isEmpty()) {
                baseline += size * PARAGRAPH_GAP;
                continue;
            }
            ManaText.draw(g, line, TEXT.x + 17, baseline);
            baseline += size * LINE_HEIGHT;
        }
    }

    /** The largest size, from 23 down to 10, at which the rules text fits its box. */
    static int rulesSize(final Graphics2D g, final String rules) {
        loadFonts();
        int size = 23;
        while (size > 10 && height(wrap(rules, g.getFontMetrics(text.deriveFont((float) size)), RULES_WIDTH), size) > TEXT.height - 20) {
            size--;
        }
        return size;
    }

    private static float height(final List<String> lines, final int size) {
        float total = 0;
        for (final String line : lines) {
            total += size * (line.isEmpty() ? PARAGRAPH_GAP : LINE_HEIGHT);
        }
        return total;
    }

    /** Words broken into lines that fit the width. A new paragraph starts after an empty line. */
    static List<String> wrap(final String rules, final FontMetrics fm, final float width) {
        final List<String> lines = new ArrayList<>();
        final String[] paragraphs = rules.replace("\\n", "\n").split("\n");
        for (int p = 0; p < paragraphs.length; p++) {
            if (p > 0) {
                lines.add("");
            }
            String line = "";
            for (final String word : paragraphs[p].trim().split("\\s+")) {
                final String tried = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && ManaText.width(tried, fm) > width) {
                    lines.add(line);
                    line = word;
                } else {
                    line = tried;
                }
            }
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        return lines;
    }
}
