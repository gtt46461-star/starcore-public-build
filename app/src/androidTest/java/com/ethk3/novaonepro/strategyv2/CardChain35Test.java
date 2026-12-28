package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.io.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.CardLedgerR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;

public final class CardChain35Test {
    static final String SOURCE="CARD_CHECK_IN_ISOLATED_FILE";
    static ReplayDatasetR27 data(boolean signal){
        var list=new ArrayList<ReplayDatasetR27.Row>();
        var rng=new StatsR27.SplitMix(709);
        for(int i=0;i<5000;i++){
            long ordinal=720L*3000+i;
            String issue=TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
            long open=StageClock.due(issue);
            var y=ReplayDatasetR27.randomPermutation(rng);
            if(signal&&i>0){
                int token=list.get(i-1).numbers[1];
                for(int p=0;p<10;p++)if(y[p]==token){y[p]=y[0];y[0]=token;break;}
            }
            list.add(new ReplayDatasetR27.Row(issue,ordinal,y,open,open+900,ReplayDatasetR27.READER_ABI_R35,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(list);
    }
    static void apply(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,boolean commit)throws Exception{
        db.beginTransaction();
        try{
            ResearchWriteQueueR27.execute(db,batch,"R35_CARD_TRANSACTION");
            if(commit)db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void check(SQLiteDatabase db,String why){
        try{
            db.execSQL(why);fail(why);
        }catch(RuntimeException expected){assertTrue(expected.toString(),expected.toString().contains("R35_RECEIPT_IMMUTABLE"));}
    }
    @Test public void stateAndScheduleTravelTogetherAndNoSignalRestoresTheDefault()throws Exception{
        var d=data(false);var w=first(d,SplitR27.of(d,null));
        File file=file();
        try{
            String prior="";
            for(int i=0;i<3;i++)try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                CardLedgerR35.ensure(db);
                var h=CardPublicationR35.open(db,w,SOURCE,4,null);
                assertEquals(i,h.round);assertEquals(prior,h.parentDigest);
                assertEquals(new CardFactoryR35.Plan().key,h.plan.key);
                var f=new CardFactoryR35(w,h,SOURCE,4);
                f.run();
                assertEquals("REVERT_FIXED_NO_EVIDENCE",f.outcome);
                assertEquals(f.prior.key,f.next.key);
                assertEquals(Math.min(2,i+1),f.next.strikes);
                var prepared=new CardPublicationR35.Prepared(f);
                var batch=new ResearchWriteQueueR27.Batch();
                prepared.append(batch);
                var plan=new EvolutionPublicationSqlR31.Plan(db,batch.ops);
                assertEquals(2,plan.ordered.size());
                apply(db,batch,false);
                assertEquals(prior,new CardPublicationR35.Tail(db).receipt);
                apply(db,batch,true);
                prior=prepared.receipt;
                assertEquals(prior,new CardPublicationR35.Tail(db).receipt);
                try{apply(db,batch,true);fail("duplicate allocation");}
                catch(IllegalStateException expected){assertEquals("R35_CARD_STALE_PUBLICATION",expected.getMessage());}
                assertEquals(""+(8*(i+1)),value(db,"SELECT count(*) FROM "+TRIAL));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
                var report=CardReportR35.capture(db,true,null);
                assertEquals("RECORDED_TRAIN_ONLY",report.get("state"));
                assertEquals("REVERT_FIXED_NO_EVIDENCE",report.get("reason"));
                assertEquals(f.next.key,report.get("nextPlan"));
                assertEquals(prior,new CardPublicationR35.Tail(db).receipt);
                android.os.CancellationSignal signal=new android.os.CancellationSignal();
                signal.cancel();
                assertThrows(android.os.OperationCanceledException.class,
                        ()->CardReportR35.capture(db,true,signal));
                assertEquals(prior,new CardPublicationR35.Tail(db).receipt);
                check(db,"UPDATE "+EPOCH+" SET result='SUCCESS'");
                check(db,"DELETE FROM "+TRIAL);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var h=CardPublicationR35.open(db,w,SOURCE,4,null);
                assertEquals(3,h.round);
                var changed=CardPublicationR35.open(db,w,SOURCE+"_new",4,null);
                assertEquals(0,changed.round);assertTrue(changed.parents.isEmpty());
                assertEquals(h.next,changed.next);assertEquals(prior,changed.parentDigest);
                d.draws[w.base+73][0]=0;
                try{CardPublicationR35.open(db,w,SOURCE,4,null);fail("amended prefix");}
                catch(IllegalArgumentException expected){assertEquals("R35_CARD_INPUT",expected.getMessage());}
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
