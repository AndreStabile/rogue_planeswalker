package forge.droid.awt.geom;

import android.graphics.Path;
import forge.droid.awt.Shape;

public class Area extends PathShape {
    public Area(final Shape shape) {
        super(new Path(shape.outline()));
    }

    public void subtract(final Area other) {
        path.op(other.path, Path.Op.DIFFERENCE);
    }
}
