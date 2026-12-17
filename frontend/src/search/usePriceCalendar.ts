import { useQuery } from '@tanstack/react-query';
import { api, bodyOf } from '../api/client';
import type { DayPrice } from '../api/types';
import type { SearchFilters } from './searchParams';

/**
 * The lowest price of the seven days from `firstDate`, under the search's filters (session 11, Q6).
 * The sort and the chosen day are not the calendar's: it takes the filters and its first day.
 */
export function usePriceCalendar(filters: SearchFilters, firstDate: string) {
  const { origin, destination, carrier, maxPrice } = filters;
  const query = { origin, destination, carrier, maxPrice, firstDate };
  return useQuery({
    queryKey: ['price-calendar', query],
    queryFn: ({ signal }): Promise<DayPrice[]> =>
      bodyOf(api.GET('/api/itineraries/calendar', { params: { query }, signal })),
    // Read once per week shown, as a search's pages are: every refetch would spend the rate limit.
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
