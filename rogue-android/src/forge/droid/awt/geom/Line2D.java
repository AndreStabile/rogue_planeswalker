package forge.droid.awt.geom;

import android.graphics.Path;

public abstract class Line2D extends PathShape {
    Line2D() {
        super(new Path());
    }

    public static class Float extends Line2D {
        public Float(final float x1, final float y1, final float x2, final float y2) {
            path.moveTo(x1, y1);
            path.lineTo(x2, y2);
        }
    }
}
