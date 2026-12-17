import { addDays, localToday } from '../src/search/days.js';

/** The browser's own date `days` after today, as the date field writes it ("2027-02-14"). */
export function dayFromToday(days: number): string {
  return addDays(localToday(), days);
}
