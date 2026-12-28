package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardChain35Test.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.file;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;

/** Exercise inconsistent producer inputs before packing. The real writer creates every receipt. */
public final class CardBudgetRecovery35Test {
    interface Fault {void inject(CardFactoryR35 f);}
    private static void check(String name,Fault fault)throws Exception{
        check(name,fault,true);
    }
    private static void check(String name,Fault fault,boolean visibleInReport)throws Exception{
        var d=data(false);
        var window=CardWindowR35.first(d,SplitR27.of(d,null));
        File path=file();
        try {
            String receipt;
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
                CardLedgerR35.ensure(db);
                var history=CardPublicationR35.open(db,window,SOURCE,4,null);
                var f=new CardFactoryR35(window,history,SOURCE,4);
                f.run();
                assertEquals("REVERT_FIXED_NO_EVIDENCE",f.outcome);
                assertEquals(8,f.trials.size());
                fault.inject(f);
                var prepared=new CardPublicationR35.Prepared(f);
                receipt=prepared.receipt;
                var batch=new ResearchWriteQueueR27.Batch();
                prepared.append(batch);
                apply(db,batch,true);
            }
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals(receipt,new CardPublicationR35.Tail(db).receipt);
                assertEquals("8",value(db,"SELECT count(*) FROM "+CardLedgerR35.TRIAL));
                if(visibleInReport){
                    var report=CardReportR35.capture(db,true,null);
                    assertEquals(name,"SOURCE_CHANGED",report.get("state"));
                    assertFalse(report.containsKey("allocation"));
                    assertFalse(report.containsKey("arms"));
                }
                try {
                    var history=CardPublicationR35.open(db,window,SOURCE,4,null);
                    fail(name+" reached generation "+(history.round+1)+" weights="+Arrays.toString(history.plan.weight));
                } catch(IllegalArgumentException rejected) {
                    assertEquals("R35_CARD_INPUT",rejected.getMessage());
                    System.out.println("SYNTHETIC_SCHEDULE_REJECT "+name);
                }
                assertEquals(receipt,new CardPublicationR35.Tail(db).receipt);
                assertEquals("8",value(db,"SELECT count(*) FROM "+CardLedgerR35.TRIAL));
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
            }
        } finally { SQLiteDatabase.deleteDatabase(path); }
    }

    @Test public void aDifferentWeightWithoutWinsCannotFundTheNextRound()throws Exception{
        check("unearned budget",f->{
            int[] next=CardFactoryR35.Plan.neutral();
            next[3]=4;
            f.next=new CardFactoryR35.Plan(next,0);
        });
    }
    @Test public void everyExecutedSlotMustMatchItsOwnFirstUpdate()throws Exception{
        check("swapped first fits",f->{
            var a=f.fixed.get(3);
            var b=f.active.get(1);
            String first=a.execution;
            a.execution=b.execution;
            b.execution=first;
        },false); // Verifying a numerical update belongs to cold recovery, never to a report.
    }
    @Test public void rejectAnInventedBlockNetEvenWhenThePolicyDoesNotChange()throws Exception{
        check("invented final segment",f->f.adaptiveNet[CardWindowR35.BLOCKS-1]+=7);
    }
    @Test public void declaredFixedScheduleMustMatchAllDraws()throws Exception{
        check("different fixed draw",f->{
            int used=f.fixed.get(0).model.law.ordinal();
            f.standard[used]--;
            f.standard[(used+1)%f.standard.length]++;
        });
    }
    @Test public void aFailedRoundCannotRequestAnUnpaidGenerator()throws Exception{
        check("unpaid request",f->{f.bonus[0]=1;f.outcome="RESERVE_EXPLORATION";});
    }
    @Test public void aNaiveControlCannotReportARepricedForecast()throws Exception{
        check("changed naive forecast",f->f.active.get(0).naive.q[0]=.99);
    }
    @Test public void equalBudgetsCannotReportDifferentOrderedDraws()throws Exception{
        check("invented changed slot",f->f.changed++);
    }
}
