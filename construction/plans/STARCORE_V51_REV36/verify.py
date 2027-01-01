"""Check plan integrity, work order sequence and optional source anchors. No phone access."""
import re, argparse, csv, hashlib, json, pathlib, subprocess, sys, tempfile
D=pathlib.Path(__file__).resolve().parent
def rows(name):
    with (D/name).open(encoding='utf-8',newline='') as f:
        return list(csv.DictReader(f,delimiter='\t'))
def check(x,why):
    if not x: raise ValueError(why)
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument('--app',type=pathlib.Path,help='Read-only path to pinned application checkout')
    ap.add_argument('--init',type=pathlib.Path,help='Write new local CSV work record outside this plan')
    args=ap.parse_args()
    check(__debug__,'Use python without -O')
    declared=set()
    for line in (D/'SHA256SUMS').read_text().splitlines():
        digest,path=line.split('  ',1)
        check(path not in declared and not (D/path).is_symlink(),'duplicate or indirect member')
        declared.add(path)
        check(path==pathlib.Path(path).name and hashlib.sha256((D/path).read_bytes()).hexdigest()==digest,path)
    check(declared=={f.name for f in D.iterdir() if f.is_file() and f.name!='SHA256SUMS'},'incomplete manifest')
    w=rows('orders.tsv')
    outputs=[x['accept'].split()[0] for x in w]
    check(len(set(outputs))==28 and all(re.fullmatch('[a-z]+[.]json',p) for p in outputs),'invalid output file')
    required=['S%02d.%d'%(i,j+1)for i,n in enumerate([3,4,3,3,3,4,3,3,2]) for j in range(n)]
    check([q['id'] for q in w]==required,'unique ordered identifiers')
    check([q['depends'] for q in w]==['-']+required[:-1],'nonlinear dependencies')
    check(all(len(q)==7 and all(q.values()) for q in w),'incomplete tickets')
    inherited=rows('inherit.tsv')
    for typ,n in [('KEY',463),('PROBE',104)]:
        values=[p['key'] for p in inherited if p['group']==typ]
        check(len(values)==len(set(values))==n,'inherit '+typ)
    check(len([p for p in inherited if p['key'].startswith('item/')])==27,'legacy ticket count')
    check(len(inherited)==567,'unknown items')
    charts=rows('charts.tsv')
    check(len(charts)==len(set(p['id']for p in charts))==47,'chart count')
    check([q['id']for q in charts[-18:]]==['R%02d'%i for i in range(1,19)],'research chart IDs')
    check({q['key'].split('/')[-1] for q in inherited if q['key'].startswith(('objects/researchCharts/','objects/legacyCharts/'))}=={q['id'] for q in charts},'chart ID drift')
    check(all(q['owner'] in {t[:3] for t in required} for q in inherited),'unknown owner')
    check(len([q for q in inherited if q['key'].startswith('objects/')])==165,'object count')
    m=json.loads((D/'anchors.json').read_text())
    check(sorted(p['anchor']for p in w)==sorted(q['name']+'#'+q['anchor'] for q in m['files']),'anchor mismatch')
    focus=rows('review109.tsv')
    deps=rows('additional19.tsv')
    check(len(focus)==109 and len(deps)==19 and len({r['path'] for r in focus+deps})==128,'review scope')
    check(all(r['order'] in required and all(r.values()) and r['formal422']=='UNKNOWN' for r in focus+deps),'review ticket')
    check(sum(int(r['resolvedNodes'])for r in focus)==287 and sum(r['sourceClass']=='BIND'for r in focus)==4,'review binding')
    if args.app:
        for r in focus+deps:
            p=args.app/r['path']
            check(p.is_file() and not p.is_symlink(),r['path'])
            if 'sha256' in r:check(hashlib.sha256(p.read_bytes()).hexdigest()==r['sha256'],r['path'])
        print('Review: 109 digests and 19 dependent paths matched.')
        for t in m['files']:
            b=(args.app/t['path']).read_bytes()
            check(len(b)==t['bytes'],'anchor length '+t['path'])
            check(hashlib.sha1(b'blob %d\0'%len(b)+b).hexdigest()==t['sha'],t['path']+' changed. Compare with the pinned tree first.')
            check(t['anchor']in b.decode().splitlines()[t['line']-1],t['path']+' anchor missing')
        print('Pinned anchors match. This does not verify the complete checkout or build.')
    for test in ('ledger_test.py','mechanism_test.py','report_test.py','source_test.py','join_test.py','trace_test.py','learning_test.py','chart_grid_test.py','close_test.py','flow_test.py','apk_test.py','close_links_test.py'):
        subprocess.run([sys.executable,'-B',D/test],check=True,cwd=D)
    if args.init:
        p=args.init.resolve()
        check(D not in p.parents,'put new record outside this plan')
        with p.open('x',encoding='utf-8',newline='') as f:
            c=csv.writer(f);c.writerow('ticket,status,appCommit,test,exitCode,producer,consumer,artifactSha256,reason,next'.split(','))
            for t in required:c.writerow([t,'OPEN']+['']*8)
    print('PLAN_OK batch=9 tasks=28 legacy=27 keys=463 probes=104 charts=47. No Android gate or prediction is certified.')
if __name__=='__main__':main()
