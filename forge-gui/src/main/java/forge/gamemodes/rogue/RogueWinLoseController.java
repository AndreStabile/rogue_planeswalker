package forge.gamemodes.rogue;

import com.google.common.collect.ImmutableList;
import forge.LobbyPlayer;
import forge.game.Game;
import forge.game.GameView;
import forge.game.player.Player;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.RogueRun.CarryCard;
import forge.gamemodes.rogue.RogueRun.CarryCardType;
import forge.deck.Deck;
import forge.gamemodes.rogue.effect.CardRewardContext;
import forge.gamemodes.rogue.effect.DefeatContext;
import forge.gamemodes.rogue.effect.MatchRewardContext;
import forge.gamemodes.rogue.effect.RogueEffectComposite;
import forge.gamemodes.rogue.path.NodeEvent;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.gui.interfaces.IButton;
import forge.gui.interfaces.IWinLoseView;
import forge.item.PaperCard;
import forge.util.Localizer;
import forge.util.MyRandom;
import forge.localinstance.achievements.RogueCommanderAchievements;
import forge.localinstance.skin.FSkinProp;
import forge.player.GamePlayerUtil;
import java.util.ArrayList;
import java.util.List;
import org.tinylog.Logger;

/**
 * Controller for Rogue Commander win/lose screen.
 * Handles reward logic after matches.
 */
public class RogueWinLoseController {
    private final Localizer localizer = Localizer.getInstance();

    private final GameView lastGame;
    private final IWinLoseView<? extends IButton> view;
    private final CardRewardHelper.RewardDialog rewardDialog;
    private final boolean wonMatch;
    private final RogueRun currentRun;

    // Carry cards lost during the match (set by handleMatchData, shown by both victory/defeat)
    private List<CarryCard> lostCarryCards = ImmutableList.of();

    public RogueWinLoseController(final GameView game0, final IWinLoseView<? extends IButton> view0,
                                 final RogueRun currentRun0, final CardRewardHelper.RewardDialog rewardDialog0) {
        this.lastGame = game0;
        this.view = view0;
        this.rewardDialog = rewardDialog0;
        this.currentRun = currentRun0;

        // Determine if player won using GameOutcome (more reliable than isMatchWonBy)
        final LobbyPlayer humanLobbyPlayer = GamePlayerUtil.getGuiPlayer();
        if (lastGame.getOutcome() != null) {
            this.wonMatch = lastGame.getOutcome().isWinner(humanLobbyPlayer);
        } else {
            // Fallback if GameOutcome is null (shouldn't happen)
            this.wonMatch = lastGame.isMatchWonBy(humanLobbyPlayer);
        }
    }

    public void showRewards() {
        view.getBtnRestart().setVisible(false);

        // Setup buttons - we're in the win/lose screen, so match is effectively over
        view.getBtnContinue().setVisible(false);
        if (wonMatch) {
            view.getBtnQuit().setText(localizer.getMessage("lblRogueContinueRun"));
        } else {
            view.getBtnQuit().setText(localizer.getMessage("lblRogueEndRun"));
        }

        // Show rewards on a separate thread
        view.showRewards(() -> {
            if (wonMatch) {
                handleMatchVictory();
            } else {
                handleMatchDefeat();
            }
        });
    }

    public boolean hasWonMatch() {
        return wonMatch;
    }

    public boolean hasWonRun() {
        return wonMatch && currentRun != null && currentRun.isRunComplete();
    }

    public boolean hasFailedRun() {
        return currentRun != null && currentRun.isRunFailed();
    }

