package forge.web;

import com.google.gson.JsonObject;
import forge.game.Game;
import forge.game.GameState;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.gamemodes.match.input.InputPassPriority;
import forge.gamemodes.match.input.InputPayMana;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.player.PlayerControllerHuman;
import forge.util.Localizer;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.List;
import java.util.function.BooleanSupplier;

/** What keeps a player from losing a play they wanted (from NeoForge 1.0.88): "you may" can be refused before choosing a
 *  target, auto-pass can wait in the main phases, and a repeated action is not lost while its prompt is still drawn. */
public class SafeActionsTest {
    private boolean autoPass;
    private boolean hold;

    @BeforeClass
    public void setUp() {
        WebTestSupport.initModel();
        autoPass = FModel.getPreferences().getPrefBoolean(FPref.YIELD_AUTO_PASS_NO_ACTIONS);
        hold = FModel.getPreferences().getPrefBoolean(FPref.YIELD_NEVER_SKIP_MAIN_PHASES);
    }

    @AfterMethod(alwaysRun = true)
    public void restore() {
        prefs(autoPass, hold);
    }

    private static void prefs(final boolean autoPass, final boolean hold) {
        FModel.getPreferences().setPref(FPref.YIELD_AUTO_PASS_NO_ACTIONS, autoPass);
        FModel.getPreferences().setPref(FPref.YIELD_NEVER_SKIP_MAIN_PHASES, hold);
    }

    private interface Scenario {
        void run(Game game, Player seat, TestBrowser browser, Press press) throws Exception;
    }

    private interface Press {
        void on(String button);
    }

    private static boolean webFirst(final Game game) {
        return WebTestSupport.isWebSeat(game.getPlayers().get(0));
    }

    /** The web seat in its own first main phase, with these cards. Nothing presses a button but the scenario. */
    private static void play(final String hand, final String battlefield, final String theirs, final Scenario scenario) throws Exception {
        TestMatch.play(TestDecks.of("Forests", "Forest", 40), TestDecks.of("Forests", "Forest", 40), gui -> new TestBrowser(gui, false),
                (local, gui, browser) -> {
            ActiveClientTest.keepAndHoldPriority(gui, browser);
            final Game game = local.hostedMatch().getGame();
            final String web = webFirst(game) ? "human" : "ai";
            final String ai = webFirst(game) ? "ai" : "human";
            final GameState state = new GameState();
            state.parse(List.of("activeplayer=" + web, "activephase=MAIN1", "removesummoningsickness=true", web + "life=20", ai + "life=20",
                    web + "hand=" + hand, web + "battlefield=" + battlefield, web + "library=Forest;Forest;Forest;Forest",
                    ai + "hand=", ai + "battlefield=" + theirs, ai + "library=Forest;Forest;Forest;Forest"));
            TestMatch.apply(state, game);
            WebTestSupport.remoteGui(local.hostedMatch()).updateGameView();
            scenario.run(game, game.getPlayers().get(webFirst(game) ? 0 : 1), browser, button -> TestBrowser.command(gui, TestBrowser.action(button)));
            TestBrowser.command(gui, TestBrowser.action("concede"));
        });
    }

    private static boolean here(final Player p, final String name) {
        return p.getCardsIn(ZoneType.Battlefield).anyMatch(c -> c.getName().equals(name));
    }

