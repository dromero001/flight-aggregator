export const HORIZON_DAYS = 90;

export function lastDaySold(today: string): string {
  return addDays(today, HORIZON_DAYS - 1);
}

export function localToday(now: Date = new Date()): string {
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${String(now.getFullYear())}-${month}-${day}`;
}

export function isDay(value: string): boolean {
  if (!/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value)) return false;
  const date = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value;
}

export function addDays(day: string, count: number): string {
  const date = new Date(`${day}T00:00:00Z`);
  date.setUTCDate(date.getUTCDate() + count);
  return date.toISOString().slice(0, 10);
}

export const WEEK = 7;

export function firstDayAround(chosen: string, today: string): string {
  const earliest = today;
  const latest = addDays(lastDaySold(today), -(WEEK - 1));
  const centred = addDays(chosen, -Math.floor(WEEK / 2));
  if (centred < earliest) return earliest;
  return centred > latest ? latest : centred;
}
