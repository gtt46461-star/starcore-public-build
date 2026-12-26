package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.text;
import static com.ethk3.novaonepro.AnalysisSeal35Test.*;

public final class EngineProof35Test {
    static EngineEvidenceR35 actual(V51RuntimeInputR36 input){
        var frames=input.frozenFramesR36();
        var ctx=AnalysisSealR35.context(input,R,ModelBundleRuntimeR932.current().hash);
        var engine=new V51PermutationFeatureEngine();
        var features=engine.build(ctx,frames);
        var previous=V51RuntimeOrchestrator.previousFeatures(engine,frames,R.requestAt);
        var states=new V51StateTrajectoryEngine().buildAudited(features,previous);
        assertTrue(states.detail,states.valid);
        var windows=RollingWindowCache.shared().getOrBuild(frames);
        var graph=FullInformationFeatureGraphEngine.shared().build(ctx,frames,features.globalFeatures,features.numberFeatures,windows);
        assertTrue(graph.valid());assertEquals(graph.replayHash(),graph.featureHash);
        String before=V51ChecksumEngine.sha256(features.checksum+'|'+graph.featureHash+'|'+windows.checksum);
        var evidence=new EngineEvidenceR35(frames,states.states,states.checksum,before);
        StringBuilder observed=new StringBuilder("SYNTHETIC real B05 depth="+frames.length);
        for(int i=0;i<5;i++){
            var item=evidence.group(i);
            observed.append(' ').append(item.name).append('=').append(item.valid);
            if(!item.valid)observed.append('(').append(item.detail).append(')');
        }
        System.out.println(observed);
        if(evidence.first.isEmpty()){
            String original=V51ChecksumEngine.sha256(states.checksum+'|'+new WindowFeatureEngine().buildB05Evidence(frames,states.states).checksum
                +'|'+new TrendStateMachine().buildB05Evidence(frames,states.states).checksum
                +'|'+new BreakRecoveryEngine().buildB05Evidence(frames,states.states).checksum
                +'|'+new CycleRhythmEngine().buildB05Evidence(frames).checksum
                +'|'+new DistributionDriftEngine().buildB05Evidence(frames).checksum);
            assertEquals(original,evidence.evidenceHash);
            assertEquals(V51ChecksumEngine.sha256(before+'|'+original),evidence.contract);
        }
        return evidence;
    }
    @Test public void recordAllFiveInOriginalOrderAndKeepOriginalHash(){
        for(int n:new int[]{12,13,20,23,24,47,48,64,240}){
            var input=n<24?V51RuntimeInputR36.restoreV1(rows(BASE,n),R):V51RuntimeInputR36.freeze(rows(BASE,n),R);
            var e=actual(input);
            if(n<24){
                assertEquals("CYCLE|HISTORY_LT_24",e.first);
                assertFalse(e.group(3).valid);
                for(int i:new int[]{0,1,2,4})assertTrue(e.group(i).name,e.group(i).valid);
                assertThrows(IllegalStateException.class,e::requireValid);
            }else e.requireValid();
        }
    }
    @Test public void checkpointRejectsMissingDigestAndRefusesAStaleOwner()throws Exception{
        File f=File.createTempFile("b05-r35",".db");
        String hash;
        AnalysisSingleFlightR36.Request claimed;
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                prepare(db,24);EngineEvidenceR35.DOMAIN.ensure(db);
                var a=create(db);
                tx(db,()->assertTrue(bind(db,a,OWNER,3920)));
                var e=actual(a.input);
                claimed=R.withHistoryHash(a.input.historyHash);hash=e.contract;
                tx(db,()->{
                    assertThrows(IllegalStateException.class,()->EngineEvidenceR35.requireAll(db,claimed,e.contract));
                    assertThrows(IllegalStateException.class,()->e.persist(db,claimed,"wrong",P+4100));
                    e.persist(db,claimed,OWNER,P+4100);
                    EngineEvidenceR35.requireAll(db,claimed,e.contract);
                    String digest=DeferredEvidenceSnapshotR36.sha256(a.encode());
                    a.seal.finalCheck(db,claimed,OWNER,digest,a.seal.feature,a.seal.bundle,e.contract,P+4200,MONO+500);
                    for(int k=0;k<6;k++){
                        int change=k;
                        assertThrows(IllegalStateException.class,()->a.seal.finalCheck(db,claimed,
                                change==0?"wrong":OWNER,change==1?"wrong":digest,
                                change==2?"wrong":a.seal.feature,change==3?"wrong":a.seal.bundle,
                                change==4?"wrong":e.contract,P+(change==5?5001:4200),MONO+500));
                    }
                });
                tx(db,()->e.persist(db,claimed,OWNER,P+4200));
                assertEquals("5",text(db,"SELECT COUNT(*) FROM r35_engine_evidence WHERE valid=1"));
                var changed=actual(V51RuntimeInputR36.freeze(rows(BASE,25),R));
                assertThrows(IllegalStateException.class,()->tx(db,()->changed.persist(db,claimed,OWNER,P+4200)));
            }
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                EngineEvidenceR35.DOMAIN.ensure(db);
                tx(db,()->{
                    EngineEvidenceR35.requireAll(db,claimed,hash);
                    assertThrows(IllegalStateException.class,()->EngineEvidenceR35.requireAll(db,claimed,V51ChecksumEngine.sha256("tamper")));
                });
                assertEquals("5",text(db,"SELECT COUNT(*) FROM r35_engine_evidence WHERE valid=1"));
                assertThrows(RuntimeException.class,()->db.execSQL("UPDATE r35_engine_evidence SET valid=0"));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
