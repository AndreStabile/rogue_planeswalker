package forge.screens.home.rogue;

import forge.Singletons;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.flow.NodeBazaarHelper;
import forge.gamemodes.rogue.flow.RogueFlow;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.gui.framework.EDocID;
import forge.screens.home.CHomeUI;
import forge.toolbox.FPanel;
import forge.view.FView;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Times the Rogue Planeswalker screens in the real Forge window: how long each step takes, how
 * long the screen stays frozen (the Swing thread busy) during it, and how long one full repaint of
 * the window takes. Needs a display (Xvfb works), like {@link RogueScreenshots}. Not a test.
 */
public final class RoguePerfProbe {
    private static final long T0 = System.nanoTime();
    private static final AtomicLong WORST_STALL = new AtomicLong();
    private static final AtomicLong STALLS = new AtomicLong();

    public static void main(String[] args) throws Exception {
        try {
            if (java.util.Arrays.asList(args).contains("--abertura")) {
                opening();
            } else if (java.util.Arrays.asList(args).contains("--espectador")) {
                spectate();
            } else {
                probe();
            }
        } catch (Throwable e) {
            e.printStackTrace();
        }
        System.exit(0);
    }

    private static void probe() throws Exception {
        startStallMonitor();
        new Thread(() -> forge.view.Main.main(new String[0]), "forge-main").start();
        waitFor("main window", () -> Singletons.getView() != null && Singletons.getView().getFrame() != null
            && Singletons.getView().getFrame().isShowing(), 300);
        report("abrir o Forge (janela visível)", T0);
        later(() -> {
            JFrame f = Singletons.getView().getFrame();
            f.setBounds(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()));
            f.setExtendedState(Frame.MAXIMIZED_BOTH);
        });
        sleep(8000);
        closeDialogs();
        forge.gamemodes.rogue.RogueMetaProgress.getInstance().markAllTutorialsSeen();
        idle();

