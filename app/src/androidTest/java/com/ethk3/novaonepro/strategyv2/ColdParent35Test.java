package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ColdParent35Test {
    static final String OLD=StatsR27.sha256("old training ABI"),NEW=StatsR27.sha256("new training ABI");
    static void run(String kind,int fault,int size)throws Exception{
        boolean candidate="CANDIDATE".equals(kind);
        File f=ColdPinR24AndroidTest.file();
        try{
            Object picked;
            byte[] original=new byte[size];
            if(size==72)original=("R26CAS1:"+StatsR27.sha256("original")).getBytes(StandardCharsets.US_ASCII);
            else new Random(35).nextBytes(original);
            String hash=LiveStateR26.hash(original),key=StatsR27.sha256("checkpoint"),id=StatsR27.sha256("model");
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                db.beginTransaction();
                try{
                    RuntimeSchemaR26.ensure(db);SchemaR27.ensure(db);
                    for(String ddl:ColdRebirthSchemaR34.DDL)db.execSQL(ddl);
                    db.execSQL("INSERT INTO r26_foundry(campaign_id,snapshot_hash,source_through,snapshot,status,created_at,"
                            +"numerical_abi,source_first) VALUES('old',?,808,?,'ABANDONED_NUMERICAL_ABI',1234,?,400)",
                            new Object[]{key,new byte[]{2},OLD});
                    if(candidate)db.execSQL("INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,cursor,state,"
                            +"state_hash,checkpoint_hash,status,operation) VALUES('old',?,'text',16,?,?,?,"
                            +"'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED','ENGINEERING_OLD_PARENT')",new Object[]{id,original,hash,key});
                    else db.execSQL("INSERT INTO r26_expert_experiment(experiment_id,expert_id,campaign_id,cursor,state,"
                            +"state_hash,checkpoint_hash,numerical_abi,proposal_json,status,created_at) VALUES(?,'E01','old',"
                            +"16,?,?,?,?,'{}','BLOCKED_EXPERT_ABI_PRESERVED',1234)",new Object[]{id,original,hash,key,OLD});
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                Method pick=ColdRebirthR34.class.getDeclaredMethod("pick",SQLiteDatabase.class,String.class,String.class,long.class);
                pick.setAccessible(true);picked=pick.invoke(null,db,kind,NEW,System.currentTimeMillis());assertNotNull(picked);
                if(size!=72){
                    Field state=picked.getClass().getDeclaredField("state");state.setAccessible(true);
                    var saved=(ColdStateR35)state.get(picked);
                    saved.requireOriginal(null,16,hash);
                    try{saved.requireOriginal(null,16,NEW);fail("wrong original hash accepted");}
                    catch(java.io.IOException expected){assertTrue(expected.getMessage().contains("HASH_MISMATCH"));}
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                String table=candidate?"r26_candidate":"r26_expert_experiment";
                byte[] bad=original.clone();bad[bad.length-1]^=7;
                if(fault==1)db.execSQL("UPDATE "+table+" SET state=?",new Object[]{bad});
                if(fault==2)db.execSQL("UPDATE "+table+" SET checkpoint_hash=?",new Object[]{NEW});
                if(fault==3)db.execSQL("UPDATE "+table+" SET state=zeroblob(8)");
                Method cas=ColdRebirthR34.class.getDeclaredMethod("requireParent",SQLiteDatabase.class,picked.getClass());
                cas.setAccessible(true);
                db.beginTransaction();
                try{
                    cas.invoke(null,db,picked);assertEquals("changed original accepted",0,fault);
                }catch(InvocationTargetException mismatch){
                    assertTrue(fault>0);assertTrue(String.valueOf(mismatch.getCause()),
                            mismatch.getCause().getMessage().contains("COLD_PARENT_CHANGED"));
                }finally{db.endTransaction();}
                try(Cursor c=db.rawQuery("SELECT count(*) FROM r34_cold_rebirth",null)){assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0));}
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void intact()throws Exception{run("CANDIDATE",0,72);run("EXPERT",0,72);}
    @Test public void candidateSwap()throws Exception{run("CANDIDATE",1,72);}
    @Test public void expertSwap()throws Exception{run("EXPERT",1,72);}
    @Test public void changedIdentity()throws Exception{run("CANDIDATE",2,72);}
    @Test public void shortenedState()throws Exception{run("EXPERT",3,72);}
    @Test public void base64Boundaries()throws Exception{
        for(int n:new int[]{8192,131072,131073,131074,131075})run("CANDIDATE",0,n);
    }
    @Test public void originalInline()throws Exception{run("EXPERT",0,2200043);}
    @Test public void inlineTailChanged()throws Exception{run("EXPERT",1,2200043);}
}
