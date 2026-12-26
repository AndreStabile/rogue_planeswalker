package forge.screens.home.rogue;

import java.awt.image.BufferedImage;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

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

  /** Art Cards fetched in the background each opening besides the one drawn (about 150 KB each). */
  private static final int EXTRA_PER_OPENING = 4;

  private final VSubmenuRogueHub view = VSubmenuRogueHub.SINGLETON_INSTANCE;

  @Override
  public void register() {
  }

  @Override
  public void initialize() {
    // the relics' Art Card art, so the relics have it from the first match
    RelicPictures.prefetch();
    view.getPanel().setActions(this::open);
    showArtCard();
  }

  /**
   * Puts this opening's Art Card on the banner. One drawn now and not yet downloaded is fetched in
   * the background: it shows when it arrives if no other was ready, and is kept for a later opening.
   */
  private void showArtCard() {
    RogueArtCards.Choice choice = RogueArtCards.current();
    show(choice.show);
    Thread fetcher = new Thread(() -> {
      if (choice.fetch != null && RogueArtCards.fetch(choice.fetch)) {
        SwingUtilities.invokeLater(() -> {
          if (!view.getPanel().hasArtCard()) {
            show(choice.fetch);
          }
        });
      }
      // a few more for the next openings, so the banner varies from the start
      for (RogueArtCards.Entry extra : RogueArtCards.moreToFetch(EXTRA_PER_OPENING)) {
        RogueArtCards.fetch(extra);
      }
    }, "rogue-art-card");
    fetcher.setDaemon(true);
    fetcher.start();
  }

  private void show(RogueArtCards.Entry entry) {
    if (entry == null) {
      return;
    }
    try {
      BufferedImage image = ImageIO.read(RogueArtCards.fileOf(entry));
      if (image != null) {
        view.getPanel().setArtCard(RogueArtCards.upright(image, entry.turn), entry.name, entry.artist);
      }
    } catch (IOException e) {
      // a damaged file: the banner keeps its plain look
    }
  }

  @Override
  public void update() {
    if (!RogueUIHelper.progressReadable()) {
      return;
    }
    RogueRun run = CSubmenuRogueMap.SINGLETON_INSTANCE.getFlow().load().orElse(null);
    RogueHubPanel.State state = RogueHub.state(run, RogueMetaProgress.getInstance(), RogueStart.roster(false));
    state.browser = BrowserVersion.isAvailable();
    view.getPanel().setState(state);
  }

  private void open(RogueHubPanel.Target target, String cardName) {
    if (target == RogueHubPanel.Target.BROWSER) {
      BrowserVersion.open();
      return;
    }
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
