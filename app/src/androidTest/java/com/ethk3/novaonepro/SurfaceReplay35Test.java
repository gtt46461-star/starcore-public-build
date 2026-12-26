package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.DeferredEvidenceSnapshotR36.*;

public final class SurfaceReplay35Test {
    static V51RuntimeResult runNumerical(boolean equal){
        var r=request(TARGET,P+200,P+60000);
        var input=V51RuntimeInputR36.freeze(rows(BASE,64),r);
        var frames=input.frozenFramesR36();
        var ctx=AnalysisSealR35.context(input,r,ModelBundleRuntimeR932.current().hash);
        var engine=new V51PermutationFeatureEngine();
        var features=engine.build(ctx,frames);
        var prev=V51RuntimeOrchestrator.previousFeatures(engine,frames,r.requestAt);
        var states=new V51StateTrajectoryEngine().buildAudited(features,prev).states;
        var model=new V51PermutationNumberModelEngine().predict(features,states,frames);
        if(equal)for(double[] row:model.matrix.probability)Arrays.fill(row,.1d);
        var consensus=new V51EffectiveConsensusEngine().evaluate(model.experts,states,new V51ExpertRegretEngine());
        var actions=new V51PositionActionBuilder().build(model.matrix,states,consensus);
        var funnel=new K3FunnelOrchestrator().evaluate(model.matrix,actions);
        var meta=new V51ActionMetaFeatureEngine().build(actions,features,states,model.experts,model.gateWeight,consensus);
        var ranked=V51RuntimeOrchestrator.rankK3DiagnosticActionsF06(actions,meta);
        var selected=new V51Models.SelectedActionEnvelope(ctx,ranked.rankOne,Double.NaN,null,null,V51Enums.Lane.HOLD,0,0,
                V51ChecksumEngine.sha256("synthetic-test-no-contract"));
        return new V51RuntimeResult(true,ctx,features,states,model,consensus,funnel,ranked.ranked,selected,null,null,
                "NUMERICAL_TEST_NO_AUTHORITY",0,ranked.checksum);
    }
    static Snapshot original(boolean equal){
        var result=runNumerical(equal);
        var encoded=encodeRuntimeResult(result,null,K3ActionSpaceEngine.actionSpaceHash(result.actions));
        Snapshot restored=decode(encoded.bytes);
        assertEquals(100,restored.numbers.size());
        assertEquals(1200,restored.actions.size());
        assertEquals(restored.actionSpaceHash,K3ActionSpaceEngine.actionSpaceHash(restored.positionActions()));
        return restored;
    }
    static Method method(String name,Class<?>... tail){
        try{
            Class<?>[] types=new Class<?>[tail.length+2];types[0]=SQLiteDatabase.class;types[1]=Snapshot.class;
            System.arraycopy(tail,0,types,2,tail.length);
            Method m=DeferredEvidenceWriterR36.class.getDeclaredMethod(name,types);
            m.setAccessible(true);return m;
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static void invoke(Method insert,Object... args){
        try{insert.invoke(null,args);}
        catch(InvocationTargetException e){
            if(e.getCause() instanceof RuntimeException)throw (RuntimeException)e.getCause();
            throw new AssertionError(e.getCause());
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static void fill(SQLiteDatabase db,Snapshot s){
        var number=method("insertNumber",NumberRow.class);
        var action=method("insertAction",ActionRow.class);
        var best=method("insertPositionSummary",int.class);
        var funnel=method("insertFunnel",int.class);
        tx(db,()->{
            V51Repository.ensure(db);
            for(var row:s.numbers)invoke(number,db,s,row);
            for(var row:s.actions)invoke(action,db,s,row);
            for(int i=1;i<=10;i++){invoke(best,db,s,i);invoke(funnel,db,s,i);}
            invoke(method("insertPermutation"),db,s);
        });
    }
    @Test public void duplicateNumberWithChangedRawScoreOrExpertMustNotBeAcceptedAsReplay(){
        var s=original(false);
        try(var db=SQLiteDatabase.create(null)){
            fill(db,s);
            assertEquals("100",text(db,"SELECT COUNT(*) FROM "+V51Repository.NUMBER));
            assertEquals("1200",text(db,"SELECT COUNT(*) FROM "+V51Repository.ACTION_SPACE));
            var first=s.numbers.get(0);var number=method("insertNumber",NumberRow.class);
            invoke(number,db,s,first);
            db.execSQL("UPDATE "+V51Repository.NUMBER+" SET raw_score=raw_score+0.01,expert_hash=? WHERE position=? AND number=?",
                    new Object[]{V51ChecksumEngine.sha256("foreign"),first.position,first.number});
            System.out.println("SYNTHETIC deferred originalRaw="+first.rawScore+" alteredRaw="+
                    text(db,"SELECT raw_score FROM "+V51Repository.NUMBER+" WHERE position=1 AND number=1")+
                    " actions="+text(db,"SELECT COUNT(*) FROM "+V51Repository.ACTION_SPACE));
            assertThrows(IllegalStateException.class,()->invoke(number,db,s,first));
        }
    }
    static void wal(SQLiteDatabase db)throws Exception{
        try{
            assertEquals(true,SQLiteDatabase.class.getMethod("enableWriteAheadLogging").invoke(db));
        }catch(NoSuchMethodException jdbc){assertEquals("wal",text(db,"PRAGMA journal_mode=WAL"));}
    }
    @Test public void freshConnectionChecksAll1321OriginalsReopensAndFencesConcurrentWrites()throws Exception{
        File file=File.createTempFile("rows35",".db");
        var s=original(true);
        for(var n:s.numbers)assertEquals(n.number,n.rank);
        for(var a:s.actions)assertEquals(.30,a.rawActionP,1e-12);
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                wal(db);fill(db,s);SurfaceReplayR35.verifyRows(db,s);
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                wal(db);
                var cells=decode(encode(s));
                try(var proof=new SurfaceReplayR35(file,cells)){
                    tx(db,()->proof.require(db));
                    db.execSQL("UPDATE "+V51Repository.ACTION_SPACE+" SET rank_score=rank_score+0.125 WHERE rank_no=642");
                    assertThrows(IllegalStateException.class,()->tx(db,()->proof.require(db)));
                    assertThrows(IllegalStateException.class,()->SurfaceReplayR35.verifyRows(db,cells));
                    assertTrue(DeferredEvidenceWriterR36.transientResourceFailure(SurfaceReplayR35.WAIT));
                }
                for(var a:cells.actions)if(a.rank==642)db.execSQL("UPDATE "+V51Repository.ACTION_SPACE+
                        " SET rank_score=? WHERE rank_no=642",new Object[]{a.rankScore});
                for(String sql:new String[]{
                    "UPDATE v51_number_event SET expert_hash='bad' WHERE number_rank=3",
                    "UPDATE v51_number_event SET number_p=number_p+0.00001 WHERE number=8",
                    "UPDATE v51_position_action SET n4=99 WHERE position=4",
                    "UPDATE v57_k3_funnel_trace SET final3='10,09,08' WHERE position=8",
                    "UPDATE v51_permutation_matrix SET map_blob='other'",
                    "UPDATE v57_k3_action_space_1200 SET meta_blob='0' WHERE rank_no=1200"}){
                    db.beginTransaction();
                    try{
                        db.execSQL(sql);
                        assertThrows(sql,IllegalStateException.class,()->SurfaceReplayR35.verifyRows(db,cells));
                    }finally{db.endTransaction();}
                }
                db.execSQL("UPDATE v57_k3_action_space_1200 SET hit_label=1 WHERE rank_no=3");
                try(var proof=new SurfaceReplayR35(file,cells)){
                    tx(db,()->proof.require(db));
                    System.out.println("SYNTHETIC complete surface numbers=100 summaries=10 funnels=10 permutation=1 orderedActions=1200 changesRejected=7 hash="+cells.actionSpaceHash);
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void coherentRowsCannotReadPastCompressedEndOrContainWrongProbabilityRanks()throws Exception{
        Snapshot s=original(true);
        byte[] bytes=encode(s);
        assertThrows(IllegalStateException.class,()->decode(Arrays.copyOf(bytes,bytes.length-1)));
        assertThrows(IllegalArgumentException.class,()->decodeCached(bytes,V51ChecksumEngine.sha256("wrong hash")));
        List<NumberRow> rows=new ArrayList<>(s.numbers);
        NumberRow first=rows.get(0);
        rows.set(0,new NumberRow(1,1,first.rawScore,first.probability,2,first.stateId,first.domainId,first.expertHash));
        Snapshot duplicate=new Snapshot(s.targetIssue,s.baseIssue,s.historyHash,s.bundleHash,s.contractHash,s.actionSpaceHash,
                s.recordHash,s.permutationBlob,s.permutationHash,s.permutationRowError,s.permutationColumnError,s.permutationIterations,
                s.permutationConverged,s.permutationUsedFallback,s.permutationMapBlob,rows,s.actions,s.proofs,s.spans);
        assertThrows(IllegalStateException.class,()->encode(duplicate));
    }
}
