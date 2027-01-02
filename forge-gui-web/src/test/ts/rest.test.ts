import { describe, expect, it } from 'vitest';
import { createModel, type Model } from '../../main/ts/model';
import { remaining, showsRest } from '../../main/ts/match/rest';
import type { PlayerView } from '../../main/ts/protocol';

/** A player whose library holds the named cards in this order. type is read after the slash. */
function table(library: string[], over: { visible?: number[]; exile?: string[] } = {}): { model: Model; me: PlayerView } {
  const model = createModel();
  const put = (names: string[], from: number, faceDown: boolean) => names.map((text, i) => {
    const [Name, Type] = text.split('/');
    const key = from + i * 10;
    model.objects.set(key + 1, { $key: key + 1, Name, Type, ImageKey: `c:${Name}|SET${i}` } as never);
    model.objects.set(key + 2, { $key: key + 2, Type: 'Creature' } as never);
    model.objects.set(key, { $key: key, Facedown: faceDown || undefined, CurrentState: { ref: key + (faceDown ? 2 : 1) },
      AlternateState: faceDown ? { ref: key + 1 } : undefined } as never);
    return { ref: key };
  });
  const me = { $key: 5, Library: put(library, 100, false), Exile: put(over.exile ?? [], 5000, true) } as unknown as PlayerView;
  model.objects.set(5, me as never);
  model.localPlayers = [5];
  model.visible = new Set(over.visible ?? []);
  return { model, me };
}

const CARDS = ['Forest/Basic Land - Forest', 'Shock/Instant', 'Llanowar Elves/Creature - Elf Druid', 'Forest/Basic Land - Forest', 'Dryad Arbor/Land Creature', 'Ajani/Legendary Planeswalker'];

describe('what is left in the library', () => {
  it('is the same list whatever the order of the library', () => {
    const list = (cards: string[]) => { const { model, me } = table(cards); return remaining(model, me).map(g => [g.title, g.count, g.cards.map(c => [c.name, c.count])]); };
    const expected = [['lblCreatures', 1, [['Llanowar Elves', 1]]], ['lblPlaneswalkers', 1, [['Ajani', 1]]], ['lblInstants', 1, [['Shock', 1]]], ['lblLands', 3, [['Dryad Arbor', 1], ['Forest', 2]]]];
    expect(list(CARDS)).toEqual(expected);
    expect(list([...CARDS].reverse())).toEqual(expected);
  });

  it('gives copies with different art the same picture in any order, and no key of a card', () => {
    const { model, me } = table(CARDS);
    const swapped = table(CARDS);
    (swapped.me.Library as unknown[]).reverse();
    expect(remaining(swapped.model, swapped.me)).toEqual(remaining(model, me));
    expect(JSON.stringify(remaining(model, me))).not.toMatch(/key|ref/);
  });

  it('leaves out a top card already in sight, which the window shows by itself', () => {
    const { model, me } = table(CARDS, { visible: [110] });
    expect(remaining(model, me).flatMap(g => g.cards.map(c => c.name))).not.toContain('Shock');
  });

  it('counts a card exiled face down that its owner may not see, so its absence gives nothing away', () => {
    const { model, me } = table(['Shock/Instant'], { exile: ['Opt/Instant'] });
    expect(remaining(model, me)).toMatchObject([{ title: 'lblInstants', count: 2 }]);
  });

  it("shows only for your own library, opened by you", () => {
    const { model, me } = table(CARDS);
    expect(showsRest(model, me, 'Library', false)).toBe(true);
    expect(showsRest(model, me, 'Library', true)).toBe(false);
    expect(showsRest(model, { $key: 9 } as PlayerView, 'Library', false)).toBe(false);
  });
});
