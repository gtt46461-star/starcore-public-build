"""Source-level leads for the 144 files unresolved in the older DEX reachability screen."""
import csv,tempfile,hashlib,json,re,subprocess as sp,argparse,collections
from pathlib import Path as P
D=P(__file__).resolve().parent
def main(a):
 p=a.plan.resolve().with_name('STARCORE_R34_4_FIELD294_REV16')
 data=list(csv.DictReader((p/'audit/dex16.tsv').read_text().splitlines(),delimiter='\t'))
 t={P(x['source']).stem:x for x in data if x['manifestFilePath']=='0' and x['manifestPlusVirtual']=='0'}
 if len(t)!=144:raise ValueError('old inventory')
 active={x['source'] for x in data if x['source'] not in (y['source'] for y in t.values())}
 def parse(repo):
  app=repo/'app/src'
  return {str(f.relative_to(repo)):hashlib.sha256(f.read_bytes()).hexdigest() for f in sorted(app.rglob('*.java'))}
 base,trial=parse(a.source),parse(a.candidate)
 if sum(x.startswith('app/src/main/') for x in base)!=1408:raise ValueError('base identity')
 changed=sorted(n for n,v in trial.items()if base.get(n)!=v)
 if set(base)-set(trial):raise ValueError('deleted inputs')
 idx=collections.defaultdict(list)
 with tempfile.TemporaryDirectory() as d:
  d=P(d)
  (d/'names').write_text('\n'.join(sorted(t)))
  sp.run(['javac','-encoding','UTF-8','-proc:none','-d',str(d),str(D/'Refs19.java')],check=True)
  for root,files,kind in [(a.source,base,'base'),(a.candidate,changed,'patch')]:
   (d/'java').write_text('\n'.join(files))
   raw=sp.check_output(['java','-Xmx512m','-cp',str(d),'Refs19',str(d/'names'),str(d/'java')],cwd=root).decode()
   for l in raw.splitlines():
    name,f,k,n,m=l.split('\t')
    if f.startswith('app/src/main/'):g='mainOther' if f in active else 'mainUnresolved' if P(f).stem in t else 'newJava'
    else:g=f.split('/')[2]
    idx[name].append(dict(version=kind,group=g,role=k,path=f,line=int(n),method=m))
 tokens=re.compile(r'[A-Za-z_][A-Za-z0-9_]*')
 files=[f for f in (a.source/'app/src/main').rglob('*')if f.is_file() and f.suffix in ['.xml','.c','.cpp','.inc','.h','.json','.js','.kt'] and 'vendor' not in f.parts]
 for f in sorted(files):
  text=f.read_text(errors='replace')
  for name in sorted(set(tokens.findall(text)) & t.keys()):
   idx[name].append(dict(version='base',group='other',role='token',path=str(f.relative_to(a.source)),line=text.count('\n',0,text.find(name))+1))
 rows=[]
 for name,row in sorted(t.items()):
  hits=idx[name]
  def has(*g):return any(x['group'] in g and x['version']=='base' and x['role']=='symbol' for x in hits)
  category=('OTHER_SOURCE_SYMBOL' if has('mainOther') else 'UNRESOLVED_CLUSTER' if has('mainUnresolved') else 'TEXT_ONLY' if any(x['group'] in ['mainOther','mainUnresolved','other'] and x['version']=='base' for x in hits) else 'TEST_SYMBOL' if has('test','androidTest') else 'NO_PRODUCTION_LEAD')
  c=row['source']
  rows.append(dict(path=c,bucket=category,dexIncoming=int(row['incomingCrossFileSites']),dexWithCode=int(row['withCode']),changedInCandidate=c in changed,sha256=base[c],leads=hits))
 return dict(scope='SOURCE_LEADS_NOT_RUNTIME_OR_CALL_PROOF',scannedJava=len(base),appTests=sum(not k.startswith('app/src/main/') for k in base),changedJava=len(changed),otherFiles=len(files),buckets=collections.Counter(x['bucket']for x in rows),literalMain=sum(any(h['role']=='literal' and h['group'].startswith('main')for h in x['leads'])for x in rows),hasTestSymbol=sum(any(h['role']=='symbol' and h['group'] in ['test','androidTest']for h in x['leads'])for x in rows),candidateWithNewOrModifiedSourceHints=sum(any(h['version']=='patch' for h in x['leads'])for x in rows),rows=rows)
if __name__=='__main__':
 ap=argparse.ArgumentParser()
 for k in ['source','candidate','field','plan']:ap.add_argument('--'+k,type=P,required=True)
 print(json.dumps(main(ap.parse_args()),sort_keys=True,ensure_ascii=False,indent=1))
