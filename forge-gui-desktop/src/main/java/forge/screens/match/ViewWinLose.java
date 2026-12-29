package forge.screens.match;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.util.List;

import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import forge.gui.GuiBase;
import org.apache.commons.lang3.StringUtils;

import forge.game.GameLogEntry;
import forge.game.GameLogEntryType;
import forge.game.GameType;
import forge.game.GameView;
import forge.gamemodes.tutorial.HowToPlay;
import forge.gui.SOverlayUtils;
import forge.gui.UiCommand;
import forge.gui.interfaces.IWinLoseView;
import forge.item.PaperCard;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.localinstance.skin.FSkinProp;
import forge.model.FModel;
import forge.screens.home.rogue.RogueBrand;
import forge.screens.home.rogue.RogueFonts;
import forge.toolbox.FButton;
import forge.toolbox.FLabel;
import forge.toolbox.FOverlay;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSkin;
import forge.toolbox.FSkin.Colors;
import forge.toolbox.FSkin.SkinColor;
import forge.toolbox.FSkin.SkinIcon;
import forge.toolbox.FSkin.SkinnedLabel;
import forge.toolbox.FSkin.SkinnedPanel;
import forge.toolbox.FTextArea;
import forge.util.Localizer;
import net.miginfocom.swing.MigLayout;

public class ViewWinLose implements IWinLoseView<FButton> {
    private final ControlWinLose control;

    private final FScrollPane scrLog;
    private final FButton btnContinue, btnRestart, btnQuit;
    private final SkinnedLabel lblQuitHint = new SkinnedLabel();
    private final SkinnedPanel pnlCustom;

    private final SkinnedLabel lblTitle = new SkinnedLabel("WinLoseFrame > lblTitle needs updating.");
    private final SkinnedLabel lblStats = new SkinnedLabel("WinLoseFrame > lblStats needs updating.");
    private final JPanel pnlOutcomes = new JPanel(new MigLayout("wrap, ax center, ay center"));

    /**
     * String constraint parameters for title blocks and cardviewer blocks.
     */
    private static final SkinColor FORE_COLOR = FSkin.getColor(Colors.CLR_TEXT);
    private static final String CONSTRAINTS_TITLE = "w 95%!, gap 0 0 20px 10px";
    /** Width of Rogue Planeswalker's single result column. */
    private static final int COLUMN_WIDTH = 720;
    /** Size of the icon beside each summary line. */
    private static final int SUMMARY_ICON_SIZE = 22;
    private static final String CONSTRAINTS_TEXT = "w 95%!, h 220px!, gap 0 0 0 20px";
    private static final String CONSTRAINTS_CARDS = "w 95%!, h 330px!, gap 0 0 0 20px";
    private static final String CONSTRAINTS_CARDS_LARGE = "w 95%!, h 600px!, gap 0 0 0 20px";

    private final GameView game;

