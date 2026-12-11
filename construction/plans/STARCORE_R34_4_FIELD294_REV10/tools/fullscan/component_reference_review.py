#!/usr/bin/env python3
"""Summarize conservative evidence from full_source_scan outputs. This is a source heuristic, not runtime tracing."""
import argparse,csv,gzip,json,re,subprocess,collections
from pathlib import Path
from xml.etree import ElementTree as ET
from source_scan import HEADS,write_gzip,tree
def main():
    ap=argparse.ArgumentParser();ap.add_argument("repo",type=Path);ap.add_argument("out",type=Path); a=ap.parse_args(); out=a.out
    def blob(p):return subprocess.check_output(["git","-C",str(a.repo),"show",HEADS["application"]+":"+p])
    with gzip.open(out/"production_java_references.tsv.gz","rt") as f:rs=list(csv.DictReader(f,delimiter="\t"))
    simple=collections.defaultdict(set);edges={};qname={}; bypath={r["path"]:r for r in rs}
    for r in rs:
        p=r["path"];edges[p]=set(filter(None,r["outgoing_paths"].split("|")))
        for c in filter(None,r["top_level_types"].split("|")):simple[c].add(p);qname[r["package"]+"."+c]=p
    ns=re.search(rb"namespace\s+['\"]([^'\"]+)['\"]",blob("app/build.gradle")).group(1).decode()
    android="{http://schemas.android.com/apk/res/android}"
    comps=ET.fromstring(blob("app/src/main/AndroidManifest.xml")); roots={}
    for e in comps.iter():
        if e.tag not in ("application","activity","service","receiver","provider","activity-alias"):continue
        name=e.get(android+"targetActivity") if e.tag=="activity-alias" else e.get(android+"name")
        if not name:continue
        n=ns+name if name.startswith(".") else (name if "." in name else ns+"."+name)
        roots[e.tag+":"+n]={"path":qname.get(n),"process":e.get(android+"process",":default"),"exported":e.get(android+"exported")}
    pn=[r["path"] for r in roots.values() if r["path"]];seen=set(pn);todo=list(seen)
    while todo:
        p=todo.pop()
        for d in edges[p]-seen:seen.add(d);todo.append(d)
    fixed=tree(a.repo,HEADS["application"])
    dynamic={}
    git=subprocess.Popen(["git","-C",str(a.repo),"cat-file","--batch"],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
    for p in sorted(edges):
        key=fixed[p][1];git.stdin.write((key+"\n").encode());git.stdin.flush()
        g=git.stdout.readline().split();b=git.stdout.read(int(g[2]));assert git.stdout.read(1)==b"\n" and g[0].decode()==key
        for m in re.finditer(rb'(?:(?:Class\.)?forName|createOptionalEngine)\s*\(\s*"([\w.$]+)"',b):
            name=m.group(1).decode();jp=qname.get(name)
            if jp:dynamic.setdefault(p,{}).setdefault(jp,[]).append(b[:m.start()].count(b"\n")+1)
    git.stdin.close();git.stdout.close();assert git.wait()==0
    named_seen=set(seen);todo=list(seen)
    while todo:
        p=todo.pop()
        for d in (edges[p]|set(dynamic.get(p,{})))-named_seen:named_seen.add(d);todo.append(d)
    def tag(p):
        if p in pn:return "manifest_entry"
        if p in seen:return "static_path_from_manifest_entry"
        if p in named_seen:return "named_loader_or_downstream_review_runtime_guard"
        if p.startswith("app/build/generated"):return "tracked_generated_requires_binding_review"
        return "manual_dynamic_or_offline_usage_review"
    write_gzip(out/"mainline_source_disposition.tsv.gz",((p,tag(p),bypath[p]["lexical_incoming_files"],bypath[p]["lexical_outgoing_files"]) for p in sorted(edges)),["path","source_evidence","incoming","outgoing"])
    (out/"entrypoint_review.json").write_text(json.dumps({"head":HEADS["application"],"namespace":ns,"manifest_entries":roots,"results":dict(collections.Counter(map(tag,edges))),"named_loader_literals":dynamic,"unresolved_manifest_classes":[c for c,r in roots.items() if not r["path"]],"caveat":"All methods of a file are collapsed. Static reverse/forward paths include cold guards and are not proof of execution. Reflection, JNI, generated variants, class names in data, superclass dispatch and external callbacks may bypass a source edge."},ensure_ascii=False,sort_keys=True,indent=2)+"\n")
if __name__=="__main__":main()
