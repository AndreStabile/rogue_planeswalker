package forge.droid.awt.geom;

import android.graphics.Path;

public abstract class Path2D extends PathShape {
    Path2D() {
        super(new Path());
    }

    public final void closePath() {
        path.close();
    }

    public static class Float extends Path2D {
        public final void moveTo(final float x, final float y) {
            path.moveTo(x, y);
        }

        public final void lineTo(final float x, final float y) {
            path.lineTo(x, y);
        }

        public final void quadTo(final float x1, final float y1, final float x2, final float y2) {
            path.quadTo(x1, y1, x2, y2);
        }

        public final void curveTo(final float x1, final float y1, final float x2, final float y2, final float x3, final float y3) {
            path.cubicTo(x1, y1, x2, y2, x3, y3);
        }
    }
}
