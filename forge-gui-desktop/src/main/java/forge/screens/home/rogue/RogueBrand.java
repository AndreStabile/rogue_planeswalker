package forge.screens.home.rogue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import forge.localinstance.properties.ForgeConstants;

/**
 * The standalone Rogue Planeswalker look: the version of the game that opens straight into the
 * mode, started with {@code -Drogue.planeswalker=true} (the Windows package's launcher does it).
 * Holds the switch, the brand's colours and its images (res/rogue/ui/brand, drawn by
 * tools/marca-rogue/gerar-marca.py). Without the switch, Forge looks and opens as before.
 */
public final class RogueBrand {
    /** The system property that turns the standalone version on. */
    public static final String PROPERTY = "rogue.planeswalker";
    /** The window's and home tab's title. */
    public static final String TITLE = "Rogue Planeswalker";

    public static final String EMBLEM = "emblem.png";
    public static final String WORDMARK = "wordmark.png";
    public static final String SPLASH = "splash.png";

    /** Charcoal, the brand's base colour (dark high fantasy: charcoal, black, dark brown). */
    public static final Color NIGHT = new Color(17, 15, 14);
    /** Dark brown, the top of the sidebar's gradient. */
    public static final Color NIGHT_LIGHT = new Color(40, 30, 23);
    /** Glowing orange: the main button and the sidebar's ember edge. */
    public static final Color AMBER = RogueMatchLook.BUTTON_PRIMARY;
    /** Fire orange at full glow, for the ember edge's core. */
    public static final Color EMBER = new Color(255, 132, 36);
    /** Aged gold, for group titles. */
    public static final Color GOLD = new Color(214, 172, 98);
    /** Bronze, for thin rules and frames. */
    public static final Color BRONZE = new Color(138, 92, 50);
    /** Electric cobalt, the selection mark (the arcane focal colour). */
    public static final Color ARCANE = new Color(96, 112, 255);
    /** Parchment white, for menu text. */
    public static final Color TEXT = new Color(232, 224, 210);
    /** Veil over the home background, so text stays readable. */
    public static final Color VEIL = new Color(6, 5, 5, 90);

    public static final String BACKGROUND = "bg_home.jpg";

    private static final Map<String, BufferedImage> IMAGES = new HashMap<>();
    private static Boolean forced;
    private static BufferedImage scaledBackground;
    private static Image scaledSource;

    private RogueBrand() {
    }

    /** True when the game was started as the standalone Rogue Planeswalker. */
    public static boolean isDirect() {
        return forced != null ? forced : Boolean.getBoolean(PROPERTY);
    }

    /** For tests and screenshots: forces the switch on or off; null goes back to the property. */
    public static void setDirectForTesting(final Boolean direct) {
        forced = direct;
    }

    /** One of the brand's images, or null when the file is missing or unreadable. */
    public static synchronized BufferedImage image(final String name) {
        if (!IMAGES.containsKey(name)) {
            BufferedImage img = null;
            try {
                final File file = new File(ForgeConstants.RES_DIR + "rogue" + File.separator + "ui"
                        + File.separator + "brand" + File.separator + name);
                img = file.isFile() ? ImageIO.read(file) : null;
            } catch (final Exception e) {
                img = null;
            }
            IMAGES.put(name, img);
        }
        return IMAGES.get(name);
    }

    /**
     * Paints the brand's home background: dark stone and smoke with embers, scaled to cover the
     * area and kept scaled until the size changes, under a light veil. Falls back to plain charcoal.
     */
    public static void paintBackground(final Graphics2D g, final int w, final int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        final Image source = image(BACKGROUND);
        if (source == null) {
            g.setColor(NIGHT);
            g.fillRect(0, 0, w, h);
            return;
        }
        final BufferedImage scaled = coverScaled(source, w, h);
        g.drawImage(scaled, 0, 0, null);
        g.setColor(VEIL);
        g.fillRect(0, 0, w, h);
    }

    private static synchronized BufferedImage coverScaled(final Image source, final int w, final int h) {
        if (scaledBackground != null && scaledSource == source
                && scaledBackground.getWidth() == w && scaledBackground.getHeight() == h) {
            return scaledBackground;
        }
        final int iw = source.getWidth(null);
        final int ih = source.getHeight(null);
        final double scale = Math.max((double) w / iw, (double) h / ih);
        final int sw = (int) Math.ceil(iw * scale);
        final int sh = (int) Math.ceil(ih * scale);
        BufferedImage out;
        if (GraphicsEnvironment.isHeadless()) {
            out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        } else {
            final GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getDefaultScreenDevice().getDefaultConfiguration();
            out = gc.createCompatibleImage(w, h, Transparency.OPAQUE);
        }
        final Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, (w - sw) / 2, (h - sh) / 2, sw, sh, null);
        g.dispose();
        scaledBackground = out;
        scaledSource = source;
        return out;
    }
}
