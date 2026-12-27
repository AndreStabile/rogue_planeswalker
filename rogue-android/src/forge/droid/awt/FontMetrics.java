package forge.droid.awt;

import forge.droid.awt.font.FontRenderContext;

public class FontMetrics {
    private final Font font;

    FontMetrics(final Font font) {
        this.font = font;
    }

    public Font getFont() {
        return font;
    }

    public FontRenderContext getFontRenderContext() {
        return new FontRenderContext();
    }

    public int stringWidth(final String text) {
        return Math.round(font.paint().measureText(text));
    }
}
