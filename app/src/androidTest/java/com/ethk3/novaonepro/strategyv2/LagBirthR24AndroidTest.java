package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.ResearchEvolutionStoreR930;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
@SuppressWarnings("unchecked")
public class LagBirthR24AndroidTest {
    private static void execute(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch)throws Exception{
        db.beginTransaction();
        try{ResearchWriteQueueR27.execute(db,batch,"R24_ORIGINAL_BIRTH");db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static void save(ResearchWriteQueueR27.Batch batch,PolicySpecR27 child,ReplayDatasetR27 data){
        batch.add("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",child.policyHash(),child.fullJson(),
                child.meta.idea,7,"",data.datasetHash,"BORN","DEVELOPMENT",1,2);
    }
    static String single(SQLiteDatabase db,String sql,String id){
        try(Cursor c=db.rawQuery(sql,new String[]{id})){
            if(!c.moveToFirst())return null;
            String value=c.getString(0);assertFalse(c.moveToNext());return value;
        }
    }
    static void expectFailure(RunnableEx body,String fragment)throws Exception{
        try{body.run();fail(fragment);}catch(RuntimeException e){assertTrue(e.toString(),e.getMessage().contains(fragment));}
    }
    interface RunnableEx{void run()throws Exception;}
    public static void displayFixture(SQLiteDatabase db)throws Exception{displayFixture(db,"R03");}
    public static void displayFixture(SQLiteDatabase db,String view)throws Exception{
        ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,1400,false);
        ResearchEvolutionStoreR930.createSchema(db);
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            long rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
            Map<String,Object> frame=ResearchObservatoryR30R1.compute(view,ctx,Collections.emptyList(),rev);
            apply(db,ResearchObservatoryR30R1.product(view,view.equals("R03")?"POSITION_COMPATIBILITY":"SET_INTERSECTION_SUPPORT",ctx,rev,frame,13,System.currentTimeMillis()));
        }
    }
    @Test public void chartFallbackNewPolicyAndAtomicEvidence()throws Exception{verify(false);}
    @Test public void matrixPriorityNeverCreditsTheChart()throws Exception{verify(true);}
    static void verify(boolean matrix)throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        try{
            ReplayDatasetR27 data;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                data=PinColdR24AndroidTest.create(db,1400,false);
                ResearchEvolutionStoreR930.createSchema(db);
                for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_policy(")
                        ||sql.startsWith("CREATE TABLE IF NOT EXISTS r27_lineage("))db.execSQL(sql);
            }
            try(FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(data,null),null)){
                String owner;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    long rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    Map<String,Object> report=ResearchObservatoryR30R1.compute("R03",ctx,Collections.emptyList(),rev);
                    apply(db,ResearchObservatoryR30R1.product("R03","POSITION_COMPATIBILITY",ctx,rev,report,13,System.currentTimeMillis()));
                    owner=single(db,"SELECT run_id FROM r30r1_research_measure WHERE measure_key=?","R03");
                    if(matrix){
                        MatrixTensorR30R1.Tensor t=MatrixResearchR30R1.build("CROSS_POSITION_FLOW",ctx,null,rev)
                            .scheduledR24(StatsR27.sha256("controlled-cross"));
                        ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                        MatrixTensorR30R1.append(batch,t,System.currentTimeMillis());apply(db,batch);
                        owner=MatrixTensorR30R1.researchRun(t);
                    }
                }

                String id;
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    ResearchContextR30R1 research=ResearchContextR30R1.read(db,ctx);
                    assertTrue(research.isolatedSourcesR341().toString(),research.sourceRunsR31().contains(owner));
                    IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();
                    c.generation=7;c.research=research;c.evaluation=ctx;
                    BirthGateR27 gate=new BirthGateR27(cache,ctx.split.selectTo);
                    IdeaFamilyR27 family=new IdeaI04CrossPositionR27();
                    StatsR27.SplitMix rnd=new StatsR27.SplitMix(7124);
                    PolicySpecR27 found=null;
                    for(int i=0;i<50;i++){
                        PolicySpecR27 proposed=research.proposeFamilyR31(family,rnd,c);
                        if(proposed!=null&&"RESEARCH_CROSS".equals(proposed.meta.operator)
                                &&gate.checkCandidate(proposed).ok){found=proposed;break;}
                    }
                    assertNotNull(found);
                    final PolicySpecR27 child=found;
                    assertTrue(child.meta.parents.isEmpty());
                    assertNotEquals(child.position,child.ast.kids[0].ints[0]);
                    assertEquals(Collections.singletonList(owner),ResearchContextR30R1.references(child));
                    ResearchWriteQueueR27.Batch stage=new ResearchWriteQueueR27.Batch();
                    id=research.stageBoundR31(stage,child,ctx,1000000,System.currentTimeMillis());
                    apply(db,stage);
                    ResearchWriteQueueR27.Batch born=new ResearchWriteQueueR27.Batch();
                    save(born,child,data);
                    ResearchStoreR30R1.consume(born,id,child.policyHash(),7,"ORIGINAL_BIRTH_GATE",System.currentTimeMillis());
                    expectFailure(()->apply(db,born),"BIRTH_TRANSACTION");
                    assertNull(single(db,"SELECT policy_hash FROM r27_policy WHERE policy_hash=?",child.policyHash()));
                    ResearchWriteQueueR27.Batch prior=new ResearchWriteQueueR27.Batch();
                    save(prior,child,data);apply(db,prior);
                    expectFailure(()->execute(db,born),"BIRTH_NOT_ABSENT");
                    db.execSQL("DELETE FROM r27_policy WHERE policy_hash=?",new Object[]{child.policyHash()});
                    // Reuse a pre-check across separate logical writer invocations.
                    ResearchWriteQueueR27.Batch split=new ResearchWriteQueueR27.Batch();
                    split.before=born.before;execute(db,split);
                    split=new ResearchWriteQueueR27.Batch();split.after=born.after;
                    split.ops.addAll(born.ops);
                    ResearchWriteQueueR27.Batch stale=split;
                    expectFailure(()->execute(db,stale),"BIRTH_CROSSED_TRANSACTION");
                    assertNull(single(db,"SELECT policy_hash FROM r27_policy WHERE policy_hash=?",child.policyHash()));
                    assertEquals("READY",single(db,"SELECT state FROM r30r1_proposal WHERE proposal_id=?",id));
                    execute(db,born);
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    Map<?,?> report=ReportResearchConsumptionR343.read(db,true);
                    assertEquals(report.toString(),"READ_OK",report.get("status"));
                    String key="CONSUMED_BY:"+id;
                    String original=single(db,"SELECT payload_json FROM r30r1_research_measure WHERE measure_key=?",key);
                    assertEquals(owner,single(db,"SELECT run_id FROM r30r1_research_measure WHERE measure_key=?",key));
                    Map row=(Map)JsonR27.parse(original);
                    Map proof=(Map)row.get(FirstBirthR24.KEY);
                    assertEquals("ABSENT",((Map)proof.get("before")).get("state"));
                    assertEquals("BORN",((Map)proof.get("after")).get("policyState"));
                    Map selection=(Map)((Map)row.get("resultContractR31")).get("crossSelectionR24");
                    assertEquals(matrix?LagResearchR24.MATRIX:"R03",selection.get("sourceView"));
                    System.out.println("R24_GC03 "+JsonR27.write(selection));
                    for(int i=0;i<5;i++){
                        Map bad=(Map)JsonR27.parse(original),p=(Map)bad.get(FirstBirthR24.KEY);
                        if(i==0)p.remove("before");
                        if(i==1)((Map)p.get("before")).put("rows",1L);
                        if(i==2)((Map)p.get("after")).put("transaction",StatsR27.sha256("other"));
                        if(i==3)((Map)p.get("after")).put("policyHash",StatsR27.sha256("other"));
                        if(i==4)((Map)((Map)bad.get("resultContractR31")).get("crossSelectionR24")).put("lag",10L);
                        db.execSQL("UPDATE r30r1_research_measure SET payload_json=? WHERE measure_key=?",
                                new Object[]{JsonR27.write(bad),key});
                        assertEquals("INVALID_OR_UNVALIDATED_RECEIPTS_PRESENT",ReportResearchConsumptionR343.read(db,true).get("status"));
                    }
                    db.execSQL("UPDATE r30r1_research_measure SET payload_json=? WHERE measure_key=?",new Object[]{original,key});
                    assertEquals("READ_OK",ReportResearchConsumptionR343.read(db,true).get("status"));
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
