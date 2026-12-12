#!/usr/bin/env python3
"""Read-only R296 fragment tests with R294 diagnostic. No Android, network, or production writes."""
import argparse
import datetime as dt
import hashlib
import json
import re
import sqlite3
import subprocess
import tempfile
from pathlib import Path

COMMIT = '3d1743718be7905fd700856f6a336e26afe9f7c9'
DIGEST = '250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa'
T = 'v57_research_task_r967'
R = 'research_training_recovery_r343'
K = 'TRAIN_CANDIDATE'
src_sha = {}


def need(condition, message):
    if not condition:
        raise ValueError(message)


def sha(blob):
    return hashlib.sha256(blob).hexdigest()


def read(name):
    rel = 'app/src/main/java/com/ethk3/novaonepro/' + name + '.java'
    data = (source / rel).read_bytes()
    need(data == subprocess.check_output(['git', '-C', source, 'show', COMMIT + ':' + rel]), rel)
    src_sha[name + '.java'] = sha(data)
    return data.decode().splitlines()


def lines(source_lines, a, b):
    return '\n'.join(source_lines[a-1:b])


def queue_sql(q):
    expr = lines(q, 197, 209)
    expr = expr.replace('"+com.ethk3.novaonepro.r952.TrainingRecoveryR343.TABLE+"', R)
    expr = re.sub(r'"\+TABLE\s*\+"', T, expr)
    ready = ''.join(re.findall(r'"([^"]*)"', expr))
    query = q[103].split('String sql="')[1].split('";')[0].replace('"+TABLE+"', T)
    query = query.replace('"+readyPredicate()+ (candidate==null?"":" AND t.candidate_id=?")+"', ready)
    claim, release = [q[i-1].split('execSQL("')[1].split('",new Object')[0].replace('"+TABLE+"', T)
                      for i in (109, 144)]
    need('ORDER BY t.updated_at,t.target_issue,t.task_id LIMIT 1' in query and 'attempt_count+1' in claim,
         'queue SQL drift')
    return query, claim, release


def queue():
    con = sqlite3.connect(':memory:')
    con.executescript(f"""
        CREATE TABLE {T}(task_id TEXT PRIMARY KEY, kind TEXT,candidate_id TEXT,target_issue TEXT,
        stream_seq TEXT,input_hash TEXT,authority_ref TEXT,cursor TEXT,generation INTEGER,
        lease_owner TEXT,lease_until INTEGER,status TEXT,available_at INTEGER,attempt_count INTEGER,
        last_error TEXT,updated_at INTEGER);
        CREATE INDEX idx_r975_task_unresolved ON {T}(kind,candidate_id,target_issue);
        CREATE INDEX idx_r975_task_terminal_block ON {T}(kind,candidate_id,target_issue);
        CREATE TABLE {R}(failed_task_id TEXT,successor_task_id TEXT,candidate_id TEXT,protocol_hash TEXT,input_hash TEXT);
    """)
    return con


def time8(ms):
    return dt.datetime.fromtimestamp(int(ms)/1000, dt.timezone(dt.timedelta(hours=8))).isoformat(timespec='milliseconds')


