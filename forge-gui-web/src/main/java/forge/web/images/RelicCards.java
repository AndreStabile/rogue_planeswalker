package forge.web.images;

import forge.ImageKeys;
import forge.gamemodes.rogue.RogueRelicArt;
import forge.gamemodes.rogue.awt.RelicCardPainter;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.util.ImageUtil;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

/**
 * The pictures of Rogue Planeswalker relics for the browser. A relic is a custom card with no picture, so the server
 * draws its card with RelicCardPainter, as desktop does, and keeps it beside the relic's art.
 */
public final class RelicCards {
    private RelicCards() {
    }

    /** The relic a card picture key shows ("c:Rogue Relic - Serra's Aegis|???|1"), or null when it is no relic with art. */
    public static String relicId(final String imageKey) {
        if (imageKey == null || !imageKey.startsWith(ImageKeys.CARD_PREFIX) || !ImageFiles.safeKey(imageKey)) {
            return null;
        }
        if (imageKey.endsWith(ImageKeys.BACKFACE_POSTFIX)) {
            return null;
        }
        final PaperCard card = ImageUtil.getPaperCardFromImageKey(imageKey);
        return card == null ? null : RogueRelicArt.relicIdOfCard(card.getName());
    }

    /** The relic's art alone, as a sleeve or a command zone plaque shows it, or null before it is downloaded. */
    public static File art(final String relicId) {
        return RogueRelicArt.cached(relicId);
    }

    /** The relic's whole card, drawn once its art is downloaded, or null before. */
    public static File card(final String relicId) {
        final File art = RogueRelicArt.cached(relicId);
        if (art == null) {
            return null;
        }
        final String language = FModel.getPreferences().getPref(FPref.UI_LANGUAGE);
        final File card = new File(art.getParentFile(), "card-" + relicId + "-" + language + "-v" + RelicCardPainter.VERSION + ".jpg");
        if (card.isFile() && card.length() > 0 && card.lastModified() >= art.lastModified()) {
            return card;
        }
        try {
            final BufferedImage drawn = draw(relicId, ImageIO.read(art));
            final File part = new File(card.getPath() + ".part");
            if (drawn == null || !ImageIO.write(drawn, "jpg", part) || !part.renameTo(card) && !(card.delete() && part.renameTo(card))) {
                part.delete();
                return null;
            }
            return card;
        } catch (final IOException | RuntimeException ex) {
            return null;
        }
    }

    /** The relic's card around its art, on a dark ground, since a JPEG has no transparent corners. */
    public static BufferedImage draw(final String relicId, final BufferedImage art) {
        if (art == null) {
            return null;
        }
        final BufferedImage card = new BufferedImage(RelicCardPainter.W, RelicCardPainter.H, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = card.createGraphics();
        g.drawImage(RelicCardPainter.draw(relicId, art, 1), 0, 0, new Color(0x0d0b09), null);
        g.dispose();
        return card;
    }
}
