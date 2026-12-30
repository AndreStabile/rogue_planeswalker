// The character choice drawn like a fighting game's select screen (27/12/2026): the picked character fills one side, its sheet the
// other, and the roster runs along the bottom under a cursor. It is compared with the plain cards, which rogue.tsx draws

import { useEffect, useRef, useState } from 'preact/hooks';
import { imageUrl, smallImage } from '../images';
import { hoverCard } from '../preview';
import { Pips, SymbolText } from '../symbols';
import type { RogueCharacter, RogueLocked } from '../protocol';
import { t } from '../text';
import { isPortrait } from '../form';

/** One place on the roster: a character a run can start with, or a planeswalker still to be freed, which has no character. */
export interface Slot {
  who: string;
  name: string;
  art: string;
  credit?: string;
  /** The light behind it takes its first color. The own path has none, and gets the lantern's teal. */
  aura: string;
  colors: string;
  /** Where the picture's subject stands, in percent from its left edge. The five first characters have theirs in the style sheet. */
  focus?: number;
  /** The card shown while the mouse rests on it. */
  zoom?: string;
  character?: RogueCharacter;
  /** Its past, and why it climbs the tower. */
  story?: string;
  motive?: string;
  /** What frees a planeswalker that is still locked. */
  unlock?: string;
  /** open: its challenge can be done now. duel: it waits on the map. closed: its turn has not come. */
  state?: string;
}

/** The characters first, then the planeswalkers still locked. A pick is an index into this list. */
export function slotsOf(characters: RogueCharacter[], locked: RogueLocked[]): Slot[] {
  return [
    ...characters.map((c): Slot => ({
      who: c.fighter.who, name: c.name, art: c.art ?? (c.cardKey ? imageUrl(c.cardKey) : ''), credit: c.artCredit, aura: c.fighter.colors[0] ?? 'own',
      colors: c.fighter.colors, focus: c.focus, zoom: c.ownPath ? undefined : c.cardKey || undefined, character: c, story: c.fighter.story, motive: c.fighter.motive,
    })),
    ...locked.map((l): Slot => ({
      who: l.who, name: l.name, art: l.art ?? imageUrl(l.cardKey), credit: l.artCredit, aura: l.colors[0] ?? 'own', colors: l.colors, focus: l.focus, zoom: l.cardKey, story: l.story, motive: l.motive, unlock: l.unlock, state: l.state,
    })),
  ];
}

const calm = (): boolean => matchMedia('(prefers-reduced-motion: reduce)').matches;
const focusOf = (s: Slot) => (s.focus === undefined ? undefined : { '--face': `${s.focus}% 18%` });

/** Draws a character by lot: the cursor runs over the planeswalkers and stops on one of them. The own path is not drawn, because it asks for a theme. */
function useDraw(slots: Slot[], pick: (index: number) => void): { drawing: boolean; random: () => void } {
  const timer = useRef(0);
  const [drawing, setDrawing] = useState(false);
  useEffect(() => () => clearTimeout(timer.current), []);
  const random = () => {
    const pool = slots.flatMap((s, i) => (s.character && !s.character.ownPath ? [i] : []));
    if (drawing || !pool.length) return;
    const last = Math.floor(Math.random() * pool.length);
    if (calm()) { pick(pool[last]); return; }
    setDrawing(true);
    // As long with 52 planeswalkers as with the first five: about a second and a half
    let left = Math.min(pool.length * 2, 14) + last % 5;
    const step = () => {
      pick(pool[(last + pool.length * 3 - left) % pool.length]);
      if (left-- > 0) timer.current = window.setTimeout(step, left < 4 ? 170 : 70);
      else setDrawing(false);
    };
    step();
  };
  return { drawing, random };
}

