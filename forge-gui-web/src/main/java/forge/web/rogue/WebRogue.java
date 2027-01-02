package forge.web.rogue;

import forge.game.GameView;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.rogue.AetherUpgrade;
import forge.gamemodes.rogue.CodexHelper;
import forge.card.CardRules;
import forge.deck.CardPool;
import forge.gamemodes.rogue.RogueDeck;
import forge.gamemodes.rogue.RogueDuels;
import forge.gamemodes.rogue.RogueFaces;
import forge.gamemodes.rogue.RogueOwnPath;
import forge.gamemodes.rogue.RogueCollection;
import forge.gamemodes.rogue.RogueDeckEdits;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RoguePlanebound;
import forge.gamemodes.rogue.RoguePlaneboundType;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueRunHistoryEntry;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.RogueSummaryLine;
import forge.gamemodes.rogue.RogueWinLoseController;
import forge.gamemodes.rogue.TextHelper;
import forge.gamemodes.rogue.effect.AetherEffect;
import forge.gamemodes.rogue.effect.RogueEffect;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.flow.RogueFlow;
import forge.gamemodes.rogue.flow.RogueStart;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gamemodes.rogue.path.RoguePath;
import forge.gamemodes.rogue.path.RoguePathNode;
import forge.gamemodes.net.server.FServerManager;
import forge.gamemodes.net.server.ServerGameLobby;
import forge.gui.interfaces.IButton;
import forge.gui.interfaces.IWinLoseView;
import forge.util.IHasForgeLog;
import forge.item.PaperCard;
import forge.localinstance.skin.FSkinProp;
import forge.model.FModel;
import forge.util.Localizer;
import forge.web.WebGuiBase;
import forge.web.WebSession;
import forge.web.WebSession.Playing;
import forge.web.WebSession.Rogue;
import forge.web.WebSession.Stage;
import forge.web.match.NetplaySeat;
import forge.web.match.WebGuiGame;
import forge.web.protocol.BrowserChannel;
import forge.web.protocol.Commands;
import forge.web.protocol.FromBrowser.Plain;
import forge.web.protocol.FromBrowser.RogueAetherwork;
import forge.web.protocol.FromBrowser.RogueAnswer;
import forge.web.protocol.FromBrowser.RogueSelect;
import forge.web.protocol.ToBrowser.RogueAetherLevel;
import forge.web.protocol.ToBrowser.RogueAetherworkView;
import forge.web.protocol.ToBrowser.RogueAsk;
import forge.web.protocol.ToBrowser.RogueBanner;
import forge.web.protocol.ToBrowser.RogueCharacter;
import forge.web.protocol.ToBrowser.RogueTheme;
import forge.web.protocol.ToBrowser.RogueThemes;
import forge.web.protocol.ToBrowser.RogueCodexEntry;
import forge.web.protocol.ToBrowser.RogueDeckCard;
import forge.web.protocol.ToBrowser.RogueDeckView;
import forge.web.protocol.ToBrowser.RogueFighter;
import forge.web.protocol.ToBrowser.RogueHistoryEntry;
import forge.web.protocol.ToBrowser.RogueHub;
import forge.web.protocol.ToBrowser.RogueChallengeView;
import forge.web.protocol.ToBrowser.RogueLocked;
import forge.web.protocol.ToBrowser.RogueLine;
import forge.web.protocol.ToBrowser.RogueMeta;
import forge.web.protocol.ToBrowser.RogueNodeView;
import forge.web.protocol.ToBrowser.RogueOption;
import forge.web.protocol.ToBrowser.RogueRunView;
import forge.web.protocol.ToBrowser.RogueState;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Rogue Planeswalker in the browser: the mode's page, its run and its battles. The run's rules are the shared ones in
 * {@link RogueFlow}; this class only carries them to the browser. The flow runs on a thread of its own, because each of its
 * questions waits there for the player, as the game's questions wait on a seat's thread.
 */
