"""Research-only host simulator. No production writes, training, credentials or real actions."""
import argparse, hashlib, json, math, multiprocessing, operator, os, sqlite3, tempfile
from pathlib import Path
def need(ok,why):
    if not ok: raise ValueError(why)
def canon(x): return json.dumps(x,sort_keys=True,separators=(',',':'),allow_nan=False)
def digest(x): return hashlib.sha256(canon(x).encode()).hexdigest()
OPS={'ADD':operator.add,'SUBTRACT':operator.sub,'MULTIPLY':operator.mul,'MINIMUM':min,'MAXIMUM':max,'ABS_DIFFERENCE':lambda x,y:abs(x-y),'SAFE_DIVIDE':lambda x,y:0. if abs(y)<1e-12 else x/y}
COMM=set(OPS)-{'SUBTRACT','SAFE_DIVIDE'}
def node(op,l,r):
    need(op in OPS,'unsupported operator')
    if op in COMM and canon(l)>canon(r):l,r=r,l
    if op in ('MAXIMUM','MINIMUM') and l==r:return l
    return [op,l,r]
def plug(t,a,b):
    if t=='L':return a
    if t=='R':return b
    need(type(t)==list and len(t)==3,'binary template')
    return node(t[0],plug(t[1],a,b),plug(t[2],a,b))
def leaf(row):
    s=row['spec']
    # Research shape strips tuning values and display labels. Keep semantic predicates.
    return digest([s['family'],s['context'],s['regime'],s['transform'],row['outputType'],row['missingPolicy'],sorted(s['params']),{k:v for k,v in s['params'].items() if k in ('condition','order')}])
def probes(tree):
    if isinstance(tree,str):
        v=hashlib.sha256(tree.encode()).digest()
        return [None if k==v[-1]%24 else v[k]/255. for k in range(24)]
    op,l,r=tree
    return [None if x is None or y is None else OPS[op](x,y) for x,y in zip(probes(l),probes(r))]
def behavior(t):
    vals=probes(t)
    if any(x is not None and not math.isfinite(x) for x in vals):return None
    rounded=[None if x is None else round(x,9)+0. for x in vals]
    return digest(rounded) if len(set(rounded)-{None})>=2 else None
def init(path,inputs):
    db=sqlite3.connect(path)
    db.executescript("""
    CREATE TABLE nodes(id INTEGER PRIMARY KEY,shape TEXT UNIQUE,expr TEXT,sig TEXT UNIQUE,depth INTEGER,state TEXT,until_tick INTEGER,attempt INTEGER);
    CREATE TABLE rules(id INTEGER PRIMARY KEY,identity TEXT UNIQUE,template TEXT,cursor INTEGER);
    CREATE TABLE events(rule_id INTEGER,seq INTEGER,l INTEGER,r INTEGER,outcome TEXT,shape TEXT,PRIMARY KEY(rule_id,seq));
    """)
    with db:
        for identity in sorted(inputs):
            db.execute("INSERT INTO nodes(shape,expr,sig,depth,state,attempt) VALUES(?,?,?,0,'INPUT',0)",(digest(identity),canon(identity),behavior(identity)))
    return db
def register(db,t):
    # Normalize commutative argument order but preserve directed orientation.
    shape=plug(t,'L','R')
    need('"L"' in canon(shape) and '"R"' in canon(shape),'degenerate template')
    with db:return db.execute('INSERT OR IGNORE INTO rules(identity,template,cursor) VALUES(?,?,0)',(digest(shape),canon(shape))).rowcount
