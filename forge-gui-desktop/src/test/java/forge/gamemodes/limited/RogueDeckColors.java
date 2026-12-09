package forge.gamemodes.limited;

import forge.item.IPaperCard;

/** Test-side access to DeckColors, whose constructors are package-private. */
public final class RogueDeckColors {
    private RogueDeckColors() {
    }

    public static DeckColors of(IPaperCard face) {
        DeckColors colors = new DeckColors();
        colors.colorMask = face.getRules().getColor().getColor();
        colors.chosen = null;
        return colors;
    }
}
