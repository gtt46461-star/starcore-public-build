package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

@RunWith(AndroidJUnit4.class)
public class ResearchRotationR24AndroidTest {
    private static PolicySpecR27 parent(int pos,int ordinal){
        for(int i=ordinal*100;i<(ordinal+1)*100;i++){
            Node n=op("sub",op("zscore",leaf("cross",i%10+1,1)),op("zscore",leaf("freq",pos,32)));
            PolicySpecR27 p=new PolicySpecR27(n,pos,PolicySpecR27.Rule.ALWAYS,0,1,1+i*.001,false,0,0,
                    IdeaFamilyR27.meta("I09","TEST",7,70,"CONTROLLED_FRONTIER"));
            if(!FailureProfileR30.legal(p))continue;
            if((p.policyHash().charAt(0)>='b')==(pos==10))return p;
        }
        throw new AssertionError("fixture");
    }
    private static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,t INTEGER,PRIMARY KEY(panel_id,key))");
        db.execSQL("CREATE TABLE r27_policy(policy_hash TEXT PRIMARY KEY,spec_json TEXT,dataset_hash TEXT,state TEXT,birth_generation INTEGER)");
    }
    private static void insert(SQLiteDatabase db,PolicySpecR27 p,String dataset){
        db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,'BORN',7)",new Object[]{p.policyHash(),p.fullJson(),dataset});
    }
    private static ResearchRotationR24 scan(File file,String ds,String scope)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
            ResearchRotationR24 page=ResearchRotationR24.read(db,ds,1,scope);
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();page.append(b,1);apply(db,b);
            assertTrue(((Number)page.snapshot().get("examined")).intValue()<=64);
            return page;
        }
    }
    @Test public void onlyEighthAndNinthSharePositionAcrossCloseAndRestart()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();
        ReplayDatasetR27 data;
        try(SQLiteDatabase source=SQLiteDatabase.create(null)){
            data=PinColdR24AndroidTest.create(source,1400,false);
        }
        String ds=data.datasetHash;
        SortedSet<String> expected=new TreeSet<>();
        try(FeatureCacheR27 cache=new FeatureCacheR27(data);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null)){
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                schema(db);insert(db,parent(10,6),"another-dataset");
                for(int i=1;i<=9;i++){
                    PolicySpecR27 p=parent(i<=7?i:10,i);expected.add(p.policyHash());insert(db,p,ds);
                }
            }
            for(String k:Arrays.asList("OBSERVATORY:R07","OBSERVATORY:R12","MATRICES:TEACHER_DIVERSITY","MATRICES:ALGORITHM_COMPLEMENTARITY")){
                ResearchRotationR24 page=null;
                for(int pass=0;pass<9;pass++){page=scan(file,ds,k);if(page.policies.size()==2)break;}
                assertEquals(k,2,page.policies.size());
                assertEquals(new ArrayList<>(expected).subList(7,9),MatrixEvidenceR30R1.names(page.policies));
                if(k.startsWith("MATRICES:")){
                    String kind=k.substring(9);
                    assertNotNull(kind,MatrixEvidenceR30R1.compute(kind,c,page.policies,1));
                }else{
                    Map<String,Object> f=ResearchObservatoryR30R1.compute(k.substring(12),c,page.policies,1);
                    assertFalse(k+f.get("reason"),ResearchObservatoryR30R1.points(f).isEmpty());
                }
            }
            for(String scope:Arrays.asList("OBSERVATORY:R05","OBSERVATORY:R13","MATRICES:ACTION_UTILITY")){
                for(String key:expected){
                    ResearchRotationR24 page=scan(file,ds,scope);assertEquals(1,page.policies.size());
                    assertEquals(key,page.policies.get(0).policyHash());assertEquals(7,page.generation);
                }
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void resumePartnerBeyond64AndRejectRetiredAnchor()throws Exception{
        File file=ResearchDutyR24AndroidTest.file();String ds=StatsR27.sha256("FIXED"),scope="OBSERVATORY:R12";
        try{
            PolicySpecR27 a=parent(10,22),b=parent(10,23);
            if(a.policyHash().compareTo(b.policyHash())>0){PolicySpecR27 t=a;a=b;b=t;}
            java.math.BigInteger base=new java.math.BigInteger(a.policyHash(),16);
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                schema(db);insert(db,a,ds);insert(db,b,ds);
                for(int n=1;n<78;n++){
                    String key=base.add(java.math.BigInteger.valueOf(n)).toString(16);
                    db.execSQL("INSERT INTO r27_policy VALUES(?,zeroblob(70000),?,'ACTIVE',7)",new Object[]{key,ds});
                }
            }
            ResearchRotationR24 first=scan(file,ds,scope);
            assertTrue(first.policies.isEmpty());assertEquals(63,first.rejected.size());assertEquals(a.policyHash(),first.snapshot().get("anchor"));
            assertEquals(Arrays.asList(a.policyHash(),b.policyHash()),MatrixEvidenceR30R1.names(scan(file,ds,scope).policies));
            String next="MATRICES:ALGORITHM_COMPLEMENTARITY";assertEquals(63,scan(file,ds,next).rejected.size());
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                db.execSQL("UPDATE r27_policy SET state='RETIRED' WHERE policy_hash=?",new Object[]{a.policyHash()});
            }
            for(int n=0;n<3;n++)assertTrue(scan(file,ds,next).policies.isEmpty());
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
}
