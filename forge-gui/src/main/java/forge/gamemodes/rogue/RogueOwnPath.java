package forge.gamemodes.rogue;

import forge.card.CardRarity;
import forge.card.CardRules;
import forge.card.CardType;
import forge.card.ICardFace;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.keyword.Keyword;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Make my own path" (André, 26/12/2026): the sixth choice on the character page, after NeoForge's themed
 * Standard starting deck (AscentDeckTheme). The player picks a creature type, a mechanic or a play style, and
 * one or two colors (or lets them come out), and gets a 30-card deck of that theme from the mode's Standard
 * cards, with a random relic.
 *
 * <p>As in NeoForge, the theme list comes from the cards: every legal card is read once and noted for the creature
 * types it is or names, the keywords and ability words it has, and a dozen play styles. A theme is offered when it
 * has {@link #MIN_CARDS} different commons or uncommons for the deck. The deck is a beginner's one on purpose
 * (only commons and uncommons, nothing above 5 mana): {@link #THEMED} of its 18 spells follow the theme, the rest
 * are creatures of its colors, and 12 basic lands.
 *
 * <p>The character is a placeholder card ({@link #PATH_CARD}) that stands where a planeswalker would and never
 * enters a match or counts as a card of the deck.
 */
public final class RogueOwnPath {

    /** The kinds of theme, in the page's order. */
    public enum Kind { TRIBE, MECHANIC, STYLE }

    /** A theme the player can pick: its id, kind, how it shows, and its cards for a starting deck. */
    public record Theme(String id, Kind kind, String label, List<PaperCard> cards) {
        /** Whether a search finds it, by its label or id, without accents or case. */
        public boolean matches(String search) {
            String q = fold(search == null ? "" : search.trim());
            return q.isEmpty() || fold(label).contains(q) || fold(id).contains(q);
        }
    }

    /** The placeholder card that stands for the character. */
    public static final String PATH_CARD = "Rogue Path - Your Own Path";

    /** The theme cards a theme needs (two copies of each make the themed part of the deck). */
    public static final int MIN_CARDS = 6;
    /** And the theme copies a deck in the chosen colors must be able to hold. */
    static final int MIN_COPIES = 10;
    /** How many of the 18 spells follow the theme. */
    public static final int THEMED = 12;
    public static final int SPELLS = 18;
    public static final int LANDS = 12;
    private static final int MAX_COPIES = 2;
    private static final int MAX_CMC = 5;
    /** How many spells of each cost (0-1, 2, 3, 4, 5) fit, so that the deck can be played. */
    private static final int[] CURVE = {4, 6, 4, 3, 2};
    /** And how many theme cards may be noncreatures, in a tribe and in the rest. */
    private static final int TRIBE_SPELLS = 3;
    private static final int OTHER_SPELLS = 6;

    private static final String KEYWORD = "kw:";
    private static final String STYLE = "style:";
    private static final String WUBRG = "WUBRG";

    /** Keywords that do not say what a deck is about. */
    private static final Set<String> NOT_THEMES = Set.of("Enchant", "Equip", "Protection", "Partner", "Devoid", "Chapter",
        "Start your engines", "TypeCycling", "Choose a Background", "Nightbound", "Daybound", "Reach", "Vigilance",
        "Flash", "Defender", "Trample", "Haste");
    /** Action words the engine has no keyword for, as they appear in the text. */
    private static final String[] ACTIONS = {"proliferate", "scry", "surveil", "explore", "connive", "investigate",
        "discover", "adapt", "amass", "manifest", "venture", "populate", "bolster", "incubate", "fight", "forage",
        "offspring", "gift", "expend", "harness", "exhaust", "endure", "mobilize", "behold", "airbend", "earthbend",
        "firebend", "waterbend"};
    /** "Landfall —", "Raid —" at the start of a line. */
    private static final Pattern ABILITY_WORD = Pattern.compile("(?m)^([A-Z][a-z]+(?: [a-z]+)?) —");
    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z'-]*");

    /** The play styles, with the text that marks a card of each (lower case). */
    private static final Map<String, Pattern> STYLES = new LinkedHashMap<>();
    static {
        STYLES.put("artifacts", Pattern.compile("artifacts? you control|artifact spell|another artifact|\\bimprovise\\b"));
        STYLES.put("enchantments", Pattern.compile("enchantments? you control|\\bconstellation\\b|enchantment spell|another enchantment"));
        STYLES.put("equipment", Pattern.compile("\\bequipment\\b|\\bequipped\\b"));
        STYLES.put("tokens", Pattern.compile("create[sd]? (?:a|an|one|two|three|x|that many) .*token|\\bpopulate\\b"));
        STYLES.put("counters", Pattern.compile("\\+1/\\+1 counters?|\\bproliferate\\b"));
        STYLES.put("graveyard", Pattern.compile("from your graveyard|cards? in your graveyard|\\bdelirium\\b|\\bthreshold\\b"
            + "|\\bflashback\\b|\\bescape\\b|\\bunearth\\b|\\bdescend\\b|\\bsurveil\\b"));
        STYLES.put("lifegain", Pattern.compile("you gain (?:\\d+|x|that much) life|whenever you gain life|\\blifelink\\b"));
        STYLES.put("sacrifice", Pattern.compile("sacrifice (?:a|an|another) (?:creature|artifact|permanent)|whenever .* dies"));
        STYLES.put("spells", Pattern.compile("\\bprowess\\b|noncreature spell|instant (?:or|and) sorcery|instant and/or sorcery"));
        STYLES.put("landfall", Pattern.compile("\\blandfall\\b|whenever a land you control enters"));
        STYLES.put("mill", Pattern.compile("\\bmills?\\b"));
        STYLES.put("treasure", Pattern.compile("\\btreasure\\b"));
    }

    private static volatile Map<String, Theme> index;

    private RogueOwnPath() {
    }

    // --------------------------------------------------------------------------------------------
    //  The index: what each card is about
    // --------------------------------------------------------------------------------------------

    /** Every theme with enough cards for a deck, by id. Reads the mode's cards the first time (about a second). */
    public static Map<String, Theme> themes() {
        Map<String, Theme> loaded = index;
        if (loaded == null) {
            synchronized (RogueOwnPath.class) {
                loaded = index;
                if (loaded == null) {
                    loaded = build(RogueStandard.singlesPool());
                    index = loaded;
                }
            }
        }
        return loaded;
    }

    static Map<String, Theme> build(List<PaperCard> pool) {
        Map<String, String> typeWords = new HashMap<>();
        for (String t : CardType.getAllCreatureTypes()) {
            typeWords.put(t, t);
            typeWords.put(t + "s", t);
            String plural = CardType.getPluralType(t);
            if (plural != null) {
                typeWords.put(plural, t);
            }
        }
        Map<String, String> keywordWords = new HashMap<>();
        Map<String, String> phrases = new LinkedHashMap<>();
        for (Keyword k : Keyword.values()) {
            String name = k.toString();
            if (name == null || name.isEmpty() || NOT_THEMES.contains(name)) {
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.indexOf(' ') < 0) {
                keywordWords.put(lower, name);
            } else {
                phrases.put(lower, name);
            }
        }
        for (String a : ACTIONS) {
            String name = Character.toUpperCase(a.charAt(0)) + a.substring(1);
            keywordWords.put(a, name);
            keywordWords.put(a + "s", name);
        }
        Map<String, Set<PaperCard>> found = new LinkedHashMap<>();
        List<PaperCard> cards = new ArrayList<>(pool);
        cards.sort(Comparator.comparing(PaperCard::getName));
        Set<String> ids = new HashSet<>();
        for (PaperCard c : cards) {
            CardRules rules = c.getRules();
            if (rules == null || rules.getType().isLand() || !playable(c)) {
                continue;
            }
            ids.clear();
            CardType type = rules.getType();
            String text = rules.getOracleText() == null ? "" : rules.getOracleText().replace("\\n", "\n");
            String lower = text.toLowerCase(Locale.ROOT);
            if (!type.hasAllCreatureTypes()) {
                for (String t : type.getCreatureTypes()) {
                    ids.add(t);
                }
            }
            addKeywords(rules.getMainPart(), keywordWords, phrases, ids);
            addKeywords(rules.getOtherPart(), keywordWords, phrases, ids);
            Matcher words = WORD.matcher(text);
            while (words.find()) {
                String w = words.group();
                // types are capitalised, mechanics are not: "Storm Crow deals..." is not the mechanic Storm
                String hit = Character.isUpperCase(w.charAt(0)) ? typeWords.get(w) : null;
                if (hit != null && !w.equals(c.getName())) {
                    ids.add(hit);
                }
                String kw = keywordWords.get(w);
                if (kw != null) {
                    ids.add(KEYWORD + kw);
                }
            }
            for (Map.Entry<String, String> p : phrases.entrySet()) {
                if (lower.contains(p.getKey())) {
                    ids.add(KEYWORD + p.getValue());
                }
            }
            Matcher ability = ABILITY_WORD.matcher(text);
            while (ability.find()) {
                String word = ability.group(1);
                if (!word.startsWith("Choose") && !word.startsWith("Equip")) {
                    ids.add(KEYWORD + word);
                }
            }
            for (Map.Entry<String, Pattern> s : STYLES.entrySet()) {
                boolean is = s.getKey().equals("artifacts") && type.isArtifact()
                    || s.getKey().equals("enchantments") && type.isEnchantment()
                    || s.getKey().equals("equipment") && type.hasSubtype("Equipment")
                    || s.getValue().matcher(lower).find();
                if (is) {
                    ids.add(STYLE + s.getKey());
                }
            }
            for (String id : ids) {
                found.computeIfAbsent(id, k -> new java.util.LinkedHashSet<>()).add(c);
            }
        }
        Map<String, Theme> out = new LinkedHashMap<>();
        for (Map.Entry<String, Set<PaperCard>> e : found.entrySet()) {
            if (e.getValue().size() < MIN_CARDS) {
                continue;
            }
            String id = e.getKey();
            Kind kind = id.startsWith(STYLE) ? Kind.STYLE : id.startsWith(KEYWORD) ? Kind.MECHANIC : Kind.TRIBE;
            String raw = kind == Kind.STYLE ? id.substring(STYLE.length()) : kind == Kind.MECHANIC ? id.substring(KEYWORD.length()) : id;
            out.put(id, new Theme(id, kind, raw, List.copyOf(e.getValue())));
        }
        return Collections.unmodifiableMap(out);
    }

    /** A card a starting deck may hold: a common or uncommon nonland of 5 mana or less that the AI can play. */
    static boolean playable(PaperCard c) {
        CardRules rules = c.getRules();
        CardRarity r = c.getRarity();
        return (r == CardRarity.Common || r == CardRarity.Uncommon) && rules.getManaCost().getCMC() <= MAX_CMC
            && !rules.getAiHints().getRemAIDecks() && !rules.getType().isLand();
    }

    private static void addKeywords(ICardFace face, Map<String, String> words, Map<String, String> phrases, Set<String> ids) {
        if (face == null || face.getKeywords() == null) {
            return;
        }
        for (String k : face.getKeywords()) {
            int colon = k.indexOf(':');
            String name = (colon < 0 ? k : k.substring(0, colon)).toLowerCase(Locale.ROOT);
            String hit = words.getOrDefault(name, phrases.get(name));
            if (hit == null && name.indexOf(' ') > 0) {
                hit = words.get(name.substring(0, name.indexOf(' ')));
            }
            if (hit != null) {
                ids.add(KEYWORD + hit);
            }
        }
    }

    // --------------------------------------------------------------------------------------------
    //  What can be picked
    // --------------------------------------------------------------------------------------------

    /**
     * The themes a deck of these colors can be built from (WUBRG letters; empty: any one or two colors), of one kind,
     * sorted by label.
     */
    public static List<Theme> options(Kind kind, String colors) {
        List<Theme> out = new ArrayList<>();
        for (Theme t : themes().values()) {
            if (t.kind() == kind && bestColors(t, colors) != null) {
                out.add(t);
            }
        }
        out.sort(Comparator.comparing(t -> label(t).toLowerCase(Locale.ROOT)));
        return out;
    }

    /** How the theme shows to the player: a style in the interface language, a type or mechanic by its name. */
    public static String label(Theme theme) {
        if (theme.kind() == Kind.STYLE) {
            return RogueStandard.message("lblRogueStdPathStyle_" + theme.label());
        }
        return theme.label();
    }

    /** The colors of a card, as WUBRG letters ("" for colorless). */
    static String colorsOf(PaperCard c) {
        String s = RogueDeckView.colorsOf(c);
        return "C".equals(s) ? "" : s;
    }

    private static boolean fits(PaperCard c, String colors) {
        for (char ch : colorsOf(c).toCharArray()) {
            if (colors.indexOf(ch) < 0) {
                return false;
            }
        }
        return true;
    }

    /** The colors to build the theme in: the ones asked for, or the pair with the most theme cards; null if too few. */
    static String bestColors(Theme theme, String colors) {
        List<String> sets = new ArrayList<>();
        if (colors != null && !colors.isEmpty()) {
            sets.add(colors);
        } else {
            for (int i = 0; i < 5; i++) {
                for (int j = i + 1; j < 5; j++) {
                    sets.add("" + WUBRG.charAt(i) + WUBRG.charAt(j));
                }
            }
        }
        String best = null;
        int most = MIN_COPIES - 1;
        int noncreatureRoom = theme.kind() == Kind.TRIBE ? TRIBE_SPELLS : OTHER_SPELLS;
        for (String set : sets) {
            int creatures = 0;
            int others = 0;
            for (PaperCard c : theme.cards()) {
                if (fits(c, set)) {
                    if (c.getRules().getType().isCreature()) {
                        creatures += MAX_COPIES;
                    } else {
                        others += MAX_COPIES;
                    }
                }
            }
            // the copies the deck can really hold, with the limit on noncreatures
            int n = creatures + Math.min(others, noncreatureRoom);
            if (n > most) {
                most = n;
                best = set;
            }
        }
        return best;
    }

    // --------------------------------------------------------------------------------------------
    //  The deck
    // --------------------------------------------------------------------------------------------

    /** The 30-card deck of a theme in these colors (empty: the theme's best pair), the same for the same seed. */
    public static Deck buildDeck(Theme theme, String colors, long seed) {
        Random rnd = new Random(seed);
        String deckColors = bestColors(theme, colors);
        if (deckColors == null) {
            return null;
        }
        Map<PaperCard, Integer> spells = new LinkedHashMap<>();
        int[] slots = CURVE.clone();
        // the theme's cards, two of each, by curve
        List<PaperCard> themed = new ArrayList<>();
        for (PaperCard c : theme.cards()) {
            if (fits(c, deckColors)) {
                themed.add(c);
            }
        }
        Collections.shuffle(themed, rnd);
        int noncreatureRoom = theme.kind() == Kind.TRIBE ? TRIBE_SPELLS : OTHER_SPELLS;
        int count = 0;
        // the first pass keeps to the curve; the second lets the theme have its 12 cards anyway
        for (int pass = 0; pass < 2 && count < THEMED; pass++) {
            for (PaperCard c : themed) {
                if (count >= THEMED) {
                    break;
                }
                boolean creature = c.getRules().getType().isCreature();
                if (!creature && noncreatureRoom <= 0) {
                    continue;
                }
                int slot = slot(c);
                int room = MAX_COPIES - spells.getOrDefault(c, 0);
                int copies = Math.min(room, THEMED - count);
                if (pass == 0) {
                    copies = Math.min(copies, slots[slot]);
                }
                if (copies <= 0) {
                    continue;
                }
                spells.merge(c, copies, Integer::sum);
                slots[slot] = Math.max(0, slots[slot] - copies);
                count += copies;
                if (!creature) {
                    noncreatureRoom -= copies;
                }
            }
        }
        // creatures of the deck's colors for the rest, cheap first where the curve has room
        List<PaperCard> fillers = new ArrayList<>();
        for (PaperCard c : RogueStandard.singlesPool()) {
            if (c.getRules().getType().isCreature() && playable(c) && fits(c, deckColors) && !colorsOf(c).isEmpty()
                && !spells.containsKey(c)) {
                fillers.add(c);
            }
        }
        Collections.shuffle(fillers, rnd);
        for (int pass = 0; pass < 2 && count < SPELLS; pass++) {
            for (PaperCard c : fillers) {
                if (count >= SPELLS) {
                    break;
                }
                if (spells.containsKey(c)) {
                    continue;
                }
                int slot = slot(c);
                // the second pass fills whatever room is left, past the curve
                int copies = Math.min(MAX_COPIES, SPELLS - count);
                if (pass == 0) {
                    copies = Math.min(copies, slots[slot]);
                }
                if (copies <= 0) {
                    continue;
                }
                spells.put(c, copies);
                slots[slot] = Math.max(0, slots[slot] - copies);
                count += copies;
            }
        }
        Deck deck = new Deck();
        for (Map.Entry<PaperCard, Integer> e : spells.entrySet()) {
            deck.getMain().add(e.getKey(), e.getValue());
        }
        addBasics(deck, LANDS);
        PaperCard path = RogueConfig.getRogueCard(PATH_CARD);
        if (path != null) {
            deck.getOrCreate(DeckSection.Commander).add(path);
        }
        return deck;
    }

    private static int slot(PaperCard c) {
        int cmc = c.getRules().getManaCost().getCMC();
        return Math.max(0, Math.min(CURVE.length - 1, cmc - 1));
    }

    private static final String[] BASIC_NAMES = {"Plains", "Island", "Swamp", "Mountain", "Forest"};

    /** Basic lands split by the colored symbols of the deck's spells, the extra one to the main color. */
    private static void addBasics(Deck deck, int lands) {
        int[] symbols = new int[5];
        for (PaperCard c : deck.getMain().toFlatList()) {
            for (String pip : RogueDeckView.pips(c)) {
                for (char ch : pip.toCharArray()) {
                    int i = WUBRG.indexOf(ch);
                    if (i >= 0) {
                        symbols[i]++;
                    }
                }
            }
        }
        int total = 0;
        for (int s : symbols) {
            total += s;
        }
        int[] give = new int[5];
        int given = 0;
        for (int i = 0; i < 5 && total > 0; i++) {
            give[i] = lands * symbols[i] / total;
            given += give[i];
        }
        while (given < lands) {
            int best = 0;
            for (int i = 1; i < 5; i++) {
                if (symbols[i] > symbols[best]) {
                    best = i;
                }
            }
            give[best]++;
            given++;
        }
        for (int i = 0; i < 5; i++) {
            if (give[i] > 0) {
                PaperCard land = RogueConfig.getCard(BASIC_NAMES[i], "FDN", 0);
                if (land == null) {
                    land = forge.model.FModel.getMagicDb().getCommonCards().getCard(BASIC_NAMES[i]);
                }
                deck.getMain().add(land, give[i]);
            }
        }
    }

    /** A random common or rare relic for the deck's colors, as NeoForge's themed start gives one. */
    public static ChestEffect randomRelic(Deck deck, Random rnd) {
        StringBuilder deckColors = new StringBuilder();
        for (PaperCard c : deck.getMain().toFlatList()) {
            for (char ch : colorsOf(c).toCharArray()) {
                if (deckColors.indexOf(String.valueOf(ch)) < 0) {
                    deckColors.append(ch);
                }
            }
        }
        List<ChestEffect> relics = new ArrayList<>();
        for (ChestEffect relic : ChestEffect.values()) {
            if (!relic.isStandardRelic() || relic.isDarkRelic() || relic.getEffectCardReference() == null
                || !RogueNeoRelics.offeredInAct(relic, 0)) {
                continue;
            }
            RogueNeoRelics.Entry neo = RogueNeoRelics.entry(relic.getId());
            boolean colorOk = neo == null || neo.colors().isEmpty() || neo.colors().chars().anyMatch(ch -> deckColors.indexOf(String.valueOf((char) ch)) >= 0);
            if (colorOk) {
                relics.add(relic);
            }
        }
        relics.sort(Comparator.comparing(ChestEffect::getId));
        return relics.isEmpty() ? null : relics.get(rnd.nextInt(relics.size()));
    }

    /** The character of a new run on its own path: the theme's deck and a random relic. Null if the theme has too few cards. */
    public static RogueDeck character(Theme theme, String colors, long seed) {
        Deck start = buildDeck(theme, colors, seed);
        if (start == null) {
            return null;
        }
        String name = RogueStandard.message("lblRogueStdPathDeckName", label(theme));
        start.setName(name);
        RogueDeck deck = new RogueDeck();
        deck.setName(name);
        deck.setCommanderCardName(PATH_CARD);
        deck.setStartDeck(start);
        deck.setStandard(true);
        deck.setLandEdition("FDN");
        deck.setDescription(RogueStandard.message("lblRogueStdPathDescription"));
        deck.setThemeDescription(label(theme));
        ChestEffect relic = randomRelic(start, new Random(seed ^ 0x5DEECE66DL));
        if (relic != null) {
            deck.setStartingRelic(relic.getId());
        }
        return deck;
    }

    /** How many different theme cards a deck in these colors can draw on (empty colors: the theme's best pair). */
    public static int cardsIn(Theme theme, String colors) {
        String set = bestColors(theme, colors);
        if (set == null) {
            return 0;
        }
        int n = 0;
        for (PaperCard c : theme.cards()) {
            if (fits(c, set)) {
                n++;
            }
        }
        return n;
    }

    /** The colors the deck of a theme would have, as WUBRG letters, or null if the theme does not fit them. */
    public static String deckColors(Theme theme, String colors) {
        return bestColors(theme, colors);
    }

    /** A theme at random among those that fit the colors, for "Surprise me". */
    public static Theme surprise(String colors, Random rnd) {
        List<Theme> all = new ArrayList<>();
        for (Kind k : Kind.values()) {
            all.addAll(options(k, colors));
        }
        return all.isEmpty() ? null : all.get(rnd.nextInt(all.size()));
    }

    /**
     * The sixth choice on the character page, before a theme is picked: it shows the path's Art Card and text, and
     * picking it opens the theme choice. It holds only the placeholder card.
     */
    public static RogueDeck placeholder() {
        Deck start = new Deck(RogueStandard.message("lblRogueStdPathName"));
        PaperCard path = RogueConfig.getRogueCard(PATH_CARD);
        if (path == null) {
            return null;
        }
        start.getOrCreate(DeckSection.Commander).add(path);
        RogueDeck deck = new RogueDeck();
        deck.setName(RogueStandard.message("lblRogueStdPathName"));
        deck.setCommanderCardName(PATH_CARD);
        deck.setStartDeck(start);
        deck.setStandard(true);
        deck.setLandEdition("FDN");
        deck.setDescription(RogueStandard.message("lblRogueStdPathPitch"));
        deck.setThemeDescription(RogueStandard.message("lblRogueStdPathDescription"));
        return deck;
    }

    /** Whether a character is the "make my own path" choice whose theme is still to be picked. */
    public static boolean isPlaceholder(RogueDeck deck) {
        return deck != null && PATH_CARD.equals(deck.getCommanderCardName()) && deck.getStartDeck() != null
            && deck.getStartDeck().getMain().isEmpty();
    }

    /** Whether a card is the placeholder that stands for the character on one's own path. */
    public static boolean isPathCard(PaperCard card) {
        return card != null && PATH_CARD.equals(card.getName());
    }

    /** Whether a search finds the theme by how it shows in the interface language ("fichas" finds Tokens). */
    public static boolean matchesLabel(Theme theme, String search) {
        String q = fold(search == null ? "" : search.trim());
        return q.isEmpty() || fold(label(theme)).contains(q);
    }

    /** Lower case without accents, for the theme search. */
    static String fold(String s) {
        String n = java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