    private void handleMatchVictory() {
        if (currentRun == null) {
            Logger.error("Cannot record Rogue match victory without an active run");
            return;
        }

        // Rogue Planeswalker's battle summary: Vigor before the battle
        int vigorBefore = currentRun.getCurrentLife();

        // Record the victory (this also marks the node as completed)
        currentRun.recordMatchResult(true);

        // Persist life total and check carry card survival
        handleMatchData();
        int vigorAfterBattle = currentRun.getCurrentLife();
        if (currentRun.isStandard()) {
            readDuelAndChallenges(resolvePlanebound(currentRun.getCurrentNode()));
        }

        // Rogue Standard (GDD 2.3): a win that brings Vigor to 0 still ends the run, before healing.
        if (currentRun.isStandard() && currentRun.getCurrentLife() <= 0) {
            recordMatchStats(RogueMetaProgress.getInstance(), true);
            view.showMessage(RogueStandard.message("lblRogueStdVigorZero"),
                localizer.getMessage("lblRogueEffect"), FSkinProp.ICO_QUEST_CHARM);
            // the win still counts for the planeswalkers to free
            duelLines.addAll(RogueDuels.announce(currentRun, challengesDone));
            showDuelLines(duelLines);
            handleRunDefeat(getDefeatedByCurrentNode(currentRun));
            return;
        }

        // Check if this was the last node (run completed)
        boolean isLastNode = currentRun.isRunComplete() && !RogueEndgame.isOn(currentRun);
        applyVictoryLifeChanges(isLastNode);

        // Get current node for rewards (applies to ALL nodes including Boss)
        RoguePathNode currentNode = currentRun.getCurrentNode();

        // Track gold and echo rewards for showing messages later
        int goldReward = 0;
        int echoReward = 0;

        var progress = RogueMetaProgress.getInstance();

        // Check if rewards should be skipped (e.g. Distortion effect)
        MatchRewardContext rewardCtx = new MatchRewardContext();
        RogueEffectComposite.INSTANCE.onBeforeRewards(rewardCtx, currentRun);

        NodePlanebound planeboundNode = resolvePlanebound(currentNode);

        // Award gold and echo rewards for ALL planebound nodes (including Boss)
        if (planeboundNode != null && !rewardCtx.skipRewards) {
            goldReward = Math.max(0, planeboundNode.getGoldReward() + rewardCtx.goldRewardAdjustment);
            if (currentRun.isStandard()) {
                // GDD 3.4 coin table replaces the type's base gold; curse/wrath extras and effects still add.
                int[] stats = currentRun.getStandardMatchStats();
                int coins = RogueStandard.victoryCoins(currentRun, RogueStandard.victoryCoins(stats[0], stats[1], stats[2],
                    planeboundNode.getPlaneboundType() == RoguePlaneboundType.BOSS) + rewardCtx.standardCoins);
                goldReward = Math.max(0, RogueStandard.coinsToGold(coins)
                    + planeboundNode.getGoldReward() - planeboundNode.getPlaneboundType().getGoldReward()
                    + rewardCtx.goldRewardAdjustment);
            }
            echoReward = currentRun.isStandard()
                ? RogueStandard.echoReward(planeboundNode.getPlaneboundType(), RogueEndgame.isOn(currentRun)
                    ? RogueEndgame.echoLoop(currentRun.getPath().getEndgameFight()) : currentRun.getEndlessLevel())
                : planeboundNode.getEchoReward();

            // Gold is run-specific (spent at Bazaar during the run)
            currentRun.addGold(goldReward);

            // Echoes are meta-progression currency - add directly to meta progress
            if (echoReward > 0) {
                progress.addEchoes(echoReward);
            }
        }

        if (currentRun.isStandard()) {
            challengesDone.addAll(RogueDuels.stopDone(currentRun));
            RogueDuels.place(currentRun, MyRandom.getRandom());
            duelLines.addAll(RogueDuels.announce(currentRun, challengesDone));
            showStandardSummary(planeboundNode, vigorBefore, vigorAfterBattle, goldReward, echoReward);
        }

        if (RogueEndgame.isOn(currentRun) && currentRun.isRunComplete()) {
            handleEndgameVictory(planeboundNode, rewardCtx);
            return;
        }
        if (currentRun.isRunComplete()) {
            handleTrailVictory(echoReward);
            return;
        }

        // Lost carry cards come before the card choice, so a view can show them with it
        showLostCarryCards();

        // Award card rewards (only for non-final nodes, skip if distortion)
        if (planeboundNode != null && !rewardCtx.skipRewards) {
            boolean isElite = planeboundNode.getPlaneboundType() == RoguePlaneboundType.ELITE;
            awardCardRewards(isElite, goldReward, echoReward, rewardCtx);
            if (currentRun.isStandard()) {
                // the card just taken can be the one a challenge was missing
                showDuelLines(RogueDuels.afterStop(currentRun));
            }
        }

        // Track meta progress for match
        recordMatchStats(progress, true);

        // Evaluate run-level achievements after rewards
        RogueCommanderAchievements.getInstance().evaluateRunAchievements(currentRun);

        // Move to next node
        currentRun.nextNode();

        // Save run
        RogueIO.saveRun(currentRun);
    }

