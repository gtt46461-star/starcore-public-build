#!/usr/bin/env python3
"""Index declared methods, explicit product calls, dispatch alternatives and field instructions."""
import argparse
import csv
import gzip
import hashlib
import json
from collections import Counter, defaultdict, deque
from functools import cache
from pathlib import Path

from scan_source import BASE, REV, save_tsv

PKG = "com/ethk3/novaonepro/"
LIFECYCLE = {
    "activity": set("onCreate onStart onRestart onResume onPause onStop onDestroy onNewIntent onActivityResult onRequestPermissionsResult onSaveInstanceState onRestoreInstanceState onBackPressed".split()),
    "service": set("onCreate onStartCommand onBind onRebind onUnbind onDestroy onTaskRemoved onStartJob onStopJob onHandleIntent".split()),
    "receiver": {"onReceive"},
    "provider": set("onCreate query call insert delete update openFile getType".split()),
    "application": {"onCreate", "onTrimMemory", "onLowMemory", "attachBaseContext"}
}
PLATFORM_POST = {"post", "postDelayed", "postAtTime", "postAtFrontOfQueue", "execute", "submit", "schedule",
                 "scheduleAtFixedRate", "scheduleWithFixedDelay", "start", "runOnUiThread"}
FIELD_OP = {"178":"GETSTATIC", "179":"PUTSTATIC", "180":"GETFIELD", "181":"PUTFIELD"}
OPS = {"182":"V", "183":"P", "184":"S", "185":"I", "HANDLE":"H"}


def records(path):
    with path.open(encoding="utf-8") as f:
        for line in f:
            yield line.rstrip("\n").split("\t")


def walk(roots, *graphs):
    reached = set(roots)
    pending = deque(reached)
    while pending:
        source = pending.popleft()
        for graph in graphs:
            for target in graph.get(source, ()):
                if target not in reached:
                    reached.add(target)
                    pending.append(target)
    return reached


