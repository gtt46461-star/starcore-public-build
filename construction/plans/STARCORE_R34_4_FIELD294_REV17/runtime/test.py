"""Host-only behavioral regression for two service paths. No live data, APK or network access."""
import argparse, json, re, subprocess, tempfile
from pathlib import Path

JAVA = r'''
package com.ethk3.novaonepro;
import java.util.*;
import com.ethk3.novaonepro.strategyv2.FetchBackoffR30;
class AppConfig {
@@CONSTANTS@@
 static String LOTTERY_CODE="Binance1-PK10";
 static class TianshuB01 {
  static int LATEST_BUDGET_PER_MINUTE=45, DATE_BUDGET_PER_MINUTE=4;
 }
}
class DatabaseCoordinator {static String GAME_CODE="Binance1-PK10";}
class KeyProvider {
 static String getApiKey(){return "";}
 static String redactReleaseDefault(String s){return s;}
 static char[] acquireKeyChars(){return new char[0];}
 static void releaseKeyChars(char[] a){}
}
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
 static long now;
 static long monoNowMs(){return now;}
 static class Skew {boolean excessive=false;long deltaMs=0;}
 static Skew detectSkew(){return new Skew();}
}
class Models {
 static class Draw {String issue="202612060425";long openTime;int[] numbers={1,2,3,4,5,6,7,8,9,10};boolean isValid(){return true;}}
 static class ApiResult {boolean ok; Draw latestDraw;}
}
class ApiClient {
@@ROUND@@
 ThreadLocal<LatestRoundR342> latestRoundR342=new ThreadLocal<>();
 String scenario;
 Models.ApiResult fetchLatest(String target,LatestRoundR342 testRound) {
    latestRoundR342.set(testRound);
    var transport=new ApiTransportGovernanceEngine();
    if (scenario.equals("BUDGET")) {
        transport=new ApiTransportGovernanceEngine(1,1,32,64);
        transport.execute(BinanceGameContract.RequestSpec.latest(1),
            url->new ApiTransportGovernanceEngine.HttpResponse(true,200,"{}","",2));
    }
    var result=transport.execute(BinanceGameContract.RequestSpec.latest(1),url->{
        testRound.attempts++;
        if (scenario.equals("EXPIRED")) TimeSourceR811.now=testRound.deadline;
        if (url.equals("P") && scenario.equals("429"))
             return new ApiTransportGovernanceEngine.HttpResponse(true,429,"{}","",2);
        if (url.equals("P") && scenario.equals("TIMEOUT"))
             return new ApiTransportGovernanceEngine.HttpResponse(false,0,"","timeout",2);
        if (url.equals("P") && scenario.equals("DIRTY"))
             return new ApiTransportGovernanceEngine.HttpResponse(true,200,"broken","",2);
        return new ApiTransportGovernanceEngine.HttpResponse(true,200,"{}","",2);
    },(src,body,time)->{
        var draw=new Models.Draw();
        draw.openTime=time-60500;
        if (src.equals("PRIMARY")&&scenario.equals("SKEW"))
            return ApiTransportGovernanceEngine.PayloadDecision.reject("CLOCK_SKEW_QUARANTINED","");
        if (src.equals("PRIMARY")&&scenario.equals("STALE"))draw.openTime=time-130000;
        if (src.equals("PRIMARY")&&scenario.equals("DIFFERENT_ISSUE"))draw.issue="202612060424";
        if (src.equals("PRIMARY")&&scenario.equals("CONFLICT")){draw.numbers[0]=2;draw.numbers[1]=1;}
        if (src.equals("BACKUP")&&scenario.equals("CURRENT")){draw.issue=target;draw.openTime=time-500;}
        var fresh=ProviderFreshnessGateR3611.evaluateLatestPollR75(draw,target,time);
        var decision=fresh.accepted?ApiTransportGovernanceEngine.PayloadDecision.accept()
            :ApiTransportGovernanceEngine.PayloadDecision.reject(fresh.code,fresh.compact());
        String issue=draw.issue,observedDrawHash=DrawHashR36.sha256V2(draw);
@@OBSERVE@@
        return decision;
    });
@@GOVERNED@@
    Models.ApiResult r=new Models.ApiResult(); r.ok=result.success;
    if (r.ok) {r.latestDraw=new Models.Draw();r.latestDraw.issue=target;}
    return r;
 }
}
public class RuntimeProbe17 {
@@POLL@@

 static class Queue implements ServiceLoopTicketR341.Queue {
  Runnable current;int posts;boolean reject;
  public boolean post(Runnable r,long delay){posts++; if(reject)return false;current=r;return true;}
  public void remove(Runnable r){if(current==r)current=null;}
 }
 static int readback, waiting, accepted;
 static FetchBackoffR30 FETCH_R30;
 static void round(String scenario) {
    var apiClient=new ApiClient();apiClient.scenario=scenario;
    String timedTarget=scenario.equals("NO_TARGET")?"":"202612060426",roundOutcome="",lastStatus="";
    var clocks=new HashMap<String,Object>();
    ApiClient.LatestRoundR342 round=new ApiClient.LatestRoundR342(TimeSourceR811.monoNowMs());
    if(!FETCH_R30.tryBegin())throw new IllegalStateException("single flight");
@@VARS@@
    try {
@@SERVICE@@
    try {
@@RETURN@@
        readback++;
        if (latestResult.ok)accepted++;
    } finally {
        if ("AWAITING_NEXT_ISSUE".equals(roundOutcome))waiting++;
    }
 }
 static int failures(String scenario) {
    FETCH_R30=new FetchBackoffR30(()->500000L);
    TimeSourceR811.now=10000L;
    readback=waiting=accepted=0;
    round(scenario);
    return FETCH_R30.consecutiveFailures();
 }
 static String ticketScenario(boolean reject) {
    long[] mono={10000L};int[] runs={0};Runnable work=()->runs[0]++;
    var t=new ServiceLoopTicketR341(()->mono[0]);t.reset(2);
    var q=new Queue();t.request(2,q,q,15000,true,work);
    Runnable old=q.current;
    mono[0]=26000;
    var grace=t.request(2,q,q,0,true,work);
    mono[0]=30000;
    q.reject=reject;
    var replaced=t.request(2,q,q,0,true,work);
    Runnable latest=q.current;
    mono[0]=40000;
    if(!reject)for(int i=0;i<50;i++)t.request(2,q,q,0,true,work);
    old.run();int first=runs[0];
    latest.run();int second=runs[0];
    t.reset(3);old.run();latest.run();
    var stale=t.request(2,q,q,0,true,work);
    return grace+"/"+replaced+"/"+q.posts+"/"+first+"/"+second+"/"+runs[0]+"/"+stale;
 }
 public static void main(String[] args) {
    FETCH_R30=new FetchBackoffR30(()->500000L);
    TimeSourceR811.now=10000L;
    List<Long> delays=new ArrayList<>();
    int offlineStreakR31=0;
    var fetchCadenceR31=new PollCadenceR31();fetchCadenceR31.beginSession(TimeSourceR811.now);
    for(int n=0;n<4;n++){
        fetchCadenceR31.wake(TimeSourceR811.now);
        round("WAIT");
@@DELAY@@
        delays.add(delay);TimeSourceR811.now+=delay;
    }
    System.out.println("wait "+waiting+"/"+accepted+"/"+readback+"/"+FETCH_R30.consecutiveFailures()+"/"+delays);
    for (String s:new String[]{"429","TIMEOUT","DIRTY","SKEW","STALE","DIFFERENT_ISSUE","CONFLICT","EXPIRED","BUDGET","NO_TARGET","CURRENT"})
        System.out.println(s+" "+failures(s)+"/"+waiting+"/"+accepted);
    System.out.println("overdue "+ticketScenario(false));
    System.out.println("rejected "+ticketScenario(true));
 }
}
'''
def extract(s,first,last):
    a=s.index(first)
    return s[a:s.index(last,a)]
