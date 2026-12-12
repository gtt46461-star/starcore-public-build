#!/usr/bin/env python3
"""Reproduce CL01–CL04 in two isolated JVMs / in-memory SQLite. Never touches live storage."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import tempfile

SOURCES = {'AnalysisRequestStoreR36': 'd530e049523e7c9b50b3a51e448fd4f74678def669093d538ed62dec76aab68d',
 'AnalysisSingleFlightR36': 'ecdf12c667c45ace66a772e12289f4e09080b744ccf0e797f9edd6c03783460f',
 'AppConfig': '76600928570ce1dfb2425304202af3ae7b6d6045f4519c3b0ef0df76472b31e9',
 'AutoFetchService': '3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056',
 'BootReceiver': '9fa0d80ecded9aeaeb378237e64dd95195f7c55a43c22202e0a8228a1032ec02',
 'CountdownClock': 'bc2a23386ece6bcd13134c2b43431fc97b24045c3ef4a9bbdd6add4a4b1ca6df',
 'CountdownProjectionR971': '37c347f3ef1c20c50efcf4f2da43382940ec453c7a4558568bcf95a41f19a8ad',
 'DatabaseCoordinator': '4828da9429472671bea890c156a5caccc889a3697e6a166c26e2a9da21607227',
 'DbHelper': 'b198b0c464656bb9b06e037bf0e75f821da67fe6a64d5c39fe274b4b7ae68054',
 'DrawDependencyInputCP12': '7f60d5a1c005d903d7b9267f812f69ab44c3d24537e1b97f12f81bf9029aea2e',
 'LifecycleHealthR963': '6dbf201336d8bca28d4bcc4024bf065f918a5944577e1fec948d5d5cc747f591',
 'MainActivity': '15dd90d7c622958a9d91f65cfa49420e2e7a984dcfe8917026f9a6d6db298cbb',
 'RecoveryCoordinatorR815': '380433a0ad4b0dc2b3eb336b4f8da917226f95a5b5edea49794d5cd9a9f407d5',
 'ServiceHeartbeatStore': '66feaec8b72c11c3853b043e9fedd00308630a6eb460361cc1de344aebf8ad1a',
 'StarcoreApplication': 'd0ad9ff1f314262afa514b608b9ac4bf4b7e4127abaf68aac722850c70db1bb9',
 'TargetIssueResolver': '67c771616b09a6ca7a6e0af6191dc8f91b6a7c42e163466212a6b776565f7837',
 'TimeSourceR811': '615dd9472db61c758b4b7c60461c64f6ac54efa9ea184074b392876176d074fe',
 'V51Repository': '79ed2215980bee921ee16c2adf864ab5e74ab0cf1117796c54dd40e4731278bc'}
FIELDS = {'businessReceiptsR344': '68466b24a477c9efb69751eef3a386a2e74b1af145c92e6173dbf20167f522fb',
 'heartbeatSummary': '6776547a6182a45bb83d101ec17457d6a9839074fab8dc063fe9ff62a3c763d4',
 'r341ServiceStartupJournal': '0391f8f9a59a1906854f02bc2ae27dede5eb78d11384af710e59bf4efd36f170'}

def verify(value, message):
    if not value:
        raise ValueError(message)

def read(path, digest):
    b = path.read_bytes()
    verify(hashlib.sha256(b).hexdigest() == digest, 'Unexpected source bytes: '+str(path))
    return b.decode('utf-8')

def read_reports(field):
    reports = {k: read(field / ('runtime-observation-'+k+'.txt'), h) for k,h in FIELDS.items()}
    receipt = json.loads(reports['businessReceiptsR344'])
    frames = json.loads(reports['r341ServiceStartupJournal'])['frames']
    scope = ('releaseId','sourceCommit','bootId','processEpoch')
    frames = [r for r in frames if all(r[k]==receipt['mainOwner'][k] for k in scope)]
    verify([r['sequence'] for r in frames] == [2759,2760,2761,2762], 'workload process')
    def span(i,j,stage):
        a,b=frames[i],frames[j]
        verify(a['token']==b['token'] and a['attempt']==b['attempt'] and
               a['stage']==b['stage']==stage and a['record']=='BEGIN' and b['record']=='END',stage)
        return b['monoAt']-a['monoAt']
    hb = reports['heartbeatSummary']
    def ms(k):
        return int(re.search(r'\|'+k+r'=(\d+)\|',hb).group(1))
    verify('evaluation=REJECTED:START_DEFERRED_OR_FAILED:ui_manual_start_r323' in hb and
           'truth=RUNNING|' in hb and 'loopRepair=countdown_tick|' in hb and
           'R366_ANALYSIS_CLAIM|category=TEMP_TIMEOUT|phase=WAIT|commitOutcome=ROLLED_BACK' in hb,
           'heartbeat')
    verify(ms('startingAt')<frames[0]['wallAt']<frames[3]['wallAt']<ms('readyAt'),'order')
    return dict(frameSequence=[2759,2762],serviceInitMonoMs=span(0,3,'SERVICE_INITIALIZE'),
                criticalOpenMonoMs=span(1,2,'CRITICAL_OPEN'),
                heartbeatStartingToReadyWallMs=ms('readyAt')-ms('startingAt'),
                activityVisibility=receipt['activityVisibility'],lastManualEvaluation='REJECTED',
                truth='RUNNING',claim='TEMP_TIMEOUT/WAIT/ROLLED_BACK',loopRepairReason='countdown_tick')

def extract(src,name,i,j):
    return '\n'.join(src[name].splitlines()[i-1:j])+'\n'

def replay(src):
    # Both SQL strings are Java string concatenations with one production table constant.
    def query(name,i,j,owner,field):
        code=extract(src,name,i,j).strip().removesuffix(',')
        constant=re.search(r'\b'+field+r'\s*=\s*("[a-zA-Z0-9_]+")',src[owner]).group(1)
        code=code.replace(owner+'.'+field,constant)
        return ''.join(json.loads(t.strip()) for t in code.split('+')),json.loads(constant)
    runnable,table=query('AnalysisRequestStoreR36',1000,1006,'DbHelper','TABLE_R36_ANALYSIS_REQUEST')
    absent,draw=query('V51Repository',656,658,'DrawDependencyInputCP12','SOURCE')
    db=sqlite3.connect(':memory:')
    try:
        db.execute('CREATE TABLE '+table+'(base_issue TEXT,target_issue TEXT,generation INTEGER,'
                   'request_at INTEGER,deadline_at INTEGER,request_hash TEXT,history_hash TEXT,'
                   'status TEXT,next_attempt_at INTEGER,lease_until INTEGER)')
        db.execute('CREATE TABLE '+draw+'(issue TEXT,dirty INTEGER)')
        base,target='202612060326','202612060327'
        db.execute('INSERT INTO '+table+' VALUES (?,?,?,?,?,?,?,?,?,?)',
                   (base,target,1,1000000,1055000,'a'*64,'b'*64,'RETRY_WAIT',1001000,0))
        t='1052000'
        row=db.execute(runnable,('REQUESTED','RETRY_WAIT',t,'RUNNING',t,t)).fetchone()
        verify(row and row[1]==target,'latestRunnable')
        before=db.execute(absent,(target,)).fetchone()[0]
        db.execute('INSERT INTO '+draw+' VALUES (?,0)',(target,))
        after=db.execute(absent,(target,)).fetchone()[0]
        verify((before,after)==(0,1),'target presence')
        return [str(v) for v in row],dict(replayedTarget=row[1],targetCountBefore=before,targetCountAfter=after,
                                          latestRunnableSQL=runnable,targetPresenceSQL=absent)
    finally:
        db.close()

# Insert source ranges without editing the statements. System and Handler simulate time
# and successful scheduling, except for the explicitly rejected countdown post.
JAVA = r"""
import java.util.*;
import java.util.concurrent.atomic.*;
class ClockProbe {
 static class System { static long wall; static long currentTimeMillis(){ return wall; } }
 static class TimeSourceR811 {
   static long elapsed;
   static long monoNowMs(){return elapsed;}
   @TimeSourceR811:10-12@
 }
 static class android {
   static class util { static class Log { static void e(String t,String m,Throwable f){throw new AssertionError(f);} } }
 }
 static class Handler {
   LinkedHashMap<Runnable,Long> q = new LinkedHashMap<>();
   boolean postDelayed(Runnable r,long dt){ q.put(r,System.wall+dt); return true; }
   boolean post(Runnable r){ return postDelayed(r,0); }
   void removeCallbacks(Runnable r){ q.remove(r); }
   void removeCallbacksAndMessages(Object ignored){ q.clear(); }
   void until(long end){
      while(!q.isEmpty()){
         var item=Collections.min(q.entrySet(), Map.Entry.comparingByValue());
         if(item.getValue()>end)break;
         System.wall=item.getValue();Runnable r=item.getKey();q.remove(r);r.run();
      }
      System.wall=end;
   }
 }
 static class Context { Context getApplicationContext(){return this;} }
 static String safe(String s){return s==null?"":s.trim();}
 static class DatabaseCoordinator {
   static Object RUNTIME_TRANSITION_R82=new Object();
   static boolean isExplicitMaintenanceActiveR82(){return false;}
 }
 static class AppConfig {
   static String FINAL_INTEGRATION_FIX_VERSION="fixture";
   @AppConfig:1668-1668@
 }
 static class LifecycleHealthR963 {
   static long stableKeepAt=-1;
   static void keepService(Context c,String reason){stableKeepAt=System.wall;}
 }
 static class RuntimePatch {
   boolean enabled;
   void putBoolean(String k,boolean v){if(k.equals("user_enabled"))enabled=v;}
   void putString(String k,String v){} void putLong(String k,long v){}
 }
 static class ServiceHeartbeatStore {
   ServiceHeartbeatStore(Context c){}
   static int writes; static boolean enabled;
   static String truth="STALE_WAIT_RECOVERY";
   void commitPatch(RuntimePatch p){writes++;enabled=p.enabled;}
   String runtimeTruthState(){return enabled?truth:"STOPPED_BY_USER";}
   String runtimeTruthSummary(){return runtimeTruthState();}
   void markRecoveryEvaluation(String s,boolean b,String msg){}
   boolean isUserEnabled(){return enabled;}
   @ServiceHeartbeatStore:40-51@
   @ServiceHeartbeatStore:67-75@
 }
 static class BootReceiver {
   static Context appContext(Context c){return c;}
   static boolean isUserUnlocked(Context c){return true;}
   static ArrayList<Long> attempts=new ArrayList<>();
   static void scheduleAllRecovery(Context c,String s){}
   static boolean reconcileAutoFetchService(Context c,String r){attempts.add(System.wall);return true;}
   @BootReceiver:194-219@
 }
 static class CrashRecorder { static void recordCaught(Context c,Throwable e,String s){throw new AssertionError(e);} }
 static class UI extends Context {
   @MainActivity:88-99@
   Handler uiHandler=new Handler();
   boolean destroyed,r941UiResumed,heavyRefreshPosted,pendingLightRefresh,pendingHeavyRefresh,
     userScrolling,suppressScrollGuard,lightRefreshPosted,forceHeavyRenderOnce,lightReadRunning,heavyReadRunning;
   long lastLightRefreshAt,lastHeavyRefreshAt,lastUserScrollAt,lastR919TruthRefreshAt;
   int ticks,heavy;
   void refreshHeavyOnly(){heavy++;lastHeavyRefreshAt=System.wall;}
   void refreshCountdownOnly(){ticks++;}
   void refreshLightOnly(){} void renderHeartbeatTruthR323(){} void requestLightRefreshSoon(boolean b){}
   void requestR919TruthRefresh(boolean b){} void unregisterServiceReceiver(){}
   void refreshBackgroundReliabilityButton(){}
   boolean isUiBusyStateBySnapshot(){return false;}
   void toast(String s){} void writeUiState(String k,String v){} String limitText(String s,int len){return s;}
   boolean startupDbInitRunning,startupServiceArmPosted;
   void requestNotificationPermissionIfNeeded(){}
   @MainActivity:636-660@
   @MainActivity:288-373@
   @MainActivity:1236-1241@
   @MainActivity:1298-1311@
   @MainActivity:1322-1396@
   void resume(){
     @MainActivity:665-665@
     @MainActivity:672-679@
   }
   void pause(){
     @MainActivity:684-684@
     @MainActivity:689-696@
   }
   void destroy(){
     @MainActivity:702-702@
     @MainActivity:707-709@
   }
   void scroll(){
     @MainActivity:1252-1253@
     @MainActivity:1255-1259@
   }
   CountdownProjectionR971.Anchor liveClockAnchorCP12;
   long liveCountdownAt; String liveCountdownTargetR971;
   String getBestKnownTargetIssue(){return "202612060327";}
   boolean sameIssueText(String a,String b){return a.equals(b);}
   int compareIssueText(String a,String b){return a.compareTo(b);}
   void handleTargetIssueChanged(String a,String b,String c){}
   @MainActivity:3206-3224@
   @MainActivity:4678-4688@
 }
 static class TargetIssueResolver {
    static boolean isValid(String t){return "202612060327".equals(t);}
    static class Resolution {boolean valid;}
    static Resolution exact(String a,String b){throw new UnsupportedOperationException();}
 }
 @CountdownProjectionR971:3-52@
 static class Clock {
   @CountdownClock:59-59@
   static Clock liveOwnerR72;
   long nextOpenTime=1055000L;
   String lastSyncSource,lastClockWarning,targetIssue="202612060327",currentIssue="";
   boolean running;
   long ONE_SECOND_MS=1000L;
   int ticks;
   void tickOnceInternal(){ticks++;System.wall+=250;}
   @CountdownClock:69-89@
   int posted;
   Handler handler = new Handler(){boolean post(Runnable r){posted++;return false;}};
   long calcNextOfficialOpenTime(long t){throw new AssertionError();}
   void normalizeRoundInterval(){} void normalizeNextOpenTime(){} void resetRealtimeCounterIfIssueChanged(){}
   CountdownProjectionR971.Anchor clockAnchorCP12;
   long getClockRevision(){return clockRevision.get();}
   static class BinanceGameContract {static int compareIssue(String a,String b){return a.compareTo(b);}}
   static class DataGuard {String buildNextIssue(String base){return Long.toString(Long.parseLong(base)+1);}}
   DataGuard dataGuard=new DataGuard();
   @CountdownClock:126-155@
   @CountdownClock:311-330@
   @CountdownClock:1064-1081@
 }
 static class AnalysisSingleFlightR36 {
   @AnalysisSingleFlightR36:168-233@
   @AnalysisSingleFlightR36:455-461@
 }
 static class Cursor {
    String[] a;
    Cursor(String[] v){a=v;}
    String getString(int i){return a[i];}
    long getLong(int i){return Long.parseLong(a[i]);}
 }
 @AnalysisRequestStoreR36:1095-1105@
 static boolean expired(AnalysisSingleFlightR36.Request request){
   try {
      @V51Repository:652-653@
      return false;
   } catch (IllegalStateException expected){return true;}
 }
 static boolean rejectsBeforeCommit(long fixedDeadline){
   try {
      @DatabaseCoordinator:1742-1743@
      return false;
   } catch (IllegalStateException expected){return true;}
 }
 static void out(String key,Object v){java.lang.System.out.println(key+"="+v);}
 static void manual(String label,boolean destroy,boolean stop) {
   System.wall=0;BootReceiver.attempts.clear();ServiceHeartbeatStore.writes=0;
   UI ui=new UI();ui.startAutoService();ui.pause();if(destroy)ui.destroy();
   out(label+"AtClick",ServiceHeartbeatStore.writes);
   if(stop)ServiceHeartbeatStore.enabled=false;
   ui.uiHandler.until(6400);
   out(label+"Assignments",ServiceHeartbeatStore.writes);
   out(label+"ReconcileAt",BootReceiver.attempts);
 }
 static void stableKeep(String label,boolean busy,boolean destroy) {
   System.wall=0;LifecycleHealthR963.stableKeepAt=-1;
   UI ui=new UI();ui.startupDbInitRunning=busy;ui.armBackgroundServiceAfterUiStable();
   if(destroy)ui.destroy();
   ui.uiHandler.until(12000);
   out(label+"FirstFrameKeepAt",LifecycleHealthR963.stableKeepAt);
 }
 public static void main(String[] argv){
   boolean restart="restart".equals(argv[0]);
   Cursor req=new Cursor(Arrays.copyOfRange(argv,1,argv.length));
   if(!restart){
      System.wall=1000000;TimeSourceR811.elapsed=10000;
      out("initialDeadlineMono",from(req).deadlineMonoAt);
   }
   System.wall=1052000;TimeSourceR811.elapsed=66000;
   var replayed=from(req);
   out("replayDeadlineMono",replayed.deadlineMonoAt);
   out("timeGuardRejects",expired(replayed));
   out("preCommitGuardRejects",rejectsBeforeCommit(replayed.deadlineMonoAt));
   if(restart)return;
   System.wall=1000000;
   UI ui=new UI();ui.resume();ui.uiHandler.until(1119000);
   out("ticks",ui.ticks);out("historyDispatches",ui.heavy);
   out("pendingDelayMs",ui.uiHandler.q.get(ui.heavyRefreshRunnable)-System.wall);
   ui.uiHandler.removeCallbacks(ui.uiTicker);ui.uiHandler.until(1120500);
   out("dispatchIfNoFurtherTicker",ui.heavy);
   UI paused=new UI();paused.scroll();paused.pause();paused.resume();
   paused.uiHandler.until(System.wall+60000);
   out("scrollGuardAfterResume60s",paused.isUserScrollingNow());
   UI control=new UI();control.scroll();control.uiHandler.until(System.wall+1400);
   out("scrollGuardWithoutPause1400ms",control.isUserScrollingNow());
   manual("retained",false,false);manual("destroyed",true,false);manual("disabled",false,true);
   stableKeep("ready",false,false);stableKeep("busy",true,false);stableKeep("destroyed",true,true);
   Clock old=new Clock(),fresh=new Clock();
   old.acceptAuthoritativeIssue("202612060325");old.acceptAuthoritativeIssue("202612060326");
   fresh.acceptAuthoritativeIssue("202612060326");
   TimeSourceR811.elapsed=10000;old.captureClockAnchorCP12(1000000);
   UI retained=new UI(),newUI=new UI();
   out("oldRevision",old.getClockRevision());out("newRevision",fresh.getClockRevision());
   out("initialAnchorAccepted",retained.acceptClockAnchorR76(old.clockAnchorCP12,10000));
   TimeSourceR811.elapsed=15000;fresh.captureClockAnchorCP12(1010000);
   out("retainedAccepts",retained.acceptClockAnchorR76(fresh.clockAnchorCP12,15000));
   out("newUIAccepts",newUI.acceptClockAnchorR76(fresh.clockAnchorCP12,15000));
   out("retainedDeadlineMono",retained.liveClockAnchorCP12.deadlineMonoMs);
   out("newDeadlineMono",newUI.liveClockAnchorCP12.deadlineMonoMs);
   out("lateOldAccepted",newUI.acceptClockAnchorR76(old.clockAnchorCP12,16000));
   Clock dead=new Clock();dead.start();dead.start();
   out("reportsRunning",dead.isRunning());out("rejectedAttempts",dead.posted);
   out("queued",dead.handler.q.size());
   Clock busy=new Clock();busy.handler=new Handler();System.wall=0;
   busy.start();busy.handler.until(12000);out("ticksUnder250msLoadIn12s",busy.ticks);
   out("nextWakeMs",busy.handler.q.get(busy.tickRunnable));
 }
}
"""

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    p.add_argument('--field',type=Path,required=True)
    args=p.parse_args()
    srcdir=args.source/'app/src/main/java/com/ethk3/novaonepro'
    src={k:read(srcdir/(k+'.java'),digest) for k,digest in SOURCES.items()}
    field=read_reports(args.field)
    row,sql=replay(src)
    code=re.sub(r'@(\w+):(\d+)-(\d+)@',lambda m:extract(src,m[1],int(m[2]),int(m[3])),JAVA)
    def run(path, mode):
        output=subprocess.run(['java',str(path),mode,*row],check=True,timeout=45,text=True,stdout=subprocess.PIPE)
        return {k:json.loads(v) for k,v in (s.split('=',1) for s in output.stdout.splitlines())}
    with tempfile.TemporaryDirectory() as d:
        path=Path(d)/'ClockProbe.java'
        path.write_text(code,encoding='utf-8')
        values=run(path,'same')
        restart=run(path,'restart')
    def take(keys):
        return {k:values.pop(k) for k in keys.split()}
    cl1=take('ticks historyDispatches pendingDelayMs dispatchIfNoFurtherTicker scrollGuardAfterResume60s scrollGuardWithoutPause1400ms')
    cl2=take(' '.join(k for k in values if re.match(r'(retained|destroyed|disabled|busy|ready)(AtClick|Assignments|ReconcileAt|FirstFrameKeepAt)$',k)))
    same=take('initialDeadlineMono replayDeadlineMono timeGuardRejects preCommitGuardRejects')
    verify(list(cl1.values())==[120,0,1500,1,True,False], 'CL01')
    verify(list(cl2.values())==[4,6,[0,6400],4,4,[0],4,4,[0],1800,9600,-1],'CL02')
    verify(list(values.values())==[2,1,True,False,True,65000,60000,True,True,1,0,10,12500],'CL03')
    verify(list(same.values())==[65000,65000,True,True] and list(restart.values())==[69000,False,False],'CL04')
    print(json.dumps(dict(evidence='baseline counterexamples only; host JVM and in-memory SQLite, not Android',
      field294=field,CL01=cl1,CL02=cl2,CL03=values,CL04=dict(sql=sql,sameJvm=same,newJvm=restart,
      fixture={'wallMs':1052000,'elapsedMs':66000,'wallAdjustmentMs':-4000}),sourceSHA256=SOURCES,fieldSHA256=FIELDS),
      ensure_ascii=False,indent=2))

if __name__=='__main__':
    main()
