import { expect, test } from 'vitest';
import { parseSearch, toSearchParams, type SearchCriteria } from './searchParams';

/** The day every test reads as today: the rules about dates depend on it. */
const TODAY = '2027-01-10';

test('round-trips every filter and the sort', () => {
  const criteria: SearchCriteria = {
    origin: 'MAD',
    destination: 'JFK',
    carrier: 'IB',
    maxPrice: '149.99',
    sort: 'duration',
  };

  const parsed = parseSearch(toSearchParams(criteria), TODAY);

  expect(parsed.criteria).toEqual(criteria);
  expect(parsed.errors).toEqual({});
});

test('reports each invalid value as a field error', () => {
  const params = new URLSearchParams({
    origin: 'MADR',
    destination: 'M1D',
    carrier: 'IBX',
    maxPrice: '-1',
  });

  expect(parseSearch(params, TODAY).errors).toEqual({
    origin: 'Enter a 3-letter airport code, like MAD',
    destination: 'Enter a 3-letter airport code, like MAD',
    carrier: 'Enter a 2-character airline code, like IB',
    maxPrice: 'Enter an amount in euros above 0, like 150 or 149.99',
  });
  for (const maxPrice of ['0', '1e3', 'abc', '1.234', '0.00', '1234567890', '55,555', '1,2,3']) {
    expect(parseSearch(new URLSearchParams({ maxPrice }), TODAY).errors).toHaveProperty('maxPrice');
  }
  expect(
    parseSearch(new URLSearchParams({ maxPrice: '0.50', origin: 'LHR' }), TODAY).errors,
  ).toEqual({});
});

test('falls back to price for an unknown sort', () => {
  const { criteria, errors } = parseSearch(new URLSearchParams({ sort: 'best', page: '2' }), TODAY);

  expect(criteria).toEqual({ sort: 'price' });
  expect(errors).toEqual({});
});

test('normalises codes and amounts', () => {
  const params = new URLSearchParams({
    origin: ' mad ',
    destination: 'jfk',
    carrier: 'ib',
    maxPrice: ' 150 ',
    sort: 'departure',
  });

  const { criteria, errors } = parseSearch(params, TODAY);

  expect(criteria).toEqual({
    origin: 'MAD',
    destination: 'JFK',
    carrier: 'IB',
    maxPrice: '150',
    sort: 'departure',
  });
  expect(errors).toEqual({});
});

test.each([
  ['55,5', '55.5'],
  ['149,99', '149.99'],
])('reads the decimal comma of %j as a dot', (maxPrice, expected) => {
  const { criteria, errors } = parseSearch(new URLSearchParams({ maxPrice }), TODAY);

  expect(criteria.maxPrice).toBe(expected);
  expect(errors).toEqual({});
});

test('keeps an amount with a dot and a comma as typed, and rejects it', () => {
  const { criteria, errors } = parseSearch(new URLSearchParams({ maxPrice: '1.234,5' }), TODAY);

  expect(criteria.maxPrice).toBe('1.234,5');
  expect(errors).toEqual({ maxPrice: 'Enter an amount in euros above 0, like 150 or 149.99' });
});

test('keeps an amount with more than one comma as typed, and rejects it', () => {
  const { criteria, errors } = parseSearch(new URLSearchParams({ maxPrice: '1,2,3' }), TODAY);

  expect(criteria.maxPrice).toBe('1,2,3');
  expect(errors).toEqual({ maxPrice: 'Enter an amount in euros above 0, like 150 or 149.99' });
});

/** Session 11, Q1: the departure day, an ISO date, kept in the URL like the other filters. */
test('reads and writes the departure date', () => {
  const criteria: SearchCriteria = { departureDate: '2027-02-14', sort: 'price' };

  const parsed = parseSearch(toSearchParams(criteria), TODAY);

  expect(parsed.criteria).toEqual(criteria);
  expect(parsed.errors).toEqual({});
});

/** Session 11, Q4: a day before the system's own date is never searched. */
test('reports a departure date before today as a field error', () => {
  const params = new URLSearchParams({ departureDate: '2027-01-09' });

  expect(parseSearch(params, TODAY).errors).toEqual({
    departureDate: 'Choose today or a later date',
  });
  expect(parseSearch(new URLSearchParams({ departureDate: '2027-01-10' }), TODAY).errors).toEqual(
    {},
  );
});

/**
 * Session 11, Q4 and Q5: the providers sell 90 days, today and the 89 after it, and the field says
 * so past them.
 */
test('reports a departure date past the horizon with the days it can search', () => {
  expect(parseSearch(new URLSearchParams({ departureDate: '2027-04-10' }), TODAY).errors).toEqual({
    departureDate: 'We can only show flights from today to 3 months ahead',
  });
  expect(parseSearch(new URLSearchParams({ departureDate: '2027-04-09' }), TODAY).errors).toEqual(
    {},
  );
});

/** A day the calendar does not have, as a hand-edited link may carry it, is a field error. */
test.each(['2027-01-32', '2027-13-01', '2027-02-30'])(
  'reports the impossible day %s as a field error',
  (departureDate) => {
    expect(parseSearch(new URLSearchParams({ departureDate }), TODAY).errors).toEqual({
      departureDate: 'Enter a date like 2027-02-14',
    });
  },
);
