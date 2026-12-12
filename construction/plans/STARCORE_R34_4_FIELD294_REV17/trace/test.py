"""Exercise the instrumentation's actual failure SQL against a controlled SQLite projection."""
import argparse,json,re,sqlite3,subprocess,tempfile
from pathlib import Path

def check(ok,msg):
    if not ok: raise ValueError(msg)

def sql(name,body):
    match=re.search(r'private static final String '+name+r'\s*=\s*(.*?);',body,re.S)
    check(match,'missing '+name)
    value=''.join(json.loads(x.strip()) for x in match[1].split('+'))
    check(value.startswith('SELECT ') and ';' not in value,name)
    return value

def main(app,android):
    java=Path('java/com/ethk3/novaonepro')
    source=(app/'app/src/androidTest'/java/'R344B04RealtimeNativeTest.java').read_text()
    test=source.split('void normalServiceFreezesAndSettlesWhileActivityIsStopped()',1)[1].split('    @Test',1)[0]
    arm=test.split('if(!"COMPLETED".equals(taskStatus)){',1)[1].split('checks.equal("COMPLETED",taskStatus,',1)
    check(len(arm)==2 and 'Actual background owner closed the controlled issue' in arm[1],'missing original failure')
    if not all('predrawFailureR17(instrument,db,issue'+k in arm[0] for k in ['1,opened+60000L','2,opened+120000L']):
        print(json.dumps(dict(passed=False,reason='MISSING_FAILURE_TARGETS')))
        return 1
    check('r344BackgroundStages' in arm[0] and 'r344ActivityVisibility' in arm[1],'lost previous receipts')
    helper=source[source.index('    private static final String PREDRAW_ROWS_R17'):source.index('    @Test public void normalServiceFreezesAndSettlesWhileActivityIsStopped')]
    check(all(x not in helper for x in ('execSQL','insertOrThrow','getMessage(','.update(','.delete(','rawJson','token','r344ActivityVisibility')),'unsafe observer')
    resolved=helper
    stubs=''
    for name in ['DbHelper','RuntimeEventLedgerR926','RuntimeObservationScopeR341']:
        text=(app/'app/src/main'/java/(name+'.java')).read_text()
        consts=re.findall(r'static final String (\w+)\s*=\s*("[a-zA-Z0-9_]+");',text)
        members=''
        for key,value in consts:
            if name+'.'+key in helper:
                resolved=resolved.replace(name+'.'+key,value)
                members+='static final String '+key+'='+value+';'
        if name=='RuntimeObservationScopeR341':
            members+="""
            public String releaseId,sourceCommit,databaseIdentity,bootId,processEpoch;
            static Object SYSTEM;
            static RuntimeObservationScopeR341 capture(String d,String k,Object clock){throw new AssertionError();}
            static String databaseIdentity(SQLiteDatabase db){throw new AssertionError();}
            boolean identified(){throw new AssertionError();}
            """
        stubs+='class '+name+'{'+members+'}\n'
    progress=sql('PREDRAW_ROWS_R17',resolved)
    events=sql('PREDRAW_EVENTS_R17',resolved)
    db=sqlite3.connect(':memory:')
    db.row_factory=sqlite3.Row
    db.executescript("""
    CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER);
    CREATE TABLE v57_analysis_request_r36(target_issue TEXT PRIMARY KEY,base_issue TEXT,status TEXT,generation INTEGER,
      attempts INTEGER,request_at INTEGER,started_at INTEGER,finished_at INTEGER,deadline_at INTEGER,last_transition_at INTEGER,
      last_stage TEXT,first_error_code TEXT,error_code TEXT,history_hash TEXT,canonical_hash TEXT);
    CREATE TABLE v57_shadow_observation_r35(target_issue TEXT PRIMARY KEY,base_issue TEXT,pre_draw_frozen INTEGER,
      commit_at INTEGER,deadline_at INTEGER,settled INTEGER);
    CREATE TABLE v57_oos_label_r35(target_issue TEXT PRIMARY KEY);
    CREATE TABLE v57_settlement_task_r36(target_issue TEXT PRIMARY KEY,status TEXT,attempts INTEGER,
      created_at INTEGER,updated_at INTEGER,completed_at INTEGER);
    CREATE TABLE v57_runtime_event_r926(event_id TEXT PRIMARY KEY,game_code TEXT,target_issue TEXT,event_type TEXT,stage TEXT,attempt_id TEXT);
    CREATE TABLE r341_runtime_event_scope(event_id TEXT PRIMARY KEY,release_id TEXT,source_commit TEXT,
      database_identity TEXT,boot_id TEXT,process_epoch TEXT,sample_mono_at INTEGER);
    """)
    prev,one,two,three=['20261206042'+str(k) for k in range(4,8)]
    db.executemany('INSERT INTO draws VALUES (?,?)',[(prev,1000),(one,61000),(two,121000)])
    db.execute("INSERT INTO v57_analysis_request_r36 VALUES (?,?,'EXPIRED',2,3,1010,2000,0,61000,61010,'PRIVATE_VALUE','','PRIVATE_VALUE',?,'')",(one,prev,'a'*64))
    db.execute("INSERT INTO v57_settlement_task_r36 VALUES (?,'NO_PREDRAW_CANONICAL_TERMINAL',1,62000,63000,63000)",(one,))
    db.execute("INSERT INTO v57_shadow_observation_r35 VALUES (?,?,1,82000,121000,1)",(two,one))
    db.execute("INSERT INTO v57_oos_label_r35 VALUES (?)",(two,))
    db.execute("INSERT INTO v57_settlement_task_r36 VALUES (?,'COMPLETED',1,122000,122010,122010)",(two,))
    match=['GAME',one,'release','commit','db','boot','epoch']
    def event(bind,kind,stage,at):
        ident=str(db.total_changes)
        db.execute('INSERT INTO v57_runtime_event_r926 VALUES (?,?,?,?,?,?)',(ident,*bind[:2],kind,stage,'PRIVATE_VALUE'))
        db.execute('INSERT INTO r341_runtime_event_scope VALUES (?,?,?,?,?,?,?)',(ident,*bind[2:],at))
    for i in range(len(match)):
        bad=match[:];bad[i]='OTHER'
        event(bad,'REQUESTED','REQUESTED',110)
    for at in [99,100,120,201]:event(match,'REQUESTED','REQUESTED',at)
    event(match,'FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED',200)
    for kind in ('CANONICAL','SETTLED','FETCH_CANONICAL_BINDING_R82'):event(match,kind,'OTHER',125)
    event(match,'PRIVATE_VALUE','PRIVATE_VALUE',175)
    db.execute('PRAGMA query_only=ON')
    def row(issue,base):
        values=[dict(r) for r in db.execute(progress,(issue,base))]
        check(len(values)==1,'row identity')
        return values[0]
    a=row(one,prev);b=row(two,one);c=row(three,two)
    check(a['requestState']=='EXPIRED' and a['requestAttempts']==3 and a['deadlineWall']==61000
          and a['requestBaseMatches']==1 and a['historyBound']==1 and a['canonicalBound']==0
          and a['hasError']==1 and a['lastStage']=='OTHER' and a['errorKind']=='OTHER','request')
    check(a['predecessorPresent']==1 and a['drawPresent']==1 and a['shadowPresent']==0 and a['frozen'] is None
          and a['taskState']=='NO_PREDRAW_CANONICAL_TERMINAL' and a['oosPresent']==0,'missing freeze')
    check(b['shadowBaseMatches']==1 and b['freezeWall']==82000 and b['oosPresent']==1
          and b['taskState']=='COMPLETED' and b['shadowSettled']==1,'paired target')
    check(c['drawPresent']==0 and c['requestState']=='MISSING' and c['taskState']=='MISSING','empty target')
    check(row(one,two)['requestBaseMatches']==0 and row(two,prev)['shadowBaseMatches']==0,'wrong base')
    rows=[dict(e) for e in db.execute(events,(*match,'100','200'))]
    check(rows==[dict(kind='REQUESTED',records=2,attempts=1,firstMono=100,lastMono=120),
                 dict(kind='FETCH_CANONICAL_BINDING_R82',records=1,attempts=1,firstMono=200,lastMono=200)],'scope leak')
    check('PRIVATE_VALUE' not in json.dumps([a,b,c,rows]),'private field leak')
    if android:
        with tempfile.TemporaryDirectory() as tmp:
            f=Path(tmp)/'TraceProbe17.java'
            f.write_text('''import android.os.SystemClock;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
class ReleaseManifestR926{static final String GAME_CODE="fixture";}
class TargetIssueResolver{static String previous(String s){throw new AssertionError();}}
class V51ChecksumEngine{static String sha256(String s){throw new AssertionError();}}
'''+stubs+'class TraceProbe17 {\n'+helper+'\n}')
            subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17',
                            '-cp',str(android),'-d',tmp,str(f)],check=True)
    print(json.dumps(dict(passed=True,queryOnly=True,periodQueries=5,foreignScopeVariants=7,
                         scopedEvents=sum(e['records'] for e in rows),androidHelperCompile=bool(android))))
    return 0

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    p.add_argument('--android',type=Path)
    a=p.parse_args()
    raise SystemExit(main(a.source,a.android))
