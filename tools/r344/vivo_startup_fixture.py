"""Restore schema and migration metadata from the on-device report preceding the 293 startup failure."""
import argparse
import collections
import hashlib
import io
import json
import sqlite3
import zipfile
from pathlib import Path

ARCHIVE = "adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf"
JOB = "33704fa64b1fe64462d81b6700f7b0e3b94e85d4265e9d80743efb6ccf53fe6b"
MANIFEST = "f141f8d99ca77e38558ce33952fc15d16c920a2fbf7ff30a2ef7d54c62266327"
DOMAIN = "v57_schema_domain_r926"
JOURNAL = "v57_schema_migration_journal_r926"
CRITICAL = "f67b54b7c1c7f0fa0e2ef987115797bdac16e6f0fc40e8bcbd21fd94b66b0a02"
SENTINEL = "field-upgrade-fixture-history"


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def restore(archive, database, release):
    raw = archive.read_bytes()
    require(hashlib.sha256(raw).hexdigest() == ARCHIVE, "ORIGINAL_220_ARCHIVE")
    with zipfile.ZipFile(io.BytesIO(raw)) as outer:
        root = f"STARCORE-{JOB}/"
        require(json.loads(outer.read(root + "index.json"))["manifestSha256"] == MANIFEST, "FIELD_REPORT_MANIFEST")
        report = outer.read(root + "STARCORE_FULL_REPORT.zip")
    objects = {}
    chunks = collections.defaultdict(list)
    with zipfile.ZipFile(io.BytesIO(report)) as inner:
        for name in sorted(n for n in inner.namelist() if n.startswith("catalog-") and n.endswith(".jsonl")):
            for line in inner.open(name):
                row = json.loads(line)
                if row["kind"] == "schema_object":
                    objects[row["name"]] = row
                elif row["kind"] == "schema_sql_chunk":
                    chunks[row["name"]].append((row["start_char"], row["text"]))
        metadata = json.loads(inner.read("DIAGNOSTIC_SCOPE.json"))["recentEvidence"]
    require(not database.exists(), "NEW_FIXTURE_PATH_REQUIRED")
    conn = sqlite3.connect(database)
    try:
        for kind in ("table", "view", "index", "trigger"):
            for name, row in objects.items():
                if row["type"] != kind or row["sql_null"] or name.startswith("sqlite_"):
                    continue
                sql = "".join(part for _, part in sorted(chunks[name]))
                require(len(sql) == row["sql_chars"], "INCOMPLETE_SCHEMA:" + name)
                conn.execute(sql)
            if kind == "table":
                for table in (DOMAIN, JOURNAL):
                    entry = next(row for row in metadata if row["table"] == table)
                    require(entry["scope"] == "ALL_ROWS_FULL_METADATA_TEXT", "SCHEMA_METADATA_SCOPE")
                    cols = entry["columns"]
                    params = ",".join("?" for _ in cols)
                    conn.executemany(f"INSERT INTO {table}({','.join(cols)}) VALUES({params})",
                                     ([row[c] for c in cols] for row in entry["rows"]))
                conn.execute("INSERT INTO app_state(state_key,state_value) VALUES(?,?)", (SENTINEL, ARCHIVE))
        seal = conn.execute(f"SELECT fingerprint FROM {DOMAIN} WHERE domain='CRITICAL'").fetchone()[0]
        require(seal == CRITICAL, "ARCHIVED_CRITICAL_SEAL")
        version = int(json.loads(release.read_text())["schema"]["userVersion"])
        conn.execute(f"PRAGMA user_version={version}")
        conn.commit()
        require(conn.execute("PRAGMA quick_check").fetchone() == ("ok",), "FIXTURE_READBACK")
        print(json.dumps(dict(archive=ARCHIVE, manifest=MANIFEST, historicalSeal=seal,
                              catalogObjects=len(objects), businessRows="engineering sentinel only",
                              schemaVersion=version, bytes=database.stat().st_size)))
    finally:
        conn.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("database", type=Path)
    parser.add_argument("--release", type=Path, default=Path("release/release_manifest.json"))
    args = parser.parse_args()
    restore(args.archive,args.database,args.release)
