// Rogue Planeswalker: the mode's home, its character choice and the map of the run. The run's rules live on the server; this page
// shows what the server sends and sends back the player's picks. The run's questions are drawn by RogueAskDialog, over any page

import { useEffect, useLayoutEffect, useRef, useState } from 'preact/hooks';
import { BackButton, backStep, HeadControls, PageHeader, PhoneHead, SetupHead } from '../header';
import { isPortrait } from '../form';
import { artUrl, imageUrl, skinIconUrl, smallImage } from '../images';
import { COLOUR_NAMES, Pip, Pips, SymbolText, toggled } from '../symbols';
import { changeUi, redrawUi } from '../ui';
import type { Actions } from '../actions';
import type { Model } from '../model';
import type { RogueAsk, RogueCharacter, RogueCodexEntry, RogueDeckView, RogueLocked, RogueMeta, RogueNodeView, RogueOption, RoguePrintings, RogueRunView, RogueState, RogueThemes } from '../protocol';
import type { RogueDeckCard } from '../protocol';
import { stored, store } from '../storage';
import { t } from '../text';
import { Fighters, slotsOf, useDraw, type Slot } from './fighters';

type Tab = 'home' | 'codex' | 'aether' | 'history';

export function Rogue({ model, actions }: { model: Model; actions: Actions }) {
  const [choosing, setChoosing] = useState(false);
  const [tab, setTab] = useState<Tab>('home');
  const [ownPath, setOwnPath] = useState(false);
  const [fight, setFight] = useState(() => stored(VIEW_KEY) !== 'cards');
  const state = model.rogue;
  const run = state?.run ?? null;
  // A new run closes the character choice
  useEffect(() => { if (run) setChoosing(false); }, [!!run]);
  useEffect(() => { if (!choosing) setOwnPath(false); }, [choosing]);
  const home = () => { changeUi(u => { u.menuChoice = null; }); actions.rogueLeave(); };
  const trail = [
    // The package with only this mode opens on this page, so there is no page before it
    ...(model.rogueOnly ? [] : [{ label: t('lblStart'), go: home }]),
    { label: t('lblRogueCommander'), go: choosing ? () => setChoosing(false) : undefined },
    ...(choosing ? [{ label: t('lblWebRogueChooseCharacter') }] : []),
  ];
  const title = choosing ? t('lblWebRogueChooseCharacter') : run ? run.character : t('lblRogueCommander');
  // The swap of the choice's two views stands in the top bar, and a phone gives it a row of its own there
  const views = choosing && !run && !ownPath && state ? <Views fight={fight} show={on => { store(VIEW_KEY, on ? 'fight' : 'cards'); setFight(on); }} /> : null;
  return (
    <div class={run ? 'rogue-page climbing' : 'rogue-page'}>
      {isPortrait()
        ? <PhoneHead back={backStep(trail)} title={title} tabs={views} />
        : (
          <PageHeader class="rogue-head">
            {views}
            <div class="head-right">
              <HeadControls />
              <BackButton trail={trail} />
            </div>
          </PageHeader>
        )}
      {/* On the first page of the package with only this mode, the header already says its name */}
      {(!model.rogueOnly || choosing || run) && <SetupHead trail={trail} title={title} sub={run ? run.progress : undefined} />}
      {model.error && <p class="rogue-error">{model.error}</p>}
      {!state
        ? <p class="rogue-wait">{t('lblWebRoguePreparing')}</p>
        : run
          ? <RunPage run={run} actions={actions} printings={model.roguePrintings} clearPrintings={() => { model.roguePrintings = null; redrawUi(); }} />
          : choosing
            ? <Characters characters={state.characters} locked={state.locked} start={i => actions.rogueStart(i)} actions={actions} themes={model.rogueThemes}
              fight={fight} ownPath={ownPath} setOwnPath={setOwnPath} />
            : <>
              <Tabs tab={tab} open={state.meta.open} pick={setTab} />
              {tab === 'home' && <Hub state={state} newRun={() => setChoosing(true)} />}
              {tab === 'aether' && <Aether meta={state.meta} actions={actions} />}
              {tab === 'codex' && <Codex meta={state.meta} />}
              {tab === 'history' && <History meta={state.meta} />}
            </>}
      {state?.busy && <div class="rogue-busy"><span>{t('lblWebRoguePreparing')}</span></div>}
    </div>
  );
}

/** The mode's home: the call to a new run over an Art Card whose art lies sideways, turned flat, and the player's totals.
 *  Without the list it falls back to a planeswalker's art crop, which is also wider than tall. */
function Hub({ state, newRun }: { state: RogueState; newRun: () => void }) {
  const banner = state.banner;
  const art = !banner && state.characters.length ? state.characters[Math.floor(Date.now() / 86400000) % state.characters.length] : null;
  return (
    <div class="rogue-hub">
      <button class="rogue-banner" onClick={newRun} style={art?.cardKey ? { backgroundImage: `url("${artUrl(art.cardKey)}")` } : undefined}>
        {banner && <img class="rogue-banner-art" src={banner.url} alt="" style={{ transform: `translate(-50%, -50%) rotate(${-banner.turn}deg)` }} />}
        <span class="rogue-banner-shade" />
        <span class="rogue-banner-text">
          <strong>{t('lblRogueHubNewRun')}</strong>
          <span>{t('lblRogueHubNewRunText')}</span>
        </span>
        {banner && <span class="rogue-credit on-banner">{banner.credit}</span>}
      </button>
      <div class="rogue-stats">
        <Stat value={state.hub.runsPlayed} label={t('lblRogueHubRunsPlayed')} />
        <Stat value={state.hub.runsWon} label={t('lblRogueHubRunsWon')} />
        <Stat value={state.hub.battlesWon} label={t('lblRogueHubMatchesWon')} />
        <Stat value={`${state.hub.walkersWon}/${state.hub.walkers}`} label={t('lblRogueHubWalkersWon')} />
        <button class="primary rogue-cta" onClick={newRun}>{t('lblRogueHubNewRun')}</button>
      </div>
    </div>
  );
}

