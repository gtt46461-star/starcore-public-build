"""Time-causal window selection. Tests on the same eligible calendars as windows34."""
import windows34 as w
from windows34 import np,need
import json,sys

NAMES=('count24','cum','clock64','fallback','vote')
def menu(y,ii,limit):
    rev=y.argsort(1)
    columns=[];tickets=[]
    for lag in w.W:
        if lag>limit:break
        chunks=[]
        for start in range(0,len(ii),64):
            m,d,_,_=w.predict(y,rev,ii[start:start+64],lag)
            chunks.append((d<<10)|np.take_along_axis(m,d[:,:,None],2)[:,:,0])
        v=np.concatenate(chunks)
        tickets.append(v)
        columns.extend((lag,k) for k in w.ARMS[:v.shape[1]])
    return np.hstack(tickets),columns
def marks(v,y):
    return ((v>>np.take_along_axis(y,v>>10,axis=1))&1)
def learn(x,h,keys,t,c,s,mask=None):
    n=len(x);m=len(keys);first=keys.index((24,'count'))
    use=np.array([a!=mask for a,b in keys])
    cumulative=np.zeros(m);local=np.zeros(m)
    seq=np.argsort(s,kind='stable')
    q=0;mass=0.;pending=0;chosen=[];gates=[]
    def arg(v):
        best=v[use].max()
        return first if use[first] and v[first]==best else int(np.flatnonzero((v==best)&use)[0])
    for i in range(n):
        if i:
            rate=np.exp2(-(t[i]-t[i-1])/64.)
            local*=rate;mass*=rate
        while q<n and s[seq[q]]<c[i]:
            row=seq[q];need(row<i,'timing')
            rate=np.exp2(-(t[i]-t[row])/64.)
            local+=rate*h[row];mass+=rate
            cumulative+=h[row];q+=1
        pending+=i-q
        best=arg(local)
        passed=mass>=16 and (local[best]-local[first])>.02*(mass+32)
        # Modal proposal, not an independent statistical vote. Duplicated proposals affect plurality.
        codes,counts=np.unique(x[i,use],return_counts=True)
        modal=np.isin(x[i],codes[counts==counts.max()])
        chosen.append([first,arg(cumulative),best,best if passed else first,arg(modal.astype(int))])
        gates.append([int(mass<16),int(passed)])
    k=np.asarray(chosen)
    return np.take_along_axis(x,k,axis=1),k,np.array(gates),pending
def pair(a,b,u,v):
    need(not np.any((a==b)&(u!=v)),'same ticket')
    return dict(changed=int((a!=b).sum()),saved=int((v>u).sum()),lost=int((v<u).sum()),net=int(v.sum()-u.sum()))
def check(lim,t,c,s,y):
    ii=w.index(t,c,s,lim)[0]
    x,key=menu(y,ii,lim);timing=(t[ii],c[ii],s[ii])
    truth=y[ii];h=marks(x,truth)
    a,k,g,p=learn(x,h,key,*timing);hit=marks(a,truth)
    need(len(ii)==(1032 if lim==300 else 190) and np.array_equal(k[0,:4],np.full(4,key.index((24,'count')))),'initial')
    # With proposals fixed, changing labels at and after the boundary cannot change its choice.
    j=len(ii)//2
    z=truth.copy();z[j:]=(z[j:]+1)%10
    alt=learn(x,marks(x,z),key,*timing)[0]
    need(np.array_equal(a[:j+1],alt[:j+1]) and not np.array_equal(a[j+1:],alt[j+1:]),'suffix')
    delay=timing[2].copy();delay[0]=timing[1][5]
    target=h.copy();target[0]=0
    a0=learn(x,target,key,*timing[:2],delay)
    target[0]=1;target[0,0]=0
    a1=learn(x,target,key,*timing[:2],delay)
    need(np.array_equal(a0[1][:6],a1[1][:6]) and a0[-1]>=5,'delayed')
    lag=np.array([v for v,f in key])
    scores={}
    for b,name in enumerate(NAMES):
        v=hit[:,b];ids=k[:,b]
        scores[name]=dict(hits=int(v.sum()),four=[int(r.sum()) for r in np.array_split(v,4)],
            paired=pair(a[:,0],a[:,b],hit[:,0],v),rule_switches=int((np.diff(ids)!=0).sum()),
            chosen={str(l):int((lag[ids]==l).sum()) for l in sorted(set(lag))})
    removed={}
    for m in sorted(set(lag)):
        if m==24:continue
        z,_,_,_=learn(x,h,key,*timing,m)
        u=marks(z,truth)
        removed[str(m)]={name:pair(a[:,j],z[:,j],hit[:,j],u[:,j]) for j,name in enumerate(NAMES) if name!='count24'}
    return dict(n=len(ii),rules=len(key),scores=scores,removed=removed,low_mass=int(g[:,0].sum()),above_guard=int(g[:,1].sum()),
        unavailable_prior_pairs=p,four_n=[len(q) for q in np.array_split(ii,4)])
def main(path):
    t,c,s,y=w.load(path)
    results={str(lim):check(lim,t,c,s,y) for lim in (300,1000)}
    print(json.dumps(dict(scope='DEV_ONLY',promotions=0,delayed=True,prefix=True,panels=results),sort_keys=True,indent=2))
if __name__=='__main__':main(sys.argv[1])
