package forge.droid.awt;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.RectF;
import forge.droid.awt.font.FontRenderContext;
import forge.droid.awt.geom.AffineTransform;
import forge.droid.awt.image.BufferedImage;
import forge.droid.awt.image.ImageObserver;

/** Draws on a bitmap with Android's canvas, under the names java.awt has for it. It holds only what Forge's web server draws with. */
public class Graphics2D {
    private final Canvas canvas;
    private final Matrix transform = new Matrix();
    private Paint paint = Color.WHITE;
    private Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private float strokeWidth = 1;
    private AlphaComposite composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1);

    public Graphics2D(final Bitmap bitmap) {
        canvas = new Canvas(bitmap);
    }

    /** Where to go back to. A clip is only ever narrowed and then put back. */
    private record Clip(int saved) implements Shape {
        @Override
        public Path outline() {
            throw new UnsupportedOperationException("The clip has no outline");
        }
    }

    public void setRenderingHint(final RenderingHints.Key key, final Object value) {
        // See RenderingHints
    }

    public void scale(final double x, final double y) {
        canvas.scale((float) x, (float) y);
        transform.preScale((float) x, (float) y);
    }

    public AffineTransform getTransform() {
        return new AffineTransform(new Matrix(transform));
    }

    public void setColor(final Color color) {
        paint = color;
    }

    public void setPaint(final Paint value) {
        paint = value;
    }

    public void setStroke(final Stroke stroke) {
        strokeWidth = ((BasicStroke) stroke).width;
    }

    public Composite getComposite() {
        return composite;
    }

    public void setComposite(final Composite value) {
        composite = (AlphaComposite) value;
    }

    public Shape getClip() {
        return new Clip(canvas.save());
    }

    public void clip(final Shape shape) {
        canvas.clipPath(shape.outline());
    }

    public void setClip(final Shape clip) {
        canvas.restoreToCount(((Clip) clip).saved());
    }

    public void fill(final Shape shape) {
        final android.graphics.Paint p = ready(new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG));
        p.setStyle(android.graphics.Paint.Style.FILL);
        canvas.drawPath(shape.outline(), p);
    }

    public void draw(final Shape shape) {
        final android.graphics.Paint p = ready(new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG));
        p.setStyle(android.graphics.Paint.Style.STROKE);
        p.setStrokeWidth(strokeWidth);
        // java.awt's own defaults
        p.setStrokeCap(android.graphics.Paint.Cap.SQUARE);
        p.setStrokeJoin(android.graphics.Paint.Join.MITER);
        p.setStrokeMiter(10);
        canvas.drawPath(shape.outline(), p);
    }

    public Font getFont() {
        return font;
    }

    public void setFont(final Font value) {
        font = value;
    }

    public FontMetrics getFontMetrics() {
        return getFontMetrics(font);
    }

    public FontMetrics getFontMetrics(final Font of) {
        return new FontMetrics(of);
    }

    public FontRenderContext getFontRenderContext() {
        return new FontRenderContext();
    }

    public void drawString(final String text, final float x, final float baseline) {
        canvas.drawText(text, x, baseline, ready(font.paint()));
    }

    public boolean drawImage(final Image image, final AffineTransform place, final ImageObserver observer) {
        canvas.drawBitmap(((BufferedImage) image).bitmap(), place.matrix(), imagePaint());
        return true;
    }

    public boolean drawImage(final Image image, final int x, final int y, final int w, final int h, final ImageObserver observer) {
        canvas.drawBitmap(((BufferedImage) image).bitmap(), null, new RectF(x, y, x + w, y + h), imagePaint());
        return true;
    }

    /** The image over a ground of one color, which shows where the image is see-through. */
    public boolean drawImage(final Image image, final int x, final int y, final Color ground, final ImageObserver observer) {
        final Bitmap bitmap = ((BufferedImage) image).bitmap();
        final android.graphics.Paint p = new android.graphics.Paint();
        p.setColor(ground.getRGB());
        canvas.drawRect(x, y, x + bitmap.getWidth(), y + bitmap.getHeight(), p);
        canvas.drawBitmap(bitmap, x, y, imagePaint());
        return true;
    }

    public void dispose() {
        // The bitmap already holds everything drawn
    }

    private android.graphics.Paint imagePaint() {
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        p.setAlpha(Math.round(composite.alpha * 255));
        return p;
    }

    private android.graphics.Paint ready(final android.graphics.Paint p) {
        paint.applyTo(p);
        p.setAlpha(Math.round(p.getAlpha() * composite.alpha));
        return p;
    }
}
