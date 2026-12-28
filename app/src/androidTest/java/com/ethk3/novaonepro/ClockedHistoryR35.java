package com.ethk3.novaonepro;

import android.database.Cursor;
import android.os.SystemClock;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import com.ethk3.novaonepro.strategyv2.IssueTimelineR30.EventRole;
import java.util.*;
import static org.junit.Assert.*;

/** Synthetic transport for isolated tests. No direct canonical inserts or clock overrides.
 * Wait for the real scheduled minute before presenting the last response to the parser. */
public final class ClockedHistoryR35 {
    private ClockedHistoryR35(){}
    public static long nextBase(long setupMs){
        long before = SystemClock.elapsedRealtime();
        int linked = PredrawLinkR35.prepare();
        System.out.println("R35_SYNTHETIC_LINK linked=" + linked + " ms=" + (SystemClock.elapsedRealtime()-before));
        long n=(System.currentTimeMillis()+setupMs-StageClock.due("202001010001"))/60000L+2;
        System.out.println("R35_SYNTHETIC_NEXT_BASE "+issue(n)+" due="+due(n)+" lead="+(due(n)-System.currentTimeMillis()));
        return n;
    }
    public static String issue(long n){return TargetIssueResolver.fromSequenceOrdinalSU1(n);}
    public static long due(long n){return StageClock.due(issue(n));}
    static Models.Draw segment(DbStore store,long seed)throws Exception{
        long tick=ClockedHistoryR35.nextBase(125000);
        String base=issue(tick);
        assertTrue(store.getLatestDraw().issue.compareTo(ClockedHistoryR35.issue(tick-239))<0);
        var prior=new java.util.ArrayList<Models.Draw>();
        var rng=new java.util.Random(seed);
        for(long k=tick-239;k<tick;k++){
            var row=OriginalGateR24AndroidTest.outcome(ClockedHistoryR35.issue(k),ClockedHistoryR35.due(k));
            for(int i=9;i>0;i--){
                int j=rng.nextInt(i+1),a=row.numbers[j];row.numbers[j]=row.numbers[i];row.numbers[i]=a;
            }
            prior.add(row);
        }
        // Bulk catch-up is never stamped with a future receipt. Publish the
        // following two rows separately, each on its real minute, and keep
        // slow or failed setup visible rather than shifting the base.
        long due=ClockedHistoryR35.due(tick);
        ClockedHistoryR35.await(ClockedHistoryR35.due(tick-2));
        assertEquals(238,ClockedHistoryR35.save(store,prior.subList(0,238)));
        System.out.println("R35_HISTORY_BULK count=238 offset="+(System.currentTimeMillis()-due));
        ClockedHistoryR35.await(ClockedHistoryR35.due(tick-1));
        assertEquals(1,ClockedHistoryR35.saveOpening(store,prior.get(238)));
        R344B05CheckpointNativeTest.drainWriter(store);
        System.out.println("R35_HISTORY_PRIOR count=239 offset="+(System.currentTimeMillis()-due));
        ClockedHistoryR35.await(due);
        var d=OriginalGateR24AndroidTest.outcome(base,ClockedHistoryR35.due(tick));
        assertEquals(1,ClockedHistoryR35.saveOpening(store,d));
        var latest=store.getLatestDraw();
        System.out.println("R35_HISTORY_BASE count=240 offset="+(System.currentTimeMillis()-due));
        assertEquals(base,latest.issue);
        return latest;
    }
    // Each call declares its transport intent before begin(), as AutoFetchService does.
    // A one-row history response is still BACKFILL. Never reclassify an existing receipt.
    public static int save(DbStore store,List<Models.Draw> input){
        return save(store,input,EventRole.BACKFILL);
    }
    public static int saveOpening(DbStore store,Models.Draw draw){
        assertTrue(draw.openTime>0L);
        assertEquals(StageClock.due(draw.issue),draw.openTime);
        assertTrue("no future synthetic source",System.currentTimeMillis()>=draw.openTime);
        return save(store,Collections.singletonList(draw),EventRole.LIVE);
    }
    private static int save(DbStore store,List<Models.Draw> input,EventRole role){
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
            String request;
            var previous=IssueTimelineWriterR30.requestRole();
            try(var scope=IssueTimelineWriterR30.requestScope(role)){
                assertEquals("nested role mismatch",role,IssueTimelineWriterR30.requestRole());
                request=FetchLedgerR925.begin(store,"GET",BinanceGameContract.primary().endpoint());
            }
            assertEquals(previous,IssueTimelineWriterR30.requestRole());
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
            try(Cursor receipt=store.readable().rawQuery("SELECT status,payload_hash,first_available_at,received_at,request_role FROM "
                    +SchemaRevisionR925.TABLE_FETCH_LEDGER+" WHERE request_id=?",new String[]{request})){
                assertTrue(receipt.moveToFirst());
                assertEquals("HTTP_PAYLOAD_ACCEPTED",receipt.getString(0));
                assertEquals(V51ChecksumEngine.sha256(r.body),receipt.getString(1));
                assertTrue(receipt.getLong(2)>0);
                assertTrue(receipt.getLong(3)>=receipt.getLong(2));
                assertEquals("committed transport intent",role.name(),receipt.getString(4));
                System.out.println("R35_SYNTHETIC_RECEIPT rows="+(end-lo)+" issue="+parsed.latestDraw.issue+" role="+receipt.getString(4));
                assertFalse(receipt.moveToNext());
            }
            if(input.size()>1)R344B05CheckpointNativeTest.drainWriter(store);
        }
        return saved;
    }
    public static void await(long wall)throws InterruptedException{
        for(long left;(left=wall-System.currentTimeMillis())>0;)Thread.sleep(Math.min(1000L,left));
    }
    // Read the original rows, after COMMIT, without asking the writer to fill any gaps.
    static void requireAck(DbStore store,AnalysisSingleFlightR36.Request request,
                           V51RuntimeOrchestrator.OutcomeR36 owner){
        var commit=owner.commit;
        String target=request.targetIssue;
        long planned=StageClock.due(request.baseIssue);
        assertTrue(commit.success);
        assertEquals(CanonicalAckR35.DURABLE,commit.status);
        assertEquals(target,commit.targetIssue);
        assertFalse(store.readable().inTransaction());
        try(Cursor c=store.readable().rawQuery(
                "SELECT b.base,b.planned,b.depth,b.received,b.frozen_at,b.cutoff,b.deadline,b.history_hash,"
                +"i.authorization,i.decision,i.bundle,i.snapshot,i.canonical,i.body_at,"
                +"a.end_wall,a.returned,a.read_at,a.status,a.read_mono<=i.stop_mono,"
                +"x.status,x.operation,o.pre_draw_frozen,b.request_hash,b.generation FROM "
                +AnalysisSealR35.TABLE+" b JOIN "+CanonicalAckR35.INTENT+" i ON b.target=i.target AND i.boot=b.boot "
                +"JOIN "+CanonicalAckR35.ACK+" a ON a.target=i.target AND a.canonical=i.canonical AND a.boot=i.boot "
                +"JOIN "+DbHelper.TABLE_B03_TRANSACTION_AUDIT+" x ON x.idempotency_key=i.tx_key AND x.transaction_hash=i.tx_hash "
                +"JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=i.target AND o.record_hash=i.canonical "
                +"AND o.history_hash=b.history_hash AND o.authorization_hash=i.authorization AND o.decision_action=i.decision "
                +"AND o.snapshot_hash=i.snapshot AND o.bundle_hash=i.bundle WHERE b.target=?",new String[]{target})){
            assertTrue("no complete chain for "+target,c.moveToFirst());
            assertEquals(request.baseIssue,c.getString(0));assertEquals(planned,c.getLong(1));
            assertTrue(c.getInt(2)>=24&&c.getInt(2)<=240);
            assertTrue(c.getLong(3)>=planned&&c.getLong(3)<c.getLong(4)&&c.getLong(4)<=c.getLong(5));
            assertEquals(request.cutoffR35(),c.getLong(5));assertTrue(c.getLong(5)<=planned+4000);
            assertEquals(request.earlyEndR35(),c.getLong(6));assertTrue(c.getLong(6)<=planned+5000);
            assertEquals(request.historyHash,c.getString(7));
            assertEquals(owner.runtime.authorized.authorizationHash,c.getString(8));
            assertEquals(owner.runtime.authorized.action.name(),c.getString(9));
            assertEquals(commit.bundleHash,c.getString(10));assertEquals(commit.snapshotHash,c.getString(11));
            assertEquals(commit.canonicalHash,c.getString(12));
            for(int i=13;i<16;i++)assertTrue(c.getLong(i)<=c.getLong(i+1));
            assertEquals(commit.commitAt,c.getLong(16));assertTrue(c.getLong(16)<=c.getLong(6));
            assertEquals(CanonicalAckR35.DURABLE,c.getString(17));assertEquals(1,c.getInt(18));
            assertEquals("COMMITTED",c.getString(19));assertEquals("R36_CANONICAL",c.getString(20));
            assertEquals(1,c.getInt(21));assertEquals(request.requestHash,c.getString(22));
            assertEquals(request.generation,c.getLong(23));
            System.out.println("R35_OWNER_VERIFIED "+target+" decision="+c.getString(9)+" depth="+c.getInt(2)
                    +" frozenMs="+(c.getLong(4)-planned)+" durableMs="+(c.getLong(16)-planned));
            assertFalse(c.moveToNext());
        }
    }
    static void trace(DbStore store,String target){
        try(Cursor c=store.readable().rawQuery("SELECT started_at,elapsed_ms,status,lock_wait_ms,db_body_max_ms,stage_samples FROM "
                +RuntimeResourceAuditR927.TABLE+" WHERE target_issue=? ORDER BY started_at DESC LIMIT 1",new String[]{target})){
            if(c.moveToFirst()){
                long from=StageClock.due(target)-60000L;
                System.out.println("R35_OWNER_TIMING "+target+" started="+(c.getLong(0)-from)+" elapsed="+c.getLong(1)
                        +" status="+c.getString(2)+" locked="+c.getLong(3)+" dbPeak="+c.getLong(4));
                System.out.println("R35_STAGES "+c.getString(5));
            }
        }
        System.out.println("R35_AFTER_OWNER "+target+" at="+(System.currentTimeMillis()-StageClock.due(target)+60000L)
                +" trades="+R30DecisionChainAndroidTest.count(store.readable(),"SELECT count(*) FROM trades WHERE target_issue='"+target+"'"));
    }
    static AnalysisInputEnvelopeR341 freeze(DbStore store,AnalysisSingleFlightR36.Request request,
                                            AnalysisSingleFlightR36.Lease lease,int minimum)throws Exception{
        RuntimeEventHooksR926.started(store,request,lease.ownerId);
        var h=VisibleHistoryR35.capture(store.readable(),request.targetIssue,
                R36AnalysisHistoryPolicyR364.MAX_FROZEN_HISTORY,request.cutoffR35());
        long start=StageClock.due(request.baseIssue);
        String note="R35_OWNER_INPUT depth="+h.depth+" reason="+h.reason+" elapsed="+(System.currentTimeMillis()-start);
        System.out.println(note);
        assertTrue(note,h.depth>=minimum);
        var envelope=AnalysisInputEnvelopeR341.capture(store,h,request,lease.ownerId);
        envelope.requireLiveDepth();
        return envelope;
    }
    static AnalysisSingleFlightR36.Request bind(DbStore store,AnalysisRequestStoreR36 requests,
            AnalysisSingleFlightR36.Request request,AnalysisInputEnvelopeR341 e,
            AnalysisSingleFlightR36.Lease lease)throws Exception{
        var r=requests.bindHistoryHash(request,e,lease.ownerId);
        RuntimeEventHooksR926.frozen(store,r,e.input);
        lease.token.beginPhaseR31(AnalysisSingleFlightR36.PhaseR31.INFER,3000L);
        return r;
    }
}
