// The cards still in your library, after NeoForge's RemainingCards (GPLv3). The list is by type and name, and holds no card's key or
// place, so it tells the player what is left and never what comes next

import { deref, isLocal, stateOf, zone, type Model } from '../model';
import { imageUrl, noImageOnError, setImage, smallImage } from '../images';
import { hoverable, inspectCard } from '../preview';
import { longPress } from '../press';
import { q, make } from '../dom';
import { reconcile } from './reconcile';
import type { CardStateView, CardView, PlayerView } from '../protocol';
import { t, type TextKey } from '../text';

export interface RestCard { name: string; count: number; image: string }
export interface RestGroup { title: TextKey; count: number; cards: RestCard[] }

/** A land creature is a land here, because a player counts the lands left. */
const GROUPS: [RegExp, TextKey][] = [[/\bLand\b/, 'lblLands'], [/\bCreature\b/, 'lblCreatures'], [/\bPlaneswalker\b/, 'lblPlaneswalkers'],
  [/\bInstant\b/, 'lblInstants'], [/\bSorcery\b/, 'lblSorceries'], [/\bArtifact\b/, 'lblArtifacts'], [/\bEnchantment\b/, 'lblEnchantments'], [/^/, 'lblOther']];
const ORDER: TextKey[] = ['lblCreatures', 'lblPlaneswalkers', 'lblInstants', 'lblSorceries', 'lblArtifacts', 'lblEnchantments', 'lblOther', 'lblLands'];

/** Your cards exiled face down that you may not look at. Without them in the list, the player could work out which ones they are. */
export const hiddenInExile = (model: Model, player: PlayerView | undefined): CardView[] =>
  zone(model, player, 'Exile').filter(c => c.Facedown && !model.visible.has(c.$key));

/** What is left of a player's library besides the cards they can already see in it. */
export function remaining(model: Model, player: PlayerView): RestGroup[] {
  const states: Partial<CardStateView>[] = [
    ...zone(model, player, 'Library').filter(c => !model.visible.has(c.$key)).map(c => stateOf(model, c)),
    ...hiddenInExile(model, player).map(c => (deref(model, c.AlternateState) ?? {}) as Partial<CardStateView>),
  ];
  const groups = new Map<TextKey, Map<string, RestCard>>();
  for (const state of states) {
    const name = state.Name ?? '';
    if (!name) continue;
    const title = (GROUPS.find(([type]) => type.test(state.Type ?? '')) ?? GROUPS[GROUPS.length - 1])[1];
    const cards = groups.get(title) ?? new Map<string, RestCard>();
    groups.set(title, cards);
    const same = cards.get(name);
    const image = state.ImageKey ?? '';
    // Copies can have different art. The same one is always shown, so the picture never changes with the order of the library
    cards.set(name, { name, count: (same?.count ?? 0) + 1, image: !same || image < same.image ? image : same.image });
  }
  return ORDER.filter(title => groups.has(title)).map(title => {
    const cards = [...groups.get(title)!.values()].sort((a, b) => a.name.localeCompare(b.name));
    return { title, cards, count: cards.reduce((n, c) => n + c.count, 0) };
  });
}

/** Draws the list, each group under its title. */
export function renderRest(root: HTMLElement, groups: RestGroup[]): void {
  reconcile(root, groups, g => g.title, () => {
    const el = make('section', 'rest-group');
    el.innerHTML = '<h4></h4><div class="rest-cards"></div>';
    return el;
  }, (el, g) => {
    q(el, 'h4').textContent = `${t(g.title)} · ${g.count}`;
    reconcile(q(el, '.rest-cards'), g.cards, c => c.name, () => {
      const card = make('div', 'card rest');
      card.innerHTML = '<img alt="" draggable="false"><div class="frame"><b class="name"></b></div><span class="rest-count"></span>';
      noImageOnError(card, q<HTMLImageElement>(card, 'img'));
      hoverable(card);
      card.addEventListener('pointerdown', e => longPress(e, () => inspectCard(card)));
      return card;
    }, (card, c) => {
      const src = c.image ? imageUrl(c.image) : '';
      setImage(q<HTMLImageElement>(card, 'img'), smallImage(src));
      card.classList.toggle('noimg', !src);
      card.dataset.zoom = src;
      q(card, '.name').textContent = c.name;
      q<HTMLImageElement>(card, 'img').alt = c.name;
      const count = q(card, '.rest-count');
      count.textContent = `×${c.count}`;
      count.hidden = c.count === 1;
    });
  });
}

/** Whether a zone window shows this list: your own library, opened to look at it. */
export const showsRest = (model: Model, player: PlayerView | undefined, zoneName: string, forced: boolean): boolean =>
  !forced && zoneName === 'Library' && !!player && !model.spectating && isLocal(model, player);
