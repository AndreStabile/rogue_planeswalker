package forge.droid.imageio;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import forge.droid.awt.image.BufferedImage;
import forge.droid.awt.image.RenderedImage;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Iterator;

public final class ImageIO {
    private ImageIO() {
    }

    /** The picture, or null when the file holds none that Android reads. */
    public static BufferedImage read(final File file) throws IOException {
        if (!file.isFile()) {
            throw new IOException("Can't read input file! " + file);
        }
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inMutable = true;
        options.inScaled = false;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        final Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        return bitmap == null ? null : new BufferedImage(bitmap);
    }

    public static boolean write(final RenderedImage image, final String format, final OutputStream out) throws IOException {
        return ((BufferedImage) image).bitmap().compress("png".equals(format) ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 90, out);
    }

    public static boolean write(final RenderedImage image, final String format, final File file) throws IOException {
        try (OutputStream out = Files.newOutputStream(file.toPath())) {
            return write(image, format, out);
        }
    }

    public static Iterator<ImageWriter> getImageWritersByFormatName(final String format) {
        return Collections.singletonList(new ImageWriter()).iterator();
    }
}
