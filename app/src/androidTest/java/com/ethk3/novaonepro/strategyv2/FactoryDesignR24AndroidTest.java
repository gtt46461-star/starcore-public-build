package com.ethk3.novaonepro.strategyv2;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.*;

/** No field tables, no external calls, no application permission. */
@RunWith(AndroidJUnit4.class)
public final class FactoryDesignR24AndroidTest {
    static final String SOURCE=BuildConfig.SOURCE_COMMIT_R26;
    static void schema(SQLiteDatabase db){
        db.execSQL("CREATE TABLE r27_chart_cache(panel_id TEXT,key TEXT,payload_json TEXT,updated_at INTEGER,PRIMARY KEY(panel_id,key))");
    }
    static ResearchWriteQueueR27.Batch advance(SQLiteDatabase db,int step,boolean allowed){
        var b=new ResearchWriteQueueR27.Batch();
        FactoryCapabilityStoreR31.advance(db,b,SOURCE,AT+step,allowed);
        return b;
    }
    static int size(SQLiteDatabase db,String panel){
        return (int)value(db,"SELECT count(*) FROM r27_chart_cache WHERE panel_id='"+panel+"'");
    }
    static String cell(SQLiteDatabase db,String panel){
        try(Cursor c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=?",new String[]{panel})){
            assertTrue(panel,c.moveToFirst());String text=c.getString(0);assertFalse(c.moveToNext());return text;
        }
    }
    @Test public void commitsRegistrationBeforeFirstSliceAndKeepsLegacyScope()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            db.execSQL("INSERT INTO r27_chart_cache VALUES ('r31-factory','OLD','legacy-original',1)");
            apply(db,advance(db,0,true),false);
            assertEquals(0,size(db,EvidenceContractStoreR31.REG));
            apply(db,advance(db,0,true),true);
            assertEquals(1,size(db,"r31-factory"));
            var r=EvidenceContractStoreR31.map(cell(db,EvidenceContractStoreR31.REG));
            assertEquals(FactoryDesignR24.VERSION,r.get("randomization"));
            assertEquals(3,((Map<?,?>)r.get("companionTiers")).size());
            assertEquals(false,r.get("realPermission"));
            apply(db,advance(db,1,false),true);
            assertEquals(2,size(db,"r31-factory"));
            assertEquals("legacy-original",FactoryCapabilityStoreR31.read(db,"OLD"));
            var paused=EvidenceContractStoreR31.map(cell(db,"r30"));
            assertEquals("WAIT_REALTIME_WINDOW",paused.get("schedulerState"));
            assertEquals(0L,paused.get("completedTrials"));assertEquals(false,paused.get("realPermission"));
            assertEquals(0,size(db,FactorySpectrumR24.CELLS));
        }
    }
    @Test public void sameInputOrSeedCannotBePaidIntoASecondTier()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            var row=new LinkedHashMap<String,Object>();row.put("sourceCommit",SOURCE);
            String content=StatsR27.sha256("fixture-not-research");
            FactoryDesignR24.addIdentity(row,0,ResearchCapabilityExperimentR31.Arm.SIGNAL,710000,content);
            var b=new ResearchWriteQueueR27.Batch();
            FactorySpectrumR24.original(db,b,"first",row,"controlled-mechanics",AT);
            apply(db,b,false);assertEquals(0,size(db,FactorySpectrumR24.CELLS));
            apply(db,b,true);assertEquals(3,size(db,FactorySpectrumR24.CELLS));
            for(int i=0;i<2;i++){
                if(i==0)row.put("inputSha256",StatsR27.sha256("new"));
                else FactoryDesignR24.addIdentity(row,37,ResearchCapabilityExperimentR31.Arm.SIGNAL,710000,content);
                try{FactorySpectrumR24.original(db,new ResearchWriteQueueR27.Batch(),"second",row,"controlled",AT);fail();}
                catch(IllegalStateException expected){assertEquals("R24_FACTORY_REUSED_UNIT",expected.getMessage());}
            }
            assertEquals(1,size(db,"r31-factory-trial"));
        }
    }
    @Test public void actualFullTrialRestoresEveryStepAndRetainsItsOriginal()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            schema(db);
            apply(db,advance(db,0,true),true);
            int peak=0,steps=0;
            for(int i=1;i<=50&&size(db,"r31-factory-trial")==0;i++){
                var b=advance(db,i,true);apply(db,b,true);
                String cursor=cell(db,"r31-factory");
                peak=Math.max(peak,cursor.length());steps=i;
                assertTrue(cursor.length()<=FactoryStateCodecR31.MAX_CELL_BYTES);
                peak=Math.max(peak,(int)value(db,"SELECT coalesce(max(length(CAST(payload_json AS BLOB))),0) FROM r27_chart_cache"));
                assertTrue(peak<=FactoryStateCodecR31.MAX_CELL_BYTES);
                if(i==1){
                    var paused=advance(db,i,false);apply(db,paused,true);
                    assertEquals(cursor,cell(db,"r31-factory"));
                }
            }
            String key=new EvidenceContractStoreR31.Registration(SOURCE,AT).factoryKey();
            var trial=EvidenceContractStoreR31.map(FactoryFramesR24.open(db,null,key+":NULL_UNIFORM:710000",cell(db,"r31-factory-trial"),false));
            var owner=new EvidenceContractStoreR31.Registration(SOURCE,AT);
            assertEquals(JsonR27.write(trial),FactoryCapabilityStoreR31.verifyPrimary(db,owner,"NULL_UNIFORM",710000));
            for(String panel:new String[]{EvidenceContractStoreR31.TRIAL,FactorySpectrumR24.CELLS,"r31-factory-trial"}){
                db.beginTransaction();
                try{
                    db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id=?",new Object[]{panel});
                    try{FactoryCapabilityStoreR31.verifyPrimary(db,owner,"NULL_UNIFORM",710000);fail(panel);}
                    catch(IllegalArgumentException expected){assertTrue(expected.getMessage().startsWith("R24_FACTORY_"));}
                }finally{db.endTransaction();}
            }
            assertEquals(3,size(db,FactorySpectrumR24.CELLS));
            assertEquals(1,size(db,EvidenceContractStoreR31.TRIAL));
            assertEquals("NULL_UNIFORM",trial.get("arm"));assertEquals(710000L,trial.get("seed"));
            assertFalse(String.valueOf(trial.get("fault")),"FAILED".equals(trial.get("status")));
            assertEquals(false,trial.get("realPermission"));assertEquals(false,trial.get("naturalQualityEligible"));
            assertEquals(trial.get("candidateLedgerSha256"),StatsR27.sha256(JsonR27.write(trial.get("candidateLedger"))));
            var archived=EvidenceContractStoreR31.map(cell(db,EvidenceContractStoreR31.TRIAL));
            assertEquals(trial.get("inputSha256"),archived.get("inputSha256"));
            assertEquals(StatsR27.sha256(cell(db,"r31-factory-trial")),archived.get("artifactCellSha256"));
            try(var state=FactoryCapabilityExperimentR31.restore(FactoryFramesR24.open(db,null,key,cell(db,"r31-factory"),true))){
                assertEquals(1,state.summary().get("completedTrials"));
                assertNull(state.pendingArtifact());assertFalse(state.complete());assertNull(state.summary().get("signalPowerLower95"));
            }
            System.out.println("CONTROLLED_R24_FIRST_FULL_TRIAL steps="+steps+" peakBytes="+peak+" ledger="+trial.get("candidateLedgerSha256"));
        }
    }
}
