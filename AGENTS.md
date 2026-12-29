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
- **Koski UI** (`web/`): TypeScript, React 17, Webpack, Bacon.js, LESS
- **Valpas UI** (`valpas-web/`): TypeScript, React 19, Parcel bundler
- Package manager: **pnpm**

## Quick Commands

```bash
# Start development databases (PostgreSQL + OpenSearch)
make docker-dbs

# Build and run
make build               # Build entire application
make run                 # Run application (http://localhost:7021/koski/virkailija); doesn't compile, run make build first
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
make ts-types            # Regenerate TypeScript types from Scala schema (asks the running backend)
make reset-raportointikanta  # Reset reporting database
make db-docs             # Generate database documentation
make view-db-docs        # Serve it locally for the browser
```

**`make run` doesn't compile.** After a pull, rebase or branch switch it silently runs the old classes in
`target/classes`. Run `make build` first and restart the backend. This and other local environment problems that
look like regressions are covered in `agent-docs/local-development.md`.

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
├── editor/                    # Old UI: generic editor built on EditorModel and Bacon.js
├── components-v2/             # New UI (v2): shared components, forms, choice between old and new UI
├── *-v2/, vst/, ib/, ...      # New UI: editors per opiskeluoikeus type
├── omattiedot/                # Student self-service
├── uusiopiskeluoikeus/        # New study right creation
├── types/fi/oph/koski/        # Generated TypeScript types
└── ...

