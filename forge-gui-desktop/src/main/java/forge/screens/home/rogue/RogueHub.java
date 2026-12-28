package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.flow.RogueStart;

/** What the standalone version's home screen shows, and where each of its parts leads. */
public final class RogueHub {
  private RogueHub() {
  }

  /** What the home screen shows for this run (may be null), progress and roster. */
  public static RogueHubPanel.State state(RogueRun run, RogueMetaProgress progress, Iterable<RogueDeck> roster) {
    RogueHubPanel.State s = new RogueHubPanel.State();
    if (run != null && run.isStandard()) {
      s.runLine = RogueStandard.runSummary(run);
      s.runCard = run.getStartingCommanderName();
    }
    s.walkers = 1; // "make my own path", which is not on the roster
    for (RogueDeck deck : roster) {
      s.walkers++;
      if (deck.isUnlocked()) {
        String summary = oneParagraph(RogueStandard.characterSummary(deck));
        s.roster.add(new String[] {deck.getCommanderCardName(),
            RogueStandard.displayName(deck.getCommanderCardName()), summary});
      }
    }
    s.tabsUnlocked = RogueStart.tabsUnlocked(progress);
    s.runsPlayed = progress.getTotalRunsStarted();
    s.runsWon = progress.getTotalRunsWon();
    s.matchesWon = progress.getTotalMatchesWon();
    s.walkersWon = progress.getDistinctCharactersWon();
    s.echoes = progress.getTotalEchoes();
    s.sparks = progress.getTotalSparks();
    return s;
  }

  /** Where each part of the screen leads: the name of the screen's EDocID, or null. */
  public static String destination(RogueHubPanel.Target target, boolean running) {
    switch (target) {
      case NEW_RUN:
        return "HOME_ROGUESTART";
      case CODEX:
        return "HOME_ROGUESTATS";
      case AETHER:
        return "HOME_ROGUEAETHER";
      case HISTORY:
        return "HOME_ROGUEHISTORY";
      case SETTINGS:
        return "HOME_PREFERENCES";
      case HERO:
      case PLAY:
        return running ? "HOME_ROGUEMAP" : "HOME_ROGUESTART";
      default:
        return null;
    }
  }

  /** The summary's lines as one paragraph, each ending in a full stop. */
  static String oneParagraph(String text) {
    StringBuilder out = new StringBuilder();
    for (String line : text.split("\n")) {
      String t = line.trim();
      if (t.isEmpty()) {
        continue;
      }
      if (out.length() > 0) {
        out.append(' ');
      }
      out.append(t);
      char last = t.charAt(t.length() - 1);
      if (last != '.' && last != '!' && last != '?' && last != ':') {
        out.append('.');
      }
    }
    return out.toString();
  }
}
