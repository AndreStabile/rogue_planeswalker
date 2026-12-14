package forge.view.arcane;

/**
 * The fanned hand of Rogue Planeswalker (14/12/2026): the cards of a one-row hand tilt out from the
 * middle and dip a little towards the ends, like a hand of cards held open. The card under the mouse
 * stands upright and level, so it is easy to read. Pure math, so it can be tested without a screen.
 */
public final class HandFan {
    /** Tilt of the outermost cards, in degrees. */
    public static final double MAX_ANGLE_DEGREES = 6;
    /** How far the outermost cards dip, as a share of the card height. */
    public static final double MAX_DIP = 0.07;
    /** From this many cards on, the ends reach the full tilt and dip; fewer cards open less. */
    public static final int FULL_FAN_CARDS = 7;

    private HandFan() {
    }

    /** Position of card index in a hand of count cards, from -1 (left end) to 1 (right end); 0 in the middle. */
    static double position(int index, int count) {
        if (count <= 1) {
            return 0;
        }
        double t = (2.0 * index) / (count - 1) - 1;
        double spread = Math.min(1.0, (count - 1) / (double) (FULL_FAN_CARDS - 1));
        return t * spread;
    }

    /** Tilt in radians: negative to the left, positive to the right. */
    public static double angle(int index, int count) {
        return Math.toRadians(MAX_ANGLE_DEGREES * position(index, count));
    }

    /** Pixels the card goes down: none in the middle, most at the ends (a curve, not a straight line). */
    public static int dip(int index, int count, int cardHeight) {
        double t = position(index, count);
        return (int) Math.round(MAX_DIP * cardHeight * t * t);
    }
}
