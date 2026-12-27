package forge.droid.imageio;

public class ImageWriteParam {
    public static final int MODE_EXPLICIT = 2;
    float quality = 0.75f;

    public void setCompressionMode(final int mode) {
        // Android is always told the quality
    }

    public void setCompressionQuality(final float value) {
        quality = value;
    }
}
