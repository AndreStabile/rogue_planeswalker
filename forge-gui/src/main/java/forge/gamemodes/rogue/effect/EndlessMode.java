package forge.gamemodes.rogue.effect;

import com.google.common.collect.ImmutableList;
import forge.StaticData;
import forge.card.CardDb;
import forge.card.CardEdition;
import forge.card.CardRarity;
import forge.card.CardRules;
import forge.game.player.RegisteredPlayer;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.PaperCard;
import java.util.function.Consumer;

/** Difficulty and Bazaar pricing for each Trail continuation. */
public enum EndlessMode implements RogueEffect {
    INSTANCE;

    public static int getLifeBonus(int level) {
        return 5 * level;
    }

    public static int getHandBonus(int level) {
        return level;
    }

    /**
     * Rogue Standard loops only add life and opening cards (GDD, loops): measured in Forge, cheaper spells
     * turned the next loop into a wall (24% to 8% win rate), so Standard opponents never get them.
     */
    public static int getCostReduction(int level) {
        return RogueStandard.isActive() ? 0 : level;
    }

    /** Rogue Standard opponents never get the extra damage either (see {@link #getCostReduction}). */
    public static int getDamageBonus(int level) {
        return RogueStandard.isActive() ? 0 : level;
    }

    public static int getBazaarPriceBonus(int level) {
        return level;
    }

    /** One modifier per line. */
    public static String getModifiersDescription(int level) {
        return "Opponents start with +" + getLifeBonus(level) + " Life.\n"
            + "They get up to +" + getHandBonus(level) + " opening cards and maximum hand size"
            + " (capped at 30% of their main deck size).\n"
            + (getCostReduction(level) > 0 ? "Their spells cost {" + getCostReduction(level) + "} less.\n" : "")
            + (getDamageBonus(level) > 0 ? "Their sources deal +" + getDamageBonus(level) + " damage to you.\n"
                + "Whenever their spells or abilities make you lose life, you lose "
                + getDamageBonus(level) + " more life.\n" : "")
            + "Bazaar offers cost +" + getBazaarPriceBonus(level) + " Gold.";
    }

    @Override
    public String getDisplayName() {
        return "Endless Mode";
    }

    @Override
    public String getRawDescription() {
        return "Opponent strength and Bazaar prices increase with each Endless Level.";
    }

    @Override
    public String getActiveDescription(RogueRun run) {
        return getModifiersDescription(run.getEndlessLevel());
    }

    @Override
    public void onRunStart(RogueRun run, Consumer<EffectResultContext> handleResult) {
        run.setCurrentLife(run.getMaxLife());
    }

    @Override
    public void afterPathGeneration(RogueRun run) {
        int bonus = getLifeBonus(run.getEndlessLevel());
        for (RoguePathNode node : run.getPath().getNodes()) {
            if (node instanceof NodePlanebound planebound) {
                planebound.setStartingLifeModification(
                    planebound.getStartingLifeModification() + bonus);
            }
        }
    }