def run(source):
    root=source/'app/src/main/java/com/ethk3/novaonepro'
    def java(key):return (root/(key+'.java')).read_text()
    client,service,config=map(java,['ApiClient','AutoFetchService','AppConfig'])
    consts=[]
    for name in 'API_LINE_PRIMARY API_LINE_BACKUP NUMBER_COUNT HTTP_CONNECT_TIMEOUT_MS HTTP_READ_TIMEOUT_MS SERVICE_STATUS_WAITING'.split():
        consts.append(re.search(r'public static final \w+ '+name+r'\s*=\s*[^;]+;',config).group(0))
    parts={
      'POLL':extract(service,'    public static final class PollCadenceR31','        synchronized void finishRoundR342')+extract(service,'        synchronized String overrunReasonR342()', '        private java.util.Map<String,Object> phaseSummaryR342()')+'}',
      'DELAY':extract(service,'        long backoffR30=FETCH_R30.consecutiveFailures()', '        fetchTicketR341.request(fetchGenerationR31, fetchHandler, delay, true, fetchLoop);').replace('android.os.SystemClock.elapsedRealtime()','TimeSourceR811.monoNowMs()'),
      'CONSTANTS':'\n'.join(consts),
      'ROUND':extract(client,'    static final class LatestRoundR342','    private volatile java.util.function.BooleanSupplier'),
      'OBSERVE':extract(client,'                FetchLedgerR925.payload(','                return decision;').split('\n',1)[1],
      'GOVERNED':extract(client[client.index('        ApiTransportGovernanceEngine.TransportResult result;'):],'        LatestRoundR342 round = latestRoundR342.get();','        if (result.success)'),
      'VARS':extract(service,'            Models.ApiResult latestResult = null;', '            if(!liveFetchGenerationR344(generationR31)){'),
      'SERVICE':extract(service,'                latestResult = apiClient.fetchLatest(timedTarget, round);','            if(!liveFetchGenerationR344(generationR31)){'),
      'RETURN':extract(service,'                countdownClock.markFetched(latestResult != null && latestResult.ok);','            // A slow database must not delay starting the HTTP request.').split('}',1)[1],
    }
    text=JAVA
    for k,v in parts.items():text=text.replace('@@'+k+'@@',v)
    with tempfile.TemporaryDirectory() as temp:
        t=Path(temp)
        for name in ('ApiTransportGovernanceEngine','ServiceLoopTicketR341','ProviderFreshnessGateR3611','DrawHashR36','V51ChecksumEngine','SafeLog','TargetIssueResolver','V50Enums','strategyv2/FetchBackoffR30','strategyv2/FailureDispositionR31'):
            (t/(Path(name).name+'.java')).write_text(java(name))
        (t/'RuntimeProbe17.java').write_text(text)
        (t/'Handler.java').write_text('package android.os; public class Handler{public boolean postDelayed(Runnable r,long delay){throw new AssertionError();} public void removeCallbacks(Runnable r){throw new AssertionError();}}')
        (t/'Log.java').write_text('package android.util; public class Log{public static final int DEBUG=1,INFO=2,WARN=3,ERROR=4;public static void println(int p,String t,String m){}}')
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',temp,*sorted(t.glob('*.java'))],check=True)
        out=subprocess.check_output(['java','-cp',temp,'com.ethk3.novaonepro.RuntimeProbe17'],text=True)
    actual=dict(row.split(' ',1) for row in out.strip().splitlines())
    expect={k:'1/0/0' for k in '429 TIMEOUT DIRTY SKEW STALE DIFFERENT_ISSUE CONFLICT EXPIRED BUDGET NO_TARGET'.split()}
    expect.update(wait='4/0/0/0/[1000, 1000, 1000, 1000]',CURRENT='0/0/1',
                  overdue='RETAINED/POSTED/2/0/1/1/STALE',rejected='RETAINED/REJECTED/2/1/1/1/STALE')
    print(json.dumps(dict(passed=actual==expect,actual=actual,wrong=[k for k in expect if actual.get(k)!=expect[k]]),sort_keys=True))
    return actual==expect
if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--source',type=Path,required=True)
    raise SystemExit(0 if run(p.parse_args().source) else 1)
