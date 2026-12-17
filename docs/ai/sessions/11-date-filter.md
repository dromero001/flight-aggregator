# Session 11 — A departure date filter and a 3-month horizon

- **Date:** 2026-12-17
- **Tooling:** Claude Code (Claude Opus 5.5) as the controller; reviewer subagents from `.claude/agents/`
- **Goal:** add the date filter the hiring team missed, and extend the generated inventory so a search finds flights up to three months ahead.

## Prompts that added value

- *"They criticised us very negatively because, among the filters, we had not included a date filter. Add the filter and extend the seeds as much as you need to have results up to 3 months ahead."*: reversed the non-goal "date filter" of the design spec §2 (the lesson of [session 10](10-unverified-date-filter-assumption.md)), and widened the mocks' rolling window from 30 days to about 90.
- *"Do your proposal as well as the extras. 1: yes"*: approved the scoped proposal and the four extras offered (a date range, a calendar of prices by day, the user manual's screenshots and PDF redone, a `v1.3.0` tag), and fixed the filter's meaning: one exact departure day, in the origin airport's local time (Q1).
- *"Exact day with a price calendar"*: chose option A of Q2, settling the clash between the exact day of Q1 and the approved date-range extra: one `departureDate` filter, and a strip with the cheapest price of each day around the chosen one that changes the date when clicked. The date range was dropped.