    @SuppressWarnings("serial")
    public ViewWinLose(final GameView game0, final CMatchUI matchUI) {
        this.game = game0;

        final JPanel overlay = FOverlay.SINGLETON_INSTANCE.getPanel();

        final JPanel pnlLeft = new JPanel();
        final JPanel pnlRight = new JPanel();
        final FScrollPane scrCustom = new FScrollPane(false);
        pnlCustom = new SkinnedPanel();

        btnContinue = new FButton();
        btnRestart = new FButton();
        btnQuit = new FButton();

        // Control of the win/lose is handled differently for various game
        // modes.
        ControlWinLose control = null;
        // a recording only shows what happened: no rewards, no saving results, no next game
        final boolean replay = matchUI.isReplay();
        switch (replay ? GameType.Constructed : game0.getGameType()) {
            case Quest:
                control = new QuestWinLose(this, game0, matchUI);
                break;
            case QuestDraft:
                control = new QuestDraftWinLose(this, game0, matchUI);
                break;
            case Draft, CommanderDraft, Sealed:
                if (!FModel.getLimitedMatch().isGauntletRound(game0)) {
                    break;
                }
                control = new LimitedWinLose(this, game0, matchUI);
                break;
            case CommanderGauntlet:
            case Gauntlet:
                control = new GauntletWinLose(this, game0, matchUI);
                break;
            case RogueCommander:
                control = new RogueWinLose(this, game0, matchUI);
                break;
            default: // will catch it after switch
                break;
        }
        if (null == control) {
            control = new ControlWinLose(this, game0, matchUI);
        }
        this.control = control;

        pnlLeft.setOpaque(false);
        pnlRight.setOpaque(false);
        pnlCustom.setOpaque(false);
        scrCustom.getViewport().add(pnlCustom);

        lblTitle.setForeground(Color.white);
        lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
        lblTitle.setFont(FSkin.getRelativeBoldFont(30));
        if (RogueBrand.isDirect()) {
            lblTitle.setFont(RogueFonts.title(38));
        }

        lblStats.setForeground(Color.white);
        lblStats.setHorizontalAlignment(SwingConstants.CENTER);
        lblStats.setFont(FSkin.getRelativeFont(26));

        final Localizer localizer = Localizer.getInstance();
        // A puzzle is one fixed game: there is no "next game" and no new match to start, only trying it again.
        final boolean puzzle = !replay && game0.getGameType() == GameType.Puzzle;
        final boolean tutorial = !replay && HowToPlay.isTutorialGame(game0);
        btnContinue.setText(localizer.getMessage("btnNextGame"));
        btnContinue.setFont(FSkin.getRelativeFont(22));
        btnRestart.setText(tutorial ? HowToPlay.restartLabel()
            : puzzle ? localizer.getMessage("lblRestartPuzzle") : localizer.getMessage("btnStartNewMatch"));
        btnRestart.setFont(FSkin.getRelativeFont(22));
        btnQuit.setText(replay ? "Close replay" : tutorial ? HowToPlay.quitLabel()
            : puzzle ? localizer.getMessage("lblQuitPuzzle") : localizer.getMessage("btnQuitMatch"));
        btnQuit.setFont(FSkin.getRelativeFont(22));
        btnContinue.setEnabled(!game0.isMatchOver());
        lblQuitHint.setFont(FSkin.getRelativeFont(14));
        lblQuitHint.setForeground(FORE_COLOR);
        lblQuitHint.setHorizontalAlignment(SwingConstants.CENTER);
        lblQuitHint.setIconTextGap(8);
        lblQuitHint.setVisible(false);

        // Assemble game log scroller.
        final FTextArea txtLog = new FTextArea();
        txtLog.setText(StringUtils.join(game.getGameLog().getLogEntries(null), "\r\n"));
        txtLog.setFont(FSkin.getRelativeFont(14));
        txtLog.setFocusable(true); // allow highlighting and copying of log

        final FLabel btnCopyLog = new FLabel.ButtonBuilder().text(localizer.getMessage("btnCopyToClipboard")).build();
        btnCopyLog.setCommand((UiCommand) () -> {
            try {
                GuiBase.getInterface().copyToClipboard(txtLog.getText());
            } catch (final IllegalStateException ex) {
                // ignore; may be unavailable on some platforms
            }
        });

        // Add all components accordingly.
        overlay.setLayout(new MigLayout("insets 0, w 100%!, h 100%!"));
        pnlLeft.setLayout(new MigLayout("insets 0, wrap, ax center, ay center"));
        pnlRight.setLayout(new MigLayout("insets 0, wrap"));
        pnlCustom.setLayout(new MigLayout("insets 0, wrap, ax center, ay center"));

        final boolean customIsPopulated = control.populateCustomPanel();
        // Rogue Planeswalker (15/12/2026): one centred column, title, then the summary, then the button
        final boolean column = forge.screens.home.rogue.RogueMatchLook.isActive();
        if (column) {
            overlay.add(pnlLeft, "w 100%!, h 100%!");
        } else if (customIsPopulated) {
            overlay.add(pnlLeft, "w 40%!, h 100%!");
            overlay.add(pnlRight, "w 60%!, h 100%!");
            pnlRight.add(scrCustom, "w 100%!, h 100%!");
        } else {
            overlay.add(pnlLeft, "w 100%!, h 100%!");
        }

        pnlOutcomes.setOpaque(false);
        pnlLeft.add(lblTitle, "h 60px!, center");
        if (column) {
            if (customIsPopulated) {
                pnlLeft.add(pnlCustom, "w " + COLUMN_WIDTH + "px!, h pref!, center, gap 0 0 10px 0");
            }
        } else {
            pnlLeft.add(pnlOutcomes, "center");
        }
        if (control.shouldShowPlayerScores()) {
            pnlLeft.add(lblStats, "h 60px!, center");
        }

        // A container must be made to ensure proper centering.
        // hidemode 3: in the result column, hidden buttons take no room between the summary and the button
        final JPanel pnlButtons = new JPanel(new MigLayout("insets 0, wrap, ax center" + (column ? ", hidemode 3" : "")));
        pnlButtons.setOpaque(false);

        final String constraints = "w 300px!, h 50px!, gap 0 0 20px 0";
        if (!replay) {
            if (!puzzle) {
                pnlButtons.add(btnContinue, constraints);
            }
            pnlButtons.add(btnRestart, constraints);
        }
        pnlButtons.add(btnQuit, constraints);
        if (lblQuitHint.isVisible()) {
            pnlButtons.add(lblQuitHint, "w 300px!, h 46px!, center");
        }
        pnlLeft.add(pnlButtons, "w 100%!");

        final JPanel pnlLog = new JPanel(new MigLayout("insets 0, wrap, ax center"));
        scrLog = new FScrollPane(txtLog, false);
        pnlLog.setOpaque(false);

        pnlLog.add(
                new FLabel.Builder().text(localizer.getMessage("lblGameLog")).fontAlign(SwingConstants.CENTER).fontSize(18)
                        .fontStyle(Font.BOLD).build(), "w 300px!, h 28px!, gaptop 20px");

        pnlLog.add(scrLog, "w 300px!, h 100px!, gap 0 0 10 10");
        pnlLog.add(btnCopyLog, "center, w pref+16, h pref+8");
        if (control.shouldShowGameLog()) {
            pnlLeft.add(pnlLog, "w 100%!");
        }

        // Rogue Planeswalker: the board goes dark and blurred behind the result, and the buttons take the mode's colours
        forge.screens.home.rogue.RogueMatchLook.dimBoardBehindResult();
        forge.screens.home.rogue.RogueMatchLook.colorResultButtons(btnContinue, btnRestart, btnQuit);

        final String titleOverride = control.getOutcomeTitleOverride();
        lblTitle.setText(titleOverride == null ? (replay ? "Replay: " : "") + composeTitle(game0) : titleOverride);
    }