def scalar(db,sql):return db.execute(sql).fetchone()[0]
def turn(db,rule,fail=False):
    with db:
        t,i=db.execute("SELECT template,cursor FROM rules WHERE id=?",(rule,)).fetchone()
        # Successive complete squares. Appending nodes never renumbers earlier pairs.
        k=math.isqrt(i);j=i-k*k
        l,r=(k+1,j+1) if j<=k else (j-k,k+1)
        if k+1>scalar(db,'SELECT max(id) FROM nodes'):return 'CAUGHT_UP'
        def get(n):return json.loads(db.execute('SELECT expr FROM nodes WHERE id=?',(n,)).fetchone()[0])
        tree=plug(json.loads(t),get(l),get(r))
        def depth(x):return 0 if isinstance(x,str) else 1+max(depth(x[1]),depth(x[2]))
        h=digest(tree);d=depth(tree)
        if d>10 or len(canon(tree))>8192:out='COST'
        elif db.execute('SELECT 1 FROM nodes WHERE shape=?',(h,)).fetchone():out='SAME_STRUCTURE'
        elif not (b:=behavior(tree)):out='FLAT_OR_INVALID'
        elif db.execute('SELECT 1 FROM nodes WHERE sig=?',(b,)).fetchone():out='SAME_PROBE'
        else:
            db.execute("INSERT INTO nodes(shape,expr,sig,depth,state,attempt) VALUES(?,?,?,?,'QUEUED',0)",(h,canon(tree),b,d))
            out='QUEUED'
        db.execute('INSERT INTO events VALUES(?,?,?,?,?,?)',(rule,i,l,r,out,h))
        if fail:os._exit(23)  # disposable child simulates death before cursor commit
        need(db.execute('UPDATE rules SET cursor=cursor+1 WHERE id=? AND cursor=?',(rule,i)).rowcount==1,'cursor race')
        return out
def trace(db):
    return digest([db.execute('SELECT * FROM '+table+' ORDER BY '+order).fetchall() for table,order in [('nodes','id'),('rules','id'),('events','rule_id,seq')]])
def claim(db,tick):
    with db:
        db.execute("UPDATE nodes SET state='QUEUED' WHERE state='RUNNING' AND until_tick<=?",(tick,))
        free=40-scalar(db,"SELECT count(*) FROM nodes WHERE state='RUNNING'")
        ids=db.execute("SELECT id FROM nodes WHERE state='QUEUED' ORDER BY id LIMIT ?",(free,)).fetchall()
        db.executemany("UPDATE nodes SET state='RUNNING',until_tick=?,attempt=attempt+1 WHERE id=?",[(tick+2,n)for n, in ids])
        return [n for n, in ids]
def finish(db,n,attempt,tick):
    with db:return db.execute("UPDATE nodes SET state='PROBED' WHERE state='RUNNING' AND id=? AND attempt=? AND until_tick>?",(n,attempt,tick)).rowcount
def crash_child(path):
    db=sqlite3.connect(path)
    turn(db,1,True)
def run(path,inputs,crash):
    db=init(path,inputs)
    for op in ('SUBTRACT','ADD','MULTIPLY'):need(register(db,[op,'L','R'])==1,'seed rule')
    need(register(db,['ADD','R','L'])==0,'renaming')
    def batch(n):
        for _ in range(n):
            for key, in db.execute('SELECT id FROM rules ORDER BY id').fetchall():turn(db,key)
    batch(100)
    held=claim(db,0);need(len(held)==40 and not claim(db,1),'slots')
    first=scalar(db,"SELECT count(*) FROM nodes WHERE state='QUEUED'")
    need(first>0,'missing backlog')
    if crash:
        before=trace(db)
        db.close()
        child=multiprocessing.get_context("spawn").Process(target=crash_child,args=(path,))
        child.start();child.join()
        need(child.exitcode==23,'injection did not fire')
        db=sqlite3.connect(path)
        need(trace(db)==before,'rollback')
    renewed=claim(db,2)
    need(renewed==held and not finish(db,held[0],1,2),'stale worker')
    for item in renewed:need(finish(db,item,2,2)==1,'finish')
    need(claim(db,3)[0]==held[-1]+1,'41st')
    # A new, nested rule enters only after old rules have durable cursors.
    need(register(db,['ABS_DIFFERENCE',['MAXIMUM','L','R'],'L'])==1,'late rule')
    need(scalar(db,'SELECT count(*) FROM rules WHERE cursor=100')==3,'cursor reset')
    batch(400)
    outcomes=dict(db.execute('SELECT outcome,count(*) FROM events GROUP BY outcome'))
    cursors=dict(db.execute('SELECT id,cursor FROM rules ORDER BY id'))
    late=scalar(db,"SELECT count(*) FROM events WHERE rule_id=4 AND outcome='QUEUED'")
    recursive=db.execute("SELECT count(*) FROM events WHERE outcome='QUEUED' AND (l>? OR r>?)",(len(inputs),len(inputs))).fetchone()[0]
    need(late>0 and recursive>0 and cursors=={1:500,2:500,3:500,4:400},'dynamic generation')
    need(sum(outcomes.values())==1900 and scalar(db,'SELECT count(*) FROM nodes')==len(inputs)+outcomes['QUEUED'],'accounting')
    need(scalar(db,'SELECT count(*) FROM (SELECT rule_id,l,r FROM events GROUP BY rule_id,l,r)')==1900,'duplicated pair')
    result=dict(attempts=1900,outcomes=outcomes,lateRuleNew=late,reusedDerivedInputs=recursive,backlogWith40Leases=first,cursors=cursors,traceSha256=trace(db),staleLeaseRejected=True,slot41Claimed=True)
    db.close()
    return result
