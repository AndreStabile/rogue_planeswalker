package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.npc.NPC;
import forge.gamemodes.rogue.npc.NPCEncounterComposite;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

/** Rogue Planeswalker shows no NPC encounters for now (André, 24/12/2026: their boons are not clear and are to be reviewed). */
public class RogueNoNpcEncountersTest extends AITest {
    private final Map<NPC, Integer> before = new EnumMap<>(NPC.class);

    /** Every NPC at a level high enough for its run-start boons, which Rogue Commander would then offer. */
    private void allNpcsAtTopLevel() {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        for (final NPC npc : NPC.values()) {
            before.put(npc, progress.getNPCLevel(npc.id));
            progress.setNPCLevel(npc.id, 1000);
        }
    }

    @AfterMethod(alwaysRun = true)
    public void restore() {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        for (final Map.Entry<NPC, Integer> e : before.entrySet()) {
            progress.setNPCLevel(e.getKey().id, e.getValue());
        }
        before.clear();
        RogueStandard.setActive(false);
    }

    // Fails if Rogue Planeswalker offers any NPC encounter: at the run start, between runs or anywhere else that asks for them
    @Test
    public void rogueStandardHasNoNpcEncounters() {
        allNpcsAtTopLevel();
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        RogueStandard.setActive(true);
        assertTrue(NPCEncounterComposite.INSTANCE.getEncountersForCurrentLevel(progress).isEmpty(), "an NPC is still met in a run");
        assertTrue(NPCEncounterComposite.INSTANCE.onRunStart(progress, null).isEmpty(), "an NPC still offers a boon at the run start");
        assertTrue(NPCEncounterComposite.INSTANCE.onBetweenRuns(progress).isEmpty(), "an NPC still appears between runs");
    }

    // Fails if the switch also took the NPCs out of Rogue Commander, which keeps them
    @Test
    public void rogueCommanderKeepsItsNpcs() {
        allNpcsAtTopLevel();
        RogueStandard.setActive(false);
        assertFalse(NPCEncounterComposite.INSTANCE.getEncountersForCurrentLevel(RogueMetaProgress.getInstance()).isEmpty(),
                "Rogue Commander lost its NPC encounters");
    }
}
