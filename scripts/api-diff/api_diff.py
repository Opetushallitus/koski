#!/usr/bin/env python3
"""Runs the same API requests against two versions of Koski and reports every response that differs.

Both versions start from one database snapshot, made by loading the fixtures once with the base version, and
the requests run one at a time in a fixed order. See documentation/api-diff.md.
"""
import argparse
import datetime
import difflib
import importlib
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

REPO = Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True, check=True).stdout.strip())
# Worktrees go next to the main checkout's, also when this runs in a worktree.
MAIN_CHECKOUT = Path(subprocess.run(["git", "rev-parse", "--path-format=absolute", "--git-common-dir"], capture_output=True, text=True,
                                    check=True).stdout.strip()).parent
SCRIPT_DIR = Path(__file__).resolve().parent
DATABASES = {"koski": "api_diff_koski", "raportointikanta": "api_diff_raportointikanta", "valpas": "api_diff_valpas"}
OPENSEARCH_CONTAINER = "koski-api-diff-opensearch"


def log(msg):
    print(f"[api-diff {datetime.datetime.now():%H:%M:%S}] {msg}", flush=True)


def run(cmd, **kwargs):
    return subprocess.run(cmd, check=True, **kwargs)


class Postgres:
    def __init__(self, host, port):
        self.env = {**os.environ, "PGPASSWORD": "oph"}
        self.base = ["psql", "-h", host, "-p", str(port), "-U", "oph", "-v", "ON_ERROR_STOP=1", "-qAt"]

    def sql(self, sql, db="postgres"):
        return run(self.base + ["-d", db, "-c", sql], env=self.env, capture_output=True, text=True).stdout

    def recreate(self, snapshot_from=None):
        for name in DATABASES.values():
            self.sql(f"DROP DATABASE IF EXISTS {name}")
            template = f" TEMPLATE {name}_snap" if snapshot_from else ""
            self.sql(f"CREATE DATABASE {name}{template}")

    def snapshot(self):
        for name in DATABASES.values():
            self.sql(f"DROP DATABASE IF EXISTS {name}_snap")
            self.sql(f"CREATE DATABASE {name}_snap TEMPLATE {name}")

    def drop_all(self):
        for name in DATABASES.values():
            self.sql(f"DROP DATABASE IF EXISTS {name}")
            self.sql(f"DROP DATABASE IF EXISTS {name}_snap")


def java_home():
    if os.environ.get("JAVA_HOME"):
        return os.environ["JAVA_HOME"]
    if Path("/usr/libexec/java_home").exists():
        return subprocess.run(["/usr/libexec/java_home", "-v", "25"], capture_output=True, text=True, check=True).stdout.strip()
    sys.exit("Set JAVA_HOME to a JDK 25")


def checkout(ref, keep_dir):
    """Returns a directory with ref checked out and compiled: an existing directory, or a worktree of its own."""
    if keep_dir:
        return Path(keep_dir).resolve()
    sha = run(["git", "rev-parse", "--short", ref], capture_output=True, text=True, cwd=REPO).stdout.strip()
    path = MAIN_CHECKOUT / ".worktrees" / f"api-diff-{sha}"
    if not path.exists():
        log(f"creating worktree {path} for {ref}")
        run(["git", "worktree", "add", "-q", "--detach", str(path), sha], cwd=REPO)
    return path


def describe(path):
    """The commit a checkout is at and whether it has uncommitted changes, so the report says what was compared."""
    sha = run(["git", "rev-parse", "--short", "HEAD"], capture_output=True, text=True, cwd=path).stdout.strip()
    changes = run(["git", "status", "--porcelain", "--untracked-files=no"], capture_output=True, text=True,
                  cwd=path).stdout.splitlines()
    return {"path": path.resolve(), "sha": sha, "changed_files": len(changes)}


def describe_line(name, d):
    changes = f", {d['changed_files']} files with uncommitted changes" if d["changed_files"] else ""
    return f"{name}: {d['path']} at {d['sha']}{changes}"


def check_not_same(base, head):
    if base["path"] == head["path"]:
        sys.exit(f"base and head are the same checkout ({base['path']}): nothing to compare")
    if base["sha"] == head["sha"] and not base["changed_files"] and not head["changed_files"]:
        sys.exit(f"base and head are both {base['sha']} without uncommitted changes: nothing to compare")


