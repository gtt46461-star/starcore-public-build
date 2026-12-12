"""Quarantined retrospective replay with the original R908 VM. No external actions."""
from pathlib import Path as P
import csv,json,math,subprocess as sp,struct,hashlib,argparse,collections,itertools,zipfile,io,tempfile
D=P(__file__).resolve().parent
J=P('app/src/main/java/com/ethk3/novaonepro')
V=P('app/src/main/assets/research/r967_history/R908_125_algorithms.tsv')
def check(x,msg):
 if not x:raise ValueError(msg)
def scope(raw):
 d=next(t for t in json.loads(raw)['recentEvidence'] if t['table']=='draws')
 check(d['complete'] and len(d['rows'])==5000,'draws incomplete')
 for x in d['rows']:
  y=tuple(int(x['n'+str(j)]) for j in range(1,11))
  t,f=int(x['open_time']),int(x['first_seen_at'])
  check(x['dirty']=='0' and sorted(y)==list(range(1,11)) and f>=t,'draws invalid')
  yield x['issue'],(t,f,y)
def data(o,f):
 m={};diff=set()
 def add(rows):
  for k,t in rows:
   if k in m:
    z=m[k]
    check((z[0],z[2])==(t[0],t[2]),'conflicting draw')
    if z[1]!=t[1]:diff.add(k)
    t=(t[0],max(t[1],z[1]),t[2])
   m[k]=t
 for n in ['870c','89d1','fabe','9325','173','0a0f','211']:
  with zipfile.ZipFile(o/(n+'.zip')) as z:
   with zipfile.ZipFile(io.BytesIO(z.read(next(i for i in z.namelist() if i.endswith('STARCORE_FULL_REPORT.zip'))))) as raw:add(scope(raw.read('DIAGNOSTIC_SCOPE.json')))
 add(scope((f/'DIAGNOSTIC_SCOPE.json').read_bytes()))
 check(len(m)==13085,'population')
 keys=sorted(m);r=[m[k] for k in keys];kept=[];lengths=[];cnt=collections.Counter();past=0;last=0
 for i,(t,seen,y) in enumerate(r):
  if i:check(t>r[i-1][0],'clock')
  past=0 if i==0 or t-r[i-1][0]!=60000 else min(480,past+1)
  reason=None
  if past<96:reason='short'
  elif any(s>=t-5000 for _,s,_ in r[i-past:i]):reason='lateInputs'
  elif last>=t-5000:reason='previousLabelLate'
  if reason:cnt[reason]+=1;lengths.append(0);continue
  kept.append(i);lengths.append(past);last=seen
 check(len(kept)+sum(cnt.values())==len(r),'calendar')
 return r,kept,lengths,dict(unique=len(m),firstSeenConflicts=len(diff),excluded=dict(cnt),actions=len(kept),full480=lengths.count(480)),keys[0]
def part(s,key):
 a=s.index(key);b=s.index('{',a);level=1
 for i in range(b+1,len(s)):
  level+=int(s[i]=='{')-int(s[i]=='}')
  if not level:return s[a:i+1]
 raise ValueError(key)
def build(root,src,trial):
 names=['AlgorithmGenomeR908','AlgorithmGenomeVmR908','V51ChecksumEngine','AlgorithmInventionLabR908','HistoricalStrategyInventionR908']
 for n in names:
  k=J/(n+'.java')
  check((src/k).read_bytes()==(trial/k).read_bytes(),'remap '+n)
  if n in names[:3]:(root/k.name).write_bytes((src/k).read_bytes())
 h=(src/J/'HistoricalStrategyInventionR908.java').read_text()
 t=(src/J/'AlgorithmInventionLabR908.java').read_text()
 f=h[h.index('private static final String[] ATOMS'):h.index('private HistoricalStrategyInventionR908()')]+part(h,'public static final class Profile')
 for key in ['private static double[] freq(','private static int gap(','private static int findPosition(','private static double permutationSimilarity(','private static double clamp01(']:f+='\n'+part(h,key)
 m='\n'.join(part(t,x) for x in ['private static double[] inputs(','private static double[] average(','private static double value('])
 for key in ['margin = score - 0.10d * observation.localSpread','margin==scan.best.margin&&ordinal<scan.best.ordinal','selected[10]=margin;selected[11]=score','update[9]=hit; update[12]=(actual-1)/9.0d; update[13]=hit-selected.score']:check(key in t,'scoring drift')
 code=(D/'Replay.java.in').read_text().replace('@METHODS@',m).replace('@FEATURES@',f)
 (root/'Replay.java').write_text(code)
 sp.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',str(root),*map(str,root.glob('*.java'))],check=True)
