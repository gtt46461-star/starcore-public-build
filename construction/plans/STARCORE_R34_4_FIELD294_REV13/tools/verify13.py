"""Reopen latest plan and old audit. Does not accept APKs or field outcomes."""
import sys,subprocess,argparse,json,re,hashlib
from pathlib import Path
from collections import Counter
sys.dont_write_bytecode=True
from catalog13 import R,rev,data,catalog,ensure
from wave13 import work,sha,digest,BASE
def call(script,*args):
    return json.loads(subprocess.check_output([sys.executable,'-B',str(script),*map(str,args)]))
def integrity():
    sums={}
    for line in (R/'SHA256SUMS').read_text().splitlines():
        h,n=line.split('  ',1)
        ensure(n not in sums and (R/n).resolve().is_relative_to(R) and digest(R/n)==h,n)
        sums[n]=h
    ensure(set(sums)|{'SHA256SUMS'}=={p.relative_to(R).as_posix() for p in R.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'file set')
    def link(d,name):
        if name.startswith(('http://','https://')):return
        f,_,tag=name.partition('#')
        dest=(d.parent/f if f else d).resolve()
        ensure(dest.is_file() and dest.is_relative_to(R.parent),str(d)+' -> '+name)
        if tag:ensure('id="'+tag+'"' in dest.read_text(),name)
    for d in R.rglob('*.md'):
        for href in re.findall(r'\[[^\]\n]*\]\(([^)\s]+)\)',d.read_text()):link(d,href)
    for w in catalog():
        for c in w['cases']:
            if 'reference' in c:link(R,'./'+c['reference'])
def verify(a):
    if not __debug__:raise SystemExit('Run without -O')
    integrity()
    args=[]
    for k in ['source','report','jni']:
        if getattr(a,k):args.extend(['--'+k,getattr(a,k)])
    if a.scan:args.append('--scan')
    prior=call(rev(12)/'tools/verify12.py',*args)
    ensure(prior['verified'],'earlier revisions')
    doc=catalog()
    ensure(data('contracts13')==doc,'contract regeneration differs')
    allcases=[c for s in doc for c in s['cases']]
    counts=Counter(x['kind'] for x in allcases)
    ensure(counts==dict(card=31,special=112,join=262,capability=8,diagnostic=96,read_recovery=11,metric=44,object=165,regression=29,report_regression=300),'coverage')
    ensure(len({i for c in allcases for i in c.get('historicalIds',[])})==47,'historical')
    ensure(sum(len(c.get('requires',[])) for c in allcases)==80,'prerequisites')
    ensure(len([c for c in allcases if c['key'].startswith('OBJECT/researchCharts/')])==18,'charts')
    ensure(len([c for c in doc[-1]['cases'] if c['kind'] in ('diagnostic','object','metric','report_regression')])==305,'final report coverage')
    for w in doc:
        s=work(w['wave'],a.source)
        body=(R/'batches'/(w['wave']+'.md')).read_text()
        for c in w['cases']:
            if c['kind'] in ('card','special','capability'):ensure(c['key'] in body,c['key'])
        if a.source:
            for x in s['anchors']:ensure(x['state']!='REMAP_REQUIRED',x['path'])
    findings=data('findings13')
    result=dict(scope='PLAN_AND_SYNTHETIC_TESTS_ONLY',sealed=True,waves=len(doc),categories=counts,prior=prior,
        added=len(findings),ranges=sum(len(x['anchors']) for x in findings),paths=len({a['path'] for x in findings for a in x['anchors']}),probes=[])
    for x in findings:
        ensure(x['section'] in (R/'BATCHES.md').read_text(),x['id'])
        if a.source:
            for v in x['anchors']:
                lines=(a.source/v['path']).read_text().splitlines()
                ensure(0<v['first']<=v['last']<=len(lines) and sha(('\n'.join(lines[v['first']-1:v['last']])).encode())==v['range_sha256'],x['id'])
    tests=call(R/'tools/selftest13.py')
    ensure(tests==data('selftest13') and tests['eachCaseOmissionRejected']==len(allcases),'offline negative tests')
    result['omissionsRejected']=tests['eachCaseOmissionRejected']
    if a.source:
        for mod in ('storage','release','runtime','learning','charts','decision'):
            k='gate_'+mod
            run=call(R/'tools'/(k+'.py'),a.source,*(['--jvm'] if mod=='decision' else []))
            ensure(run==data(k),k)
            result['probes'].append(k)
    result.update(verified=True,androidRepair='NOT_EVALUATED')
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    for k in ['source','report','jni']:p.add_argument('--'+k,type=Path)
    p.add_argument('--scan',action='store_true')
    print(json.dumps(verify(p.parse_args()),ensure_ascii=False,indent=2))
