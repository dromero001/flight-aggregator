# Progress 2026-12-17 — the date filter

Plan: [date filter and a 3-month horizon](../plans/2026-12-17-date-filter.md). Decisions: [session 11](../../ai/sessions/11-date-filter.md).

## Task 1 — a 90-day horizon at about one million itineraries

### Evidence (red → green)

1. **The window reaches the 90th day.** Test `DatasetGeneratorTest.theDefaultWindowReachesThreeMonthsAhead`: some leg departs on the clock's date + 89. Red: `Expecting any elements of: [Leg[…]]` to match, no leg on 2027-02-10 with `windowDays = 30`. Green: `windowDays = 90` in `GeneratorConfig.defaults()`.
2. **About one million itineraries again.** The existing `DatasetCoverageTest.yieldsAboutOneMillionItineraries` turned red with the wider window, as Q3 expected: `3162656L to be between [950000L, 1050000L]`. Green by lowering `operatingProbability` from 0.345 to 0.231 (tried 0.24: 1,113,571; 0.235: 1,051,210; 0.231: 1,005,854). The other eleven coverage checks stayed green. Statistics at 0.231 (clock 2026-11-13T12:00Z): 15,100 flights in the window; 14,968 sellable legs; direct 14,968, one stop 121,914, two stops 868,972, total **1,005,854**; single-airline direct and one-stop itineraries 42.1% (target about 40%); average flights per route in the 90 days: 49.6 to or from a hub, 32.1 others (about 0.55 and 0.36 a day, against about 0.82 and 0.54 before); generated in 77 ms. `mock-gds`: 202 tests green.
3. **Partitions to 97 days ahead.** Test `IngestionEndToEndTest.partitionsNinetySevenDaysAheadOfTheRunsDay` (was `…ThirtySeven…`). Red: `expected: "itinerary_b_20270324" but was: "itinerary_b_20270123"`. Green: `PersistenceConfig.PARTITION_DAYS_AHEAD` 37 → 97.
4. **The partition alert at 94.** The promtool tests of `PartitionHorizonShort` moved by 60 days (97 after a run, quiet at 94, firing at 93). Red: `exp: "The partitions reach only 93 days ahead"`, `got: []`. Green: `max(ingestion_partitions_days_ahead) < 94`.
5. **The Grafana tile follows the alert.** New test `GrafanaProvisioningTest.showsThePartitionHorizonRedWhereItsAlertFires` reads the rule's threshold and the Partitions tile's steps, so they cannot drift again. Red: `expected: 94 but was: 34`. Green: the tile's green step at 94.

### Review (commit `d29e3f8`)

- **Functional reviewer: CHANGES REQUESTED.** I1: `docs/architecture/ingestion.md:41` and `:122` still said 37 days ahead, and no task listed that file. M1: the plan named the alert `PartitionsRunningOut`; it is `PartitionHorizonShort`.
- **Code reviewer: CHANGES REQUESTED.** I1: stale numbers in touched files: the Partitions tile's description in the Grafana dashboard ("below 34 days"), `IngestionMetrics`' Javadoc ("37 just after a run") and `ingestion.md`. I2: about 98 day partitions per slot instead of about 38, and the plan did not measure the search without a date again. M3: nothing ties `PARTITION_DAYS_AHEAD` (97) to the alert's 94, so raising one alone would leave every test green and the alert late. M4: a lambda parameter named like its method in `GrafanaProvisioningTest.override`.
- **Fix round 1:** `ingestion.md` at 97; the tile's description names the alert's threshold instead of a number (the new test keeps the two equal); the Javadoc at 97; the plan's alert name corrected; Task 5 now measures again plan 5 Task 13's 24 page combinations and the origin-only and destination-only searches, and names the three values (90, 97, 94) in one place in the spec; M4 fixed (`rule`). **M3 is recorded for the end-of-plan review** (a Minor opens no round).
- **Re-review of fix round 1 (`f153b1b`): functional APPROVED, code APPROVED.** Task 1 is done. Open for the end-of-plan review: M3.

## Task 2 — the `departureDate` filter in the API

### Evidence (red → green)

