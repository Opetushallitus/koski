"""Raportit: every report of the raportit page, row by row, for every oppilaitos with matching mock data.

The reports are password-protected xlsx files, so this set needs two packages outside the standard library:
uv run --with msoffcrypto-tool --with openpyxl scripts/api-diff/api_diff.py --set raportit
"""
import base64
import io
import json
import re
import sys
import time
import urllib.parse
import warnings

try:
    import msoffcrypto
    import openpyxl
except ImportError:
    sys.exit("The raportit set needs msoffcrypto-tool and openpyxl, see documentation/api-diff.md")

# --only limits the set to these report types
supports_only = True

# Koski starts at most one query a second; the default check interval makes that less than one
koski_props = ["-Dkyselyt.checkInterval=50ms"]

PASSWORD = "api-diff"
XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
AUTH = {"Authorization": "Basic " + base64.b64encode("pää:pää".encode()).decode()}
HELSINGIN_KAUPUNKI = "1.2.246.562.10.346830761110"

JAKSO = {"alku": "2000-01-01", "loppu": "2030-12-31"}
PÄIVÄT = [{"paiva": p} for p in ["2016-01-15", "2026-09-01"]]
LUOKAT = [{"paiva": "2026-05-15", "vuosiluokka": str(v)} for v in range(1, 10)]
AIKARAJAUS = [JAKSO, {"alku": "2016-01-01", "loppu": "2016-12-31", "osasuoritustenAikarajaus": True}]


def tyypeittäin(tyypit, parametrit):
    return [{**p, "raportinTyyppi": t} for t in tyypit for p in parametrit]


# Report type -> koulutusmuodot whose oppilaitokset it is fetched for, and the parameter sets it is fetched with
OPPILAITOSRAPORTIT = {
    "ahvenanmaanPerusopetuksenVuosiluokka": (["ahvenanmaanperusopetus"], LUOKAT),
    "aikuistenPerusopetuksenKurssikertyma": (["aikuistenperusopetus"], [JAKSO]),
    "aikuistenPerusopetuksenOppijamaaratRaportti": (["aikuistenperusopetus"], PÄIVÄT),
    "aikuistenPerusopetusSuoritustiedot": (["aikuistenperusopetus"],
                                           tyypeittäin(["alkuvaihe", "päättövaihe", "oppiaineenoppimäärä"], AIKARAJAUS)),
    "ammatillinenOpiskelijavuositiedot": (["ammatillinenkoulutus"], [JAKSO]),
    "ammatillinenOsittainenSuoritustiedot": (["ammatillinenkoulutus"], AIKARAJAUS),
    "ammatillinenTutkintoSuoritustiedot": (["ammatillinenkoulutus"], AIKARAJAUS),
    "esiopetuksenOppijamaaratRaportti": (["esiopetus"], PÄIVÄT),
    "esiopetus": (["esiopetus"], PÄIVÄT),
    "ibSuoritustiedot": (["ibtutkinto"], tyypeittäin(["ibtutkinto", "preiboppimaara"], AIKARAJAUS)),
    "lukio2019Opintopistekertymat": (["lukiokoulutus"], [JAKSO]),
    "lukio2019Suoritustiedot": (["lukiokoulutus"], AIKARAJAUS),
    "lukioDiaIbInternationalESHOpiskelijamaarat": (["lukiokoulutus", "ibtutkinto", "diatutkinto", "internationalschool",
                                                    "europeanschoolofhelsinki"], PÄIVÄT),
    "lukioKurssikertymat": (["lukiokoulutus"], [JAKSO]),
    "lukionSuoritustiedot": (["lukiokoulutus"], AIKARAJAUS),
    "luvaOpiskelijamaarat": (["luva"], PÄIVÄT),
    "muuAmmatillinen": (["ammatillinenkoulutus"], [JAKSO]),
    "muuKuinSaanneltyKoulutus": (["muukuinsaanneltykoulutus"], [JAKSO]),
    "perusopetukseenValmistava": (["perusopetukseenvalmistavaopetus"], AIKARAJAUS),
    "perusopetuksenLisaopetuksenOppijamaaratRaportti": (["perusopetuksenlisaopetus"], PÄIVÄT),
    "perusopetuksenOppijamaaratRaportti": (["perusopetus"], PÄIVÄT),
    "perusopetuksenVuosiluokka": (["perusopetus"], LUOKAT),
    "topksAmmatillinen": (["ammatillinenkoulutus"], [JAKSO]),
    "tuvaPerusopetuksenOppijamaaratRaportti": (["tuva"], PÄIVÄT),
    "tuvaSuoritustiedot": (["tuva"], [JAKSO]),
    "vstJotpa": (["vapaansivistystyonkoulutus"], [JAKSO]),
    "vstKops": (["vapaansivistystyonkoulutus"], [JAKSO]),
    "vstOsaamismerkit": (["vapaansivistystyonkoulutus"], [JAKSO]),
    "vstVapaatavoitteinen": (["vapaansivistystyonkoulutus"], [JAKSO]),
}
KUNTARAPORTIT = {t: [{"paiva": "2026-09-01"}] for t in ["kotikuntalaskelma", "kunnanOppijat"]}


