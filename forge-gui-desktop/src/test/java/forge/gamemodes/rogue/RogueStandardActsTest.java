package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.BazaarContext;
import forge.gamemodes.rogue.effect.BazaarItem;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.EffectResultContext;
import forge.gamemodes.rogue.effect.StandardCurse;
import forge.gamemodes.rogue.flow.NodeBazaarHelper;
import forge.gamemodes.rogue.path.NodeBazaar;
import forge.gamemodes.rogue.path.NodeChest;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.IPaperCard;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgeConstants;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.testng.Assert.*;

/**
 * Rogue Standard, second round of André's decisions (09/12/2026): the GDD map in 3 acts, boss
 * curses, dark relics, the shop with boosters/singles/relics, and English + Portuguese texts.
 */
public class RogueStandardActsTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueDeck standardDeck(String id) {
        String name = id.replace("std_", "");
        return RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT).contains(name))
            .findFirst().orElseThrow(() -> new AssertionError("no deck " + id));
    }

    private static RogueRun newRun() {
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        RoguePathGenerator.generateRandomPath(run);
        return run;
    }

    // ------------------------------------------------------------------ map (GDD 1.5, 2.4, 3.2)

    @Test
    public void mapHasThreeActsLikeTheGdd() {
        for (int seed = 0; seed < 30; seed++) {
            MyRandom.getRandom().setSeed(seed);
            RogueRun run = newRun();
            RoguePath path = run.getPath();
            assertTrue(path.isFullyConnected());

            List<List<RoguePathNode>> rows = new ArrayList<>();
            for (int r = 0; r <= path.getMaxRow(); r++) rows.add(path.getNodesInRow(r));
            // act = route(2-4) route(2-4) shop boss [dark chest]; 14 rows
            assertEquals(rows.size(), 14);
            Set<String> curses = new HashSet<>();
            Set<String> opponents = new HashSet<>();
            int battle = 0, row = 0;
            for (int act = 0; act < 3; act++) {
                for (int route = 0; route < 2; route++, row++) {
                    List<RoguePathNode> nodes = rows.get(row);
                    assertTrue(nodes.size() >= 2 && nodes.size() <= 4, "route row " + row + ": " + nodes.size());
                    battle++;
                    long elites = nodes.stream().filter(n -> ((NodePlanebound) n).getPlaneboundType() == RoguePlaneboundType.ELITE).count();
                    assertEquals(elites, route == 0 ? 0 : 1, "elites in row " + row);
                    for (RoguePathNode n : nodes) {
                        RoguePlanebound pb = ((NodePlanebound) n).getRoguePlanebound();
                        assertEquals(pb.minRow() / 3, act, pb.planeboundName() + " belongs to act " + (pb.minRow() / 3 + 1));
                        assertTrue(opponents.add(pb.planeboundName()), "opponent repeated: " + pb.planeboundName());
                        assertEquals(path.countPlaneboundRowsUpTo(n.getRowIndex()), battle);
                    }
                    // the first route row leads on only by its trails (RogueTrailsTest checks them)
                    if (route == 0) {
                        for (RoguePathNode n : nodes) assertNotNull(path.getTrail(n), "trail from row " + row);
                    }
                }
                assertTrue(rows.get(row).size() == 1 && rows.get(row).get(0) instanceof NodeBazaar, "shop before boss " + (act + 1));
                row++;
                NodePlanebound boss = (NodePlanebound) rows.get(row).get(0);
                battle++;
                assertEquals(boss.getPlaneboundType(), RoguePlaneboundType.BOSS);
                assertEquals(path.countPlaneboundRowsUpTo(boss.getRowIndex()), 3 * (act + 1));
                assertNotNull(StandardCurse.fromId(boss.getBossCurse()));
                assertTrue(curses.add(boss.getBossCurse()));
                row++;
                if (act < 2) {
                    NodeChest chest = (NodeChest) rows.get(row).get(0);
                    assertEquals(chest.getChestEffects().size(), 3);
                    assertTrue(chest.getChestEffects().stream().allMatch(ChestEffect::isDarkRelic));
                    row++;
                }
            }
            assertEquals(battle, 9);
            // the last node is the final boss, so the run ends there
            assertTrue(path.getNode(path.getNodeCount() - 1) instanceof NodePlanebound last
                && last.getPlaneboundType() == RoguePlaneboundType.BOSS);
        }
    }

    @Test
    public void opponentLifeGrowsByActOnTheMap() {
        RogueRun run = newRun();
        List<Integer> bossLife = new ArrayList<>();
        for (RoguePathNode n : run.getPath().getNodes()) {
            if (n instanceof NodePlanebound pb) {
                int battle = run.getPath().countPlaneboundRowsUpTo(n.getRowIndex());
                int act = (battle - 1) / 3;
                int expected = 10 + 5 * act + (pb.getPlaneboundType() == RoguePlaneboundType.BOSS ? 5 : 0);
                assertEquals(pb.getPlaneboundLife(battle), expected, "battle " + battle);
                if (pb.getPlaneboundType() == RoguePlaneboundType.BOSS) bossLife.add(pb.getPlaneboundLife(battle));
            }
        }
        assertEquals(bossLife, List.of(15, 20, 25));
    }

    @Test
    public void deckMinimumGrowsPerAct() {
        RogueRun run = newRun();
        Deck deck = run.getCurrentDeck();                         // 30-card starting deck
        assertNull(RogueStandard.validateDeck(run, deck, 3));
        assertNotNull(RogueStandard.validateDeck(run, deck, 4)); // 35 from the second act
        assertEquals(RogueStandard.minimumDeckSize(run, 9), 40);
    }

    // ------------------------------------------------------------------ boss curses

    @Test
    public void everyCurseHasACardAndEmblemCursesHaveRules() {
        assertEquals(StandardCurse.values().length, 15);
        Game game = initAndCreateGame();
        for (StandardCurse curse : StandardCurse.values()) {
            PaperCard pc = curse.getCard();
            assertNotNull(pc, curse.getCardName());
            Card c = Card.fromPaperCard(pc, game.getPlayers().get(0));
            int rules = c.getStaticAbilities().size() + c.getTriggers().size() + c.getReplacementEffects().size();
            assertEquals(rules > 0, curse.isEmblem(), curse.getCardName());
            assertFalse(curse.getDescription().isEmpty());
        }
    }

    private Card curseCard(StandardCurse curse, Player boss) {
        Card c = Card.fromPaperCard(curse.getCard(), boss);
        c.setGameTimestamp(boss.getGame().getNextTimestamp());
        boss.getZone(ZoneType.Command).add(c);
        return c;
    }

    @Test
    public void emblemCursesWorkInGame() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        Player boss = game.getPlayers().get(0);
        curseCard(StandardCurse.MEPHIDROSS_RUST, boss);
        curseCard(StandardCurse.FAVOR_OF_NICOL_BOLAS, boss);
        curseCard(StandardCurse.ATARKA_SCALED_HIDE, boss);
        curseCard(StandardCurse.TEFERI_RESTRAINT, boss);
        Card mine = addCard("Grizzly Bears", player);
        Card theirs = addCard("Grizzly Bears", boss);
        game.getAction().checkStateEffects(true);
        assertEquals(mine.getNetPower(), 1);                       // -1/-0
        assertEquals(theirs.getNetPower(), 3);                     // +1/+0
        assertTrue(theirs.hasKeyword(Keyword.WARD));
        assertFalse(mine.hasKeyword(Keyword.WARD));
        assertEquals(player.getMaxHandSize(), 5);
        assertEquals(boss.getMaxHandSize(), 7);
    }

    private void libs(Player a, Player b) {
        for (int i = 0; i < 20; i++) {
            addCardToZone("Plains", a, ZoneType.Library);
            addCardToZone("Plains", b, ZoneType.Library);
        }
    }

    @Test
    public void triggeredCursesWorkInGame() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        Player boss = game.getPlayers().get(0);
        libs(player, boss);
        curseCard(StandardCurse.OB_NIXILIS_LEVY, boss);
        curseCard(StandardCurse.MERCY_OF_HELIOD, boss);
        curseCard(StandardCurse.MIRE_OF_THE_UNDERCITY, boss);
        Card forest = addCardToZone("Forest", player, ZoneType.Hand);
        game.getAction().moveToPlay(forest, null, null);
        assertTrue(forest.isTapped(), "Mire: lands enter tapped");
        Card bossLand = addCardToZone("Swamp", boss, ZoneType.Hand);
        game.getAction().moveToPlay(bossLand, null, null);
        assertFalse(bossLand.isTapped());
        game.getAction().checkStateEffects(true);
        for (int i = 0; i < 3; i++) playUntilNextTurn(game);
        assertTrue(player.getLife() <= 19, "Levy: " + player.getLife());
        assertTrue(boss.getLife() >= 22, "Mercy: " + boss.getLife());
    }

    @Test
    public void rendingOfKaldraAddsOneCombatDamage() {
        Game game = initAndCreateGame();
        Player player = game.getPlayers().get(1);
        Player boss = game.getPlayers().get(0);
        libs(player, boss);
        curseCard(StandardCurse.RENDING_OF_KALDRA, boss);
        addCard("Craw Wurm", boss);                                // 6/4, the player has no blockers
        game.getAction().checkStateEffects(true);
        playUntilNextTurn(game);
        playUntilNextTurn(game);
        assertEquals(player.getLife(), 13);                        // 6 + 1
    }

    @Test
    public void codeCursesChangeTheMatchSetup() {
        RogueRun run = newRun();
        Random rnd = new Random(3);
        RegisteredPlayer hero = new RegisteredPlayer(new Deck());
        RegisteredPlayer boss = new RegisteredPlayer(new Deck());
        hero.setStartingLife(20);
        int hand = hero.getStartingHand();
        StandardCurse.LIM_DUL_WITHERING.apply(hero, boss, run, rnd);
        StandardCurse.BENALISH_DESERTION.apply(hero, boss, run, rnd);
        assertEquals(hero.getStartingLife(), 15);
        assertEquals(hero.getStartingHand(), hand - 1);
        // Withering: Vigor loss still counts from the full starting life (20), not 15
        run.setStandardMatchStartLife(20);
        int vigor = run.getCurrentLife();
        run.persistMatchLife(14);                                  // lost 1 of 15 = 6 below 20
        assertEquals(run.getCurrentLife(), vigor - 6);

        // Stasis Seal: 4 relic emblems -> 2 stay; the Power Play is not a relic and stays
        RegisteredPlayer sealed = new RegisteredPlayer(new Deck());
        List<IPaperCard> four = new ArrayList<>();
        for (String r : List.of("Shard of the Blackblade", "Serra's Aegis", "Lens of Meletis", "Echo of Nyx")) {
            four.add(RogueConfig.getRogueCard("Rogue Relic - " + r));
        }
        sealed.addExtraCardsInCommandZone(four);
        sealed.addExtraCardsInCommandZone(List.of(RogueStandard.powerPlay()));
        StandardCurse.TOLARIAN_STASIS_SEAL.apply(sealed, boss, run, rnd);
        List<String> left = new ArrayList<>();
        sealed.getExtraCardsInCommandZone().forEach(c -> left.add(c.getName()));
        assertEquals(left.stream().filter(n -> n.startsWith("Rogue Relic - ")).count(), 2);
        assertTrue(left.contains(RogueStandard.POWER_PLAY));

        // Memnarch's Mirror: the boss gets one of the player's relic emblems
        RegisteredPlayer mirrored = new RegisteredPlayer(new Deck());
        mirrored.addExtraCardsInCommandZone(four);
        RegisteredPlayer mirrorBoss = new RegisteredPlayer(new Deck());
        StandardCurse.MEMNARCH_MIRROR.apply(mirrored, mirrorBoss, run, rnd);
        List<String> bossCards = new ArrayList<>();
        mirrorBoss.getExtraCardsInCommandZone().forEach(c -> bossCards.add(c.getName()));
        assertEquals(bossCards.stream().filter(n -> n.startsWith("Rogue Relic - ")).count(), 1);
        assertTrue(bossCards.contains(StandardCurse.MEMNARCH_MIRROR.getCardName()));
    }

    // ------------------------------------------------------------------ dark relics

    @Test
    public void darkRelicsOnlyComeFromTheBossChest() {
        RogueRun run = newRun();
        assertEquals(ChestEffect.getAvailableDarkRelics(run).size(), 10);
        assertTrue(ChestEffect.getAvailableEffects(run, null).stream().noneMatch(ChestEffect::isDarkRelic));
        for (int i = 0; i < 20; i++) {
            for (BazaarItem item : NodeBazaarHelper.buildStandardInventory(run, new Random(i))) {
                if (item.traitEffect() instanceof ChestEffect relic) {
                    assertFalse(relic.isDarkRelic(), relic.getId());
                }
            }
        }
    }

    @Test
    public void darkRelicTradeOffs() {
        RogueRun run = newRun();
        // Treasury of the Obzedat: max Vigor -5, coins +50%
        run.setCurrentLife(20);
        ChestEffect.STD_DARK_TREASURY_OF_THE_OBZEDAT.applyEffect(run, new EffectResultContext());
        assertEquals(run.getMaxLife(), 15);
        assertEquals(run.getCurrentLife(), 15);
        assertTrue(run.hasRunEffect(RogueStandard.TREASURY_OF_THE_OBZEDAT));
        // Purse of the Brokers: +150 coins now, one fewer steal option
        int gold = run.getCurrentGold();
        ChestEffect.STD_DARK_PURSE_OF_THE_BROKERS.applyEffect(run, new EffectResultContext());
        assertEquals(run.getCurrentGold(), gold + 150);
        assertEquals(RogueStandard.stealOptionCount(run, RoguePlaneboundType.NORMAL), 2);
        // Caldaia Black Market Seal: shop -40%, no Vigor after a boss
        run.addChestEffect(ChestEffect.STD_DARK_CALDAIA_BLACK_MARKET_SEAL);
        BazaarContext ctx = new BazaarContext();
        ChestEffect.STD_DARK_CALDAIA_BLACK_MARKET_SEAL.onBeforeBazaar(ctx, run);
        assertEquals(ctx.pricePercentAdjustment, -40);
        assertEquals(RogueStandard.victoryHeal(run, RoguePlaneboundType.BOSS), 0);
        assertEquals(RogueStandard.victoryHeal(run, RoguePlaneboundType.ELITE), 8);
        // Vow of the One Spark: one copy, minimum -10
        RogueRun vow = newRun();
        assertNull(RogueStandard.validateDeck(vow, vow.getCurrentDeck(), 1));
        vow.addChestEffect(ChestEffect.STD_DARK_VOW_OF_THE_ONE_SPARK);
        assertEquals(RogueStandard.minimumDeckSize(vow, 1), 20);
        assertEquals(RogueStandard.maxCopies(vow), 1);
        assertNotNull(RogueStandard.validateDeck(vow, vow.getCurrentDeck(), 1), "starting deck has 4-ofs");
        // Orazca Golden Cup: +1 starting hand, max hand size 5
        RegisteredPlayer hero = new RegisteredPlayer(new Deck());
        int hand = hero.getStartingHand();
        ChestEffect.STD_DARK_ORAZCA_GOLDEN_CUP.onMatchStart(hero, new RegisteredPlayer(new Deck()), run);
        assertEquals(hero.getStartingHand(), hand + 1);
    }

    @Test
    public void darkEmblemRelicsWorkInGame() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        for (String r : List.of("Crown of the Sengir", "Etherium Glass Plate", "Orazca Golden Cup")) {
            Card c = Card.fromPaperCard(RogueConfig.getRogueCard("Rogue Relic - " + r), p);
            c.setGameTimestamp(game.getNextTimestamp());
            p.getZone(ZoneType.Command).add(c);
        }
        Card bears = addCard("Grizzly Bears", p);
        game.getAction().checkStateEffects(true);
        assertEquals(bears.getNetPower(), 2 + 1 + 2);
        assertEquals(bears.getNetToughness(), 2 + 1 - 1);
        assertEquals(p.getMaxHandSize(), 5);
    }

    // ------------------------------------------------------------------ shop (GDD 3.5)

    @Test
    public void shopSellsBoostersSinglesAndRelicsAtGddPrices() {
        RogueRun run = newRun();
        for (int i = 0; i < 20; i++) {
            List<BazaarItem> items = NodeBazaarHelper.buildStandardInventory(run, new Random(i));
            List<BazaarItem> boosters = items.stream().filter(it -> it.type() == BazaarItem.Type.CURIO).toList();
            List<BazaarItem> singles = items.stream().filter(it -> it.type() == BazaarItem.Type.CARD).toList();
            List<BazaarItem> relics = items.stream().filter(it -> it.type() == BazaarItem.Type.TRAIT).toList();
            assertEquals(boosters.size(), 2);
            assertEquals(singles.size(), 4);
            assertEquals(relics.size(), 3);
            assertEquals(boosters.stream().map(b -> RogueStandard.boosterSet(b.card())).distinct().count(), 2);
            for (BazaarItem b : boosters) assertEquals(b.getPrice(), 35);
            for (BazaarItem s : singles) {
                assertTrue(RogueStandard.isLegal(s.card()), s.card().getName());
                assertTrue(List.of(12, 15, 25, 40).contains(s.getPrice()));
            }
            for (BazaarItem r : relics) {
                assertTrue(r.getPrice() >= 60 && r.getPrice() <= 150, r.card().getName() + " " + r.getPrice());
            }
        }
        run.addChestEffect(ChestEffect.STD_RELIC_OMENPATH_TRAVELERS_PASS);
        assertEquals(NodeBazaarHelper.buildStandardInventory(run, new Random(1)).stream()
            .filter(it -> it.type() == BazaarItem.Type.CURIO).count(), 3);
        assertEquals(RogueStandard.rerollPrice(0), 10);
        assertEquals(RogueStandard.rerollPrice(2), 20);
    }

    @Test
    public void everyBoosterSetOpensLegalCards() {
        RogueStandard.setActive(true);
        assertEquals(RogueStandard.BOOSTER_SETS.size(), 20);
        for (String set : RogueStandard.BOOSTER_SETS) {
            PaperCard display = RogueStandard.boosterCard(set);
            assertNotNull(display, "display card for " + set);
            assertEquals(RogueStandard.boosterSet(display), set);
            List<PaperCard> cards = RogueStandard.openBooster(set);
            assertTrue(cards.size() >= 8, set + " opened " + cards.size());
            for (PaperCard pc : cards) {
                assertTrue(RogueStandard.isLegal(pc), set + ": " + pc.getName());
                assertFalse(pc.getRules().getType().isBasicLand());
            }
        }
    }

    @Test
    public void singlePricesFollowRarity() {
        RogueStandard.setActive(true);
        Map<String, Integer> expected = Map.of("Shock", 12, "Burst Lightning", 12);
        for (Map.Entry<String, Integer> e : expected.entrySet()) {
            PaperCard pc = forge.model.FModel.getMagicDb().getCommonCards().getCard(e.getKey());
            assertNotNull(pc);
            assertTrue(RogueStandard.singlePrice(pc) >= 12);
        }
        assertTrue(RogueStandard.singlesPool().size() > 3000);
    }

    // ------------------------------------------------------------------ English + Portuguese

    private static Set<String> keys(String file) throws IOException {
        Set<String> keys = new HashSet<>();
        for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, file).toPath(), StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (line.startsWith("lblRogueStd") && eq > 0) keys.add(line.substring(0, eq));
        }
        return keys;
    }

    @Test
    public void newTextsExistInEnglishAndPortuguese() throws IOException {
        Set<String> en = keys("en-US.properties");
        Set<String> pt = keys("pt-BR.properties");
        assertTrue(en.size() >= 28, "keys: " + en.size());
        assertEquals(pt, en);
        // every key the code uses is defined
        Pattern used = Pattern.compile("\"(lblRogueStd[A-Za-z_]+)\"");
        for (String src : List.of("RogueStandard.java", "RogueWinLoseController.java", "flow/NodeBazaarHelper.java")) {
            String text = Files.readString(new File(ForgeConstants.RES_DIR, "../src/main/java/forge/gamemodes/rogue/" + src).toPath());
            Matcher m = used.matcher(text);
            while (m.find()) assertTrue(en.contains(m.group(1)), src + " uses " + m.group(1));
        }
        for (ChestEffect e : ChestEffect.values()) {
            if (e.isStandardRelic() && e.getEffectCardReference() == null) {
                assertTrue(en.contains("lblRogueStdRelic_" + e.getId()), e.getId());
            }
        }
        // the 5 characters' description and theme
        for (RogueDeck d : RogueConfig.loadRogueDecks()) {
            if (!d.isStandard()) continue;
            String id = d.getCommanderCardName().replaceAll("[^A-Za-z0-9]", "");
            assertTrue(en.contains("lblRogueStdDesc_" + id), id);
            assertTrue(en.contains("lblRogueStdTheme_" + id), id);
        }
    }

    /** The whole Rogue interface (Rogue Commander and Rogue Standard) has Portuguese texts with the same placeholders. */
    @Test
    public void wholeRogueInterfaceIsInPortuguese() throws IOException {
        Map<String, String> en = new HashMap<>(), pt = new HashMap<>();
        for (String[] f : new String[][] {{"en-US.properties", "en"}, {"pt-BR.properties", "pt"}}) {
            for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, f[0]).toPath(), StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (line.startsWith("lblRogue") && eq > 0) (f[1].equals("en") ? en : pt).put(line.substring(0, eq), line.substring(eq + 1));
            }
        }
        en.remove("lblRogue");
        pt.remove("lblRogue");
        assertTrue(en.size() >= 340, "keys: " + en.size());
        assertEquals(pt.keySet(), en.keySet());
        Pattern ph = Pattern.compile("\\{\\d\\}");
        for (String k : en.keySet()) {
            List<String> a = new ArrayList<>(), b = new ArrayList<>();
            Matcher m = ph.matcher(en.get(k)); while (m.find()) a.add(m.group());
            m = ph.matcher(pt.get(k)); while (m.find()) b.add(m.group());
            Collections.sort(a); Collections.sort(b);
            assertEquals(b, a, k);
            new java.text.MessageFormat(pt.get(k));               // parses (apostrophes doubled)
        }
    }

    @Test
    public void everyNewCardHasAPortugueseTranslation() throws IOException {
        Set<String> translated = new HashSet<>();
        for (String line : Files.readAllLines(new File(ForgeConstants.LANG_DIR, "cardnames-pt-BR.txt").toPath(), StandardCharsets.UTF_8)) {
            int bar = line.indexOf('|');
            if (bar > 0) translated.add(line.substring(0, bar));
        }
        int count = 0;
        File[] files = new File(ForgeConstants.RES_DIR, "rogue/cards").listFiles();
        assertNotNull(files);
        for (File f : files) {
            String name = f.getName();
            if (!(name.startsWith("rogue_relic_") || name.startsWith("rogue_std_curse_") || name.startsWith("rogue_booster_"))) continue;
            String text = Files.readString(f.toPath(), StandardCharsets.UTF_8);
            Matcher m = Pattern.compile("(?m)^Name:(.+)$").matcher(text);
            assertTrue(m.find());
            assertTrue(translated.contains(m.group(1).trim()), "pt-BR translation for " + m.group(1));
            count++;
        }
        assertEquals(count, 48 + 15 + 20);
    }

    @Test
    public void newNamesNeverMatchARealCard() {
        Set<String> real = new HashSet<>();
        for (PaperCard pc : forge.model.FModel.getMagicDb().getCommonCards().getUniqueCards()) real.add(pc.getName().toLowerCase(Locale.ROOT));
        for (StandardCurse c : StandardCurse.values()) assertFalse(real.contains(c.getDisplayName().toLowerCase(Locale.ROOT)), c.getDisplayName());
        for (ChestEffect e : ChestEffect.values()) {
            if (e.isStandardRelic()) assertFalse(real.contains(e.getDisplayName().toLowerCase(Locale.ROOT)), e.getDisplayName());
        }
    }
}
