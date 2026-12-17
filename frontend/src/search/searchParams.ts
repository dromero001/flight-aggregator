import { lastDay, localToday } from './days';

export type SortOrder = 'price' | 'departure' | 'duration';

export interface SearchCriteria {
  origin?: string;
  destination?: string;
  carrier?: string;
  maxPrice?: string;
  departureDate?: string;
  sort: SortOrder;
}

export type SearchFilters = Omit<SearchCriteria, 'sort'>;

export type FilterField = 'origin' | 'destination' | 'carrier' | 'maxPrice' | 'departureDate';
export type FieldErrors = Partial<Record<FilterField, string>>;

/** The brief's four filters and the departure day (session 11), in the order the form shows them. */
export const FILTER_FIELDS: readonly FilterField[] = [
  'origin',
  'destination',
  'carrier',
  'maxPrice',
  'departureDate',
];

/** A field's rule: the message for a value it refuses, or undefined; some read today's date. */
type Check = (value: string, today: string) => string | undefined;

function matching(pattern: (value: string) => boolean, message: string): Check {
  return (value) => (pattern(value) ? undefined : message);
}

const AIRPORT = matching(
  (value) => /^[A-Z]{3}$/.test(value),
  'Enter a 3-letter airport code, like MAD',
);

const RULES: Record<FilterField, Check> = {
  origin: AIRPORT,
  destination: AIRPORT,
  carrier: matching(
    (value) => /^[A-Z0-9]{2}$/.test(value),
    'Enter a 2-character airline code, like IB',
  ),
  // The amount stays a string: it only has to be well formed and above zero.
  maxPrice: matching(
    (value) => /^[0-9]{1,9}(\.[0-9]{1,2})?$/.test(value) && /[1-9]/.test(value),
    'Enter an amount in euros above 0, like 150 or 149.99',
  ),
  // Session 11, Q4: never a day before the system's own date, nor past the providers' horizon.
  departureDate: (value, today) => {
    if (!/^[0-9]{4}-[0-9]{2}-[0-9]{2}$/.test(value)) return 'Enter a date like 2027-02-14';
    if (value < today) return 'Choose today or a later date';
    if (value > lastDay(today)) {
      return 'We can only show flights from today to 3 months ahead';
    }
    return undefined;
  },
};

/**
 * A decimal comma ("55,5") read as a dot. Text with more than one comma, or with a dot too
 * ("1.234,5"), is left as typed for validation to reject.
 */
function withDecimalPoint(amount: string): string {
  return amount.split(',').length === 2 && !amount.includes('.')
    ? amount.replace(',', '.')
    : amount;
}

function normalise(field: FilterField, raw: string | null): string {
  const value = (raw ?? '').trim();
  if (field === 'maxPrice') return withDecimalPoint(value);
  return field === 'departureDate' ? value : value.toUpperCase();
}

/** `today` is the browser's own date unless a caller (a test) gives another. */
export function parseSearch(
  params: URLSearchParams,
  today: string = localToday(),
): {
  criteria: SearchCriteria;
  errors: FieldErrors;
} {
  const criteria: SearchCriteria = { sort: 'price' };
  const errors: FieldErrors = {};
  for (const field of FILTER_FIELDS) {
    const value = normalise(field, params.get(field));
    if (!value) continue;
    criteria[field] = value;
    const error = RULES[field](value, today);
    if (error) errors[field] = error;
  }
  const sort = params.get('sort');
  if (sort === 'departure' || sort === 'duration') criteria.sort = sort;
  return { criteria, errors };
}

/** The URL of a search, its values normalised as `parseSearch` reads them; empty ones left out. */
export function toSearchParams(criteria: SearchCriteria): URLSearchParams {
  const params = new URLSearchParams();
  for (const field of FILTER_FIELDS) {
    const value = normalise(field, criteria[field] ?? null);
    if (value) params.set(field, value);
  }
  if (criteria.sort !== 'price') params.set('sort', criteria.sort);
  return params;
}
