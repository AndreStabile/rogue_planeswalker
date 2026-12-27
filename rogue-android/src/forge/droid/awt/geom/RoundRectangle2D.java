package forge.droid.awt.geom;

import android.graphics.Path;

public abstract class RoundRectangle2D extends PathShape {
    RoundRectangle2D() {
        super(new Path());
    }

    public static class Float extends RoundRectangle2D {
        /** As in java.awt, arcs are given by their full width and height. */
        public Float(final float x, final float y, final float w, final float h, final float arcWidth, final float arcHeight) {
            path.addRoundRect(x, y, x + w, y + h, arcWidth / 2, arcHeight / 2, Path.Direction.CW);
        }
    }
}
