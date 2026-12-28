package forge.web.console;

import forge.localinstance.properties.ForgeConstants;
import forge.util.IHasForgeLog;
import forge.util.Localizer;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.Timer;
import javax.swing.WindowConstants;

/**
 * What the player sees while Rogue Planeswalker opens (André, 28/12/2026): the game's name over its own picture, a bar that fills and a
 * line about the world instead of the names of files. The server window stays hidden until the page is open. Call it on the event thread.
 */
final class RogueSplash implements IHasForgeLog {
    private static final int WIDE = 860;
    private static final int TALL = 484;
    private static final int FRAME_MILLIS = 33;
    /** The share of the bar that reading the cards takes. The rest is the saves, the server and the browser. */
    private static final double CARDS = 0.86;
    private static final String[] LINES = {"lblRogueSplash1", "lblRogueSplash2", "lblRogueSplash3", "lblRogueSplash4"};
    private static final Color GOLD = new Color(0xf6, 0xd9, 0x8f);
    private static final Color OLD_GOLD = new Color(0xa8, 0x82, 0x45);
    private static final Color WORDS = new Color(0xea, 0xdf, 0xc6);
    private static final Color EMBER = new Color(0xff, 0x9a, 0x3c);

    private final JFrame frame = new JFrame(WindowVersion.TITLE);
    private final Picture picture = new Picture();
    private final Timer timer = new Timer(FRAME_MILLIS, e -> picture.step());
    /** How far the opening is and how far the bar shows, from 0 to 1. The bar runs after the first and never goes back. */
    private double target;
    private double shown;
    private boolean ready;