    @Override
    public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
        applyToMatch(human, opponent, run.getEndlessLevel());
    }

    /** The in-match part of an Endless Level (extra opening cards and the Cursed card); the life bonus is set on the path. */
    public static void applyToMatch(RegisteredPlayer human, RegisteredPlayer opponent, int level) {
        int handBonus = Math.min(getHandBonus(level), opponent.getDeck().getMain().countAll() * 30 / 100);
        opponent.setStartingHand(opponent.getStartingHand() + handBonus);

        PaperCard card = createMatchCard(level);
        CardDb variants = StaticData.instance().getVariantCards();
        PaperCard registeredCard = variants.getCard(card.getName(), CardEdition.UNKNOWN_CODE);
        if (registeredCard == null) {
            variants.addCard(card);
        } else {
            card = registeredCard;
        }
        RogueEffect.addCardToCommandZone(card, human);
    }

    @Override
    public void onBeforeBazaar(BazaarContext ctx, RogueRun run) {
        ctx.priceAdjustment += getBazaarPriceBonus(run.getEndlessLevel());
    }

    private static final String DAMAGE_REPLACEMENT = "R:Event$ DamageDone | ActiveZones$ Command"
        + " | ValidSource$ Card.OppCtrl,Emblem.OppCtrl | ValidTarget$ You | ReplaceWith$ DmgPlus | Secondary$ True"
        + " | Description$ ";
    private static final String LIFE_LOSS_TRIGGER = "T:Mode$ LifeLost | ValidPlayer$ You"
        + " | ValidCause$ SpellAbility.OppCtrl | LifeAmount$ GE1 | TriggerZones$ Command | Execute$ TrigLifeLoss"
        + " | Secondary$ True | TriggerDescription$ ";

    static PaperCard createMatchCard(int level) {
        int handBonus = getHandBonus(level);
        int costReduction = getCostReduction(level);
        int damageBonus = getDamageBonus(level);
        String startingText = "Opponents start with " + getLifeBonus(level) + " additional life and up to "
            + handBonus + " additional " + (handBonus == 1 ? "card" : "cards")
            + " in their opening hand. Their maximum hand size is increased by the same amount."
            + " The Endless bonus cannot exceed 30% of their main deck size.";
        String costText = "Spells your opponents cast cost {" + costReduction + "} less to cast.";
        String damageAndLifeLossText = "If a source an opponent controls would deal damage to you, "
            + "it deals that much damage plus " + damageBonus + " instead; whenever a spell or ability "
            + "an opponent controls causes you to lose life, you lose " + damageBonus + " additional life.";
        boolean standard = RogueStandard.isActive();
        if (standard) {
            // Rogue Standard loops only add life and cards, so the card only lists the axes that are active
            ImmutableList.Builder<String> script = ImmutableList.builder();
            String text = startingText;
            String oracle = startingText;
            script.add("Name:Endless Mode (Standard) - Level " + level, "ManaCost:no cost", "Types:Cursed");
            if (costReduction > 0) {
                text += "\\r\\n\\r\\n" + costText;
                oracle += "\\n" + costText;
                script.add("S:Mode$ ReduceCost | ValidCard$ Card | Activator$ Player.Opponent | Type$ Spell | Amount$ "
                    + costReduction + " | EffectZone$ Command | Secondary$ True | Description$ " + costText);
            }
            if (damageBonus > 0) {
                text += "\\r\\n\\r\\n" + damageAndLifeLossText;
                oracle += "\\n" + damageAndLifeLossText;
                script.add(DAMAGE_REPLACEMENT + damageAndLifeLossText,
                    LIFE_LOSS_TRIGGER + damageAndLifeLossText,
                    "SVar:DmgPlus:DB$ ReplaceEffect | VarName$ DamageAmount | VarValue$ X",
                    "SVar:TrigLifeLoss:DB$ LoseLife | Defined$ You | LifeAmount$ " + damageBonus,
                    "SVar:X:ReplaceCount$DamageAmount/Plus." + damageBonus);
            }
            script.add("Text:" + text, "Oracle:" + oracle);
            CardRules standardRules = CardRules.fromScript(script.build());
            standardRules.setCustom();
            return new PaperCard(standardRules, CardEdition.UNKNOWN_CODE, CardRarity.Special);
        }
        CardRules rules = CardRules.fromScript(ImmutableList.of(
            "Name:Endless Mode - Level " + level,
            "ManaCost:no cost",
            "Types:Cursed",
            "Text:" + startingText + "\\r\\n\\r\\n" + costText + "\\r\\n\\r\\n"
                + damageAndLifeLossText,
            "S:Mode$ ReduceCost | ValidCard$ Card | Activator$ Player.Opponent | Type$ Spell | Amount$ "
                + costReduction + " | EffectZone$ Command | Secondary$ True | Description$ " + costText,
            DAMAGE_REPLACEMENT + damageAndLifeLossText,
            LIFE_LOSS_TRIGGER + damageAndLifeLossText,
            "SVar:DmgPlus:DB$ ReplaceEffect | VarName$ DamageAmount | VarValue$ X",
            "SVar:TrigLifeLoss:DB$ LoseLife | Defined$ You | LifeAmount$ " + damageBonus,
            "SVar:X:ReplaceCount$DamageAmount/Plus." + damageBonus,
            "Oracle:" + startingText + "\\n" + costText + "\\n" + damageAndLifeLossText
        ));
        rules.setCustom();
        return new PaperCard(rules, CardEdition.UNKNOWN_CODE, CardRarity.Special);
    }
}
