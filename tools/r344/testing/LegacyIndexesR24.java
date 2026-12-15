package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import java.lang.reflect.*;
import static org.junit.Assert.*;

/** Controlled before/after probe. Run against each pinned source independently. */
public final class LegacyIndexesR24 {
    public static void run(DbStore owner)throws Exception{
        String[] names={"PRE_DRAW_FEATURE","PRE_DRAW_NUMBER_SAMPLE","FULL_CANDIDATE_SCAN","CANDIDATE_AUDIT",
                "CAUSAL_FACTOR_MATRIX","POSITION_CAUSE_MATRIX","TEACHER_NUMBER_MATRIX","COUNTERFACTUAL_RANK",
                "THIRD_GUARD_MATRIX","RULE_HEALTH_MATRIX","SHADOW_HEALTH_GATE","FALSE_STRONG_FREEZE",
                "SEED_CAUSE_MATRIX","DYNAMIC_CAUSE_CHAIN","DECISION_AUDIT","REAL_TRADE_LEDGER"};
        var create=DbStore.class.getDeclaredMethod("ensureV20Indexes",SQLiteDatabase.class);
        create.setAccessible(true);
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String name:names){
                Field f=DbStore.class.getDeclaredField("V20_TABLE_"+name);
                f.setAccessible(true);
                String table=(String)f.get(null);
                assertTrue(table.matches("[a-z0-9_]+"));
                db.execSQL("CREATE TABLE "+table+"(target_issue,state_key,position,number,rank_no,rule_key,source_key,"
                        +"false_strong_key,frozen,freeze_level,window_state_key,feature_distance,replay_key,updated_at)");
                db.execSQL("INSERT INTO "+table+"(position,number) VALUES(3,4)");
            }
            for(int turn=1;turn<=146;turn++){
                long start=System.nanoTime();
                boolean pending=false;
                try(LegacyDdlR31.Scope s=new LegacyDdlR31.Scope(db,turn>144)){
                    try{create.invoke(owner,db);s.check();}
                    catch(InvocationTargetException e){
                        if(!(e.getCause() instanceof LegacyDdlR31.Pending))throw e;
                        pending=true;
                    }
                    catch(LegacyDdlR31.Pending normal){pending=true;}
                    assertEquals(turn<144,pending);
                    assertEquals(turn<=144?1:0,s.statements);
                }
                long elapsed=System.nanoTime()-start;
                int n=0;
                StringBuilder ddl=new StringBuilder();
                try(Cursor r=db.rawQuery("SELECT name,sql FROM sqlite_master WHERE type='index' ORDER BY name",null)){
                    while(r.moveToNext()){n++;ddl.append(r.getString(0)).append('|').append(r.getString(1)).append('\n');}
                }
                assertEquals(Math.min(turn,144),n);
                System.out.println("R24_INDEX_TURN "+turn+" "+elapsed+" "+n+" "+V51ChecksumEngine.sha256(ddl.toString()));
            }
            for(String name:names){
                Field f=DbStore.class.getDeclaredField("V20_TABLE_"+name);
                f.setAccessible(true);
                try(Cursor c=db.rawQuery("SELECT position,number FROM "+f.get(null),null)){
                    assertTrue(c.moveToFirst());assertEquals(3,c.getInt(0));assertEquals(4,c.getInt(1));
                    assertFalse(c.moveToNext());
                }
            }
        }
    }
}
