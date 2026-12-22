package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public class ActionScopeR24AndroidTest {
    static PolicySpecR27 other(){
        PolicySpecR27 p=FailureEditR24AndroidTest.parent();
        return p.withAst(op("sub",op("zscore",leaf("freq",6,32)),p.ast.kids[1]),p.meta);
    }
    static String publish(SQLiteDatabase db,EvalContextR27 c,PolicySpecR27 p,long at,String tag,boolean usable)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,c.data.datasetHash);
        Map<String,Object> f=ResearchObservatoryR30R1.compute("R05",c,Collections.singletonList(p),rev);
        f.put("sourceControl",tag);
        if(!usable){f.put("status","BLOCKED_DEPENDENCY");f.put("reason","ORIGINAL_MISSING");}
        ResearchWriteQueueR27.Batch b=ResearchObservatoryR30R1.product("R05","FAILURE_PRESCRIPTION",c,rev,f,9,at);
        apply(db,b);return (String)f.get("runId");
    }
    static ResearchContextR30R1 load(SQLiteDatabase db,EvalContextR27 c,PolicySpecR27 p,long now) {
        return ResearchContextR30R1.readForCandidates(db,c,null,Collections.singletonList(p),now);
    }
    static void original(ResearchContextR30R1 r,String id){
        assertTrue(r.isolatedSourcesR341().toString(),r.sourceRunsR31().contains(id));
        assertEquals(1,r.sourceRunsR31().size());
    }
    @Test public void twoParentsAndEqualTimestampsRespectVisibilitySupersessionAndRevocation()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,1500,false);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            try(FeatureCacheR27 f=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                PolicySpecR27 a=FailureEditR24AndroidTest.parent(),b=other();
                long at=System.currentTimeMillis()-100;
                String first=publish(db,c,a,at,"A",true),second=publish(db,c,b,at,"B",true);
                original(load(db,c,a,at),first);original(load(db,c,b,at),second);
                assertTrue(load(db,c,a,at-1).sourceRunsR31().isEmpty());
                assertEquals("NOT_YET_VISIBLE",load(db,c,a,at-1).isolatedSourcesR341().get("R05"));
                String later=publish(db,c,a,at+50,"A2",true);
                original(load(db,c,a,at),first);original(load(db,c,a,at+50),later);
                publish(db,c,b,at+1,"B2",false);
                ResearchContextR30R1 blocked=load(db,c,b,at+50);
                assertTrue(blocked.sourceRunsR31().isEmpty());
                assertTrue(blocked.isolatedSourcesR341().toString().contains("NEWEST_CANDIDATE_UNAVAILABLE"));
                db.execSQL("INSERT INTO r30r1_research_measure SELECT run_id,'REVOKED','INPUT_INVALIDATION',parent_hash,block_id,from_ordinal,to_ordinal,0,NULL,NULL,NULL,'{}' FROM r30r1_research_measure WHERE run_id=?",new Object[]{later});
                assertTrue(load(db,c,a,at+50).sourceRunsR31().isEmpty());
                assertTrue(load(db,c,a,at+50).isolatedSourcesR341().get("R05").endsWith(":REVOKED"));
                original(load(db,c,a,at),first);
                db.execSQL("UPDATE r24_candidate_domain SET first_parent=? WHERE run_id=?",new Object[]{a.policyHash(),second});
                assertTrue(load(db,c,a,at).sourceRunsR31().isEmpty());
            }
        }
    }
    @Test public void tooWideForOneCursorIsReadInBytesAndEqualLengthCorruptionDoesNotHideAnotherParent()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,1400,false);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            try(FeatureCacheR27 f=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                PolicySpecR27 a=FailureEditR24AndroidTest.parent(),b=other();
                long at=System.currentTimeMillis()-100;
                StringBuilder sb=new StringBuilder();for(int i=0;i<110000;i++)sb.append("有界跨页正文01234");
                String x=publish(db,c,a,at,sb.toString(),true),y=publish(db,c,b,at,"other",true);
                original(load(db,c,a,at),x);
                String sql="SELECT m.rowid,r.contract_hash,length(CAST(r.summary_json AS BLOB)) FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON r.run_id=m.run_id WHERE r.run_id=?";
                long id,n;String hash;
                try(Cursor q=db.rawQuery(sql,new String[]{x})){
                    assertTrue(q.moveToFirst());id=q.getLong(0);hash=q.getString(1);n=q.getLong(2);assertTrue(n>2097152);
                }
                android.os.CancellationSignal stop=new android.os.CancellationSignal();stop.cancel();
                try{ResearchBytesR24.read(db,id,x,"R05",hash,n,n,stop);fail();}
                catch(java.util.concurrent.CancellationException expected){assertTrue(stop.isCanceled());}
                try{ResearchBytesR24.read(db,id,x,"R05",hash,n-1,n-1,null);fail();}
                catch(IllegalArgumentException e){assertTrue(e.getMessage().contains("PAGE_CHANGED"));}
                db.execSQL("UPDATE r30r1_research_measure SET payload_json=replace(payload_json,'01234','41230') WHERE run_id=?",new Object[]{x});
                ResearchContextR30R1 r=load(db,c,a,at);assertTrue(r.sourceRunsR31().isEmpty());
                assertTrue(r.isolatedSourcesR341().toString().contains("PAGE_MISMATCH"));original(load(db,c,b,at),y);
                try(Cursor q=db.rawQuery(sql,new String[]{x})){assertTrue(q.moveToFirst());assertEquals(n,q.getLong(2));}
            }
        }
    }
    @Test public void latestIsPerViewAndRoleAndWithdrawalAfterListingBlocksDeferredBody()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var d=PinColdR24AndroidTest.create(db,1500,false);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
            String ch=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
            long t=System.currentTimeMillis();
            String insert="INSERT INTO r30r1_analysis_run VALUES(?,?,'P',?,?,?,1,2,'C','COMMITTED',?,?)";
            for(int i=0;i<8;i++){
                String id="joint."+i;
                db.execSQL(insert,new Object[]{id,d.datasetHash,i==1||i==5?"TRAIN":"SELECT",ch,
                        i==7?rev+1:rev,"{\"v\":"+i+"}",t+(i==4?3:i)});
                String key=i==1||i==5||i==2?"R08":i==0?"R09":"R03";
                db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,?,?,'P','',1,2,2,NULL,NULL,NULL,?)",
                    new Object[]{id,key,"R08".equals(key)?"BEHAVIOR_DIVERSITY":i==0?"EXPERT_EXECUTABLE_CREDIT":
                            "POSITION_COMPATIBILITY","{\"v\":"+i+"}"});
            }
            var scope=new ActionScopeR24(db,d,rev,null,t+5);
            List<String> read=new ArrayList<>();
            try(Cursor c=ResearchContextR30R1.readHeadsR24(db,d.datasetHash,rev,scope,t+5,false)){
                while(c.moveToNext()){
                    String id=c.getString(2);
                    read.add(id);
                    assertTrue(c.isNull(1)&&c.isNull(3));
                    assertEquals("{\"v\":"+id.substring(6)+"}",ResearchBytesR24.original(db,c));
                    if("joint.4".equals(id)){
                        db.execSQL("INSERT INTO r30r1_research_measure VALUES('joint.4','CANCELLED','INPUT_INVALIDATION','P','',1,2,0,NULL,NULL,NULL,'{}')");
                        try{ResearchBytesR24.original(db,c);fail("withdrawn head");}
                        catch(IllegalArgumentException e){assertEquals("ORIGINAL_MEASURE_PAGE_CHANGED",e.getMessage());}
                    }
                }
            }
            assertEquals(Arrays.asList("joint.5","joint.4","joint.2","joint.0"),read);
        }
    }
    @Test public void crowdedHeadsAreUniqueAndCannotFallBackPastRevocation()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d=PinColdR24AndroidTest.create(db,1500,false);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
            long t=System.currentTimeMillis();
            String ch=com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26;
            db.execSQL("WITH RECURSIVE gen(i) AS (SELECT 1 UNION ALL SELECT i+1 FROM gen WHERE i<2048) "+
                    "INSERT INTO r30r1_analysis_run SELECT 'crowd.'||i,?,'P','SELECT',?,?,1,2,'C','COMMITTED','{}',?+i/2 FROM gen",
                    new Object[]{d.datasetHash,ch,rev,t});
            db.execSQL("INSERT INTO r30r1_research_measure SELECT run_id,'R09','EXPERT_EXECUTABLE_CREDIT','P','',1,2,2,NULL,NULL,NULL,'{}' "+
                    "FROM r30r1_analysis_run WHERE run_id LIKE 'crowd.%'");
            var scope=new ActionScopeR24(db,d,rev,Collections.emptyList(),t+980);
            long began=System.nanoTime();
            try(Cursor result=ResearchContextR30R1.readHeadsR24(db,d.datasetHash,rev,scope,t+980,false)){
                assertTrue(result.moveToFirst());
                assertEquals("crowd.1961",result.getString(2));assertFalse(result.moveToNext());
            }
            System.out.println("R24_RESEARCH_HEADS versions=2048 heads=1 ns="+(System.nanoTime()-began));
            db.execSQL("INSERT INTO r30r1_research_measure VALUES('crowd.1961','CANCELLED','INPUT_INVALIDATION','P','',1,2,0,NULL,NULL,NULL,'{}')");
            try(Cursor result=ResearchContextR30R1.readHeadsR24(db,d.datasetHash,rev,scope,t+980,false)){
                assertFalse(result.moveToFirst());
            }
            try(Cursor result=ResearchContextR30R1.readHeadsR24(db,d.datasetHash,rev,scope,t+980,true)){
                assertFalse(result.moveToFirst());
            }
        }
    }
}
