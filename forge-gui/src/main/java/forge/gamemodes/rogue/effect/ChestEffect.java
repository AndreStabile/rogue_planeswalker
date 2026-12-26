package forge.gamemodes.rogue.effect;

import forge.game.player.RegisteredPlayer;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.item.PaperCard;
import forge.util.Localizer;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public enum ChestEffect implements RogueEffect {

    // ONESHOT effects
    CARD_CACHE("card_cache", "Card Cache", "Gain a {{Card Reward}}.", EffectType.ONESHOT,
        null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            ctx.trigger = EffectResultContext.ActionTriggerType.CARD_REWARD;
        }
    },
    CARD_CACHE_MYTHIC("card_cache_mythic", "Mythic Card Cache", "Gain a mythic {{Card Reward}}.",
        EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            ctx.trigger = EffectResultContext.ActionTriggerType.MYTHIC_CARD_REWARD;
        }
    },
    CARD_CACHE_GAMECHANGER("card_cache_gamechanger", "Gamechanging Card Cache",
        "Gain a {{Card Reward}} from the Gamechanger list.", EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            List<PaperCard> gamechangerCards = run.getGamechangerCardsForActiveCommander();
            if (gamechangerCards.isEmpty()) {
                return;
            }
            triggerCustomCardReward(ctx, Localizer.getInstance().getMessage("lblRogueChooseRewards"),
                gamechangerCards, 7, 3);
        }
    },
    CARD_CACHE_BAN("card_cache_ban", "Forbidden Card Cache",
        "Gain a {{Card Reward}} from the Commander Banlist.", EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            List<PaperCard> banlistCards = run.getBanlistCardsForActiveCommander();
            if (banlistCards.isEmpty()) {
                return;
            }
            triggerCustomCardReward(ctx, Localizer.getInstance().getMessage("lblRogueChooseRewards"),
                banlistCards, 7, 3);
        }
    },
    POTION_OF_VITALITY("potion_of_vitality", "Potion Of Vitality", "Gain 10 {{Max. Life}}.",
        EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            run.addMaxLife(10);
        }
    },
    POTION_OF_MERCY("potion_of_mercy", "Potion Of Mercy",
        "Your life total becomes equal to your Max. Life total.",
        EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            run.gainLifeUpToMax(run.getMaxLife());
        }
    },
    TREASURE("treasure", "Treasure", "Gain 10 {{Gold}} and 10 {{Echoes}}.", EffectType.ONESHOT,
        null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            run.addGold(10);
            RogueMetaProgress.getInstance().addEchoes(10);
        }
    },

    // PERMANENT / CONSUME effects (Traits)
    BANNER_OF_CHAMPIONS("banner_of_champions", "Banner Of Champions",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of Champions") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    BANNER_OF_CHRYSALIS("banner_of_chrysalis", "Banner Of Chrysalis",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of Chrysalis") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    BANNER_OF_FERVOR("banner_of_fervor", "Banner Of Fervor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of Fervor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    BANNER_OF_RITES("banner_of_rites", "Banner Of Rites",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of Rites") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    BANNER_OF_STENSIA("banner_of_stensia", "Banner Of Stensia",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of Stensia") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    BANNER_OF_WAR("banner_of_war", "Banner Of War",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Banner Of War") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_ASCENDANCY("charm_of_ascendancy", "Charm Of Ascendancy",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of Ascendancy") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_HIGH_SCORE("charm_of_high_score", "Charm Of High Score",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of High Score") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_THE_GOD_PHARAOH("charm_of_the_god_pharaoh", "Charm Of The God-Pharaoh",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of The God-Pharaoh") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_FAE("charm_of_fae", "Charm Of Fae",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of Fae") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_THE_DEAD("charm_of_the_dead", "Charm Of The Dead",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of The Dead") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_THE_TRAVELER("charm_of_the_traveler", "Charm Of The Traveler",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of The Traveler") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_THE_WASTELAND("charm_of_the_wasteland", "Charm Of The Wasteland",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of The Wasteland") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    CHARM_OF_WILDERNESS("charm_of_wilderness", "Charm Of Wilderness",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Charm Of Wilderness") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_DARKNESS("idol_of_darkness", "Idol Of Darkness",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Darkness") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_BROODHEARTS("idol_of_broodhearts", "Idol Of Broodhearts",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Broodhearts") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_DREAD("idol_of_dread", "Idol Of Dread",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Dread") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_EMBERS("idol_of_embers", "Idol Of Embers",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Embers") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_LUCK("idol_of_luck", "Idol Of Luck",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Luck") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_IVORY("idol_of_ivory", "Idol Of Ivory",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Ivory") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_MANY_EYES("idol_of_many_eyes", "Idol Of Many Eyes",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of Many Eyes") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    IDOL_OF_THE_RINGCALLER("idol_of_the_ringcaller", "Idol Of The Ringcaller",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Idol Of The Ringcaller") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_BURGEONING("omen_of_burgeoning", "Omen Of Burgeoning",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Burgeoning") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_COUNTERBALANCE("omen_of_counterbalance", "Omen Of Counterbalance",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Counterbalance") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_DISSIPATION("omen_of_dissipation", "Omen Of Dissipation",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Dissipation") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_NIGHTMARES("omen_of_nightmares", "Omen Of Nightmares",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Nightmares") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_POWERBALANCE("omen_of_powerbalance", "Omen Of Powerbalance",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Powerbalance") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    OMEN_OF_SPLENDOR("omen_of_splendor", "Omen Of Splendor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Omen Of Splendor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_AGILITY("relic_of_agility", "Relic Of Agility",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Agility") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_ARTS("relic_of_arts", "Relic Of Arts",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Arts") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_CHARISMA("relic_of_charisma", "Relic Of Charisma",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Charisma") {
        @Override
        public void onBeforeBazaar(BazaarContext ctx, RogueRun run) {
            ctx.priceAdjustment -= 2;
        }
    },
    RELIC_OF_ENDLESS_WATER("relic_of_endless_water", "Relic Of Endless Water",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Endless Water") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_EXPLORATION("relic_of_exploration", "Relic Of Exploration",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Exploration") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_ICHOR("relic_of_ichor", "Relic Of Ichor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Ichor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_INSIGHT("relic_of_insight", "Relic Of Insight",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Insight") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_MONUMENTS("relic_of_monuments", "Relic Of Monuments",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Monuments") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_OBEDIENCE("relic_of_obedience", "Relic Of Obedience",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Obedience") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_PATHFINDING("relic_of_pathfinding", "Relic Of Pathfinding",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Pathfinding") {
        @Override
        public void onPathUpdate(PathUpdateContext ctx, RogueRun run) {
            ctx.allowAllNodesInCurrentRow = true;
        }
    },
    RELIC_OF_PRISMS("relic_of_prisms", "Relic Of Prisms",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Prisms") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_REGENERATION("relic_of_regeneration", "Relic Of Regeneration",
        TRAIT_GAIN_DESCRIPTION + " !{{Max. Life}}",
        EffectType.PERMANENT, "Chest Trait - Relic Of Regeneration") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }

        @Override
        public void onMatchWin(RogueRun run) {
            run.gainLifeUpToMax(5);
        }
    },
    RELIC_OF_STRENGTH("relic_of_strength", "Relic Of Strength",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Strength") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_TELEPATHY("relic_of_telepathy", "Relic Of Telepathy",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Telepathy") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_VIGOR("relic_of_vigor", "Relic Of Vigor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Relic Of Vigor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    RELIC_OF_WEALTH("relic_of_wealth", "Relic Of Wealth",
        "Gain the {{Trait}} %s. !{{Gold}}",
        EffectType.PERMANENT, "Chest Trait - Relic Of Wealth") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }

        @Override
        public void onBeforeRewards(MatchRewardContext ctx, RogueRun run) {
            ctx.goldRewardAdjustment += 3;
        }
    },
    RELIC_OF_WISDOM("relic_of_wisdom", "Relic Of Wisdom",
            TRAIT_GAIN_DESCRIPTION,
            EffectType.PERMANENT, "Chest Trait - Relic Of Wisdom") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            human.setStartingHand(human.getStartingHand() + 1);
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_CARE("shield_of_care", "Shield Of Care",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of Care") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_CONVALESCENCE("shield_of_convalescence", "Shield Of Convalescence",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of Convalescence") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_FAITH("shield_of_faith", "Shield Of Faith",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of Faith") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_GHOSTS("shield_of_ghosts", "Shield Of Ghosts",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of Ghosts") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_MACHINATION("shield_of_machination", "Shield Of Machination",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of Machination") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SHIELD_OF_THE_GODS("shield_of_the_gods", "Shield Of The Gods",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Shield Of The Gods") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_ABZAN("sigil_of_abzan", "Sigil Of Abzan",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of Abzan") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_BRIGHTHEARTH("sigil_of_brighthearth", "Sigil Of Brighthearth",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of Brighthearth") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_JESKAI("sigil_of_jeskai", "Sigil Of Jeskai",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of Jeskai") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_MULTICOLOR("sigil_of_multicolor", "Sigil Of Multicolor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of Multicolor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_BEANSTALK("sigil_of_the_beanstalk", "Sigil Of The Beanstalk",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Beanstalk") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_FLAME("sigil_of_the_flame", "Sigil Of The Flame",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Flame") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_GOBLIN("sigil_of_the_goblin", "Sigil Of The Goblin",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Goblin") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_KINGDOM("sigil_of_the_kingdom", "Sigil Of The Kingdom",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Kingdom") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_MILITARY("sigil_of_the_military", "Sigil Of The Military",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Military") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_MOLTEN("sigil_of_the_molten", "Sigil Of The Molten",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Molten") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_THE_VEIL("sigil_of_the_veil", "Sigil Of The Veil",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of The Veil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    SIGIL_OF_WELCOME("sigil_of_welcome", "Sigil Of Welcome",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Chest Trait - Sigil Of Welcome") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },

    // Rogue Standard relics (tested in RogueStandardTest); offered only in Rogue Standard runs
    STD_RELIC_SHARD_OF_THE_BLACKBLADE("std_relic_shard_of_the_blackblade", "Shard of the Blackblade",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Shard of the Blackblade") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_FRAGMENT_OF_THE_CELESTUS("std_relic_fragment_of_the_celestus", "Fragment of the Celestus",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Fragment of the Celestus") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_MARDU_WAR_DRUM("std_relic_mardu_war_drum", "Mardu War Drum",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Mardu War Drum") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_TEACHINGS_OF_KERAL_KEEP("std_relic_teachings_of_keral_keep", "Teachings of Keral Keep",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Teachings of Keral Keep") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_GARRUKS_HUNTING_HORN("std_relic_garruks_hunting_horn", "Garruk's Hunting Horn",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Garruk's Hunting Horn") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_BENALISH_WAR_BANNER("std_relic_benalish_war_banner", "Benalish War-Banner",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Benalish War-Banner") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_SERRAS_AEGIS("std_relic_serras_aegis", "Serra's Aegis",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Serra's Aegis") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_IKORIAN_BEHEMOTH_HIDE("std_relic_ikorian_behemoth_hide", "Ikorian Behemoth Hide",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Ikorian Behemoth Hide") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_YAVIMAYA_SEEDPOD("std_relic_yavimaya_seedpod", "Yavimaya Seedpod",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Yavimaya Seedpod") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_SHARD_OF_THE_CONFLUX("std_relic_shard_of_the_conflux", "Shard of the Conflux",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Shard of the Conflux") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_BANNER_OF_KYTHEONS_IRREGULARS("std_relic_banner_of_kytheons_irregulars", "Banner of Kytheon's Irregulars",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Banner of Kytheon's Irregulars") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_ECHO_OF_NYX("std_relic_echo_of_nyx", "Echo of Nyx",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Echo of Nyx") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_BOROS_BATTLE_STANDARD("std_relic_boros_battle_standard", "Boros Battle Standard",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Boros Battle Standard") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_AKROAN_MEDAL_OF_VALOR("std_relic_akroan_medal_of_valor", "Akroan Medal of Valor",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Akroan Medal of Valor") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_PAGE_OF_TAMIYOS_JOURNAL("std_relic_page_of_tamiyos_journal", "Page of Tamiyo's Journal",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Page of Tamiyo's Journal") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_LENS_OF_MELETIS("std_relic_lens_of_meletis", "Lens of Meletis",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Lens of Meletis") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_BIBLIOPLEX_QUILL("std_relic_biblioplex_quill", "Biblioplex Quill",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Biblioplex Quill") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_ORZHOV_DEBT_LEDGER("std_relic_orzhov_debt_ledger", "Orzhov Debt Ledger",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Orzhov Debt Ledger") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_KOR_HEDGE_CHARM("std_relic_kor_hedge_charm", "Kor Hedge Charm",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Kor Hedge Charm") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_WATCH_OF_THE_THRABEN_GATE("std_relic_watch_of_the_thraben_gate", "Watch of the Thraben Gate",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Watch of the Thraben Gate") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_DRAGONLORDS_WARD("std_relic_dragonlords_ward", "Dragonlord's Ward",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Dragonlord's Ward") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_VIAL_OF_SHADOWMOOR_MIST("std_relic_vial_of_shadowmoor_mist", "Vial of Shadowmoor Mist",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Vial of Shadowmoor Mist") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_GAEAS_LIFESEED("std_relic_gaeas_lifeseed", "Gaea's Lifeseed",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Gaea's Lifeseed") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_RAKDOS_ESCAPE_CLAUSE("std_relic_rakdos_escape_clause", "Rakdos Escape Clause",
        TRAIT_GAIN_DESCRIPTION,
        EffectType.PERMANENT, "Rogue Relic - Rakdos Escape Clause") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_SHATTERED_HEDRON("std_relic_shattered_hedron", "Shattered Hedron",
        "Each opponent starts the game with 3 less life.", EffectType.PERMANENT, null) {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            opponent.setStartingLife(Math.max(1, opponent.getStartingLife() - 3));
        }
    },
    STD_RELIC_SHARD_OF_THE_MIGHTSTONE("std_relic_shard_of_the_mightstone", "Shard of the Mightstone",
        "Your starting hand size is increased by one.", EffectType.PERMANENT, null) {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            human.setStartingHand(human.getStartingHand() + 1);
        }
    },
    STD_RELIC_ANKH_OF_AMONKHET("std_relic_ankh_of_amonkhet", "Ankh of Amonkhet",
        "Gain 5 Vigor now. Your maximum Vigor becomes 25.", EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            int vigor = run.getCurrentLife();      // setMaxLife rescales the current value; keep it
            run.setMaxLife(Math.max(run.getMaxLife(), 25));
            run.setCurrentLife(Math.min(run.getMaxLife(), vigor + 5));
        }
    },
    STD_RELIC_ARCLIGHT_FEATHER("std_relic_arclight_feather", "Arclight Feather",
        "After each victory, gain 2 additional Vigor.", EffectType.PERMANENT, null) {
        @Override
        public void onMatchWin(RogueRun run) {
            run.gainLifeUpToMax(2);
        }
    },
    STD_RELIC_SULTAI_JADE_PENDANT("std_relic_sultai_jade_pendant", "Sultai Jade Pendant",
        "After each elite victory, gain 6 additional Vigor.", EffectType.PERMANENT, null) {
        @Override
        public void onMatchWin(RogueRun run) {
            if (run.getCurrentNode() instanceof forge.gamemodes.rogue.path.NodePlanebound node
                && node.getPlaneboundType() != forge.gamemodes.rogue.RoguePlaneboundType.NORMAL) {
                run.gainLifeUpToMax(6);
            }
        }
    },
    STD_RELIC_UGINS_SCALE("std_relic_ugins_scale", "Ugin's Scale",
        "Vigor you lose after each victory is reduced by 1.", EffectType.PERMANENT, null),
    STD_RELIC_GHIRAPUR_MERCHANT_URN("std_relic_ghirapur_merchant_urn", "Ghirapur Merchant Urn",
        "Earn 10 additional coins after each victory.", EffectType.PERMANENT, null) {
        @Override
        public void onBeforeRewards(MatchRewardContext ctx, RogueRun run) {
            ctx.standardCoins += 10;
        }
    },
    STD_RELIC_AZORIUS_EFFICIENCY_WRIT("std_relic_azorius_efficiency_writ", "Azorius Efficiency Writ",
        "Whenever you win a game with a deck at this battle's minimum size, earn 15 coins.", EffectType.PERMANENT, null) {
        @Override
        public void onBeforeRewards(MatchRewardContext ctx, RogueRun run) {
            if (run.isStandard() && forge.gamemodes.rogue.RogueStandard.countMain(run.getCurrentDeck())
                    <= forge.gamemodes.rogue.RogueStandard.minimumDeckSize(run, run.getCurrentBattleNumber())) {
                ctx.standardCoins += 15;
            }
        }
    },
    STD_RELIC_CAPENNA_FAMILY_COIN("std_relic_capenna_family_coin", "Capenna Family Coin",
        "Bazaar prices are reduced by 25%, rounded down.", EffectType.PERMANENT, null) {
        @Override
        public void onBeforeBazaar(BazaarContext ctx, RogueRun run) {
            ctx.pricePercentAdjustment -= 25;
        }
    },
    STD_RELIC_THUNDER_JUNCTION_BOUNTY_MAP("std_relic_thunder_junction_bounty_map", "Thunder Junction Bounty Map",
        "{{Card Reward}}s show one more option.", EffectType.PERMANENT, null) {
        @Override
        public void onCardReward(CardRewardContext ctx, RogueRun run) {
            ctx.additionalNonMythicCards++;
        }
    },
    STD_RELIC_QUANDRIX_REDUCTION_PRIMER("std_relic_quandrix_reduction_primer", "Quandrix Reduction Primer",
        "Your minimum deck size is reduced by 5.", EffectType.PERMANENT, null),

    // Shop relics (GDD E02, E03, R02), possible now that the Standard shop sells boosters and singles
    STD_RELIC_OBSCURA_REBATE_TICKET("std_relic_obscura_rebate_ticket", "Obscura Rebate Ticket",
        "Whenever you buy a booster, get 15 coins back.", EffectType.PERMANENT, null),
    STD_RELIC_RAVNICAN_CURIO_STAMP("std_relic_ravnican_curio_stamp", "Ravnican Curio Stamp",
        "Each single card you buy comes with a random card of the same rarity or lower.", EffectType.PERMANENT, null),
    STD_RELIC_OMENPATH_TRAVELERS_PASS("std_relic_omenpath_travelers_pass", "Omenpath Traveler's Pass",
        "Shops offer one more booster.", EffectType.PERMANENT, null),

    // Relics brought from NeoForge's Ascent mode (André, 26/12/2026): the cards are in res/rogue/cards/rogue_relic_neo_*,
    // their rarity and color in res/rogue/ui/neo-relics.txt (RogueNeoRelics)
    STD_RELIC_NEO_AEGIS_ETERNAL("std_relic_neo_aegis_eternal", "Aegis Eternal", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Aegis Eternal") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_ASCENDANT_GEODE("std_relic_neo_ascendant_geode", "Ascendant Geode", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Ascendant Geode") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BANNER_OF_LEGIONS("std_relic_neo_banner_of_legions", "Banner of Legions", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Banner of Legions") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BEHEMOTH_BESTIARY("std_relic_neo_behemoth_bestiary", "Behemoth Bestiary", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Behemoth Bestiary") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BERSERKERS_MASK("std_relic_neo_berserkers_mask", "Berserker's Mask", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Berserker's Mask") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BLOODSWORN_BLADE("std_relic_neo_bloodsworn_blade", "Bloodsworn Blade", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Bloodsworn Blade") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BONE_RATTLE("std_relic_neo_bone_rattle", "Bone Rattle", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Bone Rattle") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_BULWARK_PAULDRON("std_relic_neo_bulwark_pauldron", "Bulwark Pauldron", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Bulwark Pauldron") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CANOPY_MANTLE("std_relic_neo_canopy_mantle", "Canopy Mantle", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Canopy Mantle") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CHALICE_OF_AGES("std_relic_neo_chalice_of_ages", "Chalice of Ages", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Chalice of Ages") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CHALICE_OF_WELCOME("std_relic_neo_chalice_of_welcome", "Chalice of Welcome", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Chalice of Welcome") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CHARNEL_MOUND("std_relic_neo_charnel_mound", "Charnel Mound", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Charnel Mound") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CHRONICLE_PAGE("std_relic_neo_chronicle_page", "Chronicle Page", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Chronicle Page") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_COFFERS_KEY("std_relic_neo_coffers_key", "Coffers Key", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Coffers Key") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_COPPER_RING("std_relic_neo_copper_ring", "Copper Ring", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Copper Ring") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CRACKED_LENS("std_relic_neo_cracked_lens", "Cracked Lens", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Cracked Lens") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CROWN_OF_ASCENT("std_relic_neo_crown_of_ascent", "Crown of Ascent", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Crown of Ascent") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_CROWN_OF_THE_ETERNAL("std_relic_neo_crown_of_the_eternal", "Crown of the Eternal", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Crown of the Eternal") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_DENIAL_CODEX("std_relic_neo_denial_codex", "Denial Codex", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Denial Codex") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_EARTHWAKER_RING("std_relic_neo_earthwaker_ring", "Earthwaker Ring", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Earthwaker Ring") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_ECHOING_CADENCE("std_relic_neo_echoing_cadence", "Echoing Cadence", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Echoing Cadence") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_EMBER_TOTEM("std_relic_neo_ember_totem", "Ember Totem", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Ember Totem") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_FIREBRAND_URN("std_relic_neo_firebrand_urn", "Firebrand Urn", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Firebrand Urn") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_FONT_OF_SOULS("std_relic_neo_font_of_souls", "Font of Souls", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Font of Souls") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_FORGEFATHERS_ANVIL("std_relic_neo_forgefathers_anvil", "Forgefather's Anvil", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Forgefather's Anvil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_FROSTBOUND_HEART("std_relic_neo_frostbound_heart", "Frostbound Heart", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Frostbound Heart") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GAMBLERS_DIE("std_relic_neo_gamblers_die", "Gambler's Die", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Gambler's Die") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GHOULS_LANTERN("std_relic_neo_ghouls_lantern", "Ghoul's Lantern", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Ghoul's Lantern") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GILDED_GEAR("std_relic_neo_gilded_gear", "Gilded Gear", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Gilded Gear") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GLASS_WINGS("std_relic_neo_glass_wings", "Glass Wings", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Glass Wings") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GRAVEBOUND_CENSER("std_relic_neo_gravebound_censer", "Gravebound Censer", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Gravebound Censer") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_GRAVECALLERS_TITHE("std_relic_neo_gravecallers_tithe", "Gravecaller's Tithe", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Gravecaller's Tithe") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HEART_OF_THE_MOUNTAIN("std_relic_neo_heart_of_the_mountain", "Heart of the Mountain", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Heart of the Mountain") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HERALDS_LAUREL("std_relic_neo_heralds_laurel", "Herald's Laurel", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Herald's Laurel") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HOARDERS_CROWN("std_relic_neo_hoarders_crown", "Hoarder's Crown", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Hoarder's Crown") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HOURGLASS_OF_KINGS("std_relic_neo_hourglass_of_kings", "Hourglass of Kings", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Hourglass of Kings") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HUNGERING_SKULL("std_relic_neo_hungering_skull", "Hungering Skull", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Hungering Skull") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_HUNTERS_CHARM("std_relic_neo_hunters_charm", "Hunter's Charm", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Hunter's Charm") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_KINDLERS_FLINT("std_relic_neo_kindlers_flint", "Kindler's Flint", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Kindler's Flint") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_KINDLING_BLADE("std_relic_neo_kindling_blade", "Kindling Blade", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Kindling Blade") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_LEDGER_OF_MERCIES("std_relic_neo_ledger_of_mercies", "Ledger of Mercies", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Ledger of Mercies") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_LUCKY_COIN("std_relic_neo_lucky_coin", "Lucky Coin", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Lucky Coin") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_MIDNIGHT_OFFERING("std_relic_neo_midnight_offering", "Midnight Offering", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Midnight Offering") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_MINDWELL_CHARM("std_relic_neo_mindwell_charm", "Mindwell Charm", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Mindwell Charm") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_MIRRORWAKE_SHIELD("std_relic_neo_mirrorwake_shield", "Mirrorwake Shield", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Mirrorwake Shield") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_MOSSGROWN_SIGIL("std_relic_neo_mossgrown_sigil", "Mossgrown Sigil", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Mossgrown Sigil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_MUSTER_HORN("std_relic_neo_muster_horn", "Muster Horn", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Muster Horn") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_ORACLE_LENS("std_relic_neo_oracle_lens", "Oracle Lens", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Oracle Lens") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_PATHFINDERS_MAP("std_relic_neo_pathfinders_map", "Pathfinder's Map", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Pathfinder's Map") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_PHOENIX_HEART("std_relic_neo_phoenix_heart", "Phoenix Heart", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Phoenix Heart") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_PILGRIMS_CHALICE("std_relic_neo_pilgrims_chalice", "Pilgrim's Chalice", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Pilgrim's Chalice") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_PILGRIMS_WARD("std_relic_neo_pilgrims_ward", "Pilgrim's Ward", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Pilgrim's Ward") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_PREDATORS_FANG("std_relic_neo_predators_fang", "Predator's Fang", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Predator's Fang") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_RECRUITERS_PENNANT("std_relic_neo_recruiters_pennant", "Recruiter's Pennant", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Recruiter's Pennant") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_RELENTLESS_TOTEM("std_relic_neo_relentless_totem", "Relentless Totem", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Relentless Totem") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_RELIQUARY_OF_DAWN("std_relic_neo_reliquary_of_dawn", "Reliquary of Dawn", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Reliquary of Dawn") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_ROOTSONG_HORN("std_relic_neo_rootsong_horn", "Rootsong Horn", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Rootsong Horn") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_ROTTING_HOURGLASS("std_relic_neo_rotting_hourglass", "Rotting Hourglass", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Rotting Hourglass") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_RUMMAGERS_TORCH("std_relic_neo_rummagers_torch", "Rummager's Torch", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Rummager's Torch") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_RUSTED_BUCKLER("std_relic_neo_rusted_buckler", "Rusted Buckler", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Rusted Buckler") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SCHOLARS_QUILL("std_relic_neo_scholars_quill", "Scholar's Quill", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Scholar's Quill") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SCOUTS_MAP("std_relic_neo_scouts_map", "Scout's Map", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Scout's Map") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SCRAPPERS_ANVIL("std_relic_neo_scrappers_anvil", "Scrapper's Anvil", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Scrapper's Anvil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SERAPHS_ACCORD("std_relic_neo_seraphs_accord", "Seraph's Accord", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Seraph's Accord") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SERPENT_COIL("std_relic_neo_serpent_coil", "Serpent Coil", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Serpent Coil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SHARPENED_FANG("std_relic_neo_sharpened_fang", "Sharpened Fang", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Sharpened Fang") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SHEPHERDS_LANTERN("std_relic_neo_shepherds_lantern", "Shepherd's Lantern", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Shepherd's Lantern") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SKYREEF_SHELL("std_relic_neo_skyreef_shell", "Skyreef Shell", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Skyreef Shell") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SMITHS_BLESSING("std_relic_neo_smiths_blessing", "Smith's Blessing", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Smith's Blessing") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SMOLDERING_VEIN("std_relic_neo_smoldering_vein", "Smoldering Vein", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Smoldering Vein") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_STAMPEDE_IDOL("std_relic_neo_stampede_idol", "Stampede Idol", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Stampede Idol") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_STANDARD_OF_KIN("std_relic_neo_standard_of_kin", "Standard of Kin", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Standard of Kin") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_STONEHEART_IDOL("std_relic_neo_stoneheart_idol", "Stoneheart Idol", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Stoneheart Idol") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SUNLIT_AEGIS("std_relic_neo_sunlit_aegis", "Sunlit Aegis", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Sunlit Aegis") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SWIFTFOOT_ANKLET("std_relic_neo_swiftfoot_anklet", "Swiftfoot Anklet", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Swiftfoot Anklet") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_SWINDLERS_MASK("std_relic_neo_swindlers_mask", "Swindler's Mask", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Swindler's Mask") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_TAUNTING_BANNER("std_relic_neo_taunting_banner", "Taunting Banner", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Taunting Banner") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_THE_INFINITE_TOME("std_relic_neo_the_infinite_tome", "The Infinite Tome", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - The Infinite Tome") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_THORNVEIL_CLOAK("std_relic_neo_thornveil_cloak", "Thornveil Cloak", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Thornveil Cloak") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_TIDAL_COMPASS("std_relic_neo_tidal_compass", "Tidal Compass", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Tidal Compass") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_TINKERS_GEAR("std_relic_neo_tinkers_gear", "Tinker's Gear", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Tinker's Gear") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_TITANS_GRASP("std_relic_neo_titans_grasp", "Titan's Grasp", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Titan's Grasp") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_TYRANTS_MIRROR("std_relic_neo_tyrants_mirror", "Tyrant's Mirror", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Tyrant's Mirror") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_UNBROKEN_SEAL("std_relic_neo_unbroken_seal", "Unbroken Seal", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Unbroken Seal") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_VANGUARDS_GAUNTLET("std_relic_neo_vanguards_gauntlet", "Vanguard's Gauntlet", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Vanguard's Gauntlet") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WANDERERS_COMPASS("std_relic_neo_wanderers_compass", "Wanderer's Compass", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Wanderer's Compass") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WARDEN_SEAL("std_relic_neo_warden_seal", "Warden's Seal", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Warden's Seal") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WARLORDS_STANDARD("std_relic_neo_warlords_standard", "Warlord's Standard", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Warlord's Standard") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WELLSPRING_STONE("std_relic_neo_wellspring_stone", "Wellspring Stone", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Wellspring Stone") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WHETSTONE_SIGIL("std_relic_neo_whetstone_sigil", "Whetstone Sigil", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Whetstone Sigil") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WHISPERING_DEBT("std_relic_neo_whispering_debt", "Whispering Debt", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Whispering Debt") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WIDOWS_TOLL("std_relic_neo_widows_toll", "Widow's Toll", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Widow's Toll") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WILDWOOD_COMPASS("std_relic_neo_wildwood_compass", "Wildwood Compass", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Wildwood Compass") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WINDRIDER_CLOAK("std_relic_neo_windrider_cloak", "Windrider Cloak", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Windrider Cloak") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_RELIC_NEO_WINGS_OF_THE_ASCENDED("std_relic_neo_wings_of_the_ascended", "Wings of the Ascended", TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT,
        "Rogue Relic - Wings of the Ascended") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },

    // Dark relics (GDD: strong benefit with a drawback; choose 1 of 3 after the first and second boss)
    STD_DARK_CROWN_OF_THE_SENGIR("std_dark_crown_of_the_sengir", "Crown of the Sengir",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Crown of the Sengir") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_GRUUL_BLOOD_PACT("std_dark_gruul_blood_pact", "Gruul Blood Pact",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Gruul Blood Pact") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_ETHERIUM_GLASS_PLATE("std_dark_etherium_glass_plate", "Etherium Glass Plate",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Etherium Glass Plate") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_KOLAGHANS_WARSPEAR("std_dark_kolaghans_warspear", "Kolaghan's Warspear",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Kolaghan's Warspear") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_ARCHIVE_OF_LOST_TOLARIA("std_dark_archive_of_lost_tolaria", "Archive of Lost Tolaria",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Archive of Lost Tolaria") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_ORAZCA_GOLDEN_CUP("std_dark_orazca_golden_cup", "Orazca Golden Cup",
        TRAIT_GAIN_DESCRIPTION, EffectType.PERMANENT, "Rogue Relic - Orazca Golden Cup") {
        @Override
        public void onMatchStart(RegisteredPlayer human, RegisteredPlayer opponent, RogueRun run) {
            human.setStartingHand(human.getStartingHand() + 1);   // the emblem lowers the maximum hand size
            addEffectCardToCommandZone(human);
        }
    },
    STD_DARK_VOW_OF_THE_ONE_SPARK("std_dark_vow_of_the_one_spark", "Vow of the One Spark",
        "Your deck can't contain more than one copy of each nonbasic card. Your minimum deck size is reduced by 10.",
        EffectType.PERMANENT, null),
    STD_DARK_TREASURY_OF_THE_OBZEDAT("std_dark_treasury_of_the_obzedat", "Treasury of the Obzedat",
        "You earn 50% more coins. Your maximum Vigor is reduced by 5.", EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            int vigor = run.getCurrentLife();      // setMaxLife rescales the current value; keep it
            run.setMaxLife(Math.max(1, run.getMaxLife() - 5));
            run.setCurrentLife(Math.min(run.getMaxLife(), vigor));
            run.addChestEffect(this);              // the coin bonus lasts for the run
        }
    },
    STD_DARK_PURSE_OF_THE_BROKERS("std_dark_purse_of_the_brokers", "Purse of the Brokers",
        "Gain 150 coins now. Cards you steal after victories show one fewer option.", EffectType.ONESHOT, null) {
        @Override
        public void applyEffect(RogueRun run, EffectResultContext ctx) {
            run.addGold(150);
            run.addChestEffect(this);              // the smaller steal lasts for the run
        }
    },
    STD_DARK_CALDAIA_BLACK_MARKET_SEAL("std_dark_caldaia_black_market_seal", "Caldaia Black Market Seal",
        "Shop prices are reduced by 40%. Boss victories don't restore Vigor.", EffectType.PERMANENT, null) {
        @Override
        public void onBeforeBazaar(BazaarContext ctx, RogueRun run) {
            ctx.pricePercentAdjustment -= 40;
        }
    };

    /** Relics designed for 20-life Standard games; Rogue Commander runs do not offer them. */
    public boolean isStandardRelic() {
        return id.startsWith("std_relic_") || isDarkRelic();
    }

    /** Dark relics are offered only by the chest after a boss (1 of 3), never in shops or other chests. */
    public boolean isDarkRelic() {
        return id.startsWith("std_dark_");
    }

    private final String id;
    private final String displayName;
    private final String description;
    private final EffectType effectType;
    private final String effectCardReference;

    ChestEffect(String id, String displayName, String description, EffectType effectType,
                String effectCardReference) {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.effectType = effectType;
        this.effectCardReference = effectCardReference;
    }

    @Override
    public void applyEffect(RogueRun run, EffectResultContext ctx) { /* Override in ONESHOT constants to apply immediate chest effects. */ }

    @Override
    public EffectType getEffectType() { return effectType; }

    @Override
    public String getId() { return id; }

    @Override
    public String getDisplayName() { return displayName; }

    @Override
    public String getRawDescription() {
        if (isStandardRelic() && effectCardReference == null) {
            // Rogue Standard run relics have their text in the language files (English and Portuguese)
            String key = "lblRogueStdRelic_" + id;
            String text = forge.gamemodes.rogue.RogueStandard.message(key);
            if (!text.startsWith(key)) {
                return text;
            }
        }
        return formatEffectCardDescription(description);
    }

    @Override
    public String getEffectCardReference() { return effectCardReference; }

    public static List<ChestEffect> getAvailableEffects(RogueRun run, EffectType effectType) {
        List<String> activeChestEffectIds = run.getActiveChestEffects().stream()
            .map(RogueEffect::getId)
            .collect(Collectors.toList());

        List<ChestEffect> effects = new ArrayList<>();
        for (ChestEffect chestEffect : ChestEffect.values()) {
            if ((effectType == null || chestEffect.getEffectType() == effectType)
                && !activeChestEffectIds.contains(chestEffect.getId())
                && (run.isStandard() == chestEffect.isStandardRelic())
                && !chestEffect.isDarkRelic()
                && forge.gamemodes.rogue.RogueNeoRelics.fitsDeck(chestEffect, run)) {
                effects.add(chestEffect);
            }
        }
        return effects;
    }

    /** Dark relics the run does not have yet. */
    public static List<ChestEffect> getAvailableDarkRelics(RogueRun run) {
        List<String> active = run.getActiveChestEffects().stream().map(RogueEffect::getId).collect(Collectors.toList());
        List<ChestEffect> effects = new ArrayList<>();
        for (ChestEffect chestEffect : ChestEffect.values()) {
            if (chestEffect.isDarkRelic() && !active.contains(chestEffect.getId())) {
                effects.add(chestEffect);
            }
        }
        return effects;
    }

    public static ChestEffect fromId(String id) {
        for (ChestEffect cl : values())
            if (cl.id.equals(id)) return cl;
        return null;
    }
}
