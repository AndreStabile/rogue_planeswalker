package forge.screens.home.rogue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;

import forge.gamemodes.rogue.RogueStandard;
import forge.item.PaperCard;
import forge.model.FModel;

/**
 * The standalone Rogue Planeswalker's home screen (20/12/2026), after André's art direction:
 * a tab bar on top, a large illustrated banner, three illustrated shortcut banners, a strip of
 * progress medallions and a glowing "Play" button. Everything is painted here, in the brand's
 * dark-fantasy palette (charcoal, aged gold and bronze, glowing orange, arcane blue-violet).
 */
public final class RogueHubPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    /** A clickable part of the screen. */
    public enum Target { HOME, NEW_RUN, CODEX, AETHER, HISTORY, SETTINGS, HERO, PLAY }

    /** What the screen shows; built by the controller from the run and the saved progress. */
    public static final class State {
        /** The run in progress, in one line ("Ajani: Act 2 · Battle 4 of 9, Vigor 14/20"), or null. */
        public String runLine;
        /** The planeswalker of the run in progress, or null. */
        public String runCard;
        /** The planeswalkers offered for a new run: card name, shown name and one-line summary. */
        public final List<String[]> roster = new ArrayList<>();
        public boolean tabsUnlocked;
        public int runsPlayed;
        public int runsWon;
        public int matchesWon;
        public int walkersWon;
        public int echoes;
        public int sparks;
    }

    /** What a click does; the controller fills it in. */
    public interface Actions {
        void open(Target target, String cardName);
    }

    private static final int TOP_BAR = 58;
    private static final int BOTTOM_BAR = 118;
    private static final Color GLASS = new Color(10, 9, 9, 205);
    private static final Color GOLD_LIGHT = new Color(246, 214, 150);
    private static final Color CRIMSON = new Color(120, 24, 22);
    private static final Color VIOLET = new Color(46, 34, 110);
    private static final Color SEPIA = new Color(92, 64, 36);

    private State state = new State();
    private Actions actions = (t, c) -> { };
    private Target hovered;
    private final Map<Target, Shape> hits = new HashMap<>();
    private final Map<String, BufferedImage> arts = new HashMap<>();
    /** This opening's Art Card on the "New run" banner, and its credit. */
    private BufferedImage artImage;
    private BufferedImage artInner;
    private final Map<String, BufferedImage> characterArts = new HashMap<>();
    private BufferedImage coverImage;
    private BufferedImage coverSource;
    private BufferedImage blurImage;
    private BufferedImage blurSource;
    private String artCredit;

    public RogueHubPanel() {
        setOpaque(false);
        final MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(final MouseEvent e) {
                final Target t = targetAt(e.getX(), e.getY());
                if (t != hovered) {
                    hovered = t;
                    setCursor(t == null ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                    repaint();
                }
            }

            @Override
            public void mouseExited(final MouseEvent e) {
                hovered = null;
                repaint();
            }

            @Override
            public void mouseClicked(final MouseEvent e) {
                click(targetAt(e.getX(), e.getY()));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        javax.swing.ToolTipManager.sharedInstance().registerComponent(this);
    }

    public void setState(final State state0) {
        state = state0 == null ? new State() : state0;
        repaint();
    }

    public State getState() {
        return state;
    }

    public void setActions(final Actions actions0) {
        actions = actions0;
    }

    /** The run's planeswalker, or null when the banner is the "New run" call. */
    public String heroCard() {
        return state.runCard;
    }

    /** Where a target was last painted, or null when it is not on screen. */
    public Rectangle boundsOf(final Target target) {
        final Shape s = hits.get(target);
        return s == null ? null : s.getBounds();
    }

    public Target targetAt(final int x, final int y) {
        for (final Map.Entry<Target, Shape> e : hits.entrySet()) {
            if (e.getValue().contains(x, y)) {
                return e.getKey();
            }
        }
        return null;
    }

    /** Does what a click on the target does. */
    public void click(final Target target) {
        if (target == null) {
            return;
        }
        if (!state.tabsUnlocked && (target == Target.CODEX || target == Target.AETHER || target == Target.HISTORY)) {
            return; // locked until the first run ends
        }
        actions.open(target, heroCard());
    }

    // ------------------------------------------------------------------ painting

    @Override
    protected void paintComponent(final Graphics g0) {
        super.paintComponent(g0);
        final Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        hits.clear();
        tooltips.clear();
        final int w = getWidth();
        final int h = getHeight();
        RogueBrand.paintBackground(g, w, h);

        final int pad = Math.max(18, w / 60);
        final int top = TOP_BAR + pad;
        final int bottom = h - BOTTOM_BAR - pad / 2;
        final int sideW = Math.max(240, (int) (w * 0.29));
        final int heroW = w - pad * 3 - sideW;
        paintHero(g, new Rectangle(pad, top, heroW, bottom - top));
        paintShortcuts(g, new Rectangle(pad * 2 + heroW, top, sideW, bottom - top));
        paintBottomBar(g, new Rectangle(0, h - BOTTOM_BAR, w, BOTTOM_BAR), pad);
        paintTopBar(g, w);
        g.dispose();
    }

    private void paintTopBar(final Graphics2D g, final int w) {
        g.setPaint(new GradientPaint(0, 0, new Color(8, 7, 7, 245), 0, TOP_BAR, new Color(24, 19, 16, 235)));
        g.fillRect(0, 0, w, TOP_BAR);
        g.setColor(RogueBrand.BRONZE);
        g.fillRect(0, TOP_BAR - 2, w, 2);

        final BufferedImage emblem = RogueBrand.image(RogueBrand.EMBLEM);
        int x = 16;
        if (emblem != null) {
            g.drawImage(emblem, x, 7, 44, 44, null);
            x += 58;
        }
        final Object[][] tabs = {
            {Target.HOME, "lblRogueHubHome"}, {Target.NEW_RUN, "lblRogueHubNewRun"},
            {Target.CODEX, "lblRogueCodex"}, {Target.AETHER, "lblRogueAether"}, {Target.HISTORY, "lblRogueHubHistory"},
        };
        final Font font = serif(17);
        g.setFont(font);
        final FontMetrics fm = g.getFontMetrics();
        for (final Object[] tab : tabs) {
            final Target t = (Target) tab[0];
            final String text = RogueStandard.message((String) tab[1]);
            final int tw = fm.stringWidth(text) + 28;
            final boolean active = t == Target.HOME;
            final boolean locked = !state.tabsUnlocked && (t == Target.CODEX || t == Target.AETHER || t == Target.HISTORY);
            if (active) {
                // the open tab: a warm glow rising from an orange underline
                g.setPaint(new GradientPaint(0, TOP_BAR - 30, new Color(255, 132, 36, 0), 0, TOP_BAR,
                        new Color(255, 132, 36, 90)));
                g.fillRect(x, TOP_BAR - 30, tw, 28);
                g.setColor(RogueBrand.EMBER);
                g.fillRect(x + 4, TOP_BAR - 5, tw - 8, 3);
            } else if (t == hovered && !locked) {
                g.setColor(new Color(255, 255, 255, 22));
                g.fillRect(x, 6, tw, TOP_BAR - 10);
            }
            g.setColor(locked ? new Color(130, 120, 110) : active ? GOLD_LIGHT : RogueBrand.TEXT);
            g.drawString(text, x + 14, (TOP_BAR + fm.getAscent()) / 2 - 3);
            hits.put(t, new Rectangle(x, 0, tw, TOP_BAR));
            x += tw + 4;
        }

        // right side: the two meta currencies and the settings gear
        int rx = w - 18;
        final int gear = 30;
        rx -= gear;
        paintGear(g, rx, (TOP_BAR - gear) / 2, gear, hovered == Target.SETTINGS);
        hits.put(Target.SETTINGS, new Rectangle(rx - 6, 0, gear + 12, TOP_BAR));
        rx -= 24;
        g.setFont(sans(15, true));
        rx = paintCurrency(g, rx, state.sparks, RogueStandard.message("lblRogueHubSparks"), RogueBrand.ARCANE, true);
        rx -= 18;
        paintCurrency(g, rx, state.echoes, RogueStandard.message("lblRogueHubEchoes"), RogueBrand.GOLD, false);
    }

    /** Paints "icon value" ending at x, returns where it starts. */
    private int paintCurrency(final Graphics2D g, final int right, final int value, final String tooltip,
            final Color color, final boolean gem) {
        final FontMetrics fm = g.getFontMetrics();
        final String text = String.format("%,d", value).replace(',', '.');
        final int tw = fm.stringWidth(text);
        final int x = right - tw;
        g.setColor(RogueBrand.TEXT);
        g.drawString(text, x, (TOP_BAR + fm.getAscent()) / 2 - 2);
        final int s = 20;
        final int ix = x - s - 7;
        final int iy = (TOP_BAR - s) / 2;
        if (gem) {
            final Polygon p = new Polygon(new int[] {ix + s / 2, ix + s, ix + s / 2, ix},
                    new int[] {iy, iy + s / 2, iy + s, iy + s / 2}, 4);
            g.setPaint(new GradientPaint(ix, iy, new Color(200, 200, 255), ix + s, iy + s, color));
            g.fill(p);
            g.setColor(new Color(255, 255, 255, 160));
            g.draw(p);
        } else {
            g.setPaint(new RadialGradientPaint(ix + s * 0.35f, iy + s * 0.35f, s,
                    new float[] {0f, 1f}, new Color[] {GOLD_LIGHT, RogueBrand.BRONZE}));
            g.fill(new Ellipse2D.Float(ix, iy, s, s));
            g.setColor(new Color(60, 38, 14));
            g.draw(new Ellipse2D.Float(ix + 4, iy + 4, s - 8, s - 8));
        }
        tooltips.put(new Rectangle(ix, 0, right - ix, TOP_BAR), tooltip);
        return ix;
    }

    private final Map<Rectangle, String> tooltips = new HashMap<>();

    @Override
    public String getToolTipText(final MouseEvent e) {
        for (final Map.Entry<Rectangle, String> t : tooltips.entrySet()) {
            if (t.getKey().contains(e.getPoint())) {
                return t.getValue();
            }
        }
        return null;
    }

    private static void paintGear(final Graphics2D g, final int x, final int y, final int s, final boolean hover) {
        final double cx = x + s / 2.0;
        final double cy = y + s / 2.0;
        final Polygon p = new Polygon();
        for (int i = 0; i < 16; i++) {
            final double a = Math.PI * 2 * i / 16;
            final double r = (i % 2 == 0) ? s * 0.5 : s * 0.38;
            p.addPoint((int) Math.round(cx + r * Math.cos(a)), (int) Math.round(cy + r * Math.sin(a)));
        }
        g.setColor(hover ? GOLD_LIGHT : RogueBrand.GOLD);
        g.fill(p);
        g.setColor(new Color(20, 16, 14));
        g.fill(new Ellipse2D.Double(cx - s * 0.16, cy - s * 0.16, s * 0.32, s * 0.32));
    }

    private void paintHero(final Graphics2D g, final Rectangle r) {
        final String card = heroCard();
        final boolean running = state.runCard != null;
        final Shape frame = new RoundRectangle2D.Float(r.x, r.y, r.width, r.height, 14, 14);
        hits.put(Target.HERO, frame);

        final Graphics2D c = (Graphics2D) g.create();
        c.clip(frame);
        final BufferedImage characterArt = card == null ? null : characterArt(card);
        final BufferedImage art = card == null || characterArt != null ? null : art(card);
        if (characterArt != null) {
            paintCharacterCard(c, characterArt, r);
        } else if (art != null) {
            drawCover(c, art, r);
        } else if (!running && artCard() != null) {
            // this opening's Art Card, its lying art stood up: the whole banner, without the card's border
            drawCover(c, artInner, r);
        } else {
            c.setPaint(new GradientPaint(r.x, r.y, new Color(44, 36, 30), r.x + r.width, r.y + r.height, RogueBrand.NIGHT));
            c.fill(r);
            paintEmblemGlow(c, r);
        }
        // chiaroscuro: dark at the edges and the bottom, so the caption reads
        c.setPaint(new GradientPaint(r.x, r.y + r.height * 0.45f, new Color(0, 0, 0, 0), r.x, r.y + r.height,
                new Color(0, 0, 0, 200)));
        c.fill(r);
        if (hovered == Target.HERO) {
            c.setColor(new Color(255, 255, 255, 18));
            c.fill(r);
        }

        // caption on dark glass
        final int capH = Math.min(130, r.height / 3);
        final Rectangle cap = new Rectangle(r.x, r.y + r.height - capH, r.width, capH);
        c.setColor(GLASS);
        c.fill(cap);
        c.setColor(RogueBrand.BRONZE);
        c.fillRect(cap.x, cap.y, cap.width, 1);
        final String title;
        final String line;
        if (running) {
            title = RogueStandard.message("lblRogueHubContinueTitle");
            line = state.runLine == null ? "" : state.runLine;
        } else {
            // the opening call: a new run, for any of the planeswalkers shown above
            title = RogueStandard.message("lblRogueHubNewRun");
            line = RogueStandard.message("lblRogueHubNewRunText");
        }
        final int textW = cap.width - 70;
        c.setFont(serif(30));
        c.setColor(GOLD_LIGHT);
        c.drawString(title, cap.x + 26, cap.y + 44);
        c.setFont(sans(16, false));
        c.setColor(RogueBrand.TEXT);
        drawWrapped(c, line, cap.x + 26, cap.y + 72, textW, 2);
        if (!running && artCard() != null && artCredit != null) {
            c.setFont(sans(12, false));
            c.setColor(new Color(232, 224, 210, 150));
            drawWrapped(c, artCredit, cap.x + 26, cap.y + capH - 12, textW, 1);
        }
        c.dispose();

        g.setStroke(new BasicStroke(2f));
        g.setColor(hovered == Target.HERO ? RogueBrand.ARCANE : RogueBrand.BRONZE);
        g.draw(frame);
        g.setStroke(new BasicStroke(1f));

    }

    /** The Art Card without its black border and round corners. */
    static BufferedImage artCardInner(final BufferedImage img) {
        final int bx = Math.max(1, img.getWidth() * 4 / 100);
        final int by = Math.max(1, img.getHeight() * 4 / 100);
        return img.getSubimage(bx, by, img.getWidth() - bx * 2, img.getHeight() - by * 2);
    }

    /** Shows an Art Card on the banner (null removes it). */
    public void setArtCard(final BufferedImage image, final String name, final String artist) {
        artImage = image;
        artInner = image == null ? null : artCardInner(image);
        artCredit = image == null ? null : RogueStandard.message("lblRogueHubArtCredit", name, artist);
        repaint();
    }

    public boolean hasArtCard() {
        return artImage != null;
    }

    private BufferedImage artCard() {
        return artImage;
    }

    private void paintShortcuts(final Graphics2D g, final Rectangle r) {
        // a fire-orange beam between the banner and the shortcuts
        g.setPaint(new GradientPaint(r.x - 16, 0, new Color(255, 132, 36, 0), r.x - 9, 0, new Color(255, 132, 36, 120)));
        g.fillRect(r.x - 16, r.y, 7, r.height);
        g.setColor(RogueBrand.EMBER);
        g.fillRect(r.x - 10, r.y, 2, r.height);

        final int gap = 14;
        final int each = (r.height - gap * 2) / 3;
        final Object[][] items = {
            {Target.CODEX, "lblRogueCodex", "lblRogueHubCodexText", CRIMSON},
            {Target.AETHER, "lblRogueAether", "lblRogueHubAetherText", VIOLET},
            {Target.HISTORY, "lblRogueHubHistory", "lblRogueHubHistoryText", SEPIA},
        };
        for (int i = 0; i < items.length; i++) {
            final Rectangle b = new Rectangle(r.x, r.y + i * (each + gap), r.width, each);
            paintBanner(g, b, (Target) items[i][0], RogueStandard.message((String) items[i][1]),
                    RogueStandard.message(state.tabsUnlocked ? (String) items[i][2] : "lblRogueHubLocked"),
                    (Color) items[i][3], i);
        }
    }

    /** One illustrated shortcut: painted art in the item's colour, a sigil, and the title on dark glass. */
    private void paintBanner(final Graphics2D g, final Rectangle b, final Target t, final String title,
            final String text, final Color tone, final int sigil) {
        final boolean locked = !state.tabsUnlocked;
        final Shape frame = new RoundRectangle2D.Float(b.x, b.y, b.width, b.height, 12, 12);
        hits.put(t, frame);
        final Graphics2D c = (Graphics2D) g.create();
        c.clip(frame);
        c.setPaint(new RadialGradientPaint(b.x + b.width * 0.62f, b.y + b.height * 0.35f, b.width * 0.75f,
                new float[] {0f, 1f}, new Color[] {tone.brighter(), new Color(12, 10, 10)}));
        c.fill(b);
        paintSigil(c, sigil, b.x + b.width * 0.62, b.y + b.height * 0.38, Math.min(b.height * 0.42, b.width * 0.3));
        if (locked) {
            c.setColor(new Color(0, 0, 0, 120));
            c.fill(b);
        } else if (hovered == t) {
            c.setColor(new Color(255, 255, 255, 22));
            c.fill(b);
        }
        final int capH = Math.min(62, b.height / 2);
        c.setColor(GLASS);
        c.fillRect(b.x, b.y + b.height - capH, b.width, capH);
        c.setFont(serif(19));
        c.setColor(locked ? new Color(170, 160, 150) : GOLD_LIGHT);
        c.drawString(title, b.x + 16, b.y + b.height - capH + 25);
        c.setFont(sans(13, false));
        c.setColor(locked ? new Color(150, 140, 130) : RogueBrand.TEXT);
        c.drawString(fit(c, text, b.width - 30), b.x + 16, b.y + b.height - capH + 46);
        c.dispose();
        g.setStroke(new BasicStroke(hovered == t && !locked ? 2.5f : 1.5f));
        g.setColor(hovered == t && !locked ? RogueBrand.ARCANE : RogueBrand.BRONZE);
        g.draw(frame);
        g.setStroke(new BasicStroke(1f));
    }

    /** Simple drawn sigils: a book (Codex), a spark (Aether), an hourglass (History). */
    private static void paintSigil(final Graphics2D g, final int which, final double cx, final double cy, final double s) {
        final Graphics2D c = (Graphics2D) g.create();
        c.setPaint(new RadialGradientPaint((float) cx, (float) cy, (float) s, new float[] {0f, 1f},
                new Color[] {new Color(255, 200, 140, 90), new Color(255, 200, 140, 0)}));
        c.fill(new Ellipse2D.Double(cx - s, cy - s, s * 2, s * 2));
        c.setColor(new Color(255, 236, 205, 215));
        c.setStroke(new BasicStroke((float) Math.max(2, s / 14)));
        if (which == 0) {
            final double w = s * 0.62;
            final double h = s * 0.75;
            c.draw(new java.awt.geom.Line2D.Double(cx, cy - h / 2, cx, cy + h / 2));
            c.draw(new java.awt.geom.QuadCurve2D.Double(cx, cy - h / 2, cx - w / 2, cy - h / 2 - s * 0.1, cx - w, cy - h / 2));
            c.draw(new java.awt.geom.Line2D.Double(cx - w, cy - h / 2, cx - w, cy + h / 2));
            c.draw(new java.awt.geom.QuadCurve2D.Double(cx, cy + h / 2, cx - w / 2, cy + h / 2 - s * 0.1, cx - w, cy + h / 2));
            c.draw(new java.awt.geom.QuadCurve2D.Double(cx, cy - h / 2, cx + w / 2, cy - h / 2 - s * 0.1, cx + w, cy - h / 2));
            c.draw(new java.awt.geom.Line2D.Double(cx + w, cy - h / 2, cx + w, cy + h / 2));
            c.draw(new java.awt.geom.QuadCurve2D.Double(cx, cy + h / 2, cx + w / 2, cy + h / 2 - s * 0.1, cx + w, cy + h / 2));
        } else if (which == 1) {
            final Polygon p = new Polygon();
            for (int i = 0; i < 8; i++) {
                final double a = -Math.PI / 2 + Math.PI * i / 4;
                final double rr = i % 2 == 0 ? s * 0.7 : s * 0.16;
                p.addPoint((int) Math.round(cx + rr * Math.cos(a)), (int) Math.round(cy + rr * Math.sin(a)));
            }
            c.setColor(new Color(205, 200, 255, 235));
            c.fill(p);
        } else {
            final double w = s * 0.45;
            final double h = s * 0.7;
            final Polygon p = new Polygon(
                    new int[] {(int) (cx - w), (int) (cx + w), (int) cx, (int) (cx + w), (int) (cx - w), (int) cx},
                    new int[] {(int) (cy - h), (int) (cy - h), (int) cy, (int) (cy + h), (int) (cy + h), (int) cy}, 6);
            c.draw(p);
            c.draw(new java.awt.geom.Line2D.Double(cx - w * 1.2, cy - h, cx + w * 1.2, cy - h));
            c.draw(new java.awt.geom.Line2D.Double(cx - w * 1.2, cy + h, cx + w * 1.2, cy + h));
        }
        c.dispose();
    }

    private void paintBottomBar(final Graphics2D g, final Rectangle r, final int pad) {
        g.setColor(GLASS);
        g.fill(r);
        g.setColor(RogueBrand.BRONZE);
        g.fillRect(r.x, r.y, r.width, 1);

        final Object[][] medals = {
            {state.runsPlayed, "lblRogueHubRunsPlayed"},
            {state.runsWon, "lblRogueHubRunsWon"},
            {state.matchesWon, "lblRogueHubMatchesWon"},
            {state.walkersWon + "/" + Math.max(5, state.roster.size()), "lblRogueHubWalkersWon"},
        };
        final int playW = 230;
        final int area = r.width - pad * 2 - playW - pad;
        final int step = area / medals.length;
        final int d = 66;
        final int cy = r.y + r.height / 2 - 4;
        // a progress track under the medallions, as on the reference's quest strip
        g.setColor(new Color(255, 255, 255, 40));
        g.fillRect(r.x + pad, r.y + r.height - 16, area, 2);
        for (int i = 0; i <= 12; i++) {
            g.fillRect(r.x + pad + area * i / 12, r.y + r.height - 20, 1, 6);
        }
        for (int i = 0; i < medals.length; i++) {
            final int x = r.x + pad + i * step;
            paintMedal(g, x, cy - d / 2, d, String.valueOf(medals[i][0]));
            g.setFont(sans(14, false));
            g.setColor(RogueBrand.TEXT);
            drawWrapped(g, RogueStandard.message((String) medals[i][1]), x + d + 12, cy - 4, step - d - 24, 2);
        }

        // the glowing orange Play button
        final boolean running = state.runCard != null;
        final Rectangle btn = new Rectangle(r.x + r.width - pad - playW, cy - 27, playW, 54);
        final RoundRectangle2D shape = new RoundRectangle2D.Float(btn.x, btn.y, btn.width, btn.height, 54, 54);
        final boolean hover = hovered == Target.PLAY;
        final Graphics2D c = (Graphics2D) g.create();
        c.setPaint(new RadialGradientPaint(btn.x + btn.width / 2f, btn.y + btn.height / 2f, btn.width * 0.75f,
                new float[] {0f, 1f}, new Color[] {new Color(255, 132, 36, hover ? 150 : 100), new Color(255, 132, 36, 0)}));
        c.fill(new Rectangle(btn.x - 60, btn.y - 40, btn.width + 120, btn.height + 80));
        c.setPaint(new GradientPaint(0, btn.y, hover ? new Color(255, 190, 90) : new Color(255, 168, 64), 0,
                btn.y + btn.height, new Color(214, 72, 14)));
        c.fill(shape);
        c.setColor(new Color(255, 236, 200, 200));
        c.setStroke(new BasicStroke(1.5f));
        c.draw(shape);
        c.setFont(serif(26));
        final String label = RogueStandard.message(running ? "lblRogueHubContinue" : "lblRogueHubNewRun");
        final FontMetrics fm = c.getFontMetrics();
        c.setColor(new Color(60, 20, 4, 160));
        c.drawString(label, btn.x + (btn.width - fm.stringWidth(label)) / 2 + 1, btn.y + 37);
        c.setColor(Color.WHITE);
        c.drawString(label, btn.x + (btn.width - fm.stringWidth(label)) / 2, btn.y + 36);
        c.dispose();
        hits.put(Target.PLAY, shape);
    }

    private static void paintMedal(final Graphics2D g, final int x, final int y, final int d, final String value) {
        g.setPaint(new RadialGradientPaint(x + d * 0.35f, y + d * 0.3f, d, new float[] {0f, 1f},
                new Color[] {new Color(246, 214, 150), new Color(110, 66, 28)}));
        g.fill(new Ellipse2D.Float(x, y, d, d));
        g.setColor(new Color(30, 22, 16));
        g.fill(new Ellipse2D.Float(x + 6, y + 6, d - 12, d - 12));
        g.setColor(new Color(214, 172, 98, 200));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Float(x + 9, y + 9, d - 18, d - 18));
        g.setStroke(new BasicStroke(1f));
        g.setFont(serif(value.length() > 3 ? 17 : 22));
        final FontMetrics fm = g.getFontMetrics();
        g.setColor(new Color(246, 214, 150));
        g.drawString(value, x + (d - fm.stringWidth(value)) / 2, y + (d + fm.getAscent()) / 2 - 3);
    }

    private static void paintEmblemGlow(final Graphics2D g, final Rectangle r) {
        final BufferedImage emblem = RogueBrand.image(RogueBrand.EMBLEM);
        if (emblem == null) {
            return;
        }
        final int s = Math.min(r.width, r.height) / 2;
        final Graphics2D c = (Graphics2D) g.create();
        c.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
        c.drawImage(emblem, r.x + (r.width - s) / 2, r.y + (r.height - s) / 2 - s / 5, s, s, null);
        c.dispose();
    }

    // ------------------------------------------------------------------ helpers

    /** The card's art box, cached; fetched when missing, then the screen repaints. */
    private BufferedImage art(final String cardName) {
        if (arts.containsKey(cardName)) {
            return arts.get(cardName);
        }
        BufferedImage crop = null;
        try {
            final PaperCard card = FModel.getMagicDb().getCommonCards().getCard(cardName);
            if (card != null) {
                final BufferedImage image = CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false), () ->
                        javax.swing.SwingUtilities.invokeLater(() -> {
                            arts.remove(cardName);
                            repaint();
                        }));
                if (image != null && !forge.ImageCache.isDefaultImage(image)) {
                    crop = artBox(image);
                }
            }
        } catch (final Exception e) {
            crop = null;
        }
        arts.put(cardName, crop);
        return crop;
    }

    /** The illustration of a card image: inside the frame, above the type line. */
    static BufferedImage artBox(final BufferedImage image) {
        final int w = image.getWidth();
        final int h = image.getHeight();
        final int x = Math.round(w * 0.1f);
        final int y = Math.round(h * 0.125f);
        final int cw = Math.max(1, Math.round(w * 0.8f));
        final int ch = Math.max(1, Math.round(h * 0.4f));
        final BufferedImage crop = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = crop.createGraphics();
        g.drawImage(image, 0, 0, cw, ch, x, y, x + cw, y + ch, null);
        g.dispose();
        return crop;
    }

    /**
     * Fills r with the image, cropped to fit and anchored a little above the middle to keep faces. The
     * image is scaled once per size, at the screen's real pixels (Windows scaling included), with bicubic
     * filtering and a light sharpening when it has to grow, then drawn pixel for pixel.
     */
    private void drawCover(final Graphics2D g, final BufferedImage img, final Rectangle r) {
        final double ds = Math.max(1.0, Math.abs(g.getTransform().getScaleX()));
        final int dw = Math.max(1, (int) Math.ceil(r.width * ds));
        final int dh = Math.max(1, (int) Math.ceil(r.height * ds));
        if (coverImage == null || coverSource != img || coverImage.getWidth() != dw || coverImage.getHeight() != dh) {
            coverImage = cover(img, dw, dh);
            coverSource = img;
        }
        g.drawImage(coverImage, r.x, r.y, r.width, r.height, null);
    }

    /**
     * The run's planeswalker by its upright Art Card: the whole card on the right, never enlarged past its
     * own pixels, over a blurred and darkened copy of itself that fills the banner.
     */
    private void paintCharacterCard(final Graphics2D g, final BufferedImage art, final Rectangle r) {
        if (blurSource != art) {
            blurImage = blurred(art);
            blurSource = art;
        }
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        final double s = Math.max(r.width / (double) blurImage.getWidth(), r.height / (double) blurImage.getHeight());
        final int bw = (int) Math.ceil(blurImage.getWidth() * s);
        final int bh = (int) Math.ceil(blurImage.getHeight() * s);
        g.drawImage(blurImage, r.x + (r.width - bw) / 2, r.y + (r.height - bh) / 2, bw, bh, null);
        g.setColor(new Color(10, 8, 8, 120));
        g.fill(r);

        final int capH = Math.min(130, r.height / 3);
        final int ch = Math.max(40, r.height - capH - 36);
        final int cw = (int) Math.round(ch * art.getWidth() / (double) art.getHeight());
        final Rectangle card = new Rectangle(r.x + r.width - cw - 40, r.y + 18, cw, ch);
        final Shape round = new RoundRectangle2D.Float(card.x, card.y, card.width, card.height, 16, 16);
        final Graphics2D c = (Graphics2D) g.create();
        c.setColor(new Color(0, 0, 0, 110));
        c.fill(new RoundRectangle2D.Float(card.x + 6, card.y + 8, card.width, card.height, 16, 16));
        c.clip(round);
        drawCover(c, art, card);
        c.dispose();
        g.setStroke(new BasicStroke(2f));
        g.setColor(RogueBrand.BRONZE);
        g.draw(round);
        g.setStroke(new BasicStroke(1f));
    }

    /** A small, soft copy of the image, for a blurred backdrop. */
    static BufferedImage blurred(final BufferedImage img) {
        final int pad = 6;
        final int w = Math.max(1, img.getWidth() / 8);
        final int h = Math.max(1, img.getHeight() / 8);
        // a margin around the small copy, so the box blur below also reaches the edges
        BufferedImage small = new BufferedImage(w + pad * 2, h + pad * 2, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        final java.awt.Image scaled = img.getScaledInstance(w, h, java.awt.Image.SCALE_AREA_AVERAGING);
        g.drawImage(scaled, 0, 0, w + pad * 2, h + pad * 2, null);
        g.drawImage(scaled, pad, pad, null);
        g.dispose();
        final float[] box = new float[25];
        java.util.Arrays.fill(box, 1f / 25);
        final java.awt.image.ConvolveOp blur = new java.awt.image.ConvolveOp(new java.awt.image.Kernel(5, 5, box),
                java.awt.image.ConvolveOp.EDGE_NO_OP, null);
        for (int i = 0; i < 3; i++) {
            small = blur.filter(small, null);
        }
        return small.getSubimage(pad, pad, w, h);
    }

    /** The image cropped and scaled to exactly w x h, with bicubic filtering; sharpened when enlarged. */
    static BufferedImage cover(final BufferedImage img, final int w, final int h) {
        final int iw = img.getWidth();
        final int ih = img.getHeight();
        final double scale = Math.max(w / (double) iw, h / (double) ih);
        final double cw = w / scale;
        final double ch = h / scale;
        final double cx = (iw - cw) / 2;
        final double cy = (ih - ch) * 0.3;
        final BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(img, 0, 0, w, h, (int) Math.round(cx), (int) Math.round(cy), (int) Math.round(cx + cw),
                (int) Math.round(cy + ch), null);
        g.dispose();
        if (scale <= 1.05) {
            return out;
        }
        final float a = 0.18f;
        final java.awt.image.ConvolveOp sharpen = new java.awt.image.ConvolveOp(new java.awt.image.Kernel(3, 3,
                new float[] {0, -a, 0, -a, 1 + 4 * a, -a, 0, -a, 0}), java.awt.image.ConvolveOp.EDGE_NO_OP, null);
        return sharpen.filter(out, null);
    }

    /** The run's planeswalker Art Card, stood up; null while it is still being fetched, or when it has none. */
    private BufferedImage characterArt(final String cardName) {
        if (characterArts.containsKey(cardName)) {
            return characterArts.get(cardName);
        }
        final RogueArtCards.CharacterArt art = RogueArtCards.characters().get(cardName);
        if (art == null) {
            characterArts.put(cardName, null);
            return null;
        }
        if (!RogueArtCards.isCached(art.entry)) {
            characterArts.put(cardName, null);
            final Thread t = new Thread(() -> {
                if (RogueArtCards.fetch(art.entry)) {
                    javax.swing.SwingUtilities.invokeLater(() -> {
                        characterArts.remove(cardName);
                        repaint();
                    });
                }
            }, "rogue-hub-character-art");
            t.setDaemon(true);
            t.start();
            return null;
        }
        BufferedImage image = null;
        try {
            final BufferedImage raw = javax.imageio.ImageIO.read(RogueArtCards.fileOf(art.entry));
            if (raw != null) {
                image = artCardInner(RogueArtCards.upright(raw, art.entry.turn));
            }
        } catch (final java.io.IOException e) {
            image = null;
        }
        characterArts.put(cardName, image);
        return image;
    }

    private static void drawWrapped(final Graphics2D g, final String text, final int x, final int y, final int width,
            final int maxLines) {
        if (text == null || text.isEmpty()) {
            return;
        }
        final FontMetrics fm = g.getFontMetrics();
        final String[] words = text.split(" ");
        final StringBuilder line = new StringBuilder();
        int lines = 0;
        int yy = y;
        for (int i = 0; i < words.length; i++) {
            final String probe = line.length() == 0 ? words[i] : line + " " + words[i];
            if (fm.stringWidth(probe) > width && line.length() > 0) {
                lines++;
                if (lines == maxLines) {
                    g.drawString(fit(g, line + " " + String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length)),
                            width), x, yy);
                    return;
                }
                g.drawString(line.toString(), x, yy);
                yy += fm.getHeight();
                line.setLength(0);
                line.append(words[i]);
            } else {
                line.setLength(0);
                line.append(probe);
            }
        }
        g.drawString(line.toString(), x, yy);
    }

    private static String fit(final Graphics2D g, final String text, final int width) {
        final FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        String t = text;
        while (t.length() > 1 && fm.stringWidth(t + "…") > width) {
            t = t.substring(0, t.length() - 1);
        }
        return t.trim() + "…";
    }

    private static Font serif(final int size) {
        return new Font(Font.SERIF, Font.BOLD, size);
    }

    private static Font sans(final int size, final boolean bold) {
        return new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
    }
}
