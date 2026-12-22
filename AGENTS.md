# Koski - Agent Instructions

## Project Overview

Koski is a Finnish national education data repository system that stores and manages student records (opiskeluoikeus), qualifications, and achievements across all education levels. It includes Valpas, a compulsory education monitoring service.

**Primary language**: Finnish (commit messages, documentation, UI text)
**Code language**: Finnish is preferred but English can be used where appropriate or where English has already been used in that context (variable names, function names, comments)

## Tech Stack

### Backend
- **Scala 2.13** with Scalatra web framework
- **PostgreSQL 15** database
- **OpenSearch** for indexing/search
- **Slick** for database access
- **Flyway** for database migrations
- **Maven** for build
- **IntelliJ IDEA** for development environment and running/debugging test configurations

### Frontend
- **Koski UI** (`web/`): TypeScript, React 16, Webpack, Bacon.js, LESS
- **Valpas UI** (`valpas-web/`): TypeScript, React 19, Parcel bundler
- Package manager: **pnpm**

## Quick Commands

```bash
# Start development databases (PostgreSQL + OpenSearch)
make docker-dbs

# Build and run
make build               # Build entire application
make run                 # Run application (http://localhost:7021/koski/virkailija)
make watch               # Watch frontend for changes

make front               # One-shot frontend build in prod mode (non-watching; use after editing web/app/ to refresh bundles)

# Testing
make test                # Run all tests
make backtest            # Backend tests only
make js-unit-test        # Frontend unit tests
make fronttest           # Mocha browser tests
make integrationtest     # Playwright browser tests

# Code quality
make lint                # Typecheck, lint and format; fix what can be fixed
make lint-check          # Same checks without writing
make format              # Fix formatting only (all packages and mock data)
make format-check        # Check formatting only
make scalafix            # Lint Scala with Scalafix (.scalafix.conf); fix what can be fixed
make scalafix-check      # Same checks without writing (run in CI)

# Other useful commands
make ts-types            # Regenerate TypeScript types from Scala schema
make reset-raportointikanta  # Reset reporting database
```

## Project Structure

```
src/main/scala/fi/oph/koski/   # Backend Scala code
├── schema/                     # Data models (Opiskeluoikeus, Suoritus, etc.)
├── opiskeluoikeus/            # Study right management
├── oppija/                    # Student management
├── henkilo/                   # Person data (from external registry)
├── organisaatio/              # Organization management
├── validation/                # Data validation
├── raportit/                  # Reports
├── tiedonsiirto/              # Data transfers
├── valpas/                    # Compulsory education monitoring
├── koskiuser/                 # Authentication/authorization
└── ...                        # 70+ other modules

web/app/                       # Koski frontend
├── editor/                    # Main editor components
├── omattiedot/                # Student self-service
├── uusiopiskeluoikeus/        # New study right creation
├── types/fi/oph/koski/        # Generated TypeScript types (don't edit manually)
└── ...

valpas-web/src/                # Valpas frontend (separate React app)
```

## Code Style

### General
- **Indentation**: 2 spaces (all languages)
- **Line endings**: LF
- **Trailing whitespace**: None
- **Final newline**: Required
- **Never guess a reason.** In code comments, commit messages and PR descriptions, state why something is done only if you know it from a source: the ticket, the person who asked, documentation or the code itself. If you don't know the reason, leave it out or ask

### Scala
- Scalafix enforces the rules in `.scalafix.conf` (tests: `.scalafix-test.conf`, which extends it and allows `println`); run `make scalafix` after changes. Silence a justified hit with `// scalafix:ok <Rule>` on that line
- Compiling rewrites source files to fix some compiler warnings (`-quickfix` in `pom.xml`); CI fails on them instead
- No `println` statements in main code
- No `return` statements (including mid-function early returns — use idiomatic control flow instead)
- Class names: PascalCase
- Use `@Description`, `@KoodistoUri`, and other schema annotations for data models
- When adding a new parameter with a default value to an existing function, check all call sites and evaluate whether they should pass the real value instead of relying on the default. The compiler won't warn about missing values.
- Keep comments minimal. Prefer a clear function/val name over a comment restating what the code does; add a comment only when the *why* isn't obvious from the code itself (e.g. a non-obvious business rule or a gotcha).

