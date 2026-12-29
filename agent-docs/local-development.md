# Local development pitfalls

The commands are in `AGENTS.md`. This file covers local environment problems that look like bugs or
regressions in the code.

## `make run` runs old code

`make run` only starts what is in `target/classes`; it doesn't compile. After a pull, rebase or branch switch
the backend silently runs the old classes, while the frontend may already be new.

- Run `make build` and restart the backend.
- `make build` also builds all frontends. To compile only the backend, use
  `./mvnw compile -Dexec.skip=true`.
- To wait for the backend to start, poll `http://localhost:7021/koski/api/status` for a 200.
  `/koski/virkailija` redirects to the login page, so it never returns 200 without a session.

## Schema and frontend changed together

`make ts-types` asks the running backend for the types, but `make build` fails if the frontend already uses a
field that isn't in the generated types yet. Skip the frontend build once:

1. `./mvnw compile -Dexec.skip=true`
2. `make run` (leave it running)
3. `make ts-types`
4. `make front`

## `mvn clean` deletes the frontend

The frontend bundle is in `target/webapp`, so `./mvnw clean` deletes it too, and `make run` then fails with
`WebApplication resource base ... does not exist`. Run `make build` to get everything back.

## Migrations from another branch

Maven copies migrations to `target/classes/db/migration` but doesn't delete them when they disappear from
`src`. After you leave a branch that adds a migration, the next `make run` or test run still applies it to the
local database.

- Compare the directories after switching:
  `diff <(ls src/main/resources/db/migration) <(ls target/classes/db/migration)`. Delete the extra files from
  `target/classes`.
- If the migration has already run, undo its changes and delete its row from the `oph.schema_version` table.

## Every Playwright test fails in the fixture reset

If every test fails at `KoskiFixtures.reset` and the backend logs `User not found by ticket`, the saved logins
are from before a backend restart. Delete `web/test/.pw-state/*.json`; the next run logs in again.

## Fixtures refuse to load: more than 500 rows

`Trying to use fixtures against an OpenSearch index with more than 500 rows` means that the local `perustiedot`
index has grown too large. `make run` and the backend tests share the index, and invalidated opiskeluoikeudet stay
in it.

- Don't create large amounts of test data through `make run`.
- To recover, delete the extra documents from the local index.

## Fixture resets time out

If fixture resets start to time out or return 500 for no apparent reason, check the free disk space first
(`df -h`). When the disk is over 95% full, OpenSearch makes its indices read-only. Free some space. If the indices
stay read-only, set `index.blocks.read_only_allow_delete` to `null` on them.