    private void applyVictoryLifeChanges(boolean isLastNode) {
        List<String> summary = new ArrayList<>();
        // Effects like Platinum Angel can let the player win at 0 or less life.
        if (currentRun.getCurrentLife() <= 0) {
            summary.add(localizer.getMessage("lblRogueWonAtLowLife", currentRun.getLastMatchRawLife()));
            currentRun.setCurrentLife(1);
        }
        NodePlanebound wonNode = resolvePlanebound(currentRun.getCurrentNode());
        if (currentRun.isStandard() && !isLastNode && wonNode != null) {
            // the battle summary shows the healing in its Vigor line
            currentRun.gainLifeUpToMax(RogueStandard.victoryHeal(currentRun, wonNode.getPlaneboundType()));
        }
        if (!isLastNode) {
            RogueEffectComposite.INSTANCE.onMatchWin(currentRun, (effect, gainedLife) -> {
                String name = effect.getDisplayName();
                if (currentRun.isStandard()) {
                    // Rogue Planeswalker: the run's life is its Vigor
                    summary.add(name.isEmpty() ? RogueStandard.message("lblRogueStdVigorGained", gainedLife)
                        : RogueStandard.message("lblRogueStdVigorGainedBy", RogueStandard.displayName(name), gainedLife));
                } else {
                    summary.add(name.isEmpty() ? localizer.getMessage("lblRogueGainedLife", gainedLife)
                        : localizer.getMessage("lblRogueLifeRestoredByEffect", name, gainedLife));
                }
            });
        }
        if (currentRun.isStandard()) {
            // shown with the rest of the battle summary
            standardEffects.addAll(summary);
        } else if (!summary.isEmpty()) {
            view.showMessage(String.join("\n", summary), localizer.getMessage("lblRogueEffect"), FSkinProp.ICO_QUEST_CHARM);
        }
    }

    /** Rogue Planeswalker: the open challenges this victory did, and what the player reads about them and the duel. */
    private final List<RogueDuels.Rival> challengesDone = new ArrayList<>();
    private final List<RogueSummaryLine> duelLines = new ArrayList<>();
    /** The planeswalker this victory freed, shown on a screen of its own (28/12/2026). */
    private RogueDeck freedDeck;

    private void readDuelAndChallenges(NodePlanebound node) {
        String freed = RogueDuels.duelWon(currentRun, node);
        if (freed != null) {
            freedDeck = RogueDuels.deckOf(freed);
            duelLines.add(new RogueSummaryLine(FSkinProp.ICO_QUEST_STAKES,
                RogueStandard.message("lblRogueStdRunEndFreed", RogueFaces.shortName(freed)),
                RogueStandard.message("lblRogueStdDuelFreedDetail")));
        }
        RoguePlaneboundType type = node == null ? RoguePlaneboundType.NORMAL : node.getPlaneboundType();
        challengesDone.addAll(RogueDuels.battleWon(currentRun, currentRun.getBattleTally(), type));
        currentRun.setBattleTally(null);
        if (type == RoguePlaneboundType.BOSS) {
            currentRun.setPactAccepted(false);
        }
    }

