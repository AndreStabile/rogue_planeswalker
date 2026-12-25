package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.npc.NPC;
import forge.gamemodes.rogue.npc.NPCEncounterComposite;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** Rogue Planeswalker shows no NPC encounters for now (André, 24/12/2026: their boons are not clear and are to be reviewed). */
public class RogueNoNpcEncountersTest extends AITest {
    private Map<String, Integer> before;

    /** The meta progress's NPC levels, set directly: setNPCLevel would evaluate achievements, which need the desktop skin. */
    @SuppressWarnings("unchecked")
    private static Map<String, Integer> npcLevels(final Map<String, Integer> replace) throws ReflectiveOperationException {
        final Field field = RogueMetaProgress.class.getDeclaredField("npcLevels");
        field.setAccessible(true);
        final Map<String, Integer> old = (Map<String, Integer>) field.get(RogueMetaProgress.getInstance());
        field.set(RogueMetaProgress.getInstance(), replace);
        return old;
    }

    /** Every NPC at a level high enough for its run-start boons, which Rogue Commander would then offer. Nothing is saved. */
    private void allNpcsAtTopLevel() throws ReflectiveOperationException {
        final Map<String, Integer> top = new HashMap<>();
        for (final NPC npc : NPC.values()) {
            top.put(npc.id, 1000);
        }
        before = npcLevels(top);
    }

    @AfterMethod(alwaysRun = true)
    public void restore() throws ReflectiveOperationException {
        if (before != null) {
            npcLevels(before);
            before = null;
        }
        RogueStandard.setActive(false);
    }

    // Fails if Rogue Planeswalker offers any NPC encounter: at the run start, between runs or anywhere else that asks for them
    @Test
    public void rogueStandardHasNoNpcEncounters() throws ReflectiveOperationException {
        allNpcsAtTopLevel();
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        RogueStandard.setActive(true);
        assertTrue(NPCEncounterComposite.INSTANCE.getEncountersForCurrentLevel(progress).isEmpty(), "an NPC is still met in a run");
        assertTrue(NPCEncounterComposite.INSTANCE.onRunStart(progress, null).isEmpty(), "an NPC still offers a boon at the run start");
        assertTrue(NPCEncounterComposite.INSTANCE.onBetweenRuns(progress).isEmpty(), "an NPC still appears between runs");
    }

    // Fails if the switch also took the NPCs out of Rogue Commander, which keeps them
    @Test
    public void rogueCommanderKeepsItsNpcs() throws ReflectiveOperationException {
        allNpcsAtTopLevel();
        RogueStandard.setActive(false);
        assertFalse(NPCEncounterComposite.INSTANCE.getEncountersForCurrentLevel(RogueMetaProgress.getInstance()).isEmpty(),
                "Rogue Commander lost its NPC encounters");
    }
}
