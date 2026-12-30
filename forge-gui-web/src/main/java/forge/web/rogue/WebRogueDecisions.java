package forge.web.rogue;

import forge.card.CardEdition;
import forge.gamemodes.match.HostedMatch;
import forge.gamemodes.rogue.RogueDuels;
import forge.gamemodes.rogue.RogueEndgame;
import forge.gamemodes.rogue.RogueEvent;
import forge.gamemodes.rogue.RogueMetaProgress;
import forge.gamemodes.rogue.RogueRun;
import forge.gamemodes.rogue.RogueStandard;
import forge.gamemodes.rogue.RogueTutorial;
import forge.gamemodes.rogue.TextHelper;
import forge.gamemodes.rogue.effect.BazaarItem;
import forge.gamemodes.rogue.effect.ChestEffect;
import forge.gamemodes.rogue.effect.ChoiceRerollContext;
import forge.gamemodes.rogue.effect.CursedEffect;
import forge.gamemodes.rogue.effect.NPCEffect;
import forge.gamemodes.rogue.effect.RogueEffect;
import forge.gamemodes.rogue.effect.WrathfulEffect;
import forge.gamemodes.rogue.flow.RogueDecisions;
import forge.gamemodes.rogue.npc.NPCContext;
import forge.gamemodes.rogue.path.NodePlanebound;
import forge.gui.GuiBase;
import forge.item.PaperCard;
import forge.model.FModel;
import forge.util.Localizer;
import forge.web.WebGuiBase;
import forge.web.protocol.FromBrowser.RogueAnswer;
import forge.web.protocol.ToBrowser.RogueAsk;
import forge.web.protocol.ToBrowser.RogueAskClosed;
import forge.web.protocol.ToBrowser.RogueCharacter;
import forge.web.protocol.ToBrowser.RogueOption;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Rogue Planeswalker's questions, asked in the browser. Every method runs on the run's own thread and waits there for the answer,
 * as the game's questions wait for a seat. A question that is open when the browser reloads is sent again.
 */
