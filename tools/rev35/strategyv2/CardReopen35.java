package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.nio.file.Files;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardInputs35.*;

/** Reopen a completed four-round controlled run with a newer reader. Do not refit it or override its source. */
public final class CardReopen35 {
    @Test public void reconstructBudgetAndDispatchAgainstArchivedInputs() throws Exception {
        var d=load("history.bin");
        var w=CardWindowR35.first(d,SplitR27.of(d,null));
        Map<?,?> manifest=(Map<?,?>)JsonR27.parse(Files.readString(DIR.resolve("manifest.json")));
        assertEquals(w.probe,manifest.get("probe"));
        assertEquals(COMMIT,manifest.get("commit"));
        int count=CardFactoryR35.MAX;
        Set<String> trials=new HashSet<>(),updates=new HashSet<>();
        String[] prior={new CardFactoryR35.Plan().key,""};
        int[] rounds={0};
        var file=DIR.resolve("controlled.db");
        try(var db=SQLiteDatabase.openDatabase(file.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            var h=CardPublicationR35.open(db,w,COMMIT,count,(g,head,records)->{
                assertEquals(++rounds[0],g);
                assertEquals(count*2,records.size());
                assertEquals(prior[0],head[12]);
                assertEquals(prior[1],head[1]);
                prior[0]=(String)head[13];
                prior[1]=(String)head[0];
                int changed=0;
                int[] net=new int[CardWindowR35.BLOCKS];
                for(int i=0;i<count*2;i++){
                    var r=records.get(i);
                    assertTrue(trials.add(r.model.trial));
                    assertTrue(updates.add(r.execution));
                    assertEquals(r.stored,r.model.state());
                    assertEquals(i<count?"FEEDBACK":"FIXED",r.arm);
                    assertEquals(CardWindowR35.READOUT,r.model.updates());
                    if(i<count&&r.model.law!=records.get(i+count).model.law)changed++;
                    for(int t=0;t<CardWindowR35.VALIDATE;t++){
                        int label=r.score.labels[t];
                        if(label>=0)net[t/CardWindowR35.BLOCK]+=(i<count?1:-1)*(10*label-3);
                    }
                }
                assertEquals(changed,((Number)head[17]).intValue());
                if(Arrays.stream(net).min().getAsInt()<0){
                    assertEquals("REVERT_FIXED_WORST_BLOCK",head[15]);
                    assertEquals(new CardFactoryR35.Plan().key,prior[0]);
                }
                System.out.println("SYNTHETIC_COLD_BUDGET round="+g+" decisions="+updates.size()
                        +" changed="+changed+" blockNet="+Arrays.toString(net)+" outcome="+head[15]);
            });
            var report=CardReportR35.capture(db,true,null);
            assertEquals("RECORDED_TRAIN_ONLY",report.get("state"));
            assertEquals(h.plan.key,report.get("nextPlan"));
            assertEquals(h.parentDigest,report.get("receipt"));
            assertEquals(h.parentDigest,new CardPublicationR35.Tail(db).receipt);
            assertEquals(4,h.round);
            assertEquals(4,rounds[0]);
            assertEquals(8*count,updates.size());
            assertEquals(h.plan.key,prior[0]);
            assertEquals(h.parentDigest,prior[1]);
        }
    }
}
