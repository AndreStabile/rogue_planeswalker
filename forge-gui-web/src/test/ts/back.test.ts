import { describe, expect, it } from 'vitest';
import { closesOnly } from '../../main/ts/back';

describe("Android's Back button", () => {
  it('closes what is open, and never cancels a spell, declines a question or undoes anything', () => {
    for (const command of ['closeZones', 'closeOptions', 'closeCardMenu', 'closeGameMenu', 'foldRequest'] as const) expect(closesOnly(command), command).toBe(true);
    for (const command of ['cancel', 'ok', 'undo', 'endTurn', 'concede', 'declineHostChoice'] as const) expect(closesOnly(command), command).toBe(false);
    expect(closesOnly(null)).toBe(false);
  });
});
