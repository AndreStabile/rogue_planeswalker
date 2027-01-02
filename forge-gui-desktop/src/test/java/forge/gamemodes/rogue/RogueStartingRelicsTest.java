package forge.gamemodes.rogue;

import com.google.common.eventbus.Subscribe;
import forge.ai.AITest;
import forge.ai.ComputerUtil;
import forge.card.MagicColor;
import forge.deck.Deck;
import forge.game.Game;
import forge.game.GameRules;
import forge.game.GameType;
import forge.game.Match;
import forge.game.card.Card;
import forge.game.card.CardLists;
import forge.game.card.CounterEnumType;
import forge.game.event.GameEventScry;
import forge.game.keyword.Keyword;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.player.RegisteredPlayer;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.effect.CardRewardContext;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.MatchRewardContext;
import forge.gamemodes.rogue.effect.RogueEffectComposite;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import forge.model.FModel;
import forge.player.GamePlayerUtil;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The relic each character starts with does what its text says (André, 01/01/2027). Every game here begins as a battle
 * of a run does: the relic goes to the command zone through the character's own starting relic, before the first turn.
 */
public class RogueStartingRelicsTest extends AITest {
    /** Ends a game once its scenario has been checked. */
    private static final class Checked extends RuntimeException {
        Checked() {
            super(null, null, false, false);
        }
    }

    private interface Scenario {
        void check(Game game, Player hero, Player villain);
    }

    private static final Set<String> TRIED = new TreeSet<>();

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    /** A game of two decks of basic lands, with the character's relic on the hero's side. */
    private static void play(String relicId, List<String> extra, Scenario scenario) {
        RogueStandard.setActive(true);
        ChestEffect relic = ChestEffect.fromId(relicId);
        assertNotNull(relic, relicId);
        TRIED.add(relicId);
        Deck deck = lands();
        extra.forEach(name -> deck.getMain().add(FModel.getMagicDb().getCommonCards().getCard(name), 1));
        RegisteredPlayer hero = new RegisteredPlayer(deck).setPlayer(GamePlayerUtil.createAiPlayer("Hero", 0));
        hero.addExtraCardsInCommandZone(List.of(RogueStandard.powerPlay()));
        RegisteredPlayer villain = new RegisteredPlayer(lands()).setPlayer(GamePlayerUtil.createAiPlayer("Villain", 1));
        relic.onMatchStart(hero, villain, null);
        Match match = new Match(new GameRules(GameType.RogueCommander), List.of(hero, villain), "Relic");
        Game game = match.createGame();
        try {
            match.startGame(game, () -> {
                Player p = game.getPlayers().stream().filter(x -> x.getRegisteredPlayer() == hero).findFirst().orElseThrow();
                Player o = game.getPlayers().stream().filter(x -> x.getRegisteredPlayer() == villain).findFirst().orElseThrow();
                assertEquals(game.getPhaseHandler().getPlayerTurn(), p);
                scenario.check(game, p, o);
                throw new Checked();
            });
            throw new AssertionError("the scenario never ran");
        } catch (Checked done) {
            // the scenario passed
        }
    }

    private static void play(String relicId, Scenario scenario) {
        play(relicId, List.of(), scenario);
    }

    private static Deck lands() {
        Deck d = new Deck();
        d.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Swamp"), 20);
        d.getMain().add(FModel.getMagicDb().getCommonCards().getCard("Mountain"), 20);
        return d;
    }

    /** Plays on until this player's next such step has begun and its triggers are done. */
    private void reach(Game game, Player turn, PhaseType phase) {
        int guard = 0;
        boolean left = !game.getPhaseHandler().is(phase, turn);
        while (!left || !game.getPhaseHandler().is(phase, turn)) {
            game.getPhaseHandler().mainLoopStep();
            left |= !game.getPhaseHandler().is(phase, turn);
            assertTrue(guard++ < 3000 && !game.isGameOver(), "never reached " + phase);
        }
        settle(game);
    }

    private static void settle(Game game) {
        game.getAction().checkStateEffects(true);
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();
        while (!game.getStack().isEmpty()) {
            game.getStack().resolveStack();
            game.getAction().checkStateEffects(true);
            game.getStack().addAllTriggeredAbilitiesToStack();
        }
    }