    private void showDuelLines(List<RogueSummaryLine> lines) {
        if (!lines.isEmpty()) {
            view.showMessage(String.join("\n", RogueSummaryLine.texts(lines)), RogueStandard.message("lblRogueStdChallenges"),
                FSkinProp.ICO_QUEST_STAKES);
        }
    }

    /** Rogue Planeswalker: the relics' messages of this victory, for the battle summary. */
    private final List<String> standardEffects = new ArrayList<>();

    /** Rogue Planeswalker: one section with everything a won battle changed. */
    private void showStandardSummary(NodePlanebound node, int vigorBefore, int vigorAfterBattle, int coins, int echoes) {
        RoguePlaneboundType type = node == null ? RoguePlaneboundType.NORMAL : node.getPlaneboundType();
        int[] stats = currentRun.getStandardMatchStats();
        java.util.Map<String, Integer> parts = RogueStandard.victoryCoinParts(stats[0], stats[1], stats[2],
            type == RoguePlaneboundType.BOSS);
        int fromParts = parts.values().stream().mapToInt(Integer::intValue).sum();
        if (coins - fromParts != 0) {
            // relics such as the Treasury of the Obzedat, curses and other effects
            parts.put("lblRogueStdCoinsOther", coins - fromParts);
        }
        String next = null;
        if (!currentRun.isRunComplete()) {
            next = RogueStandard.progressText(currentRun);
        }
        String opponent = node == null ? null : node.getRoguePlanebound().planeboundName();
        List<RogueSummaryLine> lines = RogueStandard.victorySummaryLines(opponent, type, vigorBefore, vigorAfterBattle,
            currentRun.getCurrentLife(), currentRun.getMaxLife(), coins, currentRun.getCurrentGold(), parts,
            standardEffects, echoes, next);
        if (node != null && node.getRival() != null) {
            lines.set(0, new RogueSummaryLine(FSkinProp.ICO_QUEST_BIG_SWORD,
                RogueStandard.message("lblRogueStdSummaryOpponent", RogueStandard.displayName(opponent)),
                RogueStandard.message("lblRogueStdSummaryOpponentType", RogueStandard.message("lblRogueStdTowerKindDuel"))));
        }
        // who was freed and which challenges were done come first after the opponent
        lines.addAll(Math.min(1, lines.size()), duelLines);
        if (freedDeck != null) {
            view.showFreed(freedDeck);
        }
        view.showSummary(RogueStandard.message("lblRogueStdSummaryTitle"), lines);
    }

    private void handleTrailVictory(int echoReward) {
        if (currentRun.isStandard()) {
            view.showSummary(RogueStandard.message("lblRogueStdRunEndTitle"),
                RogueStandard.runEndSummaryLines(currentRun, true, null));
        }
        if (echoReward > 0 && !currentRun.isStandard()) {
            view.showMessage(localizer.getMessage("lblRogueEchoesWon", echoReward), localizer.getMessage("lblRogueEchoReward"), FSkinProp.ICO_QUEST_GOLD);
        }

        RogueMetaProgress progress = RogueMetaProgress.getInstance();
        recordMatchStats(progress, true);
        progress.recordEndlessLevelCompleted(currentRun);
        RogueCommanderAchievements.getInstance().recordEndlessLevelWon(currentRun.getEndlessLevel());
        if (currentRun.isCustomRun() && currentRun.getEndlessLevel() == 0) {
            progress.unlockEndlessMode();
        }
        view.getBtnContinue().setText(localizer.getMessage("lblRogueCompleteRun"));
        if (currentRun.isStandard()) {
            // the player chooses what comes next, now or after closing the game
            RogueIO.saveRun(currentRun);
        }
    }

