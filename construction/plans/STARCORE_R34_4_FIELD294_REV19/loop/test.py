"""Replay the two production selectors, the repaired Java scanner, and lease/CAS boundaries."""
import argparse, json, hashlib, re, sqlite3, subprocess, tempfile, shutil
from pathlib import Path
from collections import Counter
D=Path(__file__).resolve().parent
J=Path('app/src/main/java/com/ethk3/novaonepro')
side='SettlementPostCommitSidecarR909'
scheduler='ResearchLearningContinuityR912'
def require(x,msg):
    if not x: raise ValueError(msg)
def src(d,n):return (d/J/(n+'.java')).read_text()
def block(s,a,b):return s[s.index(a):s.index(b,s.index(a))]
def field(d):
    p=d/'DIAGNOSTIC_SCOPE.json'
    require(hashlib.sha256(p.read_bytes()).hexdigest()=='250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa','field input drift')
    f=json.loads(p.read_bytes());meta={x['table']:x for x in f['tables']}
    items={x['table']:x for x in f['recentEvidence']}
    def rows(k,key):
        x=items[k]
        require(x['complete'] and len(x['rows'])==meta[k]['rows']==x['totalRows']==x['exportedRows'],k)
        rows=[v if isinstance(v,dict) else dict(zip(x['columns'],v)) for v in x['rows']]
        require(len({r[key] for r in rows})==len(rows),'duplicate '+k)
        return rows
    tasks=rows('v57_settlement_task_r36','target_issue')
    frozen=rows('v57_shadow_observation_r35','target_issue')
    lane=next(x for x in rows('v57_research_lane_cursor_r967','lane') if int(x['lane'])==2)
    require(lane['last_outcome']=='POSTCOMMIT_MIRRORED=0','outcome')
    settled={x['target_issue'] for x in frozen if str(x['settled'])=='1'}
    counts=Counter(x['status'] for x in tasks)
    completed=[x for x in tasks if x['status']=='COMPLETED']
    done=sum(counts[k] for k in ['NO_PREDRAW_CANONICAL_TERMINAL','COMPLETED','FAILED_TERMINAL','INVALID_DRAW_TERMINAL'])
    unavailable=sum(x['target_issue'] not in settled for x in completed)
    closure=meta['v57_issue_closure_r906']['rows']
    require((len(tasks),done,len(completed),unavailable,closure)==(13490,13305,4295,215,196),'denominators')
    require('v57_issue_closure_r906' not in items and 'v57_settlement_outbox_r906' not in items,'recompute with row evidence')
    return dict(tasks=len(tasks),byStatus=counts,terminal=done,currentClosureRows=closure,
                minUnmatchedTerminal=done-closure,completedWithoutSettledShadow=unavailable,
                minWithoutBoth=unavailable-closure,lastLane2RecordedZero=True,
                outboxByStatus={x['value']:x['rows'] for x in meta['v57_settlement_outbox_r906']['states']})