def replay(root,a):
 r,ii,w,stats,first=data(a.originals,a.field)
 check((a.source/V).read_bytes()==(a.candidate/V).read_bytes(),'assets')
 v=list(csv.DictReader((a.source/V).read_text().splitlines(),delimiter='\t'))
 check(len(v)==125 and all(max(x['trained_until_issue'],x['future_last_issue'],x['earliest_use_issue'])<first for x in v),'archive chronology')
 elite=sorted([i for i,z in enumerate(v) if int(z['future_n'])>=120 and int(z['future_hit'])*5>=2*int(z['future_n'])],key=lambda j:-float(v[j]['future_hit_rate']))
 check(len(elite)==5,'historical set')
 tests=[(i,'warm','train')for i in range(125)]+[(i,mode,learn)for i in elite for mode,learn in [('cold','train'),('warm','fixed')]]
 (root/'pool').write_text(''.join('\t'.join([v[i]['genome_spec'],v[i]['state_blob'] if mode=='warm' else 'cold',learn])+'\n'for i,mode,learn in tests))
 (root/'clock').write_text(''.join(str(k)+':'+','.join(map(str,t[2]))+'\n'for k,t in zip(w,r)))
 build(root,a.source,a.candidate)
 sp.run(['java','-Xmx512m','-cp',str(root),'com.ethk3.novaonepro.Replay',root/'pool',root/'clock',root/'raw'],check=True)
 raw=(root/'raw').read_bytes()
 check(len(raw)==len(tests)*len(ii)*2,'byte count')
 return v,elite,raw,r,ii,w,stats
def args():
 ap=argparse.ArgumentParser()
 for n in ['source','candidate','field','originals','plan']:ap.add_argument('--'+n,type=P,required=True)
 return ap.parse_args()
def expanded(root,a,old):
 k=P('docs/5.4.2/10_ORIGINAL_SNAPSHOT/STARCORE_R926_CLOSURE_PLAN_20260907/05_基线证据/用户原始5.4.0检测报告.txt')
 check((a.source/k).read_bytes()==(a.candidate/k).read_bytes(),'old snapshot change')
 raw=(a.source/k).read_text().split('[TABLE v57_algorithm_genome_r908]')[1].split('[END_TABLE rows=153 status=OK]')[0]
 v=list(csv.DictReader(raw.strip().splitlines(),delimiter='\t',quoting=csv.QUOTE_NONE))
 idx={(r['genome_spec'],r['state_blob']):i for i,r in enumerate(old)}
 todo=[];inds=[]
 for x in v:
  check(max(x['future_last_issue'],x['trained_until_issue'],x['earliest_use_issue'])<'202611010001','later source')
  key=(x['genome_spec'],x['state_blob'])
  if key in idx:inds.append(idx[key])
  else:
   inds.append(135+len(todo));todo.append('\t'.join([*key,'train'])+'\n')
 check(len(v)==153 and len(todo)==49,'extra arms')
 (root/'extra').write_text(''.join(todo))
 sp.run(['java','-Xmx512m','-cp',str(root),'com.ethk3.novaonepro.Replay',root/'extra',root/'clock',root/'delta'],check=True)
 return v,inds,(root/'delta').read_bytes()
