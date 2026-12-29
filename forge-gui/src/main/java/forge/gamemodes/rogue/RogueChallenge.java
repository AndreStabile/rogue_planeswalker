package forge.gamemodes.rogue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import forge.game.card.Card;
import forge.game.keyword.Keyword;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.path.NodeEvent;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.item.PaperCard;
import org.tinylog.Logger;

/**
 * What a locked planeswalker asks for before accepting a duel (André, 28/12/2026): a feat of its own deck's kind, done with
 * any character. Written in the character's .meta file as "challenge=Kind$ number | Where$ Elite", so that the numbers can
 * be tuned without touching the code. Its text is lblRogueStdCh_Kind.
 */
public final class RogueChallenge {
    /** Where the feat counts: any won battle, only against elites, bosses and duels, only against bosses, or along the run. */
    public enum Where { ANY, ELITE, BOSS, RUN }

    public enum Kind {
        // read from the table when the battle ends
        CreaturesInPlay, OpponentCreaturesInGraveyard, OpponentGraveyard, ArtifactsInPlay, CreaturePower, CountersOnCreature,
        TotalPower, LoneCreature, LandsInPlay, FlyersInPlay, FlyerPower, LifeAtMost, NoLifeLost, WinByTurn, SharedType,
        OwnGraveyard, AttachedToCreature, OpponentHandEmpty, CardsInHand, LandsAndGraveyard,
        // known when the battle starts
        SmallestDeck, VigorAtMost, PactAccepted,
        // counted while the battle is played
        SpellsInTurn, CombatDamageTurns, GraveyardPlays, ArtifactsSacrificed, BigSpellByTurn, NoncreatureSpells,
        OpponentDeathsInTurn, AttackEveryTurn, AttackersInTurn, NoncombatDamage, ManaInTurn, LifeGained, SpellsCountered,
        OwnCreaturesDied, CreaturesReturned,
        // read from the run
        CardsStolen, Relics, ArtifactsInDeck, Coins, Vigor, LegendariesInDeck, ElitesWon, EventsVisited;

        /** Whether it is read from the run after each stop, instead of from a won battle. */
        public boolean ofRun() {
            return ordinal() >= CardsStolen.ordinal();
        }
    }

    private final Kind kind;
    private final int number;
    private final int turn;
    private final Where where;

    private RogueChallenge(final Kind kind, final int number, final int turn, final Where where) {
        this.kind = kind;
        this.number = number;
        this.turn = turn;
        this.where = kind.ofRun() ? Where.RUN : where;
    }

