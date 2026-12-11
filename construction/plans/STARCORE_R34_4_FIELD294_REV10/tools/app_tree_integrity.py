#!/usr/bin/env python3
"""Independently hash every Git blob beneath the audited Android app/ tree. No build or execution."""
import argparse
from collections import Counter, defaultdict
from contextlib import ExitStack
from hashlib import sha1, sha256
import json
import os
from pathlib import Path
import subprocess
import sys

BASE = "3d1743718be7905fd700856f6a336e26afe9f7c9"
APP_TREE = "5477b7efb48dccb0b9c9a462f23a8dc3dd8c6d88"


def group(path):
    for prefix, label in (
        ("app/src/main/java/", "main_java"),
        ("app/src/main/cpp/", "main_native_cpp_and_cmake"),
        ("app/src/main/res/", "main_android_res"),
        ("app/src/main/assets/", "main_assets"),
        ("app/src/main/jniLibs/", "main_jni_libraries"),
        ("app/src/androidTest/java/", "android_test_java"),
        ("app/src/androidTest/", "android_test_other"),
        ("app/src/test/java/", "jvm_test_java"),
        ("app/src/test/", "jvm_test_other"),
        ("app/build/generated/", "tracked_generated_build_outputs"),
        ("app/src/main/AndroidManifest.xml", "main_android_manifest"),
        ("app/src/main/", "main_other"),
    ):
        if path.startswith(prefix):
            return label
    return "app_module_configuration_and_other"


def require(check, message):
    if not check:
        raise ValueError(message)


def verify(repo, listing):
    args = ["git", "-C", os.fspath(repo)]
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_NO_REPLACE_OBJECTS="1")
    def git(*cmd):
        return subprocess.check_output(args + list(cmd), env=env)
    require(git("rev-parse", BASE + "^{commit}").decode().strip() == BASE, "source commit")
    tree = git("rev-parse", BASE + ":app").decode().strip()
    require(tree == APP_TREE, "app tree identity")
    files = []
    for line in git("ls-tree", "-rz", "--full-tree", BASE, "--", "app").split(b"\x00"):
        if line:
            meta, path = line.split(b"\t", 1)
            mode, kind, oid = meta.split()
            require(path.startswith(b"app/") and kind == b"blob", "unexpected app tree entry")
            files.append((path, mode, oid))
    files.sort()
    require(len({p for p,_,_ in files}) == len(files) and files, "duplicate or empty path set")
    total_size = 0
    groups = defaultdict(lambda: {"paths":0, "bytes":0, "manifest":sha256()})
    modes = Counter()
    hashes = sha256()
    sizes = {}
    with ExitStack() as stack:
        output = stack.enter_context(listing.open("w", encoding="utf-8")) if listing else None
        proc = subprocess.Popen(args + ["cat-file", "--batch"], stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, env=env)
        try:
            for path, mode, oid in files:
                proc.stdin.write(oid + b"\n")
                proc.stdin.flush()
                header = proc.stdout.readline().rstrip(b"\n").split()
                label = path.decode("utf-8")
                require(len(header) == 3 and header[:2] == [oid,b"blob"],
                        "missing/invalid local object for "+label+"; fetch full app/ before verifying")
                size = int(header[2])
                digest = sha256()
                identity = sha1(b"blob " + str(size).encode("ascii") + b"\x00")
                remaining = size
                while remaining:
                    block = proc.stdout.read(min(1<<20, remaining))
                    require(block, "short object for "+label)
                    digest.update(block)
                    identity.update(block)
                    remaining -= len(block)
                require(proc.stdout.read(1) == b"\n", "bad object boundary "+label)
                require(identity.hexdigest().encode("ascii") == oid, "raw blob identity mismatch "+label)
                checksum = digest.hexdigest()
                record = b"\x00".join((mode,path,oid,checksum.encode("ascii"),str(size).encode("ascii"))) + b"\n"
                hashes.update(record)
                scope = group(label)
                stats = groups[scope]
                stats["paths"] += 1
                stats["bytes"] += size
                stats["manifest"].update(record)
                modes[mode.decode("ascii")] += 1
                sizes[oid] = size
                total_size += size
                if output:
                    row = dict(path=label,mode=mode.decode(),scope=scope,gitBlob=oid.decode(),
                               rawSha256=checksum,bytes=size)
                    output.write(json.dumps(row,ensure_ascii=False) + "\n")
            proc.stdin.close()
            require(proc.wait() == 0, "git cat-file failed")
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()
            if not proc.stdin.closed:
                proc.stdin.close()
            proc.stdout.close()
    return {
        "format":"STARCORE_APP_GIT_BLOB_INTEGRITY_V1",
        "auditedCommit":BASE,"rootTree":git("rev-parse",BASE+"^{tree}").decode().strip(),
        "appTree":APP_TREE, "pathCount":len(files),"rawBytesByPath":total_size,
        "distinctGitBlobs":len(sizes),"rawBytesDistinctGitBlobs":sum(sizes.values()),
        "pathDigestSha256": hashes.hexdigest(),"gitModes":dict(sorted(modes.items())),
        "scopeCountsAndDigests":{k:dict(paths=v["paths"],rawBytes=v["bytes"],pathDigestSha256=v["manifest"].hexdigest())
                                 for k,v in sorted(groups.items())},
        "ordering":"Raw path bytes ascending. Each record: ASCII Git mode, NUL, raw path, NUL, Git blob hex, NUL, raw SHA256 hex, NUL, ASCII decimal byte length, LF.",
        "method":"Read every entry using git cat-file --batch. Recompute SHA1 over Git blob header plus original bytes; compare against the pinned app tree. SHA256 and size are additionally derived from those bytes. Duplicate blobs are read once per tracked path.",
        "scope":"All tracked app/ entries at auditedCommit, including test, resource, native, manifest, generated and config blobs. Excludes untracked/generated-at-build artifacts, code outside app/, build execution, method coverage, installation, device runtime, and strategy quality.",
    }


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",required=True,type=Path)
    parser.add_argument("--entries",type=Path,help="optional generated per-path JSONL listing")
    parser.add_argument("--check",type=Path,help="compare with previously published summary")
    args=parser.parse_args()
    report=verify(args.source,args.entries)
    if args.check:
        require(report == json.loads(args.check.read_text(encoding="utf-8")),"published tree summary differs")
    print(json.dumps(report,ensure_ascii=False,indent=2))


if __name__=="__main__":
    try:
        main()
    except (OSError,ValueError,subprocess.CalledProcessError) as failure:
        sys.exit("FAILED: "+str(failure))