valpas-web/src/                # Valpas frontend (separate React app), see valpas-web/README.md
```

### Old and new UI in `web/`

The Koski UI has two implementations of the opiskeluoikeus view. **Check which one renders the opiskeluoikeus
before you change it.**

- `näytetäänUudellaKäyttöliittymällä` in `web/app/components-v2/interoperability/useUiAdapter.tsx` decides by
  opiskeluoikeus and suoritus type, and `uiAdapters.ts` next to it lists the v2 editors. Some types use both
  UIs, depending on their suoritukset.
- **Old UI**: `editor/`, `suoritus/` and other mostly `.jsx` code. It renders the EditorModel that the backend
  builds from the schema, see `documentation/editormodel.md`.
- **New UI (v2)**: TypeScript with the generated schema types, and forms from `components-v2/forms`.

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
- Don't edit files in `web/app/types/fi/oph/koski/`: they are generated with `make ts-types`

### Commit Messages
- Written in **Finnish**
- Often reference ticket numbers (e.g., `TOR-2400`, `TOR-XXXX`), ask for it if not yet known
- Format: Short description of what was done in the first line, more elaborate description and context below
- Keep the body dense: only the *why* that isn't obvious from the diff, not a restatement of *what* changed. Cut narration and spelled-out inferences — aim to cut a first draft by half to two-thirds.
- Skip AI-tool session/URL footers (e.g. a `Claude-Session:` line) — they rot and add no value to `git log`. A plain `Co-Authored-By: <tool>` line is enough.
- Examples:
  - `Päivitä puppeteer-versio kansalaisen smoketesteissä`
  - `Lisää uudet esimerkkioppijat testeihin`

## Testing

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
A space-separated list runs **zero tests and still reports `BUILD SUCCESS`**, and one misspelled suite name aborts the whole run. Always check the `Tests: succeeded N` line, not just the build result.

Easy to miss (details in `agent-docs/backend-testing.md`):

- **New test package** (a spec in a directory with no tests yet): add it to `.github/workflows/tests.yml` and the Makefile `backtest` list, or `GithubActionsSpec` fails.
- **Renamed or changed documentation `Example`**: run `BackwardCompatibilitySpec` locally and commit the snapshot it writes. A new validation rule can make its old snapshots fail; don't delete them.
- **Any edit under `raportointikanta/`**, even a rename: update the checksum in `MigrationSpec`.
- **A spec that leaves fixture data changed** mixes in `DirtiesFixtures`, because the suites of one run share the database. Resetting only in `beforeAll` is not enough.
- **Reporting specs** call `reloadRaportointikanta()` themselves; `resetFixtures()` doesn't reload the reporting database.

### Frontend Tests
- **Mocha browser tests**: `web/test/` - run with `make fronttest`
- **Vitest unit tests**: `web/test/unit-test/*.test.ts` - run with `make js-unit-test`
- **Playwright tests**: `web/test/e2e/` - run with `make integrationtest`
- **Visual regression tests**: run with `make visual-test`, see `documentation/visual-testing.md`
- **Valpas Jest tests**: `valpas-web/test/` - run with `make valpas-fronttest-*`
- **UI feature flags** (`hasFeatureFlag`): the URL parameter needs a value, `?<flag>=1`, not a bare `?<flag>` — `web/app/util/location.js` rewrites the URL on startup and drops empty-valued parameters. A localStorage key named after the flag works too.

### Test Users
Test users are defined in `src/main/scala/fi/oph/koski/koskiuser/MockUsers.scala`
Default test user: username "pää", password "pää"
Test students for Koski local development are defined in `src/main/scala/fi/oph/koski/henkilo/KoskiSpecificMockOppijat.scala`
Test students for Valpas local development are defined in `src/main/scala/fi/oph/koski/valpas/opiskeluoikeusfixture/ValpasMockOppijat.scala`

**Important:** Add new mock oppijat at the **end** of the list in `KoskiSpecificMockOppijat` and `ValpasMockOppijat`. OIDs are generated sequentially, so inserting in the middle breaks fixture data and UI tests. **Generate the hetu with `Hetu.generate` and a yksilönumero from 002–899** (see `agent-docs/backend-testing.md`).

**Important:** A new mock oppija with a fixture opiskeluoikeus breaks unrelated specs too. Run at least `OppijaExamplesTest`, `MassaluovutusSpec` and `BackwardCompatibilitySpec`; `agent-docs/backend-testing.md` explains why and how to find the oppija's OID for e2e tests.

## Database

### Local Development
Three databases are used:
- `koski` - main application data
- `valpas` - Valpas-specific data
- `raportointikanta` - reporting database

Test versions: `koski_test`, `valpas_test`, `raportointikanta_test`

### Migrations
Located in: `src/main/resources/db/migration/`
Migrations run automatically on application startup. Read `documentation/tietokantamigraatiot.md` before writing
one that updates many rows or creates an index: it recommends running those by hand in production.

**Important:** When adding a new migration file, update the expected file count in `src/test/scala/fi/oph/koski/migration/MigrationSpec.scala` (`MigrationSpec`).

### Connect to local DB
```bash
psql -h localhost koski oph
```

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
3. Run `make ts-types` to regenerate TypeScript types. It needs a running backend compiled from the new schema;
   if the frontend already uses the field, see `agent-docs/local-development.md`
4. Make sure stored data can still be read (see *Stored data and schema changes* below)
5. Update validation if needed
6. Korkeakoulu fields also need `@VirtaSource("<Virta path>", "<rule>")` or
   `@VirtaDerived("<how Koski sets it>")` — `VirtaSourceCoverageSpec` fails without one. Transcribe
   from `VirtaXMLConverter`, not from the Virta XSD, and write `@Description` before `@Virta*`.
7. Record the change for data-transfer partners in `tiedonsiirtoprotokollan_muutoshistoria.md`
   (repo root): a dated section, newest first, bullets in Finnish.

### Stored data and schema changes
Opiskeluoikeudet are stored as JSON (`opiskeluoikeus.data`) and read strictly against the current schema, so a
row that doesn't match it returns a 500.

- **New field**: no migration if it is optional or has `@DefaultValue`. Any other new field breaks every stored
  row that lacks it.
- **Removed or renamed field**: stored rows that have it can no longer be read. A `Boolean = false` field is
  stored as `false`, so it can be in far more rows than expected. Plan the cleanup together with the change:
  check production for affected rows, and clean the JSON patches in `opiskeluoikeushistoria.muutos` too, or old
  versions stay unreadable. Migrations V53, V55 and V57 are examples for `opiskeluoikeus.data` only.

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
Lokalisointipalvelu serves the texts and gets them from Tolgee. The repo mirrors them in two files:
`src/main/resources/mockdata/lokalisointi/koski.json` (all languages, read by local dev and tests) and
`src/main/resources/localization/koski-default-texts.json` (Finnish only, the key list and the fallback).
Valpas has the same pair under `src/main/resources/valpas/`. Read `agent-docs/localizations.md` for
the reasons and details.

- **New key** → add it to `koski-default-texts.json` in its sorted place (`DefaultTextsSpec` checks it),
  and add the Swedish and English texts in Tolgee.
- **Changed text on an existing key** → change it in the repo *and* in Tolgee. A repo-only edit never
  reaches production.
- **Deleted key** → delete it from both repo files, and in Tolgee only once production runs a version
  without it.
- **New schema field** → add a title key (`"Laji": "Laji"`) *and* a `description:` / `tooltip:` key for
  each `@Description` / `@Tooltip`. Long description keys are truncated: copy the key verbatim from the
  `KoskiSpecificSchemaLocalizationSpec` failure.
- **No Tolgee access?** Do the repo changes, then tell the user that the Tolgee part is still to do. List
  each key with its Finnish, Swedish and English texts, and any keys to delete later. Don't look for
  credentials or another way in. If you do have access, ask before writing: the project is shared with
  other services.

## Important Notes

- Any data from the repositories I'm working with or my usage of agent tooling must not be shared with anyone
- Never commit files containing secrets (`.env`, credentials)
- Always before making a commit, ask for me to confirm and review the changes
- Always before making a commit, run `make format` if any frontend files have been modified
- The application uses CAS for authentication in production
- Audit logging is required for all user actions involving personal data
- Don't fix a vulnerable transitive dependency with a version override (pnpm `overrides`, Maven `<dependencyManagement>`) if a lockfile update or a newer parent brings the fix; Renovate normally does both for npm. If an override is the only way, comment it with the CVE and the parent, and remove it once the parent catches up

## Maintaining these instructions

AGENTS.md and the files it references are shared by the whole team and future agent sessions. Write them for a human teammate first.

- **Suggest additions proactively, but ask the user before editing any of these files.** Good candidates are pitfalls that took time to diagnose, conventions that aren't obvious from the code, workflows that span several tools or repos, and decisions that a future reader might otherwise undo. Skip what the code, commit history or other documentation already shows.
- **Put short, cross-cutting rules here**, in the most relevant existing section. Longer guidance goes to its own file, with a one-line pointer from here: under `agent-docs/` if it is meant for agents (filename in English), under `documentation/` if it documents a feature or tool for people.
- **State the rule first**, and the reason briefly only if it isn't obvious. Use concise bullets or short paragraphs.
- **Update an existing entry** rather than adding a sibling one, and link instead of repeating.
- **Mention the motivating context in the commit body**, so future readers can judge whether the entry still applies.

## Instructions for working with specific features

- **Digital certificates**, digitaaliset todistukset, digitodistukset, see: `documentation/todistus.md`.
  - When adding new major features to certificates, also update the `documentation/todistus.md` file.

- **JSON Schema Viewer** (the `/koski/json-schema-viewer/` schema browser, a vendored & Koski-patched library), see: `documentation/json-schema-viewer.md`.
  - The vendored code in `json-schema-viewer/` carries Koski-local patches not present upstream; edits require `make front` to take effect.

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
