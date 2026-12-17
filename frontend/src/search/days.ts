// Calendar days as ISO strings ("2027-02-14"), which compare in order as text (session 11).

/**
 * How many days the providers sell, today included: the mocks' rolling window
 * (`GeneratorConfig.defaults()`'s `windowDays` in mock-gds). The API does not know it, so the
 * dashboard keeps it (session 11, Q5).
 */
export const HORIZON_DAYS = 90;

/** The last day the providers sell: today and the `HORIZON_DAYS - 1` days after it. */
export function lastDay(today: string): string {
  return addDays(today, HORIZON_DAYS - 1);
}

/** The browser's own date: the system's day, in its time zone (session 11, Q4). */
export function localToday(now: Date = new Date()): string {
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${String(now.getFullYear())}-${month}-${day}`;
}

/** Whether `value` is a day the calendar has, written "2027-02-14": not "2027-02-30". */
export function isDay(value: string): boolean {
  if (!/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value)) return false;
  const date = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

/** The day `count` days after `day` (before it when negative). */
export function addDays(day: string, count: number): string {
  const date = new Date(`${day}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + count);
  return date.toISOString().slice(0, 10);
}

/** How many days the price calendar shows (session 11, Q6). */
export const WEEK = 7;

/**
 * The first of the seven days around `chosen`: three days before it, moved so the week starts no
 * earlier than today and ends no later than the last day sold (session 11, Q6).
 */
export function firstDayAround(chosen: string, today: string): string {
  const earliest = today;
  const latest = addDays(lastDay(today), -(WEEK - 1));
  const centred = addDays(chosen, -Math.floor(WEEK / 2));
  if (centred < earliest) return earliest;
  return centred > latest ? latest : centred;
}
