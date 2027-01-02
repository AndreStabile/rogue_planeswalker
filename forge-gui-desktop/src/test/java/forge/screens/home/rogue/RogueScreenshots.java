package forge.screens.home.rogue;

import forge.Singletons;
import forge.gamemodes.rogue.RogueConfig;
import forge.gamemodes.rogue.RoguePlanebound;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.ChoiceRerollContext;
import forge.gamemodes.rogue.flow.NodeBazaarHelper;
import forge.gamemodes.rogue.flow.RogueFlow;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.gui.framework.EDocID;
import forge.item.PaperCard;
import forge.screens.home.CHomeUI;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Starts the real Forge window and saves screenshots of the Rogue Planeswalker screens, so the
 * interface can be reviewed. Needs a display (Xvfb works), for example:
 * {@code xvfb-run -s "-screen 0 1600x900x24" java -cp ... forge.screens.home.rogue.RogueScreenshots OUT_DIR}
 * Not a test: nothing in the suite calls it. The run it starts is a real Rogue Standard run with Ajani.
 */
public final class RogueScreenshots {

    private static File out;
    private static int dialogShots;

    public static void main(String[] args) throws Exception {
        out = new File(args.length > 0 ? args[0] : "rogue-screenshots");
        out.mkdirs();
        new Thread(() -> forge.view.Main.main(new String[0]), "forge-main").start();
        waitFor("main window", () -> Singletons.getView() != null && Singletons.getView().getFrame() != null
            && Singletons.getView().getFrame().isShowing(), 180);
        sleep(6000);
        later(() -> {
            JFrame f = Singletons.getView().getFrame();
            f.setBounds(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()));
            f.setExtendedState(Frame.MAXIMIZED_BOTH);
        });
        sleep(3000);
        captureDialogs("00-ao-abrir");
        shot("01-tela-inicial");

        if (Arrays.asList(args).contains("--abas")) {
            for (EDocID tab : new EDocID[] {EDocID.HOME_ROGUEAETHER, EDocID.HOME_ROGUESTATS, EDocID.HOME_ROGUEHISTORY}) {
                later(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(tab));
                sleep(4000);
                captureDialogs("02-" + tab);
                shot("02-" + tab);
            }
            System.exit(0);
        }