TIMESTAMP = re.compile(r"\d{1,2}\.\d{1,2}\.\d{4} (klo )?\d{1,2}[:.]\d{2}([:.]\d{2})?")


def wait_for(what, check, timeout=600):
    deadline = time.time() + timeout
    while time.time() < deadline:
        result = check()
        if result:
            return result
        time.sleep(0.5)
    sys.exit(f"timed out waiting for {what}")


def get_json(api, path):
    status, raw, _ = api.fetch("GET", path, AUTH)
    if status != 200:
        sys.exit(f"{path} returned {status}: {raw[:500]!r}")
    return json.loads(raw)


def reload_raportointikanta(api):
    """The snapshot has the base version's reporting data; reloading makes the set cover changes to the load, too."""
    def completed():
        return get_json(api, "api/raportointikanta/status").get("public", {}).get("completionTime")
    before = completed()
    get_json(api, "api/test/raportointikanta/load?force=true&fullReload=true")
    wait_for("the reporting database", lambda: completed() not in (None, before))


def queries(api, only):
    unknown = set(only or []) - set(OPPILAITOSRAPORTIT) - set(KUNTARAPORTIT)
    if unknown:
        sys.exit(f"unknown report types: {', '.join(sorted(unknown))}")
    return [q for q in all_queries(api) if not only or q[0] in only]


def all_queries(api):
    oppilaitokset = {}
    for koulutusmuoto, oid in api.query("select distinct koulutusmuoto, oppilaitos_oid from opiskeluoikeus where not mitatoity order by 1, 2"):
        oppilaitokset.setdefault(koulutusmuoto, []).append(oid)
    for tyyppi, (koulutusmuodot, parametrit) in OPPILAITOSRAPORTIT.items():
        for oid in sorted({o for k in koulutusmuodot for o in oppilaitokset.get(k, [])}):
            for p in parametrit:
                yield tyyppi, oid, p
    for tyyppi, parametrit in KUNTARAPORTIT.items():
        for p in parametrit:
            yield tyyppi, HELSINGIN_KAUPUNKI, p


def sheets(xlsx):
    decrypted = io.BytesIO()
    office_file = msoffcrypto.OfficeFile(io.BytesIO(xlsx))
    office_file.load_key(password=PASSWORD)
    office_file.decrypt(decrypted)
    with warnings.catch_warnings():
        warnings.simplefilter("ignore")
        return openpyxl.load_workbook(decrypted).worksheets


def unique(name, seen):
    seen[name] = seen.get(name, 0) + 1
    return name if seen[name] == 1 else f"{name} #{seen[name]}"


def record_rows(api, key, sheet):
    """One result per row, keyed by its oids, so that a difference points at the oppija and lists only their cells."""
    rows = [["" if c is None else str(c) for c in row] for row in sheet.iter_rows(values_only=True)]
    header = rows[0] if rows else []
    api.note(f"{key}/{sheet.title}/columns", [TIMESTAMP.sub("<timestamp>", h) for h in header])
    seen_rows = {}
    # Sorted, since the order of an oppija's own rows varies from run to run
    for i, row in sorted(enumerate(rows[1:], 1), key=lambda r: r[1]):
        oids = [c for c in row if c.startswith(("1.2.246.562.15.", "1.2.246.562.24."))]
        seen_columns = {}
        cells = {unique(h, seen_columns): c for h, c in zip(header, row)}
        api.note(f"{key}/{sheet.title}/{unique('/'.join(oids) or f'row {i}', seen_rows)}", cells)


def record_report(api, key, path):
    def finished():
        query = get_json(api, path)
        return query if query["status"] in ("complete", "failed") else None
    query = wait_for(key, finished)
    api.note(key, query["status"])
    for url in query.get("files", []):
        file = urllib.parse.quote(url.rsplit("/", 1)[1], safe="%")
        _, _, headers = api.fetch("GET", f"{path}/{file}", AUTH)
        for sheet in sheets(api.download(headers["Location"])):
            record_rows(api, key, sheet)


def run(api, ctx):
    reload_raportointikanta(api)
    # All queries go in first, since Koski works on several at a time
    submitted = []
    for tyyppi, oid, parametrit in queries(api, ctx["only"]):
        key = "/".join([tyyppi, oid] + [str(v) for v in parametrit.values()])
        body = {"type": tyyppi, "format": XLSX, "organisaatioOid": oid, "language": "fi", "password": PASSWORD, **parametrit}
        status, raw, _ = api.fetch("POST", "api/massaluovutus", AUTH, body)
        if status == 200:
            submitted.append((key, f"api/massaluovutus/{json.loads(raw)['queryId']}"))
        else:
            api.note(key, {"status": status, "body": raw.decode()})
    for key, path in submitted:
        record_report(api, key, path)
