"""Research planning and falsification only. Deliberately has no positive certification endpoint."""
import argparse,json,math
from pathlib import Path as P
def check(ok,m):
 if not ok:raise ValueError(m)
def tails(n,p):
 k=int((n+1)*p)
 v=[0.]*(n+2)
 v[k]=1.
 for i in range(k,n):v[i+1]=v[i]*(n-i)/(i+1)*p/(1-p)
 for i in range(k,0,-1):v[i-1]=v[i]*i/(n-i+1)*(1-p)/p
 total=math.fsum(v)
 for i in range(n,-1,-1):v[i]=v[i]/total+v[i+1]
 check(abs(1-v[0])<1e-10 and v[-1]==0,'mass')
 return v
def no_run(n,p):
 v=[1.]+[0.]*6
 for _ in range(n):v=[math.fsum(v)*p]+[(1-p)*x for x in v[:-1]]
 return sum(v)
def planning():
 for n in [1,7,13,32]:
  check(all(abs(u-sum(math.comb(n,i)*.3**i*.7**(n-i) for i in range(k,n+1)))<1e-12 for k,u in enumerate(tails(n,.30))),'exact tail')
 check(abs(no_run(7,.3)-(1-.7**7))<1e-12,'run')
 null=[]
 for n in [120,250,500,1000,2500,5000]:
  k=(34*n+99)//100;q=tails(n,.30)[k]
  null.append(dict(n=n,minHits=k,one=round(q,10),toyIndependentMax=[dict(M=m,expected=round(m*q,7),atLeastOne=round(-math.expm1(m*math.log1p(-q)),9)) for m in (10,100,1000)]))
 grid=[]
 for n in (120,250,500,750,1000,1250,1500,1750,2000,2500,3000,3500,4000,4500,5000,6000,7500,10000):
  base=tails(n,.30)
  for m in (1,100,1000):
   cut=next(j for j,q in enumerate(base) if q<=.05/m)
   grid.append(dict(n=n,trials=m,cut=cut,power=[round(tails(n,p)[cut],7) for p in (.34,.35,.4)]))
 minimum=[]
 for m in (1,100,1000):
  for j,p in enumerate((.34,.35,.40)):
   best=next(x for x in grid if x['trials']==m and x['power'][j]>=.80)
   n=best['n']
   minimum.append(dict(M=m,p=p,n=n,cut=best['cut'],power=best['power'][j],idealCalendar15=(n*100+14)//15,idealCalendar30=(n*100+29)//30))
 return dict(grid=grid,firstGrid80=minimum,nominalNull=null,run250=[dict(p=p,chanceOfNoSevenLosses=no_run(250,p)) for p in (.30,.34,.35,.4,.51,.60)])
def readout(d):
 check(d['scope']=='REUSED_HISTORY_DEVELOPMENT_ONLY' and d['certified']==d['generatedReal']==0,'mislabelled')
 groups=d['scorecards'];m=d['configurations'];n=d['eligible']
 check(len(groups)==m and 0<n<=d['calendar']==2500,'size')
 for name,a in groups.items():
  check(len(a['blocks'])==5 and all(a[k]==sum(x[k] for x in a['blocks']) for k in ('hits','control','n','onlyModel','onlyControl')),'aggregate')
  for x,w in zip(a['blocks'],d['folds']):
   check(all(type(x[k])==int and 0<=x[k]<=x['n']<=w['test']['used'] for k in ['hits','control','onlyModel','onlyControl']),'bounds')
   check(x['hits']-x['onlyModel']==x['control']-x['onlyControl']>=0 and x['control']+x['onlyModel']<=x['n'],'pair')
  check(a['rate']==round(a['hits']/a['n'],7) and a['hits']-a['control']==a['onlyModel']-a['onlyControl'],'rate')
  check(a['beatsControlBlocks']==sum(z['hits']>z['control'] for z in a['blocks']) and max(z['longestLoss'] for z in a['blocks'])<=a['longestLoss']<=a['n']-a['hits'],'risk')
  check(a['calendarFraction']==round(a['n']/d['calendar'],6) and a['eligibleFraction']==round(a['n']/n,6),'frequency')
 criteria=dict(count250=lambda x:x['n']>=250,rate34=lambda x:x['hits']*100>=34*x['n'],
               beatsSame=lambda x:x['hits']>x['control'],beatsAllFive=lambda x:x['beatsControlBlocks']==5,
               noRun7=lambda x:x['longestLoss']<=6,brierImproves=lambda x:x['vsConstantBrier']<0,
               calendar15=lambda x:100*x['n']>=15*d['calendar'],calendar30=lambda x:100*x['n']>=30*d['calendar'])
 counts={k:sum(f(r) for r in groups.values()) for k,f in criteria.items()}
 eligible=[k for k,x in groups.items() if all(criteria[z](x) for z in ('count250','rate34','beatsAllFive','noRun7'))]
 check(eligible==d['qualityProxy'],'cross-check')
 return dict(researchConfigurations=m,uniqueActionTraces=d['behaviours'],independentChecks=counts,intersection=eligible,
   currentProductionEvidence='UNAVAILABLE',newRegisteredFuture=0,newCertified=0)
def main():
 d=json.loads((P(__file__).resolve().parents[1]/'audit/experiments.json').read_bytes())
 c=readout(d);failed=0
 for field,v in [('certified',1),('scope','FUTURE'),('calendar',1294),('configurations',25),('rate',1),('control',-1),('onlyModel',50000),('beatsControlBlocks',8),('longestLoss',0),('eligibleFraction',0)]:
  altered=json.loads(json.dumps(d));r=altered if field in d else altered['scorecards']['product@100'];r[field]=v
  try:readout(altered)
  except ValueError:failed+=1
 check(failed==10,'negative control')
 return dict(scope='PLANNING_ONLY_FIXED_BINOMIAL_INDEPENDENCE_ASSUMPTION',rejected=failed,development=c,**planning())
if __name__=='__main__':
 p=argparse.ArgumentParser()
 for k in ('source','candidate','plan','field'):p.add_argument('--'+k,type=P)
 p.parse_args()
 print(json.dumps(main(),indent=2,sort_keys=True,allow_nan=False))
