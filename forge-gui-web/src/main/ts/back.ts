// The Back button of the Android app. It closes what is open on top of the page, one thing at a time, and never answers a question
// for the player. With nothing to close the app goes to the background, and the game stays as it was

import { q, byId } from './dom';
import type { KeyCommand } from './keys';
import { closeTopSheet } from './sheet';

/** What Escape does that only closes something. Its other commands, such as cancelling a spell, are not Back's to do. */
const CLOSES: ReadonlySet<KeyCommand> = new Set<KeyCommand>(['closeOptions', 'closeConcede', 'closeGameMenu', 'closeVolume', 'closeStackMenu',
  'closeStops', 'closeZones', 'closePicker', 'closeImporter', 'closeBrowse', 'closeCardMenu', 'closeReveal', 'foldRequest']);

export const closesOnly = (command: KeyCommand | null): boolean => command !== null && CLOSES.has(command);

/** Presses the topmost layer's own way out, which its button carries as data-back. */
function leaveLayer(selector: string): 'left' | 'stays' | 'none' {
  const layer = [...document.querySelectorAll<HTMLElement>(selector)].filter(el => el.getClientRects().length > 0).pop();
  if (!layer) return 'none';
  const way = layer.querySelector<HTMLElement>('[data-back]');
  if (way) way.click();
  else if (layer.dataset.dismiss !== undefined) layer.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
  else return 'stays';
  return 'left';
}

/** Handles one press of Back. escape is what Escape would do now, run does it, and page goes back one step of the page's trail. Returns false with nothing to close. */
export function pressBack(escape: KeyCommand | null, run: (command: KeyCommand) => void, page: () => boolean): boolean {
  const leave = byId('leave-ask');
  if (!leave.hidden) {
    q(leave, '.stay').click();
    return true;
  }
  if (closeTopSheet()) return true;
  // A question of the run shows over every page, the match included. One that must be answered has no way back
  const asked = leaveLayer('.rogue-ask-back');
  if (asked !== 'none') return asked === 'left';
  if (escape && closesOnly(escape)) {
    run(escape);
    return true;
  }
  const dialog = leaveLayer('.backdrop');
  if (dialog !== 'none') return dialog === 'left';
  if (document.querySelector('[role=menu], .popup')) {
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    return true;
  }
  const open = document.querySelector<HTMLElement>('.rogue-page [data-back]');
  if (open) {
    open.click();
    return true;
  }
  return escape === 'back' && page();
}