    private Card put(Game game, String name, Player p) {
        Card c = addCard(name, p);
        c.setSickness(false);
        game.getAction().checkStateEffects(true);
        return c;
    }

    private static void kill(Game game, Card c) {
        game.getAction().destroy(c, null, true, null);
        settle(game);
    }

    /** Casts a card for its cost, choosing what it targets. Leaves it on the stack. Returns the lands it tapped. */
    private int cast(Game game, Player p, String name, Object target) {
        Card c = addCardToZone(name, p, ZoneType.Hand);
        SpellAbility sa = c.getFirstSpellAbility();
        sa.setActivatingPlayer(p);
        int before = untapped(p);
        assertTrue(ComputerUtil.handlePlayingSpellAbility(p, sa, s -> aim(s, target)), name + " could not be cast");
        return before - untapped(p);
    }

    private static void aim(SpellAbility sa, Object target) {
        if (target instanceof Card) sa.getTargets().add((Card) target);
        if (target instanceof Player) sa.getTargets().add((Player) target);
    }

    private static int untapped(Player p) {
        return CardLists.count(p.getLandsInPlay(), Card::isUntapped);
    }

    private static int hand(Player p) {
        return p.getCardsIn(ZoneType.Hand).size();
    }

    private static int counters(Card c) {
        return c.getCounters(CounterEnumType.P1P1);
    }

    private static boolean relicInPlay(Player p) {
        return p.getCardsIn(ZoneType.Command).stream().anyMatch(c -> c.getName().startsWith("Rogue Relic"));
    }

    private void keyword(String relicId, Keyword keyword) {
        play(relicId, (game, p, o) -> {
            Card mine = put(game, "Grizzly Bears", p);
            Card token = addToken("w_1_1_soldier", p);
            Card theirs = put(game, "Grizzly Bears", o);
            assertTrue(mine.hasKeyword(keyword), relicId);
            assertTrue(token.hasKeyword(keyword), relicId + " on a token");
            assertFalse(theirs.hasKeyword(keyword), relicId + " helps the opponent");
        });
    }

    private void size(String relicId, int power, int toughness) {
        play(relicId, (game, p, o) -> {
            Card mine = put(game, "Craw Wurm", p);
            Card theirs = put(game, "Craw Wurm", o);
            assertEquals(mine.getNetPower() - 6, power, relicId);
            assertEquals(mine.getNetToughness() - 4, toughness, relicId);
            assertEquals(theirs.getNetPower(), 6);
            assertEquals(theirs.getNetToughness(), 4);
        });
    }

    // ------------------------------------------------------------------ always on

    @Test
    public void creaturesHaveTheKeyword() {
        keyword("std_relic_neo_berserkers_mask", Keyword.MENACE);        // Angrath
        keyword("std_relic_neo_stampede_idol", Keyword.TRAMPLE);         // Huatli
        keyword("std_relic_neo_sunlit_aegis", Keyword.LIFELINK);         // Sorin
        keyword("std_relic_neo_canopy_mantle", Keyword.REACH);           // Vivien
        keyword("std_relic_neo_serpent_coil", Keyword.DEATHTOUCH);       // Vraska
    }

    @Test
    public void creaturesChangeSize() {
        size("std_relic_neo_sharpened_fang", 1, 0);                      // Domri
        size("std_relic_neo_hunters_charm", 0, 2);                       // Jiang Yanggu
        size("std_dark_etherium_glass_plate", 2, -1);                    // Tezzeret
        size("std_relic_garruks_hunting_horn", 1, 1);                    // Garruk
    }

