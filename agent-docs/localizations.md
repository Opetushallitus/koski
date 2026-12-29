# Updating localizations

Localizations are served by the Lokalisointipalvelu service, which gets its data from Tolgee.
The repo mirrors it in two files:

- `src/main/resources/mockdata/lokalisointi/koski.json`: all languages. Local dev and tests read this.
- `src/main/resources/localization/koski-default-texts.json`: Finnish only. This is the key list and
  the fallback.

Valpas has the same pair under `src/main/resources/valpas/`.

`scripts/fetch_prod_localizations.sh` refreshes both files from production. See its header comment for
what a refresh overwrites.

## New key

Add it to `koski-default-texts.json`. On startup the app creates in the service any key present there
but missing from it — but only with the Finnish text, publishing `sv` and `en` as empty strings.
Swedish and English for a new key must therefore be added in Tolgee as well. Until production has the
key, a refresh keeps it and its mockdata translations; after that, production's values win.

Put the key in its sorted place: keys are ordered by their letters and digits only, ignoring case and
accents (`"Lisää koe"` sorts as `lisaakoe`), the order Lokalisointipalvelu returns them in.
`DefaultTextsSpec` checks it.

## Changed text on an existing key

Do **both**: commit the new value to the repo *and* edit it in Tolgee. Neither half is enough on its
own:

- `LocalizationRepository.init` only *creates* keys missing from the service (`localization.create`)
  and never updates the value of one that already exists. A repo-only edit therefore never reaches
  production, and the next `scripts/fetch_prod_localizations.sh` run reverts it (its report lists the
  revert).
- A Tolgee-only edit leaves local dev and tests on the old text until someone refreshes.

## Deleted key

Delete it from both repo files; a refresh leaves out keys the default texts have deleted (its report
lists them). The key stays in Tolgee and production, though. Delete it in Tolgee only once production
runs a version without it, then copy the localizations from QA to production: in QA and production, the
service imports the keys the app creates on startup into Tolgee, so an older version brings the key back.

## New schema field

A new field needs **two** separate things in `koski-default-texts.json`, or
`KoskiSpecificSchemaLocalizationSpec` fails:

- a plain title key for the field name (`"Laji": "Laji"`). It is easy to miss, because common field
  names are already in the file.
- a `description:` / `tooltip:` key for each `@Description` / `@Tooltip`.

**The description key is truncated**: text longer than 5 words becomes the first 5 words plus `"..."`;
5 words or fewer stays whole (`KoskiSpecificSchemaLocalization.shortKeyAndText`). The value is always the
full text. A full-text key for a long description therefore never matches, and the spec reports the key
as missing even though you added one — copy the key verbatim from the failure message.
