package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.r952.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.util.*;
import static org.junit.Assert.*;

/** Isolated SDK 34 fixture. The server response is synthetic. No network, no
 * live provider credit. All times are observed from the running system. */
public final class CalendarUseR35Host {
    private static long count(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    public static long nowOrdinal(){
        return (System.currentTimeMillis()-StageClock.due("202001010001"))/60000L+1;
    }
    private static String issue(long n){return TargetIssueResolver.fromSequenceOrdinalSU1(n);}
    private static Models.Draw fresh(long n){
        Models.Draw d=new Models.Draw();
        d.issue=issue(n);d.openTime=StageClock.due(d.issue);
        for(int p=0;p<10;p++)d.numbers[p]=1+(int)((n+p)%10);
        return d;
    }
    public static int save(DbStore store,List<Models.Draw> input){
        int saved=0;
        for(int lo=0;lo<input.size();lo+=64){
            int end=Math.min(input.size(),lo+64);
            StringBuilder sb=new StringBuilder("{\"info\":\"success\",\"testSource\":\"R35_SYNTHETIC\",\"gameCode\":\"")
                    .append(AppConfig.LOTTERY_CODE).append("\",\"data\":[");
            for(int i=lo;i<end;i++){
                Models.Draw d=input.get(i);
                if(i>lo)sb.append(',');
                sb.append("{\"betNo\":\"").append(d.issue).append("\",\"openTime\":").append(d.openTime)
                        .append(",\"openNumber\":").append(Arrays.toString(d.numbers)).append('}');
            }
            String source=AppConfig.API_LINE_PRIMARY;
            String request=FetchLedgerR925.begin(store,"GET",BinanceGameContract.primary().endpoint());
            ApiClient.RawHttpResult r=new ApiClient.RawHttpResult();
            r.requestStartWallMs=r.headersWallMs=r.firstByteWallMs=r.bodyCompleteWallMs=r.finishedWallMs=System.currentTimeMillis();
            r.requestStartMonoMs=r.headersMonoMs=r.firstByteMonoMs=r.bodyCompleteMonoMs=r.finishedMonoMs=SystemClock.elapsedRealtime();
            r.bootId=IssueTimelineWriterR30.bootId();r.httpCode=200;r.ok=true;r.body=sb.append("]}").toString();
            FetchLedgerR925.complete(store,request,0,r);
            Models.ApiResult raw=new Models.ApiResult();
            raw.rawJson=r.body;raw.sourceLine=source;
            FetchLedgerR925.bindRawResultR82(raw,request);
            var parsed=ApiParser.parseHistory(raw.rawJson,source);
            assertTrue(parsed.errorMessage,parsed.success);
            FetchLedgerR925.bindParsedResultR82(raw,parsed);
            assertEquals(end-lo,parsed.history.size());
            for(int i=0;i<end-lo;i++){
                var a=input.get(lo+i);var b=parsed.history.get(i);
                assertEquals(a.issue,b.issue);assertEquals(a.openTime,b.openTime);
                assertArrayEquals(a.numbers,b.numbers);assertTrue(FetchLedgerR925.hasDrawBindingR82(b));
            }
            FetchLedgerR925.payload(store,request,source,parsed.latestDraw.issue,true,"R35_SYNTHETIC_NO_NETWORK");
            saved+=store.saveDraws(parsed.history);
            if(input.size()>1)R344B05CheckpointNativeTest.drainWriter(store);
        }
        return saved;
    }
    private static void await(long wall)throws InterruptedException{
        for(long left;(left=wall-System.currentTimeMillis())>0;)Thread.sleep(Math.min(1000L,left));
    }
    private static void predict(DbStore store,String target)throws Exception{
        var base=store.getLatestDraw();
        long start=StageClock.due(base.issue);
        AnalysisRequestStoreR36 requests=new AnalysisRequestStoreR36(store);
        var r=requests.ensurePending(base.issue,target,TargetIssueResolver.predrawDeadlineWallR20261008(base),
                "R35_ENGINEERING_SYNTHETIC_CALENDAR_NO_NETWORK");
        var submitted=AnalysisSingleFlightR36.shared().submit(r);
        assertTrue(submitted.startNow);var l=submitted.lease;assertNotNull(l);
        l.bindCurrentThread();
        try{
            r=requests.claim(r,l.ownerId,System.currentTimeMillis());
            assertNotNull(r);
            RuntimeEventHooksR926.started(store,r,l.ownerId);
            var h=VisibleHistoryR35.capture(store.readable(),target,R36AnalysisHistoryPolicyR364.MAX_FROZEN_HISTORY,r.cutoffR35());
            System.out.println("R35_CALENDAR depth="+h.depth+" gap="+h.gap+" reason="+h.reason+" elapsed="+(System.currentTimeMillis()-start));
            assertEquals(R36AnalysisHistoryPolicyR364.MAX_FROZEN_HISTORY,h.depth);
            var e=AnalysisInputEnvelopeR341.capture(store,h,r,l.ownerId);
            e.requireLiveDepth();
            r=requests.bindHistoryHash(r,e,l.ownerId);
            RuntimeEventHooksR926.frozen(store,r,e.input);
            System.out.println("R35_BOUND "+e.input.historyHash+" elapsed="+(System.currentTimeMillis()-start));
            var out=V51AutoFetchBridge.runR36(store,e.input,r,l);
            assertNotNull(out);
            System.out.println("R35_RESULT elapsed="+(System.currentTimeMillis()-start)+" runtime="
                    +(out.runtime==null?"missing":out.runtime.status)+" commit="+(out.commit==null?"missing":out.commit.status));
            assertNotNull(out.runtime);assertTrue(out.runtime.status,out.runtime.success);
            assertTrue(out.commit.status,out.commit.success);
            assertEquals(1200,out.runtime.actions.length);
            assertEquals("CANONICAL_COMMITTED",requests.status(target));
            var decision=CanonicalDecisionViewAdapterR36.read(store,target);
            assertEquals(target,decision.targetIssue);
            assertTrue(decision.position>=1&&decision.position<=10&&DecisionGateEngine.b12K3(decision.n1,decision.n2,decision.n3));
            assertTrue(out.commit.commitAt<=start+5000);
        }finally{AnalysisSingleFlightR36.shared().releaseAndTakeNext(l);}
    }
    public static String run(DbStore store,String predecessor)throws Exception{
        SQLiteDatabase db=store.readable();
        long previous=TargetIssueResolver.sequenceOrdinalSU1(store.getLatestDrawIssue());
        long n=predecessor==null?nowOrdinal()+1:previous;
        if(predecessor==null)while(StageClock.due(issue(n))-System.currentTimeMillis()<3000L)n++;
        else assertEquals(predecessor,issue(n));
        String target=issue(n+1);
        for(long k=previous+1;k<n;k++){
            await(StageClock.due(issue(k))+5L);
            assertEquals(1,save(store,Collections.singletonList(fresh(k))));
            var missed=SettlementCoordinatorR815.closeCurrentExactR906(store,store.getDrawByIssue(issue(k)),
                    SettlementCoordinatorR815.Reason.RECONCILER);
            assertEquals(missed.detail,0,missed.shadowSettledCount);
        }
        R344B05CheckpointNativeTest.drainWriter(store);
        long base=StageClock.due(issue(n));
        if(predecessor==null){
            System.out.println("R35_SCHEDULE target="+target+" waitMs="+(base-System.currentTimeMillis()));
            await(base+5L);
            assertEquals(1,save(store,Collections.singletonList(fresh(n))));
            System.out.println("R35_SAVED elapsed="+(System.currentTimeMillis()-base));
            predict(store,target);
        }else{
            // This next early call has already finished. Background updates
            // arriving afterwards cannot change it or earn early credit.
            assertEquals("CANONICAL_COMMITTED",new AnalysisRequestStoreR36(store).status(target));
        }
        String expected=predecessor==null?"r24_fit_use WHERE applied_issue='"+target+"'":
                "r24_dev_predraw p JOIN r24_dev_readback v ON v.stream=p.stream AND v.version=p.version"
                +" AND v.verified_at<=p.captured WHERE p.target='"+target+"' AND v.target='"+predecessor+"'";
        for(int i=0;i<24&&count(db,expected)<2;i++){
            try{
                var result=ResearchPredrawCaptureR923.captureTarget(store,target,ResearchPredrawCaptureR923.MAX_TOTAL_BUDGET_MS);
                System.out.println("R35_CAPTURE "+result.status+" cost="+result.costMs+" n="+result.algorithms);
            }catch(ResearchWorkBudgetR927.Yield|RuntimeResourceAuditR927.BudgetExceeded yielded){
                System.out.println("R35_CAPTURE RETRY "+yielded.getMessage()+" applied="
                        +count(db,expected));
            }
            if(System.currentTimeMillis()>=base+50000L)break;
            Thread.sleep(150L);
        }
        assertEquals(expected,2,count(db,expected));
        if(predecessor==null)assertEquals(2,count(db,"r24_fit_use u JOIN r958_frozen_predraw p ON p.target_issue=u.applied_issue"
                +" AND p.candidate_id=u.frozen AND p.record_hash=u.record_hash WHERE u.applied_issue='"+target+"'"));
        assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        if(predecessor==null){
            var absent=SettlementCoordinatorR815.closeCurrentExactR906(store,store.getDrawByIssue(issue(n)),
                    SettlementCoordinatorR815.Reason.RECONCILER);
            assertEquals(absent.detail,0,absent.shadowSettledCount);
        }
        await(StageClock.due(target)+5L);
        assertEquals(1,save(store,Collections.singletonList(fresh(n+1))));
        var close=SettlementCoordinatorR815.closeCurrentExactR906(store,store.getDrawByIssue(target),
                SettlementCoordinatorR815.Reason.AUTHORITATIVE_LATEST);
        assertEquals(close.detail,1,close.shadowSettledCount);
        if(predecessor==null)predict(store,issue(n+2));
        assertEquals(0,count(db,DbHelper.TABLE_REAL_TRADE_LEDGER));
        System.out.println("R35_OWNER_USE "+target+" synthetic=2 settledShadow=1 real=0");
        assertEquals(2,count(db,"r24_dev_predraw WHERE target='"+target+"' AND captured<deadline"));
        return target;
    }
}
