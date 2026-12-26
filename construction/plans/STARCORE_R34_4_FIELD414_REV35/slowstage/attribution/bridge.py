"""Retrospective accounting only. No raw identifiers or tickets in derived tables."""
import csv,datetime as dt,gzip,math
from pathlib import Path
from collections import deque,Counter
from scipy.stats import binomtest
D=Path(__file__).resolve().parent
R=D.parents[1]
NAMES={'ref':'stream_reference','due':'stream_due_1000','due_bg':'background_due_1000','seen':'stream_seen_1000','seen_bg':'background_seen_1000'}
def save(name,rows):
 with (D/(name+'.csv')).open('w',newline='')as f:
  c=csv.DictWriter(f,list(rows[0]));c.writeheader();c.writerows(rows)
def scheduled(k):
 d=dt.date(int(k[:4]),int(k[4:6]),int(k[6:8]))
 return ((d-dt.date(1970,1,1)).days*1440+int(k[8:]))*60000+3000
def history():
 # The earliest available 12-long suffix must belong to a single continuous source.
 q=deque(maxlen=12);prev=None;source=None;release={};first={};truth={}
 with gzip.open(R/'structure/history.csv.gz','rt')as f:
  for r in csv.DictReader(f):
   a=scheduled(r['issue']);s=int(r['seen']);y='-'.join(r['n'+str(i)]for i in range(10))
   assert s>=a and truth.setdefault(a,y)==y
   if source!=r['source']or a!=prev+60000:q.clear()
   source=r['source'];prev=a;q.append(s);first[a]=min(s,first.get(a,s))
   if len(q)==12:release[a+60000]=min(max(q),release.get(a+60000,2**62))
 return release,first,truth
def cutoff(name,d,first):
 return d-5000 if name=='ref'else min(d-5000,(d-60000 if name.startswith('due')else first)+5000)-1000
def load(name,raw):
 release,first,truth=raw
 with (R/'selection'/(NAMES[name]+'.csv')).open()as f:rows=list(csv.DictReader(f))
 prev=-1;last={k:-10**18 for k in ['pair','native','safe']};db={}
 for row in rows:
  due=scheduled(row['issue']);cut=int(row['cut']);f=first[due-60000]
  assert int(row['due'])==due and due>prev and int(row['first'])==f
  assert cut==cutoff(name,due,f) and max(int(row[k])for k in ('last','latest','slow_last'))<cut
  assert release[due]<cut and int(row['history'])>=12
  prev=due
  for k in last:
   alert=row['alarm']=='1'
   at=row['on'if k!='safe' else 'natural']!=row['off'] and alert
   if at:last[k]=due
   ok=float(row[k+'_margin'])>1e-10 and float(row[k+'_lift'])>1e-10
   reason='pulse'if at else 'follow'if due-last[k]<=600000 else 'slow'if ok else 'skip'
   base=row['on']if k=='pair'and alert else row['natural']
   assert row[k+'_base']==base and row[k+'_reason']==reason
   assert row[k]==(''if reason=='skip'else row['slow']if reason=='slow'else base)
  # Join truth only after archived gate, interval and decision checks.
  assert row['truth']==truth.get(due,'') and row['seen']==str(first.get(due,''))
  db[due]=row
 return db
def hit(row,code='slow'):
 p,*v=map(int,row[code].split('-'));y=list(map(int,row['truth'].split('-')))
 assert len(v)==len(set(v))==3 and 1<=p<=10 and min(v)>=1 and max(v)<=10 and sorted(y)==list(range(1,11))
 return int(y[p-1]in v)
def counts(x,k='slow'):
 return sum(hit(v,k)for v in x)
def ci(h,n):
 if not n:return '',''
 z=1.95996398454;t=h/n;a=1+z*z/n
 b=(t+.5*z*z/n)/a;c=z*math.sqrt(t*(1-t)/n+.25*z*z/n**2)/a
 return b-c,b+c