def phone(data, known):
    evidence = {v['table']: v for v in data['recentEvidence']}
    def rows(table):
        item = evidence[table]
        need(item['complete'] and len(item['rows']) == int(item['totalRows']), table)
        return item['rows']
    def key(table, field):
        return {v[field]:v for v in rows(table)}
    tasks = [v for v in rows(T) if v['kind'] == K]
    byid = {v['task_id']:v for v in tasks}
    successors = key(R, 'failed_task_id')
    pr = key('research_training_protocol_v2', 'protocol_hash')
    files = key('research_training_input_v2', 'input_hash')
    cursors = key('research_training_feature_cursor_cp12', 'task_id')
    totals = {v['table']:v['rows'] for v in data['tables']}
    need(list(sorted(successors)) == sorted(known[:2]) and set(byid) == set(known) |
         {v['successor_task_id'] for v in successors.values()}, 'training task coverage')
    hold = {v['key']:v['status'] for v in data['researchSchedulerState']}
    old = []
    work = []
    for task in known:
        row = byid[task]
        p = pr[row['stream_seq']]
        inp = files[row['input_hash']]
        need(row['status']=='FAILED_TERMINAL' and p['input_hash']==row['input_hash']
             and p['candidate_id']==row['candidate_id'] and p['model_kind']=='FIXED_GRAPH', task)
        work.append((int(p['train_n'])+int(p['validation_n']), int(inp['byte_count']), int(inp['row_count'])))
        cursor = cursors.get(task)
        if cursor:
            need(row['cursor'].startswith('FEATURES|'+str(cursor['next_index'])+'|')
                 and row['input_hash']==cursor['input_hash'] and row['stream_seq']==cursor['protocol_hash'], task+' cursor')
        old.append(dict(task=task[:8], attempts=int(row['attempt_count']), next=int(cursor['next_index']) if cursor else None,
                        created=time8(row['created_at']), terminal=time8(row['updated_at']),
                        cursor_to_failure_ms=int(row['updated_at'])-int(cursor['updated_at']) if cursor else None,
                        hold_key=hold.get('r343_recovery_hold_'+task,'KEY_NOT_EXPORTED')))
    new = []
    for task in known[:2]:
        rec = successors[task]
        row = byid[rec['successor_task_id']]
        need(json.loads(rec['receipt_json'])['featureRestart']==0, 'restart drift')
        new.append(dict(task=row['task_id'][:8], status=row['status'], attempts=int(row['attempt_count']),
                        created=time8(row['created_at']), updated=time8(row['updated_at']),
                        available=time8(row['available_at']) if int(row['available_at']) else None,
                        restart=0, last_error=row['last_error']))
    db = queue()
    for table, records in ((T,tasks),(R,list(successors.values()))):
        cols = [r[1] for r in db.execute('PRAGMA table_info('+table+')')]
        db.executemany(f"INSERT INTO {table} VALUES({','.join('?' for _ in cols)})",
                       [[row[c] for c in cols] for row in records])
    high = max(int(t['updated_at']) for t in rows(T))
    may = int(byid[successors[known[0]]['successor_task_id']]['available_at'])
    all_ready = query.removesuffix(' LIMIT 1')
    def ready(when):
        return [row[0][:8] for row in db.execute(all_ready,(K,when,'test-owner'))]
    states = {time8(t):ready(t) for t in [may-1,may,high]}
    db.execute('DELETE FROM '+R)
    no_recovery = ready(high)
    db.close()
    need(list(states.values())==[['3115a686'],['3115a686','247e79ce'],['3115a686','247e79ce']]
         and not no_recovery, 'recovery chain comparison')
    return dict(old=old, successors=new, task_rows=len(rows(T)), old_attempts=sum(v['attempts'] for v in old),
                old_features=totals['research_training_feature_row_cp11'],
                development_receipts=totals['research_development_receipt_v2'],
                checkpoints=totals['research_task_checkpoint_v2'], distinct_inputs=len(files),
                task_updated_at_max=time8(high), eligible_296_fixed_rows=states,
                eligible_if_recovery_rows_removed=no_recovery,
                pending_zero_attempt_age_ms=high-int(byid[successors[known[1]]['successor_task_id']]['created_at'])), work


