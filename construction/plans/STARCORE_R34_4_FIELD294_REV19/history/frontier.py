"""Develop-only queue prototype. No use of held test results, Android tables or decision authority."""
from pathlib import Path
import hashlib,json,itertools,tempfile,sqlite3,sys
from importlib.util import module_from_spec,spec_from_file_location
s=spec_from_file_location('history19',Path(__file__).with_name('test.py'))
h=module_from_spec(s);s.loader.exec_module(h)
def stable(x):return json.dumps(x,separators=(',',':'),sort_keys=True)
def digest(x):return hashlib.sha256(stable(x).encode()).hexdigest()
def canon(op,l,r):
 # Max/min are idempotent and associative. AVG2 is commutative but not associative.
 if op not in ['MIN','MAX','AVG2']:raise ValueError('unsupported')
 if l==r:return l
 parts=[]
 for x in (l,r):parts.extend(x[1:] if isinstance(x,list) and x[0]==op and op!='AVG2' else [x])
 parts={stable(x):x for x in parts}
 return [op]+[parts[k] for k in sorted(parts)]
def score(ast,v):
 if type(ast)==int:return v[ast]
 rows=[score(x,v)for x in ast[1:]]
 if ast[0]=='AVG2':return [(x+y)//2 for x,y in zip(*rows)]
 f=min if ast[0]=='MIN' else max
 return [f(t)for t in zip(*rows)]
def sample(ast,mat):
 v,tie=mat;y=score(ast,v)
 return sorted(sorted(range(10),key=lambda z:(-y[z],tie[z]))[:3])
def demo(path):
 d=h.datasets(path/'DIAGNOSTIC_SCOPE.json')
 train=h.eligible(d,0,3000)[0];dev=h.eligible(d,3000,4000)[0]
 m=h.train(d,train);bank=[h.ranks(m,d,i) for i in dev]
 h.check(canon('MAX',1,canon('MAX',2,3))==canon('MAX',canon('MAX',3,1),2),'algebra')
 with tempfile.TemporaryDirectory() as work:
  p=Path(work)/'isolation.db'
  db=sqlite3.connect(p)
  db.executescript('''CREATE TABLE pool(k TEXT PRIMARY KEY,ast TEXT NOT NULL,gen INT NOT NULL,lease INT DEFAULT 0,behavior TEXT,hits INT);
  CREATE TABLE lineage(child TEXT,p1 TEXT,p2 TEXT,PRIMARY KEY(child,p1,p2));
  CREATE INDEX unfinished ON pool(behavior,gen,k);''')
  def add(ast,gen,parents=None):
   key=digest(ast)
   db.execute('INSERT OR IGNORE INTO pool(k,ast,gen) VALUES(?,?,?)',(key,stable(ast),gen))
   if parents is not None:
    ids=sorted(map(digest,parents))
    if key not in ids:db.execute('INSERT OR IGNORE INTO lineage VALUES(?,?,?)',(key,*ids))
  def count():return db.execute('SELECT count(*) FROM pool').fetchone()[0]
  def claim():
   with db:
    row=db.execute('SELECT k,ast,lease FROM pool WHERE behavior IS NULL ORDER BY gen,k LIMIT 1').fetchone()
    if not row:return
    k,txt,n=row
    h.check(db.execute('UPDATE pool SET lease=lease+1 WHERE k=? AND lease=? AND behavior IS NULL',(k,n)).rowcount==1,'claim')
   return k,json.loads(txt),n+1
  def commit(t):
   k,ast,n=t
   vec=[sample(ast,v)for v in bank]
   hits=sum(int(d[i][2][0] in x)for i,x in zip(dev,vec))
   with db:return db.execute('UPDATE pool SET behavior=?,hits=? WHERE k=? AND lease=? AND behavior IS NULL',(digest(vec),hits,k,n)).rowcount
  def drain():
   n=0
   while True:
    t=claim()
    if not t:return n
    h.check(commit(t)==1,'missing update');n+=1
  for i in range(10):add(i,0)
  for l,r in itertools.combinations(range(10),2):
   for op in ['MIN','MAX','AVG2']:
    add(canon(op,l,r),1,(l,r));add(canon(op,r,l),1,(r,l))
  for seed in range(50):add(canon('MIN',1,2),1,(1,2))
  db.commit()
  initial=count()
  for _ in range(40):h.check(commit(claim())==1,'initial budget')
  old=claim();db.close();db=sqlite3.connect(p)
  # The simulated prior lease has expired. A real implementation must check owner and expiry.
  new=claim();h.check(old[0]==new[0] and commit(old)==0 and commit(new)==1 and commit(new)==0,'lease')
  n=drain()
  # Two more bounded rounds using different development hypotheses ranked only on the development slice.
  growth=[]
  for gen in [2,3]:
   rows=db.execute('SELECT ast,behavior FROM pool WHERE gen=? ORDER BY hits DESC,k',(gen-1,)).fetchall()
   parents=[];seen=set()
   for ast,vec in rows:
    if vec not in seen:parents.append(json.loads(ast));seen.add(vec)
    if len(parents)==6:break
   for l,r in itertools.combinations(parents,2):
    for op in ['MIN','MAX','AVG2']:add(canon(op,l,r),gen,(l,r))
   db.commit();growth.append(drain())
  total,done,unique=db.execute('SELECT count(*),count(behavior),count(DISTINCT behavior) FROM pool').fetchone()
  edges=db.execute('SELECT count(*) FROM lineage').fetchone()[0]
  h.check(initial==145 and n==104 and total==done and min(growth)>0 and unique>40,'frontier')
  db.close()
 return dict(scope='OPEN_STRUCTURAL_PIPELINE_DEMO_ONLY_NOT_ANDROID_OR_NEW_FAMILIES',baseFeatures=10,initialStructures=initial,initialBudget=40,reclaimedAfterRestart=1,remainingFinished=n,newPerRound=growth,uniqueStructures=total,scored=done,distinctDevelopmentPredictions=unique,parentPairs=edges,developerRows=len(dev),testRowsUsedForSelection=0,staleRejected=True,duplicateRejected=True,formalDecisions=0)
if __name__=='__main__':print(json.dumps(demo(Path(sys.argv[1])),sort_keys=True,indent=2))
