package forge.droid.awt.geom;

import android.graphics.Path;

public abstract class Ellipse2D extends PathShape {
    Ellipse2D() {
        super(new Path());
    }

    public static class Float extends Ellipse2D {
        public Float(final float x, final float y, final float w, final float h) {
            path.addOval(x, y, x + w, y + h, Path.Direction.CW);
        }
    }
}
