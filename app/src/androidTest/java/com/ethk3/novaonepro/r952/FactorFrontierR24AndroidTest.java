package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.FactorFrontierR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.*;

/** Synthetic database for exact comparison and rollback controls only. */
@RunWith(AndroidJUnit4.class)
public final class FactorFrontierR24AndroidTest {
    static final int LAST=568,FIRST=LAST-119;
    static final long REGISTERED=1770400000000L,CREATED=REGISTERED+900,AT=CREATED+5000;
    static final String ENV=sha("environment"),CAL=sha("fixed development calendar"),
            SOURCE=DrawDependencyInputCP12.SOURCE;
    static void label(SQLiteDatabase db,int index){
        Models.Draw d=row(index);
        db.execSQL("INSERT INTO "+SOURCE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                d.issue,d.openTime,d.openTime+3,0,DrawHashR36.sha256V2(d),
                d.numbers[0],d.numbers[1],d.numbers[2],d.numbers[3],d.numbers[4],
                d.numbers[5],d.numbers[6],d.numbers[7],d.numbers[8],d.numbers[9]});
    }
    static DevelopmentScreenR24.Score sample(boolean variant)throws Exception{
        ByteArrayOutputStream tape=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(tape)){
            for(int i=FIRST;i<=LAST;i++){
                int actual=row(i).numbers[2]-1;
                out.writeUTF(issue(i));out.writeUTF(sha("feature"+variant+"/"+i));
                int best=variant?actual:(actual+4)%10;
                for(int k=0;k<10;k++)out.writeDouble(k==best?.55:.05);
                out.writeByte(actual);
            }
        }
        return new Score(tape.toByteArray(),HashingSU1.bytes(tape.toByteArray()));
    }
    static void add(SQLiteDatabase db,FactorStudyR24.Arm a,boolean variant,long cost)throws Exception{
        String x=a.candidate,k=sha(x+"/protocol"),model=sha("model"+x),receipt=sha("receipt"+x);
        String who=sha("CP8_DEV_ARTIFACT|"+x+"|"+k+"|"+model+"|"+receipt),input=sha(x+"/input");
        Score score=sample(variant);
        tx(db,()->{
            db.execSQL("UPDATE "+FactorStudyR24.TABLE+" SET generation=1,state='REGISTERED',task=?,protocol=?,"+
                    "input=?,calendar=?,updated=? WHERE candidate=?",new Object[]{sha("task"+x),k,input,CAL,REGISTERED+1,x});
            db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    k,x,input,"DEVELOPMENT",a.arm.name(),a.graph.ast.structuralHash,a.position,
                    score.first,score.last,CAL,POLICY});
            db.execSQL("INSERT INTO "+TrainingEvidenceR24.HISTORY+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{k,x,input,sha("src"),sha("header"),1,"SCDEV1_ORDERED_REPLAY","INFERRED_OPEN_MINUS_ONE",
                            issue(28),issue(LAST),issue(148),issue(LAST),a.position,541,TrainingCodeIdentityR964.SHA256,sha("history"+x)});
            db.execSQL("INSERT INTO "+TrainingEvidenceR24.FIT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{who,x,"DEVELOPMENT",k,receipt,model,"CONTROL",300,120,score.hits,10,10,200,200,200,0,
                            0,0,sha("initial"),sha("final"+x),1,issue(447),CREATED});
            score.insert(db,who,x,"DEVELOPMENT",k,model,CREATED);
        });
        long stamp=CREATED;
        Clock active;
        while((active=Clock.read(db,ENV,++stamp))!=null){
            Clock clock=active;
            long[] ns=new long[24];Arrays.fill(ns,cost);
            long now=stamp;
            tx(db,()->assertTrue(clock.save(db,ns,"",false,now)));
        }
    }
    public static void renderFixture(SQLiteDatabase db)throws Exception{
        setupPair(db,950);
        var g=new Group(db,0,AT,null);
        tx(db,()->assertTrue(g.write(db,AT)));
    }
    static void setupPair(SQLiteDatabase db,long cost)throws Exception{
        FactorStudyR24AndroidTest.catalog(db);
        TrainingEvidenceR24.install(db);
        db.execSQL("CREATE TABLE "+SOURCE+"(issue TEXT PRIMARY KEY,open_time,first_seen_at,dirty,draw_hash_v2,"+
                "n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        var a=new FactorStudyR24.Arm(db,0,0,issue(LAST));
        var b=new FactorStudyR24.Arm(db,0,1,issue(LAST));
        tx(db,()->{
            for(int i=FIRST;i<=LAST;i++)label(db,i);
            a.insert(db,REGISTERED);b.insert(db,REGISTERED);
            FactorFrontierR24.freeze(db,a,b,REGISTERED);
        });
        add(db,a,false,1000);add(db,b,true,cost);
    }
    @Test public void originalPairReplayDeclaresOnlyDevelopmentAndRedirectsOnce()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setupPair(db,950);
            var g=new Group(db,0,AT,null);
            assertEquals(1,g.winner);assertTrue(g.outcomes[1].equals("DEVELOPMENT_LEAD"));
            assertEquals(120,g.points[1].audit.selected);assertEquals(120,g.points[1].audit.hits);
            assertFalse(g.points[1].audit.independent);assertNull(preferred(db,AT));
            tx(db,()->assertTrue(g.write(db,AT)));
            tx(db,()->assertFalse(g.write(db,AT+1)));
            new Group(db,0,AT+1,null).verify(db,AT+1);
            var read=FactorComparisonR24.read(db,"",AT+1,new android.os.CancellationSignal());
            assertEquals("",read.why);assertNotNull(read.control);assertNotNull(read.variant);
            assertEquals(120,read.variant.rows.size());assertEquals(30,read.variant.hits(2));
            // Digits 1 and 2 win the two tied runner-up slots, three times each.
            assertEquals(6,read.control.hits(2));assertTrue(read.variant.selected);
            assertFalse(read.canGrant);assertFalse(read.independent);
            var hint=preferred(db,AT+1);assertNotNull(hint);
            assertEquals("COACTIVATION",hint.family);
            tx(db,()->RuleStreamR24.install(db));
            var proposal=RuleSearchR24.prepare(db,AT+2);
            assertNotNull(proposal.paired);assertEquals(hint.proof,proposal.paired.proof);
            assertEquals("COACTIVATION",proposal.design.family);
            assertNotEquals(proposal.withoutSignal,proposal.design.mechanism);
            tx(db,()->assertEquals("OPERATOR_READY",RuleSearchR24.commit(db,proposal,AT+2)));
            tx(db,()->assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,proposal,AT+2)));
            assertNull(preferred(db,AT+3));
            var used=FactorComparisonR24.read(db,"0",AT+3,new android.os.CancellationSignal());
            assertTrue(used.application.contains(proposal.program.id));
            assertEquals("2",value(db,"SELECT count(*) FROM "+POINT));
        }
    }
    @Test public void differentSecondPointRollsBackFirstAndIdenticalPartialContinues()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setupPair(db,900);var g=new Group(db,0,AT,null);
            db.execSQL("INSERT INTO "+POINT+" VALUES(0,1,'other','bad','bad',?)",new Object[]{sha("x")});
            assertThrows(IllegalArgumentException.class,()->tx(db,()->g.write(db,AT)));
            assertEquals("0",value(db,"SELECT count(*) FROM "+FINAL));
            assertEquals("0",value(db,"SELECT count(*) FROM "+POINT+" WHERE side=0"));
        }
        try(var db=SQLiteDatabase.create(null)){
            setupPair(db,900);var g=new Group(db,0,AT,null);
            db.execSQL("INSERT INTO "+POINT+" VALUES(0,0,?,?,?,?)",new Object[]{
                    g.points[0].artifact,g.points[0].identity,g.contents[0],g.seals[0]});
            tx(db,()->assertTrue(g.write(db,AT)));
            g.verify(db,AT);assertEquals("2",value(db,"SELECT count(*) FROM "+POINT));
        }
    }
    @Test public void holesRepairStaleLabelsAndTimingDriftDoNotCreateWins()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setupPair(db,950);var g=new Group(db,0,AT,null);
            db.execSQL("DELETE FROM "+SOURCE+" WHERE issue=?",new Object[]{issue(FIRST+3)});
            assertThrows(IllegalArgumentException.class,()->tx(db,()->g.write(db,AT)));
            label(db,FIRST+3);
            tx(db,()->g.write(db,AT));
            assertNotNull(preferred(db,AT));
            db.execSQL("UPDATE "+SOURCE+" SET n1=n2 WHERE issue=?",new Object[]{issue(FIRST)});
            assertNull(preferred(db,AT));
            var bad=FactorComparisonR24.read(db,"",AT,new android.os.CancellationSignal());
            assertFalse(bad.why.isEmpty());assertNull(bad.variant);assertNull(bad.control);
            db.execSQL("DELETE FROM "+SOURCE+" WHERE issue=?",new Object[]{issue(FIRST)});
            label(db,FIRST);
            assertNotNull(preferred(db,AT));
            assertThrows(RuntimeException.class,()->db.execSQL("UPDATE "+RUN+" SET sum_ns=sum_ns+1 WHERE generation=2"));
            // Simulate a missing sample page on a damaged copy.
            db.execSQL("DELETE FROM "+RUN+" WHERE generation=2");
            assertNull(preferred(db,AT));
        }
    }
    @Test public void overtimeIsStoredPerPointAndCannotDirectASearch()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setupPair(db,BUDGET_NS+1);
            var g=new Group(db,0,AT,null);assertEquals(-1,g.winner);
            assertTrue(g.feasible[0]);assertFalse(g.feasible[1]);
            assertEquals("OVER_BUDGET",g.outcomes[1]);assertEquals("PEER_OVER_BUDGET",g.outcomes[0]);
            tx(db,()->g.write(db,AT));assertNull(preferred(db,AT));
        }
    }
    @Test public void unverifiedEarlierPairCannotConsumeOrStarveTheNextOriginal()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            renderFixture(db);
            tx(db,()->{
                RuleStreamR24.install(db);
                // Public keys and a claimed lead with no matching original
                // scores simulate an incomplete older page on a restored DB.
                db.execSQL("INSERT INTO "+FactorFrontierR24.GROUP+" VALUES(?,?,?,?,?,?,?,?,?)",
                        new Object[]{1,REGISTERED,issue(FIRST),issue(LAST),3,sha("a"),sha("b"),
                                FactorFrontierR24.VERSION,sha("inconsistent-plan")});
                db.execSQL("INSERT INTO "+FactorFrontierR24.FINAL+" VALUES(?,?,?,?,?,?,?,?)",
                        new Object[]{1,sha("wrong-plan"),sha("comparison"),sha("artifact"),"CLAIMED",
                                "COACTIVATION",AT-1,sha("unverified")});
            });
            assertNull(preferred(db,AT));
            var p=RuleSearchR24.prepare(db,AT+1);
            assertNull(p.paired);assertNotNull(p.frontier);
            assertEquals(1,p.frontier.pair);
            db.beginTransaction();
            try{
                assertNotEquals("STALE_SELECTION",RuleSearchR24.commit(db,p,AT+1));
                assertEquals("1",value(db,"SELECT attempts FROM "+FactorFrontierR24.WAIT));
            }finally{db.endTransaction();}
            assertEquals("0",value(db,"SELECT count(*) FROM "+FactorFrontierR24.WAIT));
            assertNull(preferred(db,AT+2));
            tx(db,()->assertNotEquals("STALE_SELECTION",RuleSearchR24.commit(db,p,AT+3)));
            tx(db,()->assertEquals("STALE_SELECTION",RuleSearchR24.commit(db,p,AT+4)));
            assertEquals("1",value(db,"SELECT attempts FROM "+FactorFrontierR24.WAIT+" WHERE pair=1"));
            assertEquals("0",value(db,"SELECT count(*) FROM "+FactorFrontierR24.ACTION));
            var next=RuleSearchR24.prepare(db,AT+70000L);
            assertNotNull(next.paired);assertEquals(0,next.paired.pair);
            tx(db,()->assertNotEquals("STALE_SELECTION",RuleSearchR24.commit(db,next,AT+70001L)));
            assertEquals("0",value(db,"SELECT pair FROM "+FactorFrontierR24.ACTION));
            assertNull(preferred(db,AT+70002L));
            var retry=FactorFrontierR24.review(db,AT+70002L);
            assertNotNull(retry);assertNull(retry.hint);assertEquals(1,retry.pair);
        }
    }
}
