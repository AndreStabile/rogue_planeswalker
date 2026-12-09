package forge.gamemodes.rogue.effect;

import forge.game.player.RegisteredPlayer;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RogueRun;
import forge.item.IPaperCard;
import forge.item.PaperCard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Rogue Standard boss curses (GDD: 15 for the MVP, one per boss, revealed on the map when the act
 * starts). Names come from MtG lore and never match a real card. Most curses are a card in the
 * boss's command zone; the rest change the match setup in code. The card text is written from
 * the boss's side ("your opponents" = the player).
 */
public enum StandardCurse {
    OB_NIXILIS_LEVY("std_curse_ob_nixilis_levy", "Ob Nixilis's Levy", true),
    RENDING_OF_KALDRA("std_curse_rending_of_kaldra", "Rending of Kaldra", true),
    MEPHIDROSS_RUST("std_curse_mephidross_rust", "Mephidross Rust", true),
    FAVOR_OF_NICOL_BOLAS("std_curse_favor_of_nicol_bolas", "Favor of Nicol Bolas", true),
    /** Code: the player starts with 5 less life, but Vigor loss still counts from the full starting life. */
    LIM_DUL_WITHERING("std_curse_lim_dul_withering", "Lim-Dul's Withering", false) {
        @Override
        void applyInCode(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
            human.setStartingLife(Math.max(1, human.getStartingLife() - 5));
        }
    },
    /** Code: starting hand size one smaller. */
    BENALISH_DESERTION("std_curse_benalish_desertion", "Benalish Desertion", false) {
        @Override
        void applyInCode(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
            human.setStartingHand(Math.max(1, human.getStartingHand() - 1));
        }
    },
    GRAND_ARBITER_DECREE("std_curse_grand_arbiter_decree", "Grand Arbiter's Decree", true),
    /** Code: half of the player's relic emblems, rounded up, stay out of the game. */
    TOLARIAN_STASIS_SEAL("std_curse_tolarian_stasis_seal", "Tolarian Stasis Seal", false) {
        @Override
        void applyInCode(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
            List<IPaperCard> kept = new ArrayList<>();
            List<IPaperCard> relics = new ArrayList<>();
            for (IPaperCard card : human.getExtraCardsInCommandZone()) {
                (isRelicEmblem(card) ? relics : kept).add(card);
            }
            Collections.shuffle(relics, rnd);
            int sealed = (relics.size() + 1) / 2;
            kept.addAll(relics.subList(sealed, relics.size()));
            human.setExtraCardsInCommandZone(kept);
        }
    },
    SZADEK_FORGETTING("std_curse_szadek_forgetting", "Szadek's Forgetting", true),
    MERCY_OF_HELIOD("std_curse_mercy_of_heliod", "Mercy of Heliod", true),
    TEFERI_RESTRAINT("std_curse_teferi_restraint", "Teferi's Restraint", true),
    /** Code: the boss gets a copy of one of the player's relic emblems chosen at random. */
    MEMNARCH_MIRROR("std_curse_memnarch_mirror", "Memnarch's Mirror", false) {
        @Override
        void applyInCode(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
            List<IPaperCard> relics = new ArrayList<>();
            for (IPaperCard card : human.getExtraCardsInCommandZone()) {
                if (isRelicEmblem(card)) relics.add(card);
            }
            if (!relics.isEmpty()) {
                boss.addExtraCardsInCommandZone(List.of(relics.get(rnd.nextInt(relics.size()))));
            }
        }
    },
    MIRE_OF_THE_UNDERCITY("std_curse_mire_of_the_undercity", "Mire of the Undercity", true),
    COUNTDOWN_OF_THE_SECOND_SUN("std_curse_countdown_of_the_second_sun", "Countdown of the Second Sun", true),
    ATARKA_SCALED_HIDE("std_curse_atarka_scaled_hide", "Atarka's Scaled Hide", true);

    public static final String CARD_PREFIX = "Boss Curse - ";

    private final String id;
    private final String displayName;
    private final boolean emblem;

    StandardCurse(String id, String displayName, boolean emblem) {
        this.id = id;
        this.displayName = displayName;
        this.emblem = emblem;
    }

    public String getId() { return id; }

    public String getDisplayName() { return displayName; }

    /** Every curse has a card, so the map and the match can show its text; only emblem curses act through it. */
    public String getCardName() { return CARD_PREFIX + displayName; }

    public boolean isEmblem() { return emblem; }

    public PaperCard getCard() {
        return RogueConfig.getCard(getCardName(), null, 0);
    }

    /** Rules text in the interface language (card translations in res/languages/cardnames-*.txt). */
    public String getDescription() {
        PaperCard card = getCard();
        if (card == null) {
            return displayName;
        }
        String translated = forge.util.CardTranslation.getTranslatedOracle(card.getName());
        return translated == null || translated.isEmpty() ? card.getRules().getOracleText() : translated;
    }

    public String getTranslatedName() {
        String translated = forge.util.CardTranslation.getTranslatedName(getCardName());
        if (translated == null || translated.isEmpty()) {
            return displayName;
        }
        int dash = translated.indexOf(" - ");
        return dash >= 0 ? translated.substring(dash + 3) : translated;
    }

    /** Puts the curse card in the boss's command zone and applies the code part, if any. */
    public void apply(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
        PaperCard card = getCard();
        if (card != null) {
            boss.addExtraCardsInCommandZone(List.of(card));
        }
        applyInCode(human, boss, run, rnd);
    }

    void applyInCode(RegisteredPlayer human, RegisteredPlayer boss, RogueRun run, Random rnd) {
        // emblem curses act through their card
    }

    static boolean isRelicEmblem(IPaperCard card) {
        return card != null && card.getName().startsWith("Rogue Relic - ");
    }

    public static StandardCurse fromId(String id) {
        for (StandardCurse c : values()) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    /** The curses for the run's bosses, distinct. */
    public static List<StandardCurse> pick(int count, Random rnd) {
        List<StandardCurse> all = new ArrayList<>(List.of(values()));
        Collections.shuffle(all, rnd);
        return new ArrayList<>(all.subList(0, Math.min(count, all.size())));
    }
}