        // start screen: an NPC may greet first
        later(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUESTART));
        sleep(5000);
        captureDialogs("02-ao-entrar-no-modo");
        shot("03-escolha-de-personagem");

        CommanderCardPanel ajani = null;
        for (CommanderCardPanel p : VSubmenuRogueStart.SINGLETON_INSTANCE.getCommanderPanels()) {
            if (p.getCommander().isStandard() && p.getCommander().getCommanderCardName().startsWith("Ajani")) ajani = p;
        }
        if (ajani == null) throw new IllegalStateException("Ajani not on the start screen");
        boolean ownPath = Arrays.asList(args).contains("--caminho");
        if (ownPath) {
            for (CommanderCardPanel p : VSubmenuRogueStart.SINGLETON_INSTANCE.getCommanderPanels()) {
                if (forge.gamemodes.rogue.RogueOwnPath.isPlaceholder(p.getCommander())) ajani = p;
            }
        }
        if (Arrays.asList(args).contains("--escolhas")) {
            java.awt.Point at = ajani.getLocationOnScreen();
            Robot mouse = new Robot();
            mouse.mouseMove(at.x + ajani.getWidth() / 2, at.y + ajani.getHeight() / 2);
            shot("03b-personagem-zoom");
            mouse.mouseMove(2, 2);
        }
        CommanderCardPanel chosen = ajani;
        edt(() -> invoke(CSubmenuRogueStart.SINGLETON_INSTANCE, "onCommanderSelected",
            new Class<?>[] {CommanderCardPanel.class}, chosen));
        shot("04-ajani-selecionado");

        // begin the run; it may ask or announce things before the map shows
        later(() -> invoke(CSubmenuRogueStart.SINGLETON_INSTANCE, "beginNewRun", new Class<?>[0]));
        if (ownPath) {
            // the theme choice: a first look, then green, the Elf theme, and start
            sleep(4000);
            shot("04b-caminho-temas");
            click("themeTabMECHANIC");
            sleep(800);
            shot("04c-caminho-mecanicas");
            click("themeTabTRIBE");
            click("themeColorG");
            sleep(500);
            click("theme:Elf");
            sleep(800);
            shot("04d-caminho-elfo-verde");
            click("themeStart");
        }
        RogueFlow flow = CSubmenuRogueMap.SINGLETON_INSTANCE.getFlow();
        for (int i = 0; i < 8 && (flow.run() == null || dialogShowing()); i++) {
            sleep(4000);
            captureDialogs("05-inicio-da-run");
        }
        RogueRun run = flow.run();
        if (run == null) throw new IllegalStateException("the run did not start");
        later(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUEMAP));
        sleep(5000);
        captureDialogs("06-ao-abrir-o-mapa");
        shot("07-mapa");
        if (Arrays.asList(args).contains("--desafios")) {
            edt(() -> invoke(VSubmenuRogueMap.SINGLETON_INSTANCE, "showChallenges", new Class<?>[0]));
            sleep(1000);
            shot("07a-desafios");
            System.exit(0);
        }
        if (RogueBrand.isDirect()) {
            // the standalone version's home screen, now with the run in progress
            later(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUEHUB));
            sleep(4000);
            shot("07b-inicio-com-run");
            later(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUEMAP));
            sleep(3000);
        }

        if (Arrays.asList(args).contains("--duelo")) {
            // the lowest duel on the map: meta_progress.dat needs a challenge done
            RoguePathNode duel = run.getPath().getNodes().stream()
                .filter(n -> forge.gamemodes.rogue.RogueDuels.rivalOf(n) != null).findFirst().orElseThrow();
            JComponent map = VSubmenuRogueMap.SINGLETON_INSTANCE.getPathVisualizer();
            for (java.awt.Component c : map.getComponents()) {
                if (c instanceof RogueTowerNodePanel stop && stop.getNode() == duel) {
                    Rectangle at = c.getBounds();
                    at.grow(0, 200);
                    later(() -> map.scrollRectToVisible(at));
                }
            }
            new Robot().mouseMove(2, 2);
            sleep(1500);
            shot("07h-duelo-no-mapa");
            // what the player sees after winning it, and one with a longer name and two colors
            String rival = forge.gamemodes.rogue.RogueDuels.rivalOf(duel);
            for (forge.gamemodes.rogue.RogueDeck freed : forge.gamemodes.rogue.flow.RogueStart.roster(false)) {
                if (freed.getCommanderCardName().equals(rival) || freed.getCommanderCardName().startsWith("Quintorius")) {
                    modal("07i-liberado-" + forge.gamemodes.rogue.RogueFaces.shortName(freed.getCommanderCardName()),
                        () -> RogueFreedDialog.show(freed, map));
                }
            }
            if (Arrays.asList(args).contains("--resultado")) {
                // play the duel itself: the rival concedes, and the screen opens by itself over the result
                run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(duel));
                later(flow::enter);
                sleep(20000);
                captureDialogs("07j-antes-do-duelo");
                shot("07k-duelo");
                forge.game.Game game = run.getHostedMatch().getGame();
                for (forge.game.player.Player p : game.getPlayers()) {
                    if (p.getController().isAI()) {
                        p.concede();
                    }
                }
                game.getAction().checkGameOverCondition();
                forge.gamemodes.match.DrawOfferCoordinator.releaseInputQueues(game);
                sleep(8000);
                captureDialogs("07l-depois-do-duelo");
                shot("07m-resultado-do-duelo");
                System.exit(0);
            }
        }

        if (Arrays.asList(args).contains("--endgame")) {
            // the final boss concedes, then the player goes on: the question, the endgame's map and its first boss
            forge.gamemodes.rogue.RogueMetaProgress.getInstance().markAllTutorialsSeen();
            RoguePathNode last = run.getPath().getNodesInRow(run.getPath().getMaxRow()).get(0);
            run.setCurrentNodeIndex(run.getPath().getNodes().indexOf(last));
            run.getCurrentDeck().getMain().add(run.getCurrentDeck().getMain().toFlatList().stream()
                .filter(c -> c.getRules().getType().isBasicLand()).findFirst().orElseThrow(), 15);
            later(flow::enter);
            sleep(20000);
            captureDialogs("20-antes-do-chefe-final");
            forge.game.Game game = run.getHostedMatch().getGame();
            for (forge.game.player.Player p : game.getPlayers()) {
                if (p.getController().isAI()) {
                    p.concede();
                }
            }
            game.getAction().checkGameOverCondition();
            forge.gamemodes.match.DrawOfferCoordinator.releaseInputQueues(game);
            sleep(8000);
            captureDialogs("21-depois-do-chefe-final");
            sleep(3000);
            shot("22-resultado");
            press(RogueStandard.message("lblRogueStdEndgameWhatNow"));
            sleep(4000);
            shot("23-e-agora");
            press(RogueStandard.message("lblRogueStdEndgameFace"));
            sleep(5000);
            shot("24-mapa-do-endgame");
            // leave the duels behind: a click on the shop
            NodePanel shop = VSubmenuRogueMap.SINGLETON_INSTANCE.getPathVisualizer().getNodePanels()
                .get(run.getPath().getNodes().indexOf(run.getPath().getNodesInRow(1).get(0)));
            for (int id : new int[] {java.awt.event.MouseEvent.MOUSE_PRESSED, java.awt.event.MouseEvent.MOUSE_RELEASED, java.awt.event.MouseEvent.MOUSE_CLICKED}) {
                later(() -> shop.dispatchEvent(new java.awt.event.MouseEvent(shop, id, System.currentTimeMillis(), 0, 40, 40, 1, false,
                    java.awt.event.MouseEvent.BUTTON1)));
            }
            sleep(1500);
            shot("25-loja-escolhida-no-endgame");
            System.exit(0);
        }

        if (Arrays.asList(args).contains("--torre") && run.getPath().isTower()) {
            // climb part of the tower, so the map shows walked climbs and the stops ahead
            RoguePath tower = run.getPath();
            RoguePathNode step = tower.getNodesInRow(0).get(tower.getNodesInRow(0).size() / 2);
            for (int floor = 0; floor < 7; floor++) {
                step.setCompleted(true);
                run.setCurrentNodeIndex(tower.getNodes().indexOf(step));
                List<RoguePathNode> next = tower.getReachableNodes(step);
                if (floor < 6) {
                    step = next.get(next.size() / 2);
                }
            }
            later(() -> VSubmenuRogueMap.SINGLETON_INSTANCE.updateDisplay(run));
            sleep(3000);
            shot("07c-torre-andar-8");
            later(() -> VSubmenuRogueMap.SINGLETON_INSTANCE.getPathVisualizer().scrollRectToVisible(
                new Rectangle(0, 0, 10, 10)));
            sleep(1500);
            shot("07d-torre-topo");
            if (Arrays.asList(args).contains("--deck")) {
                java.awt.Component map = VSubmenuRogueMap.SINGLETON_INSTANCE.getPathVisualizer();
                modal("07e-deck-por-custo", () -> RogueDeckViewer.show(run, map));
                forge.gamemodes.rogue.RogueDeckView.setByType(true);
                modal("07f-deck-por-tipo", () -> RogueDeckViewer.show(run, map));
                forge.gamemodes.rogue.RogueDeckView.setByType(false);
            }
            if (Arrays.asList(args).contains("--editor")) {
                // two cards wait in the collection, as after taking them out
                for (PaperCard spell : run.getCurrentDeck().getMain().toFlatList().stream()
                        .filter(c -> !c.getRules().getType().isBasicLand()).limit(2).toList()) {
                    run.getCurrentDeck().getMain().remove(spell, 1);
                    forge.gamemodes.rogue.RogueCollection.kept(run, spell, 1);
                }
                forge.gamemodes.rogue.RogueMetaProgress.getInstance().markAllTutorialsSeen();
                later(() -> CSubmenuRogueMap.SINGLETON_INSTANCE.editDeck());
                sleep(6000);
                shot("07g-editor-com-colecao");
                click(RogueStandard.message("lblRogueStdBuilderSortRecent"));
                shot("07g2-editor-recentes");
                // the zoom of a card in the collection and of one in the deck's list
                Robot mouse = new Robot();
                mouse.mouseMove(110, 330);
                sleep(300);
                mouse.mouseMove(112, 332);
                shot("07h-editor-zoom-colecao");
                mouse.mouseMove(1200, 298);
                sleep(300);
                mouse.mouseMove(1202, 300);
                shot("07i-editor-zoom-deck");
            }
            if (Arrays.asList(args).contains("--so-mapa")) {
                System.exit(0);
            }
        }

        // the tutorials were captured above; the dialogs below are shown without them
        forge.gamemodes.rogue.RogueMetaProgress.getInstance().markAllTutorialsSeen();
        // the dialogs of a run, opened with real data from this run
        RoguePlanebound defeated = RogueConfig.loadPlanebounds().get(0);
        List<PaperCard> steal = RogueStandard.stealOptions(run, RogueConfig.loadPlaneboundDeck(defeated), 3, new Random(1));
        modal("08-carta-roubada", () -> new CardRewardDialog(RogueStandard.message("lblRogueStdStealTitle"), steal, 1,
            RogueStandard.message("lblRogueStdStealReroll", 15), 15, true, run.getCurrentGold()).show());
        modal("09-loja", () -> {
            BazaarDialog d = new BazaarDialog(NodeBazaarHelper.buildStandardInventory(run, new Random(2)), run, 110,
                RogueStandard.message("lblRogueStdShop"), RogueStandard.message("lblRogueStdShopReroll", 10), 10, 0);
            d.setRerollEnabled(true);
            d.show();
        });
        List<PaperCard> booster = RogueStandard.openBooster("FDN");
        modal("10-booster-aberto", () -> new CardSelectionDialog(RogueStandard.message("lblRogueStdBoosterKeep"),
            "Foundations", booster, run, 0, booster.size(), null).show());
        List<ChestEffect> dark = ChestEffect.getAvailableDarkRelics(run);
        modal("11-bau-de-reliquias-sombrias", () -> new ChestDialog(dark.subList(0, Math.min(3, dark.size())), run,
            new ChoiceRerollContext()).show());

        if (Arrays.asList(args).contains("--escolhas")) {
            System.exit(0);
        }

        // last: enter the first battle, which opens the match screen
        RoguePathNode target = null;
        for (RoguePathNode n : run.getPath().getNodesInRow(run.getCurrentNode().getRowIndex() + 1)) {
            if (n instanceof NodePlanebound) { target = n; break; }
        }
        if (target == null) {
            for (RoguePathNode n : run.getPath().getNodesInRow(run.getCurrentNode().getRowIndex())) {
                if (n instanceof NodePlanebound) { target = n; break; }
            }
        }
        if (target != null) {
            int index = run.getPath().getNodes().indexOf(target);
            edt(() -> flow.select(index));
            shot("12-mapa-com-no-escolhido");
            later(flow::enter);
            sleep(20000);
            captureDialogs("13-antes-da-partida");
            shot("14-partida");
            sleep(8000);
            shot("15-partida-depois");
            if (Arrays.asList(args).contains("--salvar-layout")) {
                // what Forge does when the player moves a divider: save the match layout as it is
                edt(() -> forge.gui.framework.SLayoutIO.saveLayout(null));
                sleep(2000);
            }
            if (Arrays.asList(args).contains("--registro")) {
                // the match menu's log items, and the auto-pass settings
                for (forge.game.player.Player p : run.getHostedMatch().getGame().getPlayers()) {
                    if (p.getController() instanceof forge.player.PlayerControllerHuman human) {
                        forge.screens.match.CMatchUI ui = (forge.screens.match.CMatchUI) human.getGui();
                        // keeps the opening hand, the first entry of the log
                        edt(human::selectButtonOk);
                        sleep(4000);
                        edt(() -> {
                            for (java.awt.Component item : new forge.screens.match.menus.GameMenu(ui).getMenu().getMenuComponents()) {
                                if (item instanceof javax.swing.JMenuItem entry) {
                                    System.out.println("MENU " + entry.getText());
                                    if (forge.util.Localizer.getInstance().getMessage("lblCopyGameLog").equals(entry.getText())) {
                                        entry.doClick();
                                    }
                                }
                            }
                        });
                        System.out.println("LOG " + java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
                            .getData(java.awt.datatransfer.DataFlavor.stringFlavor));
                        modal("15b-passe-automatico", () -> new forge.screens.match.VYieldSettings(ui).showDialog());
                    }
                }
            }
            boolean lose = Arrays.asList(args).contains("--derrota");
            if (lose || Arrays.asList(args).contains("--resultado")) {
                // one side concedes, so the screens after the match show up: the opponent with
                // --resultado (a won battle), the player with --derrota (the end of the run)
                forge.game.Game game = run.getHostedMatch().getGame();
                for (forge.game.player.Player p : game.getPlayers()) {
                    if (p.getController().isAI() != lose) {
                        p.concede();
                    }
                }
                game.getAction().checkGameOverCondition();
                forge.gamemodes.match.DrawOfferCoordinator.releaseInputQueues(game);
                sleep(8000);
                captureDialogs("16-depois-da-vitoria");
                sleep(3000);
                shot("17-resultado-da-partida");
            }
        }
        System.out.println("SHOTS done");
        System.exit(0);
    }

    // ------------------------------------------------------------------ helpers

    /** Presses the button on screen with this text. */
    private static void press(String text) throws Exception {
        List<javax.swing.AbstractButton> found = new ArrayList<>();
        edt(() -> {
            for (Window w : Window.getWindows()) {
                if (w.isShowing()) {
                    collectButtons(w, text, found);
                }
            }
        });
        System.out.println("PRESS " + text + ": " + found.size());
        later(found.get(found.size() - 1)::doClick);
    }

    private static void collectButtons(java.awt.Container c, String text, List<javax.swing.AbstractButton> found) {
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof javax.swing.AbstractButton b && child.isShowing() && text.equals(b.getText())) {
                found.add(b);
            } else if (child instanceof java.awt.Container inner) {
                collectButtons(inner, text, found);
            }
        }
    }

    private static void modal(String name, Runnable open) throws Exception {
        later(() -> {
            try {
                open.run();
            } catch (RuntimeException e) {
                e.printStackTrace();
            }
        });
        sleep(5000);
        shot(name);
        hover(name);
        closeDialogs();
        sleep(1000);
    }

    /** Rests the pointer on the first and on the last choice of the open dialog and captures the zoom of each. */
    private static void hover(String name) throws Exception {
        List<Rectangle> choices = new ArrayList<>();
        edt(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof Dialog && w.isShowing()) {
                    collectChoices(w, choices);
                }
            }
        });
        if (choices.isEmpty()) {
            return;
        }
        Robot mouse = new Robot();
        for (int i : choices.size() == 1 ? new int[] {0} : new int[] {0, choices.size() - 1}) {
            Rectangle r = choices.get(i);
            mouse.mouseMove(r.x + r.width / 2, r.y + r.height / 2);
            sleep(200);
            mouse.mouseMove(r.x + r.width / 2 + 2, r.y + r.height / 2 + 2);
            shot(name + "-zoom-" + (i == 0 ? "primeira" : "ultima"));
        }
        mouse.mouseMove(2, 2);
        sleep(400);
    }

    private static void collectChoices(java.awt.Container c, List<Rectangle> found) {
        for (java.awt.Component child : c.getComponents()) {
            boolean choice = child instanceof SelectableCardPanelBase
                || child.getClass().getSimpleName().equals("RogueChoiceButton");
            if (choice && child.isShowing()) {
                found.add(new Rectangle(child.getLocationOnScreen(), child.getSize()));
            } else if (child instanceof java.awt.Container) {
                collectChoices((java.awt.Container) child, found);
            }
        }
    }

    private static void invoke(Object target, String method, Class<?>[] types, Object... args) {
        try {
            Method m = target.getClass().getDeclaredMethod(method, types);
            m.setAccessible(true);
            m.invoke(target, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void edt(Runnable r) throws Exception {
        SwingUtilities.invokeAndWait(r);
    }

    private static void later(Runnable r) {
        SwingUtilities.invokeLater(r);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void waitFor(String what, Supplier<Boolean> ok, int seconds) {
        for (int i = 0; i < seconds * 2; i++) {
            try {
                if (ok.get()) return;
            } catch (RuntimeException ignored) {
                // not ready yet
            }
            sleep(500);
        }
        throw new IllegalStateException("timed out waiting for " + what);
    }

    private static void shot(String name) throws Exception {
        sleep(1500);
        BufferedImage img = new Robot().createScreenCapture(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()));
        File f = new File(out, name + ".png");
        ImageIO.write(img, "png", f);
        System.out.println("SHOT " + f.getAbsolutePath());
    }

    /** Saves and closes every dialog that is showing, one at a time. */
    private static void captureDialogs(String prefix) throws Exception {
        for (int i = 0; i < 6 && dialogShowing(); i++) {
            shot(prefix + "-" + (++dialogShots));
            closeDialogs();
            sleep(3000);
        }
    }

    private static void closeDialogs() throws Exception {
        edt(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof Dialog && w.isShowing()) {
                    w.dispose();
                }
            }
        });
    }

    /** Clicks the named button in whichever window shows it. */
    private static void click(String name) throws Exception {
        edt(() -> {
            for (java.awt.Window w : java.awt.Window.getWindows()) {
                javax.swing.AbstractButton b = findButton(w, name);
                if (b != null && w.isShowing()) {
                    b.doClick();
                    return;
                }
            }
            System.out.println("SHOTS no button " + name);
        });
    }

    private static javax.swing.AbstractButton findButton(java.awt.Container c, String name) {
        for (java.awt.Component child : c.getComponents()) {
            if (child instanceof javax.swing.AbstractButton b && (name.equals(b.getName()) || name.equals(b.getText()))) {
                return (javax.swing.AbstractButton) child;
            }
            if (child instanceof java.awt.Container) {
                javax.swing.AbstractButton found = findButton((java.awt.Container) child, name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static boolean dialogShowing() {
        for (Window w : Window.getWindows()) {
            if (w instanceof Dialog && w.isShowing()) return true;
        }
        return false;
    }

    private RogueScreenshots() { }
}
