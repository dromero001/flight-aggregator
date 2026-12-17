import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { api, bodyOf } from '../api/client';
import type { DayPrice } from '../api/types';
import type { SearchFilters } from './searchParams';

/** The prefix of every week's cache key, so "Reload" can read them all again (Q4-A). */
export const PRICE_CALENDAR = 'price-calendar';

/**
 * The lowest price of the seven days from `firstDate`, under the search's filters (session 11, Q6).
 * The sort and the chosen day are not the calendar's: it takes the filters and its first day.
 */
export function usePriceCalendar(filters: SearchFilters, firstDate: string) {
  const { origin, destination, carrier, maxPrice } = filters;
  const query = { origin, destination, carrier, maxPrice, firstDate };
  return useQuery({
    queryKey: [PRICE_CALENDAR, query],
    queryFn: ({ signal }): Promise<DayPrice[]> =>
      bodyOf(api.GET('/api/itineraries/calendar', { params: { query }, signal })),
    // The week before stays on screen while a picked day's week loads, so the strip is not taken
    // away, and the picked day's button (the same date, centred in the new week) keeps the focus.
    placeholderData: keepPreviousData,
    // Read once per week shown, as a search's pages are: every refetch would spend the rate limit.
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
