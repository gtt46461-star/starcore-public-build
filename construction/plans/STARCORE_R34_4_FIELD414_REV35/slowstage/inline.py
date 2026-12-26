"""Can the frozen input itself supply the missing transition? Account for all near-cut labels."""
from slowstage.flow import *
import bisect
def check():
 u=list(stages('strict0'));late=sorted((r['seen'],r['issue'],r['truth']) for e,(r,*_)in u if r['seen'] and r['seen']>=T)
 times=[x[0]for x in late];a=[]
 for early in [True,False]:
  n=0;match=0;total=0;single=0
  for e,(r,p,part,left,b) in u:
   if e!=early or r['due']<T:continue
   total+=1;t=r['cut'];q=late[bisect.bisect_left(times,t-1000):bisect.bisect_left(times,t)]
   if not q:continue
   n+=len(q);single+=int(len(q)==1)
   if len(q)==1:
    s,k,y=q[0];prev,seen,row=part[b-1]
    if prev==k and seen<t and y=='-'.join(map(str,row)):match+=1
  a.append(dict(lane='early'if early else 'background',total=total,delayed_events=n,only_one=single,arrived_in_last_row=match,unresolved=n-match))
 save(D/'inline.csv',a);print(a)
if __name__=='__main__':check()