    @Test
    public void onlyTheRightCreaturesAreHelped() {
        play("std_relic_benalish_war_banner", (game, p, o) -> {          // Ajani
            Card bears = put(game, "Grizzly Bears", p);
            Card token = addToken("w_1_1_soldier", p);
            Card other = addToken("w_1_1_soldier", o);
            game.getAction().checkStateEffects(true);
            assertEquals(List.of(bears.getNetPower(), token.getNetPower(), token.getNetToughness(), other.getNetPower()), List.of(2, 2, 1, 1));
        });
        play("std_relic_garruks_hunting_horn", (game, p, o) -> {         // Garruk
            Card bears = put(game, "Grizzly Bears", p);
            Card wurm = put(game, "Craw Wurm", p);
            assertTrue(wurm.hasKeyword(Keyword.TRAMPLE));
            assertFalse(bears.hasKeyword(Keyword.TRAMPLE));
            assertEquals(bears.getNetPower(), 2);
            bears.addCounterInternal(CounterEnumType.P1P1, 2, p, false, null, null);
            game.getAction().checkStateEffects(true);
            assertEquals(bears.getNetPower(), 5, "a creature that grows to power 4 is helped too");
            assertTrue(bears.hasKeyword(Keyword.TRAMPLE));
        });
        play("std_relic_ikorian_behemoth_hide", (game, p, o) -> {        // Lukka
            assertTrue(put(game, "Craw Wurm", p).hasKeyword(Keyword.WARD));
            assertFalse(put(game, "Grizzly Bears", p).hasKeyword(Keyword.WARD));
        });
        play("std_relic_neo_skyreef_shell", (game, p, o) -> {            // Mu Yanling
            assertEquals(put(game, "Storm Crow", p).getNetPower(), 2);
            assertEquals(put(game, "Grizzly Bears", p).getNetPower(), 2);
            assertEquals(put(game, "Storm Crow", o).getNetPower(), 1);
        });
        play("std_relic_fragment_of_the_celestus", (game, p, o) -> {     // Arlinn
            Card bears = put(game, "Grizzly Bears", p);
            assertEquals(List.of(bears.getNetPower(), bears.getNetToughness()), List.of(3, 2));
            reach(game, o, PhaseType.MAIN1);
            assertEquals(List.of(bears.getNetPower(), bears.getNetToughness()), List.of(2, 3));
        });
        play("std_relic_banner_of_kytheons_irregulars", (game, p, o) -> { // Gideon
            Card bears = put(game, "Grizzly Bears", p);
            put(game, "Grizzly Bears", o);
            p.setLife(10, null);
            game.getAction().checkStateEffects(true);
            assertEquals(bears.getNetPower(), 2, "as many creatures as the opponent");
            put(game, "Grizzly Bears", o);
            assertEquals(bears.getNetPower(), 4);
            p.setLife(25, null);
            game.getAction().checkStateEffects(true);
            assertEquals(bears.getNetPower(), 2, "more life than the opponent");
        });
    }

    // Lukka: the opponent pays {1} more or the spell is countered
    @Test
    public void wardIsAsked() {
        play("std_relic_ikorian_behemoth_hide", (game, p, o) -> {
            Card wurm = put(game, "Craw Wurm", p);
            put(game, "Swamp", o);
            put(game, "Swamp", o);
            reach(game, p, PhaseType.MAIN1);
            cast(game, o, "Doom Blade", wurm);
            settle(game);
            assertTrue(wurm.isInPlay(), "Doom Blade with nothing left for ward still killed the creature");
        });
    }

    @Test
    public void spellsCostLess() {
        play("std_relic_neo_tinkers_gear", (game, p, o) -> {             // Karn
            for (int i = 0; i < 8; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN1);
            int lands = untapped(p);
            assertEquals(cast(game, p, "Darksteel Ingot", null), 2, "an artifact of cost 3, with " + lands + " lands");
            settle(game);
            assertEquals(cast(game, p, "Hill Giant", null), 4, "a spell that is not an artifact");
        });
        play("std_relic_neo_echoing_cadence", (game, p, o) -> {          // Narset
            for (int i = 0; i < 14; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN1);
            assertEquals(cast(game, p, "Hill Giant", null), 4, "first spell");
            settle(game);
            assertEquals(cast(game, p, "Hill Giant", null), 3, "second spell");
            settle(game);
            assertEquals(cast(game, p, "Hill Giant", null), 4, "third spell");
        });
    }

