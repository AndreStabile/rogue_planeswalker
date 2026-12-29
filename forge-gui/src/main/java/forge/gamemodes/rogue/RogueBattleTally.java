package forge.gamemodes.rogue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;

import com.google.common.eventbus.Subscribe;

import forge.game.Game;
import forge.game.card.CardView;
import forge.game.event.GameEventAttackersDeclared;
import forge.game.event.GameEventCardChangeZone;
import forge.game.event.GameEventCardSacrificed;
import forge.game.event.GameEventPlayerDamaged;
import forge.game.event.GameEventPlayerLivesChanged;
import forge.game.event.GameEventSpellAbilityCast;
import forge.game.player.Player;
import forge.game.player.PlayerView;
import forge.game.spellability.SpellAbility;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.RogueChallenge.Kind;

/**
 * Counts, while a battle is played, what the table no longer shows at its end: the feats of {@link RogueChallenge} that are
 * about a turn or about the whole battle. It listens to the game's own events, so it never changes the game.
 */
public final class RogueBattleTally {
    private final int startVigor;
    private final boolean smallestDeck;
    private final boolean pact;

    private Game game;
    private Player hero;
    private final Map<Kind, Integer> counts = new EnumMap<>(Kind.class);
    /** The hero's own turns in which it dealt combat damage to the opponent, and those in which it attacked with how many creatures. */
    private final TreeSet<Integer> combatDamageTurns = new TreeSet<>();
    private final TreeMap<Integer, Integer> attackTurns = new TreeMap<>();
    /** {own turn, mana value} of each spell the hero cast. */
    private final List<int[]> spells = new ArrayList<>();
    private int deathsTurn;
    private int deathsInTurn;

    /** For the battle this run is about to play. */
    public RogueBattleTally(final RogueRun run, final int battleNumber) {
        this(run.getCurrentLife(), RogueStandard.countMain(run.getCurrentDeck()) <= RogueStandard.minimumDeckSize(run, battleNumber),
            run.isPactAccepted());
    }

    RogueBattleTally(final int startVigor, final boolean smallestDeck, final boolean pact) {
        this.startVigor = startVigor;
        this.smallestDeck = smallestDeck;
        this.pact = pact;
    }

    /** Starts counting for the player this picks, from before the first turn. */
    public void watch(final Game watched, final Predicate<Player> isHero) {
        game = watched;
        for (final Player p : watched.getRegisteredPlayers()) {
            if (isHero.test(p)) hero = p;
        }
        if (hero != null) {
            watched.subscribeToEvents(this);
        }
    }

    public Player hero() {
        return hero;
    }

    /** Everyone else, beaten or not. */
    List<Player> opponents() {
        final List<Player> others = new ArrayList<>();
        for (final Player p : game.getRegisteredPlayers()) {
            if (p != hero) others.add(p);
        }
        return others;
    }

    int startVigor() {
        return startVigor;
    }

    boolean smallestDeck() {
        return smallestDeck;
    }

    boolean pact() {
        return pact;
    }

    int count(final Kind kind) {
        if (kind == Kind.CombatDamageTurns) {
            return longestRow(combatDamageTurns);
        }
        if (kind == Kind.SpellsCountered) {
            return hero.getSpellsCounteredThisGame();
        }
        return counts.getOrDefault(kind, 0);
    }

    boolean bigSpellBy(final int manaValue, final int turn) {
        return spells.stream().anyMatch(s -> s[0] <= turn && s[1] >= manaValue);
    }

    /** The turn the battle ended in is forgiven when the win came before its combat. */
    boolean attackedEveryTurnFrom(final int first, final int attackers) {
        int last = hero.getTurn();
        if (!attackTurns.containsKey(last) && game.getPhaseHandler().getPlayerTurn() == hero) {
            last--;
        }
        if (last < first) {
            return false;
        }
        for (int turn = first; turn <= last; turn++) {
            if (attackTurns.getOrDefault(turn, 0) < Math.max(1, attackers)) return false;
        }
        return true;
    }

