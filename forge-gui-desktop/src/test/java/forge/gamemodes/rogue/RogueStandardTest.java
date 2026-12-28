package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.Deck;
import forge.deck.DeckSection;
import forge.game.Game;
import forge.game.GameRules;
import forge.game.GameType;
import forge.game.Match;
import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.PaperCard;
import forge.player.GamePlayerUtil;
import forge.util.MyRandom;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.*;
import java.util.stream.Collectors;

import static org.testng.Assert.*;

/** Rogue Standard: rules math, generated data, path generation, relics and (optionally) AI-vs-AI matches. */
public class RogueStandardTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    // ------------------------------------------------------------------ rules math

    @Test
    public void vigorMath() {
        assertEquals(RogueStandard.startingLife(20), 20);
        assertEquals(RogueStandard.startingLife(11), 15);
        assertEquals(RogueStandard.startingLife(1), 10);
        assertEquals(RogueStandard.vigorLoss(20, 20), 0);
        assertEquals(RogueStandard.vigorLoss(20, 25), 0);   // life gain never restores Vigor
        assertEquals(RogueStandard.vigorLoss(20, 19), 1);   // 1 for 1
        assertEquals(RogueStandard.vigorLoss(20, 17), 3);
        assertEquals(RogueStandard.vigorLoss(20, 16), 4);
        assertEquals(RogueStandard.vigorLoss(20, 1), 19);
        // GDD 2.4: 30 in battles 1-3, 35 in 4-6, 40 in 7-9
        assertEquals(RogueStandard.minimumDeckSize(1), 30);
        assertEquals(RogueStandard.minimumDeckSize(3), 30);
        assertEquals(RogueStandard.minimumDeckSize(4), 35);
        assertEquals(RogueStandard.minimumDeckSize(6), 35);
        assertEquals(RogueStandard.minimumDeckSize(7), 40);
        assertEquals(RogueStandard.minimumDeckSize(9), 40);
        // opponents' life by act (13/12/2026): 10, 15, 20, and each act's boss 5 more
        assertEquals(RogueStandard.opponentStartingLife(1, RoguePlaneboundType.NORMAL), 10);
        assertEquals(RogueStandard.opponentStartingLife(2, RoguePlaneboundType.ELITE), 10);
        assertEquals(RogueStandard.opponentStartingLife(3, RoguePlaneboundType.BOSS), 15);
        assertEquals(RogueStandard.opponentStartingLife(4, RoguePlaneboundType.NORMAL), 15);
        assertEquals(RogueStandard.opponentStartingLife(6, RoguePlaneboundType.BOSS), 20);
        assertEquals(RogueStandard.opponentStartingLife(7, RoguePlaneboundType.NORMAL), 20);
        assertEquals(RogueStandard.opponentStartingLife(9, RoguePlaneboundType.BOSS), 25);
        assertEquals(RogueStandard.opponentStartingLife(12, RoguePlaneboundType.BOSS), 25);
        assertEquals(RogueStandard.victoryHeal(RoguePlaneboundType.NORMAL), 3);
        assertEquals(RogueStandard.victoryHeal(RoguePlaneboundType.ELITE), 8);
    }

    @Test
    public void persistMatchLifeUsesVigor() {
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        assertTrue(run.isStandard());
        assertEquals(run.getCurrentLife(), 20);
        run.setStandardMatchStartLife(20);
        run.persistMatchLife(12);                 // took 8 -> lose 8 Vigor
        assertEquals(run.getCurrentLife(), 12);
        run.setStandardMatchStartLife(RogueStandard.startingLife(12)); // 16
        run.persistMatchLife(16);                 // untouched
        assertEquals(run.getCurrentLife(), 12);
        run.gainLifeUpToMax(RogueStandard.victoryHeal(RoguePlaneboundType.ELITE));
        assertEquals(run.getCurrentLife(), 20);   // capped at Max Vigor
        run.setStandardMatchStartLife(20);
        run.persistMatchLife(0);                  // lost the match
        assertEquals(run.getCurrentLife(), 0);
        assertTrue(run.isRunFailed());
    }

    @Test
    public void fourCopiesInStandardSingletonInCommander() {
        RogueStandard.setActive(true);
        RogueRun std = new RogueRun(standardDeck("std_ajani"));
        PaperCard guardedHeir = std.getCurrentDeck().getMain().toFlatList().stream()
            .filter(pc -> !pc.getRules().getType().isLand()).findFirst().orElseThrow();
        assertEquals(std.getCurrentDeck().getMain().count(guardedHeir), 2);
        assertTrue(std.canAddCardToDeck(guardedHeir));            // 3rd copy
        std.getCurrentDeck().getMain().add(guardedHeir, 2);       // now 4
        assertFalse(std.canAddCardToDeck(guardedHeir));           // 5th refused
    }

    @Test
    public void gddVigorExamples() {
        // GDD 2.3 / Gate 2 examples: state A + action B = state C
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        run.setStandardMatchStartLife(20);
        run.persistMatchLife(11);                                  // Vigor 20, win ending at 11
        run.gainLifeUpToMax(RogueStandard.victoryHeal(RoguePlaneboundType.NORMAL));
        assertEquals(run.getCurrentLife(), 14);                    // 20 - 9 + 3 = 14
        assertEquals(RogueStandard.startingLife(7), 13);           // Vigor 7 -> life 13
        run.setCurrentLife(2);
        run.setStandardMatchStartLife(RogueStandard.startingLife(2));
        run.persistMatchLife(RogueStandard.startingLife(2) - 8);   // Vigor 2, lose 8 life
        assertEquals(run.getCurrentLife(), 0);                     // -> run ends (before healing)
        assertTrue(run.isRunFailed());
    }

    @Test
    public void startingRelicsAndRunRelics() {
        RogueStandard.setActive(true);
        Map<String, String> expected = Map.of("std_ajani", "std_relic_benalish_war_banner",
            "std_jace", "std_relic_lens_of_meletis", "std_liliana", "std_relic_orzhov_debt_ledger",
            "std_chandra", "std_relic_mardu_war_drum", "std_garruk", "std_relic_garruks_hunting_horn");
        for (Map.Entry<String, String> e : expected.entrySet()) {
            RogueRun run = new RogueRun(standardDeck(e.getKey()));
            assertTrue(run.hasRunEffect(e.getValue()), e.getKey());
            RogueRun copied = new RogueRun(standardDeck(e.getKey()).copy());
            assertTrue(copied.isStandard(), "copy keeps the Standard flag");
        }

        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        // Ugin's Scale: loss reduced by 1
        run.addChestEffect(ChestEffect.STD_RELIC_UGINS_SCALE);
        run.setStandardMatchStartLife(20);
        run.persistMatchLife(14);                                  // 6 -> 5
        assertEquals(run.getCurrentLife(), 15);
        // and always (André, 28/12/2026): an event's loss too, down to nothing
        run.loseLife(3);
        assertEquals(run.getCurrentLife(), 13);
        run.loseLife(1);
        assertEquals(run.getCurrentLife(), 13);
        // Quandrix Reduction Primer: minimum -5
        assertEquals(RogueStandard.minimumDeckSize(run, 7), 40);
        run.addChestEffect(ChestEffect.STD_RELIC_QUANDRIX_REDUCTION_PRIMER);
        assertEquals(RogueStandard.minimumDeckSize(run, 7), 35);
        // Ankh of Amonkhet: +5 now, max 25
        run.setCurrentLife(18);
        ChestEffect.STD_RELIC_ANKH_OF_AMONKHET.applyEffect(run, new forge.gamemodes.rogue.effect.EffectResultContext());
        assertEquals(run.getMaxLife(), 25);
        assertEquals(run.getCurrentLife(), 23);
        // Arclight Feather: +2 after a win
        ChestEffect.STD_RELIC_ARCLIGHT_FEATHER.onMatchWin(run);
        assertEquals(run.getCurrentLife(), 25);
        // Merchant Urn, Bounty Map, Family Coin
        forge.gamemodes.rogue.effect.MatchRewardContext reward = new forge.gamemodes.rogue.effect.MatchRewardContext();
        ChestEffect.STD_RELIC_GHIRAPUR_MERCHANT_URN.onBeforeRewards(reward, run);
        assertEquals(reward.standardCoins, 10);
        forge.gamemodes.rogue.effect.CardRewardContext cards = new forge.gamemodes.rogue.effect.CardRewardContext(1);
        ChestEffect.STD_RELIC_THUNDER_JUNCTION_BOUNTY_MAP.onCardReward(cards, run);
        assertEquals(cards.additionalNonMythicCards, 1);
        forge.gamemodes.rogue.effect.BazaarContext bazaar = new forge.gamemodes.rogue.effect.BazaarContext();
        ChestEffect.STD_RELIC_CAPENNA_FAMILY_COIN.onBeforeBazaar(bazaar, run);
        assertEquals(bazaar.pricePercentAdjustment, -25);
        // Shattered Hedron and Shard of the Mightstone change the match setup
        RegisteredPlayer hero = new RegisteredPlayer(new Deck());
        RegisteredPlayer villain = new RegisteredPlayer(new Deck());
        villain.setStartingLife(20);
        int hand = hero.getStartingHand();
        ChestEffect.STD_RELIC_SHATTERED_HEDRON.onMatchStart(hero, villain, run);
        ChestEffect.STD_RELIC_SHARD_OF_THE_MIGHTSTONE.onMatchStart(hero, villain, run);
        assertEquals(villain.getStartingLife(), 17);
        assertEquals(hero.getStartingHand(), hand + 1);
    }

    @Test
    public void everyStandardRelicCardLoads() {
        for (ChestEffect e : ChestEffect.values()) {
            if (e.isStandardRelic() && e.getEffectCardReference() != null) {
                PaperCard pc = RogueConfig.getRogueCard(e.getEffectCardReference());
                assertNotNull(pc, e.getEffectCardReference());
                Game game = initAndCreateGame();
                Card c = Card.fromPaperCard(pc, game.getPlayers().get(1));
                assertTrue(c.getStaticAbilities().size() + c.getTriggers().size() + c.getReplacementEffects().size() > 0,
                    "rules parsed for " + pc.getName());
            }
        }
    }

    @Test
    public void coinTable() {
        assertEquals(RogueStandard.victoryCoins(0, 0, 8, false), 25);
        assertEquals(RogueStandard.victoryCoins(12, 3, 4, true), 25 + 4 + 6 + 10 + 3 + 8 + 40 + 20);
        assertEquals(RogueStandard.victoryCoins(6, 2, 6, false), 25 + 4 + 3 + 12);
        assertEquals(RogueStandard.victoryCoins(0, 0, 15, false), 25 - 9);
        assertEquals(RogueStandard.coinsToGold(25), 25);           // Rogue Standard keeps gold in GDD coins
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        assertEquals(run.getCurrentGold(), RogueStandard.STARTING_COINS);
        assertEquals(RogueStandard.victoryCoins(run, 35), 35);
        run.addChestEffect(ChestEffect.STD_DARK_TREASURY_OF_THE_OBZEDAT);
        assertEquals(RogueStandard.victoryCoins(run, 35), 52);    // +50%, rounded down
    }

    @Test
    public void stealFromDefeatedDeck() {
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_jace"));
        RoguePlanebound pb = RogueConfig.loadPlanebounds().get(0);
        Deck defeated = RogueConfig.loadPlaneboundDeck(pb);
        List<PaperCard> three = RogueStandard.stealOptions(run, defeated,
            RogueStandard.stealOptionCount(run, RoguePlaneboundType.NORMAL), new Random(1));
        assertEquals(three.size(), 3);
        assertEquals(three.stream().map(PaperCard::getName).distinct().count(), 3);
        assertTrue(three.stream().noneMatch(pc -> pc.getRules().getType().isBasicLand()));
        assertEquals(RogueStandard.stealOptionCount(run, RoguePlaneboundType.ELITE), 5);
        run.addChestEffect(ChestEffect.STD_RELIC_THUNDER_JUNCTION_BOUNTY_MAP);
        assertEquals(RogueStandard.stealOptionCount(run, RoguePlaneboundType.NORMAL), 4);
        // off-color cards may be taken in Rogue Standard (splash), and other basics are allowed
        PaperCard bolt = forge.model.FModel.getMagicDb().getCommonCards().getCard("Burst Lightning");
        assertTrue(run.canAddCardToDeck(bolt));
        assertEquals(run.basicLands().stream().map(PaperCard::getName).distinct().count(), 5);
    }

    // ------------------------------------------------------------------ generated data

    @Test
    public void standardDataLoadsAndIsLegal() {
        RogueStandard.setActive(true);
        List<RogueDeck> decks = RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard).toList();
        assertEquals(decks.size(), 52, "the first five characters and the 47 to be freed");
        for (RogueDeck d : decks) {
            Deck deck = d.getStartDeck();
            assertNotNull(d.getCommanderCardName());
            assertNull(RogueStandard.validateDeck(deck, 1), d.getName());
            // Twenty of the 47 have no card in Standard and play an older one (André, 28/12/2026); every other card is legal
            if (d.getUnlockOrder() == 0) {
                assertTrue(RogueStandard.isLegal(deck.getCommanders().get(0)), d.getCommanderCardName());
            }
            assertNotNull(RogueStandard.relicNameAndText(d.getStartingRelic()), d.getName() + " starts with " + d.getStartingRelic());
            for (PaperCard pc : deck.getMain().toFlatList()) {
                assertTrue(pc.getRules().getType().isBasicLand() || RogueStandard.isLegal(pc), pc.getName());
            }
            // A colorless deck is offered only colorless cards
            int offered = d.getRewardPoolCards().size();
            assertTrue(offered > (d.getColors().isColorless() ? 200 : 500), "reward pool of " + d.getName() + ": " + offered);
            for (PaperCard pc : d.getRewardPoolCards()) {
                assertTrue(RogueStandard.isLegal(pc), "reward " + pc.getName());
            }
            Deck match = RogueStandard.toMatchDeck(deck);
            assertTrue(match.get(DeckSection.Commander) == null || match.get(DeckSection.Commander).isEmpty());
            assertEquals(match.getMain().countAll(), 30);
        }

        List<RoguePlanebound> pbs = RogueConfig.loadPlanebounds();
        Map<RoguePlaneboundType, Long> byType = pbs.stream()
            .collect(Collectors.groupingBy(RoguePlanebound::type, Collectors.counting()));
        assertEquals(byType.get(RoguePlaneboundType.NORMAL).longValue(), 18);
        assertEquals(byType.get(RoguePlaneboundType.ELITE).longValue(), 6);
        assertEquals(byType.get(RoguePlaneboundType.BOSS).longValue(), 3);
        for (RoguePlanebound pb : pbs) {
            Deck deck = RogueConfig.loadPlaneboundDeck(pb);
            assertNotNull(deck, pb.deckPath());
            assertTrue(deck.getMain().countAll() >= 29, pb.deckPath());
            for (PaperCard pc : RogueStandard.toMatchDeck(deck).getMain().toFlatList()) {
                assertTrue(pc.getRules().getType().isBasicLand() || RogueStandard.isLegal(pc), pb.deckPath() + " " + pc.getName());
            }
        }

        RogueStandard.setActive(false);
        assertTrue(RogueConfig.loadPlanebounds().stream().noneMatch(pb -> pb.deckPath().contains("/std_")),
            "Rogue Commander runs never meet Standard opponents");
    }

    @Test
    public void runBansAndStandardBansAreExcluded() {
        for (String name : List.of("Bloodthirsty Conqueror", "Heartfire Hero", "Vivi Ornitier")) {
            PaperCard pc = forge.model.FModel.getMagicDb().getCommonCards().getCard(name);
            assertNotNull(pc, name);
            assertFalse(RogueStandard.isLegal(pc), name);
        }
        assertTrue(RogueStandard.isLegal(forge.model.FModel.getMagicDb().getCommonCards().getCard("Ajani, Caller of the Pride")));
        assertFalse(RogueStandard.isLegal(forge.model.FModel.getMagicDb().getCommonCards().getCard("Sol Ring")));
    }

    @Test
    public void pathsGenerateAndOfferRelicsOnlyInStandard() {
        RogueStandard.setActive(true);
        boolean sawRelic = false;
        for (int i = 0; i < 50; i++) {
            RogueRun run = new RogueRun(standardDeck("std_chandra"));
            RoguePathGenerator.generateRandomPath(run);
            for (RoguePathNode node : run.getPath().getNodes()) {
                if (node instanceof NodePlanebound pb) {
                    assertTrue(pb.getRoguePlanebound().deckPath().contains("/std_"), pb.getRoguePlanebound().deckPath());
                }
            }
            sawRelic |= ChestEffect.getAvailableEffects(run, null).stream().anyMatch(ChestEffect::isStandardRelic);
        }
        assertTrue(sawRelic);
        RogueStandard.setActive(false);
        RogueDeck commander = RogueConfig.loadRogueDecks().stream().filter(d -> !d.isStandard()).findFirst().orElseThrow();
        RogueRun cmd = new RogueRun(commander);
        assertTrue(ChestEffect.getAvailableEffects(cmd, null).stream().noneMatch(ChestEffect::isStandardRelic));
        // the original "Relic Of ..." Traits stay in Rogue Commander
        assertTrue(ChestEffect.getAvailableEffects(cmd, null).contains(ChestEffect.RELIC_OF_AGILITY));
        long standardRelics = Arrays.stream(ChestEffect.values()).filter(ChestEffect::isStandardRelic).count();
        assertEquals(standardRelics, 48 + 95);                     // 38 relics + 10 dark relics + 95 from NeoForge
        assertEquals(ChestEffect.values().length - ChestEffect.getAvailableEffects(cmd, null).size(), standardRelics);
    }

    // ------------------------------------------------------------------ relics (Traits)

    private Card relic(String name, Player p) {
        PaperCard pc = RogueConfig.getRogueCard("Rogue Relic - " + name);
        assertNotNull(pc, name);
        Card c = Card.fromPaperCard(pc, p);
        c.setGameTimestamp(p.getGame().getNextTimestamp());
        p.getZone(ZoneType.Command).add(c);
        return c;
    }

    private void libs(Player a, Player b) {
        for (int i = 0; i < 20; i++) {
            addCardToZone("Plains", a, ZoneType.Library);
            addCardToZone("Plains", b, ZoneType.Library);
        }
    }

    @Test
    public void staticRelics() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        relic("Shard of the Blackblade", p);
        relic("Serra's Aegis", p);
        relic("Garruk's Hunting Horn", p);
        relic("Ikorian Behemoth Hide", p);
        relic("Benalish War-Banner", p);
        relic("Shard of the Conflux", p);
        Card bears = addCard("Grizzly Bears", p);
        Card wurm = addCard("Craw Wurm", p);
        Card token = addToken("w_1_1_soldier", p);
        Card plains = addCard("Plains", p);
        game.getAction().checkStateEffects(true);
        assertEquals(bears.getNetPower(), 3);
        assertEquals(bears.getNetToughness(), 4);
        assertTrue(wurm.hasKeyword(Keyword.TRAMPLE));
        assertFalse(bears.hasKeyword(Keyword.TRAMPLE));
        assertTrue(wurm.hasKeyword(Keyword.WARD));
        assertEquals(token.getNetPower(), 3);
        assertEquals(plains.getManaAbilities().size(), 2);
    }

    @Test
    public void sunAndMoonDial() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        libs(p, opp);
        relic("Fragment of the Celestus", p);
        Card bears = addCard("Grizzly Bears", p);
        game.getAction().checkStateEffects(true);
        for (int i = 0; i < 4 && !game.isGameOver(); i++) {
            if (game.getPhaseHandler().isPlayerTurn(p)) {
                assertEquals(bears.getNetPower(), 3);
                assertEquals(bears.getNetToughness(), 2);
            } else {
                assertEquals(bears.getNetPower(), 2);
                assertEquals(bears.getNetToughness(), 3);
            }
            playUntilNextTurn(game);
        }
    }

    @Test
    public void emberTalismanWithLavaAxe() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        libs(p, opp);
        relic("Teachings of Keral Keep", p);
        for (int i = 0; i < 5; i++) addCard("Mountain", p);
        addCardToZone("Lava Axe", p, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        playUntilNextTurn(game);
        assertEquals(countCardsWithName(game, "Lava Axe", ZoneType.Graveyard), 1);
        assertEquals(opp.getLife(), 14);
    }

    @Test
    public void waningStarFirstCreatureOnly() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        libs(p, opp);
        relic("Yavimaya Seedpod", p);
        addCard("Forest", p);
        addCardToZone("Grizzly Bears", p, ZoneType.Hand);
        addCardToZone("Grizzly Bears", p, ZoneType.Hand);
        addCardToZone("Llanowar Elves", p, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        playUntilNextTurn(game);
        assertEquals(countCardsWithName(game, "Grizzly Bears", ZoneType.Battlefield)
            + countCardsWithName(game, "Llanowar Elves", ZoneType.Battlefield), 1);
    }

    @Test
    public void echoOfNyxAndUnderdogBanner() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        relic("Echo of Nyx", p);
        relic("Banner of Kytheon's Irregulars", p);
        Card bears = addCard("Grizzly Bears", p);
        addCard("Glorious Anthem", p);
        addCard("Grizzly Bears", opp);
        addCard("Grizzly Bears", opp);
        game.getAction().checkStateEffects(true);
        // 2 base +1 Anthem +1 Nyx (1 enchantment); life 20 = 20, so no underdog bonus yet
        assertEquals(bears.getNetPower(), 4);
        p.setLife(10, null);
        game.getAction().checkStateEffects(true);
        assertEquals(bears.getNetPower(), 6);                     // fewer creatures and less life: +2
    }

    @Test
    public void lifeseedAndHedgeCharm() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        libs(p, opp);
        relic("Gaea's Lifeseed", p);
        relic("Kor Hedge Charm", p);
        addCard("Forest", p);
        addCard("Forest", p);
        addCardToZone("Grizzly Bears", p, ZoneType.Hand);
        game.getAction().checkStateEffects(true);
        playUntilNextTurn(game);                                   // AI casts the Bears
        assertEquals(countCardsWithName(game, "Grizzly Bears", ZoneType.Battlefield), 1);
        assertEquals(p.getLife(), 21);
    }

    @Test
    public void hedgeCharmPreventsOneCombatDamage() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player opp = game.getPlayers().get(0);
        libs(p, opp);
        relic("Kor Hedge Charm", p);
        addCard("Craw Wurm", opp);                                 // 6/4, p has no blockers
        game.getAction().checkStateEffects(true);
        playUntilNextTurn(game);
        playUntilNextTurn(game);                                   // opponent's turn: attacks
        assertEquals(p.getLife(), 15);                             // 6 - 1 prevented
    }

    @Test
    public void powerPlayMakesThePlayerGoFirst() {
        for (int i = 0; i < 6; i++) {
            RegisteredPlayer villain = new RegisteredPlayer(basics("Swamp")).setPlayer(GamePlayerUtil.createAiPlayer("Villain", 1));
            RegisteredPlayer hero = new RegisteredPlayer(basics("Plains")).setPlayer(GamePlayerUtil.createAiPlayer("Hero", 0));
            hero.addExtraCardsInCommandZone(List.of(RogueStandard.powerPlay()));
            GameRules rules = new GameRules(GameType.RogueCommander);
            Match match = new Match(rules, List.of(villain, hero), "PowerPlay");
            Game game = match.createGame();
            match.startGame(game);
            assertEquals(game.getStartingPlayer().getName(), "Hero");
        }
    }

    private static Deck basics(String land) {
        Deck d = new Deck();
        d.getMain().add(forge.model.FModel.getMagicDb().getCommonCards().getCard(land), 30);
        return d;
    }

    // ------------------------------------------------------------------ opponent relics (balance lever)

    @Test
    public void opponentRelicsAreValidAndReachTheCommandZone() {
        RogueStandard.setActive(true);
        List<RoguePlanebound> pbs = RogueConfig.loadPlanebounds();
        assertEquals(pbs.size(), 27);
        int withRelics = 0;
        for (RoguePlanebound pb : pbs) {
            List<String> ids = RogueConfig.loadPlaneboundRelics(pb);
            int expected = pb.type() == RoguePlaneboundType.BOSS ? 3 : 2; // bosses: 1 since 09/12, 3 since 13/12 (life by act; at most 30%)
            assertEquals(ids.size(), expected, pb.deckPath());
            assertEquals(new java.util.HashSet<>(ids).size(), ids.size(), "no duplicate relic: " + pb.deckPath());
            for (String id : ids) {
                ChestEffect relic = ChestEffect.fromId(id);
                assertTrue(relic != null && relic.isStandardRelic(), id);
                assertTrue(relic.getEffectCardReference() != null, "relic has an emblem card: " + id);
            }
            RegisteredPlayer villain = new RegisteredPlayer(RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb)));
            RogueStandard.addOpponentRelics(ids, villain);
            int inCommand = 0;
            for (Object ignored : villain.getExtraCardsInCommandZone()) {
                inCommand++;
            }
            assertEquals(inCommand, expected, pb.deckPath());
            withRelics += ids.isEmpty() ? 0 : 1;
        }
        assertTrue(withRelics > 0);
    }

    // ------------------------------------------------------------------ AI vs AI (H2)

    /**
     * Plays each character against Standard opponents, AI on both sides, and prints the
     * Vigor each victory costs. Opt-in: -Drogue.sim=<games per pairing> (-Drogue.sim.opponents=<n>).
     */
    @Test
    public void simulateMatches() {
        int games = Integer.getInteger("rogue.sim", 0);
        if (games <= 0) {
            return;
        }
        int opponents = Integer.getInteger("rogue.sim.opponents", 6);
        MyRandom.getRandom().setSeed(20261209L);
        RogueStandard.setActive(true);
        List<RogueDeck> characters = RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard)
            .sorted(Comparator.comparing(RogueDeck::getName)).toList();
        List<RoguePlanebound> pbs = RogueConfig.loadPlanebounds().stream()
            .sorted(Comparator.comparing(RoguePlanebound::deckPath)).toList();
        // spread the sample over the tiers: first normals, later normals, elites, bosses
        List<RoguePlanebound> sample = new ArrayList<>();
        for (int i = 0; i < opponents; i++) {
            sample.add(pbs.get((int) Math.round(i * (pbs.size() - 1) / (double) Math.max(1, opponents - 1))));
        }
        StringBuilder report = new StringBuilder("ROGUE-SIM character | opponent | type | result | final life | vigor loss | turns\n");
        Map<String, int[]> totals = new TreeMap<>(); // wins, losses, vigorLossOnWins, draws
        List<String> cursesUsed = new ArrayList<>();
        for (RogueDeck c : characters) {
            for (RoguePlanebound pb : sample) {
                for (int g = 0; g < games; g++) {
                    RegisteredPlayer hero = new RegisteredPlayer(RogueStandard.toMatchDeck(c.getStartDeck()));
                    hero.setStartingLife(RogueStandard.startingLife(20));
                    hero.setPlayer(GamePlayerUtil.createAiPlayer("Hero", 0));
                    hero.addExtraCardsInCommandZone(List.of(RogueStandard.powerPlay()));
                    RegisteredPlayer villain = new RegisteredPlayer(RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb)));
                    villain.setStartingLife(RogueStandard.opponentStartingLife(pb.minRow() / 3 * 3 + 1, pb.type()));
                    villain.setPlayer(GamePlayerUtil.createAiPlayer("Villain", 1));
                    RogueStandard.addOpponentRelics(RogueConfig.loadPlaneboundRelics(pb), villain);
                    if (c.getStartingRelic() != null) {
                        ChestEffect.fromId(c.getStartingRelic()).onMatchStart(hero, villain, null);
                    }
                    String curseName = "";
                    if (pb.type() == RoguePlaneboundType.BOSS && !Boolean.getBoolean("rogue.sim.noCurses")) {
                        // each boss game draws one of the 15 curses, as the map does
                        forge.gamemodes.rogue.effect.StandardCurse[] curses = forge.gamemodes.rogue.effect.StandardCurse.values();
                        forge.gamemodes.rogue.effect.StandardCurse curse = curses[MyRandom.getRandom().nextInt(curses.length)];
                        curse.apply(hero, villain, null, MyRandom.getRandom());
                        cursesUsed.add(curse.getDisplayName());
                        curseName = " / " + curse.getDisplayName();
                    }
                    GameRules rules = new GameRules(GameType.RogueCommander);
                    rules.setGamesPerMatch(1);
                    rules.setSimTimeout(90);
                    Match match = new Match(rules, List.of(hero, villain), "RogueSim");
                    Game game = match.createGame();
                    game.setNoGUIUser();
                    try {
                        forge.view.TimeLimitedCodeBlock.runWithTimeout(() -> match.startGame(game), 90,
                            java.util.concurrent.TimeUnit.SECONDS);
                    } catch (Exception e) {
                        // timeout: counted as a draw below
                    }
                    int heroLife = 0;
                    for (Player pl : game.getRegisteredPlayers()) {
                        if ("Hero".equals(pl.getName())) heroLife = pl.getLife();
                    }
                    forge.game.GameOutcome outcome = game.getOutcome();
                    int[] t = totals.computeIfAbsent(c.getCommanderCardName(), k -> new int[4]);
                    int loss = RogueStandard.vigorLoss(20, heroLife);
                    String result;
                    if (outcome == null || outcome.isDraw()) {
                        result = "draw";
                        t[3]++;
                    } else if ("Hero".equals(outcome.getWinningLobbyPlayer().getName())) {
                        result = "win";
                        t[0]++;
                        t[2] += loss;
                    } else {
                        result = "loss";
                        t[1]++;
                    }
                    report.append(String.format("ROGUE-SIM %s | %s | %s | %s | %d | %d | %d%n", c.getCommanderCardName(),
                        pb.planeboundName(), pb.type() + curseName, result, heroLife, result.equals("win") ? loss : -1,
                        game.getPhaseHandler().getTurn()));
                }
            }
        }
        report.append("ROGUE-SIM summary: character | W-L-D | average Vigor lost per victory\n");
        for (Map.Entry<String, int[]> e : totals.entrySet()) {
            int[] t = e.getValue();
            report.append(String.format("ROGUE-SIM %s | %d-%d-%d | %.2f%n", e.getKey(), t[0], t[1], t[3],
                t[0] == 0 ? Double.NaN : t[2] / (double) t[0]));
        }
        System.out.println(report);
    }

    // ------------------------------------------------------------------ helpers

    /** GDD 3.11: a won battle pays its type's Echoes times (1 + loop). */
    @Test
    public void loopsMultiplyEchoes() {
        assertEquals(RogueStandard.echoReward(RoguePlaneboundType.NORMAL, 0), 2);
        assertEquals(RogueStandard.echoReward(RoguePlaneboundType.BOSS, 0), 10);
        assertEquals(RogueStandard.echoReward(RoguePlaneboundType.BOSS, 1), 20);
        assertEquals(RogueStandard.echoReward(RoguePlaneboundType.ELITE, 2), 12);
    }

    private static RogueDeck standardDeck(String id) {
        return RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getStartDeck().getName().toLowerCase(Locale.ROOT)
                .startsWith(idToName(id)))
            .findFirst().orElseThrow(() -> new AssertionError("no deck " + id));
    }

    private static String idToName(String id) {
        return switch (id) {
            case "std_ajani" -> "ajani";
            case "std_jace" -> "the theorist";
            case "std_liliana" -> "liliana";
            case "std_chandra" -> "chandra";
            default -> "garruk";
        };
    }
}
