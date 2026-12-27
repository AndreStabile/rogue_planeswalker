package forge.droid.awt;

import android.graphics.RadialGradient;
import android.graphics.Shader;

public class RadialGradientPaint implements Paint {
    private final Shader shader;

    public RadialGradientPaint(final float x, final float y, final float radius, final float[] stops, final Color[] colors) {
        final int[] argb = new int[colors.length];
        for (int i = 0; i < argb.length; i++) {
            argb[i] = colors[i].getRGB();
        }
        shader = new RadialGradient(x, y, radius, argb, stops, Shader.TileMode.CLAMP);
    }

    @Override
    public void applyTo(final android.graphics.Paint paint) {
        paint.setColor(0xff000000);
        paint.setShader(shader);
    }
}