def preemption(n, policy=False, restart=-1, turns=160):
    """Only the readiness and queue updates use the original SQL. Inject one valid row then yield on a miss."""
    db = queue()
    keys = ['t%02d'%i for i in range(n)]
    for key in keys:
        db.execute(f"INSERT INTO {T} VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                   (key,K,key,'202611260092','protocol','input','action','',0,'',0,'PENDING',0,0,'',0))
    cached = {}
    counts = dict.fromkeys(keys,0)
    evicted = lost = 0
    trace = ['reset']
    for t in range(turns):
        if t == restart:
            trace.append('reset')
            lost += len(cached)
            cached.clear()
        now = (1+t)*1000
        args = (K,now,'owner')
        eligible = list(db.execute(query.removesuffix(' LIMIT 1'), args))
        chosen = db.execute(query, args).fetchone()
        if policy and t%2:
            chosen = next((v for v in eligible if v[0] in cached), chosen)
        key, cursor, generation = chosen[0], chosen[7], chosen[8]
        need(db.execute(claim,(generation+1,'owner',now+45000,now,key,generation)).rowcount==1, 'claim')
        hit = key in cached
        trace.append(key+' '+str(counts[key])+' '+('1' if hit else '0'))
        if hit:
            need(cached.pop(key)==cursor, 'stale cache')
            counts[key] += 1
            next_cursor, reason = 'FEATURES|'+str(counts[key])+'|synthetic','TRAIN_FEATURE_PAGE'
        else:
            if len(cached)>=slots:
                del cached[next(iter(cached))]
                evicted+=1
            cached[key]=cursor
            next_cursor, reason = cursor, 'REALTIME_PRIORITY'
        need(db.execute(release,(next_cursor,now+250,reason,now,key,generation+1,'owner',cursor)).rowcount==1, 'yield')
    db.close()
    committed = sum(counts.values())
    need(turns-committed == committed+evicted+lost+len(cached),'row conservation')
    cache_trace.extend(trace)
    return dict(active=n, order='alternate_ready_cache' if policy else 'original',
                restart_before_turn=restart if restart>=0 else None, visits=turns,
                prepared=turns-committed, committed=committed, min_per_task=min(counts.values()),
                max_per_task=max(counts.values()), evicted=evicted, restart_loss=lost, in_cache=len(cached))


def fragments(rec, dev):
    # Real dispatch, hold encoding, FIFO admission, take and matches. Replace Android, IO and clock.
    j = """import java.util.*;
class Probe {
  static class System {
    static long ms;
    static long currentTimeMillis(){return ms;}
    static long nanoTime(){return ms*1000000L;}
  }
  static class SQLiteDatabase {}
  static class DbStore {
    boolean persist;
    Map<String,String> state=new HashMap<>();
    String getState(String k,String def){return state.getOrDefault(k,def);}
    SQLiteDatabase readable(){return new SQLiteDatabase();}
    void trySetTelemetryStatesR77(Map<String,String> v){if(persist)state.putAll(v);}
  }
  static boolean installed(SQLiteDatabase db){return true;}
  static Set<String> done=new HashSet<>();
  static int blocked;
  static String[] read(SQLiteDatabase db,String id){
    if(done.contains(id)||id.equals(KNOWN[2][0]))return null;
    return new String[]{id};
  }
  static boolean known(String[] c){return c!=null;}
  static String blockedReason(SQLiteDatabase db,String[] k){
    if(k[0].equals(KNOWN[2][0])){blocked++;return "WAIT_ORIGINAL_PROTOCOL";}
    return "";
  }
  static boolean verifyAndResume(DbStore db,String[] r,long deadline){return done.add(r[0]);}
  static class ResearchTaskQueueR967 {static class Lease {String id,sequence="p",inputHash="i",cursor;}}
  static class PreparedFeaturePageR77 {
    String task,protocol="p",input="i",cursor,path="d";
    List<String> rows=List.of("synthetic");
    void close(){}
""" + dev[38] + """
  }
""" + '\n'.join([lines(rec,21,27),lines(rec,55,79),lines(rec,112,115),lines(dev,24,25),lines(dev,42,51)]) + """
  public static void main(String[] args) throws Exception {
    for(int gap:new int[]{59999,60000,61000})for(boolean persist:new boolean[]{true,false}){
      DbStore store=new DbStore();store.persist=persist;done.clear();blocked=0;
      done.add(KNOWN[0][0]);done.add(KNOWN[1][0]);
      for(int t=0;t<8;t++){
        System.ms=1000000L+(long)t*gap;
        drainOne(store,System.nanoTime()+1000000000L);
      }
      java.lang.System.out.println(gap+" "+persist+" "+blocked+" "+(done.size()-2));
    }
    try(Scanner sc=new Scanner(java.lang.System.in)){
      while(sc.hasNext()){
        String id=sc.next();
        if(id.equals("reset")){PREPARED_FEATURES_R77.clear();continue;}
        var task=new ResearchTaskQueueR967.Lease();task.id=id;task.cursor=sc.next();
        var got=takePreparedFeaturesR77(task,"d");
        if((got!=null)!=(sc.nextInt()!=0))throw new AssertionError("cache trace");
        if(got==null){var p=new PreparedFeaturePageR77();p.task=id;p.cursor=task.cursor;retainPreparedFeaturesR77(p);}
      }
    }
  }
}
"""
    with tempfile.TemporaryDirectory() as folder:
        Path(folder,'Probe.java').write_text(j, encoding='utf-8')
        result = subprocess.run(['java','Probe.java'],cwd=folder,check=True,text=True,
                                input='\n'.join(cache_trace)+'\n',stdout=subprocess.PIPE,timeout=60)
    rows=[]
    for line in result.stdout.splitlines():
        gap,persist,blocked,advanced=line.split()
        rows.append(dict(interval_ms=int(gap),persist_hold=persist=='true',visits=8,
                         blocked_third=int(blocked),new_successors=int(advanced)))
    need([r['new_successors'] for r in rows]==[2,0,0,0,0,0], 'recovery')
    return rows


def feature_work(work, width):
    # Feature creation only: one SCDEV read plus one readPrefix before each freshly computed page.
    pages = scans = decode_bytes = draws = 0
    for target, raw_bytes, raw_draws in work:
        offsets = range(0,target,width)
        pages += len(offsets)
        scans += sum(offsets)
        decode_bytes += len(offsets)*raw_bytes
        draws += len(offsets)*raw_draws
    return dict(effective_page_rows=width, successful_pages=pages, new_feature_rows=sum(v[0] for v in work),
                prior_feature_hash_rows=scans, scdev_bytes_checked=decode_bytes, raw_draws_decoded=draws,
                one_task_earliest_numerics_delay_ms=len(range(0,work[0][0],width))*250)


def supersession(pub, learner, target, versions=8):
    # Real superseded(db,version) SELECT. Stub columns only. No Android or model execution.
    sql = pub[149].split('rawQuery("')[1].split('",version==null')[0]
    for symbol in ['OFFER','VERSION','HEAD']:
        name = re.search(symbol+'="([^"]+)"', '\n'.join(learner)).group(1)
        sql = sql.replace('"+RollingLearnerR343.'+symbol+'+"',name)
    for symbol in ['TABLE','REJECT']:
        name = re.search(symbol+'="([^"]+)"', '\n'.join(pub)).group(1)
        sql = sql.replace('"+'+symbol+'+"',name)
    sql = sql.replace('"+filter+"',pub[148].split('":"')[-1].split('";')[0])
    size = int(re.search('PAGE_ROWS=(\\d+)',pub[20]).group(1))
    db=sqlite3.connect(':memory:')
    db.executescript("""
        CREATE TABLE research_rolling_version_r343(version_id,candidate_id,state,model_hash,receipt_hash,cutoff_issue);
        CREATE TABLE research_rolling_offer_r343(version_id,candidate_id,cutoff_issue,model_hash,receipt_hash,created_at);
        CREATE TABLE research_rolling_head_r343(candidate_id,version_id,through_issue,model_hash);
        CREATE TABLE research_rolling_frozen_publication_r343(version_id);
        CREATE TABLE research_rolling_publication_reject_r343(version_id);
        CREATE TABLE research_rolling_publication_page_r343(version_id,first_index,end_index);
    """)
    def advance(i):
        marker='20261126%04d'%(100+i)
        ver='v'+str(i)
        model='m'+str(i)
        receipt='r'+str(i)
        db.execute('INSERT INTO research_rolling_version_r343 VALUES(?,?,?,?,?,?)',(ver,'c','COMPLETE',model,receipt,marker))
        db.execute('INSERT INTO research_rolling_offer_r343 VALUES(?,?,?,?,?,?)',(ver,'c',marker,model,receipt,i))
        db.execute('DELETE FROM research_rolling_head_r343')
        db.execute('INSERT INTO research_rolling_head_r343 VALUES(?,?,?,?)',('c',ver,marker,model))
    advance(0)
    retired=0
    for i in range(versions-1):
        key=('v'+str(i),)
        for j in range(0,target,size):
            need(not db.execute(sql,key).fetchone(), 'no newer head yet')
            db.execute('INSERT INTO research_rolling_publication_page_r343 VALUES(?,?,?)',key+(j,min(target,j+size)))
        need(not db.execute(sql,key).fetchone(), 'stable control')
        advance(i+1)
        if db.execute(sql,key).fetchone():
            retired+=1
            db.execute('INSERT INTO research_rolling_publication_reject_r343 VALUES(?)',key)
            need(not db.execute(sql,key).fetchone(),'retired twice')
    n, verified = db.execute('SELECT count(*),sum(end_index-first_index) FROM research_rolling_publication_page_r343').fetchone()
    db.close()
    need(retired==versions-1,'expected pre-final supersession')
    return dict(versions=versions, page_limit=size, simulated_pages=n, simulated_rows=verified,
                final_visits=versions-1, superseded=retired, allowed_past_supersession=versions-1-retired,
                stable_controls_allowed=versions-1, final_version_not_exercised=1)


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',type=Path,required=True)
    parser.add_argument('--field',type=Path,required=True,help='directory containing DIAGNOSTIC_SCOPE.json')
    args=parser.parse_args()
    source=args.source.resolve()
    need(subprocess.check_output(['git','-C',source,'rev-parse','HEAD'],text=True).strip()==COMMIT, 'R296 commit')
    raw=(args.field/'DIAGNOSTIC_SCOPE.json').read_bytes()
    need(sha(raw)==DIGEST, 'R294 diagnostic digest')
    data=json.loads(raw)
    queue_source=read('ResearchTaskQueueR967')
    rec=read('r952/TrainingRecoveryR343')
    dev=read('r952/DevelopmentProductionCP12')
    pub=read('r952/RollingFrozenPublisherR343')
    learner=read('r952/RollingLearnerR343')
    for name in ['r952/ResearchDirectorR952','r952/ResearchTrainingHookRegistryR952','r952/DevelopmentInputCP9','DbStore']:
        read(name)
    known=re.findall(r'\{"([a-f0-9]{64})","CP12-',lines(rec,21,27))
    query,claim,release=queue_sql(queue_source)
    field,work=phone(data,known)
    slots=int(re.search(r'PREPARED_PAGES_R77=(\d+)',dev[23]).group(1))
    width=int(re.search(r'FEATURE_PAGE_ROWS_R77=(\d+)',dev[22]).group(1))
    cache_trace=[]
    cases=[preemption(n,fix,restart) for n in [slots,slots+1,16] for fix,restart in [(False,-1),(True,-1),(True,79)]]
    need([v['committed'] for v in cases[::3]]==[80,0,0] and
         all(v['min_per_task']>0 for v in cases if v['order']!='original'), 'cache interleaving')
    result=dict(sourceCommit=COMMIT,fieldCommit=data['sourceCommit'],diagnostic_sha256=DIGEST,java_sha256=src_sha,
                field294=field, TP01_java_dispatch=fragments(rec,dev), TP02_queue_and_cache=cases,
                TP02_java_cache_checks=sum(v['visits'] for v in cases),
                TP03_recompute_from_zero=[feature_work(work,w) for w in [width,16,1]],
                TP04_sql_interleaving=supersession(pub,learner,work[0][0]),
                scope='294 exported rows + 296 selected original Java/SQL, synthetic clocks, IO, cache events and publication pages. No Android performance or prediction claim.')
    print(json.dumps(result,ensure_ascii=False,sort_keys=True,indent=2))