### TypeScript/JavaScript
- Use TypeScript for new code
- Prettier for formatting: each package has its own; run it in the package directory (e.g. `pnpm --dir web exec prettier --write app/foo.tsx`), not from the repo root, where it silently skips package files
- ESLint for linting
- Don't edit files in `web/app/types/fi/oph/koski/` - these are generated

### Commit Messages
- Written in **Finnish**
- Often reference ticket numbers (e.g., `TOR-2400`, `TOR-XXXX`), ask for it if not yet known
- Format: Short description of what was done in the first line, more elaborate description and context below
- Keep the body dense: only the *why* that isn't obvious from the diff, not a restatement of *what* changed. Cut narration and spelled-out inferences — aim to cut a first draft by half to two-thirds.
- Skip AI-tool session/URL footers (e.g. a `Claude-Session:` line) — they rot and add no value to `git log`. A plain `Co-Authored-By: <tool>` line is enough.
- Examples:
  - `Päivitä puppeteer-versio kansalaisen smoketesteissä`
  - `Lisää uudet esimerkkioppijat testeihin`
  - `fix: try recursive pnpm install`

## Testing

### IntelliJ IDEA MCP

If I have IntelliJ IDEA MCP configured: Use it for building, running and debugging backend tests. Do this instead of the
command line approach detailed below and don't fall back by default to using command line when IntelliJ IDEA MCP server calls
fail.

Use maxLinesCount: 100, truncateMode: "END" parameters. The default output won't fit in context.

If a specific configuration for the single test or suite is not available, ask me to run it first time manually,
and then later it is available.

### Backend Tests
Location: `src/test/scala/fi/oph/koski/`

Run specific test suite:
```bash
mvn test -Dsuites="fi.oph.koski.schema.SerializationSpec"
```

Several suites at once — **separate them with commas, never spaces**:
```bash
mvn test -Dsuites="fi.oph.koski.schema.SerializationSpec,fi.oph.koski.virta.VirtaXMLConverterSpec"
```
A space-separated list matches no suite, runs **zero tests, and still reports `BUILD SUCCESS`** — a green that verified nothing. Always check the `Tests: succeeded N` line, not just the build result.

A misspelled or non-existent suite name fails differently: `*** RUN ABORTED ***` with `ClassNotFoundException`, **before any suite runs**, so the other suites in the same command are silently skipped too.

**New test package** (a spec in a directory with no tests yet): add the package to one of the backend job lists in `.github/workflows/tests.yml` and to the Makefile `backtest` list, or `GithubActionsSpec` fails in CI. Check locally with `-Dsuites="fi.oph.koski.migration.GithubActionsSpec"` (the file lives under `meta/` but declares package `migration`).

**Important:** `BackwardCompatibilitySpec` compares each documentation `Example` against a stored JSON snapshot under `src/test/resources/backwardcompatibility/`, matched by sanitized example name. When you **rename or change the data of an `Example`** (e.g. in `documentation/Examples*.scala`), regenerate its snapshot: run `BackwardCompatibilitySpec` locally — it writes a new dated file — and commit it. CI fails if the snapshot is missing (it refuses to write on CI). If you renamed the example, also delete the now-orphaned old snapshot.

Older dated snapshots are kept and still run through `KoskiValidator`, so a **new validation rule** can make them fail. Don't delete them: add `"ignoreKoskiValidator" : true` as a top-level field to each rejected file. Deserialization and the roundtrip check still run.

`MigrationSpec` stores a checksum of every file under `raportointikanta/`, so **any edit there fails it**, even a rename that can't touch the reporting schema. Run it after a cross-cutting rename or `sed` over `src/main`. To update a checksum, copy the `nykyinen` value from the failure; it isn't a plain `md5sum` of the file.

**A spec that leaves fixture data changed mixes in `DirtiesFixtures`**, which resets the fixtures in `afterAll`. The suites of one run (one CI job, or one local `-Dsuites` list) share the database and nothing resets it between them, so specs that only read assume the previous suite left the defaults. Resetting only in `beforeAll` is not enough. Replacing just your own test oppija's opiskeluoikeudet with `setupOppijaWithOpiskeluoikeus` needs no reset. A spec that passes alone but fails after another suite is usually reading what that suite left behind.

