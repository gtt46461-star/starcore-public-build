#!/usr/bin/env python3
"""Host probes for the unmodified 296 tree. Optional --field takes unpacked 294 bodies."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile

SOURCES = {
    'SettlementTaskStoreR36':'d5e33f14a89251c72868218b2028658b27df3e022b70c9f52d21f5cca58c5ae9',
    'AutoFetchService':'3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056',
    'SettlementRecoverySupervisorR906':'01fb85e3b45e6fb488a036aa083fab1e5afa8c7bd46c35a5dec86fe5cb4bb43f',
    'RecoveryCoordinatorR815':'380433a0ad4b0dc2b3eb336b4f8da917226f95a5b5edea49794d5cd9a9f407d5',
    'ServiceWatchdogJobService':'b8bfae97bdcbb4a8ffc65d607d432c6f08c3a7d80be2ec9bf8516cd11d68f983',
    'InternalWatchdogReceiverR815':'9b8e91148343df83f2afce9c7cc89b9fd2bbe26b09e54e0a434c704c13d28b32',
    'SettlementBacklogAuditR3611':'e86b399d2347fe699b4416ab06c45ac061ca99e51ad546079cb9a2b34d4bb694',
    'BootReceiver':'9fa0d80ecded9aeaeb378237e64dd95195f7c55a43c22202e0a8228a1032ec02'
}
FIELD = {
    'heartbeatSummary':'6776547a6182a45bb83d101ec17457d6a9839074fab8dc063fe9ff62a3c763d4',
    'backgroundRuntimeCapabilityR31':'6a13da6af595aa7b3f33fa25a32c3dd2f5a79b95d0a0efba3b155ca911f2f034',
    'businessReceiptsR344':'68466b24a477c9efb69751eef3a386a2e74b1af145c92e6173dbf20167f522fb',
    'fetchCadenceR31':'5dfcc47996252d63b34472e84d23865fd1949ecfc2585688f57fe94bfc18e22a'
}
def check(test, msg):
    if not test:
        raise ValueError(msg)

def raw(path, expected):
    b = path.read_bytes()
    check(hashlib.sha256(b).hexdigest() == expected, 'unexpected bytes: '+str(path))
    return b.decode('utf-8')

def field(root):
    rows = {key:raw(root / ('runtime-observation-'+key+'.txt'), h) for key,h in FIELD.items()}
    cap = json.loads(rows['backgroundRuntimeCapabilityR31'])['runtimeOperatingState']
    receipts = json.loads(rows['businessReceiptsR344'])
    fetch = json.loads(rows['fetchCadenceR31'])
    hb = rows['heartbeatSummary']
    scope = json.loads(cap['mainStartScope'])
    for k in ('releaseId','sourceCommit','bootId','processEpoch'):
        check(receipts['mainOwner'][k] == scope[k], k)
    rounds = fetch['recentRoundClocks']
    check(all((r['sourceCommit'],r['boot'],r['process']) ==
              (scope['sourceCommit'],scope['bootId'],scope['processEpoch']) for r in rounds), 'scope')
    check('pid='+str(cap['observerPid'])+'|' in hb, 'heartbeat pid')
    check('COALESCED_AWAITING_PROGRESS|generation=262|state=FETCH_SETTLEMENT_ONLY|attempts=3|accepted=1' in hb,'heartbeat status')
    check('R366_ANALYSIS_CLAIM|category=TEMP_TIMEOUT|phase=WAIT|commitOutcome=ROLLED_BACK' in hb, 'claim')
    check(any(r['issue']=='202612060326' and r['stage']=='NO_PREDRAW_CANONICAL_TERMINAL' for r in receipts['receipts']),'receipt')
    slots = []
    for i,r in enumerate(rounds):
        t = r['scheduledMono']
        n = (r['wakeMono']-t)//1000
        check(i+1 == r['wakeSequence'] and n >= 0, 'round')
        if i+1<len(rounds):
            check(t+(n+1)*1000 == rounds[i+1]['scheduledMono'],'clock gap')
        for j in range(n):
            check(i>0 and rounds[i-1]['wakeMono'] <= t+1000*j < rounds[i-1]['finishedMono'],'outside prior round')
            slots.append(t+1000*j)
    check(len(slots) == fetch['missed_tick'] == 126 and len(slots)+len(rounds)==fetch['targetSlots']==149,'cadence')
    return dict(wakes=len(rounds),slots=fetch['targetSlots'],missedWithinPriorRound=len(slots),
                recoveryState='FETCH_SETTLEMENT_ONLY',attempts=3,accepted=1,
                activity=receipts['activityVisibility'],soak=[cap['continuous24h'],cap['continuous72h']],
                claim='TEMP_TIMEOUT/WAIT/ROLLED_BACK',status326='NO_PREDRAW_CANONICAL_TERMINAL')

def snippet(src, start, end):
    return '\n'.join(src.splitlines()[start-1:end])+'\n'

def query_probe(src):
    sql = snippet(src,33,48).strip().removesuffix(',')
    sql = sql.replace('DbHelper.TABLE_R35_SHADOW_OBSERVATION','"observations"')
    sql = sql.replace('DbHelper.TABLE_R36_SETTLEMENT_TASK','"tasks"')
    sql = sql.replace('DrawDependencyInputCP12.SOURCE','"draws"')
    sql = ''.join(json.loads(x.strip()) for x in sql.split('+'))
    db = sqlite3.connect(':memory:')
    try:
        db.executescript("""
        CREATE TABLE observations(target_issue,base_issue,commit_at,created_at,pre_draw_frozen,settled,snapshot_hash);
        CREATE TABLE draws(issue,open_time,first_seen_at,dirty);
        CREATE TABLE tasks(target_issue,status,lease_until,next_attempt_at,last_error);
        """)
        db.executemany("INSERT INTO observations VALUES (?, ?, 1, 1, 1, 0, 'h')",
                       [(str(202612060002+k),str(202612060001+k)) for k in range(257)])
        n=db.execute('SELECT count(*) FROM observations').fetchone()[0]
        scan=len(db.execute(sql,('256',)).fetchall())
        check((n, scan)==(257,256),'page')
        return {'eligibleForScan':n,'pageRows':scan}
    finally:
        db.close()

def priority_probe(src):
    clause=lambda n:json.loads(snippet(src,n,n).strip().removesuffix(','))
    check(clause(212)==clause(279),'shared demotion')
    terms=('COMPLETED','FAILED_TERMINAL','NO_PREDRAW_CANONICAL_TERMINAL','INVALID_DRAW_TERMINAL')
    old,latest='202612060425','202612060426'
    db=sqlite3.connect(':memory:')
    try:
        db.execute('CREATE TABLE tasks(target_issue PRIMARY KEY, task_class, priority, status, draw_hash)')
        cases=[]
        for state in ('PENDING','COMPLETED'):
            db.execute('DELETE FROM tasks')
            db.executemany('INSERT INTO tasks VALUES (?,?,?,?,?)',
                [(old,'LIVE_RETRY',50,state,'h1'),(latest,'LIVE_CURRENT',100,'PENDING','h2')])
            count=db.execute('UPDATE tasks SET task_class="LIVE_RETRY",priority=50 WHERE '+clause(212),
                        (old,'LIVE_CURRENT',*terms)).rowcount
            promote=db.execute('UPDATE tasks SET task_class="LIVE_CURRENT",priority=100 WHERE '+clause(228),
                        (old,*terms)).rowcount
            rows=db.execute('SELECT target_issue,priority FROM tasks ORDER BY target_issue').fetchall()
            check(count==1 and rows[1]==(latest,50) and promote==int(state=='PENDING'),'stale handoff')
            cases.append({'oldState':state,'newPriority':rows[1][1],'promotedOld':promote})
        return cases
    finally:
        db.close()

# JVM adapter. Only the named slices below are production code. Android, clock, persistence,
# result identity, and handler scheduling are controlled inputs.
STUBS = """
import java.util.*;
import java.util.concurrent.atomic.*;
class RuntimeProbe {
 static void require(boolean ok){ if(!ok)throw new AssertionError(); }
 static class Context {
   static final int MODE_PRIVATE=0;
   SharedPreferences p=new SharedPreferences(); boolean enabled=true;
   SharedPreferences getSharedPreferences(String name,int mode){return p;}
   Context getApplicationContext(){return this;}
 }
 static class SharedPreferences {
   Map<String,Object> m=new HashMap<>();
   int getInt(String k,int d){return (Integer)m.getOrDefault(k,d);}
   long getLong(String k,long d){return (Long)m.getOrDefault(k,d);}
   String getString(String k,String d){return (String)m.getOrDefault(k,d);}
   Editor edit(){return new Editor();}
   class Editor {
     Map<String,Object> writes=new HashMap<>();
     Editor putInt(String k,int v){writes.put(k,v);return this;}
     Editor putLong(String k,long v){writes.put(k,v);return this;}
     Editor putString(String k,String v){writes.put(k,v);return this;}
     boolean commit(){m.putAll(writes);return true;}
   }
 }
 static class BootReceiver { static void cancelAllRecovery(Context c,String r){} }
 static class RuntimeObservationScopeR341 { static String LEGACY_UNSCOPED="UNKNOWN"; }
 static class ServiceHeartbeatStore {
   Context c;
   ServiceHeartbeatStore(Context c){this.c=c;}
   boolean isUserEnabled(){return c.enabled;}
   void markRecoveryEvaluation(String a,boolean b,String d){}
   void markBusinessStage(String a,String b){}
   void markRecoveryTrigger(String a){}
 }
 static String bootScope(Context c){return "A";}
 static class TimeSourceR811 { static long now=2000; static long monoNowMs(){return now;} }
 static class BadHandler {int calls; boolean post(Runnable r){calls++;return false;} }
 static class Store { void setState(String k, String v){} }
 static class TargetIssueResolver {static int compare(String a,String b){return a.compareTo(b);} }
 static class SettlementTaskStoreR36 {
   static final String COMPLETED="COMPLETED",NO_PREDRAW_CANONICAL_TERMINAL="MISSING";
 }
 record Draw(String issue){}
 record Term(String status){}
 static final class AutoFetchService {
   boolean running=true,userRequestedStopV5=false,runtimeInitialized=true;
   BadHandler runtimeGuardHandler=new BadHandler(); Store store=new Store();
   boolean isServiceUserEnabledV5(){return true;}
   static String safe(String v){return v;}
   void reconcileResearchOwner(String r){}
   void ensureRuntimeLoopsAliveV17(String r){}
"""
MAIN="""
 public static void main(String[] args){
   PollCadenceR31 p = new PollCadenceR31();
   p.beginSession(10000L); p.wake(10000L);
   p.nextDelay(10000L,15000L,"NETWORK_UNAVAILABLE_BACKOFF",1L);
   require(p.remainingBackoff(10100L)==14900L && p.remainingBackoff(25000L)==0L);
   System.out.println("RT01 offlineRemainingMs=14900");
   AutoFetchService s=new AutoFetchService();
   s.oldRetry(new Draw("202612060425"),null);
   require(!s.currentExactSettlementPendingR908.get() && s.currentExactSettlementIssueR908.equals("202612060426"));
   s.oldRetry(new Draw("202612060425"),new Term("COMPLETED"));
   require(!s.currentExactSettlementPendingR908.get() && s.currentExactSettlementIssueR908.equals(""));
   System.out.println("RT02 oldRetryPending=false oldTerminalClearsTarget=true");
   require(mixed(2,1,0,0,1,1)==5);
   System.out.println("RT03 zeroSettledMixedReturn=5");
   Context c=new Context(); AtomicInteger calls=new AtomicInteger();
   Delivery d=(ctx,r)->calls.incrementAndGet()!=3;
   Result first=request(c,"A",0,100000L,"A",d);
   require(first.accepted && request(c,"A",0,130000L,"A",d).accepted);
   require(!request(c,"A",0,160000L,"A",d).accepted);
   require(request(c,"A",0,161000L,"A",d).status.equals("DELIVERY_RETRY_PENDING"));
   require(request(c,"A",0,190000L,"A",d).status.equals("RECOVERY_RATE_LIMITED"));
   Result next=request(c,"A",0,191000L,"A",d);
   require(next.accepted && next.status.equals("COALESCED_AWAITING_PROGRESS") &&
           next.nextDueElapsedMs==700000L && calls.get()==3);
   System.out.println("RT04 "+next.summary()+"|deliveries="+calls.get());
   AutoFetchService.activeInstanceR82=s; AutoFetchService.lifecycleActiveR82=true;
   require(!AutoFetchService.requestResearchReconcileR31("A"));
   TimeSourceR811.now=2100;
   require(AutoFetchService.requestResearchReconcileR31("B") && s.runtimeGuardHandler.calls==1);
   System.out.println("RT05 firstPost=false secondReturn=true handlerCalls=1");
   Context c2=new Context();
   Result live=request(c2,"A",0,100000L,"A",(ctx,r)->true);
   require(!evidence(c2).serviceActuallyStarted());
   markBusinessRestored(c2,live.generation,100005L,"controlled");
   require(evidence(c2).startedElapsed==100005L && evidence(c2).businessActuallyRestored());
   c2.enabled=false; markServiceCompleted(c2);
   require(evidence(c2).state==State.IDLE && evidence(c2).businessActuallyRestored());
   System.out.println("RT06 startedFromCommit=100005 disabledState=IDLE restored=true");
 }
}
"""

def probes(src):
    a=lambda x,y:snippet(src['AutoFetchService'],x,y)
    b=lambda x,y:snippet(src['RecoveryCoordinatorR815'],x,y)
    j=STUBS+a(73,92)+a(423,425)+"""
    void oldRetry(Draw draw,Term terminal){
      Draw authoritativeLatest=new Draw("202612060426");
    """+a(3509,3510)+a(2530,2538)+"}"+a(2554,2562)+"} } }"+a(651,687)+"}"+"""
    static int mixed(int seededEligible,int reopenedFalseNoPredraw,int reopenedRetryable,
                     int settled,int evidenceRepaired,int excludedLegacy){
    """+snippet(src['SettlementRecoverySupervisorR906'],114,116)+b(20,165)+b(169,169)+b(177,257)+b(337,417)+b(435,455)+MAIN
    with tempfile.TemporaryDirectory() as d:
        path=Path(d)/'RuntimeProbe.java'
        path.write_text(j,encoding='utf-8')
        result=subprocess.run(['java',str(path)],check=True,stdout=subprocess.PIPE,text=True,timeout=45)
    writes=len(re.findall(r'store\.setState\(',a(2355,2371)))
    check(writes==17,'writes')
    check('remainingBackoff(now)' in a(782,786) and 'offlineStreakR31 = 0' in a(2844,2849)
          and 'fetchCadenceR31' not in a(2840,2858),'offline callback')
    check('setPeriodic(' not in src['BootReceiver'] and 'if (!result.accepted)' in src['InternalWatchdogReceiverR815']
          and 'retry.set(!result.accepted' in src['ServiceWatchdogJobService'],'one-shot branches')
    return {'jvm':result.stdout.splitlines(),'sourceSingleWrites':writes,'priority':priority_probe(src['SettlementTaskStoreR36']),'query':query_probe(src['SettlementBacklogAuditR3611'])}

def reference():
    # Compact design oracles. They are not Android implementation evidence.
    wait=lambda online,offlineDue,networkDue,now:max(0,max(0 if online else offlineDue,networkDue)-now)
    check([wait(True,25000,h,10100) for h in [0,18000]]==[0,7900],'preserve HTTP restriction')
    old=(1,'A',1); new=(1,'B',2)
    release=lambda active,token:None if active==token else active
    check(release(new,old)==new and release(new,new) is None and release(new,(0,'B',2))==new,'stale release')
    check(release(new,(1,'B',1))==new,'same issue old token')
    return 'offline cleared independently; HTTP wait kept; old releases rejected'

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('source',type=Path)
    p.add_argument('--field',type=Path)
    args=p.parse_args()
    root=args.source/'app/src/main/java/com/ethk3/novaonepro'
    src={key:raw(root/(key+'.java'),h) for key,h in SOURCES.items()}
    out={'originalFiles':len(src),'host':probes(src),'reference':reference(),'field':field(args.field) if args.field else None}
    print(json.dumps(out,ensure_ascii=False,indent=2,sort_keys=True))
if __name__=='__main__':
    main()
