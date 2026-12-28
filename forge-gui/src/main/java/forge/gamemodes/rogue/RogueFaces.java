package forge.gamemodes.rogue;

import java.util.List;

import forge.card.CardDb;
import forge.item.PaperCard;
import forge.model.FModel;

/**
 * The faces on the battle table (26/12/2026): each side is shown with the art of its own card, the
 * player's planeswalker and the opponent's legend, instead of a numbered portrait of the skin.
 */
public final class RogueFaces {
    /**
     * "Make my own path" has no planeswalker card of its own: its character is Fblthp (André, 27/12/2026), in the
     * printing whose art the choice shows (character-art.txt).
     */
    static final String OWN_PATH_FACE = "Fblthp, Knows the Way";
    static final String OWN_PATH_FACE_SET = "FRA";
    static final String OWN_PATH_FACE_NUMBER = "313";

    private RogueFaces() {
    }

    /** The image key of the card whose art is the player's face, or null to keep the skin's portrait. */
    public static String player(final RogueRun run) {
        return key(run.getCommanderDisplay().name());
    }

    /** The card whose art stands for a character, on the map, in the history and in battle, or null when there is none. */
    public static PaperCard card(final String characterCard) {
        if (characterCard == null) {
            return null;
        }
        final CardDb cards = FModel.getMagicDb().getCommonCards();
        if (!RogueOwnPath.PATH_CARD.equals(characterCard)) {
            return cards.getCard(characterCard);
        }
        final PaperCard shown = cards.getCard(OWN_PATH_FACE, OWN_PATH_FACE_SET, OWN_PATH_FACE_NUMBER);
        return shown == null ? cards.getCard(OWN_PATH_FACE) : shown;
    }

    /** The name on the battle table: the character's card, and Fblthp for the own path instead of its internal name. */
    public static String battleName(final String characterCard) {
        return RogueOwnPath.PATH_CARD.equals(characterCard) ? "Fblthp" : characterCard;
    }

    /** A character's name in one word, for big letters: the planeswalker's own type ("Jace"), or the card's name when it has none. */
    public static String shortName(final String characterCard) {
        final PaperCard card = card(characterCard);
        if (card == null || RogueOwnPath.PATH_CARD.equals(characterCard)) {
            return battleName(characterCard);
        }
        final java.util.Iterator<String> types = card.getRules().getType().getSubtypes().iterator();
        if (card.getRules().getType().isPlaneswalker() && types.hasNext()) {
            final String type = types.next();
            // Some types leave out the first name ("Nixilis" for Ob Nixilis)
            final int at = characterCard.indexOf(type);
            return at > 0 && characterCard.lastIndexOf(',', at) < 0 ? characterCard.substring(0, at + type.length()) : type;
        }
        final int comma = characterCard.indexOf(',');
        return comma > 0 ? characterCard.substring(0, comma) : characterCard;
    }

    /** The image key for the opponent: the card its deck is built around, in the printing the deck names. */
    public static String opponent(final String name, final List<PaperCard> commanders) {
        return commanders.isEmpty() ? key(name) : commanders.get(0).getImageKey(false);
    }

    private static String key(final String cardName) {
        final PaperCard card = card(cardName);
        return card == null ? null : card.getImageKey(false);
    }
}