public final class WebRogue implements IHasForgeLog {
    private final WebSession session;
    private final WebGuiBase ui;
    private final NetplaySeat local;
    private final WebRogueDecisions decisions = new WebRogueDecisions(this);
    private final RogueFlow flow = new RogueFlow(decisions);
    private final ExecutorService thread = Executors.newSingleThreadExecutor(r -> {
        final Thread t = new Thread(r, "WebRogue");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean busy;
    private volatile boolean loaded;

    public WebRogue(final WebSession session, final WebGuiBase ui, final NetplaySeat local) {
        this.session = session;
        this.ui = ui;
        this.local = local;
    }

    /** The home banner's Art Card, drawn once each time the server starts the mode for a player, as desktop draws one per opening. */
    private final RogueBanner banner = ArtCards.banner(new java.util.Random());

    public static final Commands<WebRogue> COMMANDS = new Commands<WebRogue>()
            .on(Plain.rogueOpen, (r, ch, c) -> r.open())
            .on(Plain.rogueLeave, (r, ch, c) -> r.leave())
            .on(Plain.rogueEnter, (r, ch, c) -> r.queue(r::enter))
            .on(Plain.rogueAbandon, (r, ch, c) -> r.queue(r::abandon))
            .on(forge.web.protocol.FromBrowser.RogueStart.class, (r, ch, s) -> r.queue(() -> r.begin(s.character())))
            .on(forge.web.protocol.FromBrowser.RogueThemesAsk.class, (r, ch, a) -> r.themes(a.colors()))
            .on(forge.web.protocol.FromBrowser.RogueStartPath.class, (r, ch, p) -> r.queue(() -> r.beginOwnPath(p.theme(), p.colors())))
            .on(RogueSelect.class, (r, ch, s) -> r.queue(() -> r.select(s.node())))
            // An answer is not queued: the run's thread is the one waiting for it
            .on(Plain.rogueAetherLevel, (r, ch, c) -> r.queue(r::buyAetherLevel))
            .on(RogueAetherwork.class, (r, ch, w) -> r.queue(() -> r.aetherwork(w.id(), w.toggle())))
            .on(RogueAnswer.class, (r, ch, a) -> r.decisions.answer(a))
            .on(forge.web.protocol.FromBrowser.RogueDeckEdit.class, (r, ch, e) -> r.queue(() -> r.editDeck(e.card(), e.amount())))
            .on(Plain.rogueDeckUndo, (r, ch, c) -> r.queue(r::undoDeckEdit))
            .on(Plain.rogueDeckComplete, (r, ch, c) -> r.queue(r::completeDeck))
            .on(forge.web.protocol.FromBrowser.RogueDeckPrintings.class, (r, ch, p) -> r.queue(() -> r.printings(p.card())))
            .on(forge.web.protocol.FromBrowser.RogueDeckArt.class, (r, ch, a) -> r.queue(() -> r.changeArt(a.card(), a.to())));

    RogueRun run() {
        return flow.run();
    }

    void tell(final Record message) {
        session.tell(message);
    }

    void setBusy(final boolean now) {
        busy = now;
        sendState();
    }

    /** Runs a step of the run on its thread. A question withdrawn when the page closed ends the step quietly. */
    private void queue(final Runnable step) {
        if (!session.hosting()) {
            return;
        }
        thread.execute(() -> {
            try {
                step.run();
            } catch (final WebRogueDecisions.Withdrawn w) {
                // The player left the mode with a question open
            } catch (final RuntimeException e) {
                netLog.error(e, "Rogue Planeswalker step failed");
                session.tell(WebSession.error(String.valueOf(e.getMessage())));
            } finally {
                sendState();
            }
        });
    }

    /** Opens the mode's page, with the saved run if there is one. */
    private void open() {
        if (!session.hosting()) {
            return;
        }
        final Stage from = session.stage();
        if (!(from instanceof WebSession.Menu) || !session.move(from, new Rogue())) {
            return;
        }
        // the relics' Art Card art, so the relics have it from the first match
        forge.gamemodes.rogue.RogueRelicArt.fetchAll();
        queue(() -> {
            if (!loaded) {
                loaded = true;
                flow.load();
            }
        });
    }

    private void leave() {
        final Stage from = session.stage();
        if (from instanceof Rogue) {
            decisions.withdraw();
            flow.save();
            session.move(from, new WebSession.Menu());
        }
    }

    /** Reads what the first screen needs in the background, while the browser still opens. */
    public static void readAhead() {
        final Thread reading = new Thread(() -> {
            characters();
            FModel.getAllCards();
        }, "RogueData");
        reading.setDaemon(true);
        reading.start();
    }

    /** Every character of the choice: those free to play, "make my own path" (André, 26/12/2026), then those still locked. */
    private static List<RogueDeck> roster() {
        return RogueStart.withOwnPath(new ArrayList<>(RogueStart.roster(false)));
    }

    /** The characters a run can start with. The page names one by its place in this list. */
    private static List<RogueDeck> characters() {
        return roster().stream().filter(RogueDeck::isUnlocked).collect(Collectors.toList());
    }

    private void begin(final int character) {
        final List<RogueDeck> roster = characters();
        if (character < 0 || character >= roster.size() || RogueOwnPath.isPlaceholder(roster.get(character))) {
            return;
        }
        flow.begin(new RogueStart(roster.get(character), false, Set.of(), 0));
    }

    /** One or two of W, U, B, R, G, in that order; anything else is dropped. */
    static String cleanColors(final String colors) {
        final StringBuilder sb = new StringBuilder();
        for (final char ch : "WUBRG".toCharArray()) {
            if (colors != null && colors.indexOf(ch) >= 0 && sb.length() < 2) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private void themes(final String asked) {
        final String colors = cleanColors(asked);
        final List<RogueTheme> list = new ArrayList<>();
        for (final RogueOwnPath.Kind kind : RogueOwnPath.Kind.values()) {
            for (final RogueOwnPath.Theme theme : RogueOwnPath.options(kind, colors)) {
                list.add(new RogueTheme(theme.id(), kind.name().toLowerCase(java.util.Locale.ROOT), RogueOwnPath.label(theme),
                        RogueOwnPath.cardsIn(theme, colors), RogueOwnPath.deckColors(theme, colors)));
            }
        }
        tell(new RogueThemes(colors, list));
    }

    private void beginOwnPath(final String themeId, final String asked) {
        final RogueOwnPath.Theme theme = themeId == null ? null : RogueOwnPath.themes().get(themeId);
        if (theme == null) {
            return;
        }
        final RogueDeck deck = RogueOwnPath.character(theme, cleanColors(asked), System.nanoTime());
        if (deck != null) {
            flow.begin(new RogueStart(deck, false, Set.of(), 0));
        }
    }

    private void select(final int node) {
        if (flow.run() != null && flow.select(node)) {
            flow.save();
        }
    }

    private void enter() {
        if (flow.run() != null && flow.run().getHostedMatch() == null) {
            flow.enter();
        }
    }

    private void abandon() {
        flow.abandon();
    }

    // ---- the deck editor, between battles, with the desktop editor's rules: basic lands are free, other cards cost removal credits ----

    private RogueDeckEdits deckEdits;
    private RogueRun deckEditsRun;

    /** The undo history of this run's deck; a new run starts with none. */
    private RogueDeckEdits deckEdits(final RogueRun run) {
        if (deckEdits == null || deckEditsRun != run) {
            deckEdits = new RogueDeckEdits(run);
            deckEditsRun = run;
        }
        return deckEdits;
    }

    private static boolean deckEditable(final RogueRun run) {
        return run != null && run.getHostedMatch() == null && run.getCurrentDeck() != null;
    }

    /** The key a card goes by in the editor: its name, edition and art, which tell two prints apart. */
    private static String deckKey(final PaperCard card) {
        return card.getName() + "|" + card.getEdition() + "|" + card.getArtIndex() + (card.isFoil() ? "|foil" : "");
    }

    private static PaperCard findCard(final Iterable<Map.Entry<PaperCard, Integer>> cards, final String key) {
        for (final Map.Entry<PaperCard, Integer> entry : cards) {
            if (deckKey(entry.getKey()).equals(key)) {
                return entry.getKey();
            }
        }
        return null;
    }

    void editDeck(final String key, final int amount) {
        final RogueRun run = flow.run();
        if (!deckEditable(run) || key == null || amount == 0) {
            return;
        }
        final CardPool main = run.getCurrentDeck().getMain();
        if (amount > 0) {
            // Basic lands, and the cards of the run's collection, as in the desktop editor
            PaperCard basic = null;
            for (final PaperCard land : run.basicLands()) {
                if (deckKey(land).equals(key)) {
                    basic = land;
                }
            }
            if (basic == null) {
                basic = findCard(main, key);
            }
            if (basic == null && RogueCollection.active(run)) {
                basic = findCard(RogueCollection.cards(run), key);
            }
            if (basic == null) {
                return;
            }
            final PaperCard adding = basic;
            final List<Map.Entry<PaperCard, Integer>> entry = List.of(Map.entry(adding, amount));
            if (!deckEdits(run).canAdd(entry)) {
                return;
            }
            main.add(adding, amount);
            deckEdits(run).added(entry);
            return;
        }
        final PaperCard card = findCard(main, key);
        if (card == null) {
            return;
        }
        final int count = Math.min(-amount, main.count(card));
        final String refusal = deckEdits(run).remove(List.of(Map.entry(card, count)), () -> main.remove(card, count));
        if (refusal != null) {
            decisions.showMessage(Localizer.getInstance().getMessage("lblRogueRemovalLimitReached"), refusal);
        }
    }

    /** The arts a card of the deck can change to, as NeoForge's Ascent deck view offers them (26/12/2026). */
    void printings(final String key) {
        final RogueRun run = flow.run();
        if (!deckEditable(run) || key == null) {
            return;
        }
        final PaperCard card = findCard(run.getCurrentDeck().getMain(), key);
        if (card == null) {
            return;
        }
        final List<RogueDeckCard> list = new ArrayList<>();
        for (final PaperCard printing : forge.gamemodes.rogue.RogueDeckView.printingsOf(card)) {
            final RogueDeckCard view = deckCard(run, printing, printing.equals(card) ? run.getCurrentDeck().getMain().count(card) : 0);
            list.add(new RogueDeckCard(view.key(), printing.getEdition() + " " + printing.getCollectorNumber(), view.cardKey(),
                    view.type(), view.cmc(), view.count(), view.basic(), view.costGroup(), view.typeGroup(), view.typeOrder(), 0,
                    view.pips(), view.colors(), "", view.recent()));
        }
        tell(new forge.web.protocol.ToBrowser.RoguePrintings(key, list));
    }

    /** Every copy of the card takes the chosen art. Only the picture changes, so it costs nothing. */
    void changeArt(final String key, final String to) {
        final RogueRun run = flow.run();
        if (!deckEditable(run) || key == null || to == null) {
            return;
        }
        final CardPool main = run.getCurrentDeck().getMain();
        final PaperCard card = findCard(main, key);
        if (card == null) {
            return;
        }
        for (final PaperCard printing : forge.gamemodes.rogue.RogueDeckView.printingsOf(card)) {
            if (deckKey(printing).equals(to)) {
                forge.gamemodes.rogue.RogueDeckView.switchPrinting(run, card, printing, main.count(card));
                return;
            }
        }
    }

    void undoDeckEdit() {
        final RogueRun run = flow.run();
        if (!deckEditable(run)) {
            return;
        }
        final CardPool main = run.getCurrentDeck().getMain();
        deckEdits(run).undo(edit -> {
            for (final Map.Entry<PaperCard, Integer> entry : edit.cards()) {
                if (edit.removal()) {
                    main.add(entry.getKey(), entry.getValue());
                } else {
                    main.remove(entry.getKey(), Math.min(entry.getValue(), main.count(entry.getKey())));
                }
            }
        });
    }

    private RogueDeckView deckView(final RogueRun run) {
        final List<RogueDeckCard> cards = new ArrayList<>();
        final List<RogueDeckCard> basics = new ArrayList<>();
        final boolean editable = deckEditable(run);
        if (run.getCurrentDeck() == null) {
            return new RogueDeckView(cards, basics, 0, 0, run.getRemovalCredits(), false, false, null, "", "", List.of(), false,
                    List.of(), "");
        }
        RogueCollection.noteCards(run);
        final CardPool main = run.getCurrentDeck().getMain();
        for (final Map.Entry<PaperCard, Integer> entry : main) {
            cards.add(deckCard(run, entry.getKey(), entry.getValue()));
        }
        // dearest first and lands last, as NeoForge's Ascent deck view shows them
        final List<PaperCard> order = forge.gamemodes.rogue.RogueDeckView.sorted(run.getCurrentDeck(), false);
        cards.sort(java.util.Comparator.comparingInt(c -> indexOfKey(order, c.key())));
        final Set<String> seen = new java.util.HashSet<>();
        for (final PaperCard land : run.basicLands()) {
            // One print of each basic land type is enough to add from
            if (seen.add(land.getName())) {
                int inDeck = 0;
                for (final Map.Entry<PaperCard, Integer> entry : main) {
                    if (entry.getKey().getName().equals(land.getName())) {
                        inDeck += entry.getValue();
                    }
                }
                basics.add(deckCard(run, land, inDeck));
            }
        }
        final int battle = run.getCurrentBattleNumber();
        return new RogueDeckView(cards, basics, RogueStandard.countMain(run.getCurrentDeck()),
                RogueStandard.minimumDeckSize(run, battle), run.getRemovalCredits(), editable && deckEdits(run).canUndo(), editable,
                RogueStandard.validateDeck(run, run.getCurrentDeck(), battle),
                forge.gamemodes.rogue.RogueDeckView.stats(order), forge.gamemodes.rogue.RogueDeckView.typeLine(order),
                collectionView(run), RogueCollection.active(run), curve(order),
                run.getSelectedRogueDeck() == null ? "" : run.getSelectedRogueDeck().getName().replaceAll("\\s*\\([^)]*\\)$", ""));
    }

    private static List<Integer> curve(final List<PaperCard> order) {
        final List<Integer> list = new ArrayList<>();
        for (final int n : forge.gamemodes.rogue.RogueDeckView.manaCurve(order)) {
            list.add(n);
        }
        return list;
    }

    /** NeoForge's "Complete": basic lands up to the act's minimum, split by the deck's colored symbols (26/12/2026). */
    void completeDeck() {
        final RogueRun run = flow.run();
        if (!deckEditable(run)) {
            return;
        }
        final List<Map.Entry<PaperCard, Integer>> lands = forge.gamemodes.rogue.RogueDeckView.basicsToComplete(run);
        if (lands.isEmpty()) {
            return;
        }
        for (final Map.Entry<PaperCard, Integer> entry : lands) {
            run.getCurrentDeck().getMain().add(entry.getKey(), entry.getValue());
        }
        deckEdits(run).added(lands);
    }

    /** The run's collection, dearest first, as the deck. */
    private static List<RogueDeckCard> collectionView(final RogueRun run) {
        final List<RogueDeckCard> list = new ArrayList<>();
        if (!RogueCollection.active(run)) {
            return list;
        }
        final forge.deck.Deck kept = new forge.deck.Deck();
        kept.getMain().addAll(RogueCollection.cards(run));
        final List<PaperCard> order = forge.gamemodes.rogue.RogueDeckView.sorted(kept, false);
        for (final Map.Entry<PaperCard, Integer> entry : RogueCollection.cards(run)) {
            list.add(deckCard(run, entry.getKey(), entry.getValue()));
        }
        list.sort(java.util.Comparator.comparingInt(c -> indexOfKey(order, c.key())));
        return list;
    }

    private static int indexOfKey(final List<PaperCard> order, final String key) {
        for (int i = 0; i < order.size(); i++) {
            if (deckKey(order.get(i)).equals(key)) {
                return i;
            }
        }
        return order.size();
    }

    private static RogueDeckCard deckCard(final RogueRun run, final PaperCard card, final int count) {
        final forge.gamemodes.rogue.RogueDeckView.Group group = forge.gamemodes.rogue.RogueDeckView.groupOf(card);
        return new RogueDeckCard(deckKey(card), card.getName(), card.getImageKey(false), card.getRules().getType().toString(),
                card.getRules().getManaCost().getCMC(), count, card.getRules().getType().isBasicLand(),
                forge.gamemodes.rogue.RogueDeckView.header(card, false), forge.gamemodes.rogue.RogueDeckView.groupName(group),
                group.ordinal(), forge.gamemodes.rogue.RogueDeckView.printingsOf(card).size(),
                forge.gamemodes.rogue.RogueDeckView.pips(card), forge.gamemodes.rogue.RogueDeckView.colorsOf(card),
                forge.gamemodes.rogue.RogueDeckView.searchText(card), RogueCollection.recency(run, card));
    }

    /** Buys the next Aether upgrade, as the desktop Aether page does. Only between runs, where that page is. */
    private void buyAetherLevel() {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        if (flow.run() == null && RogueStart.tabsUnlocked(progress)) {
            final AetherUpgrade next = AetherUpgrade.forLevel(progress.getAetherUpgradeLevel() + 1);
            if (next != null && progress.purchaseAetherUpgrade(next.level)) {
                decisions.showMessage(Localizer.getInstance().getMessage("lblRogueAetherUpgradeUnlocked"),
                        Localizer.getInstance().getMessage("lblRogueUnlockedAetherUpgrade", next.name, next.description));
            }
        }
    }

    /** Raises an Aetherwork a rank, or turns it on or off. */
    private void aetherwork(final String id, final boolean toggle) {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        if (flow.run() != null || !RogueStart.tabsUnlocked(progress)) {
            return;
        }
        for (final AetherEffect effect : AetherEffect.values()) {
            if (!effect.getId().equals(id)) {
                continue;
            }
            if (!toggle) {
                progress.upgradeAetherEffect(effect);
            } else if (progress.getActiveAetherEffects().contains(effect)) {
                progress.deactivateAetherEffect(effect);
            } else if (progress.canToggleAether(effect)) {
                progress.activateAetherEffect(effect);
            }
        }
    }

    /** Sends the page to the browser now attached. */
    public void reconnected(final BrowserChannel channel) {
        channel.send(state());
        final RogueAsk open = decisions.open();
        if (open != null) {
            channel.send(open);
        }
    }

    void sendState() {
        if (session.stage() instanceof Rogue || session.stage() instanceof Playing p && p.back() instanceof Rogue) {
            session.tell(state());
        }
    }

    // ---- the battle ----

    /**
     * Starts a battle at the browser's table, as the Limited gauntlet does, and returns once it has started. The rewards are given
     * when the game ends, on the run's thread, and the browser then goes back to the map.
     */
    void playMatch(final Consumer<HostedMatch> start) throws Exception {
        final CompletableFuture<Void> started = new CompletableFuture<>();
        ui.invokeInEdtLater(() -> {
            final Stage from = session.stage();
            final Playing playing = new Playing(new WebGuiGame(session.settings()), false, false, new Rogue());
            if (!session.move(from, playing)) {
                playing.gui().close();
                started.completeExceptionally(new IllegalStateException("The page moved on"));
                return;
            }
            session.attach(playing.gui());
            playing.gui().onGameOver(() -> thread.execute(this::battleOver));
            try {
                final ServerGameLobby table = local.openAlone(session.playerName(), playing.gui());
                final int seat = local.webSeat();
                ui.playSolo(new WebGuiBase.SoloTable(() -> FServerManager.getInstance().getGui(seat),
                        (match, rules, players, human, begin) -> {
                            begin.run();
                            table.adopt(match, Map.of(human, table.getSlot(seat)));
                        }));
                start.accept(ui.hostMatch());
                started.complete(null);
            } catch (final RuntimeException e) {
                local.endMatch();
                session.move(playing, new Rogue());
                started.completeExceptionally(e);
            } finally {
                ui.playSolo(null);
            }
        });
        try {
            started.get();
        } catch (final java.util.concurrent.ExecutionException e) {
            throw e.getCause() instanceof Exception ex ? ex : new RuntimeException(e.getCause());
        }
    }

    /** The battle's game ended: the rewards, then back to the map. */
    private void battleOver() {
        final HostedMatch hosted = local.hostedMatch();
        final GameView game = hosted == null ? null : hosted.getGameView();
        if (game == null) {
            return;
        }
        final Summary summary = new Summary();
        try {
            final RogueWinLoseController result = flow.matchOver(game, summary.view());
            summary.show(flow.resultTitle(result));
            flow.resultLeft(result, false);
        } catch (final WebRogueDecisions.Withdrawn w) {
            // The player left the mode during the rewards
        } finally {
            ui.invokeInEdtLater(() -> {
                final Stage now = session.stage();
                if (now instanceof Playing p && p.back() instanceof Rogue) {
                    local.endMatch();
                    session.move(now, new Rogue());
                }
                sendState();
            });
        }
    }

    /** The result script's messages, gathered while it runs and shown as one notice at the end. */
    private final class Summary {
        private final List<RogueOption> lines = new ArrayList<>();
        /** Shown only once the result script is over, as everything else here, so that leaving the page loses nothing. */
        private RogueDeck freed;

        IWinLoseView<IButton> view() {
            final ClassLoader loader = IWinLoseView.class.getClassLoader();
            final IButton button = (IButton) Proxy.newProxyInstance(loader, new Class<?>[] {IButton.class}, (p, m, a) -> {
                if (m.getReturnType() == boolean.class) {
                    return false;
                }
                return m.getReturnType() == String.class ? "" : null;
            });
            return new IWinLoseView<>() {
                @Override public IButton getBtnContinue() { return button; }
                @Override public IButton getBtnRestart() { return button; }
                @Override public IButton getBtnQuit() { return button; }
                @Override public void hide() { }
                @Override public void showRewards(final Runnable runnable) { runnable.run(); }
                @Override public void showCards(final String title, final List<PaperCard> cards) {
                    for (final PaperCard card : cards) {
                        lines.add(new RogueOption(card.getName(), title, card.getImageKey(false), true, null, 0));
                    }
                }
                @Override public void showMessage(final String message, final String title, final FSkinProp icon) {
                    lines.add(new RogueOption(title == null ? "" : title, message, null, true, null, 0));
                }
                @Override public void showFreed(final RogueDeck planeswalker) {
                    freed = planeswalker;
                }
                @Override public void showSummary(final String title, final List<RogueSummaryLine> summary) {
                    final List<RogueLine> rows = new ArrayList<>();
                    for (final RogueSummaryLine line : summary) {
                        rows.add(new RogueLine(line.getIcon() == null ? null : line.getIcon().name(), line.getText(), line.getDetail()));
                    }
                    lines.add(new RogueOption(title, String.join("\n", RogueSummaryLine.texts(summary)), null, true, null, 0, rows));
                }
            };
        }

        void show(final String title) {
            if (freed != null) {
                decisions.showFreed(character(0, freed, RogueMetaProgress.getInstance(), ArtCards.freed(freed.getCommanderCardName())));
            }
            decisions.showSummary(title, lines);
        }
    }

    // ---- what the page shows ----

    private RogueState state() {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        final List<RogueDeck> roster = roster();
        final List<RogueDeck> shown = roster.stream().filter(RogueDeck::isUnlocked).collect(Collectors.toList());
        final RogueHub hub = new RogueHub(progress.getTotalRunsStarted(), progress.getTotalRunsWon(), progress.getTotalMatchesWon(),
                progress.getDistinctCharactersWon(), roster.size());
        final List<RogueCharacter> characters = new ArrayList<>();
        for (int i = 0; i < shown.size(); i++) {
            characters.add(character(i, shown.get(i), progress, null));
        }
        final RogueRun run = flow.run();
        final List<RogueLocked> locked = new ArrayList<>();
        final Map<String, RogueDuels.State> states = new java.util.HashMap<>();
        for (final RogueDuels.Rival rival : RogueDuels.locked()) {
            states.put(rival.name(), rival.state());
        }
        // The menu, with its choice of characters, is a click away from a run in progress, so they go with every update
        for (final RogueDeck deck : roster) {
            if (!deck.isUnlocked()) {
                locked.add(locked(deck, states.getOrDefault(deck.getCommanderCardName(), RogueDuels.State.OPEN)));
            }
        }
        return new RogueState(hub, characters, locked, run == null ? null : runView(run), busy, meta(progress), banner);
    }

    /** A planeswalker the player has still to free, with what frees it. */
    private static RogueLocked locked(final RogueDeck deck, final RogueDuels.State state) {
        final String name = deck.getCommanderCardName();
        final PaperCard card = deck.getCommanderCard();
        final String[] art = ArtCards.character(name);
        final String unlock = deck.getUnlockDescription();
        return new RogueLocked(RogueFaces.shortName(name), RogueStandard.displayName(name), ArtCards.colors(deck.getColors()),
                card == null ? "" : card.getImageKey(false), art == null ? null : art[0], art == null ? null : ArtCards.credit(art),
                ArtCards.focus(name), deck.getStory(), deck.getMotive(), unlock == null ? "" : unlock, state.name().toLowerCase(Locale.ROOT));
    }

    private static RogueCharacter character(final int index, final RogueDeck deck, final RogueMetaProgress progress, final String[] artCard) {
        final PaperCard card = deck.getCommanderCard();
        final String[] art = artCard == null ? ArtCards.character(deck.getCommanderCardName()) : artCard;
        // the own path says first what it does, as its card says on desktop
        final String summary = RogueOwnPath.isPlaceholder(deck)
                ? deck.getDescription() + "\n" + RogueStandard.characterSummary(deck) : RogueStandard.characterSummary(deck);
        return new RogueCharacter(index, RogueStandard.displayName(deck.getCommanderCardName()),
                summary, card == null ? "" : card.getImageKey(false),
                art == null ? null : art[0], art == null ? null : ArtCards.credit(art),
                RogueOwnPath.isPlaceholder(deck) || artCard != null ? null : ArtCards.focus(deck.getCommanderCardName()),
                artCard == null ? null : Integer.valueOf(artCard[3]), RogueOwnPath.isPlaceholder(deck), fighter(deck, progress));
    }

    /** The numbers beside a character on the fighting-game view, all read from its starting deck and the player's progress. */
    private static RogueFighter fighter(final RogueDeck deck, final RogueMetaProgress progress) {
        final String name = deck.getCommanderCardName();
        final int runs = progress.getRunsStartedWithCommander(name);
        final int wins = progress.getRunsWonWithCommander(name);
        if (RogueOwnPath.isPlaceholder(deck)) {
            return new RogueFighter(RogueFaces.battleName(name), deck.getStory(), deck.getMotive(), deck.getDescription(), "", null, 0, 0, 0, 0, null, null, null, runs, wins);
        }
        int creatures = 0;
        int spells = 0;
        int lands = 0;
        int cost = 0;
        for (final Map.Entry<PaperCard, Integer> entry : deck.getStartDeck().getMain()) {
            final CardRules rules = entry.getKey().getRules();
            final int copies = entry.getValue();
            if (rules.getType().isLand()) {
                lands += copies;
                continue;
            }
            if (rules.getType().isCreature()) {
                creatures += copies;
            } else {
                spells += copies;
            }
            cost += copies * rules.getManaCost().getCMC();
        }
        final int cards = creatures + spells;
        final String[] relic = RogueStandard.relicNameAndText(deck.getStartingRelic());
        final ChestEffect relicEffect = deck.getStartingRelic() == null ? null : ChestEffect.fromId(deck.getStartingRelic());
        final PaperCard relicCard = relicEffect == null ? null : RogueStandard.relicCard(relicEffect);
        return new RogueFighter(RogueFaces.shortName(name), deck.getStory(), deck.getMotive(), deck.getDescription(), ArtCards.colors(deck.getColors()), deck.getThemeDescription(),
                creatures, spells, lands, cards == 0 ? 0 : Math.round(cost * 10f / cards),
                relic == null ? null : relic[0], relic == null ? null : relic[1],
                relicCard == null ? null : relicCard.getImageKey(false), runs, wins);
    }

    /** The Aether, the Codex and the history, from the same progress the desktop pages read. */
    private static RogueMeta meta(final RogueMetaProgress progress) {
        final int level = progress.getAetherUpgradeLevel();
        final AetherUpgrade upgrade = AetherUpgrade.forLevel(level + 1);
        final RogueAetherLevel next = upgrade == null ? null
                : new RogueAetherLevel(upgrade.name, upgrade.description, upgrade.sparkCost, upgrade.echoCost, progress.canAffordUpgrade(upgrade));
        final Set<AetherEffect> active = progress.getActiveAetherEffects();
        final List<RogueAetherworkView> works = new ArrayList<>();
        for (final AetherEffect effect : AetherEffect.values()) {
            // a work that needs a higher Aether level cannot be raised yet, so it is not offered, as on desktop
            if (!effect.appliesInStandard() || !effect.isAccessibleAt(level)) {
                continue;
            }
            final int rank = progress.getAetherEffectRank(effect);
            works.add(new RogueAetherworkView(effect.getId(), effect.getDisplayName(),
                    TextHelper.stripPreviewMarkers(effect.getDescriptionWithAllRanks(rank, level)), rank, effect.getEffectiveMaxRank(level),
                    progress.nextRankCost(effect), progress.canAffordNextRank(effect), active.contains(effect), progress.canToggleAether(effect)));
        }
        final List<RogueCodexEntry> opponents = new ArrayList<>();
        for (final RoguePlanebound planebound : CodexHelper.codexPlanebounds()) {
            if (progress.hasEncounteredPlanebound(planebound)) {
                final PaperCard card = FModel.getMagicDb().getCommonCards().getCard(planebound.planeboundName());
                opponents.add(new RogueCodexEntry(planebound.planeboundName(), planebound.planeName(),
                        card == null ? null : card.getImageKey(false), planebound.type().name().toLowerCase(java.util.Locale.ROOT)));
            }
        }
        final List<RogueCodexEntry> traits = new ArrayList<>();
        for (final Map.Entry<CodexHelper.TraitCategory, List<RogueEffect>> group : CodexHelper.getCodexTraitsByCategory().entrySet()) {
            for (final RogueEffect effect : group.getValue()) {
                if (progress.hasSeenTrait(effect)) {
                    traits.add(new RogueCodexEntry(effect.getUIDisplayName(), effect.getDescription(), null, group.getKey().label()));
                }
            }
        }
        final Localizer text = Localizer.getInstance();
        final List<RogueHistoryEntry> history = new ArrayList<>();
        final List<RogueRunHistoryEntry> runs = progress.getRunHistory();
        // Newest first, as many as a page reads comfortably
        for (int i = runs.size() - 1; i >= 0 && history.size() < 50; i--) {
            final RogueRunHistoryEntry entry = runs.get(i);
            final String outcome = switch (entry.getShownOutcome()) {
                case "VICTORY" -> text.getMessage("lblRogueHistoryVictory");
                case "DEFEAT" -> text.getMessage("lblRogueHistoryDefeat");
                default -> text.getMessage("lblRogueHistoryAbandoned");
            };
            final PaperCard card = RogueFaces.card(entry.getCommanderName());
            history.add(new RogueHistoryEntry(RogueStandard.displayName(entry.getCommanderName()), card == null ? null : card.getImageKey(false),
                    outcome, entry.getOutcomeDetail(), entry.getTimestamp(), entry.getFormattedRunTime(),
                    entry.getPath().size() + entry.getEndgameWins()));
        }
        return new RogueMeta(RogueStart.tabsUnlocked(progress), progress.getTotalEchoes(), progress.getTotalSparks(), level,
                AetherUpgrade.getMaxLevel(), next, progress.getActiveAetherEffectSlots(), progress.getActiveAetherEffectCount(), works,
                opponents, traits, history);
    }

    private RogueRunView runView(final RogueRun run) {
        final RoguePath path = run.getPath();
        final RoguePathNode current = run.getCurrentNode();
        final List<RogueNodeView> nodes = new ArrayList<>();
        for (int i = 0; i < path.getNodeCount(); i++) {
            nodes.add(nodeView(run, path, i));
        }
        List<Integer> selectable = List.of();
        if (current != null && (path.isEndgame() || path.getNodesInRow(current.getRowIndex()).size() > 1)) {
            selectable = path.getVisibleNodesInCurrentRow(current.getRowIndex(), flow.pathContext());
        }
        final List<String> relics = new ArrayList<>();
        for (final ChestEffect relic : run.getActiveChestEffects().stream()
                .filter(ChestEffect.class::isInstance).map(ChestEffect.class::cast).toList()) {
            relics.add(relic.getDisplayName());
        }
        final String[] preview = flow.opponentPreview();
        final PaperCard walker = RogueFaces.card(run.getStartingCommanderName());
        return new RogueRunView(String.valueOf(run.getName()), RogueStandard.characterName(run), walker == null ? "" : walker.getImageKey(false),
                RogueStandard.progressText(run), run.getCurrentLife(), run.getMaxLife(), run.getCurrentGold(),
                RogueMetaProgress.getInstance().getTotalEchoes(), run.getRemovalCredits(),
                RogueStandard.countMain(run.getCurrentDeck()), relics, nodes, run.getCurrentNodeIndex(), selectable,
                preview == null ? null : preview[0], flow.enterText(), deckView(run), path.isTower() ? path.getFloorsPerAct() : 0,
                run.isCustomRun() ? List.of() : RogueDuels.active().stream().map(r -> new RogueChallengeView(RogueFaces.shortName(r.name()),
                        RogueDuels.mapLine(r, run), r.state() == RogueDuels.State.DUEL)).collect(Collectors.toList()));
    }

    /** The colors of each opponent's deck, read once: the map asks for them on every update. */
    private static final Map<String, List<String>> OPPONENT_COLORS = new java.util.concurrent.ConcurrentHashMap<>();

    private static List<String> opponentColors(final forge.gamemodes.rogue.RoguePlanebound planebound) {
        return OPPONENT_COLORS.computeIfAbsent(planebound.planeboundName(), name -> {
            try {
                return List.copyOf(RogueStandard.deckColors(forge.gamemodes.rogue.RogueConfig.loadPlaneboundDeck(planebound)));
            } catch (final RuntimeException e) {
                return List.of();
            }
        });
    }

    private static RogueNodeView nodeView(final RogueRun run, final RoguePath path, final int index) {
        final RoguePathNode node = path.getNode(index);
        final boolean hidden = path.isFaceDown(run, node);
        String kind = switch (node.getType()) {
            case PLANEBOUND -> "battle";
            case BAZAAR -> "shop";
            case CHEST -> "chest";
            case EVENT -> "event";
            case SANCTUM -> "sanctum";
        };
        String name = "";
        String cardKey = null;
        int life = 0;
        List<String> colors = List.of();
        if (node instanceof NodePlanebound battle) {
            final RoguePlaneboundType type = battle.getPlaneboundType();
            if (type == RoguePlaneboundType.ELITE) {
                kind = "elite";
            } else if (type == RoguePlaneboundType.BOSS) {
                kind = "boss";
            }
            if (battle.getRival() != null) {
                kind = "duel";
                name = RogueFaces.shortName(battle.getRival());
                final PaperCard walker = RogueFaces.card(battle.getRival());
                cardKey = walker == null ? null : walker.getImageKey(false);
            }
            life = battle.getPlaneboundLife(path.getDifficultyBattle(node.getRowIndex()));
            // the tower shows only the kind of battle and its life (André, 26/12/2026)
            if (!hidden && battle.getRival() == null && battle.getRoguePlanebound() != null && RogueStandard.mapShowsOpponents(run)) {
                final String opponent = battle.getRoguePlanebound().planeboundName();
                name = RogueStandard.displayName(opponent);
                colors = opponentColors(battle.getRoguePlanebound());
                try {
                    final PaperCard card = FModel.getMagicDb().getCommonCards().getCard(opponent);
                    cardKey = card == null ? null : card.getImageKey(false);
                } catch (final RuntimeException e) {
                    cardKey = null;
                }
            }
        } else {
            final String tip = node.getType().sideTooltip();
            name = tip == null ? "" : tip;
        }
        return new RogueNodeView(index, node.getRowIndex(), node.getColumnIndex(), kind, name, cardKey, hidden, node.isCompleted(),
                life, path.getReachableNodeIndices(index), colors);
    }

    /** Leaves the mode when the session closes, so the run's thread stops waiting. */
    public void close() {
        decisions.withdraw();
        thread.shutdownNow();
    }

    static String text(final String key, final Object... args) {
        return Localizer.getInstance().getMessage(key, args);
    }
}
