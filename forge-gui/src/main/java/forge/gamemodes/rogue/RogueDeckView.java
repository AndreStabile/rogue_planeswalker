package forge.gamemodes.rogue;

import forge.card.CardType;
import forge.card.ICardFace;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.item.PaperCard;
import forge.model.FModel;
import forge.util.CardTranslation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * How a run's deck is shown (André, 26/12/2026, after the deck view of NeoForge's Ascent mode, GPLv3,
 * AdrianLopez98/NeoForge, AscentDecks and AscentDeckScreen): the three numbers that decide what a deck lacks
 * (cards, lands, average cost), how many of each type, the cards in groups by cost or by type, and another
 * art for a card, which changes only its picture.
 */
public final class RogueDeckView {

    private RogueDeckView() { }

    /** Whether the deck shows in type groups rather than cost groups: one choice for every place it shows. */
    private static volatile boolean byType;

    public static boolean byType() {
        return byType;
    }

    public static void setByType(boolean value) {
        byType = value;
    }

    /** The type groups, in reading order; a card falls in the first that fits it. */
    public enum Group { CREATURES, SPELLS, ARTIFACTS, ENCHANTMENTS, PLANESWALKERS, BATTLES, LANDS, OTHER }

    /** Its type group: an artifact creature is a creature, an artifact land a land. */
    public static Group groupOf(PaperCard card) {
        if (card == null || card.getRules() == null) {
            return Group.OTHER;
        }
        CardType type = card.getRules().getType();
        if (type.isLand()) return Group.LANDS;
        if (type.isCreature()) return Group.CREATURES;
        if (type.isPlaneswalker()) return Group.PLANESWALKERS;
        if (type.isBattle()) return Group.BATTLES;
        if (type.isInstant() || type.isSorcery()) return Group.SPELLS;
        if (type.isArtifact()) return Group.ARTIFACTS;
        if (type.isEnchantment()) return Group.ENCHANTMENTS;
        return Group.OTHER;
    }

    /** Everything a search in the deck editor reads on a card, in English and in the game's language: its name, type and
     *  rules text, both faces, folded as {@link #fold} folds what the player types. */
    public static String searchText(PaperCard card) {
        StringBuilder text = new StringBuilder(card.getName());
        for (ICardFace face : card.getRules().getAllFaces()) {
            text.append(' ').append(face.getName()).append(' ').append(face.getType()).append(' ').append(face.getOracleText())
                .append(' ').append(CardTranslation.getTranslatedName(face.getName()))
                .append(' ').append(CardTranslation.getTranslatedType(face.getName(), ""))
                .append(' ').append(CardTranslation.getTranslatedOracle(face.getName()));
        }
        // The rules text writes its line breaks as the two characters \\n
        String found = fold(text.toString().replace("\\n", " "));
        if (!"pt-BR".equals(CardTranslation.getLanguageSelected())) {
            return found;
        }
        StringBuilder both = new StringBuilder(found);
        PORTUGUESE.forEach((english, portuguese) -> {
            if (Pattern.compile("\\b" + english).matcher(found).find()) {
                both.append(' ').append(fold(portuguese));
            }
        });
        return both.toString();
    }

    /** The newest cards have no Portuguese text yet, so the words a player looks for are found through the English ones. */
    private static final Map<String, String> PORTUGUESE = Map.ofEntries(
        Map.entry("flying", "voar"), Map.entry("haste", "ímpeto"), Map.entry("trample", "atropelar"),
        Map.entry("deathtouch", "toque mortífero"), Map.entry("lifelink", "vínculo com a vida"),
        Map.entry("vigilance", "vigilância"), Map.entry("reach", "alcance"), Map.entry("menace", "ameaçar"),
        Map.entry("first strike", "iniciativa"), Map.entry("double strike", "golpe duplo"),
        Map.entry("hexproof", "resistência a magia"), Map.entry("indestructible", "indestrutível"),
        Map.entry("flash", "lampejo"), Map.entry("ward", "salvaguarda"), Map.entry("defender", "defensor"),
        Map.entry("scry", "vidência"), Map.entry("token", "ficha"), Map.entry("counter", "marcador"),
        Map.entry("graveyard", "cemitério"), Map.entry("library", "grimório"), Map.entry("destroy", "destruir destrua"),
        Map.entry("exile", "exilar exile"), Map.entry("sacrifice", "sacrificar sacrifique"),
        Map.entry("discard", "descartar descarte"), Map.entry("draw", "comprar compre"), Map.entry("damage", "dano"),
        Map.entry("creature", "criatura"), Map.entry("artifact", "artefato"), Map.entry("enchantment", "encantamento"),
        Map.entry("instant", "mágica instantânea"), Map.entry("sorcery", "feitiço"), Map.entry("land", "terreno"),
        Map.entry("legendary", "lendária lendário"), Map.entry("equipment", "equipamento"));

