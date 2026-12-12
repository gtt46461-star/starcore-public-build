#!/usr/bin/env python3
"""Plan and reproducibility checks only. Never issue production status from this program."""
import argparse,hashlib,json,sys,subprocess as sp,re
from pathlib import Path as P
sys.dont_write_bytecode=True
root=P(__file__).resolve().parents[1]
old=root.with_name(root.name[:-2]+'23')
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
def verify():
    ap=argparse.ArgumentParser()
    ap.add_argument('--source',type=P);ap.add_argument('--report',type=P)
    args=ap.parse_args()
    need(args.source or not args.report,'report needs source')
    total=scan()
    def replay(name,tool,*items):
        got=json.loads(run(root/'lab'/tool,*items))
        need(got==read(name),'reproduction mismatch '+name)
    src=args.source.resolve() if args.source else None
    inputs=read('locked296');oldblobs=read('compare294')
    need(len(inputs)==218 and sum(n.endswith('.java') for n in inputs)==204 and len(oldblobs)==14,'audit inputs')
    if src:
        diff=[]
        for n,h in inputs.items():
            f=src/n
            need(not f.is_symlink() and f.resolve().is_relative_to(src) and f.is_file(),'input '+n)
            b=f.read_bytes()
            need(hashlib.sha256(b).hexdigest()==h,'changed '+n)
            if n in oldblobs and hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()!=oldblobs[n]:
                diff.append(n)
        need(set(oldblobs)<=set(inputs) and len(diff)==1 and diff[0].endswith('/AutoFetchService.java'),'pair')
    prior=json.loads(run(old/'tools/verify23.py',*sys.argv[1:]))
    need(prior['cards']==31 and prior['contracts']==1504 and prior['roleRecords']==4512,'previous')
    waves=[json.loads(run(root/'tools/wave24.py','work','W%02d'%i)) for i in range(1,11)]
    table=read('tasks')
    need([k for w in waves for k in w['cards']]==list(table) and len(table)==31,'inventory')
    sizes=[len(w['cases'])for w in waves]
    need(sizes==[80,38,69,96,30,84,171,237,177,522] and len({k for w in waves for k in w['capture19']})==1504,'keys')
    for w in waves:
        need(w['status']=='WORKLIST_ONLY' and set(w['revision24'])==set(w['cards']),'work')
        for k in w['cards']:
            v=table[k]
            need(w['revision24'][k]==v and v['files'] and v['task'] in w['actions'][k] and
                len(w['revision23'][k]['ids'])==v['cases23'] and v['wave']==w['wave'],'card '+k)
    need(sum(x['cases23']for x in table.values())==1562,'scenarios')
    q=read('index')
    need(q['missingCellRejected']==[w['wave']for w in waves] and q['duplicateTradeRejected']==['W09','W10']
         and list(q['accepted'].values())==[n*3 for n in sizes],'index')
    replay('negative','negative24.py')
    if src:
        for n,script in [('claims','claims.py'),('post','post24.py'),('release','release24.py'),('bound','bound24.py')]:
            replay(n,script,src)
    if args.report:
        report=args.report.resolve()
        replay('field','field24.py',report)
        replay('index','index24.py',report)
    return dict(revision=24,waves=10,cards=31,contracts=sum(sizes),roles=3*sum(sizes),scenarios=1562,
         members=total,journeyProbes=read('negative'),sourceChecked=len(inputs)if src else 0,
         reportReplayed=bool(args.report),oldReplay=prior.get('replay'),android=False,device=False,release=False,
         scope='PLAN_AND_HOST_ONLY'if src else 'PLAN_ONLY')
if __name__=='__main__':print(json.dumps(verify(),indent=2,sort_keys=True))
