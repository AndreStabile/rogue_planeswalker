package forge.droid.awt.geom;

import android.graphics.Path;
import forge.droid.awt.Shape;

public abstract class Rectangle2D implements Shape {
    public abstract double getX();
    public abstract double getY();
    public abstract double getWidth();
    public abstract double getHeight();

    public double getMaxX() {
        return getX() + getWidth();
    }

    public double getMaxY() {
        return getY() + getHeight();
    }

    public double getCenterX() {
        return getX() + getWidth() / 2;
    }

    public double getCenterY() {
        return getY() + getHeight() / 2;
    }

    @Override
    public Rectangle2D getBounds2D() {
        return this;
    }

    public static class Float extends Rectangle2D {
        public float x;
        public float y;
        public float width;
        public float height;

        public Float(final float x, final float y, final float width, final float height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        @Override public double getX() { return x; }
        @Override public double getY() { return y; }
        @Override public double getWidth() { return width; }
        @Override public double getHeight() { return height; }

        @Override
        public Path outline() {
            final Path path = new Path();
            path.addRect(x, y, x + width, y + height, Path.Direction.CW);
            return path;
        }
    }
}
