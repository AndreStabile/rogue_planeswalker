package forge.droid.imageio;

import android.graphics.Bitmap;
import forge.droid.awt.image.BufferedImage;
import forge.droid.imageio.metadata.IIOMetadata;
import forge.droid.imageio.stream.MemoryCacheImageOutputStream;

import java.io.IOException;

/** Writes JPEG files, the one format Forge asks a writer for. */
public class ImageWriter {
    private MemoryCacheImageOutputStream output;

    public ImageWriteParam getDefaultWriteParam() {
        return new ImageWriteParam();
    }

    public void setOutput(final Object stream) {
        output = (MemoryCacheImageOutputStream) stream;
    }

    public void write(final IIOMetadata metadata, final IIOImage image, final ImageWriteParam param) throws IOException {
        if (!((BufferedImage) image.image).bitmap().compress(Bitmap.CompressFormat.JPEG, Math.round(param.quality * 100), output.out)) {
            throw new IOException("Could not write the picture");
        }
    }

    public void dispose() {
        output = null;
    }
}