def score(rows,field):
 n=len(rows);h=counts(rows,field);low,high=ci(h,n);delta=[hit(r,field)-hit(r,'natural')for r in rows]
 a,b=delta.count(1),delta.count(-1)
 prob=binomtest(a,a+b).pvalue if a+b else 1.
 return dict(n=n,hits=h,rate=h/n if n else '',low=low,high=high,natural=h-a+b,rescue=a,lost=b,net=a-b,paired_p=prob)
def trend(bins):
 # Conditional exchangeability within a fixed stream: hypergeometric permutations.
 counts=[len(a)for a in bins];h=[sum(hit(v)for v in a)for a in bins]
 t=sum(h);n=sum(counts);target=sum(i*k for i,k in enumerate(h))
 coefficients=[[math.comb(m,j)for j in range(m+1)]for m in counts]
 mass=tail=0
 for a,v in enumerate(coefficients[0]):
  for b,w in enumerate(coefficients[1]):
   for c,q in enumerate(coefficients[2]):
    d=t-a-b-c
    if not 0<=d<=counts[3]:continue
    amount=v*w*q*coefficients[3][d]
    mass+=amount
    if b+2*c+3*d>=target:tail+=amount
 assert mass==math.comb(n,t)
 return tail/mass
def slowset(t,code='pair'):
 return {k for k,r in t.items()if r['truth']and r[code+'_reason']=='slow'}
def split(t,i):
 return {k:r for k,r in t.items()if not i or int(r['part'])==i}
def sensitive(streams):
 import itertools
 z=[]
 for name,stream in streams.items():
  a=[v for v in stream.values() if v['truth'] and v['pair_reason']=='slow']
  days=sorted({r['issue'][:8]for r in a})
  b=[[r for r in a if r['issue'][:8]==d]for d in days]
  net=[counts(block)-counts(block,'natural')for block in b]
  # Joint sign swap for all paired comparisons in a day. Descriptive symmetry diagnostic.
  assert len(days)<=16
  observed=abs(sum(net))
  p=sum(abs(sum(u*v for u,v in zip(sig,net)))>=observed for sig in itertools.product([-1,1],repeat=len(days)))/2**len(days)
  def margins(g):
   return sum(counts(h)/len(h)for h in g)/len(g),sum((counts(h)-counts(h,'natural'))/len(h)for h in g)/len(g)
  daily=margins(b)
  parts=[[r for r in a if int(r['part'])==i]for i in range(1,5)]
  part=margins(parts)
  ref=[r for r in streams['ref'].values()if r['truth']and r['pair_reason']=='slow']
  shares=[sum(int(r['part'])==i for r in ref)/len(ref)for i in range(1,5)]
  standardized=sum(w*counts(v)/len(v)for w,v in zip(shares,parts))
  z.append(dict(clock=name,days=len(days),positive_days=sum(v>0 for v in net),negative_days=sum(v<0 for v in net),day_sign_two_tail=p,day_equal_rate=daily[0],day_equal_gain=daily[1],part_equal_rate=part[0],part_equal_gain=part[1],ref_mix_rate=standardized))
 save('sensitivity',z)
def summarize(streams):
 totals=[];trends=[]
 for name,stream in streams.items():
  assert slowset(stream,'pair')==slowset(stream,'native')
  for code in ['pair','native','safe']:
   bins=[]
   for i in range(5):
    z=split(stream,i);available=sum(bool(r['truth']) for r in z.values())
    for region in ['all','only_slow']:
     selected=[r for r in z.values() if r[code] and (region=='all'or r[code+'_reason']=='slow')]
     known=[r for r in selected if r['truth']]
     totals.append(dict(clock=name,route=code,region=region,part=i,known_inputs=available,issued=len(selected),**score(known,code)))
     if region=='only_slow'and i:bins.append(known)
   allz=sum(bins,[]);days=Counter(v['issue'][:8]for v in allz)
   omission=[ [v for v in allz if v['issue'][:8]!=d]for d in days]
   rates=[counts(v)/len(v)for v in omission];adjusted=[counts(v)-counts(v,'natural')for v in omission]
   trends.append(dict(clock=name,route=code,trend_upper=trend(bins),days=len(days),peak_day=max(days.values()),remove_one_day_min=min(rates),remove_one_day_max=max(rates),remove_one_min_net=min(adjusted),remove_one_max_net=max(adjusted)))
 save('profiles',totals);save('trend',trends)
