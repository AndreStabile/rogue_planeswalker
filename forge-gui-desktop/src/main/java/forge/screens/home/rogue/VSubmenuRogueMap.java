package forge.screens.home.rogue;

import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueRun.CarryCard;
import forge.gamemodes.rogue.RogueRun.CommanderDisplay;
import forge.gamemodes.rogue.effect.DescensionLevel;
import forge.gamemodes.rogue.effect.EndlessMode;
import forge.gamemodes.rogue.effect.RogueEffect;
import forge.gamemodes.rogue.effect.RogueEffectComposite;
import forge.gui.CardPicturePanel;
import forge.gui.framework.DragCell;
import forge.gui.framework.DragTab;
import forge.gui.framework.EDocID;
import forge.localinstance.properties.ForgePreferences;
import forge.localinstance.skin.FSkinProp;
import forge.screens.home.EMenuGroup;
import forge.screens.home.IVSubmenu;
import forge.screens.home.VHomeUI;
import forge.toolbox.FButton;
import forge.toolbox.FLabel;
import forge.toolbox.FScrollPane;
import forge.toolbox.FSkin;
import forge.item.PaperCard;
import forge.util.Localizer;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import net.miginfocom.swing.MigLayout;

/**
 * Assembles Swing components of "rogue map" submenu singleton.
 *
 * <br><br><i>(V at beginning of class name denotes a view class.)</i>
 */
public enum VSubmenuRogueMap implements IVSubmenu<CSubmenuRogueMap> {
  SINGLETON_INSTANCE;

  private static final int CARRY_CARDS_PER_ROW = 5;
  private static final String LIFE_TOTAL_KEY = "lblRogueMapLifeTotal";
  private static final String GOLD_TOTAL_KEY = "lblRogueGoldTotal";
  private static final String REMOVAL_CREDITS_KEY = "lblRogueRemovalCredits";

  final Localizer localizer = Localizer.getInstance();
  private DragCell parentCell;
  private final DragTab tab = new DragTab(localizer.getMessage("lblRogueCommander"));

  private final FLabel lblCommanderAvatar = new FLabel.Builder()
      .iconScaleFactor(0.99f).iconInBackground(true).build();

  private final FLabel lblCommanderName = new FLabel.Builder()
      .text("")
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private final FLabel lblLife = new FLabel.Builder()
      .text(localizer.getMessage(LIFE_TOTAL_KEY, 20, 20))
      .icon(FSkin.getImage(FSkinProp.ICO_QUEST_LIFE).resize(15, 15))
      .iconScaleAuto(false)
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  /** Rogue Planeswalker: the Vigor as a bar, in place of lblLife. */
  private final VigorBar vigorBar = new VigorBar();

  private final FLabel lblGold = new FLabel.Builder()
      .text(localizer.getMessage(GOLD_TOTAL_KEY, 0))
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private final FLabel lblEchoes = new FLabel.Builder()
      .text(localizer.getMessage("lblRogueEchoTotal", 0))
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private final FLabel lblRemovalCredits = new FLabel.Builder()
      .text(localizer.getMessage(REMOVAL_CREDITS_KEY, 0))
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  /** Rogue Planeswalker: the chosen opponent's colors and relics, under the header. */
  private final FLabel lblOpponentPreview = new FLabel.Builder()
      .text("")
      .fontSize(13)
      .build();

  /** Shows the chosen opponent's preview; null hides the line. */
  public void setOpponentPreview(String[] preview) {
    lblOpponentPreview.setVisible(preview != null);
    lblOpponentPreview.setText(preview == null ? "" : preview[0]);
    lblOpponentPreview.setToolTipText(preview == null ? null : preview[1]);
  }

