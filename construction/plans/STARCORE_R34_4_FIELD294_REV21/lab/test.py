"""Reproduce searches on an isolated host. Never authorize action or publish a child."""
import sys,tempfile,json,hashlib,subprocess as sp,struct,csv,collections,itertools
from pathlib import Path as P
D=P(__file__).resolve().parent
sys.path.insert(0,str(D.parent/'replay'))
import importlib.util
spec=importlib.util.spec_from_file_location('historic_replay',D.parent/'replay/test.py')
r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r)
def run(root,a):
 rows,ii,lens,stats,first=r.data(a.originals,a.field)
 v=list(csv.DictReader((a.source/r.V).read_text().splitlines(),delimiter='\t'))
 old=sorted([i for i,z in enumerate(v) if int(z['future_n'])>=120 and int(z['future_hit'])*5>=2*int(z['future_n'])],key=lambda j:-float(v[j]['future_hit_rate']))
 r.check(len(old)==5 and stats['actions']==4210 and all(v[i]['future_last_issue']<first for i in old),'reference')
 (root/'elite').write_text(''.join(v[i]['genome_spec']+'\n'for i in old))
 (root/'clock').write_text(''.join(str(k)+':'+','.join(map(str,t[2]))+'\n'for k,t in zip(lens,rows)))
 r.build(root,a.source,a.candidate)
 sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(root),'-d',root,D/'Build.java'],check=True)
 sp.run(['java','-cp',str(root),'com.ethk3.novaonepro.Build',root/'elite',root/'lab',root/'meta'],check=True)
 s=(root/'Replay.java').read_text().replace('public class Replay','public class Instrumented').replace('int pos;','int pos;boolean flat;')
 s=s.replace('int best=-1;','double hi=-1,lo=2;int best=-1;').replace('double margin=score-', 'hi=Math.max(hi,score);lo=Math.min(lo,score);double margin=score-')
 s=s.replace('obs=x[best].clone();','flat=hi==lo;obs=x[best].clone();').replace('out.writeShort(pick[i]);','out.writeShort(pick[i]+(pool.get(i).flat?2000:0));')
 (root/'Instrumented.java').write_text(s)
 sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(root),'-d',root,root/'Instrumented.java'],check=True)
 sp.run(['java','-Xmx512m','-cp',str(root),'com.ethk3.novaonepro.Instrumented',root/'lab',root/'clock',root/'captures'],check=True)
 return (root/'captures').read_bytes(),(root/'meta').read_text(),[rows[i][2]for i in ii]
def main():
 with tempfile.TemporaryDirectory() as tmp:
  raw,meta,labels=run(P(tmp),r.args())
  return combine(raw,meta,labels,*repair(P(tmp)))
