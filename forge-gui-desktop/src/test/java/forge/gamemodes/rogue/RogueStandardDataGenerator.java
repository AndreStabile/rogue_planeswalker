package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.card.CardRules;
import forge.card.ColorSet;
import forge.card.MagicColor;
import forge.deck.CardPool;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.GameFormat;
import forge.gamemodes.limited.DraftRankCache;
import forge.gamemodes.limited.LimitedDeckBuilder;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import forge.model.FModel;
import forge.util.MyRandom;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Dev tool, not a test: writes the Rogue Standard characters and Planebound decks into res/rogue.
 * Run with: mvn -pl forge-gui-desktop -am -Dtest=RogueStandardDataGenerator -Drogue.generate=true
 *           -Dsurefire.failIfNoSpecifiedTests=false -Dcheckstyle.skip test
 * Without -Drogue.generate=true it does nothing. The output is deterministic for a given card database.
 */
public class RogueStandardDataGenerator extends AITest {
    private static final long SEED = 20261209L;
    private static final String LAND_SET = "FDN";

    /** id, color, signature card, archetype, theme words in oracle text, description. */
    record Character(String id, byte color, String face, String theme, List<String> words, String description,
                     int avatar) {}

    static final List<Character> CHARACTERS = List.of(
        new Character("std_ajani", MagicColor.WHITE, "Ajani, Caller of the Pride", "Auras, Aggro, Removal",
            List.of("create", "token", "creatures you control get", "+1/+1 counter", "lifelink"),
            "Rogue Standard. Ajani stacks auras on a few creatures until one of them wins alone.", 1),
        new Character("std_jace", MagicColor.BLUE, "The Theorist, Jace Beleren", "Tempo, Instants, Bounce",
            List.of("flying", "return target", "draw a card", "flash", "tap target"),
            "Rogue Standard. Jace slows the opponent with cheap spells and finishes with creatures that get cheaper.", 2),
        new Character("std_liliana", MagicColor.BLACK, "Liliana, Dreadhorde General", "Aggro, Skeletons, Removal",
            List.of("destroy target", "dies", "loses", "sacrifice", "-"),
            "Rogue Standard. Liliana attacks early with cheap creatures and removes small blockers.", 3),
        new Character("std_chandra", MagicColor.RED, "Chandra, Torch of Defiance", "Aggro, Burn, Haste",
            List.of("haste", "damage", "first strike", "menace", "attacks"),
            "Rogue Standard. Chandra attacks early and finishes with direct damage.", 4),
        new Character("std_garruk", MagicColor.GREEN, "Garruk, Curse Breaker", "Ramp, Landfall, Big creatures",
            List.of("trample", "fights", "+1/+1 counter", "reach", "power 4"),
            "Rogue Standard. Garruk ramps his mana and grows his creatures with every land.", 5)
    );

    static final List<String> PLANES = List.of("Akoum", "Bant", "Bloodhill Bastion", "Esper", "Feeding Grounds",
        "Grand Ossuary", "Grixis", "Izzet Steam Maze", "Jund", "Llanowar", "Minamo", "Naya", "Nyx",
        "Onakke Catacomb", "Orzhova", "Raven's Run", "Selesnya Loft Gardens", "Shiv", "Stronghold Furnace",
        "Takenuma", "Ten Wizards Mountain", "The Dark Barony", "The Great Forest", "The Maelstrom", "The Wilds",
        "The Zephyr Maze", "Towashi", "Undercity Reaches", "Velis Vel");