def reconcile(streams):
 tab=[];step=[];support=[]
 for old,new in [('ref','due'),('ref','due_bg'),('ref','seen'),('ref','seen_bg'),('due','due_bg'),('seen','seen_bg')]:
  for i in range(5):
   a=split(streams[old],i);b=split(streams[new],i)
   A=slowset(a);B=slowset(b);common=A&B
   hidden=A-b.keys();late={k for k in hidden if int(a[k]['first'])>=cutoff(new,k,int(a[k]['first']))}
   visible_off=(A-B)-hidden
   change={k for k in common if a[k]['slow']!=b[k]['slow']}
   groups=dict(late=late,incomplete=hidden-late,lost_skip={k for k in visible_off if not b[k]['pair']},lost_other={k for k in visible_off if b[k]['pair']},same=common-change,change=change,added=B-A)
   assert set().union(*groups.values())==A|B and sum(map(len,groups.values()))==len(A|B)
   h0=counts(a[k]for k in A);h1=counts(b[k]for k in B)
   n0=len(A);n1=len(B);dn=dh=0;pp=0
   for reason,keys in groups.items():
    m0=len(keys&A);m1=len(keys&B)
    x=counts(a[k]for k in keys&A);y=counts(b[k]for k in keys&B)
    d=[hit(b[k])-hit(a[k])for k in keys&common]
    contribution=((y-x)-(m1-m0)*h0/n0)/n1
    dn+=m1-m0;dh+=y-x;pp+=contribution
    tab.append(dict(old=old,new=new,part=i,reason=reason,n_old=m0,h_old=x,n_new=m1,h_new=y,diff_n=m1-m0,diff_hit=y-x,contribution_pp=100*contribution,rescue=d.count(1),loss=d.count(-1)))
   assert n0+dn==n1 and h0+dh==h1 and abs(pp-h1/n1+h0/n0)<1.e-10
   step.append(dict(old=old,new=new,part=i,n0=n0,h0=h0,n1=n1,h1=h1,visible=len(A-hidden),h_visible=counts(a[k]for k in A-hidden),both=len(common),both_old=counts(a[k]for k in common),both_new=counts(b[k]for k in common),changed=len(change),new_only=len(B-A),new_extra=counts(b[k]for k in B-A)))
   q=[b[k]for k in sorted(A-hidden)]
   # Retrospective diagnostic. Never a trading rule: A is defined at the later deadline.
   support.append(dict(old=old,new=new,part=i,later_side_selected_visible=len(q),**score(q,'slow')))
 assert [(r['n0'],r['h0'],r['n1'],r['h1']) for r in step[:1]]==[(219,95,74,19)]
 save('changes',tab);save('summary',step);save('visibility',support)
def main():
 raw=history();streams={n:load(n,raw)for n in NAMES};ref=streams['ref'];releases,first,_=raw
 for name,z in streams.items():
  assert set(z)=={d for d in range(min(ref),max(ref)+1,60000)if d in releases and releases[d]<cutoff(name,d,first[d-60000])}
  assert all(r['part']==ref[d]['part']for d,r in z.items())
  print(name,len(z),len(slowset(z)),counts(z[k]for k in slowset(z)))
 assert Counter(r['part'] for r in ref.values()if r['truth'])==Counter({str(j):954 for j in range(1,5)})
 summarize(streams);reconcile(streams);sensitive(streams)
if __name__=='__main__':main()
