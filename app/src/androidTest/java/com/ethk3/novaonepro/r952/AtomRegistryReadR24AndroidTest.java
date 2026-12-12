package com.ethk3.novaonepro.r952;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AtomRegistryReadR24AndroidTest {
    private static void insert(SQLiteDatabase db,AtomSpecCP4 spec){
        db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?)",new Object[]{spec.atomId,spec.specHash,
                spec.canonicalSpec,spec.outputType,spec.minimumHistory,spec.missingPolicy,spec.state});
    }
    @Test public void originalRegistryMustMatchIncludingStateAndMissingPolicy()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        try(SQLiteDatabase db=SQLiteDatabase.create(null);
            BufferedReader reader=new BufferedReader(new InputStreamReader(app.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            RuleStreamR24AndroidTest.setupDatabase(db);
            TreeMap<String,AtomSpecCP4> specs=new TreeMap<>();
            for(int i=0;i<16;i++){
                AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(reader.readLine());specs.put(a.atomId,a);
                insert(db,a);
            }
            List<AtomSpecCP4> prior=new ArrayList<>(specs.values());
            String[] ids=specs.keySet().toArray(new String[0]);assertEquals(16,ids.length);
            LinkedHashSet<String> reversed=new LinkedHashSet<>(specs.descendingKeySet());
            List<AtomSpecCP4> loaded=ReplayAtomR24.registered(db,reversed);
            for(int i=0;i<16;i++){
                assertEquals(ids[15-i],loaded.get(i).atomId);
                assertEquals(prior.get(15-i).specHash,loaded.get(i).specHash);
            }
            assertTrue(ReplayAtomR24.checkedRegistry(db,ids,prior));
            for(String clause:new String[]{"params_json='{}'","min_history=min_history+1","missing_policy='UNKNOWN'",
                    "state='RETIRED'","spec_hash='bad'","output_type='OTHER'"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE research_atom_spec_v2 SET "+clause+" WHERE atom_id=?",new Object[]{ids[4]});
                    assertFalse(clause,ReplayAtomR24.checkedRegistry(db,ids,prior));
                }finally{db.endTransaction();}
                assertTrue(ReplayAtomR24.checkedRegistry(db,ids,prior));
            }
            db.execSQL("DELETE FROM research_atom_spec_v2 WHERE atom_id=?",new Object[]{ids[3]});
            assertFalse(ReplayAtomR24.checkedRegistry(db,ids,prior));
            try{ReplayAtomR24.registered(db,reversed);fail("missing row");}
            catch(DevelopmentProductionCP12.Wait e){assertEquals("WAIT_ATOM_REGISTRATION",e.reason);}
            insert(db,prior.get(3));assertTrue(ReplayAtomR24.checkedRegistry(db,ids,prior));
            for(int i=0;i<241;i++)reversed.add("extra"+i);
            try{ReplayAtomR24.registered(db,reversed);fail("257 registered inputs");}
            catch(IllegalArgumentException e){assertEquals("ACTIVE_CLOSURE_LIMIT",e.getMessage());}
        }
    }
}
