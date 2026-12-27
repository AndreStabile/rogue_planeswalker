package forge.gamemodes.rogue;

import java.util.List;

import forge.item.PaperCard;
import forge.model.FModel;

/**
 * The faces on the battle table (26/12/2026): each side is shown with the art of its own card, the
 * player's planeswalker and the opponent's legend, instead of a numbered portrait of the skin.
 */
public final class RogueFaces {
    /** "Make my own path" has no planeswalker card of its own, so it borrows the art its choice shows. */
    static final String OWN_PATH_FACE = "The Eternal Wanderer";

    private RogueFaces() {
    }

    /** The image key of the card whose art is the player's face, or null to keep the skin's portrait. */
    public static String player(final RogueRun run) {
        final String name = run.getCommanderDisplay().name();
        return key(RogueOwnPath.PATH_CARD.equals(name) ? OWN_PATH_FACE : name);
    }

    /** The image key for the opponent: the card its deck is built around, in the printing the deck names. */
    public static String opponent(final String name, final List<PaperCard> commanders) {
        return commanders.isEmpty() ? key(name) : commanders.get(0).getImageKey(false);
    }

    private static String key(final String cardName) {
        final PaperCard card = cardName == null ? null : FModel.getMagicDb().getCommonCards().getCard(cardName);
        return card == null ? null : card.getImageKey(false);
    }
}
