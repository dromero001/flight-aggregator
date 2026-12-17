# Session 11 — A departure date filter and a 3-month horizon

- **Date:** 2026-12-17
- **Tooling:** Claude Code (Claude Opus 5.5) as the controller; reviewer subagents from `.claude/agents/`
- **Goal:** add the date filter the hiring team missed, and extend the generated inventory so a search finds flights up to three months ahead.

## Prompts that added value

- *"They criticised us very negatively because, among the filters, we had not included a date filter. Add the filter and extend the seeds as much as you need to have results up to 3 months ahead."*: reversed the non-goal "date filter" of the design spec §2 (the lesson of [session 10](10-unverified-date-filter-assumption.md)), and widened the mocks' rolling window from 30 days to about 90.
- *"Do your proposal as well as the extras. 1: yes"*: approved the scoped proposal and the four extras offered (a date range, a calendar of prices by day, the user manual's screenshots and PDF redone, a `v1.3.0` tag), and fixed the filter's meaning: one exact departure day, in the origin airport's local time (Q1).
- *"Exact day with a price calendar"*: chose option A of Q2, settling the clash between the exact day of Q1 and the approved date-range extra: one `departureDate` filter, and a strip with the cheapest price of each day around the chosen one that changes the date when clicked. The date range was dropped.
- *"Keep 1M across the 90 days"*: chose option A of Q3: the generator's density is lowered and recalibrated so the 90-day window still holds about a million itineraries, keeping the measured run time, memory and refresh figures valid; fewer flights per day and route is the accepted cost.
- *"400 only if it is malformed, but the option to enter a date earlier than the system's day must not be given. If it is more than 3 months ahead, say that the system can only provide flights between today and the following 3 months"*: settled Q4. The API refuses only a malformed date; a past or far date returns no flights. The dashboard never lets the customer pick a day before today, and a day past the horizon shows a message saying flights are only available from today to three months ahead.
- *"90 days, with the constant in the dashboard"*: settled Q5: the horizon is 90 days, `windowDays = 90` in the mocks and a `HORIZON_DAYS = 90` constant in the dashboard, which does not read it from the server.
- *"That works for me"* (on the price calendar's design): settled Q6. Only with a date chosen; seven days centred on it, shifted to stay within today and today + 90; each day's lowest price under the same filters, "—" for a day without flights; a click changes the date; `GET /api/itineraries/calendar` with the search's validated parameters; not cached until a measurement on the real volume asks for it, and then through `SearchCache`; a failed calendar hides the strip and never breaks the search.
