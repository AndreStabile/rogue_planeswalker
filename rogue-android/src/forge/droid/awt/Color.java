package forge.droid.awt;

public class Color implements Paint {
    public static final Color BLACK = new Color(0);
    public static final Color WHITE = new Color(0xffffff);
    private final int argb;

    public Color(final int rgb) {
        argb = 0xff000000 | rgb;
    }

    public Color(final int r, final int g, final int b) {
        this(r, g, b, 255);
    }

    public Color(final int r, final int g, final int b, final int a) {
        argb = a << 24 | r << 16 | g << 8 | b;
    }

    public int getRGB() {
        return argb;
    }

    public int getRed() {
        return argb >> 16 & 0xff;
    }

    public int getGreen() {
        return argb >> 8 & 0xff;
    }

    public int getBlue() {
        return argb & 0xff;
    }

    public int getAlpha() {
        return argb >>> 24;
    }

    public Color darker() {
        return new Color((int) (getRed() * 0.7), (int) (getGreen() * 0.7), (int) (getBlue() * 0.7), getAlpha());
    }

    public Color brighter() {
        return new Color(brighter(getRed()), brighter(getGreen()), brighter(getBlue()), getAlpha());
    }

    private static int brighter(final int part) {
        // java.awt lifts the darkest shades to 3 first, so that black can brighten too
        return Math.min(255, (int) (Math.max(3, part) / 0.7));
    }

    @Override
    public void applyTo(final android.graphics.Paint paint) {
        paint.setShader(null);
        paint.setColor(argb);
    }
}
