#!/usr/bin/env python3
"""Verify every blob of the pinned application against a complete source checkout."""
import argparse
import csv
import gzip
import hashlib
import io
import json
import re
import subprocess
from collections import Counter
from pathlib import Path

REV = "3d1743718be7905fd700856f6a336e26afe9f7c9"
BASE = Path(__file__).resolve().parents[2] / "STARCORE_R34_4_FIELD294_REV10"
BYTE_CONTROL = re.compile(rb"[\x00-\x08\x0b\x0e-\x1f\x7f]")
BOUNDARY = re.compile(rb"\r\n|\r|\n")


def save_tsv(path, rows):
    with path.open("wb") as raw:
        with gzip.GzipFile(filename="", mode="wb", fileobj=raw, mtime=0) as zipped:
            with io.TextIOWrapper(zipped, encoding="utf-8", newline="") as stream:
                writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
                writer.writerows(rows)


def classify(path):
    if path.startswith("app/src/main/java/"): return "production-java"
    if path.startswith("app/build/generated/"): return "tracked-generated"
    if path.startswith("app/src/main/cpp/"): return "native-source-and-inputs"
    if path.startswith("app/src/main/"): return "app-manifest-resource-asset"
    if path.startswith(("app/src/test/", "app/src/androidTest/")): return "app-tests"
    first = path.split("/", 1)[0]
    return first if "/" in path else "root"


def old_file_table():
    with gzip.open(BASE / "audit/fullscan/source_file_analysis.tsv.gz", "rt", encoding="utf-8") as f:
        return {row["path"]: row for row in csv.DictReader(f, delimiter="\t") if "application" in row["roles"].split("|")}


def audit(repo, checkout, out):
    raw = subprocess.check_output(["git", "-C", str(repo), "ls-tree", "-rz", REV])
    prior = old_file_table()
    rows = [["path", "mode", "git_blob", "scope", "bytes", "sha256", "encoding", "physical_lines", "unicode_codepoints",
             "crlf", "bare_cr", "ascii_controls", "bom", "rev10_same_blob_check"]]
    total = Counter()
    scope_counts = Counter()
    app_counts = Counter()
    enc = Counter()
    for record in sorted(raw.split(b"\x00")[:-1], key=lambda item: item.split(b"\t", 1)[1]):
        meta, name = record.split(b"\t", 1)
        mode, kind, blob = meta.decode().split()
        name = name.decode("utf-8")
        if kind != "blob" or mode not in {"100644", "100755"}: raise ValueError(name)
        data = (checkout / name).read_bytes()
        header = f"blob {len(data)}\0".encode()
        if hashlib.sha1(header + data).hexdigest() != blob: raise ValueError("Git content mismatch " + name)
        scope = classify(name)
        scope_counts[scope] += 1
        metrics = Counter(files=1, bytes=len(data))
        coding = "binary"
        if b"\0" not in data:
            try:
                text = data.decode("utf-8")
                coding = "utf8" if text else "empty"
            except UnicodeDecodeError:
                coding = "non-utf8"
        line = chars = crlf = cr = controls = bom = ""
        if coding in {"utf8", "empty"}:
            crlf = data.count(b"\r\n")
            cr = data.count(b"\r") - crlf
            line = data.count(b"\n") + cr + int(bool(data) and data[-1:] not in (b"\n", b"\r"))
            chars = len(text)
            bom = int(text.startswith("\ufeff"))
            controls = len(BYTE_CONTROL.findall(data))
            metrics.update(text_files=1, unicode_codepoints=chars, physical_lines=line)
        enc[coding] += 1
        if name.startswith("app/"): app_counts.update(metrics)
        total.update(metrics)
        historical = prior.get(name)
        before = historical["check_result"] if historical and historical["git_blob"] == blob else ""
        rows.append([name, mode, blob, scope, len(data), hashlib.sha256(data).hexdigest(), coding, line, chars, crlf, cr, controls, bom, before])
    out.mkdir(parents=True, exist_ok=True)
    save_tsv(out / "all_paths.tsv.gz", rows)
    result = dict(revision=REV, counts=dict(total), app=dict(app_counts), encodings=dict(enc), scopes=dict(sorted(scope_counts.items())))
    (out / "source_totals.json").write_text(json.dumps(result, indent=2, sort_keys=True) + "\n")
    return result


def locate(checkout, tracked, line_no):
    path = checkout / tracked
    data = path.read_bytes()
    start = 0
    for index, match in enumerate(BOUNDARY.finditer(data), 1):
        if index == line_no: end = match.start(); break
        start = match.end()
    else:
        if start == len(data) or line_no != len(BOUNDARY.findall(data)) + 1: raise ValueError("line outside file")
        end = len(data)
    text = data[start:end].decode("utf-8")
    print(json.dumps(dict(path=tracked, line=line_no, byteStart=start, byteEndExclusive=end, codepoints=len(text), text=text), ensure_ascii=False))


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--git", type=Path)
    p.add_argument("--source", type=Path, required=True)
    p.add_argument("--out", type=Path)
    p.add_argument("--locate", nargs=2, metavar=("RELATIVE_PATH", "LINE"))
    a = p.parse_args()
    if a.locate: locate(a.source, a.locate[0], int(a.locate[1]))
    elif a.git and a.out: print(json.dumps(audit(a.git, a.source, a.out), sort_keys=True))
    else: p.error("supply --git and --out, or --locate")
