package forge.gamemodes.rogue;

import forge.localinstance.skin.FSkinProp;

import java.util.ArrayList;
import java.util.List;

/** One line of a Rogue Planeswalker summary with the icon shown beside it (15/12/2026). */
public final class RogueSummaryLine {
    private final FSkinProp icon;
    private final String text;

    public RogueSummaryLine(FSkinProp icon, String text) {
        this.icon = icon;
        this.text = text;
    }

    public FSkinProp getIcon() {
        return icon;
    }

    public String getText() {
        return text;
    }

    /** Only the texts, in order. */
    public static List<String> texts(List<RogueSummaryLine> lines) {
        List<String> texts = new ArrayList<>();
        for (RogueSummaryLine line : lines) {
            texts.add(line.getText());
        }
        return texts;
    }

    @Override
    public String toString() {
        return icon + " " + text;
    }
}