def main():
    p=argparse.ArgumentParser()
    for name in ('candidate','source','plan','field'):p.add_argument('--'+name,type=Path,required=True)
    a=p.parse_args()
    base=Path('app/src/main')
    asset=base/'assets/cp4_atom_registry.jsonl'
    need((a.source/asset).read_bytes()==(a.candidate/asset).read_bytes(),'catalog drift')
    src=a.candidate/base/'java/com/ethk3/novaonepro'
    graph=(src/'TypedAtomMoleculeGraphR930.java').read_text()
    need(all('case '+op+':' in graph for op in OPS),'operator mismatch')
    need('LIMIT=40' in (src/'r952/ModernFamilyFactoryCP12.java').read_text() and 'ATOM_REGISTRY_CAPACITY' in (a.plan/'family/NOTES.md').read_text(),'baseline')
    act=next(x for x in json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']if x['table']=='research_action_v2')
    need(act['complete'] and len(act['rows'])==7 and all(r['operator']=='CREATE'for r in act['rows']),'field evidence')
    inputs=set();total=0;freq=[]
    with (a.source/asset).open() as f:
        for line in f:
            row=json.loads(line)
            if row['state']=='DISCOVERED' and row['outputType']=='SCALAR' and row['spec']['position']==1:
                need(digest(row['spec'])==row['specHash'] and row['atomId']=='ATOM2-'+row['specHash'][:24],'asset identity')
                inputs.add(leaf(row));total+=1
                if row['spec']['family']=='FREQUENCY' and row['spec']['params']['digit']==0:freq.append(row)
    need(total>len(inputs)>1,'inputs')
    need(len({x['spec']['params']['window'] for x in freq})>1,'window control')
    need(len({leaf(dict(x,alias='renamed-'+str(i))) for i,x in enumerate(freq)})==1,'parameter alias')
    need(node('SUBTRACT','L','R')!=node('SUBTRACT','R','L'),'directed order')
    need(node('MAXIMUM','L','L')=='L','idempotence')
    try:plug(['UNSUPPORTED','L','R'],'x','y')
    except ValueError:pass
    else:raise ValueError('unknown op admitted')
    with tempfile.TemporaryDirectory() as folder:
        result=run(Path(folder)/'crash.db',inputs,True)
        need(result==run(Path(folder)/'clean.db',inputs,False),'replay drift')
        print(json.dumps(dict(scope='HOST_SYNTHETIC_PROBES_NOT_FORECASTS',scalarRows=total,primitiveKeys=len(inputs),fieldCreate=7,replayIdentical=True,abruptProcessExit=True,frequencyWindowsCollapsed=len(freq),**result),indent=2,sort_keys=True))
if __name__=='__main__':main()
