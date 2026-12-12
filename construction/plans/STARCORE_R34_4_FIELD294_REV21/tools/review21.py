"""Independent accounting checks on the aggregate exhibits. No promotion, no live I/O."""
import json,copy,math,collections,re,functools,itertools
from pathlib import Path as P
D=P(__file__).resolve().parents[1]
def need(ok,why):
 if not ok:raise ValueError(why)
def number(n,lo,hi):return type(n) is int and lo<=n<=hi
def same(a,b,why):
 freeze=lambda z:json.dumps(z,sort_keys=True,separators=(',',':'),allow_nan=False)
 need(freeze(a)==freeze(b),why)
@functools.lru_cache(maxsize=2048)
def tail(wins,losses):
 # Independent upper-tail calculation by symmetry. Integers avoid underflow.
 n=wins+losses
 term=1;total=0
 for k in range(min(wins-1,losses)+1):
  total+=term;term=term*(n-k)//(k+1)
 return round((total if losses<wins else (1<<n)-total)/(1<<n),10)
def summary(rows,base,count):
 traces={r['trace'] for r in rows}
 return dict(n=len(rows),hashes=len({r['program'] for r in rows}),cells=len({r['cell'] for r in rows}),
  grade=sum(r['grade'] for r in rows),behaviours=len(traces),uniqueVersusOld=len(traces-base),
  flatAll=sum(r['flat']==count for r in rows),sameAsOld=sum(r['trace'] in base for r in rows),
  gainEachParent=sum(bool(r['parents']) and all(p['onlyChild']>p['onlyParent'] for p in r['parents']) for r in rows),
  allBlocksBetter=sum(bool(r['parents']) and all(min(p['segments'])>0 for p in r['parents']) for r in rows),
  minHits=min(r['hits'] for r in rows),maxHits=max(r['hits'] for r in rows),atLeast34=sum(100*r['hits']>=34*count for r in rows))
