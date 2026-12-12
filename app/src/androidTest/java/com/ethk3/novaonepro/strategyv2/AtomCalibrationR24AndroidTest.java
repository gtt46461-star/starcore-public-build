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
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.AtomCalibrationR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomReliabilityR24.*;
import static com.ethk3.novaonepro.strategyv2.OnlineResearchWindowR30R1.*;

/** Controlled shadow labels. Nothing in this fixture is an independent outcome. */
@RunWith(AndroidJUnit4.class)
public final class AtomCalibrationR24AndroidTest {
    static final long FIRST=4000000,START=1779000000000L;
    static long open(int i){return START+60000L*i;}
    static Window window(){return new Window(HashingSU1.text("window"),FIRST,FIRST+1439,START-100000);}
    static Label label(int i){
        return new Label(TargetIssueResolver.fromSequenceOrdinalSU1(FIRST+i),open(i),open(i)+500,window(),
                HashingSU1.text("label"+i),HashingSU1.text("done"+i),open(i)+1000,"COMPLETED");
    }
    static AtomPredrawR24.Inputs values(boolean agree){
        AtomPredrawR24.Inputs v=new AtomPredrawR24.Inputs();v.live=true;
        for(int j=0;j<10;j++){
            double[] raw={.33,.19,.14,.10,.09,.05,.04,.03,.02,.01};
            if(j!=0)Arrays.fill(raw,.10);
            v.frequency[j]=agree?11:56;
            v.predictions[j]=new Position(.31,raw,v.frequency[j]);
            v.values[j]=new double[182];v.values[j][172+j]=1;
        }
        return v;
    }
    static void settle(SQLiteDatabase db,AtomNetSessionR30 state,int i,int positions,boolean distinct,long at)throws Exception{
        AtomPredrawR24.Inputs v=values(i!=32);
        AtomPredrawR24.calibrate(db,state.datasetHash,window(),FIRST+i,open(i)-15000,v);
        v.receipt=HashingSU1.text("fixture"+i);
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        for(int j=0;j<positions;j++)AtomPredrawR24.feedback(b,state,label(i),v,j,distinct?j:0,235,at);
        apply(db,b);
    }
    static AtomNetSessionR30 session(){
        ReplayDatasetR27 d=data();
        return AtomNetSessionR30.causal(AtomInputPlanR23.prepare(d,d.knownAtR31[81]),233);
    }
    @Test public void freezeTenCompleteHeadsAndReopenWithLateLabels()throws Exception{
        AtomNetSessionR30 state=session();String ns=state.datasetHash;
        File file=File.createTempFile("atom-cut-",".db",androidx.test.core.app.ApplicationProvider.getApplicationContext().getCacheDir());
        long cutoff=open(720)-15000;
        try{
            byte[] blob;String hash;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                schema(db);
                for(int i=0;i<30;i++)settle(db,state,i,10,true,open(i)+1100);
                settle(db,state,30,9,true,open(30)+1100);
                settle(db,state,31,10,false,open(31)+1100);
                settle(db,state,32,10,true,open(32)+1100);
                settle(db,state,33,10,true,cutoff);
                AtomPredrawR24.Inputs v=values(true);
                AtomPredrawR24.calibrate(db,ns,window(),FIRST+720,cutoff,v);
                assertTrue(v.cut.fresh);assertEquals(31,v.cut.fit.complete);
                assertEquals(4,v.cut.fit.powers[0]);assertEquals(31,v.priorN[0]);assertEquals(31,v.priorHits[0]);
                ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                v.cut.stage(batch);apply(db,batch);
                blob=v.encode();hash=v.calibration;
                assertEquals("1",count(db,CUT));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file.getAbsolutePath(),null,SQLiteDatabase.OPEN_READWRITE)){
                AtomPredrawR24.Inputs restored=AtomPredrawR24.Inputs.decode(blob);
                restored.cutoff=cutoff;restored.receipt=HashingSU1.text("fixture720");
                restore(db,ns,label(720),restored);
                assertEquals(hash,restored.cut.hash);assertFalse(restored.cut.fresh);
                assertEquals(31,restored.cut.fit.complete);
                assertThrows(IllegalArgumentException.class,()->restore(db,"wrong",label(720),restored));
                settle(db,state,34,10,true,cutoff+5000);
                ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
                for(int j=0;j<10;j++)AtomPredrawR24.feedback(b,state,label(720),restored,j,j,237,open(720)+2000);
                apply(db,b);
                settle(db,state,721,10,true,open(721)+1300);
                assertEquals("1",count(db,CUT));
                try(Cursor c=db.rawQuery("SELECT count(*),min(fit_n),max(fit_n),count(class_loss),"
                        +"count(action_probability),sum(action_n),count(frequency_probability),min(fit_hash),max(fit_hash)"
                        +" FROM "+SCORE+" WHERE role='RESEARCH_CHECK'",null)){
                    assertTrue(c.moveToFirst());assertEquals(20,c.getInt(0));assertEquals(31,c.getInt(1));
                    assertEquals(31,c.getInt(2));assertEquals(20,c.getInt(3));assertEquals(2,c.getInt(4));
                    assertEquals(60,c.getInt(5));assertEquals(20,c.getInt(6));
                    assertEquals(hash,c.getString(7));assertEquals(hash,c.getString(8));
                }
                Map<String,Object> view=report(db);
                assertEquals(false,view.get("formalAuthority"));assertEquals(hash,view.get("fitHash"));
                assertEquals(31,view.get("completeCalibrationIssues"));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("UPDATE "+CUT+" SET high=0"));
                assertThrows(android.database.sqlite.SQLiteException.class,()->db.execSQL("DELETE FROM "+SCORE));
                restored.calibration=HashingSU1.text("stale");
                assertThrows(IllegalArgumentException.class,()->restore(db,ns,label(720),restored));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
