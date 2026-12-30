// How many rows a hand laid out large takes, and how wide its cards are (opening.ts)

/** At most this many rows of cards show at once. A longer hand scrolls. */
const MAX_ROWS = 3;
/** The widest a card is drawn, and the narrowest it is made to fit more rows in a low window. */
const CARD_MAX = 120, CARD_MIN = 84;
/** The space between two cards of a row, and between two rows. A row's costs are drawn above its cards, so rows are further apart. */
export const GAP = 12, ROW_GAP = 26;

/** A card's height for its width. */
export const tall = (card: number): number => card * 88 / 63;

/** How to lay `count` cards in a space: a card's width, the cards to a row, the rows that show, and whether the rest is scrolled to. */
export function handRows(count: number, width: number, height: number): { card: number; columns: number; shown: number; scrolls: boolean } {
  const across = (w: number) => Math.max(1, Math.floor((width + GAP) / (w + GAP)));
  const rowsAt = (w: number) => Math.ceil(count / across(w));
  const fits = (w: number) => Math.max(1, Math.floor((height + ROW_GAP) / (tall(w) + ROW_GAP)));
  let card = Math.max(CARD_MIN, Math.min(CARD_MAX, Math.floor((width - 7 * GAP) / 8)));
  while (card > CARD_MIN && Math.min(rowsAt(card), MAX_ROWS) > fits(card)) card--;
  const rows = rowsAt(card);
  const shown = Math.min(rows, MAX_ROWS, fits(card));
  const scrolls = rows > shown;
  // Rows that all show are evened out, so ten cards are five and five and not eight and two
  return { card, columns: scrolls ? across(card) : Math.ceil(count / rows), shown, scrolls };
}
