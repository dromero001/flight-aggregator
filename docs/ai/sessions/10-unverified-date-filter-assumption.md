# Session 10 — An assumption recorded but never verified: no date filter

- **Date:** 2026-12-15
- **Tooling:** Claude Code (Claude Opus 5.5)
- **Goal:** check a point of the hiring team's feedback on the delivery against the repository, and record the lesson.

## 1. The feedback

The hiring team pointed out that the search has no date filter, and that it was treated as out of scope without verifying the assumption or communicating it.

## 2. What the repository shows

The decision was written down, but only where the evaluator would not look, and never with a reason:

- [Session 01](01-requirements-clarification.md) settles it in one line of the ambiguity table: "Date filter — Not requested, so not implemented". It was resolved internally, not asked.
- The clarification email had four questions. The fourth was about the search filters (are Origin, Destination, Max Price and Carrier mandatory?), the natural place to ask whether a date filter was expected. It was not asked.
- The [design spec](../../planning/design-spec.md#2-goals-non-goals-anti-goals) lists "date filter" among the non-goals, with no reason. [`brief-scope`](../../../.claude/skills/brief-scope/SKILL.md) turned that line into a rule: "Never propose these".
- `SOLUTION.md` §7, "Assumptions and limitations", lists one-way trips, euros, two stops, no codeshare and the 30-day window, but not the missing date filter. Its only mention is in §8, where a date filter in the first dashboard sketch is shown as scope creep the scope guard stopped. To a reader, a gap in the core search reads as an extra that was avoided.
- The [user manual](../../user-manual/README.md) says "There is no date filter", again without a reason.

## 3. Why it happened

The brief names four filters, and the project's strongest guard was against adding what the brief does not name ([session 05](05-scope-guard-and-agent-skills.md)). That guard worked: it stopped unrequested features. But it had no counterpart for the opposite case, a feature any domain expert expects by default. For a flight search, the travel date is the first thing a customer enters. "Not in the brief" was applied to it the same way as to a stops filter or popular-route chips, and the label "non-goal" closed the question instead of keeping it open.

## 4. Lesson

An assumption that departs from what the domain expects by default is not settled by recording it internally. It is either asked of whoever owns the requirements, while there is still a question to ask, or stated in the document the evaluator reads (`SOLUTION.md`, assumptions), with its reason and the cost of adding it later. A scope guard against extras needs a counterpart: before marking something as a non-goal, ask whether a user of the domain would expect it without being told, and if so, treat it as a question, not a scope decision.

## Prompts that added value

- *"Is it true that we didn't document the assumption of not filtering by dates?"*: checked the feedback against the repository instead of accepting or dismissing it. It showed that the assumption was recorded in the planning documents but never asked of the hiring team, never justified, and missing from `SOLUTION.md` §7, where the evaluator reads the assumptions.
