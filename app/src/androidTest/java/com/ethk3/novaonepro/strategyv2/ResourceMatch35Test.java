package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24AndroidTest.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

/** Real committed budget and completed traces. Row faults use only this
 * disposable synthetic database, after enrollment and before publishing. */
public final class ResourceMatch35Test {
    private static final String BIRTH=GrantR24.CHILD;
    private static String children(int i,String column){
        return "SELECT "+column+" FROM "+BIRTH+" ORDER BY child LIMIT 1 OFFSET "+i;
    }
    private static void run(String fault)throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            String damaged;GrantR24 grant;
            long train,select;
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var data=schema(db,true);var b=publish(db,data,false,200000000,2000000);
                apply(db,plan(db,b),true);grant=GrantR24.admitted(db,b,SESSION,TASK);
                for(String sql:RuntimeSchemaR26.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
                var claim=new RuntimeCoordinatorR26.Claim(TASK,SESSION,18,0);
                claim.executionR24=new ExecutionGrantR24(grant,18,7,false,2,"NORMAL","MIXED".equals(fault));
                var pending=new ArrayList<EvolutionLoopR27.Pending>();
                try(var cache=new FeatureCacheR27(data);var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),cache,null,()->0L)){
                    var ctx=loop.context();
                    train=data.ordinals[ctx.split.trainTo-1];select=data.ordinals[ctx.split.selectTo-1];
                    var birth=new ResearchWriteQueueR27.Batch();
                    for(int n=1;n<=3;n++){
                        var p=new EvolutionLoopR27.Pending();
                        p.spec=LineageLedgerR24AndroidTest.signal(n);
                        p.state="BORN";p.tau=ctx.temperature(p.spec);p.trace=ctx.selectTrace(p.spec,p.tau);
                        pending.add(p);
                        birth.add("INSERT INTO r27_policy(policy_hash,spec_json,idea_family,birth_generation,birth_issue,dataset_hash,state,state_reason,created_at,updated_at) "+
                                "VALUES(?,?,?,?,?,?,'BORN','CONTROLLED',?,?)",p.spec.policyHash(),p.spec.fullJson(),p.spec.meta.idea,
                                8,"202603050010",data.datasetHash,4000L,4000L);
                        String key=p.spec.policyHash();
                        birth.add(StoreR27.R26_EVOLUTION_INSERT,"R27:"+RuntimeR27.LOOP+":BORN:"+key,
                                "R27_"+RuntimeR27.LOOP+"_G8",key,"","SEED","TEST",key,1);
                    }
                    RuntimeCoordinatorR26.bindBackgroundClaim(claim);
                    try{
                        var keys=ExecutionGrantR24.births(birth,pending,data.datasetHash,8,grant.token);
                        if("NO_OWNER".equals(fault)){
                            // An in-flight legacy birth predates enrollment.
                            ReplayGrantR35.enroll(birth,keys.subList(0,2),data.datasetHash,8);
                        }else ReplayGrantR35.enroll(birth,keys,data.datasetHash,8);
                        apply(db,birth,true);
                        claim.executionR24.finish(10000,ResearchPoolR27.Outcome.progress(1,3),null,System.currentTimeMillis());
                        ledger(db,claim,claim.executionR24);
                    }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
                    damaged="NO_OWNER".equals(fault)?pending.get(2).spec.policyHash():value(db,children(1,"child"));
                    String key=" WHERE child='"+damaged+"'";
                    switch(fault){
                        case "MISSING":db.execSQL("DELETE FROM "+BIRTH+key);break;
                        case "CONFLICT":db.execSQL("UPDATE "+BIRTH+" SET train_through=7,select_through=9,trained=10000"+key);break;
                        case "MOVED":db.execSQL("UPDATE "+BIRTH+" SET seq=seq+1"+key);break;
                        case "REPLAY":db.execSQL("UPDATE "+BIRTH+" SET train_through=?,select_through=?,trained=10000"+key,new Object[]{train,select});break;
                    }
                    var trainRows=new ResearchWriteQueueR27.Batch();
                    ExecutionGrantR24.trained(trainRows,pending,ctx,8);
                    if("COUNT".equals(fault)){
                        db.execSQL("CREATE TRIGGER skip_update BEFORE UPDATE ON "+BIRTH+
                                " WHEN OLD.child='"+damaged+"' BEGIN SELECT RAISE(IGNORE); END");
                        var mismatch=assertThrows(IllegalArgumentException.class,()->apply(db,trainRows,true));
                        assertEquals("R24_RESOURCE_FIT_WRITE",mismatch.getMessage());
                        assertEquals("0",value(db,"SELECT count(*) FROM "+BIRTH+" WHERE trained IS NOT NULL"));
                        assertEquals("0",value(db,"SELECT count(*) FROM r35_grant_fit"));
                        db.execSQL("DROP TRIGGER skip_update");
                    }
                    if("READ".equals(fault)){
                        db.execSQL("CREATE TRIGGER move_update AFTER UPDATE ON "+BIRTH+
                                " WHEN OLD.child='"+damaged+"' BEGIN UPDATE "+BIRTH+" SET fence=fence+1 WHERE child=OLD.child; END");
                        var mismatch=assertThrows(IllegalArgumentException.class,()->apply(db,trainRows,true));
                        assertEquals("R24_RESOURCE_REPLAY_ORIGIN_CONFLICT",mismatch.getMessage());
                        assertEquals("0",value(db,"SELECT count(*) FROM "+BIRTH+" WHERE trained IS NOT NULL"));
                        assertEquals("0",value(db,"SELECT count(*) FROM r35_grant_fit"));
                        db.execSQL("DROP TRIGGER move_update");
                    }
                    apply(db,trainRows,false);
                    int original=Arrays.asList("CONFLICT","REPLAY").contains(fault)?1:0;
                    assertEquals(""+original,value(db,"SELECT count(*) FROM "+BIRTH+" WHERE trained IS NOT NULL"));
                    apply(db,trainRows,true);
                    String before=value(db,"SELECT group_concat(trained) FROM "+BIRTH);
                    apply(db,trainRows,true);
                    assertEquals(before,value(db,"SELECT group_concat(trained) FROM "+BIRTH));
                    if("CONFLICT".equals(fault))assertEquals("7",value(db,"SELECT train_through FROM "+BIRTH+key));
                    if("MOVED".equals(fault))assertEquals("0",value(db,"SELECT count(*) FROM "+BIRTH+key+" AND trained IS NOT NULL"));
                    if("REPLAY".equals(fault))assertEquals("10000",value(db,"SELECT trained FROM "+BIRTH+key));
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                assertEquals("NO_OWNER".equals(fault)?"2":"3",value(db,"SELECT count(*) FROM r35_grant_origin WHERE grant_id="+grant.id+" AND fence=18 AND seq=7"));
                assertEquals("3",value(db,"SELECT count(*) FROM r35_grant_fit WHERE train_through="+train+" AND select_through="+select));
                String reason="MOVED".equals(fault)?"OWNER_CHANGED":Arrays.asList("COUNT","READ").contains(fault)?"APPLIED":fault;
                assertEquals(reason,value(db,"SELECT result FROM r35_grant_fit WHERE child='"+damaged+"'"));
                var observed=GrantWindowR24.read(db,grant,true);
                System.out.println("R35_GRANT "+fault+" result="+reason+" window="+observed.data.get("status")+
                        " credited="+observed.trained+" unlinked="+observed.unlinked+" mixed="+observed.mixed);
                if(Arrays.asList("CONFLICT","MIXED","MOVED","MISSING","NO_OWNER").contains(fault)){
                    assertEquals("UNRESOLVED_ATTRIBUTION",observed.data.get("status"));
                    assertNull(observed.yield);
                }
                if(Arrays.asList("CONFLICT","MOVED","MISSING","NO_OWNER").contains(fault))assertEquals(2,observed.trained);
                if("REPLAY".equals(fault))assertEquals(3,observed.trained);
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void legacyBirthKeepsItsTraceWithoutClaimingKnownOwnership()throws Exception{run("NO_OWNER");}
    @Test public void missingBirthCannotDisappearFromWindow()throws Exception{run("MISSING");}
    @Test public void mismatchedOrdinalsRemainQuarantined()throws Exception{run("CONFLICT");}
    @Test public void exactPriorWriteIsNotChargedAgain()throws Exception{run("REPLAY");}
    @Test public void changedSequenceCannotAbsorbTraining()throws Exception{run("MOVED");}
    @Test public void wrongUpdateCountRollsBackTheWholeBatch()throws Exception{run("COUNT");}
    @Test public void reassignmentInsideWriterRollsBackTheWholeBatch()throws Exception{run("READ");}
    @Test public void mixedBirthHasNoYield()throws Exception{run("MIXED");}
}
