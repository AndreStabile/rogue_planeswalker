package forge.droid.awt.image;

import android.graphics.Bitmap;
import forge.droid.awt.Graphics2D;
import forge.droid.awt.Image;

public class BufferedImage extends Image implements RenderedImage {
    public static final int TYPE_INT_RGB = 1;
    public static final int TYPE_INT_ARGB = 2;
    private final Bitmap bitmap;

    public BufferedImage(final int width, final int height, final int type) {
        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        if (type == TYPE_INT_RGB) {
            bitmap.eraseColor(0xff000000);
        }
    }

    /** Around a bitmap that can be changed, in ARGB_8888. */
    public BufferedImage(final Bitmap bitmap) {
        this.bitmap = bitmap;
    }

    public Bitmap bitmap() {
        return bitmap;
    }

    public ColorModel getColorModel() {
        return new ColorModel(bitmap.hasAlpha());
    }

    public int getWidth() {
        return bitmap.getWidth();
    }

    public int getHeight() {
        return bitmap.getHeight();
    }

    public int getRGB(final int x, final int y) {
        return bitmap.getPixel(x, y);
    }

    public int[] getRGB(final int x, final int y, final int w, final int h, final int[] into, final int offset, final int stride) {
        final int[] pixels = into == null ? new int[offset + h * stride] : into;
        bitmap.getPixels(pixels, offset, stride, x, y, w, h);
        return pixels;
    }

    public void setRGB(final int x, final int y, final int w, final int h, final int[] pixels, final int offset, final int stride) {
        bitmap.setPixels(pixels, offset, stride, x, y, w, h);
    }

    /** A copy, where java.awt shares the pixels. Nothing in Forge draws on a part to change the whole. */
    public BufferedImage getSubimage(final int x, final int y, final int w, final int h) {
        return new BufferedImage(Bitmap.createBitmap(bitmap, x, y, w, h));
    }

    public Graphics2D createGraphics() {
        return new Graphics2D(bitmap);
    }
}
