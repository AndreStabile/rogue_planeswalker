import { describe, expect, it } from 'vitest';
import { GAP, handRows, ROW_GAP, tall } from '../../main/ts/match/handrows';

// The room beside the side column and between the title and the answers, in windows from a small laptop to a large screen
const ROOMS = [[966, 512], [1052, 560], [1286, 692], [1606, 872]];

describe('a hand laid out large', () => {
  it('never leaves its room, whatever its size', () => {
    for (const [width, height] of ROOMS) {
      for (let count = 1; count <= 60; count++) {
        const { card, columns, shown, scrolls } = handRows(count, width, height);
        const where = `${count} cards in ${width} by ${height}`;
        expect(columns * (card + GAP) - GAP, where).toBeLessThanOrEqual(width);
        expect(shown * tall(card) + (shown - 1) * ROW_GAP, where).toBeLessThanOrEqual(height);
        expect(shown, where).toBeLessThanOrEqual(3);
        expect(scrolls, where).toBe(Math.ceil(count / columns) > shown);
      }
    }
  });

  it('scrolls only once the cards need more than three rows', () => {
    const [width, height] = ROOMS[2];
    expect(handRows(7, width, height)).toMatchObject({ columns: 7, shown: 1, scrolls: false });
    expect(handRows(27, width, height)).toMatchObject({ columns: 9, shown: 3, scrolls: false });
    expect(handRows(28, width, height)).toMatchObject({ columns: 9, shown: 3, scrolls: true });
  });

  it('evens out the rows that all show', () => {
    expect(handRows(10, 1286, 692)).toMatchObject({ columns: 5, shown: 2 });
  });
});
