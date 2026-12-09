package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.deck.CardPool;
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
import forge.gamemodes.rogue.path.NodeChest;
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
        assertEquals(RogueStandard.vigorLoss(20, 19), 1);   // ceil(1/3)
        assertEquals(RogueStandard.vigorLoss(20, 17), 1);   // ceil(3/3)
        assertEquals(RogueStandard.vigorLoss(20, 16), 2);   // ceil(4/3)
        assertEquals(RogueStandard.vigorLoss(20, 1), 7);    // ceil(19/3)
        assertEquals(RogueStandard.minimumDeckSize(1), 30);
        assertEquals(RogueStandard.minimumDeckSize(2), 30);
        assertEquals(RogueStandard.minimumDeckSize(3), 35);
        assertEquals(RogueStandard.minimumDeckSize(5), 40);
        assertEquals(RogueStandard.minimumDeckSize(6), 40);
        assertEquals(RogueStandard.opponentStartingLife(RoguePlaneboundType.NORMAL), 20);
        assertEquals(RogueStandard.opponentStartingLife(RoguePlaneboundType.BOSS), 25);
        assertEquals(RogueStandard.victoryHeal(RoguePlaneboundType.NORMAL), 2);
        assertEquals(RogueStandard.victoryHeal(RoguePlaneboundType.ELITE), 6);
    }

    @Test
    public void persistMatchLifeUsesVigor() {
        RogueStandard.setActive(true);
        RogueRun run = new RogueRun(standardDeck("std_ajani"));
        assertTrue(run.isStandard());
        assertEquals(run.getCurrentLife(), 20);
        run.setStandardMatchStartLife(20);
        run.persistMatchLife(12);                 // took 8 -> lose 3 Vigor
        assertEquals(run.getCurrentLife(), 17);
        run.setStandardMatchStartLife(RogueStandard.startingLife(17)); // 18
        run.persistMatchLife(18);                 // untouched
        assertEquals(run.getCurrentLife(), 17);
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

    // ------------------------------------------------------------------ generated data

    @Test
    public void standardDataLoadsAndIsLegal() {
        RogueStandard.setActive(true);
        List<RogueDeck> decks = RogueConfig.loadRogueDecks().stream().filter(RogueDeck::isStandard).toList();
        assertEquals(decks.size(), 5, "five Rogue Standard characters");
        for (RogueDeck d : decks) {
            Deck deck = d.getStartDeck();
            assertNotNull(d.getCommanderCardName());
            assertNull(RogueStandard.validateDeck(deck, 1), d.getName());
            assertTrue(RogueStandard.isLegal(deck.getCommanders().get(0)), d.getCommanderCardName());
            for (PaperCard pc : deck.getMain().toFlatList()) {
                assertTrue(pc.getRules().getType().isBasicLand() || RogueStandard.isLegal(pc), pc.getName());
            }
            assertTrue(d.getRewardPoolCards().size() > 500, "reward pool of " + d.getName());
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
            assertTrue(deck.getMain().countAll() >= 39, pb.deckPath());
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
        assertEquals(ChestEffect.values().length - ChestEffect.getAvailableEffects(cmd, null).size(), 10);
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
        for (RogueDeck c : characters) {
            for (RoguePlanebound pb : sample) {
                for (int g = 0; g < games; g++) {
                    RegisteredPlayer hero = new RegisteredPlayer(RogueStandard.toMatchDeck(c.getStartDeck()));
                    hero.setStartingLife(RogueStandard.startingLife(20));
                    hero.setPlayer(GamePlayerUtil.createAiPlayer("Hero", 0));
                    RegisteredPlayer villain = new RegisteredPlayer(RogueStandard.toMatchDeck(RogueConfig.loadPlaneboundDeck(pb)));
                    villain.setStartingLife(RogueStandard.opponentStartingLife(pb.type()));
                    villain.setPlayer(GamePlayerUtil.createAiPlayer("Villain", 1));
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
                        pb.planeboundName(), pb.type(), result, heroLife, result.equals("win") ? loss : -1,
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
