package forge.gamemodes.rogue;

import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import forge.util.FileUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The relics brought from NeoForge's Ascent mode (André, 26/12/2026), listed in res/rogue/ui/neo-relics.txt with
 * NeoForge's rarity and color. As there: a common or rare relic can turn up anywhere, a boss relic only from the
 * second act on, a legendary one never in a shop and only now and then in a treasure, and a colored relic is only
 * offered to a deck of that color.
 */
public final class RogueNeoRelics {
    /** NeoForge's rarities, from the weakest. */
    public enum Rarity { COMMON, RARE, BOSS, LEGENDARY }

    /** One relic: its rarity, the colors a deck needs for it (empty for any) and whether it has a drawback. */
    public record Entry(Rarity rarity, String colors, boolean cursed) { }

    /** How often a treasure swaps one of its relics for a legendary one, as NeoForge lets them slip in (1 in 12). */
    public static final int LEGENDARY_ODDS = 12;

    private static final String LIST = "rogue/ui/neo-relics.txt";
    private static volatile Map<String, Entry> entries;

    private RogueNeoRelics() {
    }

    public static Map<String, Entry> entries() {
        Map<String, Entry> loaded = entries;
        if (loaded == null) {
            loaded = parse(FileUtil.readFile(ForgeConstants.RES_DIR + LIST));
            entries = loaded;
        }
        return loaded;
    }

    /** Reads lines "relic id|rarity|colors|cursed"; comments and broken lines are skipped. */
    static Map<String, Entry> parse(List<String> lines) {
        Map<String, Entry> map = new HashMap<>();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] p = t.split("\\|", -1);
            if (p.length < 4) {
                continue;
            }
            try {
                map.put(p[0], new Entry(Rarity.valueOf(p[1]), p[2], "cursed".equals(p[3])));
            } catch (IllegalArgumentException e) {
                // an unknown rarity: the line is skipped
            }
        }
        return Collections.unmodifiableMap(map);
    }

    /** The relic's entry, or null for a relic that did not come from NeoForge. */
    public static Entry entry(String relicId) {
        return relicId == null ? null : entries().get(relicId);
    }

    public static Rarity rarity(ChestEffect relic) {
        Entry e = entry(relic.getId());
        return e == null ? Rarity.COMMON : e.rarity();
    }

    /** Whether the run's deck has a color the relic asks for (always, for a relic with none). */
    public static boolean fitsDeck(ChestEffect relic, RogueRun run) {
        Entry e = entry(relic.getId());
        if (e == null || e.colors().isEmpty() || run == null || run.getCurrentDeck() == null) {
            return true;
        }
        String deck = deckColors(run);
        for (char c : e.colors().toCharArray()) {
            if (deck.indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** The colors of the run's deck, as WUBRG letters. */
    public static String deckColors(RogueRun run) {
        StringBuilder sb = new StringBuilder();
        // the main deck and the character, not the collection kept in the sideboard
        forge.deck.CardPool cards = new forge.deck.CardPool();
        cards.addAll(run.getCurrentDeck().getMain());
        if (run.getCurrentDeck().has(forge.deck.DeckSection.Commander)) {
            cards.addAll(run.getCurrentDeck().get(forge.deck.DeckSection.Commander));
        }
        for (PaperCard card : cards.toFlatList()) {
            for (char c : RogueDeckView.colorsOf(card).toCharArray()) {
                if (c != 'C' && sb.indexOf(String.valueOf(c)) < 0) {
                    sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    /** Whether the relic can be offered in this act (0-based): legendary ones never this way, boss ones from act 2. */
    public static boolean offeredInAct(ChestEffect relic, int act) {
        Rarity r = rarity(relic);
        return r != Rarity.LEGENDARY && (r != Rarity.BOSS || act >= 1);
    }

    /** The 0-based act the run is in: the tower's act of the current stop, else by the battle number. */
    public static int currentAct(RogueRun run) {
        RoguePath path = run.getPath();
        RoguePathNode node = run.getCurrentNode();
        if (path != null && node != null && path.isTower()) {
            return path.actOfRow(node.getRowIndex());
        }
        return Math.max(0, (run.getCurrentBattleNumber() - 1) / 3);
    }

    /** Up to count relics of the pool for an act, taken out of it; now and then the last one is a legendary relic. */
    public static List<ChestEffect> drawForAct(List<ChestEffect> pool, int act, int count, Random rnd) {
        List<ChestEffect> picked = new ArrayList<>();
        for (int i = 0; i < pool.size() && picked.size() < count; ) {
            if (offeredInAct(pool.get(i), act)) {
                picked.add(pool.remove(i));
            } else {
                i++;
            }
        }
        if (!picked.isEmpty() && rnd.nextInt(LEGENDARY_ODDS) == 0) {
            for (int i = 0; i < pool.size(); i++) {
                if (rarity(pool.get(i)) == Rarity.LEGENDARY) {
                    pool.add(picked.remove(picked.size() - 1));
                    picked.add(pool.remove(i));
                    break;
                }
            }
        }
        return picked;
    }

    /** A shop's price: commons 70, rares 110, boss relics 150 (legendary ones are never sold). */
    public static int price(Rarity rarity) {
        switch (rarity) {
            case RARE: return 110;
            case BOSS: return 150;
            case LEGENDARY: return 200;
            default: return 70;
        }
    }
}
