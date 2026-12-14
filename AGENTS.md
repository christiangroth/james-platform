# Agent Instructions for james-platform

This file is the single source of truth for all coding agents (Claude Code, Codex, Copilot, Gemini/Antigravity, ...). Tool-specific files (`CLAUDE.md`)
only import or point to it. Keep everything an agent needs to know in this repository (here or under `docs/`), never only in a local agent memory.

## Agent Environment

- **JDK 25** (Temurin) is required.
- **`GHCR_PAT`** must be set: a GitHub token with `read:packages`, used by `settings.gradle.kts` to resolve the release-notes plugin, `quarkus-outbox` and the starter libraries from
  GitHub Packages (`maven.pkg.github.com`). Without it, Gradle fails at configuration time. In GitHub Actions it comes from the repository secret `GHCR_PAT`; in cloud
  agent environments set it as an environment variable; locally `GHCR_PAT=$(gh auth token)` works.
- The `@claude` GitHub Action (`.github/workflows/claude.yml`) and the Copilot coding agent (`.github/workflows/copilot-setup-steps.yml`) prepare exactly this
  environment.

## Build & Test Commands

```bash
# Run full build (includes tests and static analysis)
./gradlew build

# Run tests only
./gradlew test

# Start application in dev mode (live reload)
./gradlew :application-quarkus:quarkusDev
```

## Green Build Requirement for PRs

**Every PR must have a green CI build before merging into `main`.** `gradle.yml` runs the full build on every push, to any branch — there is no `branches: [main]` filter, so every commit is validated automatically.

- **Run `./gradlew build` locally before pushing** to catch failures before they show up in Actions.
- **CI must be green** on the PR branch before requesting or completing a merge into `main`.
- If CI fails on a PR, fix the underlying issue — do not skip CI.
- **Exception for time-limited agent sessions:** see "Running Gradle in Time-Limited Agent Sessions" below.

## Running Gradle in Time-Limited Agent Sessions

This applies whenever a single command execution is time-limited (e.g. the Claude Code GitHub Action, whose Bash tool has a hard execution ceiling of a few minutes per call). A full multi-module `./gradlew build` (all modules, tests, static analysis) can exceed that ceiling and gets killed at an inconsistent point from run to run — do not rely on it in this context.

- **Never background a Gradle invocation** (no `run_in_background` / async execution). A build that keeps running after its tool call is considered "timed out" produces results that cannot be trusted or awaited.
- **Scope the build to the module(s) you touched** for a fast, reliable local signal, e.g. `./gradlew :module-name:test` or `:module-name:compileKotlin` instead of the whole-repo `build`.
- **Push the branch and open the PR**, then rely on the `gradle.yml` workflow (triggered automatically on every push) as the authoritative full-build gate. Poll with `gh pr checks` (short, non-blocking calls) to confirm it goes green rather than reproducing the whole build locally.

## Agent Briefing (local Windows sessions)

Facts agents otherwise spend many tool calls rediscovering — read this instead of searching:

- **Run Gradle via `./scripts/gradle-scoped.ps1 <tasks...>`** (e.g. `./scripts/gradle-scoped.ps1 :domain-impl:test --tests '*ReportServiceTests'`). It sets `JAVA_HOME` to the Temurin 25 JDK in `~/.jdks`, takes the GitHub Packages credentials (`GITHUB_ACTOR`/`GHCR_PAT`) from `gh auth token`, and prints one line on success or only the failures (full log in a temp file). Plain `./gradlew` fails locally without those variables.
- **Modules:** `domain-api` (ports, models, errors), `domain-impl` (services, report/expression engine), `adapter-in-web` (JAX-RS resources, Qute templates under `src/main/resources/templates`, German texts in `src/main/resources/messages/*_de.properties` + message bundle interfaces in `i18n/`), `adapter-out-mongodb`, `adapter-in-outbox`, `application-quarkus` (Quarkus app + `@QuarkusTest` page/API tests).
- **Token JSON API** (`/api/v1`): DTOs in `ApiDtos.kt`/`ApiRequests.kt`; every response DTO must be registered in `JsonResponseReflectionConfig` for the native image (checked by `JsonResponseReflectionConfigTests`).
- **Line endings:** working copies are checked out with CRLF (`core.autocrlf`), commits are normalized to LF. Edit files with the Edit tool instead of string-replace scripts that assume `\n`.
- **Output size:** read files with an offset/limit or `grep -n` instead of whole, and filter command output (e.g. `gh pr checks` instead of full run logs).

## Task Completion

A task is only complete once:
1. The relevant tests/checks for the module(s) you touched are green (see above), and CI on the pushed branch is green or at least running.
2. Changes are committed and pushed.
3. A pull request is open via `gh pr create` — check first with `gh pr list --head <branch>` whether one already exists for the branch; if so, use `gh pr edit` instead of opening a second one.

Never end a task with "PR still to be opened" as an open item, and never end silently after a partial change. If a step fails (e.g. `git push` or `gh pr create`), retry (e.g. with a different branch name); if it still fails, state the failure and the reason explicitly in a comment. If, after investigation, no code change turns out to be needed, say so explicitly in a comment instead of ending without any response.

## Incremental Commits

Don't wait until the very end and bundle everything into one commit: commit and push after each self-contained step. As soon as the first meaningful commit is pushed, open a draft pull request (`gh pr create --draft`) and keep updating its description as work progresses; only take it out of draft once everything is done. This way, even an interrupted run leaves a visible trace instead of ending without one.