def build(raw, detail, out):
    inventory = {}
    with gzip.open(BASE / "audit/java_inventory_app.tsv.gz", "rt", encoding="utf-8") as f:
        for row in csv.DictReader(f, delimiter="\t"):
            name = row["path"]; inventory[name[name.index(PKG):]] = row
    compiled, flags = {}, {}
    for v in records(raw):
        if v[0] == "S":
            key = v[1].rsplit("/", 1)[0] + "/" + v[2]
            if key in inventory: compiled[v[1]] = int(inventory[key]["id"])
        elif v[0] == "M": flags[v[1], v[2]] = int(v[3])
    methods = sorted(k for k in flags if k[0] in compiled)
    ids = {key: i for i, key in enumerate(methods,1)}
    parents, lines, fields, field_counts = {}, {}, [], Counter()
    field_deps = defaultdict(set)
    for v in records(detail):
        if v[0] == "H": parents[v[1]] = [x for x in [v[2], *v[3].split(",")] if x and x != "null"]
        elif v[0] == "L": lines[v[1], v[2]] = (int(v[3]), int(v[4]))
        elif v[0] == "F" and (v[1],v[2]) in ids and v[4] in compiled:
            m = ids[v[1],v[2]]; fields.append((m,int(v[3]),v[4],v[5],v[6],FIELD_OP[v[7]]))
            if compiled[v[1]] != compiled[v[4]]:
                field_deps[compiled[v[4]]].add(compiled[v[1]])
            field_counts[compiled[v[4]]] += 1

    @cache
    def ancestors(owner):
        result = {owner}
        for p in parents.get(owner, ()): result.update(ancestors(p))
        return result

    # Ancestor+descriptor are conservative alternatives. Multiple unrelated implementations of a callback may qualify.
    overrides = defaultdict(set)
    for m in methods:
        if flags[m] & (0x0008 | 0x0002 | 0x0400) or m[1].startswith("<"): continue
        for ancestor in ancestors(m[0]) - {m[0]}: overrides[ancestor,m[1]].add(ids[m])
    direct, alternatives, constructed = defaultdict(set), defaultdict(set), defaultdict(set)
    posts, calls, alternatives_used = set(), [], set()
    incoming = defaultdict(list)
    for v in records(raw):
        if v[0] != "C" or (v[1],v[2]) not in ids: continue
        caller = ids[v[1],v[2]]; target=(v[4],v[5]); opcode=v[6]
        if target in ids:
            callee=ids[target]; direct[caller].add(callee)
            calls.append((caller,int(v[3]),callee,OPS[opcode]))
            if compiled[v[1]] != compiled[v[4]]: incoming[compiled[v[4]]].append((caller,int(v[3]),callee))
            if v[5].startswith("<init>"): constructed[caller].add(v[4])
        if opcode in {"182", "185"} and target in overrides:
            alternatives[caller].update(overrides[target]); alternatives_used.add(target)
        if v[5].split("(",1)[0] in PLATFORM_POST and v[4].startswith(("android/","java/util/concurrent/","java/lang/Thread")):
            posts.add(caller)
    callback_edges = []
    for caller in sorted(posts):
        for cls in sorted(constructed[caller]):
            for base, desc in (("java/lang/Runnable","run()V"),("java/util/concurrent/Callable","call()Ljava/lang/Object;"),("java/lang/Thread","run()V")):
                target=(cls,desc)
                if base in ancestors(cls) and target in ids:
                    alternatives[caller].add(ids[target]); callback_edges.append((caller,ids[target],base))
    components = json.loads((BASE / "audit/fullscan/entrypoint_review.json").read_text())["manifest_entries"]
    kinds = {k.split(":",1)[1].replace(".","/"): k.split(":",1)[0] for k in components}
    roots = {}
    for m in methods:
        kind=kinds.get(m[0]); name=m[1].split("(",1)[0]
        if kind and name in LIFECYCLE[kind]: roots[ids[m]]=kind
    if not roots or not any(k == "service" for k in roots.values()): raise ValueError("Missing framework roots")
    strict=walk(roots,direct); may=walk(roots,direct,alternatives)
    files=defaultdict(list)
    table=[["method_id","file_id","class","name_and_descriptor","access","first_debug_line","last_debug_line","root_kind","direct_path","possible_path"]]
    for m in methods:
        i=ids[m]; f=compiled[m[0]]; files[f].append(i)
        table.append([i,f,*m,flags[m],*lines[m],roots.get(i,""),int(i in strict),int(i in may)])
    out.mkdir(parents=True,exist_ok=True)
    save_tsv(out/"methods.tsv.gz",table)
    save_tsv(out/"call_sites.tsv.gz",[["caller_id","source_line","callee_id","opcode"],*calls])
    save_tsv(out/"field_sites.tsv.gz",[["caller_id","source_line","declared_owner","field","descriptor","opcode"],*fields])
    save_tsv(out/"dispatch.tsv.gz",[["declared_owner","descriptor","possible_method_ids"],*[(a,b,",".join(map(str,sorted(overrides[a,b])))) for a,b in sorted(alternatives_used)]])
    save_tsv(out/"async_pairs.tsv.gz",[["caller_id","candidate_callback_id","base"],*sorted(set(callback_edges))])
    t=[["file_id","path","blob","review_waves","methods","explicit_path_methods","possible_path_methods","field_instructions_targeting_classes","distinct_external_field_sources","explicit_external_call_example_caller_line_target"]]
    for row in sorted(inventory.values(), key=lambda x:int(x["id"])):
        f=int(row["id"]); ms=set(files[f])
        edge=min(incoming[f],default=None)
        t.append([f,row["path"],row["git_blob"],row["review_waves"],len(ms),len(ms&strict),len(ms&may),field_counts[f],len(field_deps[f]),"" if not edge else "/".join(map(str,edge))])
    save_tsv(out/"java_roles.tsv.gz",t)
    totals=dict(source=REV,product_sources=len(inventory),compiled_product_classes=len(compiled),methods=len(methods),explicit_product_call_sites=len(calls),
        field_sites=len(fields),manifest_components=len(kinds),declared_callback_roots=len(roots),direct_methods=len(strict),possible_methods=len(may),direct_files=sum(bool(set(x)&strict) for x in files.values()),possible_files=sum(bool(set(x)&may) for x in files.values()),direct_async_pairs=len(set(callback_edges)),
        raw_call_sha256=hashlib.sha256(raw.read_bytes()).hexdigest(),api36_sha256="d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a")
    (out/"method_totals.json").write_text(json.dumps(totals,sort_keys=True,indent=2)+"\n")
    return totals


if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    for name in ("calls","detail","out"):p.add_argument("--"+name,type=Path,required=True)
    a=p.parse_args(); print(json.dumps(build(a.calls,a.detail,a.out)))
