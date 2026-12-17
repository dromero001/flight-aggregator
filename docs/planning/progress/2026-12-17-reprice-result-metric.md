# Progress 2026-12-17 — the re-price result metric

Plan: [re-price result metric](../plans/2026-12-17-reprice-result-metric.md). Decisions: [session 11](../../ai/sessions/11-date-filter.md).

## Task 1 — the reason, and the counter

### Evidence (red → green)

1. **An unconfirmable re-price says why.** `RepriceItineraryServiceTest.confirmsNothingWhenOnlyAnotherDayHasAConfirmableTrip` expects `Unconfirmable(NO_TRIP_THAT_DAY)`. Red: did not compile (`cannot find symbol`, no reason). Green: `RepriceResult.Unconfirmable(Reason reason)` with `NO_TRIP_THAT_DAY` and `NONE_CONFIRMED`; the service answers the first when the route has no other trip that day to try, the second when it had candidates and none was confirmed. The other three tests that expect an unconfirmable answer give the reason their scenario sets up (re-quoted legs that no longer connect, with no other trip: `NO_TRIP_THAT_DAY`; every provider down, and the quote budget spent, with candidates: `NONE_CONFIRMED`); the web adapter's test and `RepriceConfigTest` follow. Checked by mutation: the service always answering `NO_TRIP_THAT_DAY` turned the two `NONE_CONFIRMED` tests red, always `NONE_CONFIRMED` the two others; restored green. The HTTP answer is unchanged (`RepriceController` matches `Unconfirmable(var _)`).
2. **The counter.** `CountedRepriceItineraryTest.countsEachUnconfirmableRepriceUnderItsReason`. Red: did not compile (no `CountedRepriceItinerary`). Green: the decorator counts `reprice.result{result}` with the reason as the result.
3. **Every answer counted under its name.** `countsEveryOtherAnswerUnderItsName` (`CONFIRMED`, `PRICE_CHANGED`, `ALTERNATIVE`, `NONE_CONFIRMED`, `NOT_FOUND`). Red: four of five (`expected: 1.0 but was: 0.0`). Green: a `switch` over the sealed `RepriceResult`, so a new answer cannot compile uncounted.
4. **Wired.** `RepriceConfigTest.countsEachAnswerUnderItsResult`. Red: `expected: 1.0 but was: 0.0`. Green: `RepriceConfig` wraps the service in `CountedRepriceItinerary`; `declaresTheRepriceUseCase` expects the counted use case.
- `./gradlew build` green (1193 tests).