## Formatting

All code must follow the formatting rules in `.editorconfig`. The most important rules for Kotlin:

- **2-space indentation** (not 4), no tabs
- **LF line endings**
- **Max line length:** 180 characters
- **Insert final newline** in every file

Always format new and edited files according to `.editorconfig` before committing.

## Documentation

- **Architecture:** [docs/arc42/arc42.md](docs/arc42/arc42.md)
- **Architecture decision records:** [docs/adr](docs/adr)
- **Concepts & plans:** [docs/plans](docs/plans) — proposals and implementation plans for work not yet built
- **Architect role guidelines:** [docs/coding-guidelines/role-architect.md](docs/coding-guidelines/role-architect.md)
- **Backend developer role guidelines:** [docs/coding-guidelines/role-backend-developer.md](docs/coding-guidelines/role-backend-developer.md)
- **Frontend developer role guidelines:** [docs/coding-guidelines/role-frontend-developer.md](docs/coding-guidelines/role-frontend-developer.md)
- **Test engineer role guidelines:** [docs/coding-guidelines/role-test-engineer.md](docs/coding-guidelines/role-test-engineer.md)

## Keeping Documentation Current

Documentation updates are part of a feature PR's definition of done, not a follow-up cleanup task:

- **README & arc42:** When a PR ships a user-visible feature, update the README feature list and the relevant section of `docs/arc42/arc42.md` in the *same* PR — or explicitly note in the PR why no doc change is needed.
- **New ADRs:** When adding an ADR, add its entry to the ADR summary table in `docs/arc42/arc42.md` in the same PR.
- **Status banners:** Docs that carry a "not yet implemented" / proposal status (see "Concepts & Plans" below) must be updated or removed in the same PR that ships the corresponding feature — not left stale for a later cleanup pass.
- **Before deleting a doc file:** grep the whole repo (docs, ADRs, KDoc/comments in `domain-api`, `domain-impl`, etc.) for the file name/path and remove or update every reference in the same commit that deletes the file.

## Concepts & Plans

- Collect proposals, concepts, and implementation plans for work that isn't built yet in `docs/plans/` — not directly under `docs/`, and not under `docs/coding-guidelines/`.
- `docs/coding-guidelines/` is for role guidelines only (architect, backend developer, frontend developer, test engineer) — design/architecture proposals don't belong there.
- Once a plan in `docs/plans/` has been implemented, delete it rather than leaving it as stale documentation (see "Keeping Documentation Current" above). If any of its content should live on as reference architecture, fold that into `docs/arc42/arc42.md` or an ADR as part of the same PR.

## Creating GitHub Issues

When creating GitHub issues (e.g. when breaking down work or filing follow-ups):

- **Milestone:** Assign an existing milestone if one fits. If none fits, explicitly state in the issue that no matching milestone exists — do not leave it unassigned without comment.
- **Splitting larger work:** When a larger piece of work is broken down into multiple smaller, individually releasable issues, give all of them a shared title prefix and a counter suffix, e.g. `Import UI Redesign (1/4)`, `Import UI Redesign (2/4)`.
- **Releasable in isolation:** Every issue must be releasable on its own — it must not depend on other open issues being merged first to be safely shippable.
- **No labels:** Never add labels to issues and never create labels in the repository. Classify via a title prefix instead, e.g. `Idee: ...` for ideas that are
  not yet a task.

## Pull Requests & Merging

- Always branch from and target `main`. Never stack PRs on top of other PR branches: the pipeline only builds releases and deploys from `main`, so a PR merged into
  another feature branch silently never ships.
- Merging is done by the maintainer. Only merge yourself when explicitly asked to ("merge when green"): wait for CI with `gh pr checks <n> --watch --fail-fast`,
  then `gh pr merge <n> --squash --delete-branch`. Never change repository settings (e.g. auto-merge) to get a PR merged.

## Documentation Rules

- ADRs and architecture docs are self-contained: never name or link other projects or repositories, even if an idea was inspired by one. Describe decisions as
  motivated by this project's own needs.
- Never write secrets, tokens, passwords or local machine paths into files, commits, issues or PRs.

## Release Note Snippets

**A snippet is mandatory for every branch, even for purely internal changes** (only exception: dashboard-only branches, see below). The `releasenotesGenerate` task (part of `./gradlew build`)
fails on every branch except `main` and `dependabot/*` if no snippet exists. The content rules below decide *what* to write, not *whether* to write one.

**Snippet filename:** `docs/releasenotes/snippets/{branch-last-segment}-{type}.md` where `{type}` is one of `bugfix` or `feature`.

**Dashboard-only changes:** A branch that only changes files under `monitoring/grafana/` needs no snippet. The CI path filter skips build and release for it and only provisions the dashboards, so the snippet would just wait for the next release. Keep such branches free of other changes, otherwise the full build and release run.

**Snippet content:** Briefly describe what was changed or added on the branch. Each line should follow the pattern `* Description of the change.` Feel free to use multiple short lines, describing the change without technical detail. Only include **user-facing or dependency changes** in release notes. Do not add implementation details, refactoring notes, or internal structural changes (e.g. package renames, build task additions).

**Type selection:** Use `feature` for new user-facing functionality. Use `bugfix` for fixes and chore/internal changes (e.g. refactoring, configuration restructuring, dependency updates).
