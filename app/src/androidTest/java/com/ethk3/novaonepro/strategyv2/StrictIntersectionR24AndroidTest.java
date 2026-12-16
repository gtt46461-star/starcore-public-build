package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.StrictIntersectionR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;

/** No R26-candidate fabrication. Strict I14 and its two fixed source
 * controls must match the original evaluator, row for row. */
@RunWith(AndroidJUnit4.class)
public final class StrictIntersectionR24AndroidTest {
    static final long NOW=AT+900000000L;
    static ReplayDatasetR27 data(long seed,int changed){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        StatsR27.SplitMix s=new StatsR27.SplitMix(seed);
        for(int i=0;i<1600;i++){
            long ordinal=100000+i,open=AT+60000L*(i+1);
            int[] draw=ReplayDatasetR27.randomPermutation(s);
            if(i==changed){
                int v=draw[0];draw[0]=draw[9];draw[9]=v;
            }
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal),
                    ordinal,draw,open,open+100,"R24_CONTROL",changed==-2?"EXPOSED_HISTORY":"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static void commit(SQLiteDatabase db,Prepared prepared)throws Exception{
        assertNotNull(prepared);
        ResearchWriteQueueR27.Batch b=prepared.b;
        db.beginTransaction();
        try{
            if(b.before!=null)assertTrue(b.before.call(db)>=0);
            for(ResearchWriteQueueR27.Op op:b.ops)db.execSQL(op.sql,op.args);
            if(b.after!=null)assertTrue(b.after.call(db)>=0);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void prepare(SQLiteDatabase db)throws Exception{
        Fixture f=new Fixture(db,LOW);
        assertTrue(f.publishLook(f.look(0,AT)));
        db.execSQL("UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER'");
        db.execSQL("UPDATE su2_model_genome SET state='RETIRED'");
        db.execSQL("DELETE FROM r26_qualification_result");
    }
    private static int expected(ReplayEvaluatorR27.Trace r,int i){
        if(r.skipped[i]||!r.act[i])return 0;
        return 1<<r.k3[i*3]|1<<r.k3[i*3+1]|1<<r.k3[i*3+2];
    }
    private static Map<?,?> receipt(SQLiteDatabase db){
        return (Map<?,?>)QualificationCaseR24.report(db).get(IntersectionReadbackR24.KEY);
    }

    private static void interrupted(SQLiteDatabase db,Study study,Runnable fault) {
        Map<?,?> clean=receipt(db);
        db.beginTransaction();
        try{
            fault.run();
            try {
                IntersectionReadbackR24.reopen(db,study.t.id);
                fail("Changed trace accepted");
            }catch(IllegalStateException expected){assertTrue(expected.getMessage().startsWith("R24_STUDY_"));}
            Map<?,?> denied=receipt(db);
            assertEquals("DEVELOPMENT_PAGE_CHAIN_UNVERIFIED",denied.get("verification"));
            assertFalse(denied.containsKey("summary"));assertFalse(denied.containsKey("resultProof"));
        }finally{db.endTransaction();}
        assertEquals(clean,receipt(db));
    }

    @SuppressWarnings("unchecked")
    private static void verifyReadback(SQLiteDatabase db,Study s,Progress r){
        Map<?,?> sealed=receipt(db);
        assertEquals(IntersectionReadbackR24.VERIFIED,sealed.get("verification"));
        assertEquals(QualificationTrialR24.ROLE,sealed.get("role"));
        assertEquals(s.t.o.policy,sealed.get("policy"));assertEquals(s.t.id,sealed.get("trial"));
        assertEquals(s.t.proof,sealed.get("planProof"));
        assertEquals(s.t.source,sealed.get("source"));assertEquals(7L,sealed.get("pages"));
        assertEquals("INSUFFICIENT_INTERSECTION_SUPPORT",sealed.get("status"));
        assertEquals(JsonR27.write(r.summary()),JsonR27.write(sealed.get("summary")));
        String original=value(db,"SELECT payload FROM "+DATA+" ORDER BY start LIMIT 1");
        int n=0;
        for(Object[] change:new Object[][]{
                {0,(double)s.t.first+.125,"I14_EXACT_INTEGER"},
                {4,4294967297L,"I14_INTEGER_RANGE"},
                {5,7.5,"I14_EXACT_INTEGER"},
                {8,0L,"I14_SHAPE"},
                {8,false,"I14_GAP_LABEL"}}){
            List<List<Object>> rows=(List<List<Object>>)JsonR27.parse(original);
            rows.get(0).set((Integer)change[0],change[1]);
            String forged=JsonR27.write(rows);
            int first=s.t.offset,last=first+PAGE;
            String fakeProof=ResearchDutyR24.hash(s.t.proof,first,last,s.t.proof,forged);
            try{
                new Progress(s.t).verify(first,last,s.t.proof,forged,fakeProof);
                fail("Malformed number or label accepted after rehashing");
            }catch(IllegalStateException denied){
                assertEquals("R24_STUDY_"+change[2],denied.getMessage());
                n++;
            }
        }
        assertEquals(5,n);
        interrupted(db,s,()->{
            db.execSQL("DROP TRIGGER "+DATA+"_DELETE");
            db.execSQL("DELETE FROM "+DATA+" WHERE start=(SELECT max(start) FROM "+DATA+")");
        });
        interrupted(db,s,()->db.execSQL("INSERT INTO "+DATA+" VALUES(?,?,?,?,?,?,?)",new Object[]{
                s.t.id,r.cursor,r.cursor+1,r.head,"[]",ResearchDutyR24.hash(s.t.proof,r.cursor,r.cursor+1,r.head,"[]"),NOW}));
        interrupted(db,s,()->{
            String table=QualificationTrialR24.RESULT;
            db.execSQL("DROP TRIGGER "+table+"_UPDATE");
            db.execSQL("UPDATE "+table+" SET summary=?,proof=?",new Object[]{"{}",
                    ResearchDutyR24.hash(s.t.proof,r.state(),"{}")});
        });
        interrupted(db,s,()->{
            String table=QualificationTrialR24.PLAN;
            db.execSQL("DROP TRIGGER "+table+"_UPDATE");
            db.execSQL("UPDATE "+table+" SET revision=revision+1");
        });
        interrupted(db,s,()->db.execSQL("UPDATE "+WORK+" SET trial='OTHER_TRIAL'"));
        interrupted(db,s,()->{
            String table=QualificationTrialR24.RESULT;
            db.execSQL("DROP TRIGGER "+table+"_UPDATE");
            db.execSQL("UPDATE "+table+" SET finished=0");
        });
        assertEquals(sealed,receipt(db));
        System.out.println("R24_I14_REPORT pages=7 typedRefused="+n+" tamperedOriginals=6 noGrant=true");
    }

    @Test public void exactI14BothSourceControlsReopenAndWholeCalendar()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        ReplayDatasetR27 d=data(43289,-1);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null);
            Study s;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db);
                assertNull(nextPage(db,ctx,7,AT));
                commit(db,nextPage(db,ctx,7,NOW));
                assertEquals(RUN,value(db,"SELECT status FROM "+WORK));
                assertEquals("0",value(db,"SELECT count(*) FROM "+DATA));
                assertEquals("0",value(db,"SELECT count(*) FROM "+QualificationTrialR24.RESULT));
                s=new Study(next(db,RUN,d.ordinals[ctx.split.selectFrom],NOW),ctx,7);
                Prepared first=nextPage(db,ctx,7,NOW+1);
                commit(db,first);
                try{commit(db,first);fail("replayed page");}
                catch(IllegalStateException expected){assertTrue(expected.getMessage().contains("STALE_PAGE"));}
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                QualificationCaseR24.install(db);
                assertEquals(64,restored(db,s.t).cursor-s.t.offset);
                for(int i=1;i<7;i++)commit(db,nextPage(db,ctx,7,NOW+i+2));
                assertNull(nextPage(db,ctx,7,NOW+20));
                assertEquals("RETIRED",value(db,"SELECT state FROM su2_model_genome"));
                assertEquals("1",value(db,"SELECT count(*) FROM "+QualificationTrialR24.RESULT));
                assertEquals("INSUFFICIENT_INTERSECTION_SUPPORT",value(db,"SELECT status FROM "+WORK));
                Progress r=restored(db,s.t);
                assertEquals(400,r.cursor-s.t.offset);assertEquals(0,r.gaps);
                assertEquals(400,r.holds+r.common);assertTrue(r.common>0);assertTrue(r.holds>0);
                assertEquals(0,r.commonDelta);
                verifyReadback(db,s,r);
                ReplayEvaluatorR27.Trace[] traces=new ReplayEvaluatorR27.Trace[3];
                PolicySpecR27[] programs={s.a,s.b,s.both};
                for(int k=0;k<3;k++)traces[k]=ReplayEvaluatorR27.evaluateTrace(programs[k],ctx,SplitR27.SELECT,1,null);
                int i=s.t.offset;
                try(Cursor c=db.rawQuery("SELECT payload FROM "+DATA+" ORDER BY start",null)){
                    while(c.moveToNext())for(Object item:(List<?>)JsonR27.parse(c.getString(0))){
                        List<?> row=(List<?>)item;
                        for(int k=0;k<3;k++)assertEquals("program="+k+" row="+i,expected(traces[k],i),number(row,5+k));
                        assertEquals(d.draws[i][s.both.position-1],number(row,4));
                        assertEquals(d.ordinals[i],ordinal(row,0));
                        i++;
                    }
                }
                assertEquals(400,i-s.t.offset);
                System.out.println("R24_STRICT_I14 paired="+(i-s.t.offset)+" common="+r.common+
                        " holds="+r.holds+" comparedMasks=1200 role=EXPOSED_SELECT");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void doNotMixSourcesOrUseUnrevealedLabels()throws Exception{
        ReplayDatasetR27 d=data(1591,-1),changed=data(1591,1180);
        try(SQLiteDatabase db=SQLiteDatabase.create(null);
            FeatureCacheR27 unknown=new FeatureCacheR27(data(1591,-2))){
            prepare(db);
            EvalContextR27 other=new EvalContextR27(unknown,SplitR27.of(unknown.data,null),null);
            for(int i=0;i<8;i++)commit(db,nextPage(db,other,1,NOW+i));
            assertEquals("INCOMPLETE_DEVELOPMENT",value(db,"SELECT status FROM "+WORK));
        }
        try(SQLiteDatabase db=SQLiteDatabase.create(null);
            FeatureCacheR27 fc=new FeatureCacheR27(d);
            FeatureCacheR27 alternate=new FeatureCacheR27(changed)){
            prepare(db);
            EvalContextR27 ctx=new EvalContextR27(fc,SplitR27.of(d,null),null);
            EvalContextR27 next=new EvalContextR27(alternate,SplitR27.of(changed,null),null);
            commit(db,nextPage(db,ctx,1,NOW));
            Original o=next(db,RUN,d.ordinals[ctx.split.selectFrom],NOW);
            Study old=new Study(o,ctx,1),later=new Study(o,next,2);
            assertNotEquals(old.t.id,later.t.id);
            List<?> one=(List<?>)JsonR27.parse(new Page(old,ctx,1120,old.t.proof).payload);
            List<?> two=(List<?>)JsonR27.parse(new Page(later,next,1120,later.t.proof).payload);
            for(int i=0;i<=60;i++)for(int k=5;k<=7;k++)assertEquals(((List<?>)one.get(i)).get(k),((List<?>)two.get(i)).get(k));
            commit(db,nextPage(db,ctx,1,NOW+1));
            Prepared stale=nextPage(db,ctx,1,NOW+2);
            commit(db,nextPage(db,next,2,NOW+3));
            assertEquals(READY,value(db,"SELECT status FROM "+WORK));
            try{commit(db,stale);fail("appending to old pin");}
            catch(IllegalStateException e){assertTrue(e.getMessage().contains("REVOKED"));}
            commit(db,nextPage(db,next,2,NOW+4));
            assertEquals(2,Integer.parseInt(value(db,"SELECT count(*) FROM "+QualificationTrialR24.PLAN)));
            assertEquals(later.t.offset,restored(db,later.t).cursor);
            assertEquals(old.t.offset+64,restored(db,old.t).cursor);
        }
    }
}