    RogueSplash(final Runnable onClose) {
        frame.setIconImage(new ImageIcon(ForgeConstants.RES_DIR + "rogue/ui/brand/emblem.png").getImage());
        frame.setUndecorated(true);
        frame.setBackground(new Color(0x12, 0x0e, 0x0c));
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(final WindowEvent e) {
                onClose.run();
            }
        });
        picture.onClose = onClose;
        frame.setContentPane(picture);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
        timer.start();
    }

    /** How much of the cards is read, from 0 to 1. */
    void cards(final double part) {
        reach(CARDS * part);
    }

    /** The cards are read, and the server is starting. */
    void server() {
        reach(0.95);
    }

    /** The game runs and its page is opening. */
    void ready() {
        ready = true;
        reach(1);
    }

    private void reach(final double part) {
        target = Math.max(target, Math.min(1, part));
    }

    void close() {
        timer.stop();
        frame.dispose();
    }

    private static BufferedImage image(final String name) {
        try {
            return ImageIO.read(new File(ForgeConstants.RES_DIR + "rogue/ui/brand/" + name));
        } catch (final IOException e) {
            netLog.warn(e, "Could not read {}", name);
            return null;
        }
    }

    private static Font font(final String name, final int fallback, final float size) {
        try {
            return Font.createFont(Font.TRUETYPE_FONT, new File(ForgeConstants.RES_DIR + "rogue/ui/fonts/" + name)).deriveFont(size);
        } catch (final IOException | FontFormatException e) {
            netLog.warn(e, "Could not read {}", name);
            return new Font(Font.SERIF, fallback, Math.round(size));
        }
    }

    private final class Picture extends JComponent {
        private static final int BAR_WIDTH = 440;
        private static final int BAR_TOP = TALL - 82;
        private static final Rectangle CLOSE = new Rectangle(WIDE - 44, 12, 32, 32);

        private final BufferedImage back = image("bg_home.jpg");
        private final BufferedImage emblem = image("emblem.png");
        private final Font name = font("RogueTitle-Bold.ttf", Font.BOLD, 52f);
        private final Font over = name.deriveFont(24f);
        private final Font words = font("SourceSans3-Regular.ttf", Font.PLAIN, 18f);
        private final double[][] embers = new double[46][];
        private Runnable onClose;
        private Point grabbed;
        private boolean overClose;
        private long ticks;

        Picture() {
            setPreferredSize(new Dimension(WIDE, TALL));
            final Random random = new Random();
            for (int i = 0; i < embers.length; i++) {
                // where it is, how fast it climbs and sways, and its size
                embers[i] = new double[]{random.nextDouble() * WIDE, random.nextDouble() * TALL, 0.25 + random.nextDouble() * 0.7,
                        random.nextDouble() * 6.28, 1 + random.nextDouble() * 2.2};
            }
            final MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent e) {
                    grabbed = CLOSE.contains(e.getPoint()) ? null : e.getPoint();
                }

                @Override
                public void mouseDragged(final MouseEvent e) {
                    if (grabbed != null) {
                        frame.setLocation(e.getXOnScreen() - grabbed.x, e.getYOnScreen() - grabbed.y);
                    }
                }

                @Override
                public void mouseMoved(final MouseEvent e) {
                    overClose = CLOSE.contains(e.getPoint());
                    setCursor(Cursor.getPredefinedCursor(overClose ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
                }

                @Override
                public void mouseClicked(final MouseEvent e) {
                    if (CLOSE.contains(e.getPoint())) {
                        onClose.run();
                    }
                }
            };
            addMouseListener(mouse);
            addMouseMotionListener(mouse);
        }

        void step() {
            ticks++;
            // A little is always added, so the bar never looks stuck while one long step runs
            shown = Math.min(1, shown + (target - shown) * 0.14 + (shown < target + 0.03 && shown < 0.97 ? 0.0004 : 0));
            for (final double[] ember : embers) {
                ember[1] -= ember[2];
                if (ember[1] < -4) {
                    ember[1] = TALL + 4;
                }
            }
            repaint();
        }

        private String line() {
            return Localizer.getInstance().getMessage(ready ? "lblRogueSplashReady"
                    : LINES[Math.min(LINES.length - 1, (int) (shown / CARDS * LINES.length))]);
        }

        @Override
        protected void paintComponent(final Graphics g) {
            final Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setColor(new Color(0x12, 0x0e, 0x0c));
            g2.fillRect(0, 0, WIDE, TALL);
            if (back != null) {
                g2.drawImage(back, 0, 0, WIDE, TALL, null);
            }
            // Darker at the foot, where the words are
            g2.setPaint(new GradientPaint(0, TALL * 0.45f, new Color(10, 8, 6, 0), 0, TALL, new Color(10, 8, 6, 225)));
            g2.fillRect(0, 0, WIDE, TALL);
            for (final double[] ember : embers) {
                final double x = ember[0] + Math.sin(ticks * 0.03 + ember[3]) * 9;
                final int alpha = (int) (70 + 110 * (0.5 + 0.5 * Math.sin(ticks * 0.08 + ember[3] * 3)));
                g2.setColor(new Color(EMBER.getRed(), EMBER.getGreen(), EMBER.getBlue(), alpha));
                g2.fill(new java.awt.geom.Ellipse2D.Double(x, ember[1], ember[4], ember[4]));
            }

            final int middle = WIDE / 2;
            final int size = 168;
            final int top = 44;
            // The star breathes: a violet light behind it that grows and fades
            final float glow = (float) (0.35 + 0.2 * Math.sin(ticks * 0.06));
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, glow));
            g2.setPaint(new RadialGradientPaint(new Point2D.Float(middle, top + size / 2f), 170, new float[]{0.2f, 1f},
                    new Color[]{new Color(0x6a, 0x5c, 0xff), new Color(0x6a, 0x5c, 0xff, 0)}));
            g2.fillRect(middle - 170, top + size / 2 - 170, 340, 340);
            g2.setComposite(AlphaComposite.SrcOver);
            if (emblem != null) {
                g2.drawImage(emblem, middle - size / 2, top, size, size, null);
            }

            g2.setColor(WORDS);
            centred(g2, over, "R O G U E", 256);
            final int half = g2.getFontMetrics(over).stringWidth("R O G U E") / 2 + 18;
            g2.setColor(OLD_GOLD);
            g2.drawLine(middle - half - 130, 248, middle - half, 248);
            g2.drawLine(middle + half, 248, middle + half + 130, 248);
            g2.setPaint(new GradientPaint(0, 268, GOLD, 0, 314, new Color(0xc9, 0x9a, 0x4e)));
            centred(g2, name, "PLANESWALKER", 310);

            g2.setColor(WORDS);
            centred(g2, words, line(), BAR_TOP - 18);
            final int left = middle - BAR_WIDTH / 2;
            g2.setColor(new Color(0x0a, 0x08, 0x06, 220));
            g2.fill(new RoundRectangle2D.Double(left, BAR_TOP, BAR_WIDTH, 12, 12, 12));
            final double filled = Math.max(12, (BAR_WIDTH - 4) * shown);
            g2.setPaint(new GradientPaint(left, 0, new Color(0xb4, 0x5a, 0x1c), left + BAR_WIDTH, 0, GOLD));
            g2.fill(new RoundRectangle2D.Double(left + 2, BAR_TOP + 2, filled, 8, 8, 8));
            g2.setColor(OLD_GOLD);
            g2.draw(new RoundRectangle2D.Double(left, BAR_TOP, BAR_WIDTH, 12, 12, 12));

            g2.drawRect(6, 6, WIDE - 13, TALL - 13);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(overClose ? GOLD : OLD_GOLD);
            g2.drawLine(CLOSE.x + 11, CLOSE.y + 11, CLOSE.x + 21, CLOSE.y + 21);
            g2.drawLine(CLOSE.x + 21, CLOSE.y + 11, CLOSE.x + 11, CLOSE.y + 21);
            g2.dispose();
        }

        private void centred(final Graphics2D g2, final Font font, final String text, final int baseline) {
            g2.setFont(font);
            g2.drawString(text, (WIDE - g2.getFontMetrics().stringWidth(text)) / 2, baseline);
        }
    }
}
