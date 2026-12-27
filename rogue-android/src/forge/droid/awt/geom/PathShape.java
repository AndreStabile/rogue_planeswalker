package forge.droid.awt.geom;

import android.graphics.Path;
import forge.droid.awt.Shape;

class PathShape implements Shape {
    final Path path;

    PathShape(final Path path) {
        this.path = path;
    }

    @Override
    public Path outline() {
        return path;
    }
}