def check(data):
 rep,vm,lab,archive=(data[k]for k in ('compare','replay','lab','legacy'))
 need(vm['scope']=='ARCHIVED_VM_RETROSPECTIVE_DEVELOPMENT_ONLY_NO_FUTURE_AUTHORITY' and vm['authorizations']==vm['certified']==lab['real']==0,'provenance')
 need(lab['scope']=='ORIGINAL_OPERATORS_RETROSPECTIVE_HOST_EXPERIMENT_NO_CERTIFICATION' and
      rep['scope']=='OVERLAPPING_RETAINED_REPORTS_NOT_INDEPENDENT_CONFIRMATION' and rep['shadow']['strictOosIndividualKeysProven'] is False,'authority')
 same([r['input'] for r in rep['reports']],['870c','89d1','fabe','9325','173','0a0f','211','294'],'calendar order')
 need(len(rep['reports'])==8 and sum(r['drawsAdded']for r in rep['reports'])==vm['calendar']['unique']==rep['draws']['unique'],'calendar')
 for i,row in enumerate(rep['reports']):
  for key in ('shadow','newSettled','returned','left','R82','R82left'):
   p=row[key]
   need(number(p['n'],0,rep['draws']['unique']) and number(p['hits'],0,p['n']),'report counts')
   same(p['rate'],round(p['hits']/p['n'],7) if p['n'] else None,'report rate')
  prev82=rep['reports'][i-1] if i else {'R82':dict(n=0),'R82unsettled':0}
  need(prev82['R82']['n']+prev82['R82unsettled']+row['R82freshRows']-row['R82left']['n']==row['R82']['n']+row['R82unsettled'],'R82 flow')
  prev=rep['reports'][i-1] if i else {'shadow':dict(hits=0,n=0)}
  for k in ('hits','n'):
   need(row['shadow'][k]==prev['shadow'][k]+row['newSettled'][k]+row['returned'][k]-row['left'][k],'snapshot ledger')
 end=rep['reports'][-1];before=rep['reports'][-2]
 need(end['R82freshRows']==0 and all(before['R82'][k]-end['R82left'][k]==end['R82'][k]for k in ('hits','n')),'champion retention')
 need(sum(x['shadow']['n']for x in rep['reports'])==rep['shadow']['rawSettledRows'],'repeated')
 need(sum(x['newSettled']['n']for x in rep['reports'])==rep['shadow']['uniqueSettled']['n'],'unique')
 unique=rep['shadow']['uniqueSettled']
 for key in ('hits','n'):
  need(sum(x['newSettled'][key] for x in rep['reports'])==unique[key]==end['shadow'][key]+rep['shadow']['missingFromLast'][key],'union')
 same(unique['rate'],round(unique['hits']/unique['n'],6),'union rate')
 count=vm['calendar']['actions']
 need(count==lab['actions']==vm['blockN']*5 and count+sum(vm['calendar']['excluded'].values())==vm['calendar']['unique'],'PIT')
 seen={}
 def score(x):
  need(number(x['hits'],0,count) and all(type(a)==int and 0<=a<=count//5 for a in x['segments']) and len(x['segments'])==5 and sum(x['segments'])==x['hits'],'slices')
  need(isinstance(x['trace'],str) and re.fullmatch('[0-9a-f]{64}',x['trace']),'digest')
  loss=x.get('maxLoss',x.get('loss'))
  need(number(loss,0,count-x['hits']),'loss bounds')
  same(seen.setdefault(x['trace'],(x['segments'],loss)),(x['segments'],loss),'same actions different outcomes')
 def paired(c,p,edge):
  need(c['hits']-p['hits']==edge['onlyChild']-edge['onlyParent'],'paired count')
  need(c['hits']-edge['onlyChild']>=0 and p['hits']+edge['onlyChild']<=count,'four cells')
  need(all(type(edge[k])==int and edge[k]>=0 for k in ['onlyChild','onlyParent','changed'])and edge['onlyChild']+edge['onlyParent']<=edge['changed']<=count,'disagreement')
  need((p['trace']==c['trace'])==(edge['changed']==0),'action witness')
  need([i-j for i,j in zip(c['segments'],p['segments'])]==edge['segments'],'paired segments')
  need(sum(max(0,n) for n in edge['segments'])<=edge['onlyChild'] and sum(max(0,-n) for n in edge['segments'])<=edge['onlyParent'],'paired segment bounds')
 def audited_pair(c,p,edge):
  paired(c,p,edge)
  same(edge['net'],c['hits']-p['hits'],'net')
  same(edge['descriptiveSignTail'],tail(edge['onlyChild'],edge['onlyParent']),'tail')
 for name in ('original','later'):
  audited=vm[name];rows=audited['scorecards']
  freq=collections.Counter(x['trace']for x in rows)
  need(len(freq)==audited['uniqueTraces'] and len(rows)==audited['population'],'distinct')
  same([audited[k] for k in ('largestGroup','minimum','maximum')],[max(freq.values()),min(x['hits'] for x in rows),max(x['hits'] for x in rows)],'reference range')
  for i,q in enumerate(rows,1):
   score(q);need(q['row']==i and freq[q['trace']]==q['cluster'],'key')
  children=set();directions=collections.Counter()
  for edge in audited['edges']:
   need(all(number(edge[k],1,len(rows)) for k in ('child','parent')) and edge['child'] not in children,'edge identity')
   children.add(edge['child'])
   x,y=rows[edge['child']-1],rows[edge['parent']-1]
   need(x['generation']-y['generation']==edge['depthGap']>0,'lineage')
   audited_pair(x,y,edge)
   directions['same' if edge['changed']==0 else 'ahead' if x['hits']>y['hits'] else 'behind' if x['hits']<y['hits'] else 'tied']+=1
  same(audited['pairedSummary'],dict(directions),'pair histogram')
  same(audited['passesSignScreen'],sum(e['descriptiveSignTail']<=.05/len(children) for e in audited['edges']),'sign screen')
  same(audited['directConsecutive'],sum(e['depthGap']==1 for e in audited['edges']),'consecutive edges')
  need(len(audited['edges'])==audited['retainedParentEdges']==sum(audited['pairedSummary'].values()),'edge count')
  need(sum(min(x['segments'])>0 for x in audited['edges'])==audited['winsEverySegment'],'consistency')
  need(sum(100*q['hits']>=34*count for q in rows)==audited['atLeast34'],'historical mark')
 original,later=[vm[n]['scorecards'] for n in ('original','later')]
 selected=sorted((x for x in original if x['archived'][1]>=120 and 5*x['archived'][0]>=2*x['archived'][1]),key=lambda x:-x['archived'][0]/x['archived'][1])
 same([x['row'] for x in vm['elite']],[x['row'] for x in selected],'elite identity')
 need(len({u['newerRow'] for u in vm['elite']})==len(vm['elite']),'newer identity')
 for u in vm['elite']:
  need(number(u['row'],1,len(original)) and number(u['newerRow'],1,len(later)),'row range')
  o,n=original[u['row']-1],later[u['newerRow']-1]
  same([u['original'],u['segments'],u['longestLoss'],u['generation'],u['newerStateHits'],u['generation']],
       [o['archived'],o['segments'],o['maxLoss'],o['generation'],n['hits'],n['generation']],'reference identity')
  audited_pair(n,o,u['newerStateDiff'])
  for mode in ('fromCold','withoutUpdate'):audited_pair(o,o,u[mode])
  need(u['trace']==vm['original']['scorecards'][u['row']-1]['trace'] and u['hits']==vm['original']['scorecards'][u['row']-1]['hits'],'old reference')
  need(u['flatScans']==count and u['withoutUpdate']['changed']==u['fromCold']['changed']==0,'learning')
 need(len(vm['elite'])==5 and len({u['trace'] for u in vm['elite']})==1,'dedup')
 mutations='CALIBRATION_SHAPE LONG_MISS_MEMORY REGIME_ROUTER BLOCK_STABILITY MAINLINE_COMPLEMENT RESOURCE_SIMPLIFY OPEN_EXPLORATION'.split()
 layout=[('OLD',i,-1) for i in range(5)]
 for i in range(5):
  layout.extend((k,i,-1) for k in mutations)
  layout.extend(('CROSS',i,j) for j in range(i+1,5))
  layout.append(('SEED',-1,-1))
 same([(x['kind'],x['left'],x['right']) for x in lab['arms']],layout,'arm design')
 for i,row in enumerate(lab['arms']):
  score(row)
  need(type(row['grade']) is bool and number(row['flat'],0,count),'grade and flat')
  expected=[] if i<5 else [v for v in (row['left'],row['right']) if v>=0]
  same([z['parent'] for z in row['parents']],expected,'parent identity')
  need(len(row['parents'])==({'OLD':0,'CROSS':2,'SEED':0}.get(row['kind'],1)),'arms')
  if i<5:need(row['trace']==vm['elite'][i]['trace'],'identical comparison')
  for edge in row['parents']:paired(row,lab['arms'][edge['parent']],edge)
 a=lab['arms'][5:];b=lab['readoutExperiment']['rows']
 base={q['trace'] for q in vm['elite']}
 same(lab['groups'],{k:summary([q for q in lab['arms'] if q['kind']==k],base,count) for k in {x[0] for x in layout}},'group totals')
 same(lab['proposed'],summary(a,base,count),'proposal totals')
 same(lab['mutants'],summary([q for q in a if q['kind'] in mutations],base,count),'mutation totals')
 need(len(a)==lab['proposed']['n'] and len(set(x['trace'] for x in a))==lab['proposed']['behaviours'],'operators')
 need(sum(x['flat']==count for x in a)==lab['proposed']['flatAll'],'flat')
 for x in b:
  score(x)
  need(all(number(x[k],0,count) for k in ('onlyUpdated','onlyFixed','changed','flat','fixedFlat','fixedHits')) and
       all(number(q,0,count//5) for q in x['fixedSegments']),'fixed bounds')
  need(x['hits']>=x['onlyUpdated'] and x['fixedHits']+x['onlyUpdated']<=count and
       sum(max(0,h-j) for h,j in zip(x['segments'],x['fixedSegments']))<=x['onlyUpdated'],'learning support')
  need(x['hits']-x['fixedHits']==x['onlyUpdated']-x['onlyFixed'] and x['onlyUpdated']+x['onlyFixed']<=x['changed']<=count,'learning cells')
  need(len(x['fixedSegments'])==5 and sum(x['fixedSegments'])==x['fixedHits'],'locked')
 need(sum(x['hits']>x['fixedHits'] for x in b)==lab['readoutExperiment']['ahead'],'learning results')
 same([(x['kind'],x['axes']) for x in b],[(k,list(t)) for t in itertools.combinations(range(6),2) for k in ('CONTRAST','INTERACTION')],'readout design')
 same({k:v for k,v in lab['readoutExperiment'].items() if k!='rows'},dict(candidates=len(b),operators=len({x['kind'] for x in b}),
      signatures=len({x['trace'] for x in b}),flatAll=sum(x['flat']==count for x in b),flatScans=sum(x['flat'] for x in b),
      updateChanges=sum(x['changed']>0 for x in b),ahead=sum(x['hits']>x['fixedHits'] for x in b),behind=sum(x['hits']<x['fixedHits'] for x in b),
      aheadAllFive=sum(all(i>j for i,j in zip(x['segments'],x['fixedSegments'])) for x in b),bestHits=max(x['hits'] for x in b),
      atLeast34=sum(100*x['hits']>=34*count for x in b)),'readout totals')
 need(archive['r908']['fieldReconciled']==vm['original']['population'] and archive['r908']['laterSnapshot']['total']==vm['later']['population'],'identity coverage')
 need(len(archive['r908']['laterSnapshot']['conflicts'])==12,'retirement')
def main():
 data={k:json.loads((D/'audit'/(k+'.json')).read_bytes())for k in ('compare','replay','lab','legacy')}
 check(data);accepted=[]
 for key,bad in [('compare.reports.7.R82freshRows',59),('compare.reports.7.left.n',0),('compare.shadow.rawSettledRows',4295),
    ('replay.authorizations',1),('replay.calendar.actions',13085),('replay.later.uniqueTraces',153),
    ('replay.original.edges.0.onlyChild',9999),('replay.later.edges.0.depthGap',0),('replay.elite.0.flatScans',0),
    ('lab.arms.5.parents',[]),('lab.proposed.behaviours',50),('lab.readoutExperiment.rows.0.changed',9999),('legacy.r908.laterSnapshot.conflicts',[]),
    ('compare.reports.1.shadow.rate',1.0),('compare.shadow.uniqueSettled.hits',2000),
    ('replay.original.pairedSummary',{'ahead':52,'behind':0,'same':29,'tied':5}),
    ('replay.original.edges.0.net',9999),('replay.original.edges.1',data['replay']['original']['edges'][0]),
    ('replay.original.edges.0.child',0),('replay.later.edges.0.parent',-1),
    ('replay.original.edges.0.descriptiveSignTail',0.0),('replay.original.passesSignScreen',9999),
    ('replay.original.maximum',4200),('replay.later.largestGroup',1),('replay.later.directConsecutive',0),
    ('replay.elite.0.newerRow',0),('replay.elite.0.original',[150,152]),('replay.elite.0.newerStateDiff.net',10),
    ('lab.arms.5.parents.0.parent',-len(data['lab']['arms'])),('lab.arms.5.grade',False),
    ('lab.arms.12.right',0),('lab.groups.CROSS.gainEachParent',999),('lab.mutants.atLeast34',1),
    ('lab.proposed.maxHits',3000),('lab.readoutExperiment.rows.0.axes',[0,0]),
    ('lab.readoutExperiment.rows.0.onlyUpdated',-1),('lab.readoutExperiment.aheadAllFive',30),
    ('lab.readoutExperiment.bestHits',4200)]:
  d=copy.deepcopy(data);obj=d;parts=key.split('.')
  for part in parts[:-1]:obj=obj[int(part) if part.isdigit() else part]
  slot=int(parts[-1]) if parts[-1].isdigit() else parts[-1]
  need(obj[slot]!=bad,'unchanged negative '+key)
  obj[slot]=bad
  try:check(d)
  except ValueError:accepted.append(key)
  else:raise ValueError('not rejected '+key)
 return dict(scope='AGGREGATE_INVARIANTS_ONLY',negativesRejected=accepted,count=len(accepted))
if __name__=='__main__':print(json.dumps(main(),sort_keys=True,indent=2))
