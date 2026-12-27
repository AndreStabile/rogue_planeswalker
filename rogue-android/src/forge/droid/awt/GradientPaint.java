package forge.droid.awt;

import android.graphics.LinearGradient;
import android.graphics.Shader;

public class GradientPaint implements Paint {
    private final Shader shader;

    public GradientPaint(final float x1, final float y1, final Color from, final float x2, final float y2, final Color to) {
        shader = new LinearGradient(x1, y1, x2, y2, from.getRGB(), to.getRGB(), Shader.TileMode.CLAMP);
    }

    @Override
    public void applyTo(final android.graphics.Paint paint) {
        paint.setColor(0xff000000);
        paint.setShader(shader);
    }
}
