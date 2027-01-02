package forge.droid.awt.image;

/** Only whether the pixels have transparency, all that Forge asks of a picture's colors. */
public final class ColorModel {
    private final boolean alpha;

    ColorModel(final boolean alpha) {
        this.alpha = alpha;
    }

    public boolean hasAlpha() {
        return alpha;
    }
}
