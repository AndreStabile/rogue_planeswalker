package forge.droid.awt;

/** Android always smooths what these hints ask to be smoothed, so they are only names here. */
public class RenderingHints {
    public static class Key {
    }

    public static final Key KEY_ANTIALIASING = new Key();
    public static final Key KEY_TEXT_ANTIALIASING = new Key();
    public static final Key KEY_FRACTIONALMETRICS = new Key();
    public static final Key KEY_INTERPOLATION = new Key();
    public static final Key KEY_RENDERING = new Key();
    public static final Key KEY_STROKE_CONTROL = new Key();
    public static final Object VALUE_ANTIALIAS_ON = "on";
    public static final Object VALUE_TEXT_ANTIALIAS_ON = "on";
    public static final Object VALUE_FRACTIONALMETRICS_ON = "on";
    public static final Object VALUE_INTERPOLATION_BILINEAR = "bilinear";
    public static final Object VALUE_INTERPOLATION_BICUBIC = "bicubic";
    public static final Object VALUE_RENDER_QUALITY = "quality";
    public static final Object VALUE_STROKE_PURE = "pure";
}
