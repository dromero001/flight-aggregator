import { expect, test } from 'vitest';
import { addDays, firstDayAround, localToday } from './days';

/** Session 11, Q4: the system's day is the browser's local one, not the day in UTC. */
test("reads today in the browser's own time zone", () => {
  // 00:30 on 10 January where the browser is: still the 9th in UTC east of Greenwich.
  expect(localToday(new Date(2027, 0, 10, 0, 30))).toBe('2027-01-10');
});

test('counts days across months and years', () => {
  expect(addDays('2026-12-30', 3)).toBe('2027-01-02');
  expect(addDays('2027-03-01', -1)).toBe('2027-02-28');
});

/** Session 11, Q6: three days each side of the chosen one, the week kept from today to the horizon. */
test.each([
  ['in the middle of the horizon', '2027-02-14', '2027-02-11'],
  ['two days from today', '2027-01-12', '2027-01-10'],
  ['today', '2027-01-10', '2027-01-10'],
  ['two days before the horizon ends', '2027-04-07', '2027-04-03'],
  ['the last day of the horizon', '2027-04-09', '2027-04-03'],
])('starts the week of a day %s', (_, chosen, first) => {
  expect(firstDayAround(chosen, '2027-01-10')).toBe(first);
});
