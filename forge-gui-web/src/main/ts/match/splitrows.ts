// How large the cards of a split are drawn, such as an attacker's damage among its blockers, and how many go in a row

/** At most this many rows of targets show at once. More targets scroll. */
const MAX_ROWS = 3;

/** A card's height for its width. */
const tall = (card: number): number => card * 88 / 63;

export interface SplitRoom {
  /** The widest and the narrowest a card is drawn. When even the narrowest cards do not fit, the targets scroll, and are drawn at their own width. */
  most: number;
  least: number;
  scrolled: number;
  /** The narrowest a target can be, so its step buttons can still be pressed. */
  target: number;
  /** The space between two targets, and the height of the step buttons and the note under each card. */
  gap: number;
  below: number;
  /** The width taken beside the targets by the card that deals the damage, for a card width. */
  beside?: (card: number) => number;
}

/** How to lay `count` targets in a space: a card's width, the targets to a row, the height of the rows that show, and whether the rest is scrolled to. */
export function splitRows(count: number, width: number, height: number, room: SplitRoom): { card: number; columns: number; height: number; scrolls: boolean } {
  const { most, least, scrolled, target, gap, below, beside = () => 0 } = room;
  const across = (card: number) => Math.max(1, Math.min(count, Math.floor((width - beside(card) + gap) / (Math.max(card, target) + gap))));
  const rowsHigh = (card: number, rows: number) => rows * (tall(card) + below) + (rows - 1) * gap;
  for (let card = most; card >= least; card--) {
    if (beside(card) + Math.max(card, target) > width) continue;
    const rows = Math.ceil(count / across(card));
    // Rows that all show are evened out, so four targets are two and two and not three and one
    if (rows <= MAX_ROWS && rowsHigh(card, rows) <= height) return { card, columns: Math.ceil(count / rows), height: rowsHigh(card, rows), scrolls: false };
  }
  return { card: scrolled, columns: across(scrolled), height: Math.min(height, rowsHigh(scrolled, MAX_ROWS)), scrolls: true };
}