final class WebRogueDecisions implements RogueDecisions {
    /** Thrown on the run's thread when the page closes the mode while a question is open. */
    static final class Withdrawn extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Withdrawn() {
            super("The question was withdrawn");
        }
    }

    private final WebRogue owner;
    private final AtomicInteger ids = new AtomicInteger();
    private volatile RogueAsk open;
    private volatile CompletableFuture<RogueAnswer> answer;

    WebRogueDecisions(final WebRogue owner) {
        this.owner = owner;
    }

    private static String text(final String key, final Object... args) {
        return Localizer.getInstance().getMessage(key, args);
    }

    private static String key(final PaperCard card) {
        if (card == null) {
            return null;
        }
        // A booster for sale is a card with no picture, and shows its set's booster picture, as Forge's other shops do
        final String boosterSet = RogueStandard.boosterSet(card);
        final CardEdition edition = boosterSet == null ? null : FModel.getMagicDb().getEditions().get(boosterSet);
        return edition != null ? WebGuiBase.boosterPicture(WebGuiBase.boosterImage(edition)) : card.getImageKey(false);
    }

    private static String plain(final String description) {
        final String stripped = TextHelper.stripPreviewMarkers(description);
        return stripped == null ? "" : stripped.replace("{{", "").replace("}}", "");
    }

    private static RogueOption effectOption(final String label, final RogueEffect effect, final boolean enabled, final String reason) {
        return new RogueOption(label, effect == null ? null : plain(effect.getRawDescription()),
                effect == null ? null : key(effect.getEffectCard()), enabled, reason, 0);
    }

    private static RogueOption cardOption(final PaperCard card, final int price) {
        return new RogueOption(card.getName(), card.getRules().getType().toString(), key(card), true, null, price);
    }

    /** The question now open, sent again to a browser that connects. */
    RogueAsk open() {
        return open;
    }

    /** The browser answered. An answer to a question that is no longer open is ignored. */
    void answer(final RogueAnswer reply) {
        final RogueAsk asked = open;
        final CompletableFuture<RogueAnswer> waiting = answer;
        if (asked != null && waiting != null && asked.id() == reply.id()) {
            waiting.complete(reply);
        }
    }

    /** Ends the open question, so the run's thread stops waiting. */
    void withdraw() {
        final CompletableFuture<RogueAnswer> waiting = answer;
        if (waiting != null) {
            waiting.completeExceptionally(new Withdrawn());
        }
    }

    /** Asks and waits. The question closes when it is answered. */
    private RogueAnswer ask(final String kind, final String title, final String body, final List<RogueOption> options, final int min,
                            final int max, final String reroll, final boolean rerollEnabled, final String skip) {
        return ask(kind, title, body, options, min, max, reroll, rerollEnabled, skip, null);
    }

    private RogueAnswer ask(final String kind, final String title, final String body, final List<RogueOption> options, final int min,
                            final int max, final String reroll, final boolean rerollEnabled, final String skip, final RogueCharacter freed) {
        final RogueRun run = owner.run();
        final RogueAsk question = new RogueAsk(ids.incrementAndGet(), kind, title == null ? "" : title, body, options, min, max,
                reroll, rerollEnabled, skip, run == null ? 0 : run.getCurrentGold(), freed);
        final CompletableFuture<RogueAnswer> waiting = new CompletableFuture<>();
        answer = waiting;
        open = question;
        owner.tell(question);
        try {
            return waiting.get();
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Withdrawn();
        } catch (final ExecutionException e) {
            throw e.getCause() instanceof Withdrawn w ? w : new RuntimeException(e.getCause());
        } finally {
            open = null;
            answer = null;
            owner.tell(new RogueAskClosed(question.id()));
        }
    }

    private RogueAnswer info(final String title, final String body, final List<RogueOption> lines) {
        return ask("info", title, body, lines, 0, 0, null, false, text("lblOK"));
    }

    private int pickOne(final String title, final String body, final List<RogueOption> options, final ChoiceRerollContext rerolls,
                        final String skip) {
        final boolean reroll = rerolls != null && rerolls.remainingRerolls > 0;
        final RogueAnswer a = ask("pick", title, body, options, skip == null ? 1 : 0, 1,
                reroll ? text("lblRogueRerollsRemaining", rerolls.remainingRerolls) : null, reroll, skip);
        if (a.reroll()) {
            return -2;
        }
        return a.skip() || a.picks().isEmpty() ? -1 : a.picks().get(0);
    }

    @Override
    public void showMessage(final String title, final String body) {
        info(title, body, List.of());
    }

    @Override
    public boolean confirmReplaceRun() {
        final RogueAnswer a = ask("pick", text("lblRogueAbandonCurrentRun"), text("lblRogueAbandonForNewRun"),
                List.of(new RogueOption(text("lblRogueStartNewRun"), null, null, true, null, 0)), 0, 1, null, false, text("lblCancel"));
        return !a.skip() && !a.picks().isEmpty();
    }

    @Override
    public List<PaperCard> show(final String title, final List<PaperCard> cards, final int maxSelections, final String rerollLabel,
                                final int rerollCost, final boolean rerollEnabled, final int gold) {
        final List<RogueOption> options = new ArrayList<>();
        for (final PaperCard card : cards) {
            options.add(cardOption(card, 0));
        }
        final RogueAnswer a = ask("cards", title, null, options, 0, Math.max(1, maxSelections), rerollLabel,
                rerollLabel != null && rerollEnabled && rerollCost <= gold, text("lblSkip"));
        if (a.reroll()) {
            return null;
        }
        final List<PaperCard> chosen = new ArrayList<>();
        if (!a.skip()) {
            for (final int i : new LinkedHashSet<>(a.picks())) {
                if (i >= 0 && i < cards.size() && chosen.size() < Math.max(1, maxSelections)) {
                    chosen.add(cards.get(i));
                }
            }
        }
        return chosen;
    }

    @Override
    public List<PaperCard> chooseCommanders() {
        // Rogue Planeswalker starts with a character from the roster, so the custom run's commander choice is not offered
        return List.of();
    }

    @Override
    public int choosePortrait(final PaperCard commander, final int current) {
        return current;
    }

    @Override
    public List<PaperCard> chooseCards(final CardChoice choice) {
        final List<PaperCard> shown = choice.shown();
        while (true) {
            final List<RogueOption> options = new ArrayList<>();
            for (final PaperCard card : shown) {
                options.add(cardOption(card, 0));
            }
            final RogueAnswer a = ask("cards", choice.title(), choice.subtitle(), options, choice.min(), choice.max(), null, false,
                    choice.min() == 0 ? text("lblSkip") : null);
            final List<PaperCard> picked = new ArrayList<>();
            if (!a.skip()) {
                for (final int i : a.picks()) {
                    if (i >= 0 && i < shown.size()) {
                        picked.add(shown.get(i));
                    }
                }
            }
            if (choice.accepts(picked)) {
                return picked;
            }
        }
    }

    @Override
    public Pick<NPCEffect> chooseBoon(final NPCContext context, final ChoiceRerollContext rerolls) {
        final List<NPCContext.NPCChoice> choices = context.choices();
        final String story = String.join("\n\n", context.flavorTextChunks());
        if (choices.isEmpty()) {
            info(context.displayName(), story, List.of());
            return new Pick<>(false, null);
        }
        final List<RogueOption> options = new ArrayList<>();
        for (final NPCContext.NPCChoice choice : choices) {
            options.add(effectOption(choice.label(), choice.npcEffect(), true, null));
        }
        final int i = pickOne(context.displayName(), story, options, rerolls, null);
        if (i == -2) {
            return new Pick<>(true, null);
        }
        return new Pick<>(false, i < 0 ? null : choices.get(i).npcEffect());
    }

    @Override
    public Pick<ChestEffect> chooseChest(final List<ChestEffect> loot, final RogueRun run, final ChoiceRerollContext rerolls) {
        final List<RogueOption> options = new ArrayList<>();
        for (final ChestEffect effect : loot) {
            options.add(effectOption(effect.getDisplayName(), effect, true, null));
        }
        final int i = pickOne(text("lblRogueChooseYourLoot"), null, options, rerolls, text("lblRogueSkipLoot"));
        if (i == -2) {
            return new Pick<>(true, null);
        }
        return new Pick<>(false, i < 0 ? null : loot.get(i));
    }

    @Override
    public Pick<RogueEvent.EventChoice> chooseEvent(final RogueEvent event, final RogueRun run, final ChoiceRerollContext rerolls) {
        final List<RogueEvent.EventChoice> choices = event.getChoices();
        final List<RogueOption> options = new ArrayList<>();
        for (final RogueEvent.EventChoice choice : choices) {
            final boolean available = choice.effect().isChoiceAvailable(run);
            options.add(effectOption(choice.label(), choice.effect(), available, available ? null : choice.effect().getUnavailableReason(run)));
        }
        while (true) {
            final int i = pickOne(event.getDisplayName(), plain(event.getRawDescription()), options, rerolls, null);
            if (i == -2) {
                return new Pick<>(true, null);
            }
            if (i >= 0 && i < choices.size() && options.get(i).enabled()) {
                return new Pick<>(false, choices.get(i));
            }
        }
    }

    @Override
    public SanctumAnswer chooseSanctum(final SanctumOffer offer) {
        final List<SanctumOption> sanctum = offer.options();
        final List<RogueOption> options = new ArrayList<>();
        for (final SanctumOption option : sanctum) {
            options.add(new RogueOption(option.label(), plain(option.description()), null, option.enabled(), option.disabledReason(), 0));
        }
        while (true) {
            final int i = pickOne(text("lblRogueSanctum"), text("lblRogueChooseAction"), options, null, text("lblSkip"));
            if (i < 0) {
                return new SanctumAnswer(SanctumAction.SKIP, null);
            }
            final SanctumAnswer a = sanctum.get(i).answer();
            if (offer.accepts(a)) {
                return a;
            }
        }
    }

    @Override
    public ShopAnswer shop(final ShopOffer offer) {
        final List<BazaarItem> items = offer.items();
        final List<RogueOption> options = new ArrayList<>();
        for (final BazaarItem item : items) {
            final PaperCard card = item.card();
            final RogueEffect trait = item.traitEffect();
            String label = trait != null ? trait.getDisplayName() : card == null ? "" : card.getName();
            String body = trait != null ? plain(trait.getRawDescription()) : card == null ? null : card.getRules().getType().toString();
            // A relic shows its name and rules in the player's language, as its card does, and a booster names its set
            final String[] relic = trait == null ? null : RogueStandard.relicNameAndText(trait.getId());
            final String boosterSet = card == null ? null : RogueStandard.boosterSet(card);
            if (relic != null) {
                label = relic[0];
                body = relic[1];
            } else if (boosterSet != null) {
                label = card.getName().substring(RogueStandard.BOOSTER_CARD_PREFIX.length());
                body = "Booster";
            }
            options.add(new RogueOption(label, body, key(card), true, null, item.getPrice()));
        }
        while (true) {
            final RogueAnswer a = ask("shop", offer.title(), null, options, 0, items.size(), offer.rerollLabel(),
                    offer.rerollLabel() != null && offer.rerollEnabled() && offer.rerollCost() <= offer.gold(), text("lblLeave"));
            if (a.reroll()) {
                final ShopAnswer reroll = new ShopAnswer(true, Set.of(), offer.tab());
                if (offer.accepts(reroll)) {
                    return reroll;
                }
                continue;
            }
            final Set<BazaarItem> chosen = new HashSet<>();
            if (!a.skip()) {
                for (final int i : a.picks()) {
                    if (i >= 0 && i < items.size()) {
                        chosen.add(items.get(i));
                    }
                }
            }
            final ShopAnswer bought = new ShopAnswer(false, chosen, offer.tab());
            if (offer.accepts(bought)) {
                return bought;
            }
        }
    }

    @Override
    public <T> List<T> devPick(final String title, final List<T> all, final List<T> current, final int count) {
        return current;
    }

    @Override
    public void showPlaneboundEffects(final NodePlanebound node, final List<WrathfulEffect> wrathful, final List<CursedEffect> cursed) {
        final Heading heading = RogueDecisions.planeboundEffects(wrathful, cursed);
        final List<RogueOption> lines = new ArrayList<>();
        for (final WrathfulEffect effect : wrathful) {
            lines.add(effectOption(effect.getDisplayName(), effect, true, null));
        }
        for (final CursedEffect effect : cursed) {
            lines.add(effectOption(effect.getDisplayName(), effect, true, null));
        }
        info(heading.title(), heading.text(), lines);
    }

    @Override
    public void showResult(final ResultKind kind, final String title, final String body, final List<Section> sections) {
        final List<RogueOption> lines = new ArrayList<>();
        for (final Section section : sections) {
            if (section.text() != null && !section.text().isEmpty()) {
                lines.add(new RogueOption(section.label(), plain(section.text()), null, true, null, 0));
            }
            for (final PaperCard card : section.cards()) {
                lines.add(cardOption(card, 0));
            }
        }
        info(title, body == null ? null : plain(body), lines);
    }

    @Override
    public void showTutorial(final RogueTutorial tutorial) {
        final RogueMetaProgress progress = RogueMetaProgress.getInstance();
        if (progress.hasSeenTutorial(tutorial)) {
            return;
        }
        progress.markTutorialSeen(tutorial);
        info(tutorial.getTitle(), tutorial.getMessage(), List.of());
    }

    /** The planeswalker that a won duel has just freed, on a screen of its own before the battle's summary. */
    void showFreed(final RogueCharacter freed) {
        ask("freed", text("lblRogueStdFreedTitle"), RogueDuels.freedText(), List.of(), 0, 0, null, false, text("lblContinue"), freed);
    }

    /** The summary of a battle, gathered from the result script, shown as one notice. */
    void showSummary(final String title, final List<RogueOption> lines) {
        if (!lines.isEmpty()) {
            info(title, null, lines);
        }
    }

    @Override
    public void setRunLoading(final boolean loading) {
        owner.setBusy(loading);
    }

    @Override
    public void startMatch(final RogueMatch match) throws Exception {
        final RogueRun run = match.run();
        if (!run.getCarryCards().isEmpty()) {
            showTutorial(RogueTutorial.CARRY_CARDS);
        }
        final Consumer<HostedMatch> start = hosted -> {
            hosted.setEndGameHook(() -> match.recordPublicCards().accept(hosted));
            run.setHostedMatch(hosted);
            hosted.startMatch(match.rules(), match.variants(), match.players(), match.human(), GuiBase.getInterface().getNewGuiGame());
        };
        owner.playMatch(start);
    }

    @Override
    public void mapChanged(final RogueRun run) {
        if (run != null) {
            run.getPath().revealVisible(run);
        }
        owner.sendState();
    }

    @Override
    public void runStarted(final RogueRun run) {
        run.getPath().revealVisible(run);
        owner.sendState();
    }

    @Override
    public RogueEndgame.Ending chooseEnding(final RogueEndgame.Offer offer) {
        final PaperCard boss = FModel.getMagicDb().getCommonCards().getCard(offer.opponent());
        final List<RogueOption> options = List.of(
                new RogueOption(text("lblRogueStdEndgameFace"), offer.text(), boss == null ? null : boss.getImageKey(false), true, null, 0),
                new RogueOption(text("lblRogueStdEndgameNewRun"), null, null, true, null, 0),
                new RogueOption(text("lblRogueStdEndgameMenu"), null, null, true, null, 0));
        final RogueAnswer a = ask("ending", text("lblRogueStdEndgameTitle"), offer.story(), options, 1, 1, null, false, null);
        return switch (a.picks().isEmpty() ? 2 : a.picks().get(0)) {
            case 0 -> RogueEndgame.Ending.NEXT_BOSS;
            case 1 -> RogueEndgame.Ending.NEW_RUN;
            default -> RogueEndgame.Ending.MENU;
        };
    }

    @Override
    public void runEnded() {
        owner.sendState();
    }
}
