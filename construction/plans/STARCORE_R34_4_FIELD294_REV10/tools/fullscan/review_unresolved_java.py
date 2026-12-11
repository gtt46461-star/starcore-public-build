#!/usr/bin/env python3
"""Collect actual line-level evidence for every production Java file without a conservative entrypoint path."""
import argparse,collections,csv,gzip,json,re,subprocess
from pathlib import Path,PurePosixPath
from source_scan import HEADS,tree,scope,write_gzip
def read_tsv(p):
    with gzip.open(p,'rt',encoding='utf-8') as h:return list(csv.DictReader(h,delimiter='\t'))
def main():
    ap=argparse.ArgumentParser();ap.add_argument('repo',type=Path);ap.add_argument('out',type=Path);a=ap.parse_args()
    roles={r['path']:r['source_evidence'] for r in read_tsv(a.out/'mainline_source_disposition.tsv.gz')};refs_by_path={r['path']:r for r in read_tsv(a.out/'production_java_references.tsv.gz')}
    unsettled={p for p,r in roles.items() if r=='manual_dynamic_or_offline_usage_review'};names={n:p for p in sorted(unsettled) for n in refs_by_path[p]['top_level_types'].split('|') if n};pattern=re.compile(rb'(?<![A-Za-z0-9_$])(?:'+b'|'.join(re.escape(n.encode()) for n in sorted(names,key=lambda s:(-len(s),s)))+rb')(?![A-Za-z0-9_$])')
    paths=tree(a.repo,HEADS['application']);byblob=collections.defaultdict(list)
    # Search current code, registries and release tooling, including tests. Exclude historical plan snapshots/verification artefact contents.
    for p,(_,oid) in sorted(paths.items()):
        sn=scope(p);suffix=PurePosixPath(p).suffix
        if sn not in ('app-production-java','app-tracked-generated','app-device-test','app-host-test','app-manifest-resource-asset','tool-schema-training','ci-dispatch-and-workflows','build-config'):continue
        if suffix not in ('.java','.py','.sh','.yml','.json','.jsonl','.xml','.csv','.tsv','.txt','.gradle','.sql','.inc','.c','.h'):continue
        byblob[oid].append(p)
    hits=collections.defaultdict(lambda:collections.defaultdict(list));self_info={}
    def record(p,kind,location):
        bucket=hits[p][kind]
        if location not in bucket:bucket.append(location)
    reader=subprocess.Popen(['git','-C',str(a.repo),'cat-file','--batch'],stdin=subprocess.PIPE,stdout=subprocess.PIPE)
    for oid,pp in sorted(byblob.items()):
        reader.stdin.write((oid+'\n').encode());reader.stdin.flush();hdr=reader.stdout.readline().split();b=reader.stdout.read(int(hdr[2]));assert reader.stdout.read(1)==b'\n' and hdr[0].decode()==oid
        if not pattern.search(b):continue
        for i,line in enumerate(b.splitlines(),1):
            ms=list(pattern.finditer(line))
            if not ms:continue
            for m in ms:
                nm=m.group().decode();target=names[nm]
                before=line[:m.start()].rstrip();after=line[m.end():].lstrip()
                # Conservative evidence categories. Method references inside comments/strings are descriptive, never proof of a call.
                static_form=bool(re.search(rb'\bnew\s*$',before) or re.match(rb'(?:\.\s*[A-Za-z_$][\w$]*\s*\(|::|\.class\b)',after))
                maybe_text=b'"' in before and before.count(b'"')%2==1 or before.lstrip().startswith((b'//',b'/*',b'*'))
                for p in pp:
                    if p==target:continue
                    sn=scope(p)
                    if sn in ('app-host-test','app-device-test'): kind=sn+('-call-shape' if static_form and not maybe_text else '-mention')
                    elif sn in ('app-production-java','app-tracked-generated'):
                        if p not in roles:kind='packaged-registry-data'
                        elif 'LegacySourceLockManifest' in p:kind='legacy-hash-registry'
                        elif roles.get(p)=='manual_dynamic_or_offline_usage_review':kind='unresolved-production-peer'
                        else:kind='entry-linked-source-mention'
                    elif sn=='app-manifest-resource-asset':kind='packaged-registry-data'
                    else:kind='build-ci-tool-reference'
                    record(target,kind,p+':'+str(i))
        for p in pp:
            if p in unsettled:
                mainline=re.search(rb'\b(?:public\s+static|static\s+public)\s+void\s+main\s*\(',b)
                self_info[p]=b[:mainline.start()].count(b'\n')+1 if mainline else None
    reader.stdin.close();reader.stdout.close();assert reader.wait()==0
    keys=['entry-linked-source-mention','unresolved-production-peer','app-device-test-call-shape','app-host-test-call-shape','app-device-test-mention','app-host-test-mention','build-ci-tool-reference','legacy-hash-registry','packaged-registry-data']
    counts=collections.Counter();flags=collections.Counter();rows=[]
    for p in sorted(unsettled):
        h=hits[p]
        if self_info.get(p):v='class-declares-host-main'
        elif h.get('app-host-test-call-shape') or h.get('app-device-test-call-shape'):v='test-call-shaped-reference'
        elif h.get('entry-linked-source-mention'):v='mentioned-by-entry-linked-production-file'
        elif h.get('unresolved-production-peer'):v='mentioned-by-other-unresolved-production-file'
        elif h.get('build-ci-tool-reference'):v='only-legacy-data-build-test-mentions'
        elif h.get('legacy-hash-registry') or h.get('packaged-registry-data'):v='registry-or-lock-without-observed-caller'
        elif h:v='test-mention-only'
        else:v='no-reference-in-scanned-active-scopes'
        counts[v]+=1;flags.update(k for k in keys if h.get(k))
        def compact(k):
            xs=sorted(set(h.get(k,()))); return json.dumps({'line_count':len(xs),'locations':xs[:5]},ensure_ascii=False,separators=(',',':'))
        rows.append((p,refs_by_path[p]['top_level_types'],v,self_info.get(p) or '',*[compact(k) for k in keys]))
    write_gzip(a.out/'unresolved_java_uses.tsv.gz',rows,['path','top_level_names','observed_evidence','declared_main_line',*keys])
    (a.out/'unresolved_java_uses.json').write_text(json.dumps({'head':HEADS['application'],'outstanding_paths':len(unsettled),'distinct_files_per_primary_evidence':dict(counts),'files_with_each_evidence_kind_can_overlap':dict(flags),'searched_files':sum(len(v) for v in byblob.values()),'evidence_limits':'Only line-level mentions, limited to 5 example anchors per column. A test/CI mention or a method-like token never proves that a released process invoked it.'},sort_keys=True,indent=2)+'\n')
if __name__=='__main__':main()