    public final void show() {
        SwingUtilities.invokeLater(() -> {
            scrLog.getViewport().setViewPosition(new Point(0, 0));
            // populateCustomPanel may have changed which buttons are
            // enabled; focus on the 'best' one
            if (btnContinue.isEnabled()) {
                btnContinue.requestFocusInWindow();
            } else {
                btnQuit.requestFocusInWindow();
            }
            if (freed != null) {
                final forge.gamemodes.rogue.RogueDeck planeswalker = freed;
                freed = null;
                forge.screens.home.rogue.RogueFreedDialog.show(planeswalker, btnQuit);
            }
        });

        showGameOutcomeSummary();
        showPlayerScores();
    }

    public final ControlWinLose getControl() {
        return control;
    }

    private static String composeTitle(final GameView game) {
        final String winner = game.getWinningPlayerName();
        final int winningTeam = game.getWinningTeam();
        final Localizer localizer = Localizer.getInstance();
        if (winner == null || winner.isEmpty()) {
            return localizer.getMessage("lblItsADraw");
        } else if (winningTeam != -1) {
            return localizer.getMessage("lblTeamWon").replace("%s", String.valueOf(winningTeam));
        } else {
            return localizer.getMessage("lblWinnerWon").replace("%s", winner);
        }
    }

    /**
     * @return {@link forge.toolbox.FButton}
     */
    @Override
    public FButton getBtnContinue() {
        return this.btnContinue;
    }

    /**
     * @return {@link forge.toolbox.FButton}
     */
    @Override
    public FButton getBtnRestart() {
        return this.btnRestart;
    }

    /**
     * @return {@link forge.toolbox.FButton}
     */
    @Override
    public FButton getBtnQuit() {
        return this.btnQuit;
    }

    /**
     * @return {@link javax.swing.JPanel}
     */
    public SkinnedPanel getPnlCustom() {
        return this.pnlCustom;
    }

    private void showGameOutcomeSummary() {
        for (final GameLogEntry o : game.getGameLog().getLogEntriesExact(GameLogEntryType.GAME_OUTCOME)) {
            pnlOutcomes.add(new FLabel.Builder().text(o.message()).fontSize(14).build(), "h 20!");
        }
    }

    private void showPlayerScores() {
        if (!control.shouldShowPlayerScores()) {
            return;
        }
        for (final GameLogEntry o : game.getGameLog().getLogEntriesExact(GameLogEntryType.MATCH_RESULTS)) {
            lblStats.setText(removePlayerTypeFromLogMessage(o.message()));
        }
    }

    private static String removePlayerTypeFromLogMessage(final String message) {
        return message.replaceAll("\\[[^\\]]*\\]", "");
    }

    @Override
    public void hide() {
        SOverlayUtils.hideOverlay();
    }

    @Override
    public void showRewards(final Runnable runnable) {
        runnable.run(); //just run on GUI thread
    }