    /** Hand-picked starting cards: Chandra and Garruk after the first AI simulation, all five after the
     *  character balance pass of 09/12/2026 (Rogue Planeswalker, round 3). On 22/12/2026 André asked for
     *  real mono-colour Standard lists: each starter is now the 8 best cards of a recent winning list
     *  (AetherHub Arena metagame, Standard Challenge), 2 copies each. */
    static final Map<String, List<String>> CURATED = Map.of(
        "std_ajani", List.of("Flowerfoot Swordmaster", "Optimistic Scavenger", "Skyward Spider", "Sun-Spider, Nimble Webber", "Ethereal Armor", "Sheltered by Ghosts", "Shardmage's Rescue", "Seam Rip"),
        "std_jace", List.of("Azure Beastbinder", "Namor the Sub-Mariner", "Eluge, the Shoreless Sea", "Eddymurk Crab", "Opt", "Bounce Off", "Spectral Interference", "Consult the Star Charts"),
        "std_liliana", List.of("Forsaken Miner", "Nighthowl Pursuer", "Iridescent Vinelasher", "Desolation Prowler", "Sunset Saboteur", "Gollum, Riddle Master", "Requiting Hex", "Corpses of the Lost"),
        "std_chandra", List.of("Hired Claw", "Stadium Headliner", "Emberheart Challenger", "Master of Barbs", "Samut, Hazoret's Champion", "Burst Lightning", "Sunspine Lynx", "Nova Hellkite"),
        "std_garruk", List.of("Llanowar Elves", "Sazh's Chocobo", "Carnivorous Cultivator", "Bristly Bill, Spine Sower", "Mossborn Hydra", "Mightform Harmonizer", "Icetill Explorer", "Earthbender Ascension")
    );

    static final Map<String, String> STARTING_RELICS = Map.of(
        "std_ajani", "std_relic_benalish_war_banner", "std_jace", "std_relic_lens_of_meletis",
        "std_liliana", "std_relic_orzhov_debt_ledger", "std_chandra", "std_relic_mardu_war_drum",
        "std_garruk", "std_relic_garruks_hunting_horn");

    /** Relics per opponent type (normal, elite, boss). Decided 09/12: start at normal 1, elite 2, boss 0; tuned by AI-vs-AI runs to normal 2, elite 2, boss 1, then boss 3 when opponent life went by act (13/12: bosses 38% with 1 relic, 35% with 2, 23% with 3). */
    static final int[] OPPONENT_RELICS = {
        Integer.getInteger("rogue.relics.normal", 2), Integer.getInteger("rogue.relics.elite", 2),
        Integer.getInteger("rogue.relics.boss", 3)};

