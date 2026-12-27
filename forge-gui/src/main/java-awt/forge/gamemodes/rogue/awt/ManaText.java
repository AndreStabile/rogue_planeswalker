package forge.gamemodes.rogue.awt;

import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.skin.FSkinProp;

import javax.imageio.ImageIO;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Draws text in which mana, tap and other symbols stand between braces, as "add {B}{B}", with Forge's pictures of
 * those symbols in their place, and draws a symbol alone.
 */
public final class ManaText {
    private static final Pattern SYMBOL = Pattern.compile("\\{[^{}]+\\}");
    private static final Map<String, BufferedImage> SHEETS = new HashMap<>();
    private static final Map<String, BufferedImage> SCALED = new HashMap<>();

    private ManaText() {
    }

    /** Draws the text from x on, its symbols a little smaller than its font. */
    public static void draw(final Graphics2D g, final String text, final float x, final float baseline) {
        final FontMetrics fm = g.getFontMetrics();
        final float size = symbolSize(fm);
        float at = x;
        for (final String part : parts(text)) {
            if (isSymbol(part)) {
                drawSymbol(g, name(part), at + 0.5f, baseline - size * 0.86f, size);
                at += size + 1;
            } else {
                g.drawString(part, at, baseline);
                at += textWidth(part, fm);
            }
        }
    }

    /** The width of the text as {@link #draw} draws it. */
    public static float width(final String text, final FontMetrics fm) {
        float width = 0;
        for (final String part : parts(text)) {
            width += isSymbol(part) ? symbolSize(fm) + 1 : textWidth(part, fm);
        }
        return width;
    }

    /** Draws one symbol, named without braces ("B", "2", "W/U"), size wide and high. False when there is no picture of it. */
    public static boolean drawSymbol(final Graphics2D g, final String symbol, final float x, final float y, final float size) {
        final double zoom = g.getTransform().getScaleX();
        final BufferedImage picture = picture(symbol, (int) Math.max(1, Math.round(size * zoom)));
        if (picture == null) {
            return false;
        }
        final AffineTransform place = AffineTransform.getTranslateInstance(x, y);
        place.scale(size / picture.getWidth(), size / picture.getHeight());
        g.drawImage(picture, place, null);
        return true;
    }

    /** The symbol's picture, pixels wide and high, or null when Forge has none. */
    public static synchronized BufferedImage picture(final String symbol, final int pixels) {
        final String key = symbol.replace("/", "");
        final FSkinProp prop = FSkinProp.MANA_IMG.get(key);
        if (prop == null) {
            return null;
        }
        return SCALED.computeIfAbsent(key + "@" + pixels, k -> {
            final BufferedImage sheet = sheet(prop.getType().getFilename());
            final int[] at = prop.getCoords();
            return sheet == null ? null : shrink(sheet.getSubimage(at[0], at[1], at[2], at[3]), pixels);
        });
    }

    /** The text cut around its symbols: "add {B}{B}." gives "add ", "{B}", "{B}", ".". */
    static List<String> parts(final String text) {
        final List<String> parts = new ArrayList<>();
        final Matcher symbols = SYMBOL.matcher(text);
        int from = 0;
        while (symbols.find()) {
            if (symbols.start() > from) {
                parts.add(text.substring(from, symbols.start()));
            }
            parts.add(symbols.group());
            from = symbols.end();
        }
        if (from < text.length()) {
            parts.add(text.substring(from));
        }
        return parts;
    }

    private static boolean isSymbol(final String part) {
        return part.startsWith("{") && part.endsWith("}") && FSkinProp.MANA_IMG.containsKey(name(part).replace("/", ""));
    }

    private static String name(final String part) {
        return part.substring(1, part.length() - 1);
    }

    private static float textWidth(final String part, final FontMetrics fm) {
        return (float) fm.getFont().getStringBounds(part, fm.getFontRenderContext()).getWidth();
    }

    private static float symbolSize(final FontMetrics fm) {
        return fm.getFont().getSize2D() * 0.88f;
    }

    /** Halved until the last step is small, since one large step would leave jagged edges. */
    private static BufferedImage shrink(final BufferedImage picture, final int pixels) {
        BufferedImage now = picture;
        while (now.getWidth() > pixels * 2) {
            now = resize(now, now.getWidth() / 2);
        }
        return resize(now, pixels);
    }

    private static BufferedImage resize(final BufferedImage picture, final int pixels) {
        final BufferedImage out = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(picture, 0, 0, pixels, pixels, null);
        g.dispose();
        return out;
    }

    private static BufferedImage sheet(final String file) {
        return SHEETS.computeIfAbsent(file, f -> {
            try {
                return ImageIO.read(new File(ForgeConstants.DEFAULT_SKINS_DIR, f));
            } catch (final IOException ex) {
                return null;
            }
        });
    }
}
