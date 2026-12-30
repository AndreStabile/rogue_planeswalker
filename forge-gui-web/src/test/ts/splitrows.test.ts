import { describe, expect, it } from 'vitest';
import { splitRows, type SplitRoom } from '../../main/ts/match/splitrows';

const PHONE: SplitRoom = { most: 180, least: 64, scrolled: 80, target: 104, gap: 12, below: 81 };
const DESK: SplitRoom = { most: 202, least: 96, scrolled: 96, target: 112, gap: 26, below: 88, beside: card => card * 1.3 + 90 };
// The room between the title and the answers, from a small phone and a small laptop to a large screen
const PHONES = [[296, 380], [336, 400], [336, 560], [388, 650]];
const DESKS = [[944, 560], [1080, 740], [1500, 900]];

describe('targets of a split', () => {
  it('never leave their room, however many there are', () => {
    for (const [rooms, room] of [[PHONES, PHONE], [DESKS, DESK]] as const) {
      for (const [width, height] of rooms) {
        for (let count = 1; count <= 30; count++) {
          const { card, columns, height: used, scrolls } = splitRows(count, width, height, room);
          const where = `${count} targets in ${width} by ${height}`;
          expect((room.beside?.(card) ?? 0) + columns * (Math.max(card, room.target) + room.gap) - room.gap, where).toBeLessThanOrEqual(width);
          expect(used, where).toBeLessThanOrEqual(height);
          if (!scrolls) expect(Math.ceil(count / columns), where).toBeLessThanOrEqual(3);
        }
      }
    }
  });

  it('show an attacker, a player and two blockers on a phone without scrolling', () => {
    expect(splitRows(3, 336, 560, PHONE)).toMatchObject({ columns: 2, scrolls: false });
  });

  it('show a player and eight blockers on a common phone without scrolling', () => {
    expect(splitRows(9, 336, 560, PHONE)).toMatchObject({ columns: 3, scrolls: false });
  });

  it('scroll only once the smallest cards do not fit', () => {
    expect(splitRows(9, 388, 650, PHONE)).toMatchObject({ columns: 3, scrolls: false });
    expect(splitRows(10, 388, 650, PHONE)).toMatchObject({ columns: 3, scrolls: true });
  });

  it('even out the rows that all show', () => {
    expect(splitRows(4, 336, 560, PHONE)).toMatchObject({ columns: 2, scrolls: false });
  });
});