    /**
     * Gives each Standard opponent relics that fit its deck (tokens, spells, big creatures...), written to
     * its [metadata] as relics=. Run with -Drogue.relics=true; it changes only that line.
     */
    @Test
    public void assignOpponentRelics() throws IOException {
        if (!Boolean.getBoolean("rogue.relics")) {
            return;
        }
        RogueStandard.setActive(true);
        try {
            for (RoguePlanebound pb : RogueConfig.loadPlanebounds()) {
                Deck deck = RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb));
                List<String> fits = relicFits(deck);
                Random rnd = new Random(SEED ^ pb.planeboundName().hashCode());
                int n = OPPONENT_RELICS[pb.type().ordinal()];
                List<String> chosen = new ArrayList<>();
                // at most one deck-specific relic; the rest are general bonuses (round 1 showed the
                // conditional ones alone barely change the result)
                if (n > 0 && !fits.isEmpty()) chosen.add(fits.get(0));
                List<String> universal = new ArrayList<>(List.of("std_relic_shard_of_the_blackblade",
                    "std_relic_serras_aegis", "std_relic_fragment_of_the_celestus", "std_relic_boros_battle_standard",
                    "std_relic_akroan_medal_of_valor", "std_relic_kor_hedge_charm"));
                Collections.shuffle(universal, rnd);
                for (String id : universal) {
                    if (chosen.size() < n && !chosen.contains(id)) chosen.add(id);
                }
                File file = new File(ForgeConstants.RES_DIR, pb.deckPath());
                String text = Files.readString(file.toPath(), StandardCharsets.UTF_8).replaceAll("(?m)^relics=.*\\n", "");
                text = text.replaceFirst("(?m)^format=standard$", "format=standard\nrelics=" + String.join(",", chosen));
                write(file, text);
                System.out.println("ROGUE-STD relics " + pb.planeboundName() + " (" + pb.type() + "): " + chosen);
            }
        } finally {
            RogueStandard.setActive(false);
        }
    }

    /**
     * GDD map: 3 acts. Splits each opponent type into thirds by measured strength (the player's
     * measured win rate, easiest first) and writes minRow = 3 * act (0, 3 or 6), which the
     * Standard path generator reads as the act. Opt-in: -Drogue.acts=true
     */
    @Test
    public void assignActs() throws IOException {
        if (!Boolean.getBoolean("rogue.acts")) {
            return;
        }
        RogueStandard.setActive(true);
        try {
            for (RoguePlaneboundType type : RoguePlaneboundType.values()) {
                List<RoguePlanebound> ofType = new ArrayList<>();
                Map<RoguePlanebound, Integer> rate = new java.util.HashMap<>();
                for (RoguePlanebound pb : RogueConfig.loadPlanebounds()) {
                    if (pb.type() != type) continue;
                    ofType.add(pb);
                    String text = Files.readString(new File(ForgeConstants.RES_DIR, pb.deckPath()).toPath(), StandardCharsets.UTF_8);
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^measuredHeroWinRate=(\\d+)").matcher(text);
                    rate.put(pb, m.find() ? Integer.parseInt(m.group(1)) : 50);
                }
                ofType.sort(java.util.Comparator.comparing((RoguePlanebound pb) -> -rate.get(pb))
                    .thenComparing(RoguePlanebound::deckPath));
                for (int i = 0; i < ofType.size(); i++) {
                    int act = Math.min(2, i * 3 / Math.max(1, ofType.size()));
                    RoguePlanebound pb = ofType.get(i);
                    File file = new File(ForgeConstants.RES_DIR, pb.deckPath());
                    String text = Files.readString(file.toPath(), StandardCharsets.UTF_8)
                        .replaceFirst("(?m)^minRow=\\d+$", "minRow=" + (3 * act));
                    write(file, text);
                    System.out.println("ROGUE-STD act " + (act + 1) + " " + type + " " + pb.planeboundName() + " (" + rate.get(pb) + "%)");
                }
            }
        } finally {
            RogueStandard.setActive(false);
        }
    }

    /** Relics whose condition the deck actually meets, most specific first. */
    private static List<String> relicFits(Deck deck) {
        int tokens = 0, spells = 0, big = 0, creatures = 0, enchantments = 0, cmc = 0, nonland = 0;
        for (PaperCard pc : deck.getMain().toFlatList()) {
            CardRules r = pc.getRules();
            if (r.getType().isLand()) continue;
            nonland++;
            cmc += r.getManaCost().getCMC();
            String text = String.valueOf(r.getOracleText()).toLowerCase(Locale.ROOT);
            if (text.contains("create") && text.contains("creature token")) tokens++;
            if (r.getType().isInstant() || r.getType().isSorcery()) spells++;
            if (r.getType().isEnchantment()) enchantments++;
            if (r.getType().isCreature()) {
                creatures++;
                if (r.getIntPower() >= 4) big++;
            }
        }
        List<String> fits = new ArrayList<>();
        if (tokens >= 4) fits.add("std_relic_benalish_war_banner");
        if (spells >= 8) fits.add("std_relic_teachings_of_keral_keep");
        if (big >= 4) fits.add("std_relic_garruks_hunting_horn");
        if (enchantments >= 4) fits.add("std_relic_echo_of_nyx");
        if (nonland > 0 && cmc / (double) nonland <= 2.6 && creatures >= 10) fits.add("std_relic_mardu_war_drum");
        if (creatures >= 13) fits.add("std_relic_yavimaya_seedpod");
        return fits;
    }

    private Map<String, PaperCard> pool;  // Standard-legal, one Standard printing per name

    @Test
    public void generate() throws IOException {
        if (!Boolean.getBoolean("rogue.generate")) {
            return;
        }
        MyRandom.getRandom().setSeed(SEED);
        Random rnd = new Random(SEED);
        pool = standardPool();
        System.out.println("ROGUE-STD pool size " + pool.size());

        File chars = new File(ForgeConstants.RES_DIR, "rogue/commanders");
        for (Character c : CHARACTERS) {
            writeCharacter(chars, c);
        }

        File pbDir = new File(ForgeConstants.RES_DIR, "rogue/planebounds");
        pbDir.mkdirs();
        Set<String> used = CHARACTERS.stream().map(Character::face).collect(Collectors.toCollection(HashSet::new));
        // tier: 1 = commons, 2 = commons + uncommons, 3 = + rares, 4 = everything, best-ranked
        int idx = 0;
        idx = writePlanebounds(pbDir, rnd, used, 10, 0, 0, 1, idx);
        idx = writePlanebounds(pbDir, rnd, used, 8, 0, 3, 2, idx);
        idx = writePlanebounds(pbDir, rnd, used, 6, 1, 0, 3, idx);
        writePlanebounds(pbDir, rnd, used, 3, 2, 0, 4, idx);
    }

    private Map<String, PaperCard> standardPool() {
        GameFormat standard = FModel.getFormats().getStandard();
        Map<String, PaperCard> byName = new TreeMap<>();
        for (PaperCard pc : FModel.getMagicDb().getCommonCards().getAllCards(standard.getFilterPrinted())) {
            if (RogueStandard.isLegal(pc) && !pc.getRules().isCustom()) {
                byName.putIfAbsent(pc.getName(), pc);
            }
        }
        return byName;
    }

    private static double rank(PaperCard pc) {
        Double r = DraftRankCache.getRanking(pc.getName(), pc.getEdition());
        return r == null ? 0.75 : r;
    }

    private static boolean playable(PaperCard pc) {
        CardRules r = pc.getRules();
        return !r.getType().isLand() && !r.getAiHints().getRemAIDecks() && !r.getAiHints().getRemRandomDecks();
    }

    private static int themeHits(PaperCard pc, List<String> words) {
        String text = String.valueOf(pc.getRules().getOracleText()).toLowerCase(Locale.ROOT);
        int hits = 0;
        for (String w : words) {
            if (w.equals("-") ? text.contains("gets -") : text.contains(w)) {
                hits++;
            }
        }
        if (words.contains("power 4") && pc.getRules().getType().isCreature() && pc.getRules().getIntPower() >= 4) {
            hits += 2;
        }
        return hits;
    }

    // ---------------------------------------------------------------------------------- characters

    private void writeCharacter(File dir, Character c) throws IOException {
        PaperCard face = pool.get(c.face());
        if (face == null) {
            throw new IllegalStateException("Signature card not Standard-legal: " + c.face());
        }
        ColorSet mono = ColorSet.fromMask(c.color());
        List<PaperCard> candidates = pool.values().stream()
            .filter(RogueStandardDataGenerator::playable)
            .filter(pc -> !pc.getName().equals(c.face()))
            .filter(pc -> pc.getRules().getColor().equals(mono))
            .filter(pc -> pc.getRarity() == forge.card.CardRarity.Common || pc.getRarity() == forge.card.CardRarity.Uncommon)
            .sorted(Comparator.comparingDouble(pc -> rank(pc) - 0.12 * Math.min(3, themeHits(pc, c.words()))))
            .collect(Collectors.toList());

        if (Boolean.getBoolean("rogue.list")) {
            candidates.stream().limit(45).forEach(pc -> System.out.printf("ROGUE-LIST %s | %s | %s | mv%d | rank %.2f | theme %d%n",
                c.id(), pc.getName(), pc.getRarity().name().charAt(0), pc.getRules().getManaCost().getCMC(), rank(pc),
                themeHits(pc, c.words())));
        }
        // 8 different cards x2 by curve: 3 at MV<=2, 3 at MV3, 1 at MV4, 1 at MV5+; at least 5 creatures.
        int[] want = {3, 3, 1, 1};
        int[] have = new int[4];
        List<PaperCard> picks = new ArrayList<>();
        int creatures = 0;
        for (int pass = 0; pass < 2 && picks.size() < 8; pass++) {
            for (PaperCard pc : candidates) {
                if (picks.size() >= 8) break;
                if (picks.contains(pc)) continue;
                int mv = pc.getRules().getManaCost().getCMC();
                int b = mv <= 2 ? 0 : mv == 3 ? 1 : mv == 4 ? 2 : 3;
                boolean creature = pc.getRules().getType().isCreature();
                int slotsLeft = 8 - picks.size();
                if (!creature && 5 - creatures >= slotsLeft) continue;
                if (pass == 0 && have[b] >= want[b]) continue;
                picks.add(pc);
                have[b]++;
                if (creature) creatures++;
            }
        }
        if (CURATED.containsKey(c.id())) {
            picks = new ArrayList<>();
            for (String name : CURATED.get(c.id())) {
                PaperCard pc = pool.get(name);
                if (pc == null) throw new IllegalStateException("Curated card not in pool: " + name);
                picks.add(pc);
            }
        }
        StringBuilder main = new StringBuilder();
        for (PaperCard pc : picks) {
            main.append("2 ").append(pc.getName()).append('|').append(pc.getEdition()).append('\n');
        }
        String basic = MagicColor.Constant.BASIC_LANDS.get(List.of(MagicColor.WHITE, MagicColor.BLUE, MagicColor.BLACK, MagicColor.RED, MagicColor.GREEN).indexOf(c.color()));
        main.append("13 ").append(basic).append('|').append(LAND_SET).append('\n');

        write(new File(dir, c.id() + ".dck"), "[metadata]\nName=" + face.getName() + " (Standard)\n[Commander]\n1 "
            + face.getName() + '|' + face.getEdition() + "\n[Main]\n" + main);

        // Rewards: every Standard card of the color, plus colorless nonland cards.
        StringBuilder rewards = new StringBuilder("[metadata]\nName=" + face.getName() + " Standard Rewards\n[Main]\n");
        pool.values().stream()
            .filter(pc -> !pc.getRules().getType().isBasicLand() && !pc.getName().equals(c.face()))
            .filter(pc -> pc.getRules().getColorIdentity().hasNoColorsExcept(c.color()))
            .filter(pc -> !pc.getRules().getAiHints().getRemAIDecks())
            .forEach(pc -> rewards.append("1 ").append(pc.getName()).append('|').append(pc.getEdition()).append('\n'));
        write(new File(dir, c.id() + "_rewards.dck"), rewards.toString());

        write(new File(dir, c.id() + ".meta"), "format=standard\ndescription=" + c.description() + "\ntheme="
            + c.theme() + "\navatarIndex=" + c.avatar() + "\nsleeveIndex=0\nlandEdition=" + LAND_SET
            + "\nstartingRelic=" + STARTING_RELICS.get(c.id()) + "\n");
        System.out.println("ROGUE-STD character " + c.id() + " picks " + picks.stream().map(PaperCard::getName).toList());
    }

    // ---------------------------------------------------------------------------------- planebounds

    private int writePlanebounds(File dir, Random rnd, Set<String> used, int count, int type, int minRow, int tier,
                                 int idx) throws IOException {
        List<PaperCard> faces = pool.values().stream()
            .filter(pc -> pc.getRules().getType().isLegendary() && pc.getRules().getType().isCreature())
            .filter(pc -> (pc.getRarity() == forge.card.CardRarity.Rare || pc.getRarity() == forge.card.CardRarity.MythicRare) || tier <= 2 && pc.getRarity() == forge.card.CardRarity.Uncommon)
            .filter(pc -> { int n = pc.getRules().getColor().countColors(); return n >= 1 && n <= 2; })
            .filter(RogueStandardDataGenerator::playable)
            .filter(pc -> !used.contains(pc.getName()))
            .sorted(Comparator.comparingDouble(RogueStandardDataGenerator::rank))
            .collect(Collectors.toList());
        // tier 4 bosses take the best-ranked faces; the rest a random pick among the top half
        List<PaperCard> choice = tier >= 4 ? faces : new ArrayList<>(faces.subList(0, Math.max(count, faces.size() / 2)));
        if (tier < 4) Collections.shuffle(choice, rnd);

        int written = 0;
        for (PaperCard face : choice) {
            if (written >= count) break;
            Deck deck = buildOpponentDeck(face, tier, rnd);
            if (deck == null) continue;
            used.add(face.getName());
            String file = String.format("std_%02d_%s.dck", idx, face.getName().replaceAll("[^A-Za-z]+", "_").toLowerCase(Locale.ROOT));
            StringBuilder sb = new StringBuilder("[metadata]\nname=" + face.getName() + "\nplaneName="
                + PLANES.get(idx % PLANES.size()) + "\navatarIndex=" + (10 + idx * 3) % 125 + "\ntype=" + type
                + "\nminRow=" + minRow + "\nformat=standard\ntier=" + tier + "\n[Commander]\n1 " + face.getName() + '|'
                + face.getEdition() + "\n[Main]\n");
            for (Map.Entry<PaperCard, Integer> e : deck.getMain()) {
                sb.append(e.getValue()).append(' ').append(e.getKey().getName()).append('|').append(e.getKey().getEdition()).append('\n');
            }
            write(new File(dir, file), sb.toString());
            System.out.println("ROGUE-STD planebound " + file + " " + deck.getMain().countAll() + " cards");
            idx++;
            written++;
        }
        if (written < count) {
            throw new IllegalStateException("Only " + written + " of " + count + " planebounds for tier " + tier);
        }
        return idx;
    }

    private Deck buildOpponentDeck(PaperCard face, int tier, Random rnd) {
        ColorSet colors = face.getRules().getColor();
        List<PaperCard> candidates = pool.values().stream()
            .filter(RogueStandardDataGenerator::playable)
            .filter(pc -> !pc.getName().equals(face.getName()))
            .filter(pc -> colors.containsAllColorsFrom(pc.getRules().getColor().getColor()))
            .sorted(Comparator.comparingDouble(RogueStandardDataGenerator::rank))
            .collect(Collectors.toList());
        // Balance pass 3 (09/12): difficulty follows the draft-rank window the cards are drawn from.
        // Earlier passes showed rarity barely moves AI win rates, while a best-ranked pool did (bosses 33%).
        double[] window = switch (tier) {
            case 1 -> new double[] {0.25, 0.65};   // skip the best quarter
            case 2 -> new double[] {0.10, 0.50};
            case 3 -> new double[] {0.00, 0.35};
            default -> new double[] {0.00, 0.15};  // bosses: the best cards in their colors
        };
        int from = (int) (candidates.size() * window[0]);
        int to = Math.max(from + 30, (int) (candidates.size() * window[1]));
        candidates = new ArrayList<>(candidates.subList(from, Math.min(to, candidates.size())));
        Collections.shuffle(candidates, rnd);
        // 2 copies of each of ~24 sampled cards, as a 60-card environment would have duplicates
        List<PaperCard> sample = new ArrayList<>();
        for (PaperCard pc : candidates.subList(0, Math.min(24, candidates.size()))) {
            sample.add(pc);
            sample.add(pc);
            sample.add(pc);
        }
        if (sample.size() < 30) return null;
        Deck deck = new LimitedDeckBuilder(sample, forge.gamemodes.limited.RogueDeckColors.of(face)).buildDeck(LAND_SET);
        CardPool main = deck.getMain();
        if (main.countAll() < 39) return null;
        // keep at least 15 nonland: LimitedDeckBuilder may pad with lands
        int nonland = main.toFlatList().stream().filter(pc -> !pc.getRules().getType().isLand()).toList().size();
        if (nonland < 21) return null;
        trimTo30(main);
        deck.getOrCreate(DeckSection.Commander).add(face);
        return deck;
    }

    /**
     * Balance pass 2 (09/12): a 40-card Limited deck against the player's 30-card deck lost ~75% of games.
     * Opponents now play 29 + signature = 30 cards like the player: the 6 worst-ranked spells and 5 basics go.
     */
    private static void trimTo30(CardPool main) {
        List<PaperCard> spells = main.toFlatList().stream().filter(pc -> !pc.getRules().getType().isLand())
            .sorted(Comparator.comparingDouble(RogueStandardDataGenerator::rank).reversed()).collect(Collectors.toList());
        for (int i = 0; i < 6 && i < spells.size(); i++) {
            main.remove(spells.get(i));
        }
        List<PaperCard> basics = main.toFlatList().stream().filter(pc -> pc.getRules().getType().isBasicLand())
            .collect(Collectors.toList());
        Collections.shuffle(basics, new Random(SEED));
        // remove from the most common basic first so the color split stays
        Map<String, Long> byName = basics.stream().collect(Collectors.groupingBy(PaperCard::getName, Collectors.counting()));
        for (int i = 0; i < 5; i++) {
            String most = byName.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
            PaperCard land = basics.stream().filter(pc -> pc.getName().equals(most)).findFirst().get();
            main.remove(land);
            basics.remove(land);
            byName.merge(most, -1L, Long::sum);
        }
    }

    private static void write(File f, String s) throws IOException {
        Files.writeString(f.toPath(), s, StandardCharsets.UTF_8);
    }
}
