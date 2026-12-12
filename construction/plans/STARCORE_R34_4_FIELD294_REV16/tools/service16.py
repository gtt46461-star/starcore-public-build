"""Offline probes. No transport, credentials, APK or real DB. Only aggregate outputs."""
import argparse,json,hashlib,subprocess,tempfile
from pathlib import Path
def check(x,msg):
    if not x:raise ValueError(msg)
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def main(src,field):
    j=src/'app/src/main/java/com/ethk3/novaonepro'
    sources={}
    for k in ('ServiceLoopTicketR341','AutoFetchService','TimeSourceR811','ApiClient','ApiTransportGovernanceEngine','strategyv2/FetchBackoffR30','BusinessReconcilerR36','SettlementCoreTruthR909','BootReceiver','AppConfig','MainActivity','ProviderFreshnessGateR3611','TargetIssueResolver','V50Enums'):
        sources[k]=j/(k+'.java')
    sources['R344B04RealtimeNativeTest']=src/'app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java'
    check({k:digest(v) for k,v in sources.items()}==LOCK,'source revision')
    r=field/'runtime-observation-fetchCadenceR31.txt'
    check(digest(r)=='5dfcc47996252d63b34472e84d23865fd1949ecfc2585688f57fe94bfc18e22a','report')
    x=json.loads(r.read_bytes());rows=x['recentRoundClocks']
    a=rows[16];b=rows[17]
    check(a['wakeSequence']==17 and a['transportReason']=='AWAITING_NEXT_ISSUE' and a['transportOutcome']=='BUSINESS_FAILURE','trace')
    historical=dict(wakes=x['wakes'],missed=x['missed_tick'],slots=x['targetSlots'],http429=sum(v['http429Count'] for v in rows),round17=dict(
       codes=[p['httpCode'] for p in a['httpAttempts']],reason=a['transportReason'],result=a['outcome'],transport=a['transportOutcome'],
       ms=a['finishedMono']-a['wakeMono'],nextWakeAfterFinishMs=b['wakeMono']-a['finishedMono']),
       otherIngestFailures=sum(v.get('failureStage')=='INGEST_AND_DURABLE_READBACK' for v in rows))
    def lines(k,a,b):return '\n'.join(sources[k].read_text().splitlines()[a-1:b])+'\n'
    def svc(a,b):return lines('AutoFetchService',a,b)
    def conf(a,b):return lines('AppConfig',a,b)
    generated=JAVA.replace('@@CFG@@',conf(6052,6055)).replace('@@CODES@@',conf(2173,2174)).replace('@@WAIT@@',svc(3151,3151)).replace('@@DELAY@@',svc(3078,3081))
    generated=generated.replace('@@POLL@@',svc(651,688-1)+' synchronized String overrunReasonR342(){return longestPhase;} }')
    generated=generated.replace('@@REPORT@@',svc(3925,3929).strip().rstrip(',')).replace('@@EMIT@@',svc(3913,3915))
    generated=generated.replace('@@QUEUE@@',svc(1969,1986)).replace('@@REPLAY@@',svc(1899,1914)).replace('@@READY@@',svc(1838,1850))
    with tempfile.TemporaryDirectory() as tmp:
        t=Path(tmp)
        for key in ['ServiceLoopTicketR341','ApiTransportGovernanceEngine','strategyv2/FetchBackoffR30','BusinessReconcilerR36','SettlementCoreTruthR909','ProviderFreshnessGateR3611','TargetIssueResolver','V50Enums']:
            (t/sources[key].name).write_bytes(sources[key].read_bytes())
        (t/'ServiceProbe.java').write_text(generated)
        (t/'SystemClock.java').write_text('package android.os; public class SystemClock {public static long value;public static long elapsedRealtime(){return value;}}')
        (t/'Handler.java').write_text('package android.os; public class Handler{public boolean postDelayed(Runnable r,long delay){throw new AssertionError();} public void removeCallbacks(Runnable r){throw new AssertionError();}}')
        (t/'FailureDispositionR31.java').write_text('package com.ethk3.novaonepro.strategyv2; public class FailureDispositionR31{public enum Disposition{RETRY_LATER}public static class Decision{public Disposition disposition;}public static Decision classify(Throwable t){throw new AssertionError();}}')
        subprocess.run(['javac','-encoding','UTF-8','-d',tmp,*sorted(t.glob('*.java'))],check=True)
        out=subprocess.check_output(['java','-cp',tmp,'com.ethk3.novaonepro.ServiceProbe']).decode().strip().splitlines()
    results={}
    for row in out:
        key,value=row.split(' ',1);results[key]=json.loads(value)
    check(len(results)==5 and results['SV04'][0]==60 and results['SV05'][-1]==2,'probe')
    return dict(scope='294_AGGREGATES_AND_296_HOST_BRANCHES_ONLY',sourceCount=len(LOCK),observed294=historical,controlled=results)
