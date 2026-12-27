package forge.web.rogue;

import forge.card.MagicColor;
import forge.gamemodes.rogue.RogueStandard;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import forge.model.FModel;
import forge.util.Localizer;
import forge.web.protocol.ToBrowser.RogueBanner;
import forge.web.protocol.ToBrowser.RogueLocked;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** The Art Cards the desktop version shows, read from the same lists. The browser loads the pictures from Scryfall itself,
 *  so the server keeps no copies. Only Art Cards whose art lies sideways go on the banner, as André asked for the home screen. */
final class ArtCards {
    private static final Path BRAND = Path.of(ForgeConstants.RES_DIR, "rogue", "ui", "brand");
    private static Map<String, String[]> characters;
    private static List<String[]> banners;
    private static List<RogueLocked> locked;

    private ArtCards() {
    }

    /** The planeswalker's Art Card as picture, Art Card name and artist, or null when the list has none for that card. */
    static synchronized String[] character(final String cardName) {
        if (characters == null) {
            characters = new HashMap<>();
            // carta do personagem|set|número|nome da Art Card|artista|imagem|giro|centro
            for (final String[] p : rows("character-art.txt", 6)) {
                if (p[5].startsWith("https://")) {
                    characters.put(p[0], new String[] {p[5], p[3], p[4]});
                }
            }
        }
        return characters.get(cardName);
    }

    /** The line under the character: an Art Card says so, a card's own art names only the card. */
    static String credit(final String[] art) {
        return Localizer.getInstance().getMessage(art[0].contains("/art_crop/") ? "lblRogueCardArtCredit" : "lblRogueHubArtCredit", art[1], art[2]);
    }

    /** The recurring planeswalkers without a deck in the mode, in the list's order. A card the database lacks is left out. */
    static synchronized List<RogueLocked> locked() {
        if (locked == null) {
            final List<RogueLocked> found = new ArrayList<>();
            // nome curto|carta|set|número|artista|imagem|centro
            for (final String[] p : rows("locked-walkers.txt", 7)) {
                PaperCard card = FModel.getMagicDb().getCommonCards().getCard(p[1], p[2].toUpperCase(Locale.ROOT), p[3]);
                if (card == null) {
                    card = FModel.getMagicDb().getCommonCards().getCard(p[1]);
                }
                if (card != null && p[5].startsWith("https://")) {
                    found.add(new RogueLocked(p[0], RogueStandard.displayName(p[1]), colors(card), card.getImageKey(false), p[5],
                            credit(new String[] {p[5], p[1], p[4]}), Math.round(100 * Float.parseFloat(p[6].trim()))));
                }
            }
            locked = List.copyOf(found);
        }
        return locked;
    }

    /** A planeswalker's own colors, in WUBRG order. */
    static String colors(final PaperCard card) {
        final StringBuilder colors = new StringBuilder();
        for (final byte color : MagicColor.WUBRG) {
            if (card.getRules().getColor().hasAnyColor(color)) {
                colors.append(MagicColor.toShortString(color));
            }
        }
        return colors.toString();
    }

    /** A random banner Art Card, or null when the list cannot be read. */
    static synchronized RogueBanner banner(final Random random) {
        if (banners == null) {
            banners = new ArrayList<>();
            // set|número|nome|artista|imagem|giro anti-horário que deixa a arte em pé
            for (final String[] p : rows("art-cards.txt", 6)) {
                final int turn = Integer.parseInt(p[5].trim());
                if (p[4].startsWith("https://") && (turn == 90 || turn == 270)) {
                    banners.add(p);
                }
            }
        }
        if (banners.isEmpty()) {
            return null;
        }
        final String[] p = banners.get(random.nextInt(banners.size()));
        return new RogueBanner(p[4], Integer.parseInt(p[5].trim()), Localizer.getInstance().getMessage("lblRogueHubArtCredit", p[2], p[3]));
    }

    private static List<String[]> rows(final String file, final int columns) {
        final List<String[]> rows = new ArrayList<>();
        try {
            for (final String line : Files.readAllLines(BRAND.resolve(file), StandardCharsets.UTF_8)) {
                final String[] p = line.split("\\|");
                if (!line.startsWith("#") && p.length >= columns) {
                    rows.add(p);
                }
            }
        } catch (final IOException e) {
            // Without the list the page shows the planeswalkers' cards, as before
        }
        return rows;
    }
}
