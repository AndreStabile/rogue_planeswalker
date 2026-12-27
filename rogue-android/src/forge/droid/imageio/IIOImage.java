package forge.droid.imageio;

import forge.droid.awt.image.RenderedImage;
import forge.droid.imageio.metadata.IIOMetadata;

import java.util.List;

public class IIOImage {
    final RenderedImage image;

    public IIOImage(final RenderedImage image, final List<?> thumbnails, final IIOMetadata metadata) {
        this.image = image;
    }
}
