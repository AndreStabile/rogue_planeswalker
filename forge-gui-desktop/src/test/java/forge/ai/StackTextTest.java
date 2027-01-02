package forge.ai;

import forge.game.Game;
import forge.game.card.Card;
import forge.game.phase.PhaseType;
import forge.game.player.Player;
import forge.game.spellability.StackText;
import forge.game.zone.ZoneType;
import org.testng.annotations.Test;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** The stack and the log name cards without their numbers, and say the amount a trigger uses (from NeoForge 1.0.88). */
public class StackTextTest extends AITest {

    @Test
    public void cardNumbersGoAndOtherParenthesesStay() {
        assertEquals(StackText.withoutIds("Shock (78) deals 2 damage to Grizzly Bears (204)."), "Shock deals 2 damage to Grizzly Bears.");
        assertEquals(StackText.withoutIds("Draw a card. (2 more times)"), "Draw a card. (2 more times)");
        assertEquals(StackText.withoutIds("(12) is no card"), "(12) is no card");
        assertEquals(StackText.withoutIds(null), null);
    }

    @Test
    public void theNoteBecomesTheNamesItHolds() {
        assertEquals(StackText.causes("Zone Changer: Elenda, Saint of Dusk (5)", null), "Elenda, Saint of Dusk");
        assertEquals(StackText.causes("Number Attackers: [Grizzly Bears (78), Serra Angel (9)]", null), "Grizzly Bears, Serra Angel");
        assertEquals(StackText.causes("Attackers: [A (1), B (2), C (3), D (4), E (5)]", null), "A, B, C +2");
        assertEquals(StackText.causes("Zone Changer: null", null), "");
        assertEquals(StackText.causes("Phase: Upkeep", null), "");
    }

    /** A real trigger on a real stack: Blood Artist names what died and its target, and nothing of the engine. */
    @Test
    public void aTriggerOnTheStackReadsClean() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        Player o = game.getPlayers().get(0);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p);
        addCard("Blood Artist", p);
        Card bears = addCard("Grizzly Bears", o);
        game.getAction().checkStateEffects(true);
        game.getAction().destroy(bears, null, false, forge.game.ability.AbilityKey.newMap());
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();
        assertFalse(game.getStack().isEmpty());
        String text = game.getStack().peek().getStackDescription();
        assertTrue(text.contains("Blood Artist"), text);
        assertTrue(text.contains("(Grizzly Bears)"), text);
        assertTrue(text.contains("\u2192"), text);
        assertFalse(text.matches("(?s).*\\(\\d+\\).*"), text);
        assertFalse(text.contains("[") || text.contains("Zone Changer"), text);
        assertTrue(p.getCardsIn(ZoneType.Battlefield).size() == 1);
    }

    /** Sanguine Bond: "loses that much life" tells how much while it waits. */
    @Test
    public void aTriggerSaysItsAmount() {
        Game game = initAndCreateGame();
        Player p = game.getPlayers().get(1);
        game.getPhaseHandler().devModeSet(PhaseType.MAIN1, p);
        Card bond = addCard("Sanguine Bond", p);
        game.getAction().checkStateEffects(true);
        p.gainLife(14, bond, null);
        game.getTriggerHandler().runWaitingTriggers();
        game.getStack().addAllTriggeredAbilitiesToStack();
        assertFalse(game.getStack().isEmpty());
        String text = game.getStack().peek().getStackDescription();
        assertTrue(text.contains(": 14") || text.contains("X = 14"), text);
    }
}