/** The tabs between runs, as on the desktop home. The Codex, the Aether and the history open after the first run ends. */
function Tabs({ tab, open, pick }: { tab: Tab; open: boolean; pick: (tab: Tab) => void }) {
  const item = (id: Tab, label: string) => (
    <button type="button" role="tab" aria-selected={tab === id} class={tab === id ? 'on' : ''} disabled={id !== 'home' && !open}
      title={id !== 'home' && !open ? t('lblRogueHubLocked') : undefined} onClick={() => pick(id)}>{label}</button>
  );
  return (
    <div class="rogue-tabs" role="tablist">
      {item('home', t('lblRogueHubHome'))}
      {item('codex', t('lblRogueCodex'))}
      {item('aether', t('lblRogueAether'))}
      {item('history', t('lblRogueHubHistory'))}
    </div>
  );
}

/** The Aether: the next upgrade, bought with Sparks and Echoes, and the Aetherworks, each raised with Echoes and turned on with Energy. */
function Aether({ meta, actions }: { meta: RogueMeta; actions: Actions }) {
  return (
    <div class="rogue-meta">
      <div class="rogue-hud">
        <span class="rogue-chip coins">{t('lblRogueHubEchoes')}: {meta.echoes}</span>
        <span class="rogue-chip">{t('lblRogueHubSparks')}: {meta.sparks}</span>
        <span class="rogue-chip">{t('lblRogueAetherEnergyLabel')}: {meta.energyUsed}/{meta.energy}</span>
      </div>
      <section class="rogue-upgrade">
        {meta.next
          ? <>
            <div>
              <h3>{t('lblWebRogueNextUpgrade', meta.level + 1, meta.maxLevel)}: {meta.next.name}</h3>
              <p><SymbolText text={meta.next.text} /></p>
            </div>
            <button class="primary rogue-cta" disabled={!meta.next.affordable} onClick={() => actions.rogueAetherLevel()}>
              {t('lblWebRogueBuyUpgrade', meta.next.sparks, meta.next.echoes)}
            </button>
          </>
          : <h3>{t('lblWebRogueMaxLevel')}</h3>}
      </section>
      <div class="rogue-works">
        {meta.works.map(w => (
          <div key={w.id} class={w.active ? 'rogue-work on' : w.rank > 0 ? 'rogue-work' : 'rogue-work off'}>
            <div class="rogue-work-head">
              <strong>{w.name}</strong>
              <span class="rogue-work-rank">{t('lblWebRogueRank', w.rank, w.maxRank)}</span>
            </div>
            <p><SymbolText text={w.text} /></p>
            <div class="rogue-work-buttons">
              {w.nextCost >= 0 && (
                <button type="button" disabled={!w.affordable} onClick={() => actions.rogueAetherwork(w.id, false)}>
                  {t('lblWebRogueRaise', w.nextCost)}
                </button>
              )}
              {w.rank > 0 && (
                <button type="button" class={w.active ? 'primary' : ''} disabled={!w.canToggle} onClick={() => actions.rogueAetherwork(w.id, true)}>
                  {w.active ? t('lblWebRogueOn') : t('lblWebRogueOff')}
                </button>
              )}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

/** The Codex: the opponents met and the traits seen, in every run so far. */
function Codex({ meta }: { meta: RogueMeta }) {
  const groups = new Map<string, RogueCodexEntry[]>();
  for (const trait of meta.traits) groups.set(trait.group, [...(groups.get(trait.group) ?? []), trait]);
  return (
    <div class="rogue-meta">
      <h3>{t('lblWebRogueOpponentsMet', meta.opponents.length)}</h3>
      {meta.opponents.length
        ? <div class="rogue-opponents">
          {meta.opponents.map(o => (
            <div key={o.name} class={`rogue-opponent ${o.group}`}>
              {o.cardKey ? <img src={smallImage(imageUrl(o.cardKey))} alt={o.name} loading="lazy" /> : <span class="rogue-node-icon">?</span>}
              <span>{o.name}</span>
            </div>
          ))}
        </div>
        : <p class="rogue-preview">{t('lblWebRogueNothingYet')}</p>}
      <h3>{t('lblRogueTraits')}</h3>
      {groups.size ? [...groups].map(([group, traits]) => (
        <section key={group} class="rogue-traits">
          <h4>{group}</h4>
          {traits.map(trait => <p key={trait.name}><strong>{trait.name}</strong> <SymbolText text={trait.text} /></p>)}
        </section>
      )) : <p class="rogue-preview">{t('lblWebRogueNothingYet')}</p>}
    </div>
  );
}

/** The runs played, newest first. */
function History({ meta }: { meta: RogueMeta }) {
  return (
    <div class="rogue-meta">
      {meta.history.length ? meta.history.map((h, i) => (
        <div key={i} class="rogue-history">
          {h.cardKey && <img src={artUrl(h.cardKey)} alt="" />}
          <div>
            <strong>{h.character}</strong> <span class="rogue-history-outcome">{h.outcome}</span>
            {h.detail && <p><SymbolText text={h.detail} /></p>}
            <p class="rogue-preview">{h.when} · {h.time} · {t('lblWebRogueStops', h.battles)}</p>
          </div>
        </div>
      )) : <p class="rogue-preview">{t('lblWebRogueNothingYet')}</p>}
    </div>
  );
}

function Stat({ value, label }: { value: number | string; label: string }) {
  return <div class="rogue-stat"><span class="rogue-medal">{value}</span><span>{label}</span></div>;
}

// Which of the two views of the character choice the player compares (27/12/2026): 'cards' or 'fight'
const VIEW_KEY = 'forge.rogue.characterView';

function Views({ fight, show }: { fight: boolean; show: (fight: boolean) => void }) {
  return (
    <div class="rogue-views" role="group" aria-label={t('lblWebRogueView')}>
      <button class={fight ? '' : 'on'} aria-pressed={!fight} onClick={() => show(false)}>{t('lblWebRogueViewCards')}</button>
      <button class={fight ? 'on' : ''} aria-pressed={fight} onClick={() => show(true)}>{t('lblWebRogueViewFight')}</button>
    </div>
  );
}

/** The choice of who climbs: the characters with a deck, and the planeswalkers still to be freed. */
function Characters({ characters, locked, start, actions, themes, fight, ownPath, setOwnPath }: {
  characters: RogueCharacter[]; locked: RogueLocked[]; start: (index: number) => void; actions: Actions; themes: RogueThemes | null;
  fight: boolean; ownPath: boolean; setOwnPath: (on: boolean) => void;
}) {
  const [picked, setPicked] = useState(0);
  if (ownPath) return <ThemePicker actions={actions} themes={themes} back={() => setOwnPath(false)} />;
  const slots = slotsOf(characters, locked);
  const chosen = slots[picked]?.character;
  const confirm = () => { if (chosen) { if (chosen.ownPath) setOwnPath(true); else start(chosen.index); } };
  return (
    <div class="rogue-choice">
      {fight
        ? <Fighters slots={slots} picked={picked} pick={setPicked} confirm={confirm} />
        : <WalkerCards slots={slots} picked={picked} pick={setPicked} confirm={confirm} />}
    </div>
  );
}

/** The choice as cards of one size, under what the picked one does, which stays in sight. A locked planeswalker only looks darker. */
function WalkerCards({ slots, picked, pick, confirm }: { slots: Slot[]; picked: number; pick: (index: number) => void; confirm: () => void }) {
  const chosen = slots[picked];
  const info = useRef<HTMLDivElement>(null);
  const { drawing, random } = useDraw(slots, pick);
  // On a phone the cards run far below what the page says of the picked one, so it comes back into sight
  const opened = useRef(false);
  useEffect(() => { if (opened.current) info.current?.scrollIntoView({ block: 'nearest' }); opened.current = true; }, [picked]);
  return (
    <div class="rogue-characters">
      {chosen && (
        <div class="rogue-walker-info" ref={info}>
          <h2>{chosen.name}</h2>
          <p>{chosen.character ? chosen.character.summary : chosen.unlock}</p>
          <button class="primary rogue-cta" disabled={!chosen.character || drawing} onClick={confirm}>{chosen.character ? t('lblWebRogueStart') : t('lblWebRogueLocked')}</button>
          {chosen.credit && <p class="rogue-credit">{chosen.credit}</p>}
        </div>
      )}
      <div class="rogue-roster">
        {slots.map((s, i) => (
          <button key={i} class={`rogue-walker${s.character ? '' : ' locked'}${i === picked ? ' picked' : ''}`} onClick={() => pick(i)}
            aria-label={s.character ? s.name : `${s.name}. ${t('lblWebRogueLocked')}`} data-image={s.zoom}>
            <img src={s.art} alt="" loading="lazy" style={s.focus === undefined ? undefined : { objectPosition: `${s.focus}% 50%` }} />
            <span>{s.who}</span>
          </button>
        ))}
        <button class="rogue-walker random" disabled={drawing} onClick={random}>
          <b aria-hidden="true">?</b>
          <span>{t('lblWebRogueFightRandom')}</span>
        </button>
      </div>
    </div>
  );
}

const THEME_KINDS = ['tribe', 'mechanic', 'style'] as const;
const THEME_TABS = { tribe: 'lblRogueStdPathTabTribe', mechanic: 'lblRogueStdPathTabMechanic', style: 'lblRogueStdPathTabStyle' } as const;

/** Lower case without accents, so that a search for "cemiterio" finds "Cemitério". */
function fold(s: string): string {
  return s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

/** "Make my own path", after NeoForge's Ascent setup: a theme from three tabs, a search, "Surprise me", and one or two colors. */
function ThemePicker({ actions, themes, back }: { actions: Actions; themes: RogueThemes | null; back: () => void }) {
  const [kind, setKind] = useState<typeof THEME_KINDS[number]>('tribe');
  const [colors, setColors] = useState('');
  const [search, setSearch] = useState('');
  const [theme, setTheme] = useState<string | null>(null);
  useEffect(() => actions.rogueThemes(colors), [colors]);
  const current = themes && themes.colors === colors ? themes.themes : [];
  const chosen = current.find(x => x.id === theme) ?? null;
  const q = fold(search.trim());
  const shown = current.filter(x => x.kind === kind && (!q || fold(x.label).includes(q) || fold(x.id).includes(q)));
  const toggle = (c: string) => {
    if (colors.includes(c)) setColors(colors.replace(c, ''));
    else if (colors.length < 2) setColors('WUBRG'.split('').filter(x => x === c || colors.includes(x)).join(''));
  };
  const surprise = () => {
    if (!current.length) return;
    const pick = current[Math.floor(Math.random() * current.length)];
    setKind(pick.kind as typeof THEME_KINDS[number]);
    setSearch('');
    setTheme(pick.id);
  };
  return (
    <div class="rogue-path">
      <p class="rogue-path-kicker">{t('lblRogueStdPathName')}</p>
      <h2>{t('lblRogueStdPathTitle')}</h2>
      <p class="rogue-path-pitch">{t('lblRogueStdPathPitch')} {t('lblRogueStdPathRelic')}</p>
      <div class="rogue-path-tabs">
        {THEME_KINDS.map(k => <button key={k} class={k === kind ? 'on' : ''} onClick={() => setKind(k)}>{t(THEME_TABS[k])}</button>)}
      </div>
      <div class="rogue-path-search">
        <input type="search" value={search} placeholder={t('lblRogueStdPathSearch')} onInput={e => setSearch((e.target as HTMLInputElement).value)} />
        <button onClick={surprise}>{t('lblRogueStdPathSurprise')}</button>
      </div>
      <div class="rogue-path-colors">
        <span>{t('lblRogueStdPathColors')}</span>
        {'WUBRG'.split('').map(c => (
          <button key={c} class={'rogue-path-color' + (colors.includes(c) ? ' on' : '')} aria-pressed={colors.includes(c)}
            aria-label={t(COLOUR_NAMES[c])} title={t(COLOUR_NAMES[c])} onClick={() => toggle(c)}><Pip letter={c} /></button>
        ))}
      </div>
      <div class="rogue-path-chips">
        {shown.map(x => (
          <button key={x.id} class={x.id === theme ? 'on' : ''} onClick={() => setTheme(x.id)}>{x.label} <span>· {x.cards}</span></button>
        ))}
        {themes && !shown.length && <p class="rogue-path-none">{t('lblRogueStdPathNone')}</p>}
      </div>
      <div class="rogue-path-foot">
        <span class={chosen ? 'chosen' : ''}>{chosen
          ? <>{chosen.label} · {t('lblRogueStdPathCards', chosen.cards)} · <Pips colors={chosen.deckColors} /></>
          : t('lblRogueStdPathNoTheme')}</span>
        <button onClick={back}>{t('lblRogueStdPathBack')}</button>
        <button class="primary" disabled={!chosen} onClick={() => chosen && actions.rogueStartPath(chosen.id, colors)}>{t('lblRogueStdPathStart')}</button>
      </div>
    </div>
  );
}

const ROW_HEIGHT = 150;

/** The run: its status line, the map, and the button that enters the chosen node. */
function RunPage({ run, actions, printings, clearPrintings }: {
  run: RogueRunView; actions: Actions; printings: RoguePrintings | null; clearPrintings: () => void;
}) {
  const [abandoning, setAbandoning] = useState(false);
  const [editing, setEditing] = useState(false);
  return (
    <div class="rogue-run">
      <div class="rogue-hud">
        {run.cardKey && <img class="rogue-hud-face" src={smallImage(artUrl(run.cardKey))} alt="" />}
        <span class="rogue-chip vigor" style={{ '--vigor': `${Math.round(100 * run.vigor / Math.max(1, run.maxVigor))}%` }}>♥ {t('lblRogueStdVigorTotal', run.vigor, run.maxVigor)}</span>
        <span class="rogue-chip coins">{t('lblWebRogueCoins', run.coins)}</span>
        <span class="rogue-chip">{t('lblWebRogueDeck', run.deckSize)}</span>
        {run.relics.length > 0 && <span class="rogue-chip relics" title={run.relics.join('\n')}>{t('lblWebRogueRelics', run.relics.length)}</span>}
      </div>
      {run.opponent && <p class="rogue-preview">{run.opponent}</p>}
      {run.floors > 0
        ? <TowerMap run={run} select={i => actions.rogueSelect(i)} />
        : <RogueMap run={run} select={i => actions.rogueSelect(i)} />}
      <div class="rogue-actions">
        <button class="primary rogue-cta" onClick={() => actions.rogueEnter()}>{run.enter}</button>
        <button disabled={!run.deck.editable} onClick={() => setEditing(true)}>{t('lblWebRogueEditDeck')}</button>
        {abandoning
          ? <span class="rogue-confirm">{t('lblRogueAbandonRunConfirm')}
              <button class="danger" onClick={() => { setAbandoning(false); actions.rogueAbandon(); }}>{t('lblRogueAbandonRun')}</button>
              <button onClick={() => setAbandoning(false)}>{t('lblCancel')}</button></span>
          : <button onClick={() => setAbandoning(true)}>{t('lblRogueAbandonRun')}</button>}
      </div>
      {run.deck.problem && <p class="rogue-deck-problem">{run.deck.problem}</p>}
      {editing && <DeckEditor deck={run.deck} actions={actions} close={() => { setEditing(false); clearPrintings(); }} />}
      {editing && printings && <ArtPicker printings={printings} actions={actions} close={clearPrintings} />}
    </div>
  );
}

/** The run's deck between battles, with the desktop editor's rules: basic lands are added and taken out freely,
 *  any other card costs a removal credit, and the last change can be undone. */
const SORT_KEY = 'rogueDeckSort';

/** The deck's cards under their headers: by cost (dearest first, as the server sends them) or by type, as NeoForge's Ascent deck view groups them. */
export function groups(cards: RogueDeckCard[], byType: boolean): [string, RogueDeckCard[]][] {
  const ordered = byType ? [...cards].sort((a, b) => a.typeOrder - b.typeOrder) : cards;
  const out: [string, RogueDeckCard[]][] = [];
  for (const card of ordered) {
    const title = byType ? card.typeGroup : card.costGroup;
    const last = out[out.length - 1];
    if (last && last[0] === title) last[1].push(card);
    else out.push([title, [card]]);
  }
  return out;
}

/** The arts a card can change to. Picking one gives all its copies that art; only the picture changes. */
function ArtPicker({ printings, actions, close }: { printings: RoguePrintings; actions: Actions; close: () => void }) {
  return (
    <div class="rogue-ask-back rogue-art-back" onClick={e => { if (e.target === e.currentTarget) close(); }}>
      <div class="rogue-ask rogue-deck" role="dialog" aria-label={t('lblRogueStdDeckArtHint')}>
        <div class="rogue-deck-cards">
          {printings.printings.map(p => (
            <button key={p.key} class={`rogue-deck-art ${p.count > 0 ? 'chosen' : ''}`} data-image={p.cardKey}
              onClick={() => { actions.rogueDeckArt(printings.card, p.key); close(); }}>
              <img src={smallImage(imageUrl(p.cardKey))} alt={p.name} loading="lazy" />
              <span>{p.name}</span>
            </button>
          ))}
        </div>
        <div class="rogue-ask-buttons">
          <button onClick={close}>{t('lblCancel')}</button>
        </div>
      </div>
    </div>
  );
}

/** One card of the editor's catalogue: how many copies are in the deck, and how many the run owns (Infinity for basic lands). */
interface Owned { card: RogueDeckCard; inDeck: number; total: number }

/** The catalogue: the run's collection, the deck's own cards (so a card all in the deck still shows) and the basic lands. */
function catalogue(deck: RogueDeckView): Owned[] {
  const inDeck = new Map(deck.cards.map(c => [c.key, c.count]));
  const out = new Map<string, Owned>();
  for (const card of deck.cards) {
    if (!card.basic) out.set(card.key, { card, inDeck: card.count, total: card.count });
  }
  for (const card of deck.collection) {
    const have = inDeck.get(card.key) ?? 0;
    out.set(card.key, { card, inDeck: have, total: have + card.count });
  }
  const list = [...out.values()];
  for (const land of deck.basics) list.push({ card: land, inDeck: land.count, total: Infinity });
  return list;
}

const CURVE_LABELS = ['0', '1', '2', '3', '4', '5', '6', '7+'];

/** The Quest deck editor of NeoForge (André, 26/12/2026): the run's collection in a grid on the left, the deck as a list on the right,
 *  with the mana curve and the deck in numbers under it. Cards move freely between the two. */
function DeckEditor({ deck, actions, close }: { deck: RogueDeckView; actions: Actions; close: () => void }) {
  const short = deck.size < deck.minimum;
  const [byType, setByType] = useState(() => localStorage.getItem(SORT_KEY) === 'type');
  const [byCost, setByCost] = useState(false);
  const [onlyOut, setOnlyOut] = useState(false);
  const [search, setSearch] = useState('');
  const [colours, setColours] = useState<ReadonlySet<string>>(new Set());
  const sortBy = (type: boolean) => {
    localStorage.setItem(SORT_KEY, type ? 'type' : 'cost');
    setByType(type);
  };
  const kept = new Map(deck.collection.map(c => [c.key, c.count]));
  const canTakeOut = (card: RogueDeckCard) => card.basic || deck.free || deck.credits > 0;
  const canPutIn = (card: RogueDeckCard) => card.basic || (kept.get(card.key) ?? 0) > 0;
  const needle = search.trim().toLowerCase();
  const shown = catalogue(deck)
    .filter(o => !onlyOut || o.total > o.inDeck)
    .filter(o => !needle || o.card.name.toLowerCase().includes(needle) || o.card.type.toLowerCase().includes(needle))
    .filter(o => colours.size === 0 || [...o.card.colors].some(c => colours.has(c)))
    .sort((a, b) => (a.card.basic ? 1 : 0) - (b.card.basic ? 1 : 0)
      || (byCost ? a.card.cmc - b.card.cmc : 0) || a.card.name.localeCompare(b.card.name));
  const highest = Math.max(1, ...deck.curve);
  const spells = deck.curve.reduce((n, c) => n + c, 0);
  return (
    <div class="rogue-ask-back rogue-neo-back">
      <div class="rogue-neo" role="dialog" aria-label={t('lblWebRogueEditDeck')}>
        <header class="rogue-neo-head">
          <div>
            <div class="rogue-neo-kicker">{t('lblRogueStdBuilderKicker')}</div>
            <h2>{deck.name || t('lblWebRogueEditDeck')}</h2>
            <div class={`rogue-neo-summary ${short ? 'warn' : ''}`}>
              {short ? t('lblRogueStdBuilderSummaryShort', deck.size, deck.minimum - deck.size, deck.minimum)
                : t('lblRogueStdBuilderSummaryOk', deck.size)}
              {!deck.free && <> · {t('lblWebRogueRemovals', deck.credits)}</>}
            </div>
          </div>
        </header>
        {deck.problem && !short && <p class="rogue-deck-problem">{deck.problem}</p>}
        <div class="rogue-neo-cols">
          <section class="rogue-neo-catalog">
            <div class="rogue-neo-bar">
              <span class="rogue-neo-caption">{t('lblRogueStdBuilderCollection')}</span>
              <span class="rogue-neo-segs">
                <button class={byCost ? '' : 'on'} onClick={() => setByCost(false)}>{t('lblRogueStdBuilderSortName')}</button>
                <button class={byCost ? 'on' : ''} onClick={() => setByCost(true)}>{t('lblRogueStdDeckSortCost')}</button>
              </span>
              <span class="rogue-neo-segs">
                <button class={onlyOut ? '' : 'on'} onClick={() => setOnlyOut(false)}>{t('lblRogueStdBuilderAll')}</button>
                <button class={onlyOut ? 'on' : ''} onClick={() => setOnlyOut(true)}>{t('lblRogueStdBuilderOut')}</button>
              </span>
            </div>
            <div class="rogue-neo-bar">
              <input class="rogue-neo-search" type="search" value={search} placeholder={t('lblRogueStdBuilderSearch')}
                onInput={e => setSearch((e.target as HTMLInputElement).value)} />
              <span class="rogue-neo-filters">
                {['W', 'U', 'B', 'R', 'G', 'C'].map(c => (
                  <button key={c} class={`rogue-neo-filter f-${c} ${colours.has(c) ? 'on' : ''}`} aria-pressed={colours.has(c)}
                    onClick={() => setColours(toggled(colours, c))} aria-label={t(COLOUR_NAMES[c])} title={t(COLOUR_NAMES[c])}><Pip letter={c} /></button>
                ))}
              </span>
            </div>
            <div class="rogue-neo-grid">
              {shown.length === 0 && <p class="rogue-deck-hint">{deck.collection.length === 0 && !needle && colours.size === 0
                ? t('lblWebRogueCollectionEmpty') : t('lblRogueStdBuilderEmpty')}</p>}
              {shown.map(o => (
                <button key={o.card.key} class={`rogue-neo-tile ${o.total <= o.inDeck ? 'spent' : ''}`}
                  data-image={o.card.cardKey} aria-label={t('lblWebRoguePutIn', o.card.name)}
                  onClick={() => canPutIn(o.card) && actions.rogueDeckEdit(o.card.key, 1)}
                  onContextMenu={e => { e.preventDefault(); if (o.inDeck > 0 && canTakeOut(o.card)) actions.rogueDeckEdit(o.card.key, -1); }}>
                  <img src={smallImage(imageUrl(o.card.cardKey))} alt={o.card.name} loading="lazy" />
                  <span class="rogue-neo-badge">{o.total === Infinity ? o.inDeck : `${o.inDeck}/${o.total}`}</span>
                </button>
              ))}
            </div>
            <div class="rogue-neo-foot">
              <span>{t('lblRogueStdBuilderCards', shown.length)}</span>
              <span>{t('lblRogueStdBuilderHint')}</span>
            </div>
          </section>
          <section class="rogue-neo-deck">
            <div class="rogue-neo-bar">
              <span class="rogue-neo-caption">{t('lblRogueStdBuilderDeck')}</span>
              <b class="rogue-neo-count">{t('lblRogueStdBuilderCards', deck.size)}</b>
            </div>
            <span class="rogue-neo-segs">
              <button class={byType ? '' : 'on'} onClick={() => sortBy(false)}>{t('lblRogueStdDeckSortCost')}</button>
              <button class={byType ? 'on' : ''} onClick={() => sortBy(true)}>{t('lblRogueStdDeckSortType')}</button>
            </span>
            <div class="rogue-neo-list">
              {groups(deck.cards, byType).map(([title, cards]) => (
                <div key={title}>
                  <h4>{title} ({cards.reduce((n, c) => n + c.count, 0)})</h4>
                  {cards.map(card => (
                    <div key={card.key} class="rogue-neo-row" data-image={card.cardKey}>
                      <span class="rogue-neo-art" style={{ backgroundImage: `url("${artUrl(card.cardKey)}")` }} />
                      <b class="rogue-neo-n">{card.count}</b>
                      <button class="rogue-neo-name" disabled={card.printings < 2}
                        aria-label={card.printings < 2 ? card.name : `${card.name}. ${t('lblRogueStdDeckArtHint')}`}
                        onClick={() => actions.rogueDeckPrintings(card.key)}>{card.name}</button>
                      <span class="rogue-neo-pips">{card.pips.map((p, i) => <Pip key={i} letter={p} />)}</span>
                      <button class="rogue-neo-step" aria-label={t('lblWebRogueTakeOut', card.name)} disabled={!canTakeOut(card)}
                        title={canTakeOut(card) ? undefined : t('lblWebRogueRemovalHint')}
                        onClick={() => actions.rogueDeckEdit(card.key, -1)}>−</button>
                      <button class="rogue-neo-step" aria-label={t('lblWebRoguePutIn', card.name)} disabled={!canPutIn(card)}
                        onClick={() => actions.rogueDeckEdit(card.key, 1)}>+</button>
                    </div>
                  ))}
                </div>
              ))}
            </div>
            <div class="rogue-neo-box">
              <div class="rogue-neo-boxtitle">{t('lblRogueStdBuilderCurve', spells)}</div>
              <div class="rogue-neo-curve">
                {deck.curve.map((n, i) => (
                  <div key={i} class="rogue-neo-slot">
                    <span>{n > 0 ? n : ''}</span>
                    <i style={{ height: `${Math.round(n / highest * 100)}%` }} />
                    <small>{CURVE_LABELS[i]}</small>
                  </div>
                ))}
              </div>
            </div>
            <div class="rogue-neo-box">
              <div class="rogue-neo-boxtitle">{t('lblRogueStdBuilderNumbers')}</div>
              <div class="rogue-neo-numbers"><div>{deck.stats}</div><div>{deck.typeLine}</div></div>
            </div>
          </section>
        </div>
        <footer class="rogue-neo-footer">
          <button title={t('lblRogueStdBuilderCompleteHint')} disabled={!deck.editable || !short}
            onClick={() => actions.rogueDeckComplete()}>{t('lblRogueStdBuilderComplete')}</button>
          <button disabled={!deck.canUndo} onClick={() => actions.rogueDeckUndo()}>{t('lblRogueStdBuilderUndo')}</button>
          <button class="primary" onClick={close}>{t('lblRogueStdBuilderDone')}</button>
        </footer>
      </div>
    </div>
  );
}

/** The map, from the first row at the top. Each node sits in its row by column, and lines lead to the nodes it reaches. */
function RogueMap({ run, select }: { run: RogueRunView; select: (index: number) => void }) {
  const rows = new Map<number, RogueNodeView[]>();
  for (const node of run.nodes) {
    const list = rows.get(node.row) ?? [];
    list.push(node);
    rows.set(node.row, list);
  }
  const rowCount = Math.max(0, ...run.nodes.map(n => n.row)) + 1;
  const place = new Map<number, { x: number; y: number }>();
  for (const [row, list] of rows) {
    list.sort((a, b) => a.column - b.column);
    list.forEach((node, i) => place.set(node.index, { x: (i + 0.5) / list.length * 100, y: row * ROW_HEIGHT + ROW_HEIGHT / 2 }));
  }
  const current = run.nodes[run.current];
  const height = rowCount * ROW_HEIGHT;
  // The map opens on the current row
  useEffect(() => {
    document.querySelector('.rogue-node.current')?.scrollIntoView({ block: 'center', behavior: 'smooth' });
  }, [run.current]);
  return (
    <div class="rogue-map" style={{ height: `${height}px` }}>
      <svg class="rogue-lines" viewBox={`0 0 100 ${height}`} preserveAspectRatio="none">
        {run.nodes.flatMap(node => node.next.map(to => {
          const a = place.get(node.index);
          const b = place.get(to);
          if (!a || !b) return null;
          const lit = node.index === run.current || (current && node.row < current.row && node.done);
          return <line key={`${node.index}-${to}`} x1={a.x} y1={a.y} x2={b.x} y2={b.y} class={lit ? 'lit' : ''} vector-effect="non-scaling-stroke" />;
        }))}
      </svg>
      {run.nodes.map(node => {
        const at = place.get(node.index)!;
        const isCurrent = node.index === run.current;
        const canPick = run.selectable.includes(node.index) && !isCurrent;
        const cls = ['rogue-node', node.kind, node.done ? 'done' : '', isCurrent ? 'current' : '', canPick ? 'pickable' : '', node.hidden ? 'hidden' : ''].join(' ');
        return (
          <button key={node.index} class={cls} style={{ left: `${at.x}%`, top: `${at.y}px` }} disabled={!canPick}
            onClick={() => canPick && select(node.index)} title={node.name}>
            {node.cardKey && !node.hidden
              ? <span class="rogue-node-art" style={{ backgroundImage: `url("${artUrl(node.cardKey)}")` }} />
              : <span class="rogue-node-icon">{node.hidden ? '?' : ICONS[node.kind] ?? '•'}</span>}
            <span class="rogue-node-name">{node.hidden ? '???' : node.name || t(KIND_NAMES[node.kind] ?? 'lblWebRogueBattle')}</span>
            {node.colors.length > 0 && (
              <span class="rogue-node-colors" title={t('lblWebRogueOpponentColors')}>
                {node.colors.map(c => <Pip key={c} letter={c} />)}
              </span>
            )}
            {node.life > 0 && <span class="rogue-node-life">♥ {node.life}</span>}
          </button>
        );
      })}
    </div>
  );
}

const TOWER_COLUMNS = 7;
const TOWER_COLUMN = 156;
const TOWER_ROW = 140;
const TOWER_LANDING = 84;
const TOWER_SIDE = 60;
const TOWER_TOP = 40;
/** Below this scale a stop's name is too small to read, so its icon takes the room. */
const TOWER_ICONS_ONLY = 0.6;

/**
 * The Rogue Planeswalker tower (decided 26/12/2026): climbed from the bottom of the page to the top, one floor per row and
 * one place per column, with a faint band behind each act and a stone landing at its foot, as in the desktop version.
 */
function TowerMap({ run, select }: { run: RogueRunView; select: (index: number) => void }) {
  const floors = run.floors;
  const lastRow = Math.max(0, ...run.nodes.map(n => n.row));
  const lastAct = Math.floor(lastRow / floors);
  const centerY = (row: number) => TOWER_TOP + (lastRow - row) * TOWER_ROW + (lastAct - Math.floor(row / floors)) * TOWER_LANDING
    + TOWER_ROW / 2;
  const width = TOWER_COLUMNS * TOWER_COLUMN + 2 * TOWER_SIDE;
  const height = centerY(0) + TOWER_ROW / 2 + TOWER_LANDING;
  const at = (node: RogueNodeView) => ({ x: TOWER_SIDE + node.column * TOWER_COLUMN + TOWER_COLUMN / 2, y: centerY(node.row) });
  const tower = useRef<HTMLDivElement>(null);
  const [scale, setScale] = useState(1);
  // A window narrower than the tower, such as a phone's, shows it smaller so that every path is in sight
  useLayoutEffect(() => {
    const fit = () => setScale(Math.min(1, (tower.current?.parentElement?.clientWidth ?? width) / width));
    fit();
    window.addEventListener('resize', fit);
    return () => window.removeEventListener('resize', fit);
  }, [width]);
  const rowSize = new Map<number, number>();
  for (const node of run.nodes) rowSize.set(node.row, (rowSize.get(node.row) ?? 0) + 1);
  // The climb opens on the stop ahead
  useEffect(() => {
    document.querySelector('.rogue-tower-card.current')?.scrollIntoView({ block: 'center', behavior: scale < 1 ? 'auto' : 'smooth' });
  }, [run.current, scale]);
  const acts = Array.from({ length: lastAct + 1 }, (_, act) => act);
  return (
    <div ref={tower} class={scale < TOWER_ICONS_ONLY ? 'rogue-tower icons-only' : 'rogue-tower'}
      style={{ width: `${width}px`, height: `${height}px`, zoom: scale }}>
      {acts.map(act => {
        const top = centerY(Math.min(lastRow, act * floors + floors - 1)) - TOWER_ROW / 2 - 10;
        const bottom = centerY(act * floors) + TOWER_ROW / 2 + TOWER_LANDING - 6;
        return <div key={`band-${act}`} class="rogue-tower-act" style={{ top: `${top}px`, height: `${bottom - top}px` }} />;
      })}
      {acts.map(act => (
        <div key={act} class="rogue-tower-landing" style={{ top: `${centerY(act * floors) + TOWER_ROW / 2 + 22}px` }}>
          <span>{t('lblRogueStdActLabel', act + 1)}</span>
        </div>
      ))}
      <svg class="rogue-lines" viewBox={`0 0 ${width} ${height}`}>
        {run.nodes.flatMap(node => {
          // the boss leads to the whole floor above it: the landing says so, without lines across the act's name
          if (rowSize.get(node.row) === 1 && node.row % floors === floors - 1) return [];
          return node.next.map(to => {
            const target = run.nodes[to];
            if (!target) return null;
            const a = at(node);
            const b = at(target);
            const walked = node.done && target.done;
            const ahead = node.index === run.current && node.done;
            return <line key={`${node.index}-${to}`} x1={a.x} y1={a.y} x2={b.x} y2={b.y}
              class={ahead ? 'ahead' : walked ? 'lit' : 'dim'} />;
          });
        })}
      </svg>
      {run.nodes.map(node => {
        const p = at(node);
        const isCurrent = node.index === run.current;
        const canPick = run.selectable.includes(node.index) && !isCurrent;
        const cls = ['rogue-node', 'rogue-tower-card', node.kind, node.done ? 'done' : '', isCurrent ? 'current' : '',
          canPick ? 'pickable' : ''].join(' ');
        // the tower names only the kind of each stop: who waits in a battle shows when it starts (André, 26/12/2026)
        const name = t(TOWER_KINDS[node.kind] ?? 'lblRogueStdTowerKindBattle');
        const tip = [name, node.life > 0 ? t('lblRogueStdTowerLife', node.life) : ''].filter(Boolean).join(' · ');
        return (
          <button key={node.index} class={cls} style={{ left: `${p.x}px`, top: `${p.y}px` }} disabled={!canPick}
            onClick={() => canPick && select(node.index)} title={tip}>
            <span class="rogue-node-icon">{ICONS[node.kind] ?? '•'}</span>
            {node.done && <span class="rogue-tower-check">✓</span>}
            <span class="rogue-node-name">{name}</span>
            {node.life > 0 && <span class="rogue-node-life">♥ {node.life}</span>}
          </button>
        );
      })}
    </div>
  );
}

const TOWER_KINDS: Record<string, 'lblRogueStdTowerKindBattle' | 'lblRogueStdTowerKindElite' | 'lblRogueStdTowerKindBoss'
  | 'lblRogueStdTowerKindEvent' | 'lblRogueStdTowerKindShop' | 'lblRogueStdTowerKindRest' | 'lblRogueStdTowerKindTreasure'> = {
  battle: 'lblRogueStdTowerKindBattle', elite: 'lblRogueStdTowerKindElite', boss: 'lblRogueStdTowerKindBoss',
  event: 'lblRogueStdTowerKindEvent', shop: 'lblRogueStdTowerKindShop', sanctum: 'lblRogueStdTowerKindRest',
  chest: 'lblRogueStdTowerKindTreasure',
};

const ICONS: Record<string, string> = { shop: '⚖', chest: '⛁', event: '✦', sanctum: '✚', battle: '⚔', elite: '★', boss: '♛' };
const KIND_NAMES: Record<string, 'lblWebRogueBattle' | 'lblWebRogueElite' | 'lblWebRogueBoss'> = {
  battle: 'lblWebRogueBattle', elite: 'lblWebRogueElite', boss: 'lblWebRogueBoss',
};

/** The run's open question: a choice of options or cards, the shop, or a notice. It shows over any page, the match included. */
export function RogueAskDialog({ ask, actions }: { ask: RogueAsk; actions: Actions }) {
  const [picked, setPicked] = useState<number[]>([]);
  useEffect(() => setPicked([]), [ask.id]);
  const answer = (picks: number[], reroll = false, skip = false) => actions.rogueAnswer(ask.id, picks, reroll, skip);
  const shop = ask.kind === 'shop';
  const info = ask.kind === 'info';
  // One pick answers at once. Several picks, and the shop, are confirmed with a button
  const single = !shop && !info && ask.max === 1;
  const spent = picked.reduce((sum, i) => sum + (ask.options[i]?.price ?? 0), 0);
  const toggle = (i: number) => {
    const option = ask.options[i];
    if (!option?.enabled || info) return;
    if (single) {
      answer([i]);
      return;
    }
    setPicked(now => {
      if (now.includes(i)) return now.filter(x => x !== i);
      if (shop && spent + option.price > ask.coins) return now;
      return now.length < ask.max ? [...now, i] : now;
    });
  };
  const ready = shop || (picked.length >= ask.min && picked.length <= ask.max);
  return (
    <div class="rogue-ask-back">
      <div class={`rogue-ask ${ask.kind}`} role="dialog" aria-label={ask.title}>
        <h2>{ask.title}</h2>
        {ask.text && <p class="rogue-ask-text"><SymbolText text={ask.text} /></p>}
        {shop && <p class="rogue-ask-coins">{t('lblWebRogueCoins', ask.coins - spent)}</p>}
        <div class={ask.options.some(o => o.cardKey) ? 'rogue-options cards' : 'rogue-options'}>
          {ask.options.map((option, i) => (
            <Option key={`${ask.id}-${i}`} option={option} picked={picked.includes(i)} plain={info} onClick={() => toggle(i)} />
          ))}
        </div>
        <div class="rogue-ask-buttons">
          {ask.reroll && <button disabled={!ask.rerollEnabled} onClick={() => answer([], true)}>{ask.reroll}</button>}
          {ask.skip && <button class={info ? 'primary' : ''} onClick={() => answer([], false, true)}>{ask.skip}</button>}
          {!single && !info && (
            <button class="primary" disabled={!ready} onClick={() => answer(picked)}>
              {shop ? t('lblWebRogueBuy', spent) : t('lblWebRogueConfirm')}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

function Option({ option, picked, plain, onClick }: { option: RogueOption; picked: boolean; plain: boolean; onClick: () => void }) {
  const cls = ['rogue-option', picked ? 'picked' : '', option.enabled ? '' : 'off', plain ? 'plain' : ''].join(' ');
  return (
    <button class={cls} onClick={onClick} aria-disabled={!option.enabled && !plain} data-image={option.cardKey ?? undefined}>
      {option.cardKey && <img src={smallImage(imageUrl(option.cardKey))} alt={option.label} loading="lazy" />}
      <span class="rogue-option-label">{option.label}</span>
      {option.lines ? (
        <ul class="rogue-summary">
          {option.lines.map((line, i) => (
            <li key={i}>
              {line.icon ? <img src={skinIconUrl(line.icon)} alt="" aria-hidden="true" /> : <span class="rogue-summary-dot" />}
              <span>
                <span class="rogue-summary-text"><SymbolText text={line.text} /></span>
                {line.detail && <span class="rogue-summary-detail"><SymbolText text={line.detail} /></span>}
              </span>
            </li>
          ))}
        </ul>
      ) : option.text && <span class="rogue-option-text"><SymbolText text={option.text} /></span>}
      {option.price > 0 && <span class="rogue-option-price">{t('lblWebRogueCoins', option.price)}</span>}
      {!option.enabled && option.reason && <span class="rogue-option-reason"><SymbolText text={option.reason} /></span>}
    </button>
  );
}
