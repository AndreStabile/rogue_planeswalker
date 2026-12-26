package forge.gamemodes.rogue;

import forge.card.CardType;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.item.PaperCard;
import forge.model.FModel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
}
