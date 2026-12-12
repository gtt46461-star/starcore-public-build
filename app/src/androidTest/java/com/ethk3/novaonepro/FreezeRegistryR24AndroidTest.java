package com.ethk3.novaonepro;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.r952.AtomSpecCP4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.FrozenCandidateAdapterR958.readFrozenRegistryR24;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class FreezeRegistryR24AndroidTest {
    static void failRead(SQLiteDatabase db,TreeSet<String> ids,String expected){
        try{readFrozenRegistryR24(db,ids);fail("Inconsistent frozen atom set");}
        catch(IllegalStateException rejected){assertEquals(expected,rejected.getMessage());}
    }
    @Test public void oneClosureRetainsExactSourceOrderAndRejectsMutations()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        try(SQLiteDatabase db=SQLiteDatabase.create(null);
            BufferedReader r=new BufferedReader(new InputStreamReader(app.getAssets().open("cp4_atom_registry.jsonl"),"UTF-8"))){
            TreeSet<String> ids=new TreeSet<>();
            assertTrue(readFrozenRegistryR24(db,ids).isEmpty());
            db.execSQL("CREATE TABLE research_atom_spec_v2(atom_id,spec_hash,params_json,output_type,min_history,"
                    +"missing_policy,state,family,spec_version,position)");
            for(int i=0;i<128;i++){
                AtomSpecCP4 a=AtomSpecCP4.fromAssetLine(r.readLine());
                assertTrue(ids.add(a.atomId));
                db.execSQL("INSERT INTO research_atom_spec_v2 VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{a.atomId,
                        a.specHash,a.canonicalSpec,a.outputType,a.minimumHistory,a.missingPolicy,a.state,a.family,a.version,a.position});
            }
            List<AtomSpecCP4> originals=readFrozenRegistryR24(db,ids);
            assertEquals(128,originals.size());int i=0;
            for(String key:ids)assertEquals(key,originals.get(i++).atomId);
            List<AtomSpecCP4> same=readFrozenRegistryR24(db,ids,originals);
            for(i=0;i<128;i++)assertSame(originals.get(i),same.get(i));
            db.beginTransaction();
            try{
                db.execSQL("UPDATE research_atom_spec_v2 SET state='RETIRED' WHERE atom_id=?",new Object[]{ids.first()});
                List<AtomSpecCP4> changed=readFrozenRegistryR24(db,ids,originals);
                assertNotSame(originals.get(0),changed.get(0));assertEquals("RETIRED",changed.get(0).state);
                assertSame(originals.get(1),changed.get(1));
            }finally{db.endTransaction();}
            for(String mutation:new String[]{"family='invalid'","position=position+4294967296","spec_version='CP0'",
                    "min_history=min_history+4294967296","position=NULL"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE research_atom_spec_v2 SET "+mutation+" WHERE atom_id=?",new Object[]{ids.first()});
                    failRead(db,ids,"ATOM_REGISTRY_IDENTITY");
                    try{readFrozenRegistryR24(db,ids,originals);fail("Stale parsed source");}
                    catch(IllegalStateException expected){assertEquals("ATOM_REGISTRY_IDENTITY",expected.getMessage());}
                }finally{db.endTransaction();}
            }
            db.execSQL("INSERT INTO research_atom_spec_v2 SELECT * FROM research_atom_spec_v2 WHERE atom_id=?",
                    new Object[]{ids.last()});
            failRead(db,ids,"DUPLICATE_ATOM_SPEC");
            db.execSQL("DELETE FROM research_atom_spec_v2 WHERE atom_id=?",new Object[]{ids.last()});
            failRead(db,ids,"UNKNOWN_ATOM");
        }
    }
}
