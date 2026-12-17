# Session 11 — A departure date filter and a 3-month horizon

- **Date:** 2026-12-17
- **Tooling:** Claude Code (Claude Opus 5.5) as the controller; reviewer subagents from `.claude/agents/`
- **Goal:** add the date filter the hiring team missed, and extend the generated inventory so a search finds flights up to three months ahead.

## Prompts that added value

- *"They criticised us very negatively because, among the filters, we had not included a date filter. Add the filter and extend the seeds as much as you need to have results up to 3 months ahead."*: reversed the non-goal "date filter" of the design spec §2 (the lesson of [session 10](10-unverified-date-filter-assumption.md)), and widened the mocks' rolling window from 30 days to about 90.
