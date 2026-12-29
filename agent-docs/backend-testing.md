# Backend test pitfalls

The commands for running tests are in `AGENTS.md`. This file covers the easy ways to get a
false green, and the specs that fail because of a change elsewhere.

## Running several suites

Separate the suites with commas, never spaces:

```bash
mvn test -Dsuites="fi.oph.koski.schema.SerializationSpec,fi.oph.koski.virta.VirtaXMLConverterSpec"
```

- A space-separated list matches no suite, runs **zero tests, and still reports `BUILD SUCCESS`** — a
  green that verified nothing. Always check the `Tests: succeeded N` line, not just the build result.
- A misspelled or non-existent suite name fails differently: `*** RUN ABORTED ***` with
  `ClassNotFoundException`, **before any suite runs**, so the other suites in the same command are
  silently skipped too.

## New test package

For a spec in a directory with no tests yet, add the package to one of the backend job lists in
`.github/workflows/tests.yml` and to the Makefile `backtest` list, or `GithubActionsSpec` fails in CI.
Check locally with `-Dsuites="fi.oph.koski.migration.GithubActionsSpec"` (the file lives under `meta/`
but declares package `migration`).

## `BackwardCompatibilitySpec` snapshots

The spec compares each documentation `Example` against a stored JSON snapshot under
`src/test/resources/backwardcompatibility/`, matched by sanitized example name.

- When you **rename or change the data of an `Example`** (e.g. in `documentation/Examples*.scala`),
  regenerate its snapshot: run the spec locally — it writes a new dated file — and commit it. CI fails if
  the snapshot is missing (it refuses to write on CI).
- If you renamed the example, also delete the now-orphaned old snapshot.
- Older dated snapshots are kept and still run through `KoskiValidator`, so a **new validation rule** can
  make them fail. Don't delete them: add `"ignoreKoskiValidator" : true` as a top-level field to each
  rejected file. Deserialization and the roundtrip check still run.

## `MigrationSpec` checksums

`MigrationSpec` stores a checksum of every file under `raportointikanta/`, so **any edit there fails it**,
even a rename that can't touch the reporting schema. Run it after a cross-cutting rename or `sed` over
`src/main`. To update a checksum, copy the `nykyinen` value from the failure; it isn't a plain `md5sum` of
the file.

## Fixtures

**A spec that leaves fixture data changed mixes in `DirtiesFixtures`**, which resets the fixtures in
`afterAll`. The suites of one run (one CI job, or one local `-Dsuites` list) share the database and nothing
resets it between them, so specs that only read assume the previous suite left the defaults.

- Resetting only in `beforeAll` is not enough.
- Replacing just your own test oppija's opiskeluoikeudet with `setupOppijaWithOpiskeluoikeus` needs no
  reset.
- A spec that passes alone but fails after another suite is usually reading what that suite left behind.
- `resetFixtures()` clears the caches but doesn't reload the reporting database: reporting specs call
  `reloadRaportointikanta()` themselves, and that reload doesn't clear caches.

## New mock oppija

Add new mock oppijat in `KoskiSpecificMockOppijat` and `ValpasMockOppijat` at the **end** of the list, not in
the middle. Oppija OIDs are generated sequentially, so inserting in the middle shifts all subsequent OIDs and
breaks fixture data and UI tests.

### Hetu

- Use a yksilönumero from 002–899. 900–999 is the synthetic range, which `Hetu.scala` rejects by default
  (`acceptSyntheticHetus = false`): person search and the Kela API fail too, not just the example tests.
- Don't work out the check character by hand: `Hetu.generate(LocalDate.of(2010, 5, 12), 247)` returns
  `120510A247A`.
- Check that the hetu isn't already in use: `git grep 120510A247A -- src`.
- If the student's age matters, calculate the birth year from the current year, as `aiemmatHetu` does in
  `KoskiSpecificMockOppijat`.

### Specs to run

A new mock oppija *with a fixture opiskeluoikeus* also breaks specs that have nothing to do with your change,
because several assert exact counts or run every example end to end. Run at least these before considering the
work done:

- `OppijaExamplesTest` — PUTs every `Examples` entry through the real API, so it validates henkilötiedot too,
  including the hetu.
- `MassaluovutusSpec` — asserts exact result-file counts (`complete.files should have length N`). A new
  opiskeluoikeus enters a query's results when its `alkamispäivä` falls after that query's
  `alkanutAikaisintaan`.
- `BackwardCompatibilitySpec` — a mock oppija's henkilötiedot end up in the snapshot, so changing e.g. a hetu
  is a change to the `Example`'s data (see above).

### OIDs in e2e tests

Because the OIDs are deterministic, Playwright/e2e tests can hardcode a fixture oppija's OID (the existing
`perusopetus-v2-*.spec.ts` specs do this). To find the OID for an oppija that doesn't pin one explicitly,
resolve it once against the running app, e.g.

```bash
curl -u pää:pää -X POST localhost:7021/koski/api/henkilo/search -H 'Content-Type: application/json' -d '{"query":"Sukunimi"}'
```
