package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.CardLedgerR35;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardInputs35.*;

/** Host-only private evidence collector. One invocation owns exactly one
 * generation. The crash injection operates only in its disposable DB. */
public final class CardWriter35 {
    private static final int COUNT=CardFactoryR35.MAX;
    @Test public void dispatchOnce()throws Exception{
        int round=Integer.parseInt(System.getenv("CARD35_ROUND"));
        assertTrue(round>=1&&round<=4);
        if(round==1)create();
        Map<String,Object> doc=base("writer");
        var d=load("history.bin");
        var window=CardWindowR35.first(d,SplitR27.of(d,null));
        assertEquals(doc.get("probe"),window.probe);
        var file=DIR.resolve("controlled.db").toFile();
        if(round==1)assertFalse(file.exists());
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            CardLedgerR35.ensure(db);
            var h=CardPublicationR35.open(db,window,COMMIT,COUNT,null);
            assertEquals(round-1,h.round);
            var f=new CardFactoryR35(window,h,COMMIT,COUNT);
            f.run();
            assertEquals(COUNT,f.active.size());assertEquals(COUNT,f.fixed.size());
            assertEquals(f.firstUse,f.trials.get(0).execution);
            var page=new CardPublicationR35.Prepared(f);
            var batch=new ResearchWriteQueueR27.Batch();page.append(batch);
            var shape=new EvolutionPublicationSqlR31.Plan(db,batch.ops);
            assertEquals(2,shape.ordered.size());
            System.out.println("SYNTHETIC_DISPATCH "+round+" read="+f.prior.key+" next="+f.next.key
                    +" result="+f.outcome+" changed="+f.changed+" seed="+f.seed+" first="+f.firstUse
                    +" paired="+Arrays.toString(f.adaptiveNet)+" fixed="+Arrays.toString(f.fixedNet)
                    +" through="+f.period.last+" donors="+f.nextParents.size());
            if("CRASH_BEFORE_COMMIT".equals(System.getenv("CARD35_FAULT"))){
                assertEquals(2,round);
                db.beginTransaction();
                ResearchWriteQueueR27.execute(db,batch,"R35_CARD_CRASH_FIXTURE");
                assertEquals(page.receipt,new CardPublicationR35.Tail(db).receipt);
                write("rollback.json",Arrays.asList(h.parentDigest,page.receipt,f.firstUse));
                System.out.flush();
                Runtime.getRuntime().halt(71);
            }
            if(round==2){
                assertEquals(Arrays.asList(h.parentDigest,page.receipt,f.firstUse),
                        JsonR27.parse(Files.readString(DIR.resolve("rollback.json"))));
            }
            CardChain35Test.apply(db,batch,true);
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            var rounds=new ArrayList<Map<String,Object>>();
            doc.put("scope","CONTROLLED_3_ROUNDS");doc.put("rounds",rounds);
            CardPublicationR35.Visitor visit=(g,head,records)->{
                if(g>3)return;
                var group=new LinkedHashMap<String,Object>();rounds.add(group);
                if(g==1)doc.put("init",head[12]);
                group.put("read",head[12]);group.put("write",head[13]);group.put("first_use",head[14]);
                group.put("generation",g);group.put("probe",head[6]);
                var rows=new ArrayList<Object>();group.put("trials",rows);
                assertEquals(COUNT*2,records.size());
                for(var record:records){
                    var m=record.model;var r=new LinkedHashMap<String,Object>();rows.add(r);
                    r.put("trial",m.trial);r.put("arm",record.arm);
                    r.put("execution",record.execution);r.put("mechanism",m.law.name());
                    r.put("kernel",m.kernel);r.put("phenotype",m.phenotype);
                    r.put("step",record.stored);r.put("reload",m.state());
                    r.put("status","FITTED");r.put("op",m.operation());r.put("parents",Arrays.asList(m.edges));
                    r.put("actions",record.votes.action);r.put("observation",record.reason);
                }
            };
            var restored=CardPublicationR35.open(db,window,COMMIT,COUNT,round==4?visit:null);
            assertEquals(round,restored.round);
            if(round==4){
                assertEquals(3,rounds.size());write("trace.json",doc);
            }
        }
    }
}