    /** Reads "Kind$ number [second number] | Where$ Elite" (the second is the last turn of BigSpellByTurn and the attackers of
     * AttackEveryTurn), or gives null when there is none or it is not known. */
    public static RogueChallenge parse(final String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            RogueChallenge challenge = null;
            Where where = Where.ANY;
            final String[] parts = text.split("\\|");
            for (int i = parts.length - 1; i >= 0; i--) {
                final String key = parts[i].substring(0, parts[i].indexOf('$')).trim();
                final String value = parts[i].substring(parts[i].indexOf('$') + 1).trim();
                if (key.equals("Where")) {
                    where = Where.valueOf(value.toUpperCase(java.util.Locale.ROOT));
                } else {
                    final String[] numbers = value.split(" +");
                    challenge = new RogueChallenge(Kind.valueOf(key), value.isEmpty() ? 0 : Integer.parseInt(numbers[0]),
                        numbers.length > 1 ? Integer.parseInt(numbers[1]) : 0, where);
                }
            }
            return challenge;
        } catch (final RuntimeException e) {
            Logger.warn("Unknown Rogue challenge: {}", text);
            return null;
        }
    }

    public Kind kind() {
        return kind;
    }

    public int number() {
        return number;
    }

    public Where where() {
        return where;
    }

    /** The feat in the player's language, with where it counts when that is not everywhere. */
    public String text() {
        final String feat = RogueStandard.message("lblRogueStdCh_" + kind.name(), number, turn);
        return switch (where) {
            case ELITE -> feat + " " + RogueStandard.message("lblRogueStdChWhereElite");
            case BOSS -> feat + " " + RogueStandard.message("lblRogueStdChWhereBoss");
            default -> feat;
        };
    }

    /** Whether a won battle against this kind of opponent did it. */
    public boolean metInBattle(final RogueBattleTally tally, final RoguePlaneboundType opponent) {
        if (kind.ofRun() || tally == null || tally.hero() == null) {
            return false;
        }
        if (where == Where.BOSS && opponent != RoguePlaneboundType.BOSS
                || where == Where.ELITE && opponent != RoguePlaneboundType.BOSS && opponent != RoguePlaneboundType.ELITE) {
            return false;
        }
        return switch (kind) {
            case LoneCreature -> creatures(tally.hero()).size() == number;
            case LifeAtMost -> tally.hero().getLife() <= number;
            case NoLifeLost -> tally.hero().getLife() >= tally.hero().getStartingLife();
            case WinByTurn -> tally.hero().getTurn() <= number;
            case OpponentHandEmpty -> tally.opponents().stream().allMatch(p -> p.getCardsIn(ZoneType.Hand).isEmpty());
            case SmallestDeck -> tally.smallestDeck();
            case VigorAtMost -> tally.startVigor() <= number;
            case PactAccepted -> tally.pact();
            case BigSpellByTurn -> tally.bigSpellBy(number, turn);
            case AttackEveryTurn -> tally.attackedEveryTurnFrom(number, turn);
            default -> battleValue(tally) >= number;
        };
    }

    /** The count of the feats that ask for "this many or more". */
    int battleValue(final RogueBattleTally tally) {
        final Player hero = tally.hero();
        return switch (kind) {
            case CreaturesInPlay -> creatures(hero).size();
            case OpponentCreaturesInGraveyard -> tally.opponents().stream()
                .mapToInt(p -> count(p.getCardsIn(ZoneType.Graveyard), Card::isCreature)).sum();
            case OpponentGraveyard -> tally.opponents().stream().mapToInt(p -> p.getCardsIn(ZoneType.Graveyard).size()).sum();
            case ArtifactsInPlay -> count(hero.getCardsIn(ZoneType.Battlefield), Card::isArtifact);
            case CreaturePower -> creatures(hero).stream().mapToInt(Card::getNetPower).max().orElse(0);
            case CountersOnCreature -> creatures(hero).stream()
                .mapToInt(c -> c.getCounters(forge.game.card.CounterEnumType.P1P1)).max().orElse(0);
            case TotalPower -> creatures(hero).stream().mapToInt(c -> Math.max(0, c.getNetPower())).sum();
            case LandsInPlay -> count(hero.getCardsIn(ZoneType.Battlefield), Card::isLand);
            case FlyersInPlay -> count(creatures(hero), c -> c.hasKeyword(Keyword.FLYING));
            case FlyerPower -> creatures(hero).stream().filter(c -> c.hasKeyword(Keyword.FLYING)).mapToInt(Card::getNetPower).max().orElse(0);
            case SharedType -> sharedType(creatures(hero));
            case OwnGraveyard -> hero.getCardsIn(ZoneType.Graveyard).size();
            case AttachedToCreature -> creatures(hero).stream()
                .mapToInt(c -> count(c.getAttachedCards(), a -> a.isEquipment() || a.isAura())).max().orElse(0);
            case CardsInHand -> hero.getCardsIn(ZoneType.Hand).size();
            case LandsAndGraveyard -> count(hero.getCardsIn(List.of(ZoneType.Battlefield, ZoneType.Graveyard)), Card::isLand);
            default -> tally.count(kind);
        };
    }

    /** How far the run is, for the feats read from the run. */
    public int runValue(final RogueRun run) {
        return switch (kind) {
            case CardsStolen -> run.getCardsStolen();
            case Relics -> run.getActiveChestEffects().size();
            case Coins -> run.getCurrentGold();
            case Vigor -> run.getCurrentLife();
            case ArtifactsInDeck -> inDeck(run, pc -> pc.getRules().getType().isArtifact());
            case LegendariesInDeck -> inDeck(run, pc -> pc.getRules().getType().isLegendary() && pc.getRules().getType().isPermanent());
            case ElitesWon -> completed(run, node -> node instanceof NodePlanebound pb && pb.getPlaneboundType() == RoguePlaneboundType.ELITE);
            case EventsVisited -> completed(run, NodeEvent.class::isInstance);
            default -> 0;
        };
    }

    public boolean metInRun(final RogueRun run) {
        return kind.ofRun() && runValue(run) >= number;
    }

    private static List<Card> creatures(final Player p) {
        return p.getCreaturesInPlay();
    }

    private static int count(final Iterable<Card> cards, final java.util.function.Predicate<Card> which) {
        int n = 0;
        for (final Card c : cards) {
            if (which.test(c)) n++;
        }
        return n;
    }

    private static int sharedType(final List<Card> creatures) {
        final Map<String, Integer> types = new HashMap<>();
        for (final Card c : creatures) {
            for (final String type : c.getType().getCreatureTypes()) {
                types.putIfAbsent(type, 0);
            }
        }
        return types.keySet().stream().mapToInt(type -> count(creatures, c -> c.getType().hasCreatureType(type))).max().orElse(0);
    }

    private static int inDeck(final RogueRun run, final java.util.function.Predicate<PaperCard> which) {
        int n = 0;
        if (run.getCurrentDeck() != null) {
            for (final Map.Entry<PaperCard, Integer> e : RogueStandard.toMatchDeck(run.getCurrentDeck()).getMain()) {
                if (which.test(e.getKey())) n += e.getValue();
            }
        }
        return n;
    }

    private static int completed(final RogueRun run, final java.util.function.Predicate<RoguePathNode> which) {
        return run.getPath() == null ? 0 : (int) run.getPath().getNodes().stream().filter(n -> n.isCompleted() && which.test(n)).count();
    }

    @Override
    public String toString() {
        return kind + " " + number + " " + where;
    }
}