export function Fighters({ slots, picked, pick, confirm }: { slots: Slot[]; picked: number; pick: (index: number) => void; confirm: () => void }) {
  const stage = useRef<HTMLDivElement>(null);
  const { drawing, random } = useDraw(slots, pick);
  const chosen = slots[picked];
  const tiles = () => [...(stage.current?.querySelectorAll<HTMLButtonElement>('[data-slot]') ?? [])];
  const focus = (index: number) => tiles().find(x => x.dataset.slot === String(index))?.focus({ preventScroll: true });
  // The keyboard works from the start, as on an arcade cabinet
  useEffect(() => { if (!drawing) focus(picked); }, [drawing]);
  // On a phone the roster scrolls sideways, and the picked one stays in sight
  useEffect(() => {
    const roster = stage.current?.querySelector<HTMLElement>('.fight-roster');
    const at = roster?.querySelector<HTMLElement>(`[data-slot="${picked}"]`);
    if (roster && at && roster.scrollWidth > roster.clientWidth) roster.scrollTo({ left: at.offsetLeft - (roster.clientWidth - at.offsetWidth) / 2, behavior: calm() ? 'auto' : 'smooth' });
  }, [picked]);

  const onKey = (e: KeyboardEvent) => {
    if (drawing || !e.key.startsWith('Arrow')) return;
    e.preventDefault();
    // The mouse may still rest on the last clicked character, whose card would cover the new one
    hoverCard(null);
    const next = e.key === 'ArrowRight' ? (picked + 1) % slots.length
      : e.key === 'ArrowLeft' ? (picked - 1 + slots.length) % slots.length
        : rowAway(tiles(), picked, e.key === 'ArrowDown' ? 1 : -1);
    pick(next);
    focus(next);
  };
  // Enter on the picked character starts, like the confirm button of a cabinet. A click only picks
  const onTileKey = (e: KeyboardEvent, index: number) => {
    if (e.key !== 'Enter' || index !== picked || drawing) return;
    e.preventDefault();
    if (chosen.character) confirm();
  };
  const tile = (s: Slot, i: number) => (
    <button key={i} data-slot={i} class={`fight-tile${s.character ? '' : ` locked ${s.state}`}${i === picked ? ' picked' : ''}`} data-who={s.who} data-aura={s.aura}
      style={focusOf(s)} disabled={drawing} aria-pressed={i === picked} aria-label={s.character ? s.name : `${s.name}. ${t('lblWebRogueLocked')}`}
      onClick={() => pick(i)} onKeyDown={e => onTileKey(e, i)} data-image={s.zoom}>
      <span class="fight-face"><img src={s.art} alt="" loading="lazy" /></span>
      {(s.state === 'open' || s.state === 'duel') && <span class="fight-badge" aria-hidden="true">{s.state === 'duel' ? '⚔' : '!'}</span>}
    </button>
  );

  if (!chosen) return null;
  return (
    <div class={chosen.character ? 'fight' : 'fight no-deck'} data-aura={chosen.aura} onKeyDown={onKey} ref={stage}>
      <img key={`back${picked}`} class="fight-back" src={chosen.art} alt="" />
      <div class="fight-hero" data-who={chosen.who} style={focusOf(chosen)}>
        <img key={picked} src={chosen.art} alt="" />
      </div>
      <div class={chosen.who.length > 9 ? 'fight-name long' : 'fight-name'} key={`name${picked}`} aria-live="polite">
        <strong>{chosen.who}</strong>
        <span>{chosen.name}</span>
      </div>
      {chosen.character ? <Sheet character={chosen.character} confirm={confirm} busy={drawing} /> : <Locked slot={chosen} />}
      <div class="fight-roster">
        {slots.map(tile)}
        <button class="fight-tile random" disabled={drawing} onClick={random} aria-label={t('lblWebRogueFightRandom')} title={t('lblWebRogueFightRandom')}>
          <span class="fight-face" aria-hidden="true">?</span>
        </button>
      </div>
      <div class="fight-foot">
        <span class="fight-keys">{t('lblWebRogueFightKeys')}</span>
        {chosen.credit && <span class="rogue-credit">{chosen.credit}</span>}
      </div>
    </div>
  );
}

/** The place one row up or down that stands closest under or over the picked one, or the same place at an edge. */
function rowAway(tiles: HTMLElement[], from: number, down: 1 | -1): number {
  const mid = (x: HTMLElement) => { const r = x.getBoundingClientRect(); return { x: r.left + r.width / 2, y: r.top + r.height / 2 }; };
  const here = tiles.find(x => x.dataset.slot === String(from));
  if (!here) return from;
  const at = mid(here);
  let best = from;
  let least = Infinity;
  for (const other of tiles) {
    const o = mid(other);
    const dy = (o.y - at.y) * down;
    // The picked tile stands a little higher than its row, so a few pixels are not another row
    if (dy < 20) continue;
    const far = dy * 4 + Math.abs(o.x - at.x);
    if (far < least) { least = far; best = Number(other.dataset.slot); }
  }
  return best;
}

/** The character's past, and the one fate it climbs the tower to change (30/12/2026). */
function Story({ story, motive }: { story?: string; motive?: string }) {
  if (!story) return null;
  return (
    <div class="fight-story">
      <p>{story}</p>
      {motive && <p class="fight-why"><small>{t('lblRogueStdWhy')}</small>{motive}</p>}
    </div>
  );
}

/** What the sheet says of a planeswalker still to be freed. */
function Locked({ slot }: { slot: Slot }) {
  return (
    <div class="fight-sheet">
      {slot.colors && <div class="fight-tags"><span class="fight-pips"><Pips colors={slot.colors} /></span></div>}
      <strong class="fight-soon">{t('lblWebRogueLocked')}</strong>
      {slot.unlock?.split('\n').map((line, i) => <p key={i} class={i === 0 ? 'fight-pitch' : 'fight-other'}>{line}</p>)}
      <Story story={slot.story} motive={slot.motive} />
    </div>
  );
}

