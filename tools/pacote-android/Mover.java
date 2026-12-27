import com.android.tools.r8.origin.Origin;
import com.android.tools.r8.relocator.Relocator;
import com.android.tools.r8.relocator.RelocatorCommand;

/** Rewrites Forge's uses of java.awt and javax.imageio, which phones lack, to the app's own versions of them. */
public final class Mover {
    public static void main(final String[] args) throws Exception {
        Relocator.run(RelocatorCommand.parse(args, Origin.unknown()).build());
    }
}
