package forge.droid.awt;

import android.graphics.Rect;
import android.graphics.Typeface;
import forge.droid.awt.font.FontRenderContext;
import forge.droid.awt.font.GlyphVector;
import forge.droid.awt.geom.Rectangle2D;

import java.io.File;
import java.io.IOException;

public class Font {
    public static final String SANS_SERIF = "SansSerif";
    public static final String SERIF = "Serif";
    public static final int PLAIN = 0;
    public static final int BOLD = 1;
    public static final int TRUETYPE_FONT = 0;
    private final Typeface face;
    private final float size;

    public Font(final String name, final int style, final int size) {
        this(Typeface.create(SERIF.equals(name) ? Typeface.SERIF : Typeface.SANS_SERIF, style == BOLD ? Typeface.BOLD : Typeface.NORMAL), size);
    }

    private Font(final Typeface face, final float size) {
        this.face = face;
        this.size = size;
    }

    public static Font createFont(final int format, final File file) throws FontFormatException, IOException {
        if (!file.isFile()) {
            throw new IOException("No font " + file);
        }
        try {
            return new Font(Typeface.createFromFile(file), 1);
        } catch (final RuntimeException e) {
            throw new FontFormatException(file + ": " + e.getMessage());
        }
    }

    public Font deriveFont(final float newSize) {
        return new Font(face, newSize);
    }

    public float getSize2D() {
        return size;
    }

    public Rectangle2D getStringBounds(final String text, final FontRenderContext context) {
        final android.graphics.Paint paint = paint();
        return new Rectangle2D.Float(0, paint.ascent(), paint.measureText(text), paint.descent() - paint.ascent());
    }

    public GlyphVector createGlyphVector(final FontRenderContext context, final String text) {
        // Measured large, because Android gives these bounds in whole pixels
        final float zoom = 100 / size;
        final android.graphics.Paint paint = deriveFont(100).paint();
        final Rect box = new Rect();
        paint.getTextBounds(text, 0, text.length(), box);
        return new GlyphVector(new Rectangle2D.Float(box.left / zoom, box.top / zoom, box.width() / zoom, box.height() / zoom));
    }

    android.graphics.Paint paint() {
        final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG
                | android.graphics.Paint.SUBPIXEL_TEXT_FLAG | android.graphics.Paint.LINEAR_TEXT_FLAG);
        paint.setTypeface(face);
        paint.setTextSize(size);
        return paint;
    }
}
