"""Check Rev10 coverage, source anchors, per-card instructions and captured counterexamples."""
import argparse
from collections import Counter
import csv
import gzip
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tempfile
from urllib.parse import unquote
import re

ROOT=Path(__file__).resolve().parent.parent
TOOLS=ROOT/'tools'
AUDIT=ROOT/'audit'
FULL=AUDIT/'fullscan'
def need(ok,why):
    if not ok:raise RuntimeError(why)
def data(p):return json.loads(p.read_text())
def records(path):
    with gzip.open(path,'rt') as f:return list(csv.DictReader(f,delimiter='\t'))
def run(args):
    return subprocess.check_output([sys.executable,'-B',*map(str,args)],text=True)
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--source',type=Path)
    p.add_argument('--probes',action='store_true',help='run actual Java/SQLite/CI counterexamples')
    p.add_argument('--jni-include',type=Path)
    p.add_argument('--candidate-artifacts',type=Path)
    p.add_argument('--android-jar',type=Path)
    a=p.parse_args()
    if (a.probes or a.android_jar or a.candidate_artifacts) and not a.source:p.error('--source is required')
    if a.source:a.source=a.source.resolve()
    manifest=ROOT/'SHA256SUMS'
    listed={path:h for h,path in (line.split('  ',1) for line in manifest.read_text().splitlines())}
    paths={p.relative_to(ROOT).as_posix() for p in ROOT.rglob('*') if p.is_file() and p!=manifest and '__pycache__' not in p.parts}
    need(paths==set(listed),'manifest missing/extra file')
    for k,h in listed.items():need(hashlib.sha256((ROOT/k).read_bytes()).hexdigest()==h,k)
    cards={c['id']:c for c in data(AUDIT/'repair_cards.json')}
    rows=data(AUDIT/'findings10.json')
    need(len(rows)==len({r['id'] for r in rows})==26 and len(cards)==31,'counts')
    for r in rows:
        owner=cards[r['owner']]
        need(owner['wave']==r['wave'] and r['change'] in owner['modifications'] and r['acceptance'] in owner['acceptance'],r['id'])
        for key in [r['owner'],*r['consumers']]:
            c=cards[key]
            section=(ROOT/'batches'/(c['wave']+'.md')).read_text().split('<a id="'+key.lower()+'"></a>',1)[1].split('<a id="',1)[0]
            need(r['id'] in c['revision10Findings'] and r['id'] in section and '(../'+r['contract']+')' in section,r['id']+' '+key)
        need((ROOT/r['contract']).is_file(),'contract missing')
        if a.source:
            s=r['source']
            obj=subprocess.check_output(['git','-C',str(a.source),'rev-parse',s['revision']+':'+s['path']],text=True).strip()
            raw=subprocess.check_output(['git','-C',str(a.source),'cat-file','blob',obj])
            need(obj==s['blob'] and hashlib.sha256(raw.splitlines()[s['line']-1]).hexdigest()==s['line_sha256'],r['id']+' source')
    for name in ['README.md','EXECUTE.md','REV10_AUDIT.md','VERIFICATION_10.md','JAVA_INTEGRATION_10.md','SOURCE_COVERAGE.md',*[r['contract'] for r in rows]]:
        page=ROOT/name
        for link in re.findall(r'\]\(([^) ]+)\)',page.read_text()):
            if '://' not in link and link.split('#')[0]:
                need((page.parent/unquote(link.split('#')[0])).is_file(),str(page)+': '+link)
    stats=data(FULL/'coverage_summary.json')
    scan=records(FULL/'source_file_analysis.tsv.gz')
    product=records(AUDIT/'product_bytecode.tsv.gz')
    unresolved=records(AUDIT/'product_port_followup.tsv.gz')
    need(len(scan)==stats['path_versions_analyzed'] and len({r['git_blob'] for r in scan})==stats['unique_analyzed_git_blobs'],'distinct scope')
    for tree,n in stats['analyzed_paths_per_tree'].items():
        need(sum(tree in r['roles'].split('|') for r in scan)==n,tree)
    need(sum('application' in r['roles'].split('|') and r['path'].startswith('app/') for r in scan)==1970,'app scope')
    if a.source:
        out=subprocess.check_output(['git','-C',str(a.source),'ls-tree','-rz',stats['heads']['application'],'--','app'])
        exact={item.split(b'\t',1)[1].decode():item.split(b'\t',1)[0].split()[2].decode() for item in out.split(b'\0') if item}
        need(exact=={r['path']:r['git_blob'] for r in scan if r['path'].startswith('app/') and 'application' in r['roles'].split('|')},'1970 source blobs')
    need(len(product)==1409 and len(unresolved)==168 and {r['source'] for r in product if not r['manifest_roots_via_file_call_edges']}=={r['path'] for r in unresolved},'port coverage')
    need(all(r['port_to_investigate'] and r['acceptance_for_this_file'] for r in unresolved),'missing per-file follow-up')
    bc=data(AUDIT/'product_bytecode_summary.json')
    need(sum(int(r['declared_methods']) for r in product)==bc['methods']==34081 and sum(int(r['call_sites']) for r in product)==bc['call_sites']==353570,'bytecode')
    source_only_review=records(FULL/'unresolved_java_uses.tsv.gz')
    need(len(source_only_review)==132,'usage evidence')
    bpaths={r['path'] for r in unresolved}
    spaths={r['path'] for r in source_only_review}
    merged=records(AUDIT/'role_union.tsv.gz')
    need(len(merged)==179 and len(bpaths & spaths)==121 and len(bpaths-spaths)==47 and len(spaths-bpaths)==11,'union counts')
    need({r['path'] for r in merged}==bpaths|spaths,'union paths')
    with tempfile.TemporaryDirectory() as tmp:
        merged_path=Path(tmp)/'role_union.tsv.gz'
        run([TOOLS/'star_union.py',ROOT,merged_path])
        need(gzip.decompress(merged_path.read_bytes())==gzip.decompress((AUDIT/'role_union.tsv.gz').read_bytes()),'union ports')

    r3=(ROOT/'CHARTS_01_06.md').read_text();need('实际 Edge 数为 0' in r3 and '图显示的边目前只取 lag=1' not in r3,'R03 erratum')
    if a.probes:
        expected=stats['heads']['application']
        actual=subprocess.check_output(['git','-C',str(a.source),'rev-parse','HEAD'],text=True).strip()
        need(actual==expected and subprocess.run(['git','-C',str(a.source),'diff','--quiet','HEAD','--','app']).returncode==0,'host tests require clean pinned app')
    passed=[]
    if a.probes:
        commands=[('legacy_and_history',[TOOLS/'test_legacy_and_history.py',a.source]),('star_research_observed',[TOOLS/'star_research_probe.py',a.source]),('star_charts_result',[TOOLS/'star_charts_probe.py','--source',a.source]),('star_release_result',[TOOLS/'star_release_probe.py','--app',a.source,'--sign',a.source,'--plan',ROOT])]
        for key,cmd in commands:
            need(json.loads(run(cmd))==data(AUDIT/(key+'.json')),key)
            passed.append(key)
        runtime=run([TOOLS/'star_runtime_probe.py','--source',a.source])
        need(runtime.strip()==(AUDIT/'star_runtime_results.txt').read_text().strip(),'runtime')
        passed.append('star_runtime')
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)
            run([TOOLS/'fullscan/reflective_adapter_probe.py',a.source,path])
            need(data(path/'reflective_adapter_probe.json')==data(FULL/'reflective_adapter_probe.json'),'reflection')
        passed.append('reflection')
        jni=['--jni-include',a.jni_include] if a.jni_include else []
        storage=json.loads(run([TOOLS/'star_storage_probe.py',a.source,*jni]))
        recorded=data(AUDIT/'star_storage_probe.json')
        # Allocated block sizes and SQLite output sizes depend on the test volume.
        need(storage['casLogical']==storage['casNativeReported'] or storage['casLogical']==int(storage['casNativeReported']),'CAS length')
        need(storage['casAllocated']>storage['casLogical'] and storage['recover']==recorded['recover'] and storage['cleanupRetry']==recorded['cleanupRetry'] and storage['rebuildRetry']==recorded['rebuildRetry'],'native storage')
        passed.append('star_storage')
    if a.candidate_artifacts:
        result=json.loads(run([TOOLS/'star_historical_probe.py','--app',a.source,'--index',FULL/'source_file_analysis.tsv.gz','--signed-zip',a.candidate_artifacts/'field-296-signed.zip']))
        need(result==data(AUDIT/'star_historical_result.json'),'historical receipt')
        passed.append('historical_fixtures')
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)
            run([TOOLS/'star_dex_probe.py','--app',a.source,'--signed-zip',a.candidate_artifacts/'field-296-signed.zip','--out',path])
            for name in ['star_dex_result.json','star_dex_members.json']:
                need(data(path/name)==data(AUDIT/name),name)
            for name in ['star_dex_sources.tsv.gz','star_dex_classes.tsv.gz']:
                need(gzip.decompress((path/name).read_bytes())==gzip.decompress((AUDIT/name).read_bytes()),name)
        passed.append('candidate_dex')
    if a.android_jar:
        with tempfile.TemporaryDirectory() as td:
            run([TOOLS/'bytecode_audit.py','--source',a.source,'--android-jar',a.android_jar,'--output',td])
            need(data(Path(td)/'product_bytecode_summary.json')==bc,'full compilation bytecode')
        passed.append('full_java_compilation')
    print(json.dumps({'payload_files':len(paths),'findings':len(rows),'source_anchors_reopened':bool(a.source),'per_wave_primary':dict(sorted(Counter(r['wave'] for r in rows).items())),'app_paths':1970,'product_java':len(product),'methods':bc['methods'],'call_sites':bc['call_sites'],'bytecode_followups':168,'unique_role_followups':len(merged),'executed':passed},ensure_ascii=False,indent=2))

if __name__=='__main__':main()