1. **The parameter is read.** Test `SearchParametersTest.readsTheDepartureDate`. Red: the test did not compile, `constructor SearchParameters … cannot be applied to given types` (no `departureDate`). Green: `departureDate` in `SearchParameters` (after `maxPrice`, the order the docs list the filters in) and `Optional<LocalDate> departureDate` in `SearchCriteria` (before `sort`). The 23 existing constructions of the two records gained an empty date with a parenthesis-aware script; the controller passed `null` until its own test.
2. **A malformed date is a 400.** `SearchParametersTest.rejectsEachInvalidParameter` with `2027-02-30`, `2027-2-14`, `14/02/2027` and `2027-02-14T10:00`. Red: `Expecting actual throwable to be an instance of: InvalidParameterException but was: DateTimeParseException: Text '2027-02-30' could not be parsed: Invalid date 'FEBRUARY 30'`. Green: the ISO pattern, and a date the calendar refuses mapped to *"departureDate must be a date like 2027-02-14"*.
3. **The endpoint takes it.** `SearchControllerTest.searchesByDepartureDate`. Red: `expected: Optional[2027-02-14] but was: Optional.empty`. Green: the `departureDate` request parameter, documented as an ISO `date` with the parser's pattern. The two unknown-parameter messages now list `departureDate` (their expectations updated), and a bad date was added to the 400 cases.
4. **The day is the origin's local day.** `JdbcItineraryReaderTest.filtersByTheDepartureDayInTheOriginsLocalTime`: a New York departure at 23:30 on the 21st (the 22nd in UTC) matches the 21st; a Madrid one at 00:30 on the 22nd (the 21st in UTC) does not. Red: all four trips came back. Green: `CAST(departure AT TIME ZONE 'UTC' + departure_offset * INTERVAL '1 second' AS date) = ?`.
5. **Only the partitions around the day are read.** `JdbcItineraryReaderTest.readsADaysSearchFromTheDayPartitionsAroundIt` reads the plan's partitions (a `plan` helper shared with `indexKeysScannedBy`). Red: `itinerary_b_20261120` … every day partition to the horizon. Green: `departure >= ? AND departure < ?`, the day's start at `ZoneOffset.MAX` and its end at `ZoneOffset.MIN` (±18 h, every offset `ZoneOffset` allows, so no −12/+14 constant), bound as UTC instants (PostgreSQL refused a `+18` literal: `time zone displacement out of range`); the plan reads three partitions, the day and its neighbours. `KeysetQueryTest`'s every-filter case now includes the date and pins its three parameters.
6. **The cache key names the date.** `SearchKeyTest`. Red: `expected: "search:7:DURATION:MAD:LHR:IB:150.00:2027-02-14:20" but was: "search:7:DURATION:MAD:LHR:IB:150.00:20"`. Green: the date (or `-`) after `maxPrice`.
7. **The contract.** `OpenApiContractTest.documentsEachParameterAsTheSearchReadsIt` requires `departureDate` with format `date` and its pattern; `servedContractMatchesTheCommittedOne` was red until `docs/architecture/openapi.json` was regenerated (`-Dopenapi.write=true`), and `frontend/src/api/schema.d.ts` with `npm run api:generate` in the same commit. `npm run verify`: 179 tests green.
- The in-memory reader of the application tests refuses a date, as it refuses the other filters it does not apply. The re-price's alternative keeps searching the route without a date, as before (the user manual says an alternative may leave on another day).

### Review (commit `22da6af`)

- **Functional reviewer: CHANGES REQUESTED.** I1: no test pinned Q4's rule (only a malformed date is refused; a past or far date is a valid search with no flights), so a "before today" or "past the horizon" 400 added later, likely in Tasks 3 or 4, would leave every test green. Minors: M1, the reader test's Javadoc and the plan still said −12/+14 h; M2, the 400's text was not pinned. Probed on a throwaway clone: 2020-01-01, 9999-12-31 and 0000-01-01 return no flights and no error; departures at +14:00 and −12:00 on the edges of the day match it; mutations (offset ignored, bounds widened by 40 days) turned the two reader tests red.
- **Code reviewer: APPROVED**, four Minors. M1: `SearchCriteria` now has five positional `Optional`s, and the calendar needs the filters without the sort; extract `SearchFilters` and one shared filter-to-SQL mapping **at the start of Task 3**. M2: the partition test's pattern could not see a scan of the DEFAULT partition. M3: a date-only search by price walks the neighbouring days' price indexes to their end (19–32 ms warm, 300 ms cold on 1,061,000 rows); record it with Task 5's measurements, with statistics on the local-date expression as the cheapest remedy if needed. M4: the plan's −12/+14 h line.
- **Fix round 1:** `SearchParametersTest.acceptsADayAlreadyGoneOrPastTheHorizon` (2020-01-01, 9999-12-31) and `explainsTheDateItExpects` (the exact 400 text). They pass on the code as it is, so they were checked by mutation: a parser refusing days before today or after today + 90 turned both cases red (`InvalidParameterException: departureDate must be a date like 2027-02-14`), then the parser was restored. The partition test now matches any partition name, DEFAULT included; the test's Javadoc and the plan say ±18 h. Code M1 is taken up at the start of Task 3; code M3 goes to Task 5's measurements.

## Task 3 — the price calendar endpoint

### Evidence (red → green)

