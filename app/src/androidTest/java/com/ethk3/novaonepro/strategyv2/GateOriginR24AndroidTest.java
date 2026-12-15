package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.CertificateOriginR24;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class GateOriginR24AndroidTest {
    static final String POLICY=StatsR27.sha256("controlled-id"),MODEL=StatsR27.sha256("controlled-model"),CERT=StatsR27.sha256("controlled-evidence");
    static void write(SQLiteDatabase db,String state,long when,boolean commit){
        var b=new ResearchWriteQueueR27.Batch();
        LiveShadowsR27.recordCertificateR24(b,POLICY,state,"{\"evaluatedAt\":"+when+"}",CERT,when,MODEL);
        db.beginTransaction();
        try{ResearchWriteQueueR27.exec(db,b);if(commit)db.setTransactionSuccessful();}
        finally{db.endTransaction();}
    }
    static long number(SQLiteDatabase db,String sql){
        try(Cursor c=db.rawQuery(sql,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    @Test public void onlyActualIssuancesGetNewVersionsAndRollbackLosesBoth(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            for(String s:SchemaR27.DDL)if(s.contains("r27_certificate(")||s.contains(CertificateOriginR24.TABLE))db.execSQL(s);
            String n="SELECT count(*) FROM "+CertificateOriginR24.TABLE;
            write(db,"NOT_ISSUED",1,true);assertEquals(0,number(db,n));
            write(db,"ACTIVE",2,false);assertEquals(0,number(db,n));assertEquals(1,number(db,"SELECT issued_at FROM r27_certificate"));
            write(db,"ACTIVE",3,true);write(db,"ACTIVE",4,true);
            assertEquals(1,number(db,n));assertEquals(3,number(db,"SELECT issued_at FROM r27_certificate"));
            write(db,"ACTIVE",3+CertificateGateR27.VALID_MS,true);
            assertEquals(2,number(db,n));write(db,"REVOKED",4+CertificateGateR27.VALID_MS,true);
            assertEquals(2,number(db,n));assertEquals(2,number(db,"SELECT count(DISTINCT version_id) FROM "+CertificateOriginR24.TABLE));
        }
    }

    @Test public void learnedWeightsAndStateBindingAreDifferentIdentities(){
        var model=new java.util.TreeMap<String,Object>();
        String weights=StatsR27.sha256("precommitted-model");
        assertEquals(MODEL,MainlineFreezeProofR31.originalModel(model,MODEL));
        model.put("modelHash",weights);model.put("bindingSha256",MODEL);
        assertEquals(weights,MainlineFreezeProofR31.originalModel(model,MODEL));
        assertNotEquals(weights,MODEL);
    }
}
