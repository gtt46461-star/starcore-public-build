package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.ReportResearchConsumptionR343.*;

public final class GrantConsumption35Test {
    private static Map<String,Object> inspect(SQLiteDatabase db,String id){
        var data=new LinkedHashMap<String,Object>();
        var captured=capture(db);
        data.put("lifecycleEvidenceR31",Map.of("researchConsumptionR343",Map.of("value",captured)));
        return view(data,id);
    }
    private static void execution(SQLiteDatabase db,GrantR24 grant,int seq,boolean pressure,long cpu,int units,long at){
        var claim=new RuntimeCoordinatorR26.Claim(TASK,SESSION,9,0);
        var x=new ExecutionGrantR24(grant,9,seq,pressure,2,"NORMAL",false);
        x.finish(cpu,units>0?ResearchPoolR27.Outcome.progress(units,seq):ResearchPoolR27.Outcome.idle("WAIT",0,0),null,at);
        ledger(db,claim,x);ledger(db,claim,x);
    }
    @Test public void changedGrantNeedsItsOwnLaterPaidWorkerReceipt()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        String action;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var data=schema(db);
                var budget=publish(db,data,false,200000000,2000000);
                apply(db,plan(db,budget));
                var grant=GrantR24.admitted(db,budget,SESSION,TASK);
                action=grant.action;assertNotNull(action);
                var allocated=inspect(db,"R16");
                assertEquals(1L,allocated.get("nonBornLowerBound"));
                assertEquals("an allocation has not run",Boolean.FALSE,consumed(allocated));
                execution(db,grant,1,false,9,1,grant.prepared-1);
                execution(db,grant,2,false,0,1,System.currentTimeMillis());
                execution(db,grant,3,true,80000,1,System.currentTimeMillis());
                execution(db,grant,4,false,3000,0,System.currentTimeMillis());
                assertEquals(Boolean.FALSE,consumed(inspect(db,"R16")));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var grant=GrantR24.prior(db,SESSION,TASK);
                assertEquals(action,grant.action);
                execution(db,grant,5,false,9000,2,System.currentTimeMillis());
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var proof=inspect(db,"R16");assertEquals(Boolean.TRUE,consumed(proof));
                var use=object(proof.get("verifiedWorkR35"));
                assertEquals(action,use.get("action"));assertEquals(5L,use.get("seq"));
                assertEquals(2L,use.get("units"));assertEquals(9000L,use.get("cpuNs"));
                assertEquals("5",ResearchDutyR24AndroidTest.value(db,"SELECT count(*) FROM "+GrantR24.EXEC));
                for(String view:List.of("R11","R14","R18"))assertNull(consumed(inspect(db,view)));
            }
            // Corrupt only a private copy by appending a row with a changed sequence and
            // the original proof. The existing execution and all immutable guards remain.
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("INSERT INTO "+GrantR24.EXEC+" SELECT grant_id,fence,seq+1,granted,pressure,"+
                        "parallelism,heat,cpu_ns,units,outcome,artifact,executed,proof FROM "+GrantR24.EXEC+" WHERE seq=5");
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var proof=inspect(db,"R16");
                assertEquals(1L,proof.get("nonBornLowerBound"));
                assertNull(consumed(proof));assertFalse(proof.containsKey("verifiedWorkR35"));
                assertEquals("6",ResearchDutyR24AndroidTest.value(db,"SELECT count(*) FROM "+GrantR24.EXEC));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