def analyze(blob,meta,labels):
 lines=[q.split('\t') for q in meta.splitlines()]
 r.check(len(lines)==55 and len(blob)==55*2*len(labels),'arm count')
 n=len(labels)
 trio=list(itertools.combinations(range(1,11),3))
 groups=collections.defaultdict(list);rows=[]
 raw=list(zip(*struct.iter_unpack('>55H',blob)))
 out=[]
 for i,((kind,left,right,digest,grade,cell),select) in enumerate(zip(lines,raw)):
  acts=[a%2000 for a in select]
  r.check(all(0<=a<1200 for a in acts),'action')
  hits=[int(y[a//120] in trio[a%120])for a,y in zip(acts,labels)]
  run=loss=0
  for h in hits:
   run=0 if h else run+1;loss=max(loss,run)
  segments=[sum(hits[k*n//5:(k+1)*n//5])for k in range(5)]
  parents=[]
  if kind!='OLD':
   for p in (int(left),int(right)):
    if p<0:continue
    x,b=out[p];parents.append(dict(parent=p,changed=sum(a!=q for a,q in zip(x,acts)),onlyChild=sum(i>j for i,j in zip(hits,b)),
      onlyParent=sum(i<j for i,j in zip(hits,b)),segments=[z-k for z,k in zip(segments,rows[p]['segments'])]))
  out.append((acts,hits))
  t=hashlib.sha256(struct.pack('>'+str(n)+'H',*acts)).hexdigest()
  row=dict(kind=kind,left=int(left),right=int(right),program=digest,cell=cell,grade=grade=='true',trace=t,
    flat=sum(a>=2000 for a in select),hits=sum(hits),loss=loss,segments=segments,parents=parents)
  rows.append(row)
  groups[kind].append(row)
 def summary(q):
  return dict(n=len(q),hashes=len(set(v['program']for v in q)),cells=len(set(v['cell']for v in q)),grade=sum(x['grade']for x in q),
    behaviours=len(set(v['trace']for v in q)),uniqueVersusOld=len(set(v['trace']for v in q)-set(t['trace'] for t in rows[:5])),
    flatAll=sum(x['flat']==n for x in q),sameAsOld=sum(x['trace']==rows[0]['trace'] for x in q),
    gainEachParent=sum(bool(x['parents'])and all(y['onlyChild']>y['onlyParent']for y in x['parents'])for x in q),
    allBlocksBetter=sum(bool(x['parents'])and all(min(y['segments'])>0 for y in x['parents'])for x in q),
    minHits=min(x['hits']for x in q),maxHits=max(x['hits']for x in q),
    atLeast34=sum(100*x['hits']>=34*n for x in q))
 r.check(all(row['flat']==n and row['trace']==rows[0]['trace'] for row in rows[:5]),'old')
 return dict(scope='ORIGINAL_OPERATORS_RETROSPECTIVE_HOST_EXPERIMENT_NO_CERTIFICATION',arms=rows,
  actions=n,groups={k:summary(q)for k,q in groups.items()},mutants=summary([x for x in rows if x['kind'] not in ('SEED','CROSS','OLD')]),
  proposed=summary(rows[5:]),real=0)
def repair(root):
 sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-cp',str(root),'-d',root,D/'Causal.java'],check=True)
 sp.run(['java','-cp',str(root),'com.ethk3.novaonepro.Causal',root/'fix',root/'keys'],check=True)
 sp.run(['java','-Xmx512m','-cp',str(root),'com.ethk3.novaonepro.Instrumented',root/'fix',root/'clock',root/'pair'],check=True)
 return (root/'pair').read_bytes(),(root/'keys').read_text()
def combine(raw,meta,labels,blob,keys):
 z=analyze(raw,meta,labels);n=len(labels)
 cols=list(zip(*struct.iter_unpack('>60H',blob)))
 trio=list(itertools.combinations(range(1,11),3));rows=[]
 def arm(col):
  trace=[k%2000 for k in col]
  r.check(len(trace)==n and all(0<=v<1200 and k<3200 for v,k in zip(trace,col)),'action or flag')
  hits=[int(y[k//120] in trio[k%120]) for k,y in zip(trace,labels)]
  seg=[sum(hits[q*n//5:(q+1)*n//5]) for q in range(5)]
  return hits,trace,seg
 r.check(arm([0]*n)==arm([2000]*n) and arm([1199]*n)==arm([3199]*n),'flat flag changed outcome')
 for j,line in enumerate(keys.splitlines()):
  kind,a,b,g=line.split('\t')
  h,x,s=arm(cols[2*j]);u,y,t=arm(cols[2*j+1])
  loss=run=0
  for v in h:
   run=0 if v else run+1;loss=max(loss,run)
  rows.append(dict(kind=kind,axes=[int(a),int(b)],program=g,hits=sum(h),fixedHits=sum(u),segments=s,fixedSegments=t,
       maxLoss=loss,fixedFlat=sum(c>=2000 for c in cols[2*j+1]),flat=sum(c>=2000 for c in cols[2*j]),changed=sum(i!=k for i,k in zip(x,y)),
       onlyUpdated=sum(i>k for i,k in zip(h,u)),onlyFixed=sum(i<k for i,k in zip(h,u)),
       trace=hashlib.sha256(struct.pack('>'+str(n)+'H',*x)).hexdigest()))
 r.check(len(rows)==30 and len(blob)==60*n*2,'grid')
 z['readoutExperiment']=dict(candidates=30,operators=2,signatures=len(set(x['trace'] for x in rows)),flatAll=sum(x['flat']==n for x in rows),
   flatScans=sum(x['flat'] for x in rows),updateChanges=sum(x['changed']>0 for x in rows),ahead=sum(x['hits']>x['fixedHits']for x in rows),
   behind=sum(x['hits']<x['fixedHits']for x in rows),aheadAllFive=sum(all(i>k for i,k in zip(x['segments'],x['fixedSegments'])) for x in rows),
   bestHits=max(x['hits']for x in rows),atLeast34=sum(100*x['hits']>=n*34 for x in rows),rows=rows)
 return z
if __name__=='__main__':print(json.dumps(main(),sort_keys=True,indent=1,allow_nan=False))