def probe(root,old,new,base,queue):
    helper=src(base,'DbHelper')
    closure='v57_issue_closure_r906';task='v57_settlement_task_r36';out='v57_settlement_outbox_r906'
    original=block(old,'    static String pendingIssuesSql','    private static CoreRow')
    oldMirror=block(old,'    private static final String MIRROR_ONLY','    static String mirrorOnly')
    post=src(base,'LegacyPredrawContextBridgeR915')
    heartbeat=src(base,'ResearchEvolutionHeartbeatR947')
    terminal=block(heartbeat,'    static boolean terminalReview(','    static boolean isCreated(')
    scanner=block(new,'    private static final String SCAN','    static String pendingIssuesSql')
    predicate=block(post,'    static String missingPostRowPredicate','    private static final String[] DDL').replace('requireReady(db);','')
    stub=r'''
import java.io.*;
class Probe {
    static BufferedReader in=new BufferedReader(new InputStreamReader(System.in));
    static String call(String s) {
        System.out.println(s);
        try { return in.readLine(); }catch(IOException x){throw new RuntimeException(x);}
    }
    static String safe(String s){return s==null?"":s.trim();}
    static class Cursor implements AutoCloseable {
        String[]rows;int at=-1;
        Cursor(String r){rows=r.isEmpty()?new String[0]:r.split(",");}
        public void close(){}
        boolean moveToFirst(){at=0;return rows.length>0;}
        boolean moveToNext(){return ++at<rows.length;}
        String getString(int i){return rows[at];}
    }
    static class SQLiteDatabase {
        Cursor rawQuery(String sql,String[] args){return new Cursor(call("Q\t"+sql+"\t"+(args==null?"":String.join(",",args))));}
    }
    static class DbStore { SQLiteDatabase readable(){return new SQLiteDatabase();} }
    static class TimeSourceR811 {static long monoNowMs(){return 0L;}}
    static class ResearchWorkBudgetR927 {static void checkpoint(){}}
    static String reconcileIssue(DbStore db,String target,boolean restricted){return call("R\t"+target);}
    static class DbHelper {
        static final String TABLE_R906_ISSUE_CLOSURE="v57_issue_closure_r906", TABLE_R36_SETTLEMENT_TASK="v57_settlement_task_r36";
    }
    static class LegacyPredrawContextBridgeR915 {
        static final String POST_TABLE="v57_legacy_postsettlement_context_r919";
''' + predicate+'\n}\n'+terminal+original+oldMirror+scanner+r'''
    public static void main(String[] args)throws Exception {
        System.out.println("SQL\t"+pendingIssuesSql(null)+"\t"+MIRROR_ONLY);
        if(!terminalReview("POSTCOMMIT_MIRRORED=0"))throw new AssertionError();
        String s;while((s=in.readLine())!=null){
            String[] parts=s.split(",",-1);
            Sweep p=new Sweep(parts[0],parts[1]);
            String result=reviewMirrors(new DbStore(),350,p,parts[2].equals("1"));
            System.out.println("Z\t"+p.cursor+"\t"+terminalReview(result)+"\t"+p.delay+"\t"+result);
        }
    }
}
'''
    p=root/'Probe.java';p.write_text(stub)
    process=subprocess.Popen(['java',str(p)],text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE)
    def answer(x):process.stdin.write(x+'\n');process.stdin.flush()
    def get():
        s=process.stdout.readline()
        require(s,'java execution');return s.rstrip('\n').split('\t')
    result={}
    try:
        _,full,closed=get()
        # Actual production table definitions. Only priority and a test work lease are added here.
        ddl=block(helper,'"CREATE TABLE IF NOT EXISTS "\n                        + TABLE_R36_SETTLEMENT_TASK',');')
        ddl=''.join(re.findall('"([^"]*)"',ddl.replace('TABLE_R36_SETTLEMENT_TASK','"'+task+'"')))
        ddls=[ddl]+[re.search(r'"(CREATE TABLE IF NOT EXISTS '+n+r' \([^"]+\))"',helper)[1] for n in [closure,out]]
        cas=re.search(r'db.execSQL\("(UPDATE )"\+TABLE\+"( SET status=\'YIELDED\',cursor=[^"]+)"',queue)
        require(cas,'lease CAS')
        for restricted in [False,True]:
            dbfile=root/('restricted.db' if restricted else 'legacy.db')
            conn=sqlite3.connect(dbfile)
            for statement in ddls:conn.execute(statement)
            conn.executescript('ALTER TABLE '+task+' ADD COLUMN priority INTEGER NOT NULL DEFAULT 0; CREATE TABLE v57_legacy_postsettlement_context_r919(target_issue TEXT PRIMARY KEY); CREATE TABLE lease(task_id TEXT PRIMARY KEY,status TEXT,cursor TEXT,lease_owner TEXT,lease_until INTEGER,available_at INTEGER,last_error TEXT,updated_at INTEGER,generation INTEGER); INSERT INTO lease VALUES("w","RUNNING","","owner",1,0,"",0,2);')
            def add(i):
                k='%012d'%i
                conn.execute('INSERT INTO '+task+'(target_issue,draw_issue,status,created_at,updated_at,completed_at,draw_hash,settlement_hash,priority) VALUES(?,?,?,?,?,?,?,?,?)',(k,k,'COMPLETED',i,i,i,'a'*64,'%064x'%i,100))
            for i in range(1,10):add(i)
            args=['COMPLETED','NO_PREDRAW_CANONICAL_TERMINAL','FAILED_TERMINAL','INVALID_DRAW_TERMINAL']
            def previous():
                rows=conn.execute(closed,args) if restricted else conn.execute(full,args+['COMPLETED','8'])
                return [r[0] for r in rows][:8]
            for _ in range(4):
                require([int(i) for i in previous()]==list(range(9,1,-1)),'unresolved head')
            def count(table):return conn.execute('SELECT COUNT(*) FROM '+table).fetchone()[0]
            def apply(k):
                i=int(k)
                if i in blocked:return 'CORE_COMPLETED_EVIDENCE_MISSING'
                with conn:
                    conn.execute('INSERT INTO '+closure+'(target_issue,draw_hash,eligibility,core_status,settlement_hash,previous_task_status,classified_at,record_hash) VALUES(?,?,?,?,?,?,?,?)',(k,'a'*64,'ELIGIBLE_PREDRAW','COMPLETED','%064x'%i,'COMPLETED',0,'%064x'%i))
                    for role in ['compact','deferred']:
                        conn.execute('INSERT INTO '+out+'(event_id,event_type,target_issue,payload_hash,status,priority,created_at,updated_at) VALUES(?,?,?,?,?,?,?,?)',(k+role,role,k,'a'*64,'PENDING',0,1,1))
                    if not restricted:conn.execute('INSERT INTO v57_legacy_postsettlement_context_r919 VALUES(?)',(k,))
                return 'OK:COMPLETED'
            blocked=set(range(2,10))
            def scan(cursor,latest=9):
                answer('%012d,%s,%d'%(latest,cursor,restricted))
                while True:
                    q=get()
                    if q[0]=='Q':answer(','.join(x[0] for x in conn.execute(q[1],q[2].split(',') if q[2] else ())))
                    elif q[0]=='R':answer(apply(q[1]))
                    else:
                        require(q[0]=='Z','probe');return q[1],q[2]=='true',int(q[3]),q[4]
            cursor,end,delay,_=scan('')
            require(int(cursor)==2 and not end and count(closure)==0,'first pass')
            sql=cas[1]+'lease'+cas[2]
            def advance(g):return conn.execute(sql,(cursor,0,'yield',0,'w',g,'owner','')).rowcount
            require(advance(1)==0 and advance(2)==1 and advance(2)==0,'stale lease')
            conn.commit();conn.close();conn=sqlite3.connect(dbfile)
            saved=conn.execute('SELECT cursor FROM lease').fetchone()[0]
            require(saved==cursor,'resume')
            after,end,delay,_=scan(saved)
            require(after=='' and not end and delay==5000 and count(closure)==1 and count(out)==2,'fairness')
            # Re-read the same cursor after a simulated commit-before-lease-loss.
            scan(saved);require(count(out)==2,'duplicate')
            blocked.clear()
            _,end,_,_=scan('')
            require(end and count(closure)==9 and count(out)==18,'unblock')
            add(10)
            _,end,_,_=scan('',10)
            require(end and count(closure)==10 and count(out)==20,'late work')
            conn.close()
            result['restricted' if restricted else 'legacy']=dict(oldTailVisitsInFourPasses=0,newTailPass=2,staleCASRejected=True,reopen=True,backoffMs=delay,afterResume=1,afterRepair=9,afterLate=10,simulatedOutbox=20)
    finally:
        process.stdin.close();require(process.wait()==0,'java exit')
    return result
