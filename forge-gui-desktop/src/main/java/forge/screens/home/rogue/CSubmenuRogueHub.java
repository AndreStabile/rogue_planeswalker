package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.flow.RogueStart;
import forge.gui.framework.EDocID;
import forge.gui.framework.ICDoc;
import forge.screens.home.CHomeUI;

/**
 * Controller of the standalone version's home screen: fills it from the run in progress and the
 * saved progress, and sends each click to the screen it names.
 */
public enum CSubmenuRogueHub implements ICDoc {
  SINGLETON_INSTANCE;

  private final VSubmenuRogueHub view = VSubmenuRogueHub.SINGLETON_INSTANCE;

  @Override
  public void register() {
  }

  @Override
  public void initialize() {
    view.getPanel().setActions(this::open);
  }

  @Override
  public void update() {
    if (!RogueUIHelper.progressReadable()) {
      return;
    }
    RogueRun run = CSubmenuRogueMap.SINGLETON_INSTANCE.getFlow().load().orElse(null);
    view.getPanel().setState(RogueHub.state(run, RogueMetaProgress.getInstance(), RogueStart.roster(false)));
  }

  private void open(RogueHubPanel.Target target, String cardName) {
    String name = RogueHub.destination(target, view.getPanel().getState().runCard != null);
    if (name == null) {
      return;
    }
    EDocID doc = EDocID.valueOf(name);
    if (doc == EDocID.HOME_ROGUESTART && cardName != null) {
      CSubmenuRogueStart.SINGLETON_INSTANCE.preferCharacter(cardName);
    }
    CHomeUI.SINGLETON_INSTANCE.itemClick(doc);
  }
}