    // Kiora
    @Test
    public void oneMoreLandEachTurn() {
        play("std_relic_neo_pathfinders_map", (game, p, o) -> {
            assertEquals(p.getMaxLandPlays(), 2);
            assertEquals(o.getMaxLandPlays(), 1);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getLandsInPlay().size(), 2);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getLandsInPlay().size(), 4);
        });
    }

    // ------------------------------------------------------------------ at the start of the battle

    @Test
    public void startOfTheBattle() {
        play("std_relic_neo_recruiters_pennant", (game, p, o) -> {       // Elspeth
            settle(game);
            List<Card> mine = new ArrayList<>(p.getCreaturesInPlay());
            assertEquals(mine.size(), 1);
            assertTrue(mine.get(0).isToken() && mine.get(0).getType().hasSubtype("Human") && mine.get(0).isWhite());
            assertEquals(List.of(mine.get(0).getNetPower(), mine.get(0).getNetToughness()), List.of(1, 1));
            assertEquals(o.getCreaturesInPlay().size(), 0);
        });
        play("std_relic_neo_forgefathers_anvil", Collections.nCopies(4, "Bonesplitter"), (game, p, o) -> { // Nahiri
            settle(game);
            assertEquals(CardLists.count(p.getCardsIn(ZoneType.Battlefield), c -> c.getName().equals("Bonesplitter")), 1);
            assertEquals(p.getCardsIn(ZoneType.Library).size() + hand(p), 43, "it came from the library");
        });
        play("std_relic_neo_wildwood_compass", Collections.nCopies(20, "Forest"), (game, p, o) -> { // Nissa
            settle(game);
            assertEquals(p.getLandsInPlay().size(), 1);
            assertEquals(p.getLandsInPlay().get(0).getName(), "Forest");
            assertTrue(p.getLandsInPlay().get(0).isTapped());
            assertEquals(p.getCardsIn(ZoneType.Library).size() + hand(p), 59, "it came from the library");
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getLandsInPlay().size(), 2, "the Forest does not use the turn's land");
        });
    }

    // ------------------------------------------------------------------ every turn

    @Test
    public void upkeepRelics() {
        play("std_relic_mardu_war_drum", (game, p, o) -> {               // Chandra
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(List.of(p.getLife(), o.getLife()), List.of(20, 19));
            reach(game, o, PhaseType.END_OF_TURN);
            assertEquals(o.getLife(), 19);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(o.getLife(), 18);
        });
        play("std_relic_neo_rotting_hourglass", (game, p, o) -> {        // Ashiok
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(List.of(o.getCardsIn(ZoneType.Graveyard).size(), p.getCardsIn(ZoneType.Graveyard).size()), List.of(1, 0));
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(o.getCardsIn(ZoneType.Graveyard).size(), 2);
        });
        play("std_relic_neo_hungering_skull", (game, p, o) -> {          // Ob Nixilis
            int cards = hand(p);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(List.of(hand(p), p.getLife(), o.getLife()), List.of(cards + 1, 19, 20));
        });
        play("std_relic_neo_pilgrims_chalice", (game, p, o) -> {         // Will
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(p.getLife(), 21);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(List.of(p.getLife(), o.getLife()), List.of(22, 20));
        });
        play("std_relic_watch_of_the_thraben_gate", (game, p, o) -> {    // Teyo
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(p.getCreaturesInPlay().size(), 1);
            Card wall = p.getCreaturesInPlay().get(0);
            assertEquals(List.of(wall.getNetPower(), wall.getNetToughness()), List.of(0, 4));
            assertTrue(wall.hasKeyword(Keyword.DEFENDER) && wall.getType().hasSubtype("Wall"));
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(p.getCreaturesInPlay().size(), 1, "only in the first upkeep");
        });
    }

    /** Counts the cards a player looks at with scry. */
    public static final class Scries {
        private int cards;

        @Subscribe
        public void scry(GameEventScry event) {
            cards += event.toTop() + event.toBottom();
        }
    }

    @Test
    public void scryRelics() {
        play("std_relic_lens_of_meletis", (game, p, o) -> {              // Jace
            Scries scries = new Scries();
            game.subscribeToEvents(scries);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(scries.cards, 1);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(scries.cards, 2);
        });
        play("std_dark_archive_of_lost_tolaria", (game, p, o) -> {       // Teferi
            Scries scries = new Scries();
            game.subscribeToEvents(scries);
            reach(game, p, PhaseType.UPKEEP);
            assertEquals(scries.cards, 2);
            assertEquals(List.of(p.getMaxHandSize(), o.getMaxHandSize()), List.of(4, 7));
            for (int i = 0; i < 4; i++) addCardToZone("Swamp", p, ZoneType.Hand);
            reach(game, o, PhaseType.UPKEEP);
            assertEquals(hand(p), 4, "cards kept after the first turn");
        });
    }

    @Test
    public void manaRelics() {
        play("std_relic_neo_wellspring_stone", (game, p, o) -> {         // Koth
            for (int turn = 0; turn < 2; turn++) {
                reach(game, p, PhaseType.MAIN1);
                assertEquals(p.getManaPool().totalMana(), 1);
            }
            reach(game, o, PhaseType.MAIN1);
            assertEquals(o.getManaPool().totalMana() + p.getManaPool().totalMana(), 0);
        });
        play("std_relic_neo_midnight_offering", (game, p, o) -> {        // Dihada
            reach(game, p, PhaseType.MAIN1);
            assertEquals(p.getManaPool().totalMana(), 3);
            assertEquals(p.getManaPool().getAmountOfColor(MagicColor.BLACK), 3);
            reach(game, p, PhaseType.MAIN1);
            assertEquals(p.getManaPool().totalMana(), 0, "only in the first turn");
        });
    }

    // Quintorius: on the third and the sixth turn
    @Test
    public void everyThirdTurn() {
        play("std_relic_akroan_medal_of_valor", (game, p, o) -> {
            Card wall = put(game, "Wall of Stone", p);
            List<Integer> counters = new ArrayList<>();
            for (int turn = 1; turn <= 6; turn++) {
                reach(game, p, PhaseType.COMBAT_BEGIN);
                counters.add(counters(wall));
            }
            assertEquals(counters, List.of(0, 0, 2, 2, 2, 4));
        });
    }

    @Test
    public void endStepRelics() {
        play("std_relic_neo_charnel_mound", (game, p, o) -> {            // Grist
            for (int i = 0; i < 6; i++) addCardToZone("Swamp", p, ZoneType.Graveyard);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getCreaturesInPlay().size(), 0, "six cards in the graveyard");
            while (p.getCardsIn(ZoneType.Graveyard).size() < 7) addCardToZone("Swamp", p, ZoneType.Graveyard);
            reach(game, o, PhaseType.END_OF_TURN);
            assertEquals(p.getCreaturesInPlay().size(), 0, "only in the owner's turn");
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getCreaturesInPlay().size(), 1);
            Card zombie = p.getCreaturesInPlay().get(0);
            assertTrue(zombie.getType().hasSubtype("Zombie") && zombie.isBlack());
            assertEquals(List.of(zombie.getNetPower(), zombie.getNetToughness()), List.of(2, 2));
        });
        play("std_relic_page_of_tamiyos_journal", (game, p, o) -> {      // Tamiyo
            reach(game, p, PhaseType.MAIN2);
            int kept = hand(p);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(hand(p), kept, "cards in hand, no draw");
            reach(game, p, PhaseType.MAIN2);
            new ArrayList<>(p.getCardsIn(ZoneType.Hand)).forEach(c -> game.getAction().moveToLibrary(c, null));
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(hand(p), 1);
        });
        play("std_relic_biblioplex_quill", (game, p, o) -> {             // Ral
            for (int i = 0; i < 6; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN2);
            cast(game, p, "Shock", o);
            settle(game);
            int cards = hand(p);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(hand(p), cards, "one spell, no draw");
            reach(game, p, PhaseType.MAIN2);
            cast(game, p, "Shock", o);
            cast(game, p, "Shock", o);
            settle(game);
            cards = hand(p);
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(hand(p), cards + 1);
        });
    }

    // Venser: the computer may refuse, so only what happens when it accepts is checked here
    @Test
    public void theLanternReturnsWhatItExiles() {
        play("std_relic_neo_shepherds_lantern", (game, p, o) -> {
            Card elves = put(game, "Elvish Visionary", p);
            reach(game, p, PhaseType.MAIN2);
            int cards = hand(p);
            long before = p.getCardsIn(ZoneType.Battlefield).size();
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(p.getCardsIn(ZoneType.Battlefield).size(), before);
            int drawn = hand(p) - cards;
            boolean blinked = p.getCreaturesInPlay().get(0) != elves;
            assertEquals(drawn, blinked ? 1 : 0, "the Visionary draws only when it comes back");
        });
    }

    // ------------------------------------------------------------------ attacks

    @Test
    public void attackRelics() {
        play("std_relic_neo_heralds_laurel", (game, p, o) -> {           // Basri
            Card bears = put(game, "Grizzly Bears", p);
            reach(game, p, PhaseType.MAIN2);
            assertEquals(o.getLife(), 18);
            assertEquals(counters(bears), 1);
            assertTrue(bears.isRenowned());
            bears.setTapped(false);
            reach(game, p, PhaseType.MAIN2);
            assertEquals(o.getLife(), 15);
            assertEquals(counters(bears), 1, "renown works once");
        });
        play("std_relic_neo_vanguards_gauntlet", (game, p, o) -> {       // Samut
            Card bears = put(game, "Grizzly Bears", p);
            Card wall = put(game, "Wall of Stone", p);
            assertFalse(bears.hasKeyword(Keyword.FIRST_STRIKE));
            reach(game, p, PhaseType.COMBAT_DECLARE_ATTACKERS);
            assertTrue(game.getCombat().isAttacking(bears));
            assertTrue(bears.hasKeyword(Keyword.FIRST_STRIKE));
            assertFalse(wall.hasKeyword(Keyword.FIRST_STRIKE));
            reach(game, p, PhaseType.MAIN2);
            assertEquals(o.getLife(), 18);
            assertFalse(bears.hasKeyword(Keyword.FIRST_STRIKE));
        });
        play("std_relic_neo_rummagers_torch", (game, p, o) -> {          // Daretti
            put(game, "Grizzly Bears", p);
            reach(game, p, PhaseType.COMBAT_BEGIN);
            int cards = hand(p);
            int library = p.getCardsIn(ZoneType.Library).size();
            reach(game, p, PhaseType.MAIN2);
            int drawn = library - p.getCardsIn(ZoneType.Library).size();
            assertEquals(o.getLife(), 18);
            assertEquals(hand(p), cards);
            assertEquals(p.getCardsIn(ZoneType.Graveyard).size(), drawn);
        });
    }

    // not a starting relic: it counted tokens through the same mistake Liliana's relic had
    @Test
    public void theMusterHornDoesNotCountTokens() {
        play("std_relic_neo_muster_horn", (game, p, o) -> {
            addToken("w_1_1_soldier", p).setSickness(false);
            addToken("w_1_1_soldier", p).setSickness(false);
            put(game, "Grizzly Bears", p);
            reach(game, p, PhaseType.COMBAT_BEGIN);
            int cards = hand(p);
            reach(game, p, PhaseType.MAIN2);
            assertEquals(o.getLife(), 16, "all three attacked");
            assertEquals(hand(p), cards, "one nontoken creature is not two");
        });
        play("std_relic_neo_muster_horn", (game, p, o) -> {
            put(game, "Grizzly Bears", p);
            put(game, "Grizzly Bears", p);
            reach(game, p, PhaseType.COMBAT_BEGIN);
            int cards = hand(p);
            reach(game, p, PhaseType.MAIN2);
            assertEquals(o.getLife(), 16);
            assertEquals(hand(p), cards + 1);
        });
    }

    // ------------------------------------------------------------------ deaths

    @Test
    public void deathRelics() {
        play("std_relic_orzhov_debt_ledger", (game, p, o) -> {           // Liliana
            reach(game, p, PhaseType.MAIN2);
            int cards = hand(p);
            kill(game, addToken("w_1_1_soldier", p));
            assertEquals(hand(p), cards, "a token");
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(hand(p), cards, "the opponent's creature");
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(hand(p), cards + 1);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(hand(p), cards + 1, "once each turn");
            reach(game, o, PhaseType.MAIN2);
            cards = hand(p);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(hand(p), cards + 1, "the next turn");
        });
        play("std_relic_neo_gravecallers_tithe", (game, p, o) -> {       // Kaya
            reach(game, p, PhaseType.MAIN2);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(p.getLife(), 20);
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(p.getLife(), 21);
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(p.getLife(), 21, "once each turn");
            reach(game, o, PhaseType.MAIN2);
            kill(game, addToken("w_1_1_soldier", o));
            assertEquals(p.getLife(), 22);
        });
        play("std_relic_neo_widows_toll", (game, p, o) -> {              // Nicol Bolas
            reach(game, p, PhaseType.MAIN2);
            int mine = hand(p);
            int theirs = hand(o);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(List.of(hand(p), hand(o)), List.of(mine, theirs));
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(List.of(hand(p), hand(o)), List.of(mine, theirs - 1));
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(hand(o), theirs - 1, "once each turn");
        });
        play("std_relic_neo_firebrand_urn", (game, p, o) -> {            // Tibalt
            reach(game, p, PhaseType.MAIN2);
            kill(game, put(game, "Grizzly Bears", o));
            assertEquals(o.getLife(), 20);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(o.getLife(), 19);
            kill(game, put(game, "Grizzly Bears", p));
            assertEquals(List.of(p.getLife(), o.getLife()), List.of(20, 18));
        });
    }

    // ------------------------------------------------------------------ spells, draws and lands

    @Test
    public void spellRelics() {
        play("std_relic_neo_kindlers_flint", (game, p, o) -> {           // Jaya
            for (int i = 0; i < 8; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN2);
            cast(game, p, "Hill Giant", null);
            settle(game);
            assertEquals(o.getLife(), 20, "a creature spell");
            cast(game, p, "Shock", o);
            settle(game);
            assertEquals(o.getLife(), 17);
            cast(game, p, "Shock", o);
            settle(game);
            assertEquals(o.getLife(), 15, "once each turn");
        });
        play("std_relic_neo_scholars_quill", (game, p, o) -> {           // Kasmina
            for (int i = 0; i < 4; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN2);
            int cards = hand(p);
            cast(game, p, "Shock", o);
            settle(game);
            assertEquals(hand(p), cards + 1);
            assertFalse(relicInPlay(p));
            cast(game, p, "Shock", o);
            settle(game);
            assertEquals(hand(p), cards + 1, "only the first of the battle");
        });
        play("std_relic_dragonlords_ward", (game, p, o) -> {             // Sarkhan
            for (int i = 0; i < 6; i++) put(game, "Mountain", o);
            Card wurm = put(game, "Craw Wurm", p);
            Card bears = put(game, "Grizzly Bears", p);
            reach(game, p, PhaseType.MAIN2);
            cast(game, o, "Shock", bears);
            settle(game);
            assertFalse(bears.isInPlay(), "a cheap creature is not protected");
            assertTrue(relicInPlay(p));
            cast(game, o, "Shock", wurm);
            settle(game);
            assertEquals(wurm.getDamage(), 0);
            assertFalse(relicInPlay(p));
            cast(game, o, "Shock", wurm);
            settle(game);
            assertEquals(wurm.getDamage(), 2, "once each game");
        });
        play("std_relic_rakdos_escape_clause", (game, p, o) -> {         // Rowan
            for (int i = 0; i < 4; i++) put(game, "Swamp", p);
            Card greed = put(game, "Greed", p);
            reach(game, p, PhaseType.MAIN2);
            for (int after : new int[] {20, 18}) {
                SpellAbility draw = greed.getSpellAbilities().stream().filter(SpellAbility::isActivatedAbility).findFirst().orElseThrow();
                draw.setActivatingPlayer(p);
                assertTrue(ComputerUtil.handlePlayingSpellAbility(p, draw, null));
                settle(game);
                assertEquals(p.getLife(), after);
            }
            assertFalse(relicInPlay(p));
        });
    }

    @Test
    public void drawAndEntryRelics() {
        play("std_relic_neo_mindwell_charm", (game, p, o) -> {           // Kaito
            Card wall = put(game, "Wall of Stone", p);
            reach(game, p, PhaseType.MAIN1);
            reach(game, p, PhaseType.MAIN1);
            assertEquals(counters(wall), 0, "the draw of the turn does not count");
            p.drawCards(1);
            settle(game);
            assertEquals(counters(wall), 1);
            p.drawCards(2);
            settle(game);
            assertEquals(counters(wall), 3);
            reach(game, o, PhaseType.MAIN1);
            o.drawCards(1);
            settle(game);
            assertEquals(counters(wall), 3, "the opponent's draws do not count");
            p.drawCards(1);
            settle(game);
            assertEquals(counters(wall), 4, "a draw in the opponent's turn");
        });
        play("std_relic_neo_mossgrown_sigil", (game, p, o) -> {          // Tyvar
            for (int i = 0; i < 12; i++) put(game, "Mountain", p);
            reach(game, p, PhaseType.MAIN2);
            cast(game, p, "Hill Giant", null);
            settle(game);
            cast(game, p, "Hill Giant", null);
            settle(game);
            assertEquals(p.getCreaturesInPlay().stream().mapToInt(RogueStartingRelicsTest::counters).sorted().boxed().toList(), List.of(0, 1));
        });
        play("std_relic_neo_rootsong_horn", (game, p, o) -> {            // Wrenn
            reach(game, p, PhaseType.END_OF_TURN);
            assertEquals(List.of(p.getLandsInPlay().size(), p.getLife()), List.of(1, 21));
            reach(game, o, PhaseType.END_OF_TURN);
            assertEquals(List.of(p.getLife(), o.getLife()), List.of(21, 20));
        });
    }

    // ------------------------------------------------------------------ outside the battle

    @Test
    public void rewardRelics() {
        RogueRun dovin = run("std_relic_azorius_efficiency_writ");
        int minimum = RogueStandard.minimumDeckSize(dovin, dovin.getCurrentBattleNumber());
        assertEquals(RogueStandard.countMain(dovin.getCurrentDeck()), minimum, "the starting deck is at the minimum");
        assertEquals(coins(dovin), coins(run("std_relic_mardu_war_drum")) + 15);
        dovin.getCurrentDeck().getMain().add(FModel.getMagicDb().getCommonCards().getCard("Plains"), 1);
        assertEquals(coins(dovin), coins(run("std_relic_mardu_war_drum")), "one card above the minimum");
        assertEquals(coins(run("std_relic_ghirapur_merchant_urn")), coins(run("std_relic_mardu_war_drum")) + 10);   // Saheeli
        CardRewardContext cards = new CardRewardContext(1);
        ChestEffect.fromId("std_relic_thunder_junction_bounty_map").onCardReward(cards, run("std_relic_thunder_junction_bounty_map")); // Oko
        assertEquals(cards.additionalNonMythicCards, 1);
        RogueRun ugin = run("std_relic_ugins_scale");
        int vigor = ugin.getCurrentLife();
        ugin.setStandardMatchStartLife(RogueStandard.startingLife(vigor));
        ugin.persistMatchLife(RogueStandard.startingLife(vigor) - 6);
        assertEquals(ugin.getCurrentLife(), vigor - 5);
        ugin.loseLife(3);
        assertEquals(ugin.getCurrentLife(), vigor - 7);
    }

    private static RogueRun run(String relicId) {
        RogueStandard.setActive(true);
        TRIED.add(relicId);
        RogueDeck deck = RogueConfig.loadRogueDecks().stream().filter(d -> relicId.equals(d.getStartingRelic())).findFirst().orElseThrow();
        RogueRun run = new RogueRun(deck);
        RoguePathGenerator.generateStandardPath(run, 7);
        assertTrue(run.hasRunEffect(relicId), relicId);
        return run;
    }

    private static int coins(RogueRun run) {
        MatchRewardContext reward = new MatchRewardContext();
        RogueEffectComposite.INSTANCE.onBeforeRewards(reward, run);
        return reward.standardCoins;
    }

    // ------------------------------------------------------------------ nobody left out

    // Fails if a character starts with a relic that no test above plays
    @Test(dependsOnMethods = {"creaturesHaveTheKeyword", "creaturesChangeSize", "onlyTheRightCreaturesAreHelped", "spellsCostLess",
        "oneMoreLandEachTurn", "startOfTheBattle", "upkeepRelics", "scryRelics", "manaRelics", "everyThirdTurn", "endStepRelics",
        "theLanternReturnsWhatItExiles", "attackRelics", "deathRelics", "spellRelics", "drawAndEntryRelics", "rewardRelics"}, alwaysRun = true)
    public void everyStartingRelicIsPlayed() {
        RogueStandard.setActive(true);
        Set<String> left = new TreeSet<>();
        for (RogueDeck deck : RogueConfig.loadRogueDecks()) {
            if (deck.isStandard() && deck.getStartingRelic() != null) left.add(deck.getStartingRelic());
        }
        assertEquals(left.size(), 52);
        left.removeAll(TRIED);
        assertEquals(left, Set.of());
    }
}