    void showQuitButtonHint(String message, FSkinProp icon) {
        lblQuitHint.setText(message);
        lblQuitHint.setIcon(FSkin.getIcon(icon).scale(0.35));
        lblQuitHint.setVisible(true);
    }

    @Override
    public void showCards(final String title, final List<PaperCard> cards) {
        final QuestWinLoseCardViewer cv = new QuestWinLoseCardViewer(cards);
        getPnlCustom().add(new TitleLabel(title), CONSTRAINTS_TITLE);
        if (FModel.getPreferences().getPrefBoolean(FPref.UI_LARGE_CARD_VIEWERS)) {
            getPnlCustom().add(cv, CONSTRAINTS_CARDS_LARGE);
        } else {
            getPnlCustom().add(cv, CONSTRAINTS_CARDS);
        }
    }

    @Override
    public void showMessage(String message, final String title, final FSkinProp icon) {
        final SkinIcon icoTemp = FSkin.getIcon(icon).scale(0.5);

        if (message.contains("\n")) { //ensure new line characters are encoded
            message = "<html>" + message.replace("\n", "<br>") + "</html>";
        }
        final SkinnedLabel lblMessage = new SkinnedLabel(message);
        lblMessage.setFont(FSkin.getRelativeFont(14));
        lblMessage.setForeground(FORE_COLOR);
        lblMessage.setHorizontalAlignment(SwingConstants.CENTER);
        lblMessage.setIconTextGap(50);
        lblMessage.setIcon(icoTemp);

        getPnlCustom().add(new TitleLabel(title), CONSTRAINTS_TITLE);
        if (forge.screens.home.rogue.RogueMatchLook.isActive()) {
            // the result column: bigger text, the icon close to it, only as tall as the text
            lblMessage.setFont(FSkin.getRelativeFont(17));
            lblMessage.setIconTextGap(18);
            getPnlCustom().add(lblMessage, "w 95%!, center, gap 0 0 6px 20px");
            return;
        }
        getPnlCustom().add(lblMessage, CONSTRAINTS_TEXT);
    }

    /** The planeswalker a won duel freed, shown over the result once it is on the screen. */
    private forge.gamemodes.rogue.RogueDeck freed;

    @Override
    public void showFreed(final forge.gamemodes.rogue.RogueDeck planeswalker) {
        freed = planeswalker;
    }

    /** Rogue Planeswalker's summaries: each line with its own icon, in the centred column (15/12/2026), and its detail under it (24/12/2026). */
    @Override
    public void showSummary(final String title, final List<forge.gamemodes.rogue.RogueSummaryLine> lines) {
        if (lines.isEmpty()) {
            return;
        }
        final JPanel rows = new JPanel(new MigLayout("insets 0, wrap 2, gap 14px 8px", "[" + SUMMARY_ICON_SIZE + "px!][grow, fill]"));
        rows.setOpaque(false);
        for (final forge.gamemodes.rogue.RogueSummaryLine line : lines) {
            final SkinnedLabel icon = new SkinnedLabel();
            if (line.getIcon() != null) {
                icon.setIcon(FSkin.getImage(line.getIcon()).resize(SUMMARY_ICON_SIZE, SUMMARY_ICON_SIZE).getIcon());
            }
            // html lets a long line wrap inside the column instead of being cut. The detail goes under it, smaller and dimmer
            final String detail = line.getDetail() == null ? ""
                    : "<br><span style='font-size:85%; color:#b9ab8c'>" + escapeHtml(line.getDetail()) + "</span>";
            final SkinnedLabel text = new SkinnedLabel("<html>" + escapeHtml(line.getText()) + detail + "</html>");
            text.setFont(FSkin.getRelativeFont(17));
            text.setForeground(FORE_COLOR);
            rows.add(icon, "w " + SUMMARY_ICON_SIZE + "px!, h " + SUMMARY_ICON_SIZE + "px!, ay center");
            rows.add(text, "ay center, wmin 0");
        }
        getPnlCustom().add(new TitleLabel(title), CONSTRAINTS_TITLE);
        getPnlCustom().add(rows, "w 95%!, center, gap 0 0 10px 20px");
    }

    private static String escapeHtml(final String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * JLabel header between reward sections.
     */
    @SuppressWarnings("serial")
    private class TitleLabel extends SkinnedLabel {
        TitleLabel(final String msg) {
            super(msg);
            setFont(FSkin.getRelativeFont(16));
            setPreferredSize(new Dimension(200, 40));
            setHorizontalAlignment(SwingConstants.CENTER);
            setForeground(FORE_COLOR);
            setBorder(new FSkin.MatteSkinBorder(1, 0, 1, 0, FORE_COLOR));
        }
    }
}
