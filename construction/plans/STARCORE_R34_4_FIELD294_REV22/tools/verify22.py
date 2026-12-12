#!/usr/bin/env python3
"""Plan and reproducibility checks only. Never issue production status from this program."""
import argparse,hashlib,json,sys,subprocess as sp,re
from pathlib import Path as P
sys.dont_write_bytecode=True
import coverage22
root=P(__file__).resolve().parents[1]
old=root.with_name(root.name[:-2]+'21')
def need(v,msg):
    if not v:raise ValueError(msg)
def read(n):return json.loads((root/'audit'/(n+'.json')).read_bytes())
def run(*args):return sp.check_output([sys.executable,'-B',*map(str,args)])
def scan():
    names={'SHA256SUMS'}
    for line in (root/'SHA256SUMS').read_text().splitlines():
        sha,f=line.split('  ',1);p=root/f
        need(f not in names and p.resolve().is_relative_to(root) and p.is_file() and not p.is_symlink()
             and hashlib.sha256(p.read_bytes()).hexdigest()==sha,'hash '+f)
        names.add(f)
    need(names=={p.relative_to(root).as_posix() for p in root.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'inventory')
    for f in root.glob('*.md'):
        for href in re.findall(r'\]\(([^)#]+)(?:#[^)]*)?\)',f.read_text()):
            need((root/href).exists(),str(f)+' broken link '+href)
    return len(names)
def check():
    f=read('field')
    need(f['actionType']=={'NEW_FAMILY':7} and f['operator']=={'CREATE':7} and
         f['registeredModelKinds']=={'FIXED_GRAPH':5} and f['cursorRowSum']==1100 and
         f['statuses']=={'FAILED_TERMINAL':5,'PENDING':1,'WAIT_INPUT':1},'report')
    need([sum(r[t] for r in f['matrixSpecAndCheckpoint'].values()) for t in [0,1]]==[91,49],'matrices')
    need(f['calendar']['eligible']==2057 and f['inventory']['research_development_receipt_v2']==0,'scope')
    a,b,c=[read(k) for k in ['baseline','deep','number']]
    need(a['cursorRejectedOf4']==2 and b['cursorRejectedOf4']==4 and dict(a,cursorRejectedOf4=4)==b,'cursor')
    for x,vals in [(b,(1410,239,249)),(c,(987,271,262))]:
        need((x['steps'],x['fixed']['hits'],x['adaptive']['hits'])==vals and x['onlineSteps']==8570 and
             x['steps']==x['nonzeroSteps'] and x['dim']==182 and x['pit']==857 and x['targetFlips']==16
             and x['referenceReadout']==857 and x['frequency']['hits']==257,'learning')
    need(b['frequency']['trace']==c['frequency']['trace'],'control')
    for arm,counts in [('baseline',[56,88,32]),('disjoint',[56,74,10])]:
        result=read('evolution')[arm]
        need(result['formalActions']==result['certificates']==0 and [r['usable'] for r in result['rounds']]==counts,'rounds')
        for r in result['rounds']:
            need(not r['promoted'] and r['stopReasons'] and len(set(r['parentKeys']))==2,'promotion')
            for p in r['comparisons'].values():
                need(sum(p[k] for k in ['both','onlyChild','onlyControl','neither'])==r['evaluationSize'] and
                    p['delta']==p['onlyChild']-p['onlyControl']==p['childHits']-p['controlHits'],'pairs')
    w=read('window')
    need(w['before']['identical']==240 and w['before']['noEditRefs']==400 and w['after']['mutationRefusal']==4 and
         all(w['after'][k]==0 for k in 'inertRngDiff identical lostRefs reversed mutationNoOpOrInvalid noEditRefs zeroOnProbe'.split()),'window')
    m=read('matrix')
    need(m['after']==m['projected'] and m['before'][0]==m['after'][0] and m['before'][1:]==[10,1,.25]
         and m['after'][1:]==[50,5,.55] and len(m['rejected'])==4,'matrix')
    t=read('receipts');g=read('gate')
    need(t['tested']==40 and len(t['changed'])==12 and len(t['referenceOnly'])==45 and t['ready']['unknownDue']==1,'queue')
    need(len(g['results'])==18 and [k for k,v in g['results'].items() if v=='NONE']==['controlled'] and g['actualBets']==0,'gate')
    edits=read('patches')
    need(len(edits)==6 and len(read('source'))==114 and set(edits)<=set(read('source')),'inputs')
    for path,p in edits.items():
        s=(root/p['patch']).read_text()
        need('diff --git a/'+path+' b/'+path+'\nindex '+p['baseBlob']+'..'+p['resultBlob']+' ' in s,'patch '+path)
def verify():
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',type=P)
    parser.add_argument('--report',type=P)
    args=parser.parse_args()
    need(args.source or not args.report,'use --source with --report')
    total=scan();check()
    prev=json.loads(run(old/'tools/verify21.py'))
    need(prev['contracts']==1504 and prev['cards']==31,'previous revision')
    waves=[json.loads(run(root/'tools/wave22.py','work','W%02d'%i))for i in range(1,11)]
    sizes=[len(w['cases'])for w in waves]
    need(sizes==[80,38,69,96,30,84,171,237,177,522] and len({k for w in waves for k in w['capture19']})==1504,'key drift')
    cards=read('work22')
    need([c for w in waves for c in w['cards']]==['A%02d'%i for i in range(1,32)]==list(cards),'card drift')
    for w in waves:
        need(w['status']=='WORKLIST_ONLY' and set(w['revision21'])==set(w['revision22'])==set(w['cards']),'work')
        for k,p in w['revision22'].items():
            need(w['capture19'][k]['mode']=='case' and p['files'] and p['minimum']>=2 and p==cards[k],'case '+k)
    tests=coverage22.selftest()
    need(tests['accepted']==31 and tests['rejected']==279,'coverage')
    out=dict(scope='PLAN_AND_HOST_ONLY',cards=31,contracts=sum(sizes),perWave=sizes,roleRecords=3*sum(sizes),
             members=total,coverageShape=tests,device=False,release=False,sourceReplayed=False,reportReplayed=False)
    if args.source:
        opts=['--source',args.source]
        if args.report:opts+=['--report',args.report]
        log=run(root/'lab/reproduce.py',*opts).decode().splitlines()
        out.update(sourceReplayed=True,reportReplayed=bool(args.report),replay=json.loads(log[-1]),checks=log[:-1])
    return out
if __name__=='__main__':print(json.dumps(verify(),indent=2,sort_keys=True))
