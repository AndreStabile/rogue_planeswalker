package forge.screens.home.rogue;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

import forge.game.player.PlayerView;
import forge.game.zone.ZoneType;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gui.framework.DragCell;
import forge.gui.framework.EDocID;
import forge.gui.framework.ICDoc;
import forge.gui.framework.IVDoc;
import forge.localinstance.properties.ForgeConstants;
import forge.localinstance.properties.ForgePreferences.FPref;
import forge.model.FModel;
import forge.screens.match.CMatchUI;
import forge.screens.match.views.VPrompt;
import forge.toolbox.FButton;
import forge.toolbox.FPanel;
import forge.view.FView;
import forge.view.arcane.FloatingZone;

/**
 * The match screen's look in a Rogue Planeswalker run: the run's progress in the tab caption,
 * both sides' relics docked beside the battlefield, and the mode's own background.
 */
public final class RogueMatchLook {
    /** The mode's match background, drawn for this fork (not taken from any other game). */
    public static final String BACKGROUND_FILE = ForgeConstants.RES_DIR + "rogue" + File.separator + "ui"
            + File.separator + "bg_match.jpg";

    private static Image background;
    private static boolean backgroundLoaded;

    private RogueMatchLook() { }

    /** Buttons of the mode (14/12/2026): amber for the main action, slate for the others, red to give up. */
    public static final Color BUTTON_PRIMARY = new Color(0xE3, 0x93, 0x2B);
    public static final Color BUTTON_SECONDARY = new Color(0x34, 0x48, 0x66);
    public static final Color BUTTON_DANGER = new Color(0x8E, 0x2A, 0x2A);

    /** Gives a button the mode's colour in Rogue Planeswalker, or the skin's look back outside it. */
    public static void colorButton(final javax.swing.JButton button, final Color accent, final boolean standard) {
        if (button instanceof FButton) {
            ((FButton) button).setAccent(standard ? accent : null);
        }
    }

    /** Tint over the blurred board after a battle (15/12/2026): dark enough that the board is only a hint. */
    public static final Color POST_MATCH_TINT = new Color(5, 7, 12, 215);
    /** The blurred picture is taken at this fraction of the screen size, then stretched back. */
    static final int SNAPSHOT_SCALE = 4;

    /**
     * After a Rogue Planeswalker battle the result screen sits over a blurred, darkened picture of the
     * board, so the board fades into the background and the result stands out.
     */
    public static void dimBoardBehindResult() {
        if (!isActive()) {
            return;
        }
        final javax.swing.JComponent board = FView.SINGLETON_INSTANCE.getLpnDocument();
        final BufferedImage blurred = blurredSnapshot(board);
        if (blurred != null) {
            forge.toolbox.FOverlay.SINGLETON_INSTANCE.setBackdrop(blurred, POST_MATCH_TINT);
        }
    }

    /** The result screen's buttons: the one that goes on with the run is the main action. */
    public static void colorResultButtons(final FButton next, final FButton restart, final FButton quit) {
        final boolean on = isActive();
        RogueButtons.setResultShown(true);
        colorButton(next, BUTTON_SECONDARY, on);
        colorButton(restart, BUTTON_SECONDARY, on);
        colorButton(quit, BUTTON_PRIMARY, on);
    }

    /** A small, blurred picture of a component (null if it has no size yet). */
    public static BufferedImage blurredSnapshot(final java.awt.Component component) {
        final int width = component.getWidth() / SNAPSHOT_SCALE;
        final int height = component.getHeight() / SNAPSHOT_SCALE;
        if (width < 4 || height < 4) {
            return null;
        }
        BufferedImage small = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        g.scale(1.0 / SNAPSHOT_SCALE, 1.0 / SNAPSHOT_SCALE);
        component.paint(g);
        g.dispose();
        final float[] box = new float[25];
        java.util.Arrays.fill(box, 1f / 25);
        final java.awt.image.ConvolveOp blur = new java.awt.image.ConvolveOp(
            new java.awt.image.Kernel(5, 5, box), java.awt.image.ConvolveOp.EDGE_NO_OP, null);
        for (int i = 0; i < 2; i++) {
            small = blur.filter(small, null);
        }
        return small;
    }

    /** The match prompt: OK (or End Turn) is the main action, Cancel the other. */
    public static void colorPrompt(final VPrompt prompt) {
        final boolean on = isActive();
        RogueButtons.setResultShown(false);
        colorButton(prompt.getBtnOK(), BUTTON_PRIMARY, on);
        colorButton(prompt.getBtnCancel(), BUTTON_SECONDARY, on);
    }

    public static boolean isActive() {
        return RogueStandard.isActive();
    }

