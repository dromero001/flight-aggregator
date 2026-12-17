import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { api, bodyOf } from '../api/client';
import type { DayPrice } from '../api/types';
import type { DayFreeFilters } from './searchParams';

export const PRICE_CALENDAR = 'price-calendar';

export function usePriceCalendar(filters: DayFreeFilters, firstDate: string) {
  return useQuery({
    queryKey: [PRICE_CALENDAR, filters, firstDate],
    queryFn: ({ signal }): Promise<DayPrice[]> =>
      bodyOf(
        api.GET('/api/itineraries/calendar', {
          params: { query: { ...filters, firstDate } },
          signal,
        }),
      ),
    placeholderData: (previous, previousQuery) =>
      sameFilters(previousQuery?.queryKey[1], filters) ? keepPreviousData(previous) : undefined,
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}

function sameFilters(previous: unknown, current: DayFreeFilters): boolean {
  return JSON.stringify(previous) === JSON.stringify(current);
}
