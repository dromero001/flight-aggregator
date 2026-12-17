import { addDays, localToday } from '../src/search/days.js';

export function dayFromToday(days: number): string {
  return addDays(localToday(), days);
}
