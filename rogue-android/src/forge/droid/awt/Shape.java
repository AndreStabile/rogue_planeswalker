package forge.droid.awt;

import android.graphics.Path;
import android.graphics.RectF;
import forge.droid.awt.geom.Rectangle2D;

public interface Shape {
    /** The outline, which the caller must not change. */
    Path outline();

    default Rectangle2D getBounds2D() {
        final RectF box = new RectF();
        outline().computeBounds(box, true);
        return new Rectangle2D.Float(box.left, box.top, box.width(), box.height());
    }
}
