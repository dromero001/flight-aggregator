# Re-price Result Metric Implementation Plan

> Every production change follows `superpowers:test-driven-development` and `CLAUDE.md`, one test at a time, with no comments in the code. Reviews: `functional-reviewer`, then `code-reviewer`, after every task; `risk-reviewer` on the whole diff before delivery.

**Goal:** tell a thin route's unconfirmable re-prices from a provider outage on the team's dashboard. Since the date filter (`v1.3.0`), a re-price's alternative must leave on the chosen day, so on a route with few trips that day a single provider failure answers 503, as an outage of every provider does; the HTTP panel shows both as the same red (the risk review of the date filter's Task 6).

**Decided by the user (2026-12-17, [session 11](../../ai/sessions/11-date-filter.md)):** build the metric (an extra offered after `v1.3.0`); count each re-price's result and, for an unconfirmable one, its reason (Q1: A); for the rest, the controller's recommendations: a new panel "Re-price results" beside "HTTP requests" (Q2: A), no alert on it, tag `v1.4.0`.

**Design:** one counter, `reprice.result{result}`, one series per answer: `CONFIRMED`, `PRICE_CHANGED`, `ALTERNATIVE`, `NOT_FOUND`, and the 503 split by its reason, `NO_TRIP_THAT_DAY` (no other trip of the route that day to try) and `NONE_CONFIRMED` (candidates, none of which could be confirmed). A single tag keeps every series with the same label set, as Prometheus requires, and the cardinality at six.

## Tasks

### Task 1 — The reason, and the counter
- `RepriceResult.Unconfirmable` carries its reason; `RepriceItineraryService` sets `NO_TRIP_THAT_DAY` when the route has no other trip that day and `NONE_CONFIRMED` when it had candidates and none was confirmed. The HTTP answer is unchanged.
- A `CountedRepriceItinerary` decorator in `bootstrap/observability`, as `CountedItineraryRepository` counts `reprice.store`, counts `reprice.result{result}` for every answer; wired in `RepriceConfig`.

### Task 2 — The panel and the docs
- A Grafana panel "Re-price results": the rate of re-prices by result, stacked, the two unconfirmable reasons in their own colours; pinned in `GrafanaProvisioningTest`.
- `observability.md`, the README's dashboard paragraph, `SOLUTION.md`, `increments.md` (`v1.4.0`), and the user manual's Grafana section if it counts the panels.

## Delivery
One pull request from `wip/reprice-result-metric`, merged with a merge commit once CI is green, then tagged `v1.4.0`. Evidence: [progress](../progress/2026-12-17-reprice-result-metric.md).
