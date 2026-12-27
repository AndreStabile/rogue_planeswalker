package forge.droid.awt;

/** Only painting over what is there, more or less see-through. */
public final class AlphaComposite implements Composite {
    public static final int SRC_OVER = 3;
    final float alpha;

    private AlphaComposite(final float alpha) {
        this.alpha = alpha;
    }

    public static AlphaComposite getInstance(final int rule, final float alpha) {
        if (rule != SRC_OVER) {
            throw new IllegalArgumentException("Composite rule " + rule);
        }
        return new AlphaComposite(alpha);
    }
}
