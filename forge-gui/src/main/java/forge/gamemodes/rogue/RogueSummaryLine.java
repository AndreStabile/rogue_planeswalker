package forge.gamemodes.rogue;

import forge.localinstance.skin.FSkinProp;

import java.util.ArrayList;
import java.util.List;

/**
 * One line of a Rogue Planeswalker summary with the icon shown beside it (15/12/2026), and an
 * optional detail under it in smaller text, such as where the coins came from (24/12/2026).
 */
public final class RogueSummaryLine {
    private final FSkinProp icon;
    private final String text;
    private final String detail;

    public RogueSummaryLine(FSkinProp icon, String text) {
        this(icon, text, null);
    }

    public RogueSummaryLine(FSkinProp icon, String text, String detail) {
        this.icon = icon;
        this.text = text;
        this.detail = detail == null || detail.isEmpty() ? null : detail;
    }

    public FSkinProp getIcon() {
        return icon;
    }

    public String getText() {
        return text;
    }

    /** The smaller text under the line, or null. */
    public String getDetail() {
        return detail;
    }

    /** The line as plain text: the text, then the detail in parentheses. */
    public String getFullText() {
        return detail == null ? text : text + " (" + detail + ")";
    }

    /** Only the texts, in order, each with its detail. */
    public static List<String> texts(List<RogueSummaryLine> lines) {
        List<String> texts = new ArrayList<>();
        for (RogueSummaryLine line : lines) {
            texts.add(line.getFullText());
        }
        return texts;
    }

    @Override
    public String toString() {
        return icon + " " + getFullText();
    }
}
