"""Fail-closed preflight. This verifies indexing and reference tests, never an Android release."""
import csv,hashlib,json,argparse,re,subprocess,sys,tempfile,shutil
from pathlib import Path
D=Path(__file__).resolve().parent
def need(v,name):
 if not v:raise ValueError(name)
def load(p):
 with p.open(encoding='utf-8-sig')as f:return list(csv.DictReader(f))
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def gitblob(path):
 b=path.read_bytes()
 return hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()
def checkold(o):
 pairs=[];probes={};tasks=dict(re.findall(r'^\|(\d\d\.\d)\|([^|]+)\|', (o/'batches.md').read_text(),re.M))
 pairs.extend(('F'+t[:2],'item/'+t)for t in tasks)
 for path,keys in [('checks',['报告键']),('metrics',['指标']),('objects',['组','对象']),('rules',['诊断']),('tasks',['任务']),('needs',['需求键']),('sections',['来源','章节键'])]:
  for r in load(o/(path+'.csv')):
   pairs.append((r.get('主查批')or 'F'+r['主责'][:2],'/'.join([path]+[r[k]for k in keys])))
 for i,b in enumerate(['07','07','07','08','07','05'],1):pairs.append(('F'+b,'recursion/G%02d'%i))
 for k in range(28,35):
  for r in load(o/f'cases{k}.csv'):
   need(r['编号']not in probes and r['工单']in tasks,'case');probes[r['编号']]=r['工单']
 for key in ['mechanisms','blueprints']:
  for r in load(o/(key+'.csv')):
   h=r['机制'];need(h not in probes,'mechanism');probes[h]='07.2'if h in ('H19','H20','H32')else '05.3'
 need(set(probes)=={letter+f'{i:02}'for letter,k in [('H',32),('C',72)]for i in range(1,k+1)},'104')
 need(len(pairs)==len(set(p for _,p in pairs))==463 and len(tasks)==27,'463')
 return dict(cards=tasks,items=pairs,probes=probes)
def cards(a,ref,anchors):
 need([r['id']for r in a]==list(ref['cards']),'card order')
 need(set(r['batch']for r in a)=={'F%02d'%i for i in range(1,11)},'batches')
 for r in a:
  need(set(r)==set('id batch title file anchor change io reject test'.split()) and all(x and x.strip()for x in r.values()),'missing')
  need(r['batch']=='F'+r['id'][:2]and r['title']==ref['cards'][r['id']]and r['file']in anchors,'mapping')
  for k in ['change','io','reject','test']:need(len(r[k])>=20,'thin '+r['id']+' '+k)
def files(root,manifest):
 for line in manifest:
  h,p=line.split('  ',1);f=root/p
  need(f.is_file()and not f.is_symlink()and f.resolve().is_relative_to(root.resolve())and digest(f)==h,'changed '+p)
def sources(root,flat,w,a):
 for r in w:
  meta=a[r['file']];p=root/(r['file']if flat else meta['path'])
  need(p.is_file()and gitblob(p)==meta['blob'] and r['anchor']in p.read_text(),'414 file/anchor '+str(p))
def oldcheck(path,ref):
 files(path,ref['hashes'])
 need(json.dumps(checkold(path),ensure_ascii=False)==json.dumps(ref['map'],ensure_ascii=False),'inventory changed')
def main():
 p=argparse.ArgumentParser();p.add_argument('--rev34',type=Path);p.add_argument('--app414',type=Path);p.add_argument('--flat',action='store_true');args=p.parse_args()
 need(sys.flags.optimize==0,'disable Python optimization')
 files(D,(D/'SHA256SUMS').read_text().splitlines())
 w=load(D/'work35.csv');a=json.loads((D/'anchors.json').read_text());ref=json.loads((D/'index34.json').read_text())
 cards(w,ref['map'],a)
 need(len(a)==21 and len(ref['map']['items'])==463 and len(ref['map']['probes'])==104,'index')
 if args.rev34:oldcheck(args.rev34,ref)
 if args.app414:sources(args.app414,args.flat,w,a)
 rejects=0
 def fail(test):
  nonlocal rejects
  try:test()
  except (AssertionError,ValueError,KeyError,FileNotFoundError):rejects+=1;return
  raise RuntimeError('unexpected pass')
 for field,bad in [('id','01.3'),('title','X'),('file','absent'),('batch','F09'),('reject','')]:
  fail(lambda:cards([dict(w[0],**{field:bad})]+w[1:],ref['map'],a))
 fail(lambda:cards(w[:-1],ref['map'],a));fail(lambda:cards(w+[w[-1]],ref['map'],a))
 fail(lambda:files(D,['0'*64+'  anchors.json']))
 if args.app414:fail(lambda:sources(args.app414,args.flat,[dict(w[0],anchor='__fake___')],a))
 if args.rev34:fail(lambda:oldcheck(args.rev34,dict(ref,map={})))
 for k in ('slowstage','ledger'):
  for f in (D/k).rglob('*.py'):compile(f.read_text(),str(f),'exec')
 subprocess.run(['sh','slowstage/contracts/check.sh'],cwd=D,check=True)
 subprocess.run(['sh','slowstage/overlay/check.sh'],cwd=D,check=True)
 subprocess.run([sys.executable,'-B','ledger/test.py'],cwd=D,check=True)
 print('Rev35 PASS: 10 batches / 27 cards / 21 source files / index 463 + 104. Injections rejected:',rejects,'Rev34 read:',bool(args.rev34),'APP414 read:',bool(args.app414),'REAL_ALLOWED=0')
if __name__=='__main__':main()
