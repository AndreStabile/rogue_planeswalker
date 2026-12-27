package forge.gamemodes.rogue;

import forge.ai.AITest;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.EffectResultContext;
import forge.gamemodes.rogue.effect.EventEffect;
import forge.gamemodes.rogue.effect.SanctumContext;
import forge.gamemodes.rogue.flow.RogueDecisions;
import forge.gamemodes.rogue.path.RoguePathGenerator;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Locale;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertTrue;

/**
 * The stops of the Rogue Planeswalker tower (26/12/2026): its own events, each choice saying what
 * it costs and gives, rests that restore all Vigor, and chests with the mode's own relics.
 */
public class RogueTowerStopsTest extends AITest {

    @AfterMethod
    public void reset() {
        RogueStandard.setActive(false);
    }

    private static RogueRun newRun() {
        RogueStandard.setActive(true);
        RogueDeck ajani = RogueConfig.loadRogueDecks().stream()
            .filter(d -> d.isStandard() && d.getName().startsWith("Ajani")).findFirst().orElseThrow();
        RogueRun run = new RogueRun(ajani);
        RoguePathGenerator.generateStandardPath(run, 3);
        return run;
    }

    @Test
    public void everyTowerEventHasTwoChoicesWithTextsInBothLanguages() {
        int events = 0;
        for (RogueEvent event : RogueEvent.values()) {
            if (!event.isStandardEvent()) {
                continue;
            }
            events++;
            assertFalse(event.getDisplayName().startsWith("lbl"), event.name() + " has no title");
            assertFalse(event.getRawDescription().startsWith("lbl"), event.name() + " has no text");
            assertEquals(event.getChoices().size(), 2, event.name());
            for (RogueEvent.EventChoice choice : event.getChoices()) {
                assertFalse(choice.label().startsWith("lbl"), event.name() + ": " + choice.label());
                assertFalse(choice.resultText().startsWith("lbl"), event.name() + ": " + choice.resultText());
                assertTrue(choice.effect().isStandardEvent(), event.name() + ": " + choice.effect());
                assertFalse(choice.effect().getDescription().startsWith("lbl"), choice.effect().name());
            }
        }
        assertEquals(events, 10);
        // the keys exist in Portuguese and English
        for (String lang : List.of("pt-BR", "en-US")) {
            String text = readLanguage(lang);
            for (RogueEvent event : RogueEvent.values()) {
                if (event.isStandardEvent()) {
                    String key = "lblRogueStdEv_" + event.name().substring(4);
                    for (String part : List.of("_title=", "_desc=", "_c1=", "_c1r=", "_c2=", "_c2r=")) {
                        assertTrue(text.contains("\n" + key + part), lang + ": " + key + part);
                    }
                }
            }
            for (EventEffect effect : EventEffect.values()) {
                if (effect.isStandardEvent()) {
                    String key = "lblRogueStdEff_" + effect.getId().substring("std_ev_".length());
                    assertTrue(text.contains("\n" + key + "_name=") && text.contains("\n" + key + "_desc="), lang + ": " + key);
                }
            }
        }
    }

    private static String readLanguage(String lang) {
        try {
            return "\n" + new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                forge.localinstance.properties.ForgeConstants.LANG_DIR, lang + ".properties")),
                java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void eventChoicesDoWhatTheirButtonsSay() {
        RogueRun run = newRun();
        int life = run.getCurrentLife();
        int coins = run.getCurrentGold();

        EffectResultContext ctx = new EffectResultContext();
        EventEffect.STD_TRAPPED_CHEST_OPEN.applyEffect(run, ctx);
        assertEquals(run.getCurrentLife(), life - 4);
        assertEquals(run.getCurrentGold(), coins + 40);

        ctx = new EffectResultContext();
        EventEffect.STD_ECHO_RECALL.applyEffect(run, ctx);
        assertEquals(run.getCurrentLife(), life - 7);
        assertEquals(ctx.trigger, EffectResultContext.ActionTriggerType.CARD_REWARD);

        int max = run.getMaxLife();
        ctx = new EffectResultContext();
        EventEffect.STD_FOUNTAIN_PAY.applyEffect(run, ctx);
        assertEquals(run.getMaxLife(), max + 3);
        assertEquals(run.getCurrentGold(), coins + 40 - 40);

        ctx = new EffectResultContext();
        EventEffect.STD_PACT_ACCEPT.applyEffect(run, ctx);
        assertEquals(run.getMaxLife(), max);
        assertEquals(ctx.trigger, EffectResultContext.ActionTriggerType.CHEST);
        assertNotNull(ctx.chestChoices);
        assertEquals(ctx.chestChoices.size(), 3);
        assertTrue(ctx.chestChoices.stream().allMatch(ChestEffect::isDarkRelic));

        // a choice the run cannot pay for is closed, with the reason in the player's language
        run.spendGold(run.getCurrentGold());
        assertFalse(EventEffect.STD_GAMBLER_BET.isChoiceAvailable(run));
        assertEquals(EventEffect.STD_GAMBLER_BET.getUnavailableReason(run), RogueStandard.message("lblRogueStdEvNotEnoughCoins"));
        run.loseLife(run.getCurrentLife() - 2);
        assertFalse(EventEffect.STD_SHRINE_OFFER.isChoiceAvailable(run));
        assertTrue(EventEffect.STD_STATUE_PRAY.isChoiceAvailable(run));
    }

