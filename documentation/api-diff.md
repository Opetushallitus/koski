# API diff: same requests against two versions

`scripts/api-diff/api_diff.py` runs one set of API requests against two versions of Koski and reports
every response whose status or body differs. Use it when a change claims "no behaviour change", such as
a refactor, a query rewrite or a session change, and the specs check only some of the fields.

```bash
make api-diff SET=luovutuspalvelu                     # origin/master vs HEAD
make api-diff SET=luovutuspalvelu BASE=<ref> HEAD=<ref>
python3 scripts/api-diff/api_diff.py --set luovutuspalvelu --head-dir .   # current checkout, uncommitted changes included
```

A run takes a few minutes once both versions are compiled. The report and every response are written to `target/api-diff/<time>-<set>/`.
The exit code is 1 when anything differs.

## What it does

1. Creates a worktree for each ref under `.worktrees/api-diff-<sha>` (reused on later runs) and compiles it.
   `--base-dir`/`--head-dir` use an existing checkout instead; `--no-compile` skips compiling.
   The run logs, and the report starts with, each side's directory, commit and number of files with
   uncommitted changes. It stops when base and head are the same checkout or the same commit without
   uncommitted changes, and, with `--no-compile`, when a checkout has sources newer than its compiled
   classes (stale classes would quietly compare older code; `--allow-stale` overrides).
2. Loads the fixtures once with the base version and runs the set's `setup_sql`, then snapshots the databases.
3. Restores the snapshot and collects the responses three times: base, base again, head.
4. Reports the differences between base and head, leaving out requests whose response varies between the two
   base runs.

It runs Koski on port 7031 against its own `api_diff_*` databases and a throwaway OpenSearch on port 9201,
so your own Koski and its data stay untouched. It needs the Docker databases (`make docker-dbs`), `psql`
and JDK 25. The scratch databases and the OpenSearch container are removed at the end. Localstack is
shared with your own Koski; the fixture load only writes the same mock YTR data there.

## Why it works the way it does

- **One snapshot for both versions.** Opiskeluoikeus oids are random on every fixture load, so two fixture
  loads would differ everywhere. The head version therefore runs on the base version's fixture data. Changes
  the head makes to fixtures are not seen; migrations it adds do run.
  The snapshot covers only Postgres: the OpenSearch indices from the fixture load carry over from run to run.
  A set that writes opiskeluoikeudet and then searches or lists them sees what earlier runs wrote, so such a
  set would need the indices rebuilt before each run.
- **Requests one at a time, in a fixed order.** Some lookups create henkilöt (`findByHetuOrCreateIfInYtrOrVirta`),
  and the mock henkilö registry hands out oids in creation order.
- **A second base run.** Anything that differs between two runs of the same code is noise, not a regression.
  The report lists those requests separately.

## Adding a request set

A set is a module in `scripts/api-diff/sets/`. See `luovutuspalvelu.py`.

- `run(api, ctx)` makes the requests with `api.call(key, method, path, headers, body)`. Each key must be
  unique and stable between runs. `api.call` returns `{status, body, headers}`, so later requests can use
  earlier responses; only status and body are recorded. Redirects are not followed. `api.note(key, value)`
  records a value the set derives itself, such as a redirect's parameters without a random code. `api.fetch(...)`
  makes a request without recording it, e.g. for polling. `api.query(sql)` reads the Koski database, and `ctx["hetut"]` holds every hetu in the mock data.
- `setup_sql` (optional): statements run after the fixture load, for state the fixtures lack.
- `supports_only` (optional): `True` if `run` limits itself to `ctx["only"]`, the list given with `--only`.
- `koski_props` (optional): extra `-D` settings for the Koski the requests go to.
- `normalize(key, response)` (optional): returns the response with values that legitimately vary removed,
  e.g. request timestamps. Add it only when the second base run shows noise.

Prefer many small requests over a few large ones: a key per oppija points straight at the case that differs.

Sets so far:

- `luovutuspalvelu`: every mTLS partner endpoint for every mock hetu and oid.
- `omadataoauth2`: mock citizen login, consent, token and resource server for every mock hetu, with each
  `OPISKELUOIKEUDET_*` and `HENKILOTIEDOT_*` scope and the narrower client; the error cases for one oppija.
- `raportit`: every report of the raportit page for every oppilaitos with matching mock data, compared row by
  row, so a difference names the oppija and the changed cells. Each version reloads the reporting database
  first, so changes to the load show up, too. The reports are encrypted xlsx files, which needs two packages:
  `uv run --with msoffcrypto-tool --with openpyxl scripts/api-diff/api_diff.py --set raportit`.
  Koski starts one report query a second, so the full set takes over ten minutes; `--only ibSuoritustiedot,lukionSuoritustiedot`
  limits it to the reports you changed.
