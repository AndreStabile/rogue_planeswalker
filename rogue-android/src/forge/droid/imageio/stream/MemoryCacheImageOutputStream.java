package forge.droid.imageio.stream;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;

public class MemoryCacheImageOutputStream implements Closeable {
    public final OutputStream out;

    public MemoryCacheImageOutputStream(final OutputStream out) {
        this.out = out;
    }

    @Override
    public void close() throws IOException {
        out.flush();
    }
}
