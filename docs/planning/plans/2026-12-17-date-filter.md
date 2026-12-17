# Date Filter Implementation Plan

> Every production change follows `superpowers:test-driven-development` and `CLAUDE.md`, one test at a time. Reviews: `functional-reviewer`, then `code-reviewer`, after every task, each with its own verdict; `risk-reviewer` on the whole diff before delivery (the user's protocol for changes after delivery).

**Goal:** a departure date filter on the search, a calendar of the lowest price per day around the chosen date, and an inventory that reaches three months ahead, so a customer can search the day they travel.

**Why:** the hiring team faulted the delivery for leaving the date filter out without verifying or communicating the assumption ([session 10](../../ai/sessions/10-unverified-date-filter-assumption.md)). The user reversed the non-goal on 2026-12-17 ([session 11](../../ai/sessions/11-date-filter.md)).

**Decided by the user (session 11, Q1–Q7):**
- Q1: `departureDate` is one exact day, in the origin airport's local time (the stored `departure_offset`), optional and combinable with the other four filters.
- Q2: an exact day plus a price calendar; no date range.
- Q3: the mocks' window grows from 30 to 90 days and is recalibrated to about one million itineraries (lower density), so the measured run time, memory and refresh figures stay valid.
- Q4: the API refuses only a malformed date (400); a past or far date returns no flights. The dashboard never lets the customer pick a day before today; a day past the horizon shows *"We can only show flights from today to 3 months ahead"* and the search is not sent.
- Q5: the horizon is 90 days: `windowDays = 90` in the mocks, `HORIZON_DAYS = 90` in the dashboard.
- Q6: the calendar shows only with a date chosen; seven days centred on it, shifted to stay within today and today + 90 (built as today to today + 89: the 90 days the providers sell, today included; Task 4, step 13); each day's lowest price under the same filters (sort ignored), "—" for a day without flights and not clickable; a click changes `departureDate`; `GET /api/itineraries/calendar` with the search's validated parameters, answering `[{date, lowestPrice | null}]` (built with `lowestPrice` left out on a day without flights, as `RepriceResponse` leaves out `previousPrice`, so the generated type is `lowestPrice?: Price`; Task 3); no cache until a measurement on the real volume asks for one, then through `SearchCache`; a failed calendar hides the strip and never breaks the search.
- Q7: one pull request from `wip/date-filter`, carrying session 10 too, merged with a merge commit, then tagged `v1.3.0`.
- Extras approved: the price calendar, the user manual's screenshots and PDF redone, the `v1.3.0` tag.

## Tasks

### Task 1 — A 90-day horizon at about one million itineraries
- `GeneratorConfig.defaults()`: `windowDays` 90; density lowered (`operatingProbability`, and the daily flights per route if needed) until `DatasetCoverageTest` finds 1M ± 5% again, with its other checks (single-airline share, every case of §4, generation under 5 s) still green.
- Partitions ahead: `PersistenceConfig.PARTITION_DAYS_AHEAD` 37 → 97 (90 + the 7 spare days of §4.3).
- Alert `PartitionHorizonShort`: `< 34` → `< 94`, with its promtool test.
- Tests first: a leg departs on the window's 90th day; the end-to-end run keeps partitions to 97 days ahead; the rule fires at 93 and not at 94.

### Task 2 — The `departureDate` filter in the API
- `SearchParameters`: `departureDate`, an ISO calendar date (`YYYY-MM-DD`, a real day), 400 otherwise with *"departureDate must be a date like 2027-02-14"*.
- `SearchCriteria` gains `Optional<LocalDate> departureDate`; `SearchKey` writes it (`-` when absent).
- `KeysetQuery`: two conditions, the UTC bounds of the local day widened by the widest offsets `ZoneOffset` allows (±18 h), so PostgreSQL prunes to the three day partitions around it, and the exact local day from `departure + departure_offset`.
- OpenAPI contract and `frontend/src/api/schema.d.ts` regenerated in the same commit.
- Tests: the parameter's parsing; the reader returns a flight leaving at 23:30 local on the day asked although it is the next day in UTC, and not the one before; the cache key differs by date; the contract test.

### Task 3 — The price calendar endpoint
- `GET /api/itineraries/calendar`: the search's filters (sort, cursor and limit excepted) and a required `firstDate`; it answers the seven days from `firstDate`, each with its lowest price under the filters or `null`. The dashboard computes `firstDate` (three days before the chosen one, shifted to stay within today and today + `HORIZON_DAYS`), because only the dashboard knows the horizon (Q5); the API stays free of it, and a day already gone simply has no price.
- A new inbound port and service in `application`, a grouped query in `adapters/persistence` on the active slot, the same rate limit and problem responses as the search.
- Measured on the real volume; cached through `SearchCache` only if it is slow.

### Task 4 — The dashboard
- A date field in the filter bar, kept in the URL; `min` today and `max` the last day sold, today + `HORIZON_DAYS` − 1, in the browser's local date.
- Validation: a past day is an error and the search is not sent; a day past the horizon shows *"We can only show flights from today to 3 months ahead"*.
- The calendar strip above the results when a date is chosen: seven days with their lowest price or "—"; a click changes the date; hidden if its request fails.
- Unit tests, an end-to-end test with Playwright and axe.

### Task 5 — Documentation, measurements and the manual
- Spec §2 (date filter out of the non-goals), §4, §4.1, §4.3, §6.8; the `brief-scope` skill; `SOLUTION.md` (the filters, §7 assumptions, the 30-day figures); `docs/architecture/search-api.md`, `dashboard.md`.
- A run on compose: the itinerary count, the run time, and the date and calendar queries' latency, recorded in the progress report. The search without a date is measured again too, since each slot now has about 98 day partitions instead of about 38: the 24 page combinations of plan 5 Task 13 (`EXPLAIN (ANALYZE, BUFFERS)`, first and fiftieth page, each sort order, no filter, an origin, a route, a carrier) and the origin-only and destination-only cases, compared with the recorded figures (Task 1's code review, I2).
- Spec §4.1 and §4.3 name the horizon's values and how they relate in one place: 90 days in the mocks and the dashboard, partitions 97 days ahead, the alert below 94 (Task 1's code review, M3).
- The user manual's text, screenshots and PDF redone with its scripts.

### Task 6 — The re-price alternative on the same day (the user's decision of 2026-12-17)
- When re-price cannot confirm the chosen itinerary, the alternative it offers leaves on the same local day as the chosen one (the search's `departureDate` condition on the route); with none confirmable that day, the answer is the usual `Unconfirmable` (503).
- Tests first in `RepriceItineraryServiceTest`, with the in-memory reader filtering by the departure's local day.
- Docs: spec §6.5, `SOLUTION.md`, `search-api.md`, the user manual's alternative (its text, and its screenshot taken again with `capture-alternative.cjs`).

## Delivery
One pull request, its review verdicts in a comment, merged with a merge commit once CI is green; then the tag `v1.3.0`. Evidence: [progress 2026-12-17](../progress/2026-12-17-date-filter.md).