    private static int longestRow(final TreeSet<Integer> turns) {
        int best = 0;
        int row = 0;
        int before = Integer.MIN_VALUE;
        for (final int turn : turns) {
            row = turn == before + 1 ? row + 1 : 1;
            best = Math.max(best, row);
            before = turn;
        }
        return best;
    }

    private boolean isHero(final PlayerView p) {
        return p != null && p.getId() == hero.getId();
    }

    private void add(final Kind kind, final int amount) {
        counts.merge(kind, amount, Integer::sum);
    }

    private void atLeast(final Kind kind, final int value) {
        counts.merge(kind, value, Math::max);
    }

    @Subscribe
    public void onCast(final GameEventSpellAbilityCast event) {
        final SpellAbility sa = game.getStack().isEmpty() ? null : game.getStack().peekAbility();
        if (sa == null || !sa.isSpell() || sa.isCopied() || sa.getActivatingPlayer() != hero) {
            return;
        }
        spells.add(new int[] {hero.getTurn(), sa.getHostCard().getCMC()});
        atLeast(Kind.SpellsInTurn, hero.getSpellsCastThisTurn());
        atLeast(Kind.ManaInTurn, hero.getExpentThisTurn());
        if (!sa.getHostCard().isCreature()) {
            add(Kind.NoncreatureSpells, 1);
        }
        if (sa.getHostCard().getCastFrom() != null && sa.getHostCard().getCastFrom().is(ZoneType.Graveyard, hero)) {
            add(Kind.GraveyardPlays, 1);
        }
    }

    @Subscribe
    public void onZoneChange(final GameEventCardChangeZone event) {
        if (event.from() == null || event.to() == null || event.card() == null) {
            return;
        }
        final ZoneType from = event.from().zoneType();
        final ZoneType to = event.to().zoneType();
        final CardView card = event.card();
        final boolean own = isHero(card.getOwner());
        final boolean creature = card.getCurrentState().isCreature();
        if (own && from == ZoneType.Graveyard && to == ZoneType.Battlefield) {
            add(Kind.GraveyardPlays, 1);
        }
        if (!creature) {
            return;
        }
        if (own && (from == ZoneType.Battlefield && to == ZoneType.Hand
                || to == ZoneType.Battlefield && (from == ZoneType.Exile || from == ZoneType.Graveyard))) {
            add(Kind.CreaturesReturned, 1);
        }
        if (from == ZoneType.Battlefield && to == ZoneType.Graveyard) {
            if (own) {
                add(Kind.OwnCreaturesDied, 1);
            } else {
                final int turn = game.getPhaseHandler().getTurn();
                deathsInTurn = turn == deathsTurn ? deathsInTurn + 1 : 1;
                deathsTurn = turn;
                atLeast(Kind.OpponentDeathsInTurn, deathsInTurn);
            }
        }
    }

    @Subscribe
    public void onSacrifice(final GameEventCardSacrificed event) {
        if (isHero(event.card().getController()) && event.card().getCurrentState().isArtifact()) {
            add(Kind.ArtifactsSacrificed, 1);
        }
    }

    @Subscribe
    public void onPlayerDamaged(final GameEventPlayerDamaged event) {
        if (event.amount() <= 0 || isHero(event.target()) || event.source() == null || !isHero(event.source().getController())) {
            return;
        }
        if (!event.combat()) {
            add(Kind.NoncombatDamage, event.amount());
        } else if (game.getPhaseHandler().getPlayerTurn() == hero) {
            combatDamageTurns.add(hero.getTurn());
        }
    }

    @Subscribe
    public void onLife(final GameEventPlayerLivesChanged event) {
        if (isHero(event.player()) && event.newLives() > event.oldLives()) {
            add(Kind.LifeGained, event.newLives() - event.oldLives());
        }
    }

    @Subscribe
    public void onAttack(final GameEventAttackersDeclared event) {
        if (isHero(event.player()) && event.attackersMap() != null && !event.attackersMap().isEmpty()) {
            attackTurns.merge(hero.getTurn(), event.attackersMap().size(), Math::max);
            atLeast(Kind.AttackersInTurn, event.attackersMap().size());
        }
    }
}