/** The picked character's sheet. Its bars are counts of the real starting deck, not made-up power levels. */
function Sheet({ character, confirm, busy }: { character: RogueCharacter; confirm: () => void; busy: boolean }) {
  const f = character.fighter;
  // The summary's last line gives the starting Vigor and coins. The rest of it has its own places here
  const start = character.summary.split('\n').pop();
  return (
    <div class="fight-sheet">
      <Details character={character} />
      {isPortrait() && <p class="fight-start">{start}</p>}
      <div class="fight-go">
        <button class="primary rogue-cta" disabled={busy} onClick={confirm}>{t('lblWebRogueStart')}</button>
        <span>{!isPortrait() && <>{start}<br /></>}{t('lblWebRogueFightRecord', f.runs, f.wins)}</span>
      </div>
    </div>
  );
}

/** How a character plays: colors and themes, the deck in numbers and the starting relic. */
function Details({ character }: { character: RogueCharacter }) {
  const f = character.fighter;
  const cards = f.creatures + f.spells;
  const cost = f.averageCost / 10;
  return (
    <>
      <div class="fight-tags">
        {f.colors && <span class="fight-pips"><Pips colors={f.colors} /></span>}
        {f.themes?.split(',').map(x => <span key={x} class="fight-theme">{x.trim()}</span>)}
      </div>
      <Story story={f.story} motive={f.motive} />
      <p class={f.story ? 'fight-pitch how' : 'fight-pitch'}>{f.story && <small>{t('lblRogueStdHow')}</small>}{f.pitch}</p>
      {cards > 0
        ? <div class="fight-bars">
          <Bar label={t('lblWebRogueFightCreatures')} value={f.creatures} text={`${f.creatures}`} max={cards} />
          <Bar label={t('lblWebRogueFightSpells')} value={f.spells} text={`${f.spells}`} max={cards} />
          <Bar label={t('lblWebRogueFightCost')} value={cost} text={cost.toLocaleString(document.documentElement.lang || undefined, { minimumFractionDigits: 1 })} max={5} />
        </div>
        : <p class="fight-own">{t('lblWebRogueFightOwnDeck')}</p>}
      <div class="fight-relic" data-image={f.relicKey ?? undefined}>
        {f.relicKey ? <img src={smallImage(imageUrl(f.relicKey))} alt="" /> : <span class="fight-relic-none">?</span>}
        <div>
          <small>{t('lblWebRogueFightRelic')}</small>
          <strong>{f.relic ?? t('lblWebRogueFightRelicRandom')}</strong>
          {f.relicText && <span><SymbolText text={f.relicText} /></span>}
        </div>
      </div>
    </>
  );
}

/** The planeswalker a won duel has just freed (28/12/2026): its art and its sheet, as the choice will show it from now on. */
export function Freed({ title, text, character, button, close }: { title: string; text: string; character: RogueCharacter; button: string; close: () => void }) {
  const slot = slotsOf([character], [])[0];
  const go = useRef<HTMLButtonElement>(null);
  useEffect(() => go.current?.focus({ preventScroll: true }), []);
  const [meaning, count] = text.split('\n');
  return (
    <div class="rogue-ask-back">
      <div class="fight freed" data-aura={slot.aura} role="dialog" aria-label={`${title} ${slot.name}`}>
        <img class="fight-back" src={slot.art} alt="" />
        <div class="fight-hero" data-who={slot.who} style={character.height === undefined ? focusOf(slot) : { '--face': `50% ${character.height}%` }}>
          <img src={slot.art} alt="" />
        </div>
        <div class={slot.who.length > 9 ? 'fight-name long' : 'fight-name'}>
          <strong>{slot.who}</strong>
          <span>{slot.name}</span>
        </div>
        <div class="fight-sheet">
          <strong class="fight-soon">{title}</strong>
          <Details character={character} />
          {slot.zoom && (
            <div class="fight-relic" data-image={slot.zoom}>
              <img src={smallImage(imageUrl(slot.zoom))} alt="" />
              <div>
                <small>{t('lblWebRogueFightCard')}</small>
                <strong>{slot.name}</strong>
              </div>
            </div>
          )}
          <p class="fight-start">{meaning}</p>
          <div class="fight-go">
            <button class="primary rogue-cta" ref={go} onClick={close}>{button}</button>
            <span>{count}</span>
          </div>
        </div>
        {slot.credit && <div class="fight-foot"><span class="rogue-credit">{slot.credit}</span></div>}
      </div>
    </div>
  );
}

function Bar({ label, value, text, max }: { label: string; value: number; text: string; max: number }) {
  const full = Math.max(0, Math.min(100, Math.round(100 * value / Math.max(1, max))));
  return (
    <div class="fight-bar">
      <span>{label}</span>
      <i style={{ '--full': `${full}%` }} />
      <b>{text}</b>
    </div>
  );
}
