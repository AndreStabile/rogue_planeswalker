package forge.screens.home.rogue;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * The card under the pointer, large enough to read, beside the tile or row it came from. It is the dialog's glass
 * pane, drawn over everything and never in the pointer's way.
 */
final class CardZoom extends JComponent {
    private static final int WIDTH = 372;
    private static final int HEIGHT = 520;
    private static final int GAP = 14;
    private static final int MARGIN = 8;
    /** Crossing the cards opens nothing; resting on one does. */
    private static final int DELAY_MS = 180;

    private final Timer opening = new Timer(DELAY_MS, e -> open());
    private Supplier<BufferedImage> image;
    private Rectangle from;
    private boolean open;

    private CardZoom() {
        opening.setRepeats(false);
    }

    /** Puts a zoom over the dialog. */
    static CardZoom over(final JDialog dialog) {
        final CardZoom zoom = new CardZoom();
        dialog.setGlassPane(zoom);
        zoom.setVisible(true);
        return zoom;
    }

    /** The pointer is on a card, drawn at area in the component. The next card shows at once while one is open. */
    void show(final Component component, final Rectangle area, final Supplier<BufferedImage> card) {
        from = SwingUtilities.convertRectangle(component, area, this);
        image = card;
        if (open) {
            repaint();
        } else {
            opening.restart();
        }
    }

    void close() {
        opening.stop();
        image = null;
        open = false;
        repaint();
    }

    private void open() {
        open = image != null;
        repaint();
    }

    boolean isOpen() {
        return open;
    }

    /** The mouse goes through to the cards. */
    @Override
    public boolean contains(final int x, final int y) {
        return false;
    }

    /** Where the zoom goes: after the card, or before it when the window ends there, and always inside the window. */
    static Rectangle place(final Rectangle card, final Dimension window) {
        final double scale = Math.min(1, Math.min((window.width - 2.0 * MARGIN) / WIDTH, (window.height - 2.0 * MARGIN) / HEIGHT));
        final int w = (int) (WIDTH * scale);
        final int h = (int) (HEIGHT * scale);
        final int after = card.x + card.width + GAP;
        final int before = card.x - GAP - w;
        final Point at = new Point();
        if (after + w <= window.width - MARGIN) {
            at.x = after;
        } else if (before >= MARGIN) {
            at.x = before;
        } else {
            at.x = card.x > window.width - card.x - card.width ? MARGIN : window.width - MARGIN - w;
        }
        at.y = Math.max(MARGIN, Math.min(card.y + (card.height - h) / 2, window.height - MARGIN - h));
        return new Rectangle(at, new Dimension(w, h));
    }

    @Override
    protected void paintComponent(final Graphics g) {
        final BufferedImage card = open && image != null ? image.get() : null;
        if (card == null) {
            return;
        }
        final Rectangle r = place(from, getSize());
        final Graphics2D g2 = (Graphics2D) g.create();
        NeoLook.smooth(g2);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setColor(new java.awt.Color(0, 0, 0, 150));
        g2.fillRoundRect(r.x - 5, r.y - 3, r.width + 10, r.height + 12, 30, 30);
        g2.drawImage(card, r.x, r.y, r.width, r.height, null);
        g2.dispose();
    }
}
