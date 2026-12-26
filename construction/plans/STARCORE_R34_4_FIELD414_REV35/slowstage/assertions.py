"""Independent validation of the detailed 24-row diagnostic selection trace."""
from pathlib import Path
import csv
D=Path(__file__).resolve().parent
def read(p):
 with p.open(encoding='utf-8-sig')as f:return list(csv.DictReader(f))
def win(x,y):
 p,*k=[int(i)for i in x.split('-')]
 assert len(k)==len(set(k))==3 and 1<=min(k)<=max(k)<=10 and 1<=p<=10
 return int(int(y.split('-')[p-1]) in k)
def check():
 rows=read(D/'stress_trace.csv');a=read(D/'stress.csv')
 by={}
 for r in rows:
  assert int(r['depth'])>=24 and int(r['last'])<int(r['cut'])
  if r['truth']:assert int(r['seen'])>int(r['cut']) and sorted(map(int,r['truth'].split('-')))==list(range(1,11))
  q=by.setdefault(r['mode'],{});assert r['issue']not in q;q[r['issue']]=r
  if r['issue']=='202611260001':v=''
  elif int(r['age'])>=0:v=r['natural']
  elif min(float(r['margin']),float(r['delta']))>1.e-10:v=r['slow']
  else:v=''
  assert v==r['selected']
 assert len(by)==5 and all(len(d)==1233 for d in by.values())
 for s in a:
  q=[r for r in by[s['mode']].values()if r['selected']and (s['part']=='0'or r['part']==s['part'])and(s['branch']=='all'or r['why']=='slow')]
  y=[win(r['selected'],r['truth']) for r in q if r['truth']]
  assert (len(q),len(y),sum(y),max(map(len,''.join(map(str,y)).split('1'))))==tuple(int(s[k])for k in ('issued','n','hits','longest'))
 for key,d in by.items():
  assert list(d)==list(by['strict0'])
  for f in ['selected','why','natural','slow']:
   print(key,f,sum(r[f]!=by['strict0'][k][f]for k,r in d.items()))
 assert all(v['selected']==by['strict_inline'][k]['selected']for k,v in by['strict0'].items())
 assert len(read(D.parent/'STARCORE_Rev35_Trace.csv'))==4914
 print('PASS 6165 rows / 50 groups / 4914 mixed-clock records')
if __name__=='__main__':check()
