package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static org.junit.Assert.*;

/** Controlled writer inputs. These are not observations of natural quality. */
@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public final class RankedResultR24AndroidTest {
    static final String ID=StatsR27.sha256("rank-scope");
    static final long AT=1764400000000L;
    static String issue(int i){return String.format(Locale.ROOT,"202611%02d%04d",25+i/1440,i%1440+1);}
    static long ordinal(int i){return TargetIssueResolver.sequenceOrdinalSU1(issue(i));}
    static void fixture(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:QualificationInboxR29.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,"+
                "n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER,open_time INTEGER,first_seen_at INTEGER)");
        db.execSQL("INSERT INTO r27_live_shadow(policy_hash,spec_json,temperature,bias,global_index,status,reason,promoted_at,updated_at)"+
                " VALUES(?,'{}',1.0,?,1,'ACTIVE_REPAIR1','fixture',1,1)",new Object[]{ID,new byte[80]});
    }
    static void seed(SQLiteDatabase db,int i,boolean acted,int hit){
        String key=issue(i);long ord=ordinal(i);
        double[] p={.1,.2,.05,.05,.05,.05,.35,.05,.05,.05};
        db.execSQL("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,?,?)",
                new Object[]{ID,ord,key,1,StoreR27.pack(p),1,2,7,acted?1:0,AT-6000,AT,hit,hit<0?0:AT+300});
        db.execSQL("INSERT INTO draws VALUES(?,0,2,1,3,4,5,6,7,8,9,10,?,?)",new Object[]{key,AT,AT+200});
    }
    static void commit(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,boolean commit)throws Exception{
        db.beginTransaction();
        try{
            if(b.before!=null)assertEquals(Integer.valueOf(0),b.before.call(db));
            for(ResearchWriteQueueR27.Op o:b.ops)db.execSQL(o.sql,o.args);
            if(b.after!=null)assertEquals(Integer.valueOf(0),b.after.call(db));
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static long count(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    static RankingLedgerR24.Stats read(SQLiteDatabase db){
        return new RankingLedgerR24(db,System.currentTimeMillis(),null,false).policy(ID);
    }
    static Map<String,Object> publish(SQLiteDatabase db)throws Exception{
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        new RankingLedgerR24(db,System.currentTimeMillis(),null,true).publish(b);
        commit(db,b,true);
        return ReportDataR27.ranking(db,new CancellationSignal());
    }
    @Test public void originalWriterAndReport()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            assertEquals("INSUFFICIENT",publish(db).get("status"));
            seed(db,1,true,-1);seed(db,2,false,-1);
            assertEquals(2,read(db).pending);
            RankingLedgerR24 mixed=new RankingLedgerR24(db,System.currentTimeMillis(),null,false);
            mixed.policy(ID);
            db.execSQL("UPDATE draws SET dirty=0");
            assertThrows(IllegalStateException.class,mixed::capture);
            long[] n={0};
            ResearchWriteQueueR27.Batch b=LiveShadowsR27.settleOutcomeChunksR31(db,ordinal(1),n,12).get(0);
            assertEquals(1,n[0]);assertNotNull(QualificationInboxR29.preparedInputR31(b));
            commit(db,b,false);
            assertEquals(0,read(db).all.n);
            String receipts="SELECT count(*) FROM r27_chart_cache WHERE panel_id LIKE 'r24-rank-result/%'";
            assertEquals(0,count(db,receipts));
            commit(db,b,true);
            assertEquals(1,count(db,receipts));
            assertTrue(LiveShadowsR27.settleOutcomeChunksR31(db,ordinal(1),n,12).isEmpty());
            RankingLedgerR24.Stats s=read(db);
            assertEquals(1,s.all.n);assertEquals(1,s.pending);assertEquals(1,s.acted.n);
            assertArrayEquals(new long[]{0,1,0},s.all.rank);
            assertNull(s.report().get("formal"));
            Map<String,Object> report=publish(db);
            assertEquals(report.toString(),true,report.get("cacheMatchesSnapshot"));
            Map<String,Object> original=ChartCacheR27.ranking(db);
            assertEquals(original,report.get("snapshot"));
            db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{issue(1)});
            assertEquals(original,ChartCacheR27.ranking(db));
            assertEquals(true,ReportDataR27.ranking(db,null).get("cacheMatchesSnapshot"));
            db.execSQL("INSERT INTO draws VALUES(?,0,7,1,3,4,5,6,2,8,9,10,?,?)",new Object[]{issue(1),AT,AT+200});
            assertEquals(0,read(db).all.n);
            assertEquals(false,ReportDataR27.ranking(db,null).get("cacheMatchesSnapshot"));
            publish(db);
            db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{issue(1)});
            assertEquals(0,read(db).all.n);
            db.execSQL("DROP TABLE draws");
            Map<String,Object> failed=publish(db);
            assertEquals("SOURCE_MISSING",failed.get("cacheRead"));
            assertNotNull(failed.get("lastValidCacheAt"));assertNull(failed.get("snapshot"));
            assertFalse((Boolean)failed.get("cacheMatchesSnapshot"));
        }
    }

    @Test public void latestSelectionCannotFallBack(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            PolicySpecR27 spec=new IdeaI04CrossPositionR27().generate(new StatsR27.SplitMix(87),new IdeaFamilyR27.Context());
            String hash=spec.policyHash();
            db.execSQL("UPDATE r27_live_shadow SET base_policy=?,spec_json=?",new Object[]{hash,spec.fullJson()});
            String sql="INSERT INTO r27_replay_score VALUES(?,?,?,100,?,?,0,0,0,0,0,0,0,0,?)";
            db.execSQL(sql,new Object[]{hash,"old","H_SELECT",100,100,10});
            db.execSQL(sql,new Object[]{hash,"old","H_HOLDOUT",100,97,10});
            db.execSQL(sql,new Object[]{hash,"new","H_SELECT",0,0,20});
            Map<String,Object> m=ChartCacheR27.threeScores(db);
            Map<?,?> r=(Map<?,?>)((List<?>)m.get("points")).get(0);
            assertNull(r.get("open"));assertNull(r.get("expected"));assertNull(r.get("value"));
            assertTrue(String.valueOf(r.get("details")).contains("无动作 / N=0"));
            db.execSQL(sql,new Object[]{hash,"new","H_HOLDOUT",40,12,21});
            m=ChartCacheR27.threeScores(db);
            r=(Map<?,?>)((List<?>)m.get("points")).get(0);
            assertNull(r.get("open"));assertEquals(0.30,(Double)r.get("expected"),0);
            db.execSQL(sql,new Object[]{hash,"ambiguous","H_SELECT",10,7,21});
            assertEquals("AMBIGUOUS_DATASET",new ScoreCohortR24(db,hash).error);
        }
    }
    @Test public void cacheKeysAreNotRenderedFrames(){
        inventory(2051);
    }
    public void inventory(int n){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            db.execSQL("WITH RECURSIVE x(i) AS (VALUES(1) UNION ALL SELECT i+1 FROM x WHERE i<?) "+
                    "INSERT INTO r27_chart_cache SELECT 'p01_three_scores','history:a:'||i,'{}',i FROM x",new Object[]{n});
            db.execSQL("INSERT INTO r27_chart_cache VALUES('report','ranking','{}',1),('other','history:x:0','{}',0),"+
                    "('timeline-proof','history:z:1','{}',1),('matrix-r30-r1','step','{}',2),('p01_three_scores','panel','{}',1)");
            Map<String,Object> m=ChartCacheCensusR24.scan(db,new CancellationSignal());
            Map<String,Long> categories=(Map<String,Long>)m.get("classes");
            assertEquals(n+5L,m.get("scanned"));assertEquals(false,m.get("meansRendered"));
            assertEquals((n+5+1023)/1024,m.get("pages"));
            assertEquals(Long.valueOf(n),categories.get("DISPLAY/p01_three_scores/retained-history"));
            assertEquals(Long.valueOf(1),categories.get("CHECKPOINT/owned"));assertEquals(Long.valueOf(1),categories.get("TIMELINE/owned"));
            assertEquals(Long.valueOf(1),categories.get("BUSINESS_STATE/protected-or-unknown"));
            assertEquals(Long.valueOf(1),categories.get("BUSINESS_STATE/report/ranking"));
            assertNotEquals("CURRENT_VERIFIED_HEAD",((Map<?,?>)m.get("displayHeads")).get("p01_three_scores"));
            assertEquals(n+5,count(db,"SELECT count(*) FROM r27_chart_cache"));
            System.out.println("R24_KEY_INVENTORY controlledKeys="+(n+5)+" pages="+m.get("pages")+" meansRendered=false");
        }
    }
    @Test public void qualificationPrecedesCutoff()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            db.beginTransaction();
            try{
                for(int i=0;i<=2000;i++)seed(db,i,i%2==0,1);
                seed(db,2001,true,-1);
                seed(db,2002,true,0);
                seed(db,2003,true,1);
                db.execSQL("DELETE FROM draws WHERE issue=?",new Object[]{issue(2003)});
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            RankingLedgerR24.Stats r=read(db);
            assertEquals(2000,r.all.n);assertEquals(1000,r.acted.n);
            assertEquals(issue(1),r.first);assertEquals(issue(2000),r.last);
            assertEquals(1,r.unrecoverable);assertEquals(1,r.pending);
            assertEquals(Long.valueOf(1),r.excluded.get("HIT_CONFLICT"));
            assertEquals(2003,r.checked);
            String chain=r.chain;
            db.execSQL("UPDATE draws SET n1=7,n7=2 WHERE issue=?",new Object[]{issue(0)});
            assertEquals(chain,read(db).chain);
            db.execSQL("UPDATE draws SET n1=7,n7=2 WHERE issue=?",new Object[]{issue(1)});
            assertNotEquals(chain,read(db).chain);
            CancellationSignal cancelled=new CancellationSignal();cancelled.cancel();
            try{ReportDataR27.ranking(db,cancelled);fail("must propagate cancelled query");}
            catch(android.os.OperationCanceledException expected){}
        }
    }
    @Test public void invalidAndLateRowsStayOut()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);db.execSQL(LiveShadowsR27.PIT_DDL_R30);
            seed(db,1,false,1);seed(db,2,true,-1);
            db.execSQL("UPDATE draws SET first_seen_at=? WHERE issue=?",new Object[]{AT-6000,issue(2)});
            commit(db,LiveShadowsR27.settleOutcomeChunksR31(db,ordinal(2),new long[1],12).get(0),true);
            assertEquals(0,count(db,"SELECT count(*) FROM r27_chart_cache WHERE panel_id LIKE 'r24-rank-result/%'"));
            RankingLedgerR24.Stats r=read(db);
            assertEquals(1,r.all.n);assertEquals(0,r.acted.n);
            assertEquals(Long.valueOf(1),r.excluded.get("DRAW_OR_TIME_CONFLICT"));
            publish(db);
            db.execSQL("DELETE FROM draws");
            assertEquals(1,read(db).all.n);
            db.execSQL("UPDATE r27_chart_cache SET payload_json=replace(payload_json,'\"actual\":2','\"actual\":7') "+
                    "WHERE panel_id LIKE 'r24-rank-result/%'");
            assertEquals(0,read(db).all.n);
            db.execSQL("DELETE FROM r27_chart_cache");
            assertEquals(2,read(db).unrecoverable);
            ReplayDatasetR27.Row csv=new ReplayDatasetR27.Row(issue(1),ordinal(1),new int[]{2,1,3,4,5,6,7,8,9,10});
            try(Cursor c=db.rawQuery("SELECT "+RankedResultR24.FIELDS+" FROM r27_live_frozen f WHERE target_issue=?",new String[]{issue(1)})){
                assertTrue(c.moveToFirst());
                RankedResultR24 row=new RankedResultR24(c);
                assertTrue(row.eligible(AT+500));
                assertNull(RankSourcesR24.original(csv,row));
                ReplayDatasetR27.Row observed=new ReplayDatasetR27.Row(csv.issue,csv.ordinal,csv.numbers,AT,AT+200,
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN");
                assertTrue(row.resolve(RankSourcesR24.original(observed,row),null));
            }
        }
    }
}
