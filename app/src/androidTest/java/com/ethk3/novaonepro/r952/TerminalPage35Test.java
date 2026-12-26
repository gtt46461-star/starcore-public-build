package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.TrainingPagesR24.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.issue;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.sha;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.*;

public final class TerminalPage35Test {
    private static final String CANDIDATE="CP12_TEST",INPUT=sha("training-input"),VALID=issue(420);
    private static final String RECEIPT="research_development_receipt_v2",ART="r952_artifact";
    private static final String JSON="{\"inputHash\":\""+INPUT+"\",\"validationLast\":\""+VALID+"\"}",SEQ=sha(JSON);
    static void schema(SQLiteDatabase db){
        ResearchTaskQueueR967.schema(db);TrainingPagesR24.install(db);TrainingEvidenceR24.install(db);
        OnlineStreamR24.install(db);
        db.execSQL("CREATE TABLE "+ART+"(artifact_hash TEXT PRIMARY KEY,candidate_id,payload_hash,model_payload,"
                +"training_kind,development_receipt_hash,development_sample_n,validation_sample_n,validation_pass,validation_hash)");
        db.execSQL("CREATE TABLE "+RECEIPT+"(receipt_hash TEXT PRIMARY KEY,artifact_hash,protocol_hash,validation_hash,"
                +"receipt_json,validation_json)");
        db.execSQL("CREATE TABLE research_training_protocol_v2(protocol_hash TEXT PRIMARY KEY,candidate_id,input_hash,"
                +"train_n,validation_n,validation_last,model_kind,ast_hash,protocol_json)");
    }
    static String create(SQLiteDatabase db,AtomSpecCP4 spec){
        var ast=PeerFixtureR24.linear(spec).ast;
        var shape=DevelopmentProductionCP12.initialShapeR24(ast,300,42,VALID);
        List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
        for(int t=0;t<420;t++){
            String id=issue(t<300?t:t+1);
            rows.add(new DevelopmentTrainerCP9.Row(id,sha(id),new double[]{(t%19)/19.},new boolean[]{true},1+t%10));
        }
        var data=new DevelopmentTrainerCP9.Dataset(shape,SEQ,INPUT,Collections.singletonList("n0"),
                Collections.singletonList("MASK"),rows,300);
        db.execSQL("INSERT INTO research_training_protocol_v2 VALUES(?,?,?,300,120,?,'SOFTMAX_LINEAR',?,?)",
                new Object[]{SEQ,CANDIDATE,INPUT,VALID,ast.structuralHash,JSON});
        String task=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE",CANDIDATE,issue(421),SEQ,INPUT,"develop");
        var l=ResearchTaskQueueR967.claimFor(db,"TRAIN_CANDIDATE",CANDIDATE,System.currentTimeMillis());
        assertNotNull(l);
        try(var n=ResearchTrainingHookRegistryR952.prepareNumericsCP9(data,null,Long.MAX_VALUE,
                RuntimeMemoryGuardR811.algorithmModelBudget())){
            assertTrue(n.complete());
            var b=ResearchTrainingHookRegistryR952.candidateBatchCP11(l,ast,n,"",0,issue(301),VALID);
            String artifact=sha("CP8_DEV_ARTIFACT|"+CANDIDATE+'|'+SEQ+'|'+b.modelHash+'|'+b.receiptHash);
            var p=new Page(l,NUMERICAL,b.rowCursor,"COMPLETE",artifact);p.insert(db,l);
            long now=System.currentTimeMillis();
            b.progress.insert(db,l,"",b.newCheckpointHash,now);
            db.execSQL("INSERT INTO "+ART+" VALUES(?,?,?,?,'DEVELOPMENT_AST3',?,300,120,1,?)",
                    new Object[]{artifact,CANDIDATE,b.modelHash,b.modelPayload,b.receiptHash,b.validationHash});
            db.execSQL("INSERT INTO "+RECEIPT+" VALUES(?,?,?,?,?,?)",
                    new Object[]{b.receiptHash,artifact,SEQ,b.validationHash,b.receiptJson,b.validationJson});
            b.fit.commit(db,artifact,CANDIDATE,TrainingEvidenceR24.DEV,SEQ,b.receiptHash,b.modelHash,now);
            OnlineStreamR24.remember(db,b.online,artifact);
            ResearchTaskQueueR967.complete(db,l,artifact);
            ResearchTaskQueueR967.enqueue(db,"FREEZE_CANDIDATE",CANDIDATE,l.issue,SEQ,INPUT,artifact);
            p.applied(db);
            db.execSQL("INSERT INTO r31_commit_receipt VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{p.id.commitKey,p.id.payloadHash,p.op,task,l.owner,l.generation,INPUT,b.rowCursor,ABI,1});
            return task;
        }
    }
    private static void run(int fault)throws Exception{
        File f=fresh();String[] saved=new String[1];
        try{
            try(SQLiteDatabase db=open(f)){
                AtomSpecCP4 spec=new PeerFixtureR24(false).spec;
                tx(db,()->{schema(db);saved[0]=create(db,spec);});
                tx(db,()->{
                    if(fault==1)db.execSQL("UPDATE "+ART+" SET model_payload=model_payload||' '");
                    if(fault==2)db.execSQL("UPDATE "+RECEIPT+" SET receipt_json='{}'");
                    if(fault==3)db.execSQL("UPDATE "+RECEIPT+" SET validation_json='{}'");
                    if(fault==4)db.execSQL("DELETE FROM "+TrainingEvidenceR24.FIT);
                    if(fault==5)db.execSQL("DELETE FROM "+TrainingEvidenceR24.PAGE);
                    if(fault==6||fault==7){
                        db.execSQL("DROP TRIGGER "+OnlineStreamR24.VERSION+"_sealed");
                        db.execSQL("UPDATE "+OnlineStreamR24.VERSION+" SET "+(fault==6?"optimizer=zeroblob(length(optimizer))":"steps=steps+1"));
                    }
                    if(fault==8)db.execSQL("UPDATE research_training_protocol_v2 SET protocol_json='{}'");
                    if(fault==9)db.execSQL("UPDATE "+ART+" SET validation_pass=0");
                    if(fault==10)db.execSQL("UPDATE "+ART+" SET model_payload=zeroblob(262145)");
                });
            }
            try(SQLiteDatabase db=open(f)){
                var p=pending(db,saved[0]);
                assertEquals(Receipt.MATCH,p.business(db));
                ResearchTaskQueueR967.Lease[] frozen=new ResearchTaskQueueR967.Lease[1];
                tx(db,()->frozen[0]=ResearchTaskQueueR967.claimFor(db,"FREEZE_CANDIDATE",CANDIDATE,System.currentTimeMillis()));
                assertNotNull(frozen[0]);
                try{requireFreezeReady(db,frozen[0]);fail("published pending result");}
                catch(DevelopmentProductionCP12.Wait expected){assertEquals("R35_WAIT_TRAIN_ACK",expected.reason);}
                var read=p.verified(db);
                assertEquals("fault "+fault,fault==0?Receipt.MATCH:Receipt.OTHER,read);
                tx(db,()->assertEquals(fault==0?Resolution.ACK_ONLY:Resolution.QUARANTINE,
                        decideVerified(db,p,null,DatabaseCoordinator.CommitOutcome.COMMITTED,read,false,System.currentTimeMillis())));
                tx(db,()->{
                    if(fault==0){
                        requireFreezeReady(db,frozen[0]);
                        db.execSQL("UPDATE "+RECEIPT+" SET validation_json='{}'");
                    }
                    try{requireFreezeReady(db,frozen[0]);fail("published damaged result");}
                    catch(DevelopmentProductionCP12.Wait expected){assertEquals("R35_TRAIN_OUTPUT_ISOLATED",expected.reason);}
                });
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void valid()throws Exception{run(0);}
    @Test public void model()throws Exception{run(1);}
    @Test public void receipt()throws Exception{run(2);}
    @Test public void validation()throws Exception{run(3);}
    @Test public void missingFit()throws Exception{run(4);}
    @Test public void missingSlice()throws Exception{run(5);}
    @Test public void optimizerBytes()throws Exception{run(6);}
    @Test public void optimizerStep()throws Exception{run(7);}
    @Test public void trainingProtocol()throws Exception{run(8);}
    @Test public void invalidValidation()throws Exception{run(9);}
    @Test public void modelSize()throws Exception{run(10);}
}