    @Test
    public void restsRestoreAllVigorAndDoNotCook() {
        RogueRun run = newRun();
        RogueDecisions.SanctumOffer offer = new RogueDecisions.SanctumOffer("", true, null, new SanctumContext(), run);
        assertTrue(offer.options().stream().noneMatch(o -> o.action() == RogueDecisions.SanctumAction.COOK));
        assertFalse(offer.accepts(new RogueDecisions.SanctumAnswer(RogueDecisions.SanctumAction.COOK, null)));
        // deck edits are free (26/12/2026), so a rest gives no removal credits either
        assertTrue(offer.options().stream().noneMatch(o -> o.action() == RogueDecisions.SanctumAction.REFLECT));
        assertFalse(offer.accepts(new RogueDecisions.SanctumAnswer(RogueDecisions.SanctumAction.REFLECT, null)));
    }

    private static List<String> restChoices(RogueRun run) {
        SanctumContext rest = new SanctumContext();
        RogueStandard.addFullVigorRestChoices(rest, run);
        boolean canHeal = run.getCurrentLife() < run.getMaxLife();
        RogueDecisions.SanctumOffer offer = new RogueDecisions.SanctumOffer("", canHeal, null, rest, run);
        assertTrue(offer.options().stream().allMatch(RogueDecisions.SanctumOption::enabled));
        assertTrue(offer.options().stream().allMatch(o -> offer.accepts(o.answer())));
        return offer.options().stream().map(RogueDecisions.SanctumOption::label).toList();
    }

    /** Decided 26/12/2026: a rest reached with full Vigor gives a higher maximum or coins. */
    @Test
    public void restWithFullVigorOffersMaxVigorOrCoins() {
        RogueRun run = newRun();
        run.setCurrentLife(run.getMaxLife());
        assertEquals(restChoices(run), List.of(RogueStandard.message("lblRogueStdRestMaxVigor"),
            RogueStandard.message("lblRogueStdRestCoins")));

        SanctumContext rest = new SanctumContext();
        RogueStandard.addFullVigorRestChoices(rest, run);
        int max = run.getMaxLife();
        int coins = run.getCurrentGold();
        assertTrue(RogueStandard.takeFullVigorRest(rest.extraChoices.get(0), run));
        assertEquals(run.getMaxLife(), max + RogueStandard.REST_MAX_VIGOR);
        assertEquals(run.getCurrentLife(), run.getMaxLife(), "Vigor stays full");
        assertEquals(run.getCurrentGold(), coins);
        assertTrue(RogueStandard.takeFullVigorRest(rest.extraChoices.get(1), run));
        assertEquals(run.getCurrentGold(), coins + RogueStandard.REST_COINS);
        assertEquals(run.getMaxLife(), max + RogueStandard.REST_MAX_VIGOR);

        run.loseLife(1);
        assertEquals(restChoices(run), List.of(RogueStandard.message("lblRogueRest")), "with Vigor to restore, only the rest");
        for (String lang : List.of("pt-BR", "en-US")) {
            for (String key : List.of("MaxVigor", "MaxVigorText", "Coins", "CoinsText")) {
                assertTrue(readLanguage(lang).contains("\nlblRogueStdRest" + key + "="), lang + ": " + key);
            }
        }
    }

    /** André, 26/12/2026: the characters in battle always had the same face. */
    @Test
    public void everyoneInBattleHasTheFaceOfTheirOwnCard() {
        RogueStandard.setActive(true);
        java.util.Set<String> faces = new java.util.HashSet<>();
        int walkers = 0;
        for (RogueDeck deck : RogueConfig.loadRogueDecks()) {
            if (deck.isStandard()) {
                walkers++;
                String face = RogueFaces.player(new RogueRun(deck));
                assertNotNull(face, deck.getName());
                assertTrue(faces.add(face), deck.getName() + ": " + face);
            }
        }
        assertTrue(walkers >= 5, "planeswalkers: " + walkers);
        // "make my own path" is Fblthp, in the printing the choice shows (André, 27/12/2026)
        forge.item.PaperCard own = RogueFaces.card(RogueOwnPath.PATH_CARD);
        assertNotNull(own);
        assertEquals(own.getName(), "Fblthp, Knows the Way");
        assertEquals(RogueFaces.battleName(RogueOwnPath.PATH_CARD), "Fblthp");
        assertEquals(own.getEdition() + " " + own.getCollectorNumber(), "FRA 313");
        assertTrue(faces.add(own.getImageKey(false)), "the own path shares a face");
        int opponents = 0;
        for (RoguePlanebound opponent : RogueConfig.loadPlanebounds()) {
            if (!opponent.deckPath().contains("std_")) {
                continue;
            }
            opponents++;
            String face = RogueFaces.opponent(opponent.planeboundName(), RogueConfig.loadPlaneboundDeck(opponent).getCommanders());
            assertNotNull(face, opponent.planeboundName());
            assertTrue(faces.add(face), opponent.planeboundName() + ": " + face);
        }
        assertTrue(opponents >= 20, "opponents: " + opponents);
    }

    @Test
    public void chestsOfferOnlyTheModesOwnRelics() {
        RogueRun run = newRun();
        List<ChestEffect> available = ChestEffect.getAvailableEffects(run, null);
        assertFalse(available.isEmpty());
        for (ChestEffect relic : available) {
            assertTrue(relic.isStandardRelic() && !relic.isDarkRelic(), relic.getId());
        }
        assertTrue(RogueStandard.message("lblRogueStdRestFull", 5).toLowerCase(Locale.ROOT).contains("vigor"));
    }
}
