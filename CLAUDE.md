# CLAUDE.md — agent instructions for flight-aggregator

These rules apply to every AI agent (main session and subagents) working in this repository. They are versioned on purpose: the way the agent is configured is part of the solution.

## Source of truth
- Design: `docs/planning/design-spec.md`. Do not take design decisions on your own: if one blocks you, write it down as pending in the progress report and move on.
- Decision history: `docs/ai/sessions/`. Implementation plans: `docs/planning/plans/`. Progress reports: `docs/planning/progress/`.
- Documentation is split in three blocks, each indexed from `README.md`: `docs/architecture/` (what is built), `docs/planning/` (spec, plans, progress) and `docs/ai/` (how the agent is used); the user-facing manual, `docs/user-manual/`, sits apart from them. Add every new document to its block and to the README index.
- How the agent is used, and its skills, plugins and hooks: `docs/ai/README.md`.
- **Scope:** read `.claude/skills/brief-scope/SKILL.md` before proposing or building anything, and follow its output contract. Only what the brief requires or the user has decided goes in, each line with its source; every proposal ends with a "⚠ Extras — your call" section and a "❓ Domain-expected — to ask" section; extras stay out until the user approves them, and what any user of the domain expects is asked, never settled silently as a non-goal.

## Test-driven development (non-negotiable)
- Use the `superpowers:test-driven-development` skill for every production change.
- **One test at a time:** write one failing test → run it and confirm it fails **for the expected reason** → write the minimum code to pass → run the suite → refactor. Never write several tests ahead of the code.
- No production code without a failing test that requires it.
- Record the red → green evidence in the progress report of the day: the test, the failure message you saw, and what made it pass. Commits stay green (the full suite passes before every commit), so the evidence lives in the report, not in red commits.