    /** Casts the Reclamation Sage in hand and waits for the target prompt of its trigger. */
    private static void castSage(final Game game, final Player seat, final TestBrowser browser, final Press press) {
        final PlayerControllerHuman human = (PlayerControllerHuman) seat.getController();
        final SpellAbility cast = seat.getCardsIn(ZoneType.Hand).getFirst().getFirstSpellAbility();
        cast.setActivatingPlayer(seat);
        ((InputPassPriority) human.getInputQueue().getInput()).selectAbility(cast);
        final String no = Localizer.getInstance().getMessage("lblDoNotUseTrigger");
        final long[] pressed = {0};
        WebHubTest.awaitTrue(() -> {
            final JsonObject cancel = browser.last("prompt").getAsJsonObject("cancel");
            if (no.equals(cancel.get("label").getAsString())) {
                return cancel.get("enabled").getAsBoolean();
            }
            // OK pays for the spell, and then lets it resolve
            final Object input = human.getInputQueue().getInput();
            if ((input instanceof InputPayMana || input instanceof InputPassPriority && !game.getStack().isEmpty())
                    && System.currentTimeMillis() - pressed[0] > 1000) {
                pressed[0] = System.currentTimeMillis();
                press.on("ok");
            }
            return false;
        }, () -> "no button to refuse the trigger: " + browser.last("prompt"));
    }

    // Fails if a "you may" trigger with a target cannot be refused before a target is chosen, or if refusing it still puts it on the stack
    @Test(timeOut = 180000)
    public void anOptionalTriggerCanBeRefusedInsteadOfGivenATarget() throws Exception {
        prefs(false, false);
        play("Reclamation Sage", "Forest;Forest;Forest", "Sol Ring;Mox Ruby", (game, seat, browser, press) -> {
            castSage(game, seat, browser, press);
            press.on("cancel");
            final PlayerControllerHuman human = (PlayerControllerHuman) seat.getController();
            WebHubTest.awaitTrue(() -> human.getInputQueue().getInput() instanceof InputPassPriority, "the game never went on");
            Assert.assertTrue(game.getStack().isEmpty(), "the refused trigger is on the stack");
            final Player other = seat.getSingleOpponent();
            Assert.assertTrue(here(seat, "Reclamation Sage") && here(other, "Sol Ring") && here(other, "Mox Ruby"));
        });
    }

    private static void passMain(final boolean hold) throws Exception {
        prefs(true, hold);
        // A tapped land and no hand: nothing to do, so auto-pass would go on by itself
        play("", "Forest|Tapped", "", (game, seat, browser, press) -> {
            final int turn = game.getPhaseHandler().getTurn();
            press.on("ok");
            final BooleanSupplier next = () -> game.getPhaseHandler().getTurn() > turn;
            final PlayerControllerHuman human = (PlayerControllerHuman) seat.getController();
            final BooleanSupplier waiting = () -> game.getPhaseHandler().is(PhaseType.MAIN2, seat) && human.getInputQueue().getInput() instanceof InputPassPriority;
            WebHubTest.awaitTrue(() -> next.getAsBoolean() || waiting.getAsBoolean(), "the game never left the first main phase");
            // Auto-pass needs a moment of its own to go past a phase
            Thread.sleep(2500);
            Assert.assertEquals(game.getPhaseHandler().getTurn() == turn && waiting.getAsBoolean(), hold,
                    "turn " + game.getPhaseHandler().getTurn() + " in " + game.getPhaseHandler().getPhase());
        });
    }

    // Fails if auto-pass goes past the player's second main phase with the setting on
    @Test(timeOut = 180000)
    public void autoPassWaitsInTheMainPhase() throws Exception {
        passMain(true);
    }

    // Fails if auto-pass stops there with the setting off, as it always did
    @Test(timeOut = 180000)
    public void autoPassGoesOnWithoutTheSetting() throws Exception {
        passMain(false);
    }

    // Fails if drawing the prompt forgets an action chosen on another thread, which made a repeated action pass priority
    @Test(timeOut = 180000)
    public void drawingThePromptKeepsTheChosenAction() throws Exception {
        prefs(false, false);
        play("", "Basalt Monolith", "", (game, seat, browser, press) -> {
            final PlayerControllerHuman human = (PlayerControllerHuman) seat.getController();
            final SpellAbility tap = seat.getCardsIn(ZoneType.Battlefield).getFirst().getSpellAbilities().getFirst();
            final InputPassPriority input = new InputPassPriority(human);
            input.selectAbility(tap);
            input.showMessage();
            Assert.assertEquals(input.getChosenSa(), List.of(tap));
        });
    }
}
