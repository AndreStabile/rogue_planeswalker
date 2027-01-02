package forge.game.spellability;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import forge.game.ability.AbilityKey;
import forge.game.card.Card;
import forge.game.trigger.WrappedAbility;
import forge.util.Localizer;

/**
 * What the stack and the game log write, in words a player reads: no card numbers such as "(78)" and no engine notes
 * such as "[Number Attackers: [Grizzly Bears (78)]]", but with the amount a trigger uses ("X = 14"). The idea and the
 * search for the amount come from StackAmounts and StackGroups of NeoForge 1.0.88 (GPLv3, AdrianLopez98/NeoForge).
 */
public final class StackText {
    private static final int MAX_CAUSES = 3;
    /** A card's number, as Card.toString writes it after the name. */
    private static final Pattern CARD_ID = Pattern.compile("(?<=[^\\s(]) \\(\\d+\\)");
    private static final Pattern NOTE_LABEL = Pattern.compile("(?:^|, )[^,:\\[\\]]+: ");
    private static final Pattern NUMBERED_NAME = Pattern.compile("\\s*(.+?) \\(\\d+\\)(?:, |$)");

    private static final Pattern COUNT = Pattern.compile("TriggerCount\\$([A-Za-z]+)");
    private static final Pattern NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern X = Pattern.compile("(?<![\\p{L}\\p{N}])X(?![\\p{L}\\p{N}])");

    private StackText() {
    }

    /** The text without the cards' numbers. */
    public static String withoutIds(final String text) {
        return text == null || text.indexOf('(') < 0 ? text : CARD_ID.matcher(text).replaceAll("");
    }

    /** The cards an engine note such as "Zone Changer: Grizzly Bears (204)" names, other than the trigger's own card. */
    public static String causes(final String note, final Card host) {
        final Set<String> names = new LinkedHashSet<>();
        for (final String value : NOTE_LABEL.split(note)) {
            final Matcher name = NUMBERED_NAME.matcher(value.replace("[", "").replace("]", "").replace("{", "").replace("}", ""));
            while (name.find()) {
                names.add(name.group(1));
            }
        }
        if (host != null) {
            names.remove(withoutIds(host.toString()));
        }
        final List<String> shown = new ArrayList<>(names);
        if (shown.size() > MAX_CAUSES) {
            return String.join(", ", shown.subList(0, MAX_CAUSES)) + " +" + (shown.size() - MAX_CAUSES);
        }
        return String.join(", ", shown);
    }

    /** "X = 14" when the text speaks of X, otherwise "Amount: 14"; empty for a trigger that uses no amount. */
    public static String amountLabel(final WrappedAbility trigger, final String text) {
        final Integer amount = amount(trigger);
        if (amount == null) {
            return "";
        }
        return X.matcher(text).find() ? "X = " + amount : Localizer.getInstance().getMessage("lblAmount") + ": " + amount;
    }

    /** The number that made this trigger what it is (life gained, damage dealt), if what it does depends on it. */
    private static Integer amount(final WrappedAbility trigger) {
        final SpellAbility sa = trigger.getWrappedAbility();
        final String key = search(sa, sa.getMapParams(), new HashSet<>());
        final AbilityKey k = key == null ? null : AbilityKey.fromString(key);
        if (k == null) {
            return null;
        }
        Object n = sa.getTriggeringObject(k);
        // "You may pay. When you do...": the amount belongs to the trigger that made this one
        final SpellAbility spawner = trigger.getTrigger().getSpawningAbility();
        if (n == null && spawner != null) {
            n = spawner.getRootAbility().getTriggeringObject(k);
        }
        return n instanceof Integer i ? i : null;
    }

    private static String search(final SpellAbility sa, final Map<String, String> params, final Set<String> seen) {
        for (final Map.Entry<String, String> e : params.entrySet()) {
            // A description is prose: its words name nothing
            final String found = e.getKey().endsWith("Description") ? null : searchText(sa, e.getValue(), seen);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static String searchText(final SpellAbility sa, final String text, final Set<String> seen) {
        if (text == null) {
            return null;
        }
        final Matcher count = COUNT.matcher(text);
        if (count.find()) {
            return count.group(1);
        }
        final Matcher name = NAME.matcher(text);
        while (name.find()) {
            final String svar = name.group();
            if (!seen.add(svar) || !sa.hasSVar(svar)) {
                continue;
            }
            for (final String piece : sa.getSVar(svar).split("\\|")) {
                final String found = piece.trim().matches("(?s)\\w*Description\\$.*") ? null : searchText(sa, piece, seen);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