  /** Rogue Planeswalker: "Act 1 - Battle 2 of 9". */
  private final FLabel lblProgress = new FLabel.Builder()
      .text("")
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  /** Rogue Planeswalker: how many challenges and duels the run can work for. A click opens the list. */
  private final FLabel lblChallenges = new FLabel.Builder()
      .text("")
      .hoverable()
      .cmdClick(this::showChallenges)
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private void updateChallenges(RogueRun run) {
    List<forge.gamemodes.rogue.RogueDuels.Rival> rivals = run.isStandard() && !run.isCustomRun()
        ? forge.gamemodes.rogue.RogueDuels.active() : List.of();
    lblChallenges.setVisible(!rivals.isEmpty());
    lblChallenges.setText(localizer.getMessage("lblRogueStdChallengesCount", rivals.size()));
    StringBuilder list = new StringBuilder("<html><div style='width:360px'>");
    for (forge.gamemodes.rogue.RogueDuels.Rival rival : rivals) {
      String who = forge.gamemodes.rogue.RogueFaces.shortName(rival.name());
      list.append("<b>").append(rival.state() == forge.gamemodes.rogue.RogueDuels.State.DUEL
              ? localizer.getMessage("lblRogueStdTowerKindDuel") + ": " + who : who).append("</b><br>")
          .append(forge.gamemodes.rogue.RogueDuels.mapLine(rival, run)).append("<br><br>");
    }
    challenges = list.append("</div></html>").toString();
  }

  /** What the list of challenges says, for the map as it is now. */
  private String challenges = "";