        long t = phase();
        edt(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUESTART));
        idle();
        report("abrir a escolha de personagem", t);
        closeDialogs();

        CommanderCardPanel ajani = null;
        for (CommanderCardPanel p : VSubmenuRogueStart.SINGLETON_INSTANCE.getCommanderPanels()) {
            if (p.getCommander().isStandard() && p.getCommander().getCommanderCardName().startsWith("Ajani")) ajani = p;
        }
        final CommanderCardPanel chosen = ajani;
        t = phase();
        edt(() -> invoke(CSubmenuRogueStart.SINGLETON_INSTANCE, "onCommanderSelected",
            new Class<?>[] {CommanderCardPanel.class}, chosen));
        idle();
        report("escolher Ajani", t);

        t = phase();
        later(() -> invoke(CSubmenuRogueStart.SINGLETON_INSTANCE, "beginNewRun", new Class<?>[0]));
        final RogueFlow flow = CSubmenuRogueMap.SINGLETON_INSTANCE.getFlow();
        waitFor("run", () -> {
            closeDialogsQuietly();
            return flow.run() != null;
        }, 120);
        idle();
        report("começar a run", t);
        closeDialogs();
        final RogueRun run = flow.run();

        t = phase();
        edt(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(EDocID.HOME_ROGUEMAP));
        idle();
        report("abrir o mapa", t);
        closeDialogs();
        paintBench("mapa");

        t = phase();
        for (int i = 0; i < 5; i++) {
            NodeBazaarHelper.buildStandardInventory(run, new Random(i));
        }
        report("montar a loja (média de 5)", t, 5);
        t = phase();
        for (int i = 0; i < 5; i++) {
            RogueStandard.openBooster("FDN");
        }
        report("abrir um booster (média de 5)", t, 5);

        RoguePathNode target = null;
        for (RoguePathNode n : run.getPath().getNodesInRow(run.getCurrentNode().getRowIndex() + 1)) {
            if (n instanceof NodePlanebound) { target = n; break; }
        }
        final int index = run.getPath().getNodes().indexOf(target);
        edt(() -> flow.select(index));
        idle();
        t = phase();
        later(flow::enter);
        waitFor("match", () -> {
            closeDialogsQuietly();
            return run.getHostedMatch() != null && run.getHostedMatch().getGame() != null
                && !run.getHostedMatch().getGame().getPlayers().get(0)
                    .getCardsIn(forge.game.zone.ZoneType.Hand).isEmpty();
        }, 180);
        idle();
        report("entrar na batalha (até a mão inicial)", t);
        sleep(6000);
        closeDialogs();
        idle();
        paintBench("partida");
        final FPanel insets = FView.SINGLETON_INSTANCE.getPnlInsets();
        edt(() -> insets.setForegroundImage((Image) null));
        paintBench("partida sem fundo");
        // the card workshop fills its catalog on first use: it must still show every card
        t = phase();
        edt(() -> Singletons.getControl().setCurrentScreen(forge.gui.framework.FScreen.WORKSHOP_SCREEN));
        idle();
        report("abrir o Card Workshop (1ª vez)", t);
        final int[] count = new int[1];
        edt(() -> count[0] = forge.screens.workshop.views.VWorkshopCatalog.SINGLETON_INSTANCE.getCardManager().getItemCount());
        System.out.println("PERF cartas no catálogo do Workshop: " + count[0]);

        // the Constructed and Puzzle lobbies build their players on first show: they must still work
        edt(() -> Singletons.getControl().setCurrentScreen(forge.gui.framework.FScreen.HOME_SCREEN));
        idle();
        lobby("Constructed", EDocID.HOME_CONSTRUCTED,
            forge.screens.home.sanctioned.VSubmenuConstructed.SINGLETON_INSTANCE.getLobby());
        lobby("Puzzle (resolver)", EDocID.HOME_PUZZLE_SOLVE,
            vLobbyOf(forge.screens.home.puzzle.VSubmenuPuzzleSolve.SINGLETON_INSTANCE));
        lobby("Puzzle (criar)", EDocID.HOME_PUZZLE_CREATE,
            vLobbyOf(forge.screens.home.puzzle.VSubmenuPuzzleCreate.SINGLETON_INSTANCE));
        System.out.println("PERF done");
    }

    /** Only opens Forge: until the window shows, and until the home screen answers clicks. */
    private static void opening() throws Exception {
        new Thread(() -> forge.view.Main.main(new String[0]), "forge-main").start();
        waitFor("main window", () -> Singletons.getView() != null && Singletons.getView().getFrame() != null
            && Singletons.getView().getFrame().isShowing(), 300);
        System.out.printf("PERF janela visível em %.1f s%n", (System.nanoTime() - T0) / 1e9);
        waitFor("home screen", () -> Singletons.getControl().getCurrentScreen() == forge.gui.framework.FScreen.HOME_SCREEN, 300);
        idle();
        System.out.printf("PERF tela inicial pronta em %.1f s%n", (System.nanoTime() - T0) / 1e9);
    }

    /**
     * Opens Forge and watches a whole game between two AI players with the planeswalker decks, the
     * way a battle looks on screen: how long it takes and how often the screen freezes meanwhile.
     */
    private static void spectate() throws Exception {
        startStallMonitor();
        new Thread(() -> forge.view.Main.main(new String[0]), "forge-main").start();
        waitFor("main window", () -> Singletons.getView() != null && Singletons.getView().getFrame() != null
            && Singletons.getView().getFrame().isShowing(), 300);
        later(() -> {
            JFrame f = Singletons.getView().getFrame();
            f.setBounds(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()));
            f.setExtendedState(Frame.MAXIMIZED_BOTH);
        });
        sleep(8000);
        closeDialogs();
        idle();
        java.util.List<forge.gamemodes.rogue.RogueDeck> decks = new java.util.ArrayList<>();
        for (forge.gamemodes.rogue.RogueDeck d : forge.gamemodes.rogue.RogueConfig.loadRogueDecks()) {
            if (d.isStandard()) decks.add(d);
        }
        decks.sort(java.util.Comparator.comparing(forge.gamemodes.rogue.RogueDeck::getName));
        final java.util.List<forge.game.player.RegisteredPlayer> players = new java.util.ArrayList<>();
        for (int i = 0; i < 2; i++) {
            forge.deck.Deck deck = new forge.deck.Deck(decks.get(i).getStartDeck(), decks.get(i).getName());
            deck.getMain().addAll(deck.getOrCreate(forge.deck.DeckSection.Commander));
            deck.getOrCreate(forge.deck.DeckSection.Commander).clear();
            players.add(new forge.game.player.RegisteredPlayer(deck)
                .setPlayer(forge.player.GamePlayerUtil.createAiPlayer("IA " + (i + 1))));
            System.out.println("PERF deck " + (i + 1) + ": " + decks.get(i).getName() + ", " + deck.getMain().countAll() + " cartas");
        }
        final forge.gamemodes.match.HostedMatch[] match = new forge.gamemodes.match.HostedMatch[1];
        long t = phase();
        edt(() -> {
            match[0] = forge.gui.GuiBase.getInterface().hostMatch();
            match[0].startMatch(forge.game.GameType.Constructed, null, players, new java.util.HashMap<>());
        });
        waitFor("game", () -> match[0].getGame() != null, 120);
        final forge.game.Game game = match[0].getGame();
        report("começar a partida assistida", t);
        long[] worst = new long[3];
        int slow = 0;
        t = System.nanoTime();
        final long start = t;
        int lastTurn = 0;
        while (!game.isGameOver() && (System.nanoTime() - start) < 240_000_000_000L) {
            WORST_STALL.set(0);
            STALLS.set(0);
            sleep(5000);
            int turn = game.getPhaseHandler().getTurn();
            System.out.printf("PERF   turno %2d: pior travada %4d ms, %2d travadas >100 ms nos últimos 5 s%n",
                turn, WORST_STALL.get(), STALLS.get());
            slow += STALLS.get();
            worst[0] = Math.max(worst[0], WORST_STALL.get());
            lastTurn = turn;
            if (turn >= 2 && worst[1] == 0) {
                worst[1] = 1;
                paintBench("partida assistida");
            }
        }
        System.out.printf("PERF partida assistida: %d turnos em %.0f s, %s, %d travadas >100 ms, pior %d ms%n",
            lastTurn, (System.nanoTime() - start) / 1e9, game.isGameOver() ? "terminou" : "não terminou",
            slow, worst[0]);
    }

    private static forge.screens.home.VLobby vLobbyOf(Object view) {
        try {
            java.lang.reflect.Field f = view.getClass().getDeclaredField("vLobby");
            f.setAccessible(true);
            return (forge.screens.home.VLobby) f.get(view);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void lobby(String name, EDocID id, forge.screens.home.VLobby lobby) throws Exception {
        long t = phase();
        edt(() -> CHomeUI.SINGLETON_INSTANCE.itemClick(id));
        idle();
        report("abrir " + name + " (1ª vez)", t);
        final String[] info = new String[1];
        edt(() -> {
            StringBuilder b = new StringBuilder();
            for (forge.screens.home.PlayerPanel p : lobby.getPlayerPanels()) {
                b.append(b.length() == 0 ? "" : ", ").append(p.isShowing() ? "visível" : "oculto");
            }
            info[0] = lobby.getPlayerPanels().size() + " jogadores (" + b + ")";
        });
        System.out.println("PERF   " + name + ": " + info[0]);
    }

    /** Repaints the whole window off screen and prints the average time of one repaint. */
    private static void paintBench(String what) throws Exception {
        final long[] ns = new long[1];
        edt(() -> {
            JRootPane root = Singletons.getView().getFrame().getRootPane();
            BufferedImage img = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < 5; i++) {
                Graphics2D g = img.createGraphics();
                root.paint(g);
                g.dispose();
            }
            long s = System.nanoTime();
            for (int i = 0; i < 20; i++) {
                Graphics2D g = img.createGraphics();
                root.paint(g);
                g.dispose();
            }
            ns[0] = (System.nanoTime() - s) / 20;
        });
        System.out.printf("PERF %-40s %8.1f ms por quadro%n", "redesenhar " + what, ns[0] / 1e6);
    }

    /** Measures, every 20 ms, how late the Swing thread runs a task: a late task is a frozen screen. */
    private static void startStallMonitor() {
        Thread m = new Thread(() -> {
            while (true) {
                final long posted = System.nanoTime();
                try {
                    SwingUtilities.invokeAndWait(() -> {
                        long late = (System.nanoTime() - posted) / 1_000_000;
                        if (late > 100) {
                            STALLS.incrementAndGet();
                        }
                        WORST_STALL.accumulateAndGet(late, Math::max);
                    });
                } catch (Exception e) {
                    return;
                }
                sleep(20);
            }
        }, "stall-monitor");
        m.setDaemon(true);
        m.start();
    }

    private static long phase() {
        WORST_STALL.set(0);
        STALLS.set(0);
        return System.nanoTime();
    }

    private static void report(String what, long since) {
        report(what, since, 1);
    }

    private static void report(String what, long since, int n) {
        System.out.printf("PERF %-40s %8.0f ms   tela travada: pior %5d ms, %3d travadas >100 ms%n",
            what, (System.nanoTime() - since) / 1e6 / n, WORST_STALL.get(), STALLS.get());
    }

    /** Waits until the Swing thread has nothing left to do for a moment. */
    private static void idle() throws Exception {
        for (int quiet = 0; quiet < 3; ) {
            long s = System.nanoTime();
            edt(() -> { });
            quiet = (System.nanoTime() - s) < 5_000_000 ? quiet + 1 : 0;
            sleep(100);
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
        for (int i = 0; i < seconds * 10; i++) {
            try {
                if (ok.get()) return;
            } catch (RuntimeException ignored) {
                // not ready yet
            }
            sleep(100);
        }
        throw new IllegalStateException("timed out waiting for " + what);
    }

    private static void closeDialogs() throws Exception {
        edt(RoguePerfProbe::closeDialogsQuietly);
    }

    private static void closeDialogsQuietly() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(RoguePerfProbe::closeDialogsQuietly);
            return;
        }
        for (Window w : Window.getWindows()) {
            if (w instanceof Dialog && w.isShowing()) {
                w.dispose();
            }
        }
    }

    private RoguePerfProbe() { }
}
