package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueStandard;
import forge.gui.framework.DragCell;
import forge.gui.framework.DragTab;
import forge.gui.framework.EDocID;
import forge.screens.home.EMenuGroup;
import forge.screens.home.IVSubmenu;
import forge.screens.home.VHomeUI;
import net.miginfocom.swing.MigLayout;

/**
 * The standalone Rogue Planeswalker's home screen (only in that version): the banner, the
 * shortcuts, the progress medallions and the Play button, painted by {@link RogueHubPanel}.
 */
public enum VSubmenuRogueHub implements IVSubmenu<CSubmenuRogueHub> {
  SINGLETON_INSTANCE;

  private DragCell parentCell;
  private final DragTab tab = new DragTab(RogueStandard.message("lblRogueHubHome"));
  private final RogueHubPanel panel = new RogueHubPanel();

  @Override
  public EMenuGroup getGroupEnum() { return EMenuGroup.ROGUE; }

  @Override
  public String getMenuTitle() { return RogueStandard.message("lblRogueHubHome"); }

  @Override
  public EDocID getItemEnum() { return EDocID.HOME_ROGUEHUB; }

  @Override
  public EDocID getDocumentID() { return EDocID.HOME_ROGUEHUB; }

  @Override
  public DragTab getTabLabel() { return tab; }

  @Override
  public CSubmenuRogueHub getLayoutControl() { return CSubmenuRogueHub.SINGLETON_INSTANCE; }

  @Override
  public void populate() {
    VHomeUI.PnlDisplay display = VHomeUI.SINGLETON_INSTANCE.getPnlDisplay();
    display.removeAll();
    display.setLayout(new MigLayout("insets 0, gap 0, fill"));
    display.add(panel, "grow, push");
    display.repaintSelf();
    display.revalidate();
  }

  public RogueHubPanel getPanel() { return panel; }

  @Override
  @SuppressWarnings("java:S3066") // Required by IVDoc.
  public void setParentCell(DragCell cell0) { this.parentCell = cell0; }

  @Override
  public DragCell getParentCell() { return parentCell; }
}