def summarize(first,second,probe):
 v,elite,raw,d,idx,w,stats=first
 newest,mapping,raw2=second
 old=list(zip(*struct.iter_unpack('>135H',raw)))
 more=list(zip(*struct.iter_unpack('>49H',raw2)))
 check(len(old)==135 and len(more)==49 and len(probe)==16,'trace')
 traces=old+more
 n=len(idx)
 calendar=range(n)
 check(n==4210 and all(len(x)==n for x in traces+probe),'same calendar')
 triples=list(itertools.combinations(range(1,11),3))
 def labels(vec):
  return [int(d[t][2][p//120] in triples[p%120])for p,t in zip(vec,idx)]
 def digest(vec):return hashlib.sha256(struct.pack('>'+str(n)+'H',*vec)).hexdigest()
 def chunks(vec):return [sum(vec[n*i//5:n*(i+1)//5]) for i in range(5)]
 def mx(vec):
  z=top=0
  for h in vec:
   z=0 if h else z+1;top=max(top,z)
  return top
 outcomes=[labels(t)for t in traces]
 def diff(a,b):
  h=sum(outcomes[a]);k=sum(outcomes[b])
  plus=sum(i>j for i,j in zip(outcomes[a],outcomes[b]))
  minus=plus+k-h
  blocks=[z-t for z,t in zip(chunks(outcomes[a]),chunks(outcomes[b]))]
  change=sum(i!=j for i,j in zip(traces[a],traces[b]))
  discordant=plus+minus
  ways=math.comb(discordant,plus);total=ways
  for i in range(plus,discordant):
   ways=ways*(discordant-i)//(i+1);total+=ways
  check(change>=discordant and sum(blocks)==h-k,'paired identity')
  return dict(changed=change,onlyChild=plus,onlyParent=minus,net=h-k,segments=blocks,
    descriptiveSignTail=round(total/(1<<discordant),10))
 def audit(entries,loc):
  ids={r['genome_id']:i for i,r in enumerate(entries)}
  edges=[];scores=[];freq=collections.Counter(digest(traces[i])for i in loc)
  for j,x in enumerate(entries):
   i=loc[j];vec=outcomes[i];sig=digest(traces[i]);r=ids.get(x['parent_ids'])
   if r is not None:
    check(int(entries[r]['generation'])<int(x['generation']),'inverted ancestry')
    edges.append(dict(child=j+1,parent=r+1,depthGap=int(x['generation'])-int(entries[r]['generation']),**diff(i,loc[r])))
   scores.append(dict(row=j+1,generation=int(x['generation']),archived=[int(x['future_hit']),int(x['future_n'])],
       status=x['status'],segments=chunks(vec),hits=sum(vec),maxLoss=mx(vec),distinctActions=len(set(traces[i])),trace=sig,cluster=freq[sig]))
  relation=lambda x:'same' if x['changed']==0 else 'ahead' if x['net']>0 else 'behind' if x['net']<0 else 'tied'
  return dict(population=len(scores),uniqueTraces=len(freq),largestGroup=max(freq.values()),minimum=min(s['hits']for s in scores),
      maximum=max(s['hits']for s in scores),atLeast34=sum(s['hits']*100>=n*34 for s in scores),retainedParentEdges=len(edges),
      edges=edges,scorecards=scores,pairedSummary=dict(collections.Counter(relation(t)for t in edges)),
      directConsecutive=sum(x['depthGap']==1 for x in edges),winsEverySegment=sum(min(x['segments'])>0 for x in edges),
      passesSignScreen=sum(t['descriptiveSignTail']<=.05/len(edges) for t in edges))
 arms=[]
 for j,i in enumerate(elite):
  a,b,c=probe[1+3*j:4+3*j]
  check(a==traces[i] and sum(c)==n and set(b)=={0},'elite ablation changed')
  r=next(k for k,row in enumerate(newest)if row['genome_id']==v[i]['genome_id'])
  arms.append(dict(row=i+1,original=[int(v[i]['future_hit']),int(v[i]['future_n'])],generation=int(v[i]['generation']),
    newerRow=r+1,newerStateHits=sum(outcomes[mapping[r]]),newerStateDiff=diff(mapping[r],i),
    hits=sum(outcomes[i]),segments=chunks(outcomes[i]),longestLoss=mx(outcomes[i]),trace=digest(a),flatScans=sum(c),
    directMinimumSpreadDifferences=sum(q!=t for q,t in zip(a,probe[0])),withoutSpreadSame=sum(q==t for q,t in zip(a,b)),
    fromCold=diff(125+j*2,i),withoutUpdate=diff(126+j*2,i)))
 return dict(scope='ARCHIVED_VM_RETROSPECTIVE_DEVELOPMENT_ONLY_NO_FUTURE_AUTHORITY',calendar=stats,blockN=n//5,
   original=audit(v,range(125)),later=audit(newest,mapping),elite=arms,penaltyAloneHits=sum(labels(probe[0])),
   initialArms=135,changedOrExtra=49,ablationReplay=5,rawHash=hashlib.sha256(raw+raw2).hexdigest(),
   authorizations=0,certified=0)
def main():
 from ablate import probe
 a=args()
 with tempfile.TemporaryDirectory() as tmp:
  root=P(tmp);base=replay(root,a);later=expanded(root,a,base[0]);q=probe(root,base[1])
  return summarize(base,later,q)
if __name__=='__main__':print(json.dumps(main(),sort_keys=True,indent=1,allow_nan=False))