    /** The match tab's caption: the run's act, battle and opponent type before the game's title. */
    public static String caption(final String gameTitle) {
        if (!isActive()) {
            return gameTitle;
        }
        final RogueRun run = CSubmenuRogueMap.SINGLETON_INSTANCE.getCurrentRun();
        return RogueStandard.matchCaption(run, gameTitle);
    }

    /** The mode's background image, or null when the file is missing or unreadable. */
    public static synchronized Image background() {
        if (!backgroundLoaded) {
            backgroundLoaded = true;
            try {
                final File file = new File(BACKGROUND_FILE);
                background = file.isFile() ? ImageIO.read(file) : null;
            } catch (final Exception e) {
                background = null;
            }
        }
        return background;
    }

    /**
     * Puts the mode's background behind the match, when the player keeps match backgrounds on.
     * Returns false when another background should be used instead.
     */
    public static boolean applyBackground() {
        if (!isActive() || !FModel.getPreferences().getPrefBoolean(FPref.UI_MATCH_IMAGE_VISIBLE)) {
            return false;
        }
        final Image image = background();
        if (image == null) {
            return false;
        }
        final FPanel insets = FView.SINGLETON_INSTANCE.getPnlInsets();
        insets.setForegroundImage(image);
        insets.setForegroundStretch(true);
        insets.repaint();
        return true;
    }

    /**
     * Docks each player's command zone, where the relics are, as a tab of the cell that the
     * mode's layout keeps for them (the one holding the dependencies report). The local player's
     * relics are shown first.
     */
    public static void dockRelics(final CMatchUI matchUI, final Iterable<PlayerView> players) {
        if (!isActive() || players == null) {
            return;
        }
        try {
            dockRelicTabs(matchUI, players);
        } catch (final RuntimeException e) {
            // the relic tabs are a convenience: a layout problem must never keep the match from starting
            org.tinylog.Logger.error(e, "Could not dock the relic tabs");
        }
    }

    private static void dockRelicTabs(final CMatchUI matchUI, final Iterable<PlayerView> players) {
        final IVDoc<? extends ICDoc> host = EDocID.REPORT_DEPENDENCIES.getDoc();
        final DragCell cell = host == null ? null : host.getParentCell();
        if (cell == null) {
            return;
        }
        PlayerView own = null;
        for (final PlayerView player : players) {
            if (matchUI.isLocalPlayer(player)) {
                if (own == null) {
                    own = player;
                }
            } else {
                FloatingZone.dockAsTab(matchUI, player, ZoneType.Command, cell, false);
            }
        }
        if (own != null) {
            FloatingZone.dockAsTab(matchUI, own, ZoneType.Command, cell, true);
        }
        // the dependencies report stays in the cell, so a saved layout still finds it, but without
        // a tab: two relic tabs fit the narrow column, three do not
        host.getTabLabel().setHidden(true);
        cell.refresh();
    }

    private static BufferedImage hiddenOpponent;

    /**
     * The map's picture for an opponent not revealed yet: the middle of the mode's background with
     * a question mark, in the 250x180 shape of a map node. Null when the background is missing.
     */
    public static synchronized BufferedImage hiddenOpponentArt() {
        if (hiddenOpponent == null) {
            final Image bg = background();
            if (bg == null) {
                return null;
            }
            final int w = 500;
            final int h = 360;
            final BufferedImage art = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            final Graphics2D g = art.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            // the arcane circle sits around the middle of the background
            final int bw = bg.getWidth(null);
            final int bh = bg.getHeight(null);
            final int cw = (int) (bh * 0.95 * w / h);
            final int ch = (int) (bh * 0.95);
            final int cx = (bw - cw) / 2;
            final int cy = Math.max(0, (int) (bh * 0.55) - ch / 2);
            g.drawImage(bg, 0, 0, w, h, cx, cy, cx + cw, Math.min(bh, cy + ch), null);
            g.setFont(RogueFonts.title(190));
            final String mark = "?";
            final FontMetrics fm = g.getFontMetrics();
            final int tx = (w - fm.stringWidth(mark)) / 2;
            final int ty = (h - fm.getHeight()) / 2 + fm.getAscent();
            g.setColor(new Color(120, 140, 255, 70));
            for (int d = 6; d > 0; d -= 2) {
                g.drawString(mark, tx - d, ty);
                g.drawString(mark, tx + d, ty);
            }
            g.setColor(new Color(205, 212, 255, 210));
            g.drawString(mark, tx, ty);
            g.dispose();
            hiddenOpponent = art;
        }
        return hiddenOpponent;
    }

    /** The tab name of a player's relics: "Your relics" or "Opponent's relics". */
    public static String relicsTabName(final boolean own) {
        return RogueStandard.message(own ? "lblRogueStdYourRelics" : "lblRogueStdFoeRelics");
    }
}