0. **Refactor first (Task 2's code review, M1), `815e908`:** `SearchCriteria(SearchFilters filters, SortOrder sort)`, every construction rewritten by a parenthesis-aware script (`SearchFilters.NONE` when all five are empty), and the filters' SQL moved from `KeysetQuery` to `FilterConditions`. Behaviour unchanged; full build green (1,162 tests). A background build I had started still ran when the red test of step 1 was written, so it was stopped and the refactor built alone; two Gradle runs in one checkout fail with `NoSuchFileException … in-progress-results-generic.bin`, as Task 1's code reviewer had also seen.
1. **Seven days, each with its lowest price or none.** `PriceCalendarServiceTest.listsTheSevenDaysFromTheFirstWithTheirLowestPrice`. Red: did not compile (`CalendarQuery`, `DayPrice`, `PriceCalendarService` missing). Green: the inbound port `PriceCalendar` with `CalendarQuery` and `DayPrice`, a separate outbound port `DailyLowestPrices` (so the existing `ItineraryReader` fakes stay as they are), and the service asking for the seven days in one read.
2. **A calendar's filters choose no day.** `CalendarQueryTest.refusesFiltersThatChooseADay`. The guard was written with step 1, so it was checked by mutation: with the check disabled, `Expecting code to raise a throwable`; restored, green.
3. **One grouped read of the active slot.** `JdbcItineraryReaderTest.readsTheLowestPriceOfEachLocalDepartureDay`: a departed trip, two on one day (the cheaper wins), a New York departure at 23:30 that is the next day in UTC, one after the range. Red: did not compile (`lowestPrices` missing). Green: `JdbcItineraryReader` implements `DailyLowestPrices` with `SELECT <local day> AS day, min(price) … GROUP BY day` over `FilterConditions`; the single day of the search became the range from that day to itself (`departingBetween`), so both share one condition, and `Condition.all` joins conditions for both queries. `KeysetQueryTest` now expects `BETWEEN ? AND ?`.
4. **The calendar applies the search's filters.** `JdbcItineraryReaderTest.appliesTheSearchsFiltersToEachDay`, checked by mutation: reading with `SearchFilters.NONE` instead gave `expected: {2026-11-21=105.00}` and the Barcelona trip's price; restored, green.
5. **The endpoint.** Before it, `FilterParameters` took the filter rules out of `SearchParameters` (refactor, web suite green), so both endpoints read the filters alike. `PriceCalendarControllerTest.answersEachDayWithItsLowestPrice`. Red: did not compile (`PriceCalendarController` missing). Green: `GET /api/itineraries/calendar` with `origin`, `destination`, `carrier`, `maxPrice` and a required `firstDate`, answering seven `{date, lowestPrice}`; `lowestPrice` is written as the search writes a price (`{amount, currency}`).
6. **The 400s.** A bad value names its parameter; a missing `firstDate` is *"firstDate is required: a date like 2027-02-14"*; a parameter the calendar does not take (`departureDate`) is refused with the list it takes. The required check was checked by mutation (a default day instead): `Status expected:<400> but was:<200>`; restored, green. A test run here had reported green from stale result files while the web module did not compile; from then on the evidence relies on Gradle's exit code.
7. **Its own rate limit.** `RateLimitConfigTest.admitsSixtyCalendarsAMinuteFromOneAddress`, `RateLimitInterceptorTest` (the calendar answers 429 under `CALENDAR`) and `RateLimitResponsesTest.namesTheCalendarsRequests`. Red: did not compile (`CALENDAR` missing). Green: `RateLimitedAction.CALENDAR`, `rate-limit.actions.calendar` at 60 a minute (the dashboard asks for the calendar beside each dated search; sharing the search's counter would halve a person's searches), `@RateLimited(CALENDAR)` on the endpoint, and its 429's description. The service's and the configuration's "every action needs a limit" tests name `CALENDAR` too.
8. **Public, and wired.** `PublicAccessOverHttpTest.anAnonymousCalendarIsAnswered`. Red: `expected: 200 OK but was: 401 UNAUTHORIZED`. Green: `GET /api/itineraries/calendar` permitted in `SecurityConfig`, the controller in `WebConfig`, the service in a `PriceCalendarConfig` of its own (in `SearchConfig` it broke `SearchConfigTest`'s slice, which has no `DailyLowestPrices`), and `PersistenceConfig`'s reader bean typed `JdbcItineraryReader` so it serves both ports.
9. **The contract.** `OpenApiContractTest`: the calendar's path, its 200 (an array of `DayPriceResponse`), 400, 429 and 503, and its parameters (`firstDate` required, format `date`). Red: `servedContractMatchesTheCommittedOne` and `documentsEveryEndpoint`. Green: `openapi.json` and `schema.d.ts` regenerated. The first contract wrote `lowestPrice` as `{"type": "null", "$ref": …}`, which `openapi-typescript` turned into a `Price` that is never null; the response now leaves a day's price out when it has none, as `RepriceResponse` leaves out `previousPrice`, and the type is `lowestPrice?: Price` (the controller test changed first, red with `Unexpected: lowestPrice`).
10. **The 503.** `PriceCalendarControllerTest.answers503WithRetryAfterWhenTheInventoryCannotBeReadInTime`: a read past its bound is the search's 503 with `Retry-After: 60`, from the shared problem responses.

### Review (commits `815e908`, `748def9`)

- **Functional reviewer: CHANGES REQUESTED.** I1: the calendar's controller test sent only `origin`, so dropping `destination`, `maxPrice` or `carrier` in `CalendarParameters` left every test green (shown by mutation in a throwaway clone). Minors: M1, the plan's Q6 line and a test Javadoc still said `null`; M2, `firstDate=9999-12-31` answers dates written `+10000-01-01`, outside `format: date` (only a hand-made request can do it; end-of-plan review); M3, the caching threshold was cited as Q6 without being recorded there; M4, the calendar's filters reach the database only through the search's shared `FilterConditions` tests. The four deviations from Q6's wording were judged faithful: `firstDate` (only the dashboard knows the horizon, Q5), `lowestPrice` left out instead of `null`, a counter of its own at 60 a minute, GET only.
- **Code reviewer: APPROVED**, with Minors. Measured read-only on the compose stack: the search's `= ?` turned `BETWEEN ? AND ?` keeps identical plans (same partitions, indexes and estimates; about 3% more estimated cost for evaluating the expression twice). M1: `SearchFilters` carries a date the calendar must forbid at run time; moving the date into `SearchCriteria` would remove the guard (end-of-plan call). M2: the four filter `@Parameter` descriptions are copied between the two controllers. M3: `GROUP BY day` resolves to an input column before the alias, so a `day` column added later would group silently by it. M4: two idioms for "filter conditions plus one more"; a map filled by side effect. M5: `FilterParameters` also holds general query-parameter helpers (naming). M6: `RateLimitInterceptorTest` reached into `PriceCalendarControllerTest.RecordingCalendar`. M7: the service test compares through `toString`. M8: the stale "or null" Javadoc. M9 (optional): a slice-level check that `DailyLowestPrices` and `ItineraryReader` are one bean.
- **Fix round 1:** functional I1: the controller test sends all four filters and asserts the whole `CalendarQuery`; checked by mutation, dropping each of `destination`, `maxPrice` and `carrier` in turn made it fail (exit 1 three times), restored green. Functional M1 and code M8: the plan's Q6 line notes how a missing price is written; the Javadoc says it is left out. Functional M3: session 11's Q6 entry now records the threshold of the accepted proposal. Code M3: `GROUP BY 1`. Code M6: `RecordingCalendar` in its own file. Full build green (1,183 tests). **Recorded for the end-of-plan review:** functional M2 and M4; code M1, M2, M4, M5, M7 and M9.

- **Re-review of fix round 1 (`45d9c39`): functional APPROVED** (code APPROVED on `748def9`). New Minor M5: session 11's Q6 entry had been reworded to "the search's caching mechanism"; restored to `SearchCache`, the words of the accepted proposal, so it matches the plan. Task 3 is done. Open for the end-of-plan review: functional M2, M4; code M1, M2, M4, M5, M7, M9.

### Measurement (Q6: cache only if a measurement asks for it)

`EXPLAIN (ANALYZE, BUFFERS)` of the calendar's query, read-only, on the compose stack's data (1,059,984 itineraries in the active slot `a`, a 30-day dataset), seven days from 2026-12-21:

| Filters | Plan | Cold | Warm |
|---|---|---|---|
| None | parallel sequential scans of the 9 day partitions the bounds keep, about 270,000 rows grouped | 131 ms | 75 ms |
| Origin MAD | — | 30 ms | 16 ms |
| Route MAD–JFK | bitmap scans of the route indexes, 1,075 rows | 6.1 ms | 3.6 ms |

All within the 2 s bound of a read; the route, the dashboard's usual search, takes a few milliseconds. The calendar without filters passes the "a few tens of milliseconds" given in Q6, so caching is put to the user (below) rather than built.

## Task 4 — the dashboard

### Evidence (red → green)

Vitest, one test at a time; a test that passed at once was checked by mutation and restored.

1. **The URL carries the day.** `searchParams.test.ts` "reads and writes the departure date". Red: the date was dropped (`- Expected + Received`). Green: `departureDate` joins `FILTER_FIELDS` (normalised without upper-casing). `FilterBar`'s typed `CONTROLS` would not compile without a control for it, so the bar gained a "Date" input (`type="date"`); its test "submits every filter, the departure date included" now types a date too.
2. **Never a day before today (Q4).** "reports a departure date before today as a field error". Red: no error. Green: the rules became checks that may read today (`parseSearch(params, today = localToday())`), *"Choose today or a later date"*.
3. **Never past the horizon (Q4, Q5).** "reports a departure date past the horizon with the days it can search": today + 91 is refused with *"We can only show flights from today to 3 months ahead"*, today + 90 accepted. Red: no error. Green: `HORIZON_DAYS = 90` in `days.ts`, its comment naming mock-gds' `GeneratorConfig.defaults()`.
4. **Today is the browser's own day.** `days.test.ts`: `localToday` at 00:30 local on 10 January is the 10th; checked by mutation (UTC getters: red in this time zone, Europe/Madrid). `addDays` across months and years.
5. **The picker offers only today to the horizon (Q4).** `FilterBar.test.tsx` "offers departure dates from today to the horizon". Red: `Expected the element to have attribute: min`. Green: `min` today and `max` today + 90 on the date input.
6. **The price strip.** `PriceStrip.test.tsx` (a file of its own: `SearchPage.test.tsx` has 875 lines) "shows the lowest price of each day around the chosen date": seven days, a price or "—", and the calendar asked with the filters and `firstDate`, without the sort or the chosen day. Red: `Unable to find role="navigation" and name "Prices by day"`. Green: `usePriceCalendar` (TanStack Query, read once per week shown, no refetch on focus, as the search), `PriceStrip`, and the page showing it only with a valid date.
7. **A click searches that day; the searched day is marked.** "searches a day with flights when it is clicked". It passed at once, since step 6's green already wired the click and `aria-current`; checked by mutation: a click that does nothing, and no `aria-current`, each turned it red.
8. **The week's edges (Q6).** `days.test.ts` "starts the week of a day …": three days each side, from today at the earliest, ending at today + 90 at the latest. Checked by mutation: without either clamp, two cases red.
9. **A failed calendar never breaks the search (Q6).** "hides the strip when the calendar fails, and still shows the flights" (a 503 with `Retry-After`); checked by mutation (`throwOnError`): red.
10. **No date, no calendar.** "shows no strip and asks for no calendar without a date"; checked by mutation (the strip on today without a date): red.
11. **A past or far day from a link is not searched (Q4).** "searches nothing for a day before today / past the horizon": the field's message, no search, no calendar. Checked by mutation (results always enabled): both red.
12. **Accessibility.** "has no accessibility violations with the strip shown" (axe). A day without flights reads "no flights" through the repository's `visually-hidden` class rather than an `aria-label` on a plain `span`, which ARIA 1.2 prohibits.
13. **The last day sold is today + 89, not today + 90.** Found by asking the rebuilt stack's calendar for the horizon's last week: prices up to 2027-03-16, none on 2027-03-17 (today + 90). The mocks' window of 90 days is today and the 89 after it (`flightsBetween(firstDay, firstDay + windowDays)`, end excluded), but the picker's `max`, the horizon message and the strip's last week counted today + 90. The tests moved first (red: five, the picker's `max`, the message, the strip's and the week's edges), then `lastDay(today) = today + HORIZON_DAYS - 1` became the one place they read it.
- `npm run verify`: 197 tests green, typecheck, lint, format.
- **End to end** (Playwright, against compose): `search.spec.ts` "searches a departure date and another day from the prices around it" (every card leaves on the day in its origin's local time; a day picked from the strip moves the search and its cards to that day) and the dated page with its strip in `accessibility.spec.ts`'s axe states. A shared `e2e/days.ts` gives the browser's day. Run in Chromium against the rebuilt compose stack (`--no-deps`, the search and accessibility projects): 7 passed, before and after step 13. The stack's first run on the new dataset published 1,023,028 itineraries in 44.8 s, departures to 2027-03-17 in UTC.

### Review (commit `459c2fe`)

- **Functional reviewer: CHANGES REQUESTED.** I1: the date input's `min` and `max` let the browser's own validation stop a typed day out of range ("Value must be 03/16/2027 or earlier.", in the browser's locale), so the agreed message showed only for a hand-edited link. Minors: M1, no test failed if a day without flights became clickable; M2, the highlighted day (`aria-current` with an inverted style) is not in Q6; M3, the plan still said today + 90 where the code, rightly, uses today + 89.
- **Code reviewer: CHANGES REQUESTED.** C1: an impossible day in the URL (`2026-12-32`) passed the shape check and made `addDays` throw during render, blanking the app; `2027-02-30` rolled over to March and reached the API's 400. I1: `parseSearch`'s `today` defaulted to the real clock, so a fixed-date test would turn red from 2027-02-15. I2: picking a day unmounted the strip while its new week loaded, dropping the keyboard focus to `<body>`. I3: "Reload" re-read the flights but not the strip, which kept the old generation's prices. I4: the functional I1. Minors: M1, two clocks per render (`FilterBar` read its own); M2, `normalise` and `RULES` as two per-field tables; M3, the calendar's filters picked by hand; M4, `e2e/days.ts` copied the date helpers; M5, the local-day test proves nothing on a runner in UTC; M6, the failure test did not wait for the 503 to be answered, and the file was named after the strip; M7, `localDate` reached through a fake time; M8, optional accessibility notes (links instead of buttons; `aria-current` on a `span`).
- **Fix round 1**, red first in each case:
  - Functional I1 / code I4: e2e "explains a departure date it cannot search, typed in the form". Red on the running stack (the message never appeared); green with `noValidate` on the form (the picker still greys out the days outside `min` and `max`). Its first version asserted the URL had no date, which is wrong by design: an invalid filter goes into the URL and its field explains it, as `origin=MADR` does; it now asserts that no API call carries the day.
  - Code C1: "reports the impossible day … as a field error" (`2027-01-32`, `2027-13-01`, `2027-02-30`), red three times; green with `isDay`, which checks the day exists in the calendar.
  - Code I1 and M1: `today` is a required argument of `parseSearch` and a prop of `FilterBar`, read once by `SearchPage`; every test passes a fixed `TODAY` (a refactor, green throughout; the picker test no longer fakes the clock).
  - Code I2: "keeps the focus on a day picked with the keyboard", red (`Received element with focus: body`); green with `placeholderData: keepPreviousData`, so the week shown stays until the next one arrives and the picked day's button keeps the focus.
  - Code I3: "reads the prices again on Reload", red (one calendar request); green with "Reload" resetting every cached week under one exported key prefix.
  - Functional M1: the first strip test asserts a day without flights holds no button; checked by mutation (a clickable empty day: red).
  - Code M4: `e2e/days.ts` reuses `src/search/days.ts`. Code M5: Vitest runs in `Europe/Madrid` (`test.env.TZ`); checked with the UTC-getters mutation on a shell in `TZ=UTC`: red. Code M6: the failure test waits for the calendar query's error state, checked by mutation (`throwOnError`: red); the file is renamed `DateSearch.test.tsx`.
  - Functional M3: the plan's Q6 and Task 4 lines say today + 89 and why.
  - `npm run verify`: 202 tests green. The compose stack's frontend rebuilt; e2e search and accessibility in Chromium: 8 passed. One run in between failed the keyboard test from the real rate limit, after several runs within a minute; it passed alone and on the next run a minute later.
- **Recorded for the end-of-plan review:** code M2, M3, M7, M8 and the explicit `min`/`max` instead of the spread (M1's second half). **Functional M2, the highlighted day, is put to the user** below.
- **Re-review of fix round 1 (`f4fcb0e`): functional APPROVED, code APPROVED.** Both re-checked on the stack: impossible days leave the page up with the field's message; a keyboard pick keeps the focus; typed days out of range get the agreed messages and no API call. New Minors for the end-of-plan review: both reviewers, `keepPreviousData` also keeps the previous filters' week on screen for a moment after the filters change (keep it only when just `firstDate` changes); code N2, the search hook imports the calendar's key; code N3, the failure test reads TanStack's cache. Task 4 is done.

## Task 5 — documentation, measurements and the user manual

### Measurements on the 90-day inventory

The compose stack rebuilt from this branch on 2026-12-17 (the Mac, Docker Desktop, PostgreSQL 18 with its defaults). Its first run on the new dataset: **1,023,028 itineraries in 44.8 s** (`PUBLISHED`, generation 230), departures from 2026-12-17 to 2027-03-17 in UTC, **99 partitions** in the slot (98 day partitions and DEFAULT). Plan 5's runs took 34.9 to 41.6 s with twelve indexes on a host shared with another stack; this one shared the host with the reviewers' Gradle builds. Memory after the run (`docker stats`): app 487 MiB (heap `-Xmx512m`), PostgreSQL 428 MiB, mock-gds 247 MiB.

`EXPLAIN (ANALYZE, BUFFERS)` of the statement `KeysetQuery` builds, read-only, on the active slot `itinerary_a`, for each sort order × filter, the first page and the fiftieth (seek at the 980th row of that order), in two passes (the first cold for its partitions). The date is 2027-01-31, 45 days ahead. Times in ms; "Seq scan" says whether any plan node was a sequential scan. Code review M3 of Task 2 and I2 of Task 1 asked for these.

| Sort | Filter | Page | First pass | Second pass | Seq scan |
|---|---|---|---|---|---|
| price | none | 1 | 1.4 | 2.3 | no |
| price | none | 50 | 2.0 | 1.4 | no |
| price | origin MAD | 1 | 1.4 | 1.7 | no |
| price | origin MAD | 50 | 1.7 | 1.3 | no |
| price | route MAD-LHR | 1 | 18.5 | 1.1 | no |
| price | route MAD-LHR | 50 | 1.7 | 1.4 | no |
| price | carrier IB | 1 | 20.9 | 2.7 | no |
| price | carrier IB | 50 | 10.5 | 3.8 | no |
| price | destination JFK | 1 | 19.9 | 1.0 | no |
| price | date | 1 | 15.9 | 5.6 | no |
| price | date + origin MAD | 1 | 2.8 | 1.0 | no |
| price | date + route MAD-LHR | 1 | 3.1 | 0.3 | no |
| departure | none | 1 | 1.6 | 0.9 | no |
| departure | none | 50 | 4.9 | 0.9 | no |
| departure | origin MAD | 1 | 18.3 | 1.0 | no |
| departure | origin MAD | 50 | 2.4 | 1.2 | no |
| departure | route MAD-LHR | 1 | 16.7 | 1.3 | no |
| departure | route MAD-LHR | 50 | 17.6 | 1.8 | no |
| departure | carrier IB | 1 | 32.6 | 6.7 | no |
| departure | carrier IB | 50 | 13.6 | 8.0 | no |
| departure | destination JFK | 1 | 13.3 | 1.3 | no |
| departure | date | 1 | 10.0 | 3.2 | no |
| departure | date + origin MAD | 1 | 1.7 | 1.0 | no |
| departure | date + route MAD-LHR | 1 | 0.4 | 0.3 | no |
| duration | none | 1 | 2.4 | 0.8 | no |
| duration | none | 50 | 1.2 | 0.8 | no |
| duration | origin MAD | 1 | 12.4 | 0.9 | no |
| duration | origin MAD | 50 | 1.9 | 1.2 | no |
| duration | route MAD-LHR | 1 | 13.4 | 1.4 | no |
| duration | route MAD-LHR | 50 | 1.3 | 1.2 | no |
| duration | carrier IB | 1 | 10.3 | 3.8 | no |
| duration | carrier IB | 50 | 5.6 | 2.7 | no |
| duration | destination JFK | 1 | 12.4 | 0.9 | no |
| duration | date | 1 | 11.8 | 6.3 | no |
| duration | date + origin MAD | 1 | 1.2 | 1.0 | no |
| duration | date + route MAD-LHR | 1 | 2.9 | 0.3 | no |

The calendar's grouped read (seven days, 42 to 48 days ahead):

| Filter | First pass | Second pass |
|---|---|---|
| none | 30.5 | 23.8 |
| origin MAD | 10.8 | 4.1 |
| route MAD-LHR | 1.1 | 1.6 |

- **No regression from the larger number of partitions.** With about 98 day partitions instead of about 38, every search page stays between 0.3 and 33 ms cold and under 9 ms warm; no plan has a sequential scan. Plan 5 Task 13's slowest case, departure order with an origin and no destination (42 ms warm, 77 ms cold, before its origin index existed), now takes 1.0 to 18.3 ms. The fiftieth pages stay as fast as the first.
- **The date filter reads only the partitions around the day:** a date alone 3 to 16 ms; with an origin or a route about 1 ms warm.
- **The calendar** takes 24 to 31 ms with no filter, 4 to 11 ms with an origin, 1 to 2 ms with a route. On the 30-day data (Task 3) the unfiltered case took 75 to 131 ms: the same million itineraries now spread over three times as many days, so a week holds fewer rows. This is within "a few tens of milliseconds" (Q6's threshold), which supports the recommendation to leave the calendar uncached (pending with the user).

### Documentation and the user manual

- **Where it is:** the spec, `SOLUTION.md`, `docs/architecture/search-api.md` and `dashboard.md`, the README, `brief-scope` and the API's description went in with `7750241` (a commit meant only for the comments, which `git add -A` filled with the work in progress; a pushed `wip/` branch is not rewritten), and the user manual's text, screenshots and PDF in `acf4cbb`. `843f8a3` restored the manual's capture scripts, which that commit had run through the frontend's formatter by mistake.
- **The spec:** the date filter leaves §2's non-goals, with the reason it had been one and session 10's link; §4 defines the day as the origin's local day and the price calendar; §4.1 the 90-day window, recalibrated, and the three values that follow from it in one place (90 in the mocks and the dashboard, 97 partitions ahead, the alert below 94; Task 1's code review, M3); §4.3 and §6.2 about 90 partitions, with the measurement; §6.8 the date field and the strip.
- **`SOLUTION.md`:** "At a glance", a paragraph on the local day and the calendar (with the rejected alternatives: the UTC day, a date range), the partitions to today + 97, the merge across about 90 partitions with the new measurement, §7's assumptions (the 90-day window, the date's rules), the limit of 60 calendars a minute, and §8: what the scope guard missed and how it was found.
- **The API's description** names the calendar (`WebConfig`). `OpenApiContractTest.servedContractMatchesTheCommittedOne` went red when it changed, green once `openapi.json` was regenerated; `schema.d.ts` did not change.
- **`brief-scope`:** the date filter is no longer a non-goal; the quick reference lists the date filter and the price calendar as agreed (session 11). The lesson of session 10 (a counterpart to the scope guard, for what a domain expert expects) is not added to the skill: it is a process change the user has not asked for, so it is offered below.
- **The user manual:** a section "Choose the day you travel" with two new screenshots (`search-date.png`, `search-date-error.png`, taken by `capture-search.cjs`), the step list and the filters' sentence, the calendar's own limit, and Swagger's five endpoints (`capture-grafana-swagger.cjs` now takes the whole page, so the fifth group shows). The screenshots that show the filter bar, the admin screen, Grafana and Swagger were taken again on the rebuilt stack (`capture-search`, `capture-admin`, `capture-grafana-swagger`, `capture-limits`), and every alt text and caption that quotes their data was checked against its image and updated (prices, generation, seconds). `capture-outage` and `capture-alternative` were not run: their screenshots show neither the filter bar nor the API. The PDF was rebuilt (28 pages). The date field shows `12/31/2026` in the screenshots: the headless browser's en-US locale, as in every screenshot.

### Review (commits `7750241`, `843f8a3`, `acf4cbb`)

- **Functional reviewer: CHANGES REQUESTED.** I1: `SOLUTION.md` still said the partition alert fires below 34 days. I2: the manual's version line and its screenshots' provenance still named `v1.1.0`, and a sentence gave the old EDI–BOG layovers, so the progress report's "every caption checked" was not fully true (the PDF carried the same text). Minors: M1, the status line's labels and the confirmed price in the re-price table quoted the old images; M2, the manual's Swagger section left out the calendar's limit; M3, the spec's hourly count was for 30 days; M4, the README and `SOLUTION.md` did not give the 90-day run time; M5, "0.3 to 33 ms cold" (0.3 ms was a second pass, and "cold" only meant a first pass); M6, `SOLUTION.md` read as if the scope-guard counterpart had been built; M7, the docs describe the highlighted day, which is still with the user.
- **Code reviewer: CHANGES REQUESTED.** Important: a comment this branch added survived in `searchParams.ts` (its hunk also moved an existing comment, so the removal script kept it). Minors: two kept comments had gained new reasoning (`reload`'s Javadoc, the `rate-limit` block in `application.yaml`); `lastDay` read as ambiguous without its Javadoc; the new ports no longer said they throw `InventoryUnavailableException`; the local-day test no longer showed why it can fail; the pruning bounds looked redundant next to the local-day condition. Confirmed: no other comment added by the branch; the files it created hold none; the scripts differ from `main` only as intended.
- **Fix round 1:** the comment deleted; `reload`'s Javadoc back to `main`'s; the calendar's limit is the search's through a YAML anchor (`calendar: *search-limit`), so the added sentence went (`RateLimitConfigTest` still finds 60 a minute); `lastDay` renamed `lastDaySold`; `throws InventoryUnavailableException` on both ports' methods; the test asserts its own premise (`halfPastMidnight` is the 9th in UTC) before `localToday`; `FilterConditions.departingBetween` is `partitionsCovering` and `localDayBetween`, the SQL unchanged. Docs: 94 days in `SOLUTION.md`; the manual at `v1.3.0`, its screenshots' provenance (three from `v1.1.0`, whose screens did not change), the layovers (22 h 20 min in London, 1 h 35 min in Madrid), the status labels (18 and 13 min), €403.60, the calendar's limit in the Swagger section; 2,160 hourly partitions; the 44.8 s run in the README and `SOLUTION.md`; "0.4 to 33 ms on a first pass and under 9 ms on a second" in `SOLUTION.md`, the spec and `search-api.md`; the counterpart named "proposed to the user and pending". The PDF rebuilt. `npm run verify` (202) and `./gradlew build` (1,183) green. M7 waits for the user's answer on the highlighted day.

- **Re-review of fix round 1 (`19463fe`): functional APPROVED, code APPROVED.** The code reviewer re-checked that no comment added by the branch remains. Task 5 is done; all five tasks are approved.

## End-of-plan review

Dispatched about 19:55 on `main..HEAD`: `functional-reviewer`, `code-reviewer` and `risk-reviewer`, each on the whole change. Minors recorded by the per-task reviews are listed in their tasks' review sections, for this round.

### No comments in the code (the user's rule, 2026-12-17)

The user asked for no comments in the code: one that seems necessary means the code is not clean enough ([session 11](../../ai/sessions/11-date-filter.md)). Every comment this change had added was removed: all of them from the files it created, and the added ones from the files it modified, keeping the existing comments it only corrected (such as 37 → 97 days). Where a comment had explained something, the code now says it: `FilterConditions.earliestStartAnywhere` and `latestEndAnywhere` name the day's bounds at the widest offsets, and `FilterBar`'s `daysSold` names the picker's range. `npm run verify` (202 tests) and `./gradlew build` (1,183 tests) green. One run of the build failed `ProviderHttpTest.timesOutAStalledBody` in `adapters:providers`, which this change does not touch (an `InputStream` read on a stalled body under load); it passed three reruns and the next full build: a flaky test of its own, for the end-of-plan review.

## For the user to decide

- **Should the re-price alternative stay on the chosen day?** `RepriceItineraryService` still offers the next cheapest confirmable itinerary of the route on any day, as before the date filter (the user manual shows an alternative leaving on another day). Now that the customer picks the day, the alternative could be limited to the chosen itinerary's local departure day. Raised by the functional reviewer of Task 2; nothing changes until the user decides.
- **Re-review of fix round 1 (`edd60ff`): functional APPROVED** (code APPROVED on `22da6af`, production code unchanged since). Task 2 is done. Open for the end-of-plan review: code M3 (with Task 5's measurements). Pending for the user: the re-price alternative's day (asked on 2026-12-17).
- **Cache the calendar?** Measured above: 75–131 ms with no filter, 16–30 ms with an origin, 4–6 ms with a route. Q6 said to cache it through the search's mechanism if it took more than a few tens of milliseconds. The controller recommends not caching now (a new cache port and Valkey adapter with its failure handling, for a case the dashboard rarely shows: a date with no route) and measuring again in Task 5 on the 90-day inventory; Task 5 measured 24 to 31 ms there. Asked on 2026-12-17.
- **The highlighted day in the strip (an extra).** The strip marks the day being searched (`aria-current="date"`, shown inverted, like the chosen sort tab). Q6 did not name it; it tells a sighted and a screen-reader user which of the seven days the results are for. The controller recommends keeping it. Raised by the functional reviewer of Task 4.
- **A counterpart to the scope guard in `brief-scope` (an extra).** Session 10's lesson: before classing something as a non-goal, ask whether a user of the domain would expect it without being told, and if so treat it as a question for whoever owns the requirements, or state it in `SOLUTION.md`'s assumptions. Today the skill guards only against extras. Cost: a few lines in the skill and its quick reference. Left out unless the user approves.
