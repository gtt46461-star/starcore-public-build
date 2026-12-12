package com.ethk3.novaonepro.r952;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Log;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;
import static com.ethk3.novaonepro.r952.OnlineStreamR24.*;
import static com.ethk3.novaonepro.r952.OnlineStateR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.row;

/** Explicitly synthetic authority and calendar. Uses original Android SQLite queue,
 * optimizer, codec, draw source and native transactions. Never a qualification. */
@RunWith(AndroidJUnit4.class)
public final class OnlineStreamR24AndroidTest {
    private static final String SHA=V51ChecksumEngine.sha256("R24_DEV_NATIVE_FIXTURE"),
            TASK=DbHelper.TABLE_R36_SETTLEMENT_TASK,CANON=DbHelper.TABLE_R811_DRAW_CANONICAL,
            PREDRAW=FrozenCandidateAdapterR958.PREDRAW,EVENT=RollingLearnerR343.EVENT,ID="fixture";
    private static final long START=System.currentTimeMillis()+3600_000L;
    static Seed seed(boolean fixed){
        int width=fixed?0:1;
        double[] mu=new double[width],std=new double[width],w=new double[fixed?0:30];
        Arrays.fill(std,1);
        Modern m=new Modern(fixed?ModelKind.FIXED_GRAPH:ModelKind.SOFTMAX_LINEAR,
                fixed?CandidateAstR952.Family.RULE:CandidateAstR952.Family.LINEAR,fixed?10:2,width,0,300,
                22,issue(0),SHA,Modern.normalizerHash(Collections.nCopies(width,"n0"),mu,std),SHA,SHA,
                mu,std,w,new int[0],new double[0],new int[0],new int[0],new double[0],Collections.emptyList());
        return OnlineStateR24.seed(Model.fromModern(m),fixed?null:new OptimizerR24(10,3,w,w),ID,SHA,SHA,SHA,1);
    }
    static void schema(SQLiteDatabase db,Seed seed){
        tx(db,()->{
            db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value,updated_at)");
            db.execSQL("CREATE TABLE r952_candidate(candidate_id TEXT PRIMARY KEY,state,structural_hash)");
            db.execSQL("INSERT INTO r952_candidate VALUES(?,'VALIDATED',?)",new Object[]{ID,SHA});
            db.execSQL("CREATE TABLE "+TASK+"(target_issue TEXT PRIMARY KEY,draw_issue,draw_hash,status,settlement_hash,completed_at INTEGER)");
            db.execSQL("CREATE TABLE "+CANON+"(target_issue TEXT PRIMARY KEY,status,canonical_draw_hash)");
            db.execSQL("CREATE TABLE "+PREDRAW+"(target_issue TEXT,candidate_id TEXT,record_hash TEXT,input_hash TEXT,"
                    +"position INTEGER,captured_at INTEGER,proof_error TEXT,settled INTEGER,PRIMARY KEY(target_issue,candidate_id))");
            db.execSQL("CREATE TABLE "+EVENT+"(target_issue TEXT PRIMARY KEY,draw_hash TEXT,settlement_hash TEXT,completed_at INTEGER,receipt_hash TEXT UNIQUE)");
            RollingFixtureR24.source(db);
            db.execSQL("DROP TABLE v57_research_input_pin_r967");
            ResearchTaskQueueR967.schema(db);
            OnlineStreamR24.install(db);OnlineStreamR24.install(db);
            remember(db,seed,SHA);OnlineStreamR24.open(db,seed.stream,"frozen",issue(1));
        });
    }
    static void predict(SQLiteDatabase db,Seed a,int index){
        String t=issue(index),record=hash("PRE",t),input=hash("INPUT",t);
        String x=encode("FIXED_OBSERVATION".equals(a.mode)?new double[]{index,2,3,4,5,6,7,8,9,10}:new double[]{index*.02,1});
        Snapshot original=read(db,a.stream,value(db,"SELECT version FROM "+HEAD));
        Forecast p=new Forecast(new Frame(original,a.stream,t,x,input,record),"frozen",input,record,START+index*60_000);
        tx(db,()->{
            db.execSQL("INSERT INTO "+PREDRAW+" VALUES(?,'frozen',?,?,1,?,'',0)",new Object[]{t,record,input,System.currentTimeMillis()});
            capture(db,p);capture(db,p);
        });
    }
    static void settle(SQLiteDatabase db,int i){
        Models.Draw d=row(i);d.openTime=START+60_000L*i+1;
        long completed=d.openTime+20;String hash=DrawHashR36.sha256V2(d),authority=hash("SETTLE",d.issue,hash);
        tx(db,()->{
            db.execSQL("INSERT OR IGNORE INTO "+TASK+" VALUES(?,?,?,'COMPLETED',?,?)",
                    new Object[]{d.issue,d.issue,hash,authority,completed});
            if(value(db,"SELECT count(*) FROM draws WHERE issue='"+d.issue+"'").equals("0")){
                RollingFixtureR24.save(db,d);
                db.execSQL("INSERT INTO "+CANON+" VALUES(?,'CONFIRMED_CANONICAL_DRAW',?)",new Object[]{d.issue,hash});
            }
            RollingLearnerR343.settled(db,d,authority,completed);
        });
    }
    static Lease claim(SQLiteDatabase db,String kind){
        Lease[] result=new Lease[1];
        tx(db,()->{
            if(TRAIN.equals(kind))OnlineTrainR24.plan(db);
            result[0]=ResearchTaskQueueR967.claim(db,kind,System.currentTimeMillis());
        });
        return result[0];
    }
    static void publish(SQLiteDatabase db){
        Lease l=claim(db,FREEZE);assertNotNull(l);
        OnlinePublicationR24.Frozen p=OnlinePublicationR24.prepare(db,l);
        tx(db,()->assertEquals(p.readback,OnlinePublicationR24.consume(db,l,p)));
    }
    static void train(SQLiteDatabase db,int i){
        Lease l=claim(db,TRAIN);assertNotNull(l);assertEquals(issue(i),l.issue);
        OnlineTrainR24.Prepared p=new OnlineTrainR24.Prepared(db,l);
        tx(db,()->assertEquals(p.result.receipt,OnlineTrainR24.commit(db,l,p)));
    }
    static SQLiteDatabase connect(File f){return SQLiteDatabase.openOrCreateDatabase(f,null);}
    @Test public void thirtyObservationsAndThirtyLearnedWithExactReopen()throws Exception{
        for(boolean fixed:new boolean[]{true,false}){
            Seed a=seed(fixed);File f=file();
            try{
                try(SQLiteDatabase db=connect(f)){schema(db,a);}
                for(int i=1;i<=30;i++){
                    try(SQLiteDatabase db=connect(f)){
                        predict(db,a,i);settle(db,i);train(db,i);
                    }
                    try(SQLiteDatabase db=connect(f)){
                        if(!fixed)publish(db);
                        assertNull(claim(db,FREEZE));assertNull(claim(db,TRAIN));
                        assertEquals(issue(i+1),value(db,"SELECT next_issue FROM "+HEAD));
                        assertEquals(""+i,value(db,"SELECT generation FROM "+HEAD));
                        assertEquals(""+(fixed?0:i),value(db,"SELECT train_n FROM "+HEAD));
                        assertEquals(""+(fixed?0:i),value(db,"SELECT count(*) FROM "+FROZEN));
                        assertEquals(""+i,value(db,"SELECT count(predraw_loss) FROM "+RECEIPT));
                        assertEquals(""+(fixed?0:10+i),value(db,"SELECT max(after_steps) FROM "+RECEIPT));
                        assertEquals("0",value(db,"SELECT sum(settled) FROM "+PREDRAW));
                        if(i%5==0)Log.i("R24_ONLINE","fixed="+fixed+" generation="+i+" fixture=true");
                    }
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void outOfOrderDuplicateBeforeAndAfterAck()throws Exception{
        Seed a=seed(false);File f=file();
        try{
            String prior;
            try(SQLiteDatabase db=connect(f)){
                schema(db,a);predict(db,a,1);predict(db,a,2);predict(db,a,3);
                settle(db,1);train(db,1);prior=value(db,"SELECT version FROM "+HEAD);
                settle(db,3);settle(db,1);assertNull(claim(db,TRAIN));
                assertEquals("WAIT_EARLIER",value(db,"SELECT state FROM r24_dev_calendar WHERE target_issue='"+issue(3)+"'"));
                settle(db,2);Lease old=claim(db,TRAIN);assertNotNull(old);
                OnlineTrainR24.Prepared staged=new OnlineTrainR24.Prepared(db,old);
                tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,old,old.cursor,"INTERRUPTED",0)));
                Lease current=claim(db,TRAIN);assertTrue(current.generation>old.generation);
                assertThrows(IllegalStateException.class,()->tx(db,()->OnlineTrainR24.commit(db,old,staged)));
                assertEquals(prior,value(db,"SELECT version FROM "+HEAD));
                assertEquals("1",value(db,"SELECT count(*) FROM "+RECEIPT));
                OnlineTrainR24.Prepared p=new OnlineTrainR24.Prepared(db,current);
                assertThrows(IllegalStateException.class,()->tx(db,()->{
                    db.execSQL("UPDATE "+TASK+" SET settlement_hash='revised' WHERE target_issue=?",new Object[]{issue(2)});
                    OnlineTrainR24.commit(db,current,p);
                }));
                assertEquals("1",value(db,"SELECT generation FROM "+HEAD));
                tx(db,()->OnlineTrainR24.commit(db,current,p));
                // Leave before reading the receipt. Original queue and consumer committed together.
            }
            try(SQLiteDatabase db=connect(f)){
                settle(db,2);settle(db,3);train(db,3);
                assertNull(claim(db,TRAIN));for(int i=0;i<3;i++)publish(db);
                assertEquals("3",value(db,"SELECT count(*) FROM "+FROZEN));
                assertEquals("3",value(db,"SELECT sum(updates) FROM "+RECEIPT));
                assertEquals("2",value(db,"SELECT count(*) FROM "+RECEIPT+" WHERE predraw_loss<>gradient_loss"));
                assertEquals(prior,value(db,"SELECT prior FROM "+RECEIPT+" WHERE target='"+issue(2)+"'"));
                assertEquals("0",value(db,"SELECT count(*) FROM "+REVIEW));
                tx(db,()->assertEquals(1,OnlineTrainR24.reconcile(db,issue(1),hash("REVISED"),hash("DIFFERENT"))));
                assertEquals("QUARANTINED",value(db,"SELECT state FROM "+HEAD));
                assertEquals("1",value(db,"SELECT count(*) FROM "+REVIEW));
                settle(db,4);assertNull(claim(db,TRAIN));
                assertEquals("3",value(db,"SELECT count(*) FROM "+RECEIPT));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void missingPredrawNoGradientAndMalformedStateRejected()throws Exception{
        File f=file();
        try(SQLiteDatabase db=connect(f)){
            Seed a=seed(false);schema(db,a);settle(db,1);train(db,1);
            assertNull(claim(db,FREEZE));
            assertEquals("HISTORY_NO_PREDRAW",value(db,"SELECT kind FROM "+RECEIPT));
            assertEquals("0",value(db,"SELECT count(predraw_loss)+sum(updates) FROM "+RECEIPT));
            predict(db,a,2);settle(db,2);Lease l=claim(db,TRAIN);
            OnlineTrainR24.Prepared good=new OnlineTrainR24.Prepared(db,l);
            assertThrows(IllegalStateException.class,()->tx(db,()->{
                // Emulate media damage, then roll back the entire fault injection.
                db.execSQL("DROP TRIGGER "+VERSION+"_sealed");
                db.execSQL("UPDATE "+VERSION+" SET optimizer=zeroblob(length(optimizer))");
                OnlineTrainR24.commit(db,l,good);
            }));
            assertEquals("0",value(db,"SELECT train_n FROM "+HEAD));
            tx(db,()->OnlineTrainR24.commit(db,l,good));publish(db);
            assertEquals("1",value(db,"SELECT train_n FROM "+HEAD));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