SOURCE_DIRS = ["src/main", "scala-schema/src/main"]


def stale_sources(path):
    """Sources changed after the last compile. With --no-compile, those would run as their older compiled version."""
    # Zinc leaves a class file alone when its source content is unchanged, e.g. after a rebase rewrote the file,
    # but it rewrites its analysis on every compile, so that tells when the checkout was last compiled.
    analysis = [f.stat().st_mtime for f in (path / "target" / "analysis").rglob("*") if f.is_file()]
    if not analysis or not any((path / "target" / "classes").rglob("*.class")):
        return ["target has no compiled classes"]
    compiled = max(analysis)
    return sorted(str(f.relative_to(path)) for d in SOURCE_DIRS for f in (path / d).rglob("*")
                  if f.is_file() and f.stat().st_mtime > compiled)


def compile_checkout(path):
    log(f"compiling {path}")
    run(["./mvnw", "-q", "-P", "!frontend", "compile"], cwd=path, env={**os.environ, "JAVA_HOME": java_home()})
    webinf = path / "target" / "webapp" / "WEB-INF"
    if not (webinf / "web.xml").exists():
        shutil.copytree(path / "web" / "WEB-INF", webinf, dirs_exist_ok=True)


class App:
    def __init__(self, path, args, log_file, skip_fixtures, extra_props=()):
        self.log_file = log_file
        props = [
            f"-Dkoski.port={args.port}",
            f"-Ddbs.koski.name={DATABASES['koski']}",
            f"-Ddbs.replica.name={DATABASES['koski']}",
            f"-Ddbs.raportointi.name={DATABASES['raportointikanta']}",
            f"-Ddbs.raportointiGenerointi.name={DATABASES['raportointikanta']}",
            f"-Ddbs.valpas.name={DATABASES['valpas']}",
            f"-Dopensearch.port={args.opensearch_port}",
            *extra_props,
        ]
        env = {**os.environ, "JAVA_HOME": java_home(), "SKIP_FIXTURES": "true" if skip_fixtures else "false"}
        self.process = subprocess.Popen(
            ["./mvnw", "-q", "-P", "!frontend", "exec:java", "-Dexec.mainClass=fi.oph.koski.jettylauncher.JettyLauncher"] + props,
            cwd=path, env=env, stdout=open(log_file, "w"), stderr=subprocess.STDOUT, start_new_session=True)

    def __enter__(self):
        while "Running in port" not in Path(self.log_file).read_text(errors="replace"):
            if self.process.poll() is not None:
                sys.exit(f"Koski stopped while starting, see {self.log_file}")
            time.sleep(2)
        return self

    def __exit__(self, *_):
        os.killpg(self.process.pid, signal.SIGTERM)
        try:
            self.process.wait(60)
        except subprocess.TimeoutExpired:
            os.killpg(self.process.pid, signal.SIGKILL)
            self.process.wait()


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class Api:
    """Handed to a request set's run(). Every call is recorded under its key.

    Redirects are not followed: a redirect is recorded as it is, and its Location is in the returned headers.
    """

    def __init__(self, port, db):
        self.root = f"http://localhost:{port}/koski/"
        self.db = db
        self.results = {}
        self.opener = urllib.request.build_opener(_NoRedirect)

    def fetch(self, method, path, headers=None, body=None, content_type="application/json"):
        """Status, body bytes and headers of a request that is not recorded, e.g. one that polls for a result."""
        headers = dict(headers or {})
        data = None
        if body is not None:
            data = (body if isinstance(body, str) else json.dumps(body)).encode()
            headers["Content-Type"] = content_type
        req = urllib.request.Request(self.root + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(req, timeout=300) as r:
                return r.status, r.read(), r.headers
        except urllib.error.HTTPError as e:
            return e.code, e.read(), e.headers

    def download(self, url):
        """The file at a full URL, such as a presigned one that Koski redirected to."""
        with urllib.request.urlopen(url, timeout=300) as r:
            return r.read()

    def call(self, key, method, path, headers=None, body=None, content_type="application/json"):
        if key in self.results:
            raise ValueError(f"duplicate request key {key}")
        status, raw, response_headers = self.fetch(method, path, headers, body, content_type)
        raw = raw.decode()
        try:
            parsed = json.loads(raw)
        except ValueError:
            parsed = raw
        self.results[key] = {"status": status, "body": parsed}
        return {**self.results[key], "headers": response_headers}

    def note(self, key, value):
        """Record a value the set derived itself, such as a redirect's parameters without its random code."""
        if key in self.results:
            raise ValueError(f"duplicate request key {key}")
        self.results[key] = {"status": None, "body": value}

    def query(self, sql):
        """Rows of a query against the Koski database, as lists of strings."""
        out = self.db.sql(sql, DATABASES["koski"])
        return [line.split("|") for line in out.splitlines() if line]


def mock_hetut(path):
    """Every hetu in the mock oppijat and in the Virta and YTR mock data of a checkout."""
    hetu = re.compile(r"\b\d{6}[-+A-FU-Y]\d{3}[0-9A-Y]\b")
    roots = ["src/main/scala/fi/oph/koski/henkilo", "src/main/scala/fi/oph/koski/valpas/opiskeluoikeusfixture",
             "src/main/resources/mockdata/virta", "src/main/resources/mockdata/ytr"]
    found = set()
    for root in roots:
        for file in (path / root).rglob("*"):
            if file.is_file():
                found.update(hetu.findall(file.read_text(errors="replace")))
    return sorted(found)


def collect(name, request_set, path, args, db, out_dir):
    log(f"{name}: restoring snapshot and starting {path.name}")
    db.recreate(snapshot_from=True)
    with App(path, args, out_dir / f"{name}-app.log", skip_fixtures=True, extra_props=getattr(request_set, "koski_props", [])):
        api = Api(args.port, db)
        request_set.run(api, {"hetut": mock_hetut(path), "only": args.only.split(",") if args.only else None})
    results = {k: request_set.normalize(k, v) for k, v in api.results.items()} if hasattr(request_set, "normalize") else api.results
    (out_dir / f"{name}.json").write_text(json.dumps(results, ensure_ascii=False, sort_keys=True, indent=1))
    statuses = {}
    for r in results.values():
        if r["status"] is not None:
            statuses[r["status"]] = statuses.get(r["status"], 0) + 1
    log(f"{name}: {len(results)} responses {dict(sorted(statuses.items()))}")
    return results


def report(base, base2, head, out_dir, max_diffs, compared):
    noise = {k for k in base if base[k] != base2.get(k)}
    differ = sorted(k for k in set(base) | set(head) if k not in noise and base.get(k) != head.get(k))
    summary = compared + [f"{len(base)} requests; {len(differ)} differ between base and head; "
                          f"{len(noise)} vary between two base runs and are left out"]
    summary += [f"  noise: {k}" for k in sorted(noise)]
    groups = {}
    for k in differ:
        group = re.sub(r"/(\d{6}[-+A-FU-Y]\d{3}[0-9A-Y]|1\.2\.246\.562\.[\d.]+)(?=/|$)", "/*", k)
        groups[group] = groups.get(group, 0) + 1
    summary += [f"  {n:5} {group}" for group, n in sorted(groups.items())]
    details = []
    for k in differ:
        lines = []
        a, b = base.get(k), head.get(k)
        lines.append(f"\n=== {k}: {a and a['status']} -> {b and b['status']}")
        da = json.dumps(a and a["body"], ensure_ascii=False, indent=1, sort_keys=True).splitlines()
        db_ = json.dumps(b and b["body"], ensure_ascii=False, indent=1, sort_keys=True).splitlines()
        lines += list(difflib.unified_diff(da, db_, "base", "head", n=2, lineterm=""))
        details.append(lines)
    (out_dir / "report.txt").write_text("\n".join(summary + [l for d in details for l in d]) + "\n")
    print("\n".join(summary + [l for d in details[:max_diffs] for l in d[:60]]))
    return len(differ)


def start_opensearch(port, path):
    run(["docker", "rm", "-f", OPENSEARCH_CONTAINER], capture_output=True)
    run(["docker", "build", "-q", "-t", OPENSEARCH_CONTAINER, str(path / "opensearch")], capture_output=True)
    run(["docker", "run", "-d", "--name", OPENSEARCH_CONTAINER, "-p", f"127.0.0.1:{port}:9200",
         "-e", "OPENSEARCH_JAVA_OPTS=-Xms512m -Xmx512m", "-e", "discovery.type=single-node",
         "-e", "plugins.security.disabled=true",
         "-v", f"{path / 'opensearch' / 'opensearch-docker.yml'}:/usr/share/opensearch/config/opensearch.yml",
         OPENSEARCH_CONTAINER], capture_output=True)
    for _ in range(120):
        try:
            urllib.request.urlopen(f"http://localhost:{port}/_cluster/health?wait_for_status=yellow&timeout=5s", timeout=10)
            return
        except (urllib.error.URLError, ConnectionError):
            time.sleep(2)
    sys.exit("OpenSearch did not start")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--set", required=True, help="request set: a module in scripts/api-diff/sets, e.g. luovutuspalvelu")
    p.add_argument("--only", help="run only these parts of the set, comma-separated, e.g. ibSuoritustiedot; raportit supports this")
    p.add_argument("--base", default="origin/master", help="git ref of the base version (default origin/master)")
    p.add_argument("--head", default="HEAD", help="git ref of the head version (default HEAD)")
    p.add_argument("--head-dir", help="use this checkout as the head as is, uncommitted changes included")
    p.add_argument("--base-dir", help="use this checkout as the base as is")
    p.add_argument("--no-compile", action="store_true", help="the checkouts are already compiled")
    p.add_argument("--allow-stale", action="store_true",
                   help="with --no-compile, run even if sources have changed since the last compile")
    p.add_argument("--port", type=int, default=7031)
    p.add_argument("--opensearch-port", type=int, default=9201)
    p.add_argument("--db-host", default="127.0.0.1")
    p.add_argument("--db-port", type=int, default=5432)
    p.add_argument("--max-diffs", type=int, default=20, help="differences to print; report.txt has all of them")
    args = p.parse_args()

    sys.path.insert(0, str(SCRIPT_DIR))
    request_set = importlib.import_module(f"sets.{args.set}")
    if args.only and not getattr(request_set, "supports_only", False):
        sys.exit(f"The set {args.set} does not support --only")
    db = Postgres(args.db_host, args.db_port)

    base_path, head_path = checkout(args.base, args.base_dir), checkout(args.head, args.head_dir)
    compared = {"base": describe(base_path), "head": describe(head_path)}
    for name, d in compared.items():
        log(describe_line(name, d))
    check_not_same(compared["base"], compared["head"])
    if not args.no_compile:
        for path in dict.fromkeys([base_path.resolve(), head_path.resolve()]):
            compile_checkout(path)
    elif not args.allow_stale:
        for name, path in [("base", base_path), ("head", head_path)]:
            stale = stale_sources(path)
            if stale:
                sys.exit(f"{name} ({path}) has sources newer than its compiled classes, so the run would test older "
                         f"code: {', '.join(stale[:5])}{' …' if len(stale) > 5 else ''}. Compile it, leave out "
                         f"--no-compile, or pass --allow-stale.")
    out_dir = REPO / "target" / "api-diff" / f"{datetime.datetime.now():%Y%m%d-%H%M%S}-{args.set}"
    out_dir.mkdir(parents=True)

    try:
        log("starting a throwaway OpenSearch, so the indices of your own Koski stay untouched")
        start_opensearch(args.opensearch_port, base_path)
        log("loading fixtures with the base version")
        db.recreate()
        with App(base_path, args, out_dir / "fixtures-app.log", skip_fixtures=False):
            pass
        for sql in getattr(request_set, "setup_sql", []):
            db.sql(sql, DATABASES["koski"])
        db.snapshot()

        base = collect("base", request_set, base_path, args, db, out_dir)
        base2 = collect("base2", request_set, base_path, args, db, out_dir)
        head = collect("head", request_set, head_path, args, db, out_dir)
    finally:
        db.drop_all()
        run(["docker", "rm", "-f", OPENSEARCH_CONTAINER], capture_output=True)

    differ = report(base, base2, head, out_dir, args.max_diffs,
                    [describe_line(name, d) for name, d in compared.items()])
    log(f"results in {out_dir}")
    sys.exit(1 if differ else 0)


if __name__ == "__main__":
    main()