  /** The list under its label: every locked planeswalker is in it, so it scrolls. */
  private void showChallenges() {
    javax.swing.JLabel text = NeoLook.label("", NeoLook.font(15), NeoLook.TITLE);
    text.setText(challenges);
    text.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 16, 4, 16));
    FScrollPane scroll = new FScrollPane(text, false, javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
        javax.swing.ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(24);
    java.awt.Dimension size = text.getPreferredSize();
    int room = Math.max(200, javax.swing.SwingUtilities.getWindowAncestor(lblChallenges).getHeight() * 6 / 10);
    scroll.setPreferredSize(new java.awt.Dimension(size.width + 24, Math.min(size.height + 8, room)));
    javax.swing.JPopupMenu popup = new javax.swing.JPopupMenu();
    popup.setBackground(NeoLook.BG_DEEP);
    popup.setBorder(javax.swing.BorderFactory.createLineBorder(NeoLook.ACCENT));
    popup.add(scroll);
    popup.show(lblChallenges, 0, lblChallenges.getHeight() + 4);
  }

  private final FLabel lblDescension = new FLabel.Builder()
      .text("")
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private final FLabel lblEndless = new FLabel.Builder()
      .text("")
      .fontSize(14)
      .fontStyle(Font.BOLD)
      .build();

  private final JPanel pnlEffects;
  private final FScrollPane scrollEffects;
  private final JPanel pnlCarryCards;
  private final FScrollPane scrollCarryCards;
  private final RogueMapPanel mapPanel;
  private final JPanel pnlActions = new JPanel(new MigLayout());
  private final FButton btnEnterNode;
  private final FButton btnEditDeck;
  /** Rogue Planeswalker: the deck to look at, with its counts, groups and arts (26/12/2026). */
  private final FButton btnViewDeck;
  private final FButton btnRerollPlane;
  private final FButton btnBackToHome;
  private final FButton btnAbandonRun;
  private final FButton btnDevWinRun = new FButton(localizer.getMessage("lblRogueDevWinRun"));
  private final FButton btnDevNextNode = new FButton(localizer.getMessage("lblRogueDevNextNode"));
  private CardUtil zoomUtil;

  VSubmenuRogueMap() {
    // Add icons to labels
    lblGold.setIcon(FSkin.getIcon(FSkinProp.ICO_QUEST_COIN));
    lblEchoes.setIcon(FSkin.getIcon(FSkinProp.ICO_QUEST_GOLD));
    lblRemovalCredits.setIcon(FSkin.getIcon(FSkinProp.ICO_CARD_IMAGE));
    lblDescension.setIcon(FSkin.getIcon(FSkinProp.ICO_QUEST_ZEP));
    lblDescension.setVisible(false);
    lblEndless.setIcon(FSkin.getIcon(FSkinProp.ICO_QUEST_CHARM));
    lblEndless.setVisible(false);
    lblProgress.setIcon(FSkin.getImage(FSkinProp.ICO_QUEST_MAP).resize(16, 16).getIcon());
    lblProgress.setVisible(false);
    lblChallenges.setIcon(FSkin.getImage(FSkinProp.ICO_QUEST_STAKES).resize(16, 16).getIcon());
    lblChallenges.setVisible(false);

    // Setup buttons with icons
    btnEditDeck = new FButton(localizer.getMessage("lblRogueEditDeck"));
    btnEditDeck.setIcon(FSkin.getIcon(FSkinProp.ICO_CARD_IMAGE));
    btnViewDeck = new FButton(localizer.getMessage("lblRogueStdDeckTitle"));
    btnViewDeck.setIcon(FSkin.getIcon(FSkinProp.ICO_CARD_IMAGE));
    btnViewDeck.setVisible(false);

    btnEnterNode = new FButton(localizer.getMessage("lblRogueEnterNode"));
    btnEnterNode.setIcon(FSkin.getIcon(FSkinProp.ICO_OPEN));

    btnRerollPlane = new FButton(localizer.getMessage("lblRogueRerollPlane"));
    btnRerollPlane.setIcon(FSkin.getImage(FSkinProp.ICO_FLIPCARD).resize(24, 24).getIcon());
    btnRerollPlane.setVisible(false);

    btnBackToHome = new FButton(localizer.getMessage("btnSaveQuit"));
    btnBackToHome.setIcon(FSkin.getImage(FSkinProp.ICO_OPEN).resize(24, 24).getIcon());

    btnAbandonRun = new FButton(localizer.getMessage("lblRogueAbandonRun"));
    btnAbandonRun.setIcon(FSkin.getImage(FSkinProp.ICO_DELETE).resize(24, 24).getIcon());

    pnlActions.setOpaque(false);
    pnlActions.addComponentListener(new ComponentAdapter() {
      @Override
      public void componentResized(ComponentEvent e) {
        updateActionButtonLayout();
      }
    });

    pnlEffects = RogueUIHelper.createEffectPanel();
    scrollEffects = new FScrollPane(pnlEffects, false,
        ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
        ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    pnlCarryCards = new JPanel(new MigLayout("insets 0 4 0 4, gap 4 2, wrap " + CARRY_CARDS_PER_ROW));
    pnlCarryCards.setOpaque(false);
    scrollCarryCards = new FScrollPane(pnlCarryCards, false,
        ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
        ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scrollCarryCards.setVisible(false);
    JPanel header = new JPanel();
    header.setOpaque(false);
    header.setLayout(new javax.swing.BoxLayout(header, javax.swing.BoxLayout.Y_AXIS));
    header.add(createInfoRow());
    JPanel previewRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
    previewRow.setOpaque(false);
    lblOpponentPreview.setVisible(false);
    previewRow.add(lblOpponentPreview);
    header.add(previewRow);
    mapPanel = new RogueMapPanel(header);
  }

  /**
   * Update the display with current run data.
   */
  public void updateDisplay(RogueRun run) {
    // Echoes come from meta progression (persistent), not from the run
    int totalEchoes = RogueMetaProgress.getInstance().getTotalEchoes();
    lblEchoes.setText(localizer.getMessage("lblRogueEchoTotal", totalEchoes));

    if (run != null) {
      CommanderDisplay commander = run.getCommanderDisplay();
      lblCommanderName.setText(run.isStandard()
          ? forge.gamemodes.rogue.RogueStandard.displayName(commander.name()) : commander.name());
      lblCommanderAvatar.setIcon(FSkin.getAvatars().get(RogueUIHelper.getAvailableAvatarIndex(commander.avatarIndex())));
      if (run.isStandard()) {
        showPlaneswalkerPortrait(commander.name(), true);
      }
      boolean standard = run.isStandard();
      lblLife.setText(localizer.getMessage(standard ? "lblRogueStdVigorTotal" : LIFE_TOTAL_KEY,
          run.getCurrentLife(), run.getMaxLife()));
      lblLife.setToolTipText(standard ? localizer.getMessage("lblRogueTut_MAP_NAVIGATION_4") : null);
      lblLife.setVisible(!standard);
      vigorBar.setVisible(standard);
      vigorBar.set(run.getCurrentLife(), run.getMaxLife(), lblLife.getText());
      vigorBar.setToolTipText(lblLife.getToolTipText());
      lblProgress.setVisible(standard);
      lblProgress.setText(standard ? forge.gamemodes.rogue.RogueStandard.progressText(run) : "");
      lblGold.setText(localizer.getMessage(GOLD_TOTAL_KEY, run.getCurrentGold()));
      lblRemovalCredits.setText(localizer.getMessage(REMOVAL_CREDITS_KEY, run.getRemovalCredits()));
      // Rogue Planeswalker's deck edits are free (26/12/2026): no removal credits, and a deck to look at
      lblRemovalCredits.setVisible(!forge.gamemodes.rogue.RogueCollection.active(run));
      btnViewDeck.setVisible(standard);
      updateChallenges(run);
      updateDescension(run.getDescensionLevel());
      int endlessLevel = run.getEndlessLevel();
      lblEndless.setVisible(endlessLevel > 0);
      lblEndless.setText(endlessLevel > 0 ? localizer.getMessage("lblRogueEndlessLevel", endlessLevel) : "");
      lblEndless.setToolTipText(endlessLevel > 0
          ? RogueUIHelper.html(EndlessMode.getModifiersDescription(endlessLevel), false) : null);

      // Populate active effects (Aetherworks, descension, event traits, chest traits, wounds...)
      List<RogueEffect> allEffects = RogueEffectComposite.getAllEffects(run);
      allEffects.removeIf(effect -> effect instanceof DescensionLevel || effect instanceof EndlessMode);
      RogueUIHelper.populateEffectPanel(pnlEffects, allEffects, run);
      RogueUIHelper.resizeEffectScroller(scrollEffects, pnlEffects);
      scrollEffects.revalidate();
      populateCarryCardPanel(run.getCarryCards());

      mapPanel.updatePath(run);
    } else {
      lblCommanderName.setText("");
      lblCommanderAvatar.setIcon(FSkin.getIcon(FSkinProp.ICO_MINUS));
      lblLife.setText(localizer.getMessage(LIFE_TOTAL_KEY, 20, 20));
      lblGold.setText(localizer.getMessage(GOLD_TOTAL_KEY, 0));
      lblRemovalCredits.setText(localizer.getMessage(REMOVAL_CREDITS_KEY, 0));
      updateDescension(0);
      lblEndless.setVisible(false);
      lblEndless.setToolTipText(null);
      btnRerollPlane.setVisible(false);
      populateCarryCardPanel(List.of());
      mapPanel.clearPath();
    }
  }

  /**
   * Rogue Planeswalker: the header portrait is the planeswalker card's art, cropped square
   * (phase 2 of the new look, 14/12/2026). It refreshes when the card image arrives.
   */
  private void showPlaneswalkerPortrait(String cardName, boolean fetch) {
    forge.item.PaperCard card = forge.gamemodes.rogue.RogueFaces.card(cardName);
    if (card == null) {
      return;
    }
    // fetch at most once, so a missing image cannot loop
    java.awt.image.BufferedImage image = fetch
        ? CardUtil.getCardImageAndFetchIfNeeded(card.getImageKey(false),
            () -> javax.swing.SwingUtilities.invokeLater(() -> showPlaneswalkerPortrait(cardName, false)))
        : forge.ImageCache.getCardOriginalImageInfo(card.getImageKey(false), true).getLeft();
    if (image == null) {
      return;
    }
    java.awt.image.BufferedImage art = NodePlaneboundPanel.cropArt(image);
    int side = Math.min(art.getWidth(), art.getHeight());
    java.awt.image.BufferedImage square = art.getSubimage((art.getWidth() - side) / 2, 0, side, side);
    java.awt.Image scaled = square.getScaledInstance(PORTRAIT_SIZE, PORTRAIT_SIZE, java.awt.Image.SCALE_SMOOTH);
    lblCommanderAvatar.setIcon(new javax.swing.ImageIcon(scaled));
    lblCommanderAvatar.setPreferredSize(new Dimension(PORTRAIT_SIZE, PORTRAIT_SIZE));
    lblCommanderAvatar.revalidate();
    lblCommanderAvatar.repaint();
  }

  private static final int PORTRAIT_SIZE = 56;

  private void updateDescension(int descLevel) {
    lblDescension.setVisible(descLevel > 0);
    if (descLevel <= 0) {
      lblDescension.setToolTipText(null);
      return;
    }
    lblDescension.setText(localizer.getMessage("lblRogueDescensionLevel", descLevel));
    StringBuilder tooltip = new StringBuilder("<html>");
    for (int level = 1; level <= descLevel; level++) {
      DescensionLevel descension = DescensionLevel.forLevel(level);
      if (descension != null) {
        tooltip.append("* ")
            .append(localizer.getMessage("lblRogueDescensionTooltip", level, descension.name, descension.description))
            .append("<br>");
      }
    }
    lblDescension.setToolTipText(tooltip.append("</html>").toString());
  }

  @Override
  public EMenuGroup getGroupEnum() {
    return EMenuGroup.ROGUE;
  }

  @Override
  public String getMenuTitle() {
    return Localizer.getInstance().getMessage("lblRogueContinueRun");
  }

  @Override
  public EDocID getItemEnum() {
    return EDocID.HOME_ROGUEMAP;
  }

  @Override
  public void populate() {
    VHomeUI.PnlDisplay display = VHomeUI.SINGLETON_INSTANCE.getPnlDisplay();
    display.removeAll();
    display.setLayout(new MigLayout("insets 0, gap 0, wrap"));
    display.add(mapPanel, "w 100%!, gap 0, pushy, growy");

    pnlActions.removeAll();
    pnlActions.add(btnEnterNode);
    pnlActions.add(btnEditDeck);
    pnlActions.add(btnViewDeck);
    pnlActions.add(btnRerollPlane);
    pnlActions.add(btnBackToHome);
    pnlActions.add(btnAbandonRun);
    if (ForgePreferences.DEV_MODE) {
      pnlActions.add(btnDevNextNode);
      pnlActions.add(btnDevWinRun);
    }
    display.add(pnlActions, "w 96%!, h pref!, gap 2% 2% 10px 20px, ax center");
    updateActionButtonLayout();

    display.repaintSelf();
    display.revalidate();
  }

  void updateActionButtonLayout() {
    VHomeUI.PnlDisplay display = VHomeUI.SINGLETON_INSTANCE.getPnlDisplay();
    if (pnlActions.getParent() == display) {
      RogueUIHelper.layoutActionButtons(pnlActions, Math.round(display.getWidth() * 0.96f));
    }
  }

  public JButton getBtnEnterNode() {
    return btnEnterNode;
  }

  public JButton getBtnEditDeck() {
    return btnEditDeck;
  }

  public JButton getBtnViewDeck() {
    return btnViewDeck;
  }

  public JButton getBtnRerollPlane() {
    return btnRerollPlane;
  }

  public JButton getBtnBackToHome() {
    return btnBackToHome;
  }

  public JButton getBtnAbandonRun() {
    return btnAbandonRun;
  }

  public JButton getBtnDevWinRun() {
    return btnDevWinRun;
  }

  public JButton getBtnDevNextNode() {
    return btnDevNextNode;
  }

  public PathVisualizerPanel getPathVisualizer() {
    return mapPanel.getPathVisualizer();
  }

  @Override
  public EDocID getDocumentID() {
    return EDocID.HOME_ROGUEMAP;
  }

  @Override
  public DragTab getTabLabel() {
    return tab;
  }

  @Override
  public CSubmenuRogueMap getLayoutControl() {
    return CSubmenuRogueMap.SINGLETON_INSTANCE;
  }

  @Override
  @SuppressWarnings("java:S3066") // Required by IVDoc.
  public void setParentCell(DragCell cell0) {
    this.parentCell = cell0;
  }

  @Override
  public DragCell getParentCell() {
    return parentCell;
  }

  private void populateCarryCardPanel(List<CarryCard> carryCards) {
    pnlCarryCards.removeAll();

    for (CarryCard carryCard : carryCards) {
      PaperCard paperCard = carryCard.toPaperCard();
      if (paperCard == null) {
        continue;
      }
      pnlCarryCards.add(createCarryCardThumbnail(carryCard, paperCard));
    }

    pnlCarryCards.revalidate();
    int thumbnailCount = pnlCarryCards.getComponentCount();
    boolean needsScrollbar = thumbnailCount > CARRY_CARDS_PER_ROW;
    scrollCarryCards.setVerticalScrollBarPolicy(needsScrollbar
        ? ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS : ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
    if (!needsScrollbar) {
      scrollCarryCards.scrollToTop();
    }

    int viewportWidth = pnlCarryCards.getPreferredSize().width;
    int viewportHeight = thumbnailCount == 0 ? 0 : pnlCarryCards.getComponent(0).getPreferredSize().height;
    scrollCarryCards.getViewport().setPreferredSize(new Dimension(viewportWidth, viewportHeight));
    int scrollbarWidth = needsScrollbar ? scrollCarryCards.getVerticalScrollBar().getPreferredSize().width : 0;
    scrollCarryCards.setPreferredSize(new Dimension(viewportWidth + scrollbarWidth, viewportHeight));
    scrollCarryCards.setVisible(thumbnailCount > 0);
    scrollCarryCards.revalidate();
    scrollCarryCards.repaint();
  }

  private JPanel createCarryCardThumbnail(CarryCard carryCard, PaperCard paperCard) {
    int thumbnailWidth = 32;
    int thumbnailHeight = 45;

    CardPicturePanel picturePanel = new CardPicturePanel();
    picturePanel.setOpaque(false);
    picturePanel.setItem(paperCard);
    picturePanel.setPreferredSize(new Dimension(thumbnailWidth, thumbnailHeight));
    picturePanel.setMinimumSize(new Dimension(thumbnailWidth, thumbnailHeight));
    picturePanel.setMaximumSize(new Dimension(thumbnailWidth, thumbnailHeight));
    picturePanel.setToolTipText(buildCarryCardTooltip(carryCard, paperCard));
    picturePanel.addMouseWheelListener(e -> {
      if (e.getWheelRotation() < 0 && getZoomUtil() != null) {
        getZoomUtil().showZoom(paperCard);
      }
    });

    JPanel thumbnailPanel = new JPanel(new MigLayout("insets 0, gap 0"));
    thumbnailPanel.setOpaque(false);
    thumbnailPanel.setPreferredSize(new Dimension(thumbnailWidth, thumbnailHeight));
    thumbnailPanel.setMinimumSize(new Dimension(thumbnailWidth, thumbnailHeight));
    thumbnailPanel.setMaximumSize(new Dimension(thumbnailWidth, thumbnailHeight));
    thumbnailPanel.setToolTipText(buildCarryCardTooltip(carryCard, paperCard));
    thumbnailPanel.add(picturePanel, "w " + thumbnailWidth + "!, h " + thumbnailHeight + "!");
    thumbnailPanel.addMouseWheelListener(e -> {
      if (e.getWheelRotation() < 0 && getZoomUtil() != null) {
        getZoomUtil().showZoom(paperCard);
      }
    });
    return thumbnailPanel;
  }

  private String buildCarryCardTooltip(CarryCard carryCard, PaperCard paperCard) {
    return paperCard.getName() + " (" + carryCard.type().label() + ")";
  }

  private JPanel createInfoRow() {
    JPanel infoRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 3));
    infoRow.setOpaque(false);
    lblCommanderAvatar.setPreferredSize(new Dimension(45, 45));
    infoRow.add(lblCommanderAvatar);
    vigorBar.setVisible(false);
    infoRow.add(vigorBar);
    infoRow.add(lblCommanderName);
    infoRow.add(lblProgress);
    infoRow.add(lblLife);
    infoRow.add(lblGold);
    infoRow.add(lblEchoes);
    infoRow.add(lblRemovalCredits);
    infoRow.add(lblChallenges);
    infoRow.add(lblDescension);
    infoRow.add(scrollEffects);
    infoRow.add(scrollCarryCards);
    infoRow.add(lblEndless);
    return infoRow;
  }

  private CardUtil getZoomUtil() {
    if (zoomUtil == null && pnlCarryCards != null) {
      Window window = SwingUtilities.getWindowAncestor(pnlCarryCards);
      if (window != null) {
        zoomUtil = new CardUtil(window);
        zoomUtil.setupZoomOverlay();
      }
    }
    return zoomUtil;
  }

}
