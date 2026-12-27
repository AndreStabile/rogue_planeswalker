package forge.droid.awt.geom;

import android.graphics.Matrix;
import android.graphics.Path;
import forge.droid.awt.Shape;

public class AffineTransform {
    private final Matrix matrix;

    public AffineTransform(final Matrix matrix) {
        this.matrix = matrix;
    }

    public static AffineTransform getTranslateInstance(final double x, final double y) {
        final Matrix matrix = new Matrix();
        matrix.setTranslate((float) x, (float) y);
        return new AffineTransform(matrix);
    }

    public void scale(final double x, final double y) {
        matrix.preScale((float) x, (float) y);
    }

    public double getScaleX() {
        final float[] values = new float[9];
        matrix.getValues(values);
        return values[Matrix.MSCALE_X];
    }

    public Shape createTransformedShape(final Shape shape) {
        final Path moved = new Path();
        shape.outline().transform(matrix, moved);
        return new PathShape(moved);
    }

    public Matrix matrix() {
        return matrix;
    }
}
