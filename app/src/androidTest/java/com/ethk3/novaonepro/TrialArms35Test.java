package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.*;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.FrozenRouteLedger.Arm;

public final class TrialArms35Test {
    @Test public void sameFiveInputsNeverShareAnUpdateOrModelVersion()throws Exception{
        try(var f=new Fixture(48)){
            first(f);String i=TARGET;
            for(int n=1;n<=5;n++){
                long t=n*60000L;draw(f,i,n,true);
                f.run(t+250);f.run(t+251);f.run(t+4000);f.run(t+6000);f.run(t+7000);
                assertNotNull(f.connection.trials().versionFor(i));i=next(i);
            }
            f.stop();
            try(var c=f.open();var db=SQLiteDatabase.openDatabase(f.f.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                assertEquals("5",f.sql("SELECT count(*) FROM s35_trial_learn"));
                assertEquals("1",f.sql("SELECT count(*) FROM sqlite_master WHERE name='s35_trial_arm'"));
                assertEquals("40",f.sql("SELECT count(*) FROM s35_trial_arm"));
                assertEquals("40",f.sql("SELECT count(DISTINCT decision) FROM s35_trial_arm"));
                assertEquals("40",f.sql("SELECT count(DISTINCT version) FROM s35_trial_arm"));
                assertEquals("5",f.sql("SELECT count(*) FROM s35_trial_wait WHERE state=2"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_wait WHERE state=0"));
                assertEquals("0",f.sql("SELECT count(*) FROM s35_trial_arm_settled WHERE real_allowed<>0"));
                int checked=0;Map<Arm,String> versions=new EnumMap<>(Arm.class);i=TARGET;
                for(int n=1;n<=5;n++){
                    var sample=c.recorded(GAME,i);
                    var models=TrialStateR35.Models.from(c.trials().model(c.trials().versionFor(i)));
                    var replay=TrialPipelineR35.replay(c,sample);
                    try(var rows=db.rawQuery("SELECT arm,prior,version,seen,expert_steps,slow_steps,early_steps,"+
                            "decision,applied_model,result_model,selected,hit,reason,naive,naive_hit "+
                            "FROM s35_trial_arm_settled WHERE issue=?",new String[]{i})){
                        while(rows.moveToNext()){
                            Arm a=Arm.valueOf(rows.getString(0));
                            var d=replay.get(a);int labels=a==Arm.frozen?0:n;
                            if(n>1)assertEquals(versions.get(a),rows.getString(1));
                            versions.put(a,rows.getString(2));
                            assertEquals(n,rows.getLong(3));assertEquals(labels,rows.getLong(4));
                            assertEquals(labels,rows.getLong(5));assertEquals(labels,rows.getLong(6));
                            assertEquals(d.id,rows.getString(7));assertEquals(d.modelHash,rows.getString(8));
                            assertEquals(StatsR27.sha256(models.get(a).encode()),rows.getString(9));
                            assertEquals(d.selected,rows.getInt(10));
                            assertEquals(d.selected<0?-1:ResearchSurfaceR35.hit(d.selected,TrialStateR35.truth(sample))?1:0,rows.getInt(11));
                            assertEquals(d.why,rows.getString(12));assertEquals(d.input.naive,rows.getInt(13));
                            assertEquals(ResearchSurfaceR35.hit(d.input.naive,TrialStateR35.truth(sample))?1:0,rows.getInt(14));
                            checked++;
                        }
                    }
                    i=next(i);
                }
                assertEquals(40,checked);
                System.out.println("SYNTHETIC_ARM forecastAndStateReadback="+checked+" distinctVersions=40 fiveInputs formal=0");
            }
        }
    }
    @Test public void freezeDebtQueryIsIndexedAndColdArmSkipsOnlyItsOwnBackgroundFeedback()throws Exception{
        try(var f=new Fixture(23)){
            first(f);draw(f,TARGET,1,true);f.run(60250);f.run(60251);f.run(66000);f.run(67000);
            assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_learn"));
            assertEquals("1",f.sql("SELECT count(*) FROM sqlite_master WHERE name='s35_trial_wait'"));
            assertEquals("8",f.sql("SELECT count(*) FROM s35_trial_arm_settled WHERE early_steps=0 AND selected=-1 AND hit=-1"));
            assertEquals("2",f.sql("SELECT count(*) FROM s35_trial_arm WHERE expert_steps=0 AND slow_steps=0 AND arm IN('front','frozen')"));
            assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_arm WHERE expert_steps=0 AND slow_steps=1 AND arm='slowbg'"));
            assertEquals("5",f.sql("SELECT count(*) FROM s35_trial_arm WHERE expert_steps=1 AND slow_steps=1"));
            try(var db=SQLiteDatabase.openDatabase(f.f.getPath(),null,SQLiteDatabase.OPEN_READONLY);
                var plan=db.rawQuery("EXPLAIN QUERY PLAN SELECT count(*) FROM s35_trial_wait WHERE game=? AND state=0 AND issue<?",new String[]{GAME,TARGET})){
                assertTrue(plan.moveToFirst());
                String detail=plan.getString(3);
                System.out.println("SYNTHETIC_ARM debtPlan="+detail);
                assertTrue(detail,detail.contains("s35_trial_debt")&&detail.contains("SEARCH"));
            }
        }
    }

    @Test public void cannotRewriteASingleArmOrDeclareAnUnsettledProjectionLearned()throws Exception{
        try(var f=new Fixture(48)){
            first(f);draw(f,TARGET,1,true);f.run(60250);f.run(60251);f.run(66000);f.run(67000);
            String head=f.connection.trials().head();f.stop();
            try(var db=SQLiteDatabase.openOrCreateDatabase(f.f,null)){
                db.execSQL("PRAGMA recursive_triggers=ON");
                for(String forged:Arrays.asList("UPDATE s35_trial_arm SET hit=1 WHERE arm='front'",
                        "DELETE FROM s35_trial_arm WHERE arm='all'",
                        "REPLACE INTO s35_trial_arm SELECT * FROM s35_trial_arm WHERE arm='expertbg'",
                        "UPDATE s35_trial_wait SET state=1 WHERE state=0",
                        "UPDATE s35_trial_wait SET state=0 WHERE state=2",
                        "DELETE FROM s35_trial_wait WHERE state=2",
                        "INSERT INTO s35_ack SELECT game,issue,'TRIAL_LEARN',1000000,0,'DURABLE' FROM s35_trial_wait WHERE state=0")){
                    assertThrows(forged,RuntimeException.class,()->db.execSQL(forged));
                }
            }
            try(var c=f.open()){
                assertEquals(head,c.trials().head());assertNotNull(c.trials().model(head));
                assertEquals("8",f.sql("SELECT count(*) FROM s35_trial_arm_settled"));
                assertEquals("1",f.sql("SELECT count(*) FROM s35_trial_wait WHERE state=0"));
            }
        }
    }
    @Test public void compressorRevisionCannotChangeThePosteriorOrOverrideTheOriginalDigest()throws Exception{
        byte[] raw=new TrialStateR35.Models().encode(),canonical=TrialStateR35.pack(raw);
        java.io.ByteArrayOutputStream body=new java.io.ByteArrayOutputStream();
        var deflate=new java.util.zip.Deflater(0);
        try(var stream=new java.util.zip.DeflaterOutputStream(body,deflate)){stream.write(raw);}
        finally{deflate.end();}
        byte[] other=body.toByteArray();
        assertFalse(Arrays.equals(other,canonical));
        assertTrue(TrialArmsR35.sameCheckpoint(other,StatsR27.sha256(other),canonical));
        assertFalse(TrialArmsR35.sameCheckpoint(other,StatsR27.sha256(canonical),canonical));
        raw[raw.length-1]^=1;
        assertFalse(TrialArmsR35.sameCheckpoint(other,StatsR27.sha256(other),TrialStateR35.pack(raw)));
    }
}