## Before every commit
1. `./gradlew build` (full suite) is green before the last commit of a task, and before the controller integrates it; between a task's own commits, the tests of the modules it touches are enough (the user's decision of 2026-11-16, for speed; CI runs the full build on every push). If `spotlessCheck` fails, run `./gradlew spotlessApply` and build again. If the change touches `frontend/`, `npm run verify` in `frontend/` (typecheck, lint, format check, tests) is green too. A change that touches only `frontend/` runs `npm run verify` alone; the controller runs `./gradlew build` before integrating it, and CI runs it on every push (the user's decision of 2026-11-16, for speed). A change to `docs/architecture/openapi.json` regenerates `frontend/src/api/schema.d.ts` (`npm run api:generate`) in the same commit and runs both gates.
2. Review your own diff with the `thermo-nuclear-code-quality-review` skill and fix the findings. Look for an existing mechanism in the codebase or framework before adding a new one, and for anything that fails silently or leaves state non-atomic.
3. Small commits with clear messages. **No AI attribution of any kind** in commits or PRs (no `Co-Authored-By`, no "Generated with").

## Review protocol (plans executed with subagents)
Three reviewer subagents, defined in `.claude/agents/`, each with one concern:
- **After every task:** `functional-reviewer` (does it deliver what the brief, the spec and the plan ask, with no unapproved extras?) and `code-reviewer` (maintainability with the thermo-nuclear review, plus correctness).
  - From plan 5 on (the user's decision of 2026-11-15, to fit the delivery date): one reviewer per task acts as both, `functional-reviewer` then `code-reviewer`, and gives two verdicts. The end-of-plan review keeps three separate reviewers. Independent tasks may run in parallel in their own git worktrees; each is reviewed before it reaches `main`.
- **At the end of every plan:** all three on the whole plan's diff, adding `risk-reviewer` (security, data loss, silent failures, half-applied state, concurrency, resilience).
- A task moves on only when both of its reviewers say `APPROVED`; a plan closes only when all three do. Findings are fixed, or the user decides to accept them; record which in the progress report.
- From 2026-11-16 (the user's decision, for speed): the leaf tasks of plan 6 that no other task builds on (Tasks 6, 7 and 8) are integrated without a per-task review, after their gates and the controller's `./gradlew build`; the end-of-plan triple review covers them. Every other task keeps its per-task review.
- From 2026-11-16, about 10:02 (the user's decision, for speed): work is reviewed by group: each task keeps TDD and its gates, and one double reviewer (functional, then code) covers the whole group's range; one fix round only for a Critical or Important finding.
- A Minor finding never opens a fix round of its own: it is recorded and fixed in the end-of-plan review (the user's decision of 2026-11-15, to make the usage limits last). Only Critical and Important findings open a round.
- Why this split: `docs/ai/README.md`, "Review protocol".

## Pushing
- Only to the personal account: run `gh api user --jq .login` and push only if it prints `dromero001`. On a machine with direnv (the Mac), run it as `direnv exec . gh api user --jq .login`, because direnv selects the personal account there.
- From the delivery groups G3 and G4a on (the user's decision of 2026-11-16, about 18:15), a task or group reaches `main` through a pull request merged with a merge commit, carrying its review verdicts as a comment, so each increment is visible on GitHub; `wip/*` branches stay on GitHub as the record of each task's work.
- After every push, watch the CI run of the pushed head until it ends, and fix a red run before anything else: `gh run watch --exit-status <run id>`, with the id from `gh run list --workflow CI --commit <sha> --limit 1` (prefix both with `direnv exec .` on the Mac).

## Working from two machines
The work moves between a Mac and a Windows PC, so nothing may live on only one of them.
- **Start of a session:** `git pull --ff-only` before reading or changing anything, then `gh run list --workflow CI --branch main --limit 1` must show a green run before work starts; a red one is fixed first.
- **End of a session, or before switching machines:** commit and push. The open question or next step goes into the spec's open decisions or the day's progress report, never only into the conversation.
- **Windows:** the repository's scripts are bash; run them with Git Bash. Install `jq` (`winget install jqlang.jq`): the hook tests need it, and the git guard reads the command more precisely with it than from the raw hook input.

## Continuity (sessions can drop at any moment)
- **Push every finished task** and watch its CI run, instead of pushing only at the end of a plan. Update the private handoff page after every finished task and every user decision.
- **Record every user decision in the repository** (spec, plan or progress report) before moving on. Nothing that changes the design may live only in the conversation.
- **Continuation point:** [`docs/planning/continuation.md`](docs/planning/continuation.md) says what is in flight, where it lives and what comes next. Read it first on resuming. The controller rewrites it and pushes it at every checkpoint (a subagent dispatched or returned, a review verdict, a user decision, a task integrated), and copies there the open findings of every in-flight round, because briefs and review reports live in the git-ignored `.superpowers/sdd/`. A subagent whose dispatching session is gone is dead: re-dispatch it from that file.
- **Task branches on GitHub:** after each commit in a worktree, push its branch as `wip/<plan>-task-<n>` (CI does not run on them), so the other machine can take the task over. Never rewrite a pushed `wip/…` branch; once its task is on `main` it is obsolete, and only the user deletes remote branches.
- **On resuming,** compare the local commits with the day's progress report. A commit without recorded evidence, or a plan without recorded review verdicts, counts as open: run the missing reviews before building on it. Evidence re-established later is labelled "recorded after the fact by mutation".
- **Opened from the parent folder** (`~/IdeaProjects` instead of the repository): Claude Code does not load this repository's `.claude/`. The git guard runs only if the parent folder's settings also configure it; the reviewers run as general-purpose subagents told to act exactly as their file in `.claude/agents/`; the skills are read from `.claude/skills/`; the declared plugins must be installed for the user. Check all four at the start of the session. Why: [session 09](docs/ai/sessions/09-lost-sessions-and-recovery.md).

## Documenting AI usage
- Every relevant working session gets a file in `docs/ai/sessions/` (numbered, in English): goal, what happened, decisions, lesson.
- **Record each prompt that added value when it happens**, not at the end of the session: follow `.claude/skills/prompt-log/SKILL.md` (read it at the start of every session; from the parent folder it is not loaded automatically).
- Each session ends with a **"Prompts that added value"** section, holding only the prompts (the user's, or the briefs given to subagents) that changed the outcome: a challenge that exposed a wrong assumption, a framing that reshaped the design, a brief that made delegated work verifiable. For each prompt, quote or paraphrase it faithfully and say what it changed.
- Prompts are written in English. The working sessions were held in Spanish, so prompts are translated faithfully, keeping their meaning and tone.
- Leave out routine instructions ("commit and push", "document it", "go on"), and never invent or embellish a prompt.

## Conventions
- English everywhere: everything that is presented or documented (code, tests, logs, commit messages, docs, prompts, the dashboard and every user-facing text), even when the conversation with the agent happens in Spanish.
- Dependencies: the latest **stable GA** release, verified against a primary source (Maven Central `maven-metadata.xml`, official release pages) before pinning. A release counts as stable only once it is at least 14 days old (spec §6.1); no milestones or release candidates. Libraries managed by the Spring Boot BOM take the BOM version.
- Hexagonal boundaries: no framework or persistence types in the domain.
