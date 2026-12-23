package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.*;

/** All openings and times are isolated fixtures. No qualification or formal results. */
@RunWith(AndroidJUnit4.class)
public final class AtomTrafficR24AndroidTest {
    private static void init(SQLiteDatabase db){
        schema(db);
        for(String ddl:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(ddl);
        db.execSQL("INSERT INTO r30_live_source_revision VALUES(1,234)");
    }
    private static void insert(SQLiteDatabase db,String issue,long open){
        db.execSQL("INSERT INTO draws VALUES(?,?,?,0,1,2,3,4,5,6,7,8,9,10)",
                new Object[]{issue,open,open+150});
    }
    private static OnlineResearchWindowR30R1.Label label(String issue,long open,String status){
        String h=HashingSU1.text("R815_DRAW_V2|"+issue+"|1|2|3|4|5|6|7|8|9|10");
        return new OnlineResearchWindowR30R1.Label(issue,open,open+150,null,h,h,open+200,status);
    }
    @Test public void anExistingRowEvenIfTornCannotTakeANewerModel(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            init(db);
            long open=BASE;
            assertNull(AtomTrafficR24.pending(db,9,open));
            insert(db,"202612231440",open);
            var slot=AtomTrafficR24.pending(db,9,open+1234);
            assertEquals("202612240001",slot.target);
            db.execSQL("INSERT INTO r30_atomnet_forecast VALUES(?,?,?,?,?,?,?,?)",new Object[]{
                slot.target,1,HashingSU1.text("model"),9,"[]",.3,open+500,slot.deadline});
            assertNull(AtomTrafficR24.pending(db,10,open+2000));
            insert(db,slot.target,slot.deadline);
            assertEquals("202612240002",AtomTrafficR24.pending(db,10,slot.deadline+2000).target);
            db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{slot.target});
            assertNull(AtomTrafficR24.pending(db,10,slot.deadline+2000));
        }
    }
    @Test public void onlyTheLabelCanUseABoundedReadAndTheOriginalStillCoversAllTen()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            init(db);
            long start=TargetIssueResolver.sequenceOrdinalSU1("202612231401");
            int n=AtomReplayR27.HISTORY+65;
            db.beginTransaction();
            try{
                for(int i=0;i<n;i++)insert(db,TargetIssueResolver.fromSequenceOrdinalSU1(start+i),BASE+60000L*i);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            long open=BASE+(n-1)*60000L;
            var y=label(TargetIssueResolver.fromSequenceOrdinalSU1(start+n-1),open,"COMPLETED");
            var history=AtomTrafficR24.labelRows(db,y,null);
            int j=history.size()-1;
            assertEquals(480,j);
            var original=AtomReplayR27.buildAsOf(history,j,open-5000);
            assertEquals(480,original.frame.from);assertEquals(10,original.frame.rows());
            var input=AtomPredrawR24.Inputs.from(original.frame);
            var d=data();
            var state=AtomNetSessionR30.rankedR24(AtomInputPlanR23.prepare(d,d.knownAtR31[81]),233);
            var window=new OnlineResearchWindowR30R1.Window(HashingSU1.text("slot"),start,start+1439,BASE-10000);
            y=new OnlineResearchWindowR30R1.Label(y.issue,y.open,y.seen,window,y.drawHash,y.settlementHash,y.settledAt,"COMPLETED");
            var batch=new ResearchWriteQueueR27.Batch();
            AtomPredrawR24.stage(batch,state,history,j,original,input,open-5000,open+300,open,234,1,window,null);
            apply(db,batch);
            var stored=AtomPredrawR24.load(db,state,y);
            assertNotNull(stored);assertFalse(stored.live);
            assertEquals(input.receipt,stored.receipt);
            int count=0;
            for(int k=0;k<10;k++){
                var actual=AtomTrafficR24.labelRows(db,y,stored);
                count+=actual.size();assertEquals(1,actual.size());
                assertEquals(y.issue,actual.issues[0]);
                assertArrayEquals(history.draws[j],actual.draws[0]);
                assertArrayEquals(input.values[k],stored.values[k],0.);
            }
            assertEquals(10,count);
            assertEquals("0",count(db,"r24_atom_feedback"));
        }
    }
    @Test public void mismatchedOrReorderedOpeningsHaveNoLabel(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            init(db);
            String issue="202606010081";
            var y=label(issue,BASE,"COMPLETED");
            insert(db,"202606010080",BASE-60000);
            assertNull(AtomTrafficR24.labelRows(db,y,null));
            insert(db,issue,BASE);
            assertNotNull(AtomTrafficR24.labelRows(db,y,null));
            assertNull(AtomTrafficR24.labelRows(db,label(issue,BASE+1,"COMPLETED"),null));
            assertNull(AtomTrafficR24.labelRows(db,label(issue,BASE,"PENDING"),null));
            db.execSQL("UPDATE draws SET n1=2,n2=1 WHERE issue=?",new Object[]{issue});
            assertNull(AtomTrafficR24.labelRows(db,y,null));
            db.execSQL("UPDATE draws SET n1=1 WHERE issue=?",new Object[]{issue});
            assertNull(AtomTrafficR24.labelRows(db,y,null));
        }
    }
}
