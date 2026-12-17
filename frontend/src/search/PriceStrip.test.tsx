import { QueryClientProvider } from '@tanstack/react-query';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { MemoryRouter, useLocation } from 'react-router';
import { beforeEach, expect, test } from 'vitest';
import type { DayPrice, SearchResponse } from '../api/types';
import { createQueryClient } from '../queryClient';
import { direct } from '../test/fixtures';
import { axe } from '../test/axe';
import { server } from '../test/server';
import { addDays, localToday } from './days';
import { SearchPage } from './SearchPage';

const CALENDAR = '*/api/itineraries/calendar';
const EMPTY_PAGE: SearchResponse = { itineraries: [], nextCursor: null, inventoryChanged: false };

/** Seven days from `first`, priced where `prices` says. */
function week(first: string, prices: Record<string, string> = {}): DayPrice[] {
  return Array.from({ length: 7 }, (_, index) => {
    const date = addDays(first, index);
    const amount = prices[date];
    return amount ? { date, lowestPrice: { amount, currency: 'EUR' } } : { date };
  });
}

/** The query of every calendar request, in order. */
let asked: URLSearchParams[] = [];
/** How many searches were sent. */
let searches = 0;

beforeEach(() => {
  asked = [];
  searches = 0;
  server.use(
    http.get('*/api/itineraries', () => {
      searches += 1;
      return HttpResponse.json(EMPTY_PAGE);
    }),
    http.get(CALENDAR, ({ request }) => {
      const query = new URL(request.url).searchParams;
      asked.push(query);
      return HttpResponse.json(week(query.get('firstDate') ?? ''));
    }),
  );
});

function Location() {
  return <output aria-label="location">{useLocation().search}</output>;
}

function renderAt(url: string) {
  return render(
    <QueryClientProvider client={createQueryClient()}>
      <MemoryRouter initialEntries={[url]}>
        <SearchPage />
        <Location />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

const today = localToday();

/**
 * Session 11, Q6: seven days centred on the chosen one, each with its lowest price under the
 * search's filters, "—" for a day without flights.
 */
test('shows the lowest price of each day around the chosen date', async () => {
  const chosen = addDays(today, 10);
  server.use(
    http.get(CALENDAR, ({ request }) => {
      asked.push(new URL(request.url).searchParams);
      return HttpResponse.json(week(addDays(today, 7), { [addDays(today, 8)]: '120.50' }));
    }),
  );

  renderAt(`/?origin=MAD&destination=JFK&departureDate=${chosen}&sort=duration`);

  const strip = await screen.findByRole('navigation', { name: 'Prices by day' });
  const days = within(strip).getAllByRole('listitem');
  expect(days).toHaveLength(7);
  expect(days[1]).toHaveTextContent('€120.50');
  expect(days[0]).toHaveTextContent('—');
  expect(Object.fromEntries(asked[0])).toEqual({
    origin: 'MAD',
    destination: 'JFK',
    firstDate: addDays(today, 7),
  });
});

/** Session 11, Q6: a click on a day with flights searches that day; the day searched is marked. */
test('searches a day with flights when it is clicked', async () => {
  const user = userEvent.setup();
  const chosen = addDays(today, 10);
  const cheaper = addDays(today, 12);
  server.use(
    http.get(CALENDAR, ({ request }) => {
      const first = new URL(request.url).searchParams.get('firstDate') ?? '';
      return HttpResponse.json(week(first, { [chosen]: '200.00', [cheaper]: '99.00' }));
    }),
  );
  renderAt(`/?origin=MAD&departureDate=${chosen}`);

  const strip = await screen.findByRole('navigation', { name: 'Prices by day' });
  expect(within(strip).getByRole('button', { current: 'date' })).toHaveTextContent('€200.00');
  await user.click(within(strip).getByRole('button', { name: /€99\.00/ }));

  expect(screen.getByRole('status', { name: 'location' })).toHaveTextContent(
    `departureDate=${cheaper}`,
  );
  expect(
    await within(screen.getByRole('navigation', { name: 'Prices by day' })).findByRole('button', {
      current: 'date',
    }),
  ).toHaveTextContent('€99.00');
});

/** Session 11, Q6: a calendar that fails leaves no strip, and the search's flights are shown. */
test('hides the strip when the calendar fails, and still shows the flights', async () => {
  server.use(
    http.get('*/api/itineraries', () =>
      HttpResponse.json({ ...EMPTY_PAGE, itineraries: [direct()] }),
    ),
    http.get(CALENDAR, () =>
      HttpResponse.json(
        { type: 'about:blank', title: 'Error', status: 503, detail: 'Try later' },
        {
          status: 503,
          headers: { 'Content-Type': 'application/problem+json', 'Retry-After': '60' },
        },
      ),
    ),
  );
  renderAt(`/?origin=MAD&departureDate=${addDays(today, 10)}`);

  const flights = await screen.findByRole('region', { name: 'Flights' });
  expect(await within(flights).findAllByRole('listitem')).toHaveLength(1);
  expect(screen.queryByRole('navigation', { name: 'Prices by day' })).not.toBeInTheDocument();
});

/** Without a date there is no day to centre on, so the calendar is not asked for. */
test('shows no strip and asks for no calendar without a date', async () => {
  renderAt('/?origin=MAD');

  await screen.findByRole('region', { name: 'Flights' });
  expect(screen.queryByRole('navigation', { name: 'Prices by day' })).not.toBeInTheDocument();
  expect(asked).toEqual([]);
});

/**
 * Session 11, Q4: a day before today, or past the horizon, as a link may carry it, shows why in its
 * field and is not searched.
 */
test.each([
  ['before today', addDays(today, -1), 'Choose today or a later date'],
  ['past the horizon', addDays(today, 90), 'We can only show flights from today to 3 months ahead'],
])('searches nothing for a day %s', async (_, day, message) => {
  renderAt(`/?origin=MAD&departureDate=${day}`);

  expect(await screen.findByText(message)).toBeInTheDocument();
  expect(searches).toBe(0);
  expect(asked).toEqual([]);
});

test('has no accessibility violations with the strip shown', async () => {
  const { container } = renderAt(`/?origin=MAD&departureDate=${addDays(today, 10)}`);

  await screen.findByRole('navigation', { name: 'Prices by day' });
  expect(await axe(container)).toHaveNoViolations();
});