JAVA=r'''
package com.ethk3.novaonepro;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.FetchBackoffR30;
class AppConfig {
@@CODES@@
 static String LOTTERY_CODE="Binance1-PK10", ACTION_SERVICE_START="start",ACTION_SERVICE_STOP="stop",PACKAGE_NAME="local-test";
 static class TianshuB01 {
@@CFG@@
 }
}
class DatabaseCoordinator {static String GAME_CODE="Binance1-PK10";}
class KeyProvider { static String getApiKey(){return "";} }
class V51ChecksumEngine {static String sha256(String body){return "fixture";}}
class SafeLog {static String sanitize(String text){return text;}}
class BinanceGameContract {
 enum RequestKind {LATEST}
 static class RequestSpec {
  RequestKind kind=RequestKind.LATEST;String requestId="local";
  boolean valid(){return true;}String canonical(){return requestId;}
  static RequestSpec latest(int n){return new RequestSpec();}
 }
 static class EndpointContract {boolean primary;String id;EndpointContract(boolean p){primary=p;id=p?"P":"B";}}
 static EndpointContract primary(){return new EndpointContract(true);}
 static EndpointContract backup(){return new EndpointContract(false);}
 static String buildUrl(EndpointContract e,RequestSpec r,String ignored){return e.id;}
}
class TimeSourceR811{
 static long monoNowMs(){return android.os.SystemClock.elapsedRealtime();}
 static class Skew {boolean excessive=false;long deltaMs=0;}
 static Skew detectSkew(){return new Skew();}
}
class Models{
 static class Draw{String issue="202612060425";long openTime;int[] numbers={1,2,3,4,5,6,7,8,9,10};boolean isValid(){return true;}}
}
class DbStore {void trySetTelemetryStatesR77(Map<String,String> p){}}
class CanonicalObservationWriterR36 {static boolean hasCanonical(DbStore db,String t){return false;}}
class RealtimePressureGateR811 {static void pulseLiveRequest(){}}
class AnalysisSingleFlightR36 {static class Request{long deadlineMonoAt;}}
class AnalysisRequestStoreR36{
 AnalysisRequestStoreR36(DbStore db){}
 AnalysisSingleFlightR36.Request ensurePending(String b,String t,long deadline,String r){throw new AssertionError("expired");}
}
class SettlementTaskStoreR36{
 static String COMPLETED="COMPLETED",NO_PREDRAW_CANONICAL_TERMINAL="NO_PREDRAW_CANONICAL_TERMINAL",FAILED_TERMINAL="FAILED_TERMINAL",INVALID_DRAW_TERMINAL="INVALID_DRAW_TERMINAL";
 static class Terminal{String status=COMPLETED,terminalCode="",error="";}
 static Terminal current=new Terminal();
 static Terminal terminal(DbStore db,String t){return current;}
 static boolean handoffCurrentExactR914(DbStore db,Models.Draw d){return true;}
}
class Handler{boolean accepted;Runnable pending;boolean post(Runnable r){if(accepted)pending=r;return accepted;}}
class Intent{String action;Intent(Object o,Class<?> c){}void setAction(String a){action=a;}void setPackage(String p){}}
class StartupStageJournalR341{enum Outcome{VERIFIED}}
class Journal{boolean verified;void end(String token,StartupStageJournalR341.Outcome e,String s,long t){verified=e==StartupStageJournalR341.Outcome.VERIFIED;}}
class BootReceiver{static void scheduleAllRecovery(Object c,String s){}static void cancelAllRecovery(Object c,String s){}}
class AutoFetchService{
 boolean runtimeInitialized,runtimeInitializationCancelled,userRequestedStopV5;
 String pendingStartAction,serviceToken="s",delivered;int pendingStartId,START_STICKY=1;
 Handler runtimeGuardHandler=new Handler(),startupInitHandler=new Handler();Journal startup=new Journal();
 AutoFetchService heartbeatStateV8(){return this;}void writeHeartbeat(String s){}void renewRuntimeLease(String s){}void markBusinessStage(String s,String a){}
 String safe(String s){return s;}Object getApplicationContext(){return this;}boolean isUserEnabled(){return true;}void stopSelf(){}void ensureRuntimeInitializationR32(){}
 void onStartCommand(Intent i,int flags,int id){delivered=i.action;}
 int defer(String action,int startId){
@@QUEUE@@
 return 0;}
@@REPLAY@@
 void ready(){runtimeInitialized=true;
@@READY@@
 }
}
public class ServiceProbe{
@@POLL@@
 static int broadcasts=0;
 static void broadcastSettlementUpdated(){broadcasts++;}
 static String report(BusinessReconcilerR36.ReconcileResult r){
@@EMIT@@
 return @@REPORT@@;
 }
 static class Queue implements ServiceLoopTicketR341.Queue{
  Runnable pending;int posts;long delay;
  public boolean post(Runnable r,long d){pending=r;posts++;delay=d;return true;}
  public void remove(Runnable r){if(pending==r)pending=null;}
 }
 static class Response{boolean ok;Models.Draw latestDraw;}
 public static void main(String[] args){
    var transport=new ApiTransportGovernanceEngine();
    var FETCH_R30=new FetchBackoffR30(()->500000L);
    var fetchCadenceR31=new PollCadenceR31();int offlineStreakR31=0;
    long clock=10000L;fetchCadenceR31.beginSession(clock);
    List<Long> waits=new ArrayList<>();int[] attempts={0};Models.Draw old=new Models.Draw();
    for(int n=0;n<4;n++){
      fetchCadenceR31.wake(clock);
      if(!FETCH_R30.tryBegin())throw new AssertionError();
      var result=transport.execute(BinanceGameContract.RequestSpec.latest(1),
        url->{attempts[0]++;return new ApiTransportGovernanceEngine.HttpResponse(true,200,"{}","",2);},
        (src,body,time)->{
          old.openTime=time-60500L;
          var d=ProviderFreshnessGateR3611.evaluateLatestPollR75(old,"202612060426",time);
          if(!d.code.equals("AWAITING_NEXT_ISSUE"))throw new AssertionError(d.code);
          return ApiTransportGovernanceEngine.PayloadDecision.reject(d.code,d.compact());
        });
      if(result.success||result.attempts!=2||!result.outcome.name().equals("BUSINESS_FAILURE"))throw new AssertionError();
      Response latestResult=new Response();latestResult.ok=result.success;
@@WAIT@@
      android.os.SystemClock.value=clock+10;
@@DELAY@@
      waits.add(delay);clock+=10+delay;
    }
    System.out.println("SV01 ["+attempts[0]+","+FETCH_R30.consecutiveFailures()+","+waits+"]");
    long[] mono={10000};int[] runs={0};
    var ticket=new ServiceLoopTicketR341(()->mono[0]); ticket.reset(2);
    var queue=new Queue();Runnable work=()->runs[0]++;
    ticket.request(2,queue,queue,15000,true,work);Runnable previous=queue.pending;
    mono[0]+=20000;
    var result=ticket.request(2,queue,queue,0,true,work);
    int posts=queue.posts;long delay=queue.delay;
    ticket.reset(3);previous.run();int stale=runs[0];
    ticket.request(3,queue,queue,0,true,work);queue.pending.run();
    System.out.println("SV02 [\""+result+"\","+posts+","+delay+","+stale+","+runs[0]+"]");
    AutoFetchService service=new AutoFetchService();
    service.defer("full",1);service.defer("start",2);service.ready();
    boolean verified=service.startup.verified;boolean delivered=service.delivered!=null;
    AutoFetchService second=new AutoFetchService();second.runtimeGuardHandler.accepted=true;
    second.defer("full",1);second.defer("start",2);second.ready();second.runtimeGuardHandler.pending.run();
    System.out.println("SV03 ["+verified+","+delivered+",\""+second.delivered+"\","+second.pendingStartId+"]");
    DbStore store=new DbStore();var reconciler=new BusinessReconcilerR36();old.openTime=System.currentTimeMillis()-90000L;
    if(!ProviderFreshnessGateR3611.evaluate(old,"202612060426",System.currentTimeMillis()).accepted)
       throw new AssertionError("reconciliation input not fresh");
    for(int n=0;n<60;n++)report(reconciler.reconcile(store,old,"previous",r->{throw new AssertionError();}));
    SettlementTaskStoreR36.current.status=SettlementTaskStoreR36.NO_PREDRAW_CANONICAL_TERMINAL;
    var missing=reconciler.reconcile(store,old,"previous",r->{throw new AssertionError();});
    String mark=report(missing);
    System.out.println("SV04 ["+broadcasts+","+missing.canonicalReady+",\""+missing.status.split("[|]")[0]+"\",\""+mark+"\"]");
    var bucket=new ApiTransportGovernanceEngine.TokenBucket(AppConfig.TianshuB01.LATEST_BUDGET_PER_MINUTE);
    long t=System.nanoTime()/1000000L+1000;int ok=0,firstDenied=-1,firstMinute=0,tail=0;
    for(int i=0;i<3600;i++){
      if(bucket.tryAcquire(t+i*1000L)){ok++;if(i<60)firstMinute++;if(i>=3540)tail++;}
      else if(firstDenied==-1)firstDenied=i;
    }
    System.out.println("SV05 ["+firstMinute+","+firstDenied+","+ok+","+tail+","+attempts[0]/4+"]");
 }
}
'''
LOCK={'ServiceLoopTicketR341': 'db0ba48ac819cdb35f537d96e3c32e8c17660e24f98fa7e2a3b07210abe5dd2e', 'AutoFetchService': '3d9b97fd2fedae1c25b7053230479a9ee02ada0236d051f7e5af26ef1a412056', 'TimeSourceR811': '615dd9472db61c758b4b7c60461c64f6ac54efa9ea184074b392876176d074fe', 'ApiClient': '56493e7154d6e735673ef5eef85620d1c4c0f5418f236982469dbf2f5a38ef1a', 'ApiTransportGovernanceEngine': '2e4467b09f0d59adb465dd4c41e5790b76a8dda9a8c1ee6eec8ef9b97697cd52', 'strategyv2/FetchBackoffR30': 'afeca954fe4a40bbcba05ffcd0a9624636cf7580c84eda771070850916b0cdfd', 'BusinessReconcilerR36': '4991a0ac8f4161a51b27ce248c63aefad87b4de41043c489125bfa0e2b4d444c', 'SettlementCoreTruthR909': '1166fe951f8b4d7baa2fddc7dcff82644706a26a921c2ec3beaf20a8548fd9d2', 'BootReceiver': '9fa0d80ecded9aeaeb378237e64dd95195f7c55a43c22202e0a8228a1032ec02', 'AppConfig': '76600928570ce1dfb2425304202af3ae7b6d6045f4519c3b0ef0df76472b31e9', 'MainActivity': '15dd90d7c622958a9d91f65cfa49420e2e7a984dcfe8917026f9a6d6db298cbb', 'ProviderFreshnessGateR3611': 'b2b1b7114c4d54249404d59213ba14bb07b42291ac50ea38601844aa957ef6e7', 'TargetIssueResolver': '67c771616b09a6ca7a6e0af6191dc8f91b6a7c42e163466212a6b776565f7837', 'V50Enums': '19d66006b6aed1526565da938a69c246b27199a4333e92f5f4c1cee39d1a5951', 'R344B04RealtimeNativeTest': 'a4dd20e4b60b666cb21087767e574c5e1bbdf312c7d212486c5f89b41e91308e'}
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    for k in ['source','field']:parser.add_argument('--'+k,required=True,type=Path)
    a=parser.parse_args();print(json.dumps(main(a.source,a.field),sort_keys=True,indent=2))