    /** Lower case without accents, so that "cemiterio" finds "Cemitério". */
    public static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("\\s+", " ")
            .toLowerCase(java.util.Locale.ROOT).trim();
    }

    public static String groupName(Group group) {
        return RogueStandard.message("lblRogueStdDeckGroup" + group.name().charAt(0)
            + group.name().substring(1).toLowerCase(java.util.Locale.ROOT));
    }

    private static boolean isLand(PaperCard c) {
        return c.getRules() != null && c.getRules().getType().isLand();
    }

    private static int cost(PaperCard c) {
        return c.getRules() == null ? 0 : c.getRules().getManaCost().getCMC();
    }

    /** Dearest first and lands last: what a player comes to take out is usually at the top. */
    private static final Comparator<PaperCard> BY_COST = Comparator
        .comparing(RogueDeckView::isLand)
        .thenComparing(Comparator.comparingInt(RogueDeckView::cost).reversed())
        .thenComparing(PaperCard::getName);

    /** Every copy in the main deck, in the chosen order (by type: in groups, dearest first in each). */
    public static List<PaperCard> sorted(Deck deck, boolean byType) {
        List<PaperCard> out = new ArrayList<>();
        if (deck == null) {
            return out;
        }
        for (Map.Entry<PaperCard, Integer> e : deck.getMain()) {
            for (int i = 0; i < e.getValue(); i++) {
                out.add(e.getKey());
            }
        }
        out.sort(byType ? Comparator.comparing(RogueDeckView::groupOf).thenComparing(BY_COST) : BY_COST);
        return out;
    }

    /** The heading of the group a card goes in: its type, or its cost with the lands apart. */
    public static String header(PaperCard card, boolean byType) {
        if (byType || isLand(card)) {
            return groupName(groupOf(card));
        }
        return RogueStandard.message("lblRogueStdDeckCostGroup", cost(card));
    }

    /** "30 cards · 13 lands · average cost 2.4" (the average leaves the lands out). */
    public static String stats(List<PaperCard> cards) {
        int lands = 0;
        int spells = 0;
        int total = 0;
        for (PaperCard c : cards) {
            if (isLand(c)) {
                lands++;
            } else {
                spells++;
                total += cost(c);
            }
        }
        String average = String.format(java.util.Locale.ROOT, "%.1f", spells == 0 ? 0.0 : total / (double) spells);
        return RogueStandard.message("lblRogueStdDeckStats", cards.size(), lands, average);
    }

    /** How many of each type, leaving out the types it has none of: "Creatures 12 · Spells 5 · Lands 13". */
    public static String typeLine(List<PaperCard> cards) {
        Map<Group, Integer> counts = new EnumMap<>(Group.class);
        for (PaperCard c : cards) {
            counts.merge(groupOf(c), 1, Integer::sum);
        }
        return counts.entrySet().stream().map(e -> groupName(e.getKey()) + " " + e.getValue())
            .collect(Collectors.joining("  ·  "));
    }

    /** Every printing of the card, by set and number: the arts it can take. */
    public static List<PaperCard> printingsOf(PaperCard card) {
        if (card == null) {
            return List.of();
        }
        List<PaperCard> all = new ArrayList<>(FModel.getMagicDb().getCommonCards().getAllCards(card.getName()));
        all.sort(Comparator.comparing(PaperCard::getEdition).thenComparing(PaperCard::getCollectorNumber));
        return all;
    }

    /**
     * Gives up to that many copies of a card another printing of the same card. Only the picture changes: the
     * name, and so the card, stays. Returns how many copies changed.
     */
    public static int switchPrinting(Deck deck, PaperCard from, PaperCard to, int copies) {
        if (deck == null || from == null || to == null || copies <= 0 || !from.getName().equals(to.getName())
                || from.equals(to)) {
            return 0;
        }
        CardPool main = deck.getMain();
        int n = Math.min(copies, main.count(from));
        if (n > 0) {
            main.remove(from, n);
            main.add(to, n);
        }
        return n;
    }

    /** Another art for copies of a card in the run's deck, saved with the run. */
    public static int switchPrinting(RogueRun run, PaperCard from, PaperCard to, int copies) {
        int changed = run == null ? 0 : switchPrinting(run.getCurrentDeck(), from, to, copies);
        if (changed > 0) {
            RogueIO.saveRun(run);
        }
        return changed;
    }

    // --- The deck editor after NeoForge's Quest editor (André, 26/12/2026) -------------------------------------

    /** Columns of the mana curve: costs 0 to 6, and 7 or more. Lands do not count. */
    public static final int CURVE_SLOTS = 8;

    public static int[] manaCurve(List<PaperCard> cards) {
        int[] curve = new int[CURVE_SLOTS];
        for (PaperCard c : cards) {
            if (!isLand(c)) {
                curve[Math.min(CURVE_SLOTS - 1, cost(c))]++;
            }
        }
        return curve;
    }

    /** The symbols of its mana cost, as the editor's round pips: the generic number first, then each colored one
     *  ("W", "U", "B", "R", "G", "C", or a hybrid such as "W/U"). */
    public static List<String> pips(PaperCard card) {
        List<String> out = new ArrayList<>();
        if (card == null || card.getRules() == null || card.getRules().getManaCost() == null) {
            return out;
        }
        forge.card.mana.ManaCost mana = card.getRules().getManaCost();
        if (mana.getGenericCost() > 0) {
            out.add(String.valueOf(mana.getGenericCost()));
        }
        for (forge.card.mana.ManaCostShard shard : mana) {
            if (shard != forge.card.mana.ManaCostShard.GENERIC) {
                out.add(shard.toShortString());
            }
        }
        return out;
    }

    /** Its colors as one-letter codes in WUBRG order, or "C" for a colorless card: the editor's color filter. */
    public static String colorsOf(PaperCard card) {
        if (card == null || card.getRules() == null) {
            return "C";
        }
        forge.card.ColorSet colors = card.getRules().getColor();
        StringBuilder sb = new StringBuilder();
        if (colors.hasWhite()) sb.append('W');
        if (colors.hasBlue()) sb.append('U');
        if (colors.hasBlack()) sb.append('B');
        if (colors.hasRed()) sb.append('R');
        if (colors.hasGreen()) sb.append('G');
        return sb.length() == 0 ? "C" : sb.toString();
    }

    private static final String[] BASIC_NAMES = {"Plains", "Island", "Swamp", "Mountain", "Forest"};
    private static final String WUBRG = "WUBRG";

    /**
     * The basic lands that bring the deck up to the next battle's minimum, as NeoForge's "Complete" button: split
     * by the colored symbols of the deck's other cards. Empty when the deck already has enough.
     */
    public static List<Map.Entry<PaperCard, Integer>> basicsToComplete(RogueRun run) {
        List<Map.Entry<PaperCard, Integer>> out = new ArrayList<>();
        if (run == null || run.getCurrentDeck() == null) {
            return out;
        }
        int missing = RogueStandard.minimumDeckSize(run, run.getCurrentBattleNumber())
            - RogueStandard.countMain(run.getCurrentDeck());
        if (missing <= 0) {
            return out;
        }
        Map<String, PaperCard> basics = new java.util.LinkedHashMap<>();
        for (PaperCard land : run.basicLands()) {
            basics.putIfAbsent(land.getName(), land);
        }
        int[] symbols = new int[5];
        for (PaperCard c : run.getCurrentDeck().getMain().toFlatList()) {
            if (isLand(c)) continue;
            for (String pip : pips(c)) {
                for (char ch : pip.toCharArray()) {
                    int i = WUBRG.indexOf(ch);
                    if (i >= 0) symbols[i]++;
                }
            }
        }
        int total = 0;
        for (int i = 0; i < 5; i++) {
            if (!basics.containsKey(BASIC_NAMES[i])) symbols[i] = 0;
            total += symbols[i];
        }
        if (total == 0) {
            // no colored symbol: the first basic land there is
            if (!basics.isEmpty()) out.add(Map.entry(basics.values().iterator().next(), missing));
            return out;
        }
        // the largest share first, so rounding leaves the main color the extra land
        int[] give = new int[5];
        int given = 0;
        for (int i = 0; i < 5; i++) {
            give[i] = missing * symbols[i] / total;
            given += give[i];
        }
        while (given < missing) {
            int best = 0;
            for (int i = 1; i < 5; i++) if (symbols[i] > symbols[best]) best = i;
            give[best]++;
            given++;
        }
        for (int i = 0; i < 5; i++) {
            if (give[i] > 0) out.add(Map.entry(basics.get(BASIC_NAMES[i]), give[i]));
        }
        return out;
    }
}
