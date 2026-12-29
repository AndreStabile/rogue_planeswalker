package forge.web.rogue;

import forge.card.ColorSet;
import forge.card.MagicColor;
import forge.localinstance.properties.ForgeConstants;
import forge.util.Localizer;
import forge.web.protocol.ToBrowser.RogueBanner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The Art Cards the desktop version shows, read from the same lists. The browser loads the pictures from Scryfall itself,
 *  so the server keeps no copies. Only Art Cards whose art lies sideways go on the banner, as André asked for the home screen. */
final class ArtCards {
    private static final Path BRAND = Path.of(ForgeConstants.RES_DIR, "rogue", "ui", "brand");
    private static Map<String, String[]> characters;
    private static Map<String, String[]> freed;
    private static List<String[]> banners;
    private static final Map<String, Integer> focuses = new HashMap<>();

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
                    if (p.length > 7 && p[5].contains("/art_crop/")) {
                        focuses.put(p[0], Math.round(100 * Float.parseFloat(p[7].trim())));
                    }
                }
            }
        }
        return characters.get(cardName);
    }

    /** The Art Card on the screen of a freed planeswalker, as in character, and last how far down the cut stands on a wide screen, in
     *  percent. Null when the planeswalker has no Art Card for it, and that screen then shows the art of the choice. */
    static synchronized String[] freed(final String cardName) {
        if (freed == null) {
            freed = new HashMap<>();
            for (final String[] p : rows("freed-art.txt", 8)) {
                freed.put(p[0], new String[] {p[5], p[3], p[4], Integer.toString(Math.round(100 * Float.parseFloat(p[7].trim())))});
            }
        }
        return freed.get(cardName);
    }

    /** The line under the character: an Art Card says so, a card's own art names only the card. */
    static String credit(final String[] art) {
        return Localizer.getInstance().getMessage(art[0].contains("/art_crop/") ? "lblRogueCardArtCredit" : "lblRogueHubArtCredit", art[1], art[2]);
    }

    /** Where the planeswalker stands in its picture, in percent from the left edge, or null when the list does not say. */
    static Integer focus(final String cardName) {
        character(cardName);
        return focuses.get(cardName);
    }

    /** Colors as letters, in WUBRG order. */
    static String colors(final ColorSet cardColors) {
        final StringBuilder colors = new StringBuilder();
        for (final byte color : MagicColor.WUBRG) {
            if (cardColors.hasAnyColor(color)) {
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