    /** Rogue Planeswalker's endgame: the boss counts, one of its cards is offered, and the player chooses again what comes next. */
    private void handleEndgameVictory(NodePlanebound node, MatchRewardContext rewardCtx) {
        RogueEndgame.bossBeaten(currentRun, node);
        showLostCarryCards();
        if (node != null && !rewardCtx.skipRewards) {
            awardStandardSteal(true);
            challengesDone.clear();
            challengesDone.addAll(RogueDuels.stopDone(currentRun));
            showDuelLines(RogueDuels.announce(currentRun, challengesDone));
        }
        recordMatchStats(RogueMetaProgress.getInstance(), true);
        RogueCommanderAchievements.getInstance().evaluateRunAchievements(currentRun);
        RogueIO.saveRun(currentRun);
    }

    public static boolean finalizeRunVictory(RogueRun run, String defeatedBy) {
        if (run == null || run.isRunWon()) {
            return false;
        }
        run.setRunWon(true);
        run.getRunTimer().stop();

        // Record run history - find boss name from last NodePlanebound (BOSS type)
        String bossName = "";
        for (RoguePathNode node : (run.getTrail() != null ? run.getTrail() : run.getPath()).getNodes()) {
            if (node instanceof NodePlanebound pb && pb.getPlaneboundType() == RoguePlaneboundType.BOSS) {
                bossName = pb.getRoguePlanebound().planeboundName();
            }
        }

        var progress = RogueMetaProgress.getInstance();
        progress.addRunHistoryEntry(RogueRunHistoryEntry.fromRun(run,
            defeatedBy == null ? "VICTORY" : "DEFEAT", defeatedBy == null ? bossName : defeatedBy));

        RogueStats.fireOnRunCompleted(run, progress, true);

        RogueCommanderAchievements.getInstance().recordRunWon(
            run.getStartingCommanderName());

        boolean sparkAwarded = progress.recordDescensionWin(run);
        RogueCommanderAchievements.getInstance().evaluateRunAchievements(run);
        progress.notifyDescensionL1IfFirstWin(run);

        RogueIO.saveRun(run);
        return sparkAwarded;
    }

    private void awardCardRewards(boolean isElite, int goldReward, int echoReward, MatchRewardContext rewardCtx) {
        // The gold and Echoes come before the card choice, so a view can show them with it
        // (Rogue Planeswalker shows them in its battle summary)
        if (goldReward > 0 && !currentRun.isStandard()) {
            view.showMessage(localizer.getMessage("lblRogueGoldWon", goldReward), localizer.getMessage("lblRogueGoldReward"), FSkinProp.ICO_QUEST_COIN);
        }

        if (echoReward > 0 && !currentRun.isStandard()) {
            view.showMessage(localizer.getMessage("lblRogueEchoesWon", echoReward), localizer.getMessage("lblRogueEchoReward"), FSkinProp.ICO_QUEST_GOLD);
        }

        if (currentRun.isStandard()) {
            awardStandardSteal(isElite);
            return;
        }

        List<PaperCard> chosenCards = new ArrayList<>(CardRewardHelper.runReward(currentRun,
                rewardDialog, false, rewardCtx, null));

        // If Elite opponent, show second reward screen with mythic cards
        if (isElite) {
            List<PaperCard> chosenMythics = CardRewardHelper.runReward(currentRun,
                    rewardDialog, true, rewardCtx, null);
            chosenCards.addAll(chosenMythics);
        }

        if (!chosenCards.isEmpty()) {
            view.showCards(localizer.getMessage("lblRogueCardsAdded"), chosenCards);
        }
    }

    /** Rogue Standard: take 1 of 3 cards from the defeated deck (5 after an elite). */
    private void awardStandardSteal(boolean isElite) {
        NodePlanebound node = resolvePlanebound(currentRun.getCurrentNode());
        Deck defeated = node == null ? null : RogueConfig.loadPlaneboundDeck(node.getRoguePlanebound());
        if (defeated == null) {
            return;
        }
        int count = RogueStandard.stealOptionCount(currentRun,
            isElite ? RoguePlaneboundType.ELITE : RoguePlaneboundType.NORMAL);
        CardRewardContext steal = new CardRewardContext(1);
        steal.title = RogueStandard.message("lblRogueStdStealTitle");
        steal.rewardCards = RogueStandard.stealOptions(currentRun, defeated, count, MyRandom.getRandom());
        RogueStandard.addStealReroll(steal, currentRun, defeated, count, MyRandom.getRandom());
        List<PaperCard> chosen = CardRewardHelper.runReward(currentRun, rewardDialog, false, null, steal);
        if (!chosen.isEmpty()) {
            currentRun.addCardsStolen(chosen.size());
            view.showCards(localizer.getMessage("lblRogueCardsAdded"), chosen);
        }
    }

