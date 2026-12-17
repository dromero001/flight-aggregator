# Progress 2026-12-17 — the date filter

Plan: [date filter and a 3-month horizon](../plans/2026-12-17-date-filter.md). Decisions: [session 11](../../ai/sessions/11-date-filter.md).

## Task 1 — a 90-day horizon at about one million itineraries

### Evidence (red → green)

1. **The window reaches the 90th day.** Test `DatasetGeneratorTest.theDefaultWindowReachesThreeMonthsAhead`: some leg departs on the clock's date + 89. Red: `Expecting any elements of: [Leg[…]]` to match, no leg on 2027-02-10 with `windowDays = 30`. Green: `windowDays = 90` in `GeneratorConfig.defaults()`.
2. **About one million itineraries again.** The existing `DatasetCoverageTest.yieldsAboutOneMillionItineraries` turned red with the wider window, as Q3 expected: `3162656L to be between [950000L, 1050000L]`. Green by lowering `operatingProbability` from 0.345 to 0.231 (tried 0.24: 1,113,571; 0.235: 1,051,210; 0.231: 1,005,854). The other eleven coverage checks stayed green. Statistics at 0.231 (clock 2026-11-13T12:00Z): 15,100 flights in the window; 14,968 sellable legs; direct 14,968, one stop 121,914, two stops 868,972, total **1,005,854**; single-airline direct and one-stop itineraries 42.1% (target about 40%); average flights per route in the 90 days: 49.6 to or from a hub, 32.1 others (about 0.55 and 0.36 a day, against about 0.82 and 0.54 before); generated in 77 ms. `mock-gds`: 202 tests green.
3. **Partitions to 97 days ahead.** Test `IngestionEndToEndTest.partitionsNinetySevenDaysAheadOfTheRunsDay` (was `…ThirtySeven…`). Red: `expected: "itinerary_b_20270324" but was: "itinerary_b_20270123"`. Green: `PersistenceConfig.PARTITION_DAYS_AHEAD` 37 → 97.
4. **The partition alert at 94.** The promtool tests of `PartitionHorizonShort` moved by 60 days (97 after a run, quiet at 94, firing at 93). Red: `exp: "The partitions reach only 93 days ahead"`, `got: []`. Green: `max(ingestion_partitions_days_ahead) < 94`.
5. **The Grafana tile follows the alert.** New test `GrafanaProvisioningTest.showsThePartitionHorizonRedWhereItsAlertFires` reads the rule's threshold and the Partitions tile's steps, so they cannot drift again. Red: `expected: 94 but was: 34`. Green: the tile's green step at 94.
