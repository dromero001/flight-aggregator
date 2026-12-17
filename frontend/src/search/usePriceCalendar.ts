import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { api, bodyOf } from '../api/client';
import type { DayPrice } from '../api/types';
import type { SearchFilters } from './searchParams';

export const PRICE_CALENDAR = 'price-calendar';

export function usePriceCalendar(filters: SearchFilters, firstDate: string) {
  const { origin, destination, carrier, maxPrice } = filters;
  const query = { origin, destination, carrier, maxPrice, firstDate };
  return useQuery({
    queryKey: [PRICE_CALENDAR, query],
    queryFn: ({ signal }): Promise<DayPrice[]> =>
      bodyOf(api.GET('/api/itineraries/calendar', { params: { query }, signal })),
    placeholderData: keepPreviousData,
    staleTime: Infinity,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
  });
}
