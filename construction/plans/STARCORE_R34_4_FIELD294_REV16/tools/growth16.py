"""Offline counterexample for a development-only assembly loop. No Android, wallet, online API, gate or REAL access.
Train on prefix; rank in repeated development data; show all selected rounds on one later historical slice only after search.
"""
from pathlib import Path
from collections import Counter
import argparse,datetime,hashlib,json,math,sqlite3,tempfile
def canon(x):return json.dumps(x,sort_keys=True,separators=(',',':'),allow_nan=False)
def h(x):return hashlib.sha256(canon(x).encode()).hexdigest()
def require(x,m):
    if not x:raise ValueError(m)
def load(field):
    raw=next(x['rows'] for x in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence'] if x['table']=='draws')
    seg=[];last=None
    for r in sorted(raw,key=lambda x:x['issue']):
        issue=r['issue'];idx=datetime.date.fromisoformat(issue[:8]).toordinal()*1440+int(issue[8:])
        if last is None or idx!=last+1:seg.append([])
        a=[int(r['n'+str(i)])-1 for i in range(1,11)]
        require(sorted(a)==list(range(10)) and int(r['dirty'])==0,'draw')
        seg[-1].append(a);last=idx
    return max(seg,key=len)
def atoms(data):
    out={k:[] for k in ('short','long','gap','peerLag','peerLink','transition','shift')}
    for t in range(40,len(data)):
        prev=data[t-1];freq=Counter(a[0] for a in data[t-40:t]);short=Counter(a[0] for a in data[t-8:t])
        peer=Counter(data[s][0] for s in range(t-39,t) if data[s-1][1]==prev[1])
        transition=Counter(data[s][0] for s in range(t-39,t) if data[s-1][0]==prev[0])
        for name,fn in [
         ('short',lambda k:short[k]/8-.1),('long',lambda k:freq[k]/40-.1),
         ('gap',lambda k:next((j/40 for j in range(40) if data[t-1-j][0]==k),1)-.25),
         ('peerLag',lambda k:int(prev[1]==k)-.1),('peerLink',lambda k:(peer[k]+1)/(sum(peer.values())+10)-.1),
         ('transition',lambda k:(transition[k]+1)/(sum(transition.values())+10)-.1),
         ('shift',lambda k:short[k]/8-(freq[k]-short[k])/32)]:
            out[name].append(tuple(fn(k) for k in range(10)))
    return out
def combine(op,x,y):
    if op=='residual':return [tuple(a-b for a,b in zip(u,v))for u,v in zip(x,y)]
    if op=='interaction':return [tuple(a*b for a,b in zip(u,v)) for u,v in zip(x,y)]
    if op=='consensus':return [tuple(min(a,b) for a,b in zip(u,v))for u,v in zip(x,y)]
    if op=='switch':return [u if max(u)-min(u)>max(v)-min(v) else v for u,v in zip(x,y)]
    raise ValueError(op)
def fit(x,y):
    w=0.0
    for row,label in zip(x[:500],y[:500]):
        z=[math.exp(w*a) for a in row]
        dw=row[label]-sum(a*b for a,b in zip(row,z))/sum(z)
        w=max(-2,min(2,w+0.1*dw))
    return w
def score(x,y,w,start,end):
    hits=[];actions=[];loss=0
    for row,label in zip(x[start:end],y[start:end]):
        z=[math.exp(w*a) for a in row]
        loss+=math.log(sum(z)/z[label])
        picks=sorted(sorted(range(10),key=lambda k:(-z[k],k))[:3])
        hits.append(int(label in picks));actions.append(picks)
    return round(loss/len(hits),10),sum(hits),h(actions),hits
def run(data,slices,dbpath,interrupt):
    a=atoms(data);y=[d[0] for d in data[40:]]
    # Keep the development identity independent of the later comparison period.
    source=h(data[:840]);versions={};registry={};leaders=[];test=[]
    con=sqlite3.connect(dbpath)
    con.execute('create table plans(id text primary key,epoch integer, inputs text, evidence text)')
    con.execute('create table journal(epoch integer primary key, record text)')
    con.commit()
    def add(expr,x,epoch):
        key=h(expr)
        if key in registry:return
        w=fit(x,y);loss,hits,behavior,labels=score(x,y,w,500,800)
        registry[key]=(expr,x,w,loss,hits,behavior,labels)
        evidence=[source,w,loss,hits,behavior]
        con.execute('insert into plans values(?,?,?,?)',(key,epoch,canon(expr),canon(evidence)))
        versions[key]=epoch
    for epoch in range(slices):
        before=len(registry)
        if epoch==0:
            for k,v in a.items():add(['atom',k],v,0)
        else:
            # Rank on the development window, retain one best representative per exact K3 trace.
            ordered=sorted(registry,key=lambda k:(registry[k][3],k))
            reps={}
            for k in ordered:reps.setdefault(registry[k][5],k)
            first=ordered[0]
            # Retain a new lineage even when the incumbent does not change.
            recent=next((k for k in ordered if versions[k]==epoch-1 and k!=first),None)
            anchors=list(dict.fromkeys(x for x in [first,recent] if x is not None))
            for u in anchors:
                def missed(k):
                    return (sum(int(s==0 and b==0) for s,b in zip(registry[u][6],registry[k][6])),registry[k][3],k)
                partners=sorted((k for k in reps.values() if registry[k][5]!=registry[u][5]),key=missed)
                # Rotate the partner set while bounding per-slice CPU. No family ID comes from an epoch or index.
                if not partners:continue
                pos=(epoch-1)%len(partners)
                for v in list(dict.fromkeys([partners[0]]+(partners[pos:]+partners[:pos])[:4])):
                    for op in ['residual','interaction','consensus','switch']:
                        q,r=sorted([u,v]) if op in ('interaction','consensus') else (u,v)
                        if h([op,q,r]) not in registry:add([op,q,r],combine(op,registry[q][1],registry[r][1]),epoch)
        leader=min(registry,key=lambda k:(registry[k][3],k))
        leaders.append(leader)
        row=dict(epoch=epoch,new=len(registry)-before,uniqueExpressions=len(registry),
             distinctDevelopmentActions=len(set(r[5] for r in registry.values())),leader=leader,
             developmentHits=registry[leader][4],averageDevelopmentLoss=registry[leader][3])
        con.execute('insert into journal values(?,?)',(epoch,canon(row)));con.commit()
        if epoch==1 and interrupt:
            con.execute("insert into plans values('unfinished',100,'','')")
            con.close();con=sqlite3.connect(dbpath)
            registry.clear();versions.clear()
            leaders=[json.loads(x[0])['leader'] for x in con.execute('select record from journal order by epoch')]
            for key,ver,encoded,stored in con.execute('select id,epoch,inputs,evidence from plans order by epoch,id'):
                expr=json.loads(encoded);require(h(expr)==key,'identity')
                x=a[expr[1]] if expr[0]=='atom' else combine(expr[0],registry[expr[1]][1],registry[expr[2]][1])
                w=fit(x,y);loss,hits,behavior,labels=score(x,y,w,500,800)
                require(canon([source,w,loss,hits,behavior])==stored,'rebuild')
                registry[key]=(expr,x,w,loss,hits,behavior,labels);versions[key]=ver
    journal=[json.loads(o[0]) for o in con.execute('select record from journal order by epoch')]
    digest=h(list(con.execute('select * from plans order by id')))
    con.close()
    for k in leaders:
        expr,x,w,loss,n,behavior,labels=registry[k]
        later=score(x,y,w,800,None)
        test.append(dict(leader=k,rows=len(later[3]),hits=later[1],meanLoss=later[0]))
    return dict(journal=journal,recordsDigest=digest,laterHistorical=test,
                compactPrograms={k:r[0] for k,r in registry.items()})
def main(src,field):
    code=(src/'app/src/main/java/com/ethk3/novaonepro/FailureRepairLoopR930.java').read_text()
    require('minimalChild(' in code and 'Instruction.binary(Op.SUB,0,1)' in code and 'Instruction.unary(Op.TANH,2)' in code,'old template changed')
    data=load(field)
    with tempfile.TemporaryDirectory() as d:
        first=run(data,5,Path(d)/'first',False)
        again=run(data,5,Path(d)/'interrupted',True)
        require(first==again,'interrupted')
        # Every later target is deliberately altered. Earlier discovery must be invariant.
        last=run(data[:840]+[x[::-1] for x in data[840:]],5,Path(d)/'later',False)
        require(first['recordsDigest']==last['recordsDigest'] and first['journal']==last['journal'],'future changed training')
    return dict(scope='REFERENCE_ONLY_EXISTING_ORDER_NO_REAL_NO_INDEPENDENT_EVIDENCE',warm=40,fit=500,development=300,
                later=len(data)-840,restartFromCommittedBytes=True,changedLaterDrawsSameDiscovery=True,**first)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for n in ('source','field'):p.add_argument('--'+n,type=Path,required=True)
    a=p.parse_args();print(json.dumps(main(a.source,a.field),sort_keys=True,indent=2))
