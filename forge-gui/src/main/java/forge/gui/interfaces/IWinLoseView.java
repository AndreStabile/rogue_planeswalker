package forge.gui.interfaces;

import forge.item.PaperCard;
import forge.localinstance.skin.FSkinProp;

import java.util.List;

public interface IWinLoseView<T extends IButton> {
    T getBtnContinue();
    T getBtnRestart();
    T getBtnQuit();
    void hide();

    void showRewards(Runnable runnable);
    void showCards(String title, List<PaperCard> cards);
    void showMessage(String message, String title, FSkinProp icon);

    /**
     * Rogue Planeswalker: the player beat this planeswalker in a duel and can start runs with it now. The summary
     * says so too, so a view without a screen for it shows nothing here.
     */
    default void showFreed(forge.gamemodes.rogue.RogueDeck planeswalker) {
    }

    /**
     * A summary with an icon on each line (Rogue Planeswalker). Views that draw no icons per line
     * show the lines as one message under the first line's icon.
     */
    default void showSummary(String title, List<forge.gamemodes.rogue.RogueSummaryLine> lines) {
        if (lines.isEmpty()) {
            return;
        }
        showMessage(String.join("\n", forge.gamemodes.rogue.RogueSummaryLine.texts(lines)), title, lines.get(0).getIcon());
    }
}