    private void handleMatchDefeat() {
        if (currentRun == null) {
            return;
        }

        // Record the match loss (node stays incomplete for retry)
        currentRun.recordMatchResult(false);

        // Persist life total and check carry card survival
        handleMatchData();

        // Check revive effects (e.g. Continuum Engine) BEFORE marking run as failed
        DefeatContext defeatCtx = new DefeatContext();
        RogueEffectComposite.INSTANCE.onDefeat(defeatCtx, currentRun);
        if (defeatCtx.revived) {
            currentRun.setCurrentLife(defeatCtx.reviveLife);
            recordMatchStats(RogueMetaProgress.getInstance(), false);
            RogueIO.saveRun(currentRun);
            view.getBtnQuit().setText(localizer.getMessage("lblRogueContinueRun"));
            view.showMessage(localizer.getMessage("lblRogueContinuumRevive", defeatCtx.reviveLife),
                localizer.getMessage("lblRogueContinuumEngine"), FSkinProp.ICO_QUEST_ELIXIR);
            return;
        }

        recordMatchStats(RogueMetaProgress.getInstance(), false);
        handleRunDefeat(getDefeatedByCurrentNode(currentRun));
    }

    private void handleRunDefeat(String defeatedBy) {
        if (currentRun != null && currentRun.isStandard()) {
            view.showSummary(RogueStandard.message("lblRogueStdRunEndTitle"),
                RogueStandard.runEndSummaryLines(currentRun, false, defeatedBy));
        }
        if (finalizeRunDefeat(currentRun, defeatedBy)) {
            view.showMessage(localizer.getMessage("lblRogueSparkWon"), localizer.getMessage("lblRogueSparkReward"), FSkinProp.ICO_QUEST_ELIXIR);
        }
        view.getBtnQuit().setText(localizer.getMessage("lblRogueEndRun"));
    }

    public static boolean finalizeRunDefeat(RogueRun run, String defeatedBy) {
        if (run == null) {
            return false;
        }
        if (run.getEndlessLevel() > 0 || RogueEndgame.isOn(run)) {
            return finalizeRunVictory(run, defeatedBy != null ? defeatedBy : "");
        }
        run.setRunFailed(true);
        run.getRunTimer().stop();

        var progress = RogueMetaProgress.getInstance();
        progress.addRunHistoryEntry(RogueRunHistoryEntry.fromRun(run, "DEFEAT",
                defeatedBy != null ? defeatedBy : ""));

        RogueStats.fireOnRunCompleted(run, progress, false);
        RogueCommanderAchievements.getInstance().evaluateRunAchievements(run);

        RogueIO.saveRun(run);
        return false;
    }

    private static String getDefeatedByCurrentNode(RogueRun run) {
        String defeatedBy = "";
        RoguePathNode curNode = run.getCurrentNode();
        if (curNode instanceof NodePlanebound pb && pb.getRoguePlanebound() != null) {
            defeatedBy = pb.getRoguePlanebound().planeboundName();
        } else if (curNode instanceof NodeEvent ev && ev.getEventPlanebound() != null) {
            defeatedBy = ev.getEventPlanebound().planeboundName();
        }
        return defeatedBy;
    }

    private NodePlanebound resolvePlanebound(RoguePathNode node) {
        if (node instanceof NodePlanebound pb) {
            return pb;
        } else if (node instanceof NodeEvent ev && ev.getEventPlanebound() != null) {
            NodePlanebound pb = new NodePlanebound(ev.getEventPlanebound());
            pb.setRowIndex(node.getRowIndex());
            return pb;
        }
        return null;
    }