def run(a):
    require(json.loads((a.plan/'audit/timeline.json').read_bytes())['coverage']['liveNoPredraw']==3,'timeline')
    result={'field':field(a.field)}
    with tempfile.TemporaryDirectory() as d:
        tmp=Path(d);(tmp/J).mkdir(parents=True)
        for name in (side,scheduler):shutil.copyfile(a.candidate/J/(name+'.java'),tmp/J/(name+'.java'))
        subprocess.run(['git','apply','--whitespace=nowarn',str(D/'loop.patch')],cwd=tmp,check=True)
        for b in [a.source,a.candidate]:
            require('return "POSTCOMMIT_MIRRORED="+SettlementPostCommitSidecarR909.drain(store,8,slice)' in src(b,scheduler),'legacy')
            require('lane==2&&mirrorDue' not in src(b,scheduler),'prior')
        require(block(src(a.source,side),'    static String pendingIssuesSql','    private static CoreRow')==block(src(a.candidate,side),'    static String pendingIssuesSql','    private static CoreRow'),'query drift')
        require(src(a.source,'ResearchEvolutionHeartbeatR947')==src(a.candidate,'ResearchEvolutionHeartbeatR947'),'predicate')
        fixed=src(tmp,scheduler)
        require('lane==2&&mirrorDue' in fixed and fixed.count('currentGap(db,issue)')==2 and 'pass==null?task.cursor:pass.cursor' in fixed,'hook')
        result['probe']=probe(tmp,src(a.candidate,side),src(tmp,side),a.candidate,src(a.candidate,'ResearchTaskQueueR967'))
    result['scope']='original report aggregates, original SQL and review predicate, patched Java scanner with SQLite bridge and simulated reconciliation; no device'
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('source','candidate','field','plan'):p.add_argument('--'+k,type=Path,required=True)
    print(json.dumps(run(p.parse_args()),indent=2,sort_keys=True))
