package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import static com.ethk3.novaonepro.K3FailureDiagnosisEngine.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.DeferredEvidenceSnapshotR36.*;
import static org.junit.Assert.*;

public final class K3Evidence35Test {
    static LayerFinding[] review(SQLiteDatabase db){
        LayerFinding[] findings=new LayerFinding[9];
        for(var l:Layer.values())findings[l.ordinal()]=new LayerFinding(l,State.UNAVAILABLE,"","", "INPUT","check",0);
        K3PaidR35.review(null,db,findings);
        return findings;
    }
    static void install(SQLiteDatabase db,V51RuntimeResult r,EncodedSnapshot encoded,Models.Draw y)throws Exception{
        var a=r.selected.action;
        var h=encoded.header;
        SurfaceReplay35Test.fill(db,decode(encoded.bytes));
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)");
        Object[] nums=new Object[12];nums[0]=y.issue;nums[1]=y.openTime;
        for(int i=0;i<10;i++)nums[i+2]=y.numbers[i];
        db.execSQL("INSERT INTO draws VALUES(?,?,0,?,?,?,?,?,?,?,?,?,?)",nums);
        db.execSQL("CREATE TABLE "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+"(target_issue TEXT PRIMARY KEY,bundle_hash TEXT,snapshot_hash TEXT,snapshot_blob BLOB)");
        db.execSQL("INSERT INTO "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB+" VALUES(?,?,?,?)",
                new Object[]{TARGET,h.bundleHash,encoded.sha256,encoded.bytes});
        db.execSQL("INSERT INTO "+V51Repository.ISSUE+
                "(target_issue,base_issue,history_hash,feature_hash,state_hash,expert_hash,artifact_bundle_hash,cohort_id,status,created_at,"
                +"settled,actual_permutation,result,game_code,bundle_hash,contract_hash,record_hash) VALUES(?,?,?,?,?,?,?,?,?,?,1,?,?,?,?,?,?)",
                new Object[]{TARGET,BASE,h.historyHash,r.features.checksum,"states","expert",r.context.artifactBundleHash,
                        r.context.cohortId,"HOLD",r.context.createdAt,y.numbersText(),"HIT",V51Repository.GAME_CODE,h.bundleHash,h.contractHash,h.recordHash});
        db.execSQL("INSERT INTO "+V51Repository.CHAMPION+" VALUES(?,?,?,?,?,?,?,?,0,1,?,?,?)",
                new Object[]{TARGET,a.position,a.n1,a.n2,a.n3,a.rankScore,a.checksum,"test",V51Repository.GAME_CODE,h.bundleHash,
                        V51ChecksumEngine.sha256(h.recordHash+"|CHAMPION|"+a.checksum)});
        ModuleAblationR932.schema(db);
    }
    @Test public void liveRecordAndIndependentReopenRejectAReplacedLabelOrModule()throws Exception{
        File file=File.createTempFile("k3-original-", ".db");
        try{
            JSONObject baseline=null;
            var r=K3Review35Test.original();var y=rows(TARGET,1).get(0);
            var encoded=encodeRuntimeResult(r,null,K3ActionSpaceEngine.actionSpaceHash(r.actions));
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                install(db,r,encoded,y);
                for(var module:ModuleReplayR932.Module.values()){
                    var receipt=ModuleAblationR932.alreadyPaid(decode(encoded.bytes),encoded.sha256,y,module);
                    String body=receipt.toString();
                    if(module==ModuleReplayR932.Module.BASELINE)baseline=receipt;
                    assertTrue(K3PaidR35.unchanged(db,receipt));
                    db.execSQL("INSERT INTO "+ModuleAblationR932.TABLE+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{
                            TARGET,module.name(),encoded.sha256,SourceManifestR815.SOURCE_TREE_SHA256,receipt.getString("state"),body,
                            V51ChecksumEngine.sha256(body),System.currentTimeMillis()});
                }
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertNotNull(baseline);
                var summary=K3PaidR35.summary(null,db,ModuleReplayR932.Module.CONSENSUS);
                assertEquals(1,summary.cases);assertEquals(0,summary.rejected);assertFalse(summary.sufficient);
                for(var layer:review(db)){
                    System.out.println("R35_K3 "+layer.layer+" "+layer.reason+" "+layer.positive);
                    if(layer.layer==Layer.CALIBRATION){assertEquals(State.BLOCKED,layer.state);continue;}
                    assertEquals(layer.layer.name(),"EXACT_PAID_SAME_INPUT_R35",layer.reason);
                    assertEquals(State.WATCH,layer.state);
                }
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE draws SET n1=2,n2=1");
                    assertFalse(K3PaidR35.unchanged(db,baseline));
                    var summary=K3PaidR35.summary(null,db,ModuleReplayR932.Module.CONSENSUS);
                    assertEquals(0,summary.cases);assertEquals(1,summary.rejected);assertFalse(summary.sufficient);
                    for(var layer:review(db))assertTrue(layer.reason.startsWith("INPUT|PAID_REPLAY_UNAVAILABLE_"));
                }finally{db.endTransaction();}
                assertTrue(K3PaidR35.unchanged(db,baseline));
                db.execSQL("UPDATE "+ModuleAblationR932.TABLE+" SET payload='{}' WHERE module='CONSENSUS'");
                for(var layer:review(db))assertTrue(layer.reason.startsWith("INPUT|PAID_REPLAY_UNAVAILABLE_"));
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void swapsAreChosenBeforeTheLabelAndNeverChangeSites()throws Exception{
        var r=K3Review35Test.original();var raw=K3Review35Test.proofs(r);
        var y=rows(TARGET,1).get(0);
        var input=FrozenModuleInputR932.decode(raw);
        var a=ModuleReplayR932.rerun(input,ModuleReplayR932.Module.BASELINE);
        int out=-1,sum=0;
        for(int j=0;j<10;j++){
            for(int n=0;n<10;n++)y.numbers[n]=1+(j+n)%10;
            var m=K3ExchangeR35.compare(input,a,y);
            if(j==0)out=m.getInt("thirdSwap");
            assertEquals(out,m.getInt("thirdSwap"));
            assertEquals(a.selected.position,1+out/120);sum+=m.getInt("thirdHit");
        }
        assertEquals(3,sum);
        y.dirty=1;
        try{ModuleAblationR932.analyze(raw,V51ChecksumEngine.sha256("fixture"),y,ModuleReplayR932.Module.BASELINE);fail();}
        catch(IllegalArgumentException expected){assertEquals("R932_ABLATION_ACTUAL_ISSUE",expected.getMessage());}
    }
}
