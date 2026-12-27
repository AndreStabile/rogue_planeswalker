package forge.droid.awt.font;

import forge.droid.awt.geom.Rectangle2D;

public class GlyphVector {
    private final Rectangle2D bounds;

    public GlyphVector(final Rectangle2D bounds) {
        this.bounds = bounds;
    }

    public Rectangle2D getVisualBounds() {
        return bounds;
    }
}