    private void recordMatchStats(RogueMetaProgress progress, boolean won) {
        NodePlanebound planeboundNode = resolvePlanebound(currentRun.getCurrentNode());
        if (planeboundNode != null && planeboundNode.getRoguePlanebound() != null) {
            progress.recordPlaneboundResult(planeboundNode.getRoguePlanebound(), won);
        }
        RogueStats.fireOnMatchCompleted(currentRun, progress, won);
    }

    private void showLostCarryCards() {
        if (lostCarryCards.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lostCarryCards.size(); i++) {
            if (i > 0) sb.append(", ");
            RogueRun.CarryCard card = lostCarryCards.get(i);
            sb.append(card.cardName())
              .append(" (")
              .append(getCarryCardTypeLabel(card.type()))
              .append(")");
        }
        view.showMessage(localizer.getMessage("lblRogueYouLost", sb.toString()), localizer.getMessage("lblRogueLostCarryCards"), FSkinProp.ICO_QUEST_MINUS);
    }

    private String getCarryCardTypeLabel(CarryCardType type) {
        return switch (type) {
            case ITEM -> localizer.getMessage("lblRogueItem");
            case FELLOW -> localizer.getMessage("lblRogueFellow");
            case SCROLL -> localizer.getMessage("lblRogueScroll");
        };
    }

    private void handleMatchData() {
        Game game = lastGame.getGame();
        if (game == null || currentRun == null) return;
        final LobbyPlayer humanLobbyPlayer = GamePlayerUtil.getGuiPlayer();
        NodePlanebound planeboundNode = resolvePlanebound(currentRun.getCurrentNode());
        Player humanPlayer = null;
        List<Player> planeboundPlayers = new ArrayList<>();
        for (Player p : game.getRegisteredPlayers()) {
            if (p.getLobbyPlayer() == humanLobbyPlayer) {
                humanPlayer = p;
                if (currentRun.isStandard()) {
                    java.util.Set<String> types = new java.util.HashSet<>();
                    for (forge.game.card.Card c : p.getCardsIn(java.util.List.of(ZoneType.Battlefield, ZoneType.Graveyard))) {
                        if (c.isCreature() && c.getOwner() == p && !c.isToken()) {
                            types.addAll(c.getType().getCreatureTypes());
                        }
                    }
                    currentRun.setStandardMatchStats(p.getSpellsCastThisGame(), types.size(), p.getTurn());
                }
                currentRun.persistMatchLife(p.getLife());
                checkCarryCardSurvival(p);
            } else {
                planeboundPlayers.add(p);
            }
        }
        if (planeboundNode != null && humanPlayer != null) {
            CodexHelper.recordPlaneboundPublicCardsOwnedBy(planeboundNode.getRoguePlanebound(),
                game.getRegisteredPlayers(), planeboundPlayers);
        }
    }

    private void checkCarryCardSurvival(Player human) {
        List<CarryCard> lost = new ArrayList<>();
        for (CarryCard card : currentRun.getCarryCards()) {
            boolean survived = hasCarryCardSurvived(human, card);
            if (!survived) lost.add(card);
        }
        for (CarryCard card : lost) {
            currentRun.removeCarryCard(card.cardName());
        }
        this.lostCarryCards = lost;
    }

    private static boolean hasCarryCardSurvived(Player human, CarryCard card) {
        boolean inCommandZone = human.getZone(ZoneType.Command).getCards().stream()
            .anyMatch(c -> c.getName().equals(card.cardName()));
        return inCommandZone
            || human.getZone(ZoneType.Battlefield).getCards().stream()
                .anyMatch(c -> c.getName().equals(card.cardName()))
            || human.getCardsIn(ZoneType.Stack).stream()
                .anyMatch(c -> c.getName().equals(card.cardName()));
    }
}