`resetFixtures()` clears the caches but doesn't reload the reporting database: reporting specs call `reloadRaportointikanta()` themselves, and that reload doesn't clear caches.

### Frontend Tests
- **Mocha browser tests**: `web/test/` - run with `make fronttest`
- **Vitest unit tests**: `web/test/unit-test/*.test.ts` - run with `make js-unit-test`
- **Playwright tests**: `web/test/e2e/` - run with `make integrationtest`
- **Valpas Jest tests**: `valpas-web/test/` - run with `make valpas-fronttest-*`
- **UI feature flags** (`hasFeatureFlag`, e.g. a report's `guard` in `web/app/raportit/Raportit.jsx`): the URL parameter needs a value, `?vstraportit=1`, not a bare `?vstraportit` — `web/app/util/location.js` rewrites the URL on startup and drops empty-valued parameters. A localStorage key named after the flag works too.

### Test Users
Test users are defined in `src/main/scala/fi/oph/koski/koskiuser/MockUsers.scala`
Default test user: username "pää", password "pää"
Test students for Koski local development are defined in `src/main/scala/fi/oph/koski/henkilo/KoskiSpecificMockOppijat.scala`
Test students for Valpas local development are defined in `src/main/scala/fi/oph/koski/valpas/opiskeluoikeusfixture/ValpasMockOppijat.scala`

**Important:** New mock oppijat in `KoskiSpecificMockOppijat` and `ValpasMockOppijat` must be added at the **end** of the list, not in the middle. Oppija OIDs are generated sequentially, so inserting in the middle shifts all subsequent OIDs and breaks fixture data and UI tests.

**Important:** A new mock oppija *with a fixture opiskeluoikeus* also breaks specs that have nothing to do with your change, because several assert exact counts or run every example end to end. Run at least these before considering the work done:

- `OppijaExamplesTest` — PUTs every `Examples` entry through the real API, so it validates henkilötiedot too. `Hetu.scala` rejects a hetu whose yksilönumero starts with 9 (900–999 is the synthetic range), so generate from 002–899 and check the tunnus isn't already in use.
- `MassaluovutusSpec` — asserts exact result-file counts (`complete.files should have length N`). A new opiskeluoikeus enters a query's results when its `alkamispäivä` falls after that query's `alkanutAikaisintaan`.
- `BackwardCompatibilitySpec` — a mock oppija's henkilötiedot end up in the snapshot, so changing e.g. a hetu is a change to the `Example`'s data (see Backend Tests above).

Because the OIDs are deterministic, Playwright/e2e tests can hardcode a fixture oppija's OID (the existing `perusopetus-v2-*.spec.ts` specs do this). To find the OID for an oppija that doesn't pin one explicitly, resolve it once against the running app, e.g. `curl -u pää:pää -X POST localhost:7021/koski/api/henkilo/search -H 'Content-Type: application/json' -d '{"query":"Sukunimi"}'`.

## Database

### Local Development
Three databases are used:
- `koski` - main application data
- `valpas` - Valpas-specific data
- `raportointikanta` - reporting database

Test versions: `koski_test`, `valpas_test`, `raportointikanta_test`

### Migrations
Located in: `src/main/resources/db/migration/`
Migrations run automatically on application startup.

**Important:** When adding a new migration file, update the expected file count in `src/test/scala/fi/oph/koski/migration/MigrationSpec.scala` (`MigrationSpec`).

### Connect to local DB
```bash
psql -h localhost koski oph
```

## Dependency vulnerabilities and overrides

When Trivy or an advisory flags a transitive dependency, **do not reach for an override first** (`pnpm.overrides`, or a Maven `<dependencyManagement>` entry). An override is permanent residue: Renovate treats it as a dependency of its own and raises PRs for it forever, long after the parent has caught up, and it can only be removed by hand. Fix the parent first; override only when the parent can't reach a fixed version, and remove the override once it can.

### pnpm

In TOR-2696, three pins (`"js-yaml": "4.3.0"`) were themselves holding a HIGH-severity version in place — the override *was* the vulnerability.

Work through this order:

1. **Is the lockfile just stale?** Check the parent's declared range (`npm view <parent>@<version> dependencies`). If it already permits a fixed version, the fix is a lockfile bump — `pnpm -C <dir> update <pkg> --lockfile-only --ignore-scripts` — with no manifest change. This covers the large majority of findings; 17 of the 18 overrides audited in TOR-2696 were this case.
2. **Has the parent shipped a release that permits the fix?** Then bump the parent, not the child.
3. **Only when the parent's range genuinely cannot reach a fixed version** does an override earn its place. Example: `copy-webpack-plugin@13.0.1` declares `serialize-javascript: ^6.0.2` and the fix is in 7.x — no resolution reaches it. Prefer a caret range (`^7.0.3`) over an exact pin, and never an unbounded `>=`.

Removing an override is not enough on its own: pnpm keeps a lockfile resolution that still satisfies its parent, so the package also needs an explicit `pnpm update`.

**If you are adding a third override in as many months, stop.** The question is not "which version do I pin" but "why is the lockfile never refreshed?" Renovate's `lockFileMaintenance` is the only mechanism that reaches dependencies absent from every `package.json` — Renovate will not create overrides for you, and the `transitiveRemediation` option that once did has been removed with no replacement. That job went silent between 2026-06-08 and 2026-08-07, which is what produced the override pile-up. Check the Dependency Dashboard (issue #3939) and the Mend job logs before adding a workaround.

### Maven

Maven has no version ranges or lockfile refresh: a transitive version changes only when the parent releases. So first check whether a newer parent brings a fixed version and bump that. Otherwise:

- **Override in `<dependencyManagement>`.**
- **Comment each override with its reason (CVE id) and the parent that brings it in.**
- **Remove the override once the parent catches up.**

## Key Patterns

### Data Model
- `Opiskeluoikeus` - Study right (main entity)
- `Suoritus` - Completion/achievement
- `Oppija` - Student (stored in external person registry)
- Use schema annotations for validation and documentation

### External Integrations
- **Oppijanumerorekisteri** - Person data
- **Organisaatiopalvelu** - Organization data
- **Koodistopalvelu** - Code values
- **ePerusteet** - Curriculum data
- **Virta** - University data
- **YTR** - Matriculation exam data

**HTTP client retries:** `Http.retryingClient` (also the default behind `Http(root, name)` and `VirkailijaHttpClient`) retries only idempotent methods, so it never retries a POST. For read-only POSTs, such as SOAP queries or searches with a request body, use `Http.unsafeRetryingClient`. "Unsafe" means it retries regardless of method, so use it only when a duplicate request is harmless.

### Configuration
- Default config: `src/main/resources/reference.conf`
- Override with: `-Dconfig.resource=myconfig.conf`
- Local dev runs with mocked external services by default
- Every `reference.conf` key must also exist in AppConfig in Dev, QA and Prod. Add a new key there first with `tools/koskiConfig.sh` in koski-aws-infra: PR CI checks QA, and each deploy stops if its target environment is missing a key. `scripts/yhdista-appconfig.sh` fills in missing keys with their defaults and orders the file like `reference.conf`.
- Changing a value in `reference.conf` doesn't change the cloud, because AppConfig overrides it; change the value in AppConfig in each environment too.
- A key that only local runs and tests read (local DB login, mock credentials, localstack endpoints) goes to `src/main/conf/local.conf`, not `reference.conf`. The cloud never loads that file, so the key isn't needed in AppConfig, and cloud code reading it fails with `ConfigException.Missing`. A spec fails if a key is in both files.

## Common Tasks

### Adding a new field to schema
1. Update Scala case class in `schema/`
2. Add localization keys (see *Updating localizations* below) — `KoskiSpecificSchemaLocalizationSpec`
   fails without them
3. Run `make ts-types` to regenerate TypeScript types
4. Add database migration if persisted
5. Update validation if needed
6. Korkeakoulu fields also need `@VirtaSource("<Virta path>", "<rule>")` or
   `@VirtaDerived("<how Koski sets it>")` — `VirtaSourceCoverageSpec` fails without one. Transcribe
   from `VirtaXMLConverter`, not from the Virta XSD, and write `@Description` before `@Virta*`.
7. Record the change for data-transfer partners in `tiedonsiirtoprotokollan_muutoshistoria.md`
   (repo root): a dated section, newest first, bullets in Finnish.

### Changing validation rules
Record every new or changed rule in `validaation_muutoshistoria.md` (repo root), under a dated
section, newest first, bullets in Finnish. Neither history file mentions its own name in its
content, so grep for the rule's wording or look at `git log -- <file>` for examples, not for
"muutoshistoria".

A validation date in `validaatiot.*` lives in AppConfig too: changing it in `reference.conf` alone doesn't
reach the cloud (see *Configuration*).

### Changelog checks in CI
CI (`scripts/checkdoc_*.sh`) fails a branch based only on which paths it changes, even if users see no difference:

| Branch changes | Must also change |
|---|---|
| `src/main/scala/fi/oph/koski/schema` | `tiedonsiirtoprotokollan_muutoshistoria.md` |
| `koski/validation`, `koski/eperusteetvalidation`, `api/OppijaValidation*` (test-only changes count too) | `validaation_muutoshistoria.md` |
| Koski or Valpas migrations, `RaportointiDatabase` | the DB docs (`make db-docs`) |

If nothing changes for data-transfer partners, add a line `TOR-XXXX - <reason>` to
`.github/skip_tiedonsiirtoprotokollan_muutoshistoria.md` or `.github/skip_validaation_muutoshistoria.md`
instead. A schema change that narrows what is accepted (an enum or koodisto) is also a validation change and
belongs in both files. Run `make checkdoc_schema checkdoc_validation checkdoc_dbdocs` before handing over a
branch.

### Updating localizations
Localizations are served by the Lokalisointipalvelu service, which gets its data from Tolgee.
The repo mirrors it in two files: `src/main/resources/mockdata/lokalisointi/koski.json` (all
languages — what local dev and tests read) and
`src/main/resources/localization/koski-default-texts.json` (Finnish only — the key list and the
fallback). Valpas has the same pair under `src/main/resources/valpas/`.

- **New key** → add it to `koski-default-texts.json`. On startup the app creates in the service
  any key present there but missing from it — but only with the Finnish text, publishing `sv`
  and `en` as empty strings. Swedish and English for a new key must therefore be added in Tolgee
  as well. Until production has the key, a refresh keeps it and its mockdata translations; after
  that, production's values win. Put the key in its sorted place: keys are ordered by their letters
  and digits only, ignoring case and accents (`"Lisää koe"` sorts as `lisaakoe`), the order
  Lokalisointipalvelu returns them in. `DefaultTextsSpec` checks it.
- **Changed text on an existing key** → do **both**: commit the new value to the repo *and* edit
  it in Tolgee. Neither half is enough on its own. `LocalizationRepository.init` only *creates*
  keys missing from the service (`localization.create`) and never updates the value of one that
  already exists — so a repo-only edit never reaches production and the next
  `scripts/fetch_prod_localizations.sh` run reverts it (its report lists the revert), while a
  Tolgee-only edit leaves local dev and tests on the old text until someone refreshes.
- **Deleted key** → delete it from both repo files; a refresh leaves out keys the default texts
  have deleted (its report lists them). The key stays in Tolgee and production, though. Delete it
  in Tolgee only once production runs a version without it, then copy the localizations from QA to
  production: in QA and production, the service imports the keys the app creates on startup into
  Tolgee, so an older version brings the key back.

- **New schema field** → needs **two** separate things in `koski-default-texts.json`, or
  `KoskiSpecificSchemaLocalizationSpec` fails: a plain title key for the field name
  (`"Laji": "Laji"`) *and* a `description:` / `tooltip:` key for each `@Description` / `@Tooltip`.
  The title key is easy to miss, because common field names are already in the file.

  **The description key is truncated**: text longer than 5 words becomes the first 5 words plus
  `"..."`; 5 words or fewer stays whole (`KoskiSpecificSchemaLocalization.shortKeyAndText`). The
  value is always the full text. A full-text key for a long description therefore never matches,
  and the spec reports the key as missing even though you added one — copy the key verbatim from
  the failure message.

See the header comment in `scripts/fetch_prod_localizations.sh` for what a refresh overwrites.

### Generating database documentation
```bash
make db-docs
make view-db-docs
```

## Important Notes

- Any data from the repositories I'm working with or my usage of agent tooling must not be shared with anyone
- Never commit files containing secrets (`.env`, credentials)
- Always before making a commit, ask for me to confirm and review the changes
- Always before making a commit, run `make format` if any frontend files have been modified
- TypeScript types in `web/app/types/fi/oph/koski/` are auto-generated - don't edit manually
- The application uses CAS for authentication in production
- Audit logging is required for all user actions involving personal data

## Maintaining these instructions

AGENTS.md (and the files it references, such as `documentation/todistus.md`) is a shared resource for the whole team and for future agent sessions. Keep it concise and readable for humans — not just for agents.

### Suggesting new entries

While working, if a non-obvious convention, gotcha, workflow, or piece of project context surfaces that would help **teammates and future agent sessions**, proactively suggest documenting it here. Good candidates:

- Pitfalls that took time to diagnose (ordering constraints, hidden coupling, etc.)
- Conventions that aren't obvious from reading the code
- Workflows that span multiple tools, repos, or services
- Decisions and their rationale where a future reader might otherwise undo them

Skip what is already obvious from the code, commit history, or other documentation.

### Where to put the entry

- **Short, cross-cutting rules**: add to AGENTS.md inside the most relevant existing section. Add new top-level sections sparingly.
- **Feature-specific or longer guidance** (more than a short paragraph): create or extend a dedicated file under `documentation/`, and add a one-line pointer under "Instructions for working with specific features" (see the `documentation/todistus.md` entry as the template).

### Style

- Concise and skimmable — bullets or short paragraphs.
- Written for a human teammate first; an agent will read it just fine either way.
- State the rule or fact first; add a brief reason only if it isn't obvious.
- Prefer updating an existing entry over adding a sibling one. Avoid duplication; link instead.

### Process

- Suggest the addition to the user before editing. Do not modify AGENTS.md or its referenced docs autonomously.
- In the commit body, mention the motivating context so future readers can judge whether the entry still applies.

## Instructions for working with specific features

- **Digital certificates**, digitaaliset todistukset, digitodistukset, see: `documentation/todistus.md`.
  - When adding new major features to certificates, also update the `documentation/todistus.md` file.

- **JSON Schema Viewer** (the `/koski/json-schema-viewer/` schema browser, a vendored & Koski-patched library), see: `documentation/json-schema-viewer.md`.
  - The vendored assets in `web/static/json-schema-viewer/` carry Koski-local patches not present upstream; edits require `make front` to take effect.

- **API diff** (the same API requests against two versions, to show a refactor changes no response), see: `documentation/api-diff.md`.

## GenAI tool usage guidelines

These guidelines apply to all GenAI tools (e.g. ChatGPT, Claude, IntelliJ IDEA GenAI features, Microsoft Copilot, Cursor) used in this project. AI assistants acting on behalf of the user must follow them.

### Purpose and benefits
GenAI tools are used to assist a human, not to act autonomously. Intended benefits:
- Speeding up routine tasks (e.g. generating automated tests)
- Helping locate and identify defects (e.g. explaining complex program logic in plain language)
- Enabling one-off operations (e.g. quickly learning a command-line debugging tool)
- Supporting professional development and motivation by enabling new ways of working

### Restrictions and risk management
- **Human review is mandatory.** Any feature that performs work or generates code directly into production without clear human review and testing is **strictly forbidden**.
- **Avoid experimental features.** GenAI tools evolve rapidly; do not use new, experimental capabilities before they have stabilized.
- **Protect confidential data.** Use tool settings that prevent confidential OPH data from being sent to model training pipelines.
- **Minimize IPR risk.** Enable tool features that mitigate IPR violations, such as automatic duplicate detection and blocking of GPL-licensed code suggestions.
- **Use judgment when adopting new tools.** Consult with other specialists before introducing tools not already established in the project.

### Summary for AI assistants
- Act as an assistant to the human, never as an autonomous executor of tasks.
- Ensure confidential content stays protected and IPR risks are minimized.
- Treat all AI-generated output as work that must be reviewed by the user with the same scrutiny as code from a junior developer — do not assume it is correct or safe to apply without confirmation.
- When a fix pattern repeats across tickets, question the pattern rather than applying it again — a recurring workaround usually means an upstream mechanism is broken.
