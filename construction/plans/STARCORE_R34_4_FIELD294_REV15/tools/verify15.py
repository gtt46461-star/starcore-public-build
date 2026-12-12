"""Plan checks and optional baseline replay. Does not sign a build or approve device evidence."""
from pathlib import Path
import argparse,json,sys,re,hashlib,subprocess,zipfile,io,tempfile,collections
sys.dont_write_bytecode=True
from catalog15 import catalog,ensure,data,rev,R
from wave15 import work,digest,BASE
def run(file,*args):
    return json.loads(subprocess.check_output([sys.executable,'-B',str(file),*map(str,args)]))
def integrity():
    hashes={}
    for line in (R/'SHA256SUMS').read_text().splitlines():
        h,k=line.split('  ',1)
        p=R/k
        ensure(k not in hashes and p.resolve().is_relative_to(R) and digest(p)==h,k)
        hashes[k]=h
    ensure(set(hashes)|{'SHA256SUMS'}=={p.relative_to(R).as_posix() for p in R.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'plan files')
    for d in R.rglob('*.md'):
        for uri in re.findall(r'\[[^\]\n]*\]\(([^)\s]+)\)',d.read_text()):
            if uri.startswith('https://'): continue
            path,_,frag=uri.partition('#')
            p=(d.parent/path if path else d).resolve()
            ensure(p.is_file() and any(p.is_relative_to(rev(n).resolve()) for n in range(10,16)),str(d)+' '+uri)
            if frag:ensure('id="'+frag+'"' in p.read_text(),str(d)+' '+uri)
def check(args):
    if not __debug__:raise SystemExit('run without -O')
    integrity()
    src=args.source;report=args.report
    if args.scan:ensure(src and args.jni,'--scan requires --source and --jni')
    if report:ensure(digest(report)=='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264','expected old 294 only')
    oldargs=[]
    for key in ('source','report','jni'):
        if getattr(args,key):oldargs+=['--'+key,getattr(args,key)]
    if args.scan:oldargs+=['--scan']
    if args.git294:oldargs+=['--git294']
    old=run(rev(14)/'tools/verify14.py',*oldargs)
    ensure(old['verified'],'prior')
    batch=catalog()
    ensure(batch==data('contracts15'),'regenerate contracts')
    allrows=[x for w in batch for x in w['cases']]
    oldrows=[x for w in data('contracts14',14) for x in w['cases']]
    rowmap={x['key']:x for x in allrows}
    ensure(len(batch)==10 and len(oldrows)==1178 and len(rowmap)==len(allrows)==1328,'counts')
    ensure(all(rowmap[x['key']]==x for x in oldrows),'prior lost')
    findings=data('findings15')
    ensure(len({x['id'] for x in findings})==len(findings)==30,'increment')
    for w in batch:
        doc=(R/'batches'/(w['wave']+'.md')).read_text()
        material=work(w['wave'],src)
        if src:
            ensure(material['observedHead']==BASE and all(k['state']!='REMAP_REQUIRED' for k in material['anchors']),'source mismatch')
        for c in w['cases']:
            ensure(c['owner'] in w['cards'] and c['key'] in doc,'missing case '+c['key'])
    for x in findings:
        file,frag=x['section'].split('#')
        ensure(x['anchors'] and 'id="'+frag+'"' in (R/file).read_text(),x['id'])
        if src:
            for v in x['anchors']:
                lines=(src/v['path']).read_text().splitlines()
                a,b=v['first'],v['last']
                ensure(0<a<=b<=len(lines) and hashlib.sha256('\n'.join(lines[a-1:b]).encode()).hexdigest()==v['range_sha256'],x['id'])
    result=run(R/'tools/selftest15.py')
    ensure(result==data('selftest15') and result['eachCaseOmissionRejected']==1328,'selftests')
    checked=[]
    if src and report:
        with tempfile.TemporaryDirectory() as tmp:
            dest=Path(tmp)
            with zipfile.ZipFile(report) as z:
                member,=[n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
                with zipfile.ZipFile(io.BytesIO(z.read(member))) as inner:inner.extractall(dest)
            common=['--source',src,'--field',dest]
            jobs='clock15 retention15 frames15 ledger15 throughput15 open15 admission15 frontier15'.split()
            for k in jobs:
                actual=run(R/'tools'/(k+'.py'),*common)
                ensure(actual==data(k),k+' replay differs')
                checked.append(k)
    return dict(verified=True,scope='PLAN_AND_HOST_ONLY',batches=len(batch),cases=len(allrows),
       groups=collections.Counter(x['kind'] for x in allrows),new=len(findings),
       sourceFiles=len({v['path'] for x in findings for v in x['anchors']}),sourceAnchors=sum(len(x['anchors']) for x in findings),
       baseline=old['baseline'],report=old['report'],
       hostReplays=checked,compare294=bool(args.git294 and checked),omissions=result['eachCaseOmissionRejected'],
       negativeIntegration=result['integrationAttacksRejected']+result['additionalIntegrationRejections'],bindingRejections=result['stageBindingRejections'],priorHostReplays=old['hostReplays'],device='NOT_RUN',androidRepair='NOT_EVALUATED')
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for name in ('source','report','jni'):p.add_argument('--'+name,type=Path)
    for name in ('scan','git294'):p.add_argument('--'+name,action='store_true')
    print(json.dumps(check(p.parse_args()),indent=2))
