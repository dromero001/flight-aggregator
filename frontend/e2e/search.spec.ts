import { expect, test, type Page } from '@playwright/test';
import { expectEveryCardFrom, expectEveryCardOn, shownPrices, shownTimes } from './cards.js';
import { dayFromToday } from './days.js';

function isNonDecreasing(values: number[]): boolean {
  return values.every((value, index) => index === 0 || values[index - 1] <= value);
}

/** The API's page size when no `limit` is sent, which the dashboard never sends. */
const PAGE_SIZE = 20;

/** Polls until a first page is on screen in `order` (`expectEveryCardFrom` says why it polls). */
async function expectSortedBy(
  page: Page,
  order: string,
  key: (times: { departure: number; arrival: number }) => number,
): Promise<void> {
  await expect
    .poll(
      async () => {
        const values = (await shownTimes(page)).map(key);
        return values.length === PAGE_SIZE && isNonDecreasing(values);
      },
      { message: `a first page in ${order} order` },
    )
    .toBe(true);
}

test('shows the cheapest flights first and loads 20 more', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByText('Showing 20 flights')).toBeVisible();

  await page.getByRole('button', { name: 'Load more' }).click();

  await expect(page.getByText('Showing 40 flights')).toBeVisible();
  await expect(page.getByRole('article')).toHaveCount(2 * PAGE_SIZE);
  const prices = await shownPrices(page);
  expect(isNonDecreasing(prices), `prices in the order shown: ${prices.join(', ')}`).toBe(true);
});

test('filters by origin and keeps the search in the URL', async ({ page }) => {
  await page.goto('/');

  await page.getByLabel('From').fill('mad');
  await page.getByRole('button', { name: 'Search' }).click();

  await expect(page).toHaveURL(/\/\?origin=MAD$/);
  await expectEveryCardFrom(page, 'MAD');

  // A reload reads the search back from the URL.
  await page.reload();
  await expect(page.getByLabel('From')).toHaveValue('MAD');
  await expectEveryCardFrom(page, 'MAD');

  // Back returns to the search before it, and forward to this one again.
  await page.goBack();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByLabel('From')).toHaveValue('');
  await page.goForward();
  await expect(page.getByLabel('From')).toHaveValue('MAD');
  await expectEveryCardFrom(page, 'MAD');
});

test('searches a departure date and another day from the prices around it', async ({ page }) => {
  const day = dayFromToday(10);
  await page.goto('/');

  await page.getByLabel('From').fill('MAD');
  await page.getByLabel('Date').fill(day);
  await page.getByRole('button', { name: 'Search' }).click();

  await expect(page).toHaveURL(new RegExp(`departureDate=${day}`));
  await expectEveryCardOn(page, day);
  const strip = page.getByRole('navigation', { name: 'Prices by day' });
  await expect(strip.getByRole('listitem')).toHaveCount(7);

  // Another day with flights, from the strip: the search moves to it.
  await strip.locator('button:not([aria-current])').first().click();
  await expect(page).not.toHaveURL(new RegExp(`departureDate=${day}`));
  const picked = new URL(page.url()).searchParams.get('departureDate') ?? '';
  await expectEveryCardOn(page, picked);
  await expect(strip.locator('[aria-current="date"]')).toHaveCount(1);
});

/**
 * Session 11, Q4: a day typed past the last day sold, or before today, gets the dashboard's own
 * message, not the browser's, and is not searched.
 */
test('explains a departure date it cannot search, typed in the form', async ({ page }) => {
  // Like any invalid filter, the day goes into the URL and its field explains it; no API call
  // carries it.
  const dated: string[] = [];
  page.on('request', (request) => {
    if (request.url().includes('departureDate=') || request.url().includes('firstDate=')) {
      dated.push(request.url());
    }
  });
  await page.goto('/?origin=MAD');
  await expect(page.getByText(/^Showing \d+ flights?$/)).toBeVisible();

  await page.getByLabel('Date').fill(dayFromToday(90));
  await page.getByRole('button', { name: 'Search' }).click();
  await expect(
    page.getByText('We can only show flights from today to 3 months ahead'),
  ).toBeVisible();

  await page.getByLabel('Date').fill(dayFromToday(-1));
  await page.getByRole('button', { name: 'Search' }).click();
  await expect(page.getByText('Choose today or a later date')).toBeVisible();
  expect(dated).toEqual([]);
});

test('sorts by departure and by duration', async ({ page }) => {
  await page.goto('/');

  await page.getByRole('radio', { name: 'Departure' }).click();
  await expect(page).toHaveURL(/\/\?sort=departure$/);
  await expectSortedBy(page, 'departure', (times) => times.departure);

  // The duration is the time between the two instants, whatever the airports' zones.
  await page.getByRole('radio', { name: 'Duration' }).click();
  await expect(page).toHaveURL(/\/\?sort=duration$/);
  await expectSortedBy(page, 'duration', (times) => times.arrival - times.departure);
});

test('stacks the filters on a phone', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/');

  // Each control starts below the one before it, at the same left edge.
  const controls = [
    page.getByLabel('From'),
    page.getByLabel('To', { exact: true }),
    page.getByLabel('Airline'),
    page.getByLabel('Max price'),
    page.getByRole('button', { name: 'Search' }),
  ];
  const boxes = await Promise.all(
    controls.map(async (control) => {
      const box = await control.boundingBox();
      if (!box) throw new Error(`${control.toString()} is not laid out`);
      return box;
    }),
  );
  for (const [index, box] of boxes.entries()) {
    if (index === 0) continue;
    const above = boxes[index - 1];
    const control = controls[index].toString();
    expect(box.y, `${control} is below the control before`).toBeGreaterThanOrEqual(
      above.y + above.height,
    );
    expect(box.x, `${control} is at the same left edge`).toBe(above.x);
  }
});
