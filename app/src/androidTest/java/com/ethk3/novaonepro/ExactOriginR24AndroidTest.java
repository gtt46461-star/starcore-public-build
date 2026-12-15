package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.RealConsentR24AndroidTest.*;
import static com.ethk3.novaonepro.ExactOriginR24.*;

/** Controlled foreign-key boundary. Does not create a V51 order or claim
 * that an isolated fixture passed the release and authorization gates. */
@RunWith(AndroidJUnit4.class)
public final class ExactOriginR24AndroidTest {
    static long count(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+TABLE,null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }
    static Object[] originals(SQLiteDatabase db)throws Exception{
        ledger(db);
        CertificateSU2.Authority a=CohortFinalR24AndroidTest.directoryFixture(db,0,T);
        ExactOriginR24.ensure(db);
        grant(db,ConsentDirectoryR24.page(db,null,RealConsentR24.Route.SU2,"",T+2),T+3);
        var user=RealConsentR24.read(db);
        select(db,user,a.candidate(),a.certificate,T+5,TARGET);
        String version;
        try(Cursor c=db.rawQuery(LOOKUP,new String[]{"SU2",a.certificate,a.candidate(),a.program,""+(T+4),""+(T+4)})){
            assertTrue(c.moveToFirst());version=c.getString(0);assertFalse(c.moveToNext());
        }
        long at=T+9;
        String proof=HashingSU1.text("controlled proof"),owner=HashingSU1.text("controlled owner"),record=HashingSU1.text("controlled observation");
        var inputs=new Prepared(version,TARGET,proof,owner,consent(db,TARGET),new TreeMap<>());
        assertEquals(user.generation,inputs.generation);assertEquals(user.id,inputs.grant);
        OwnerLedgerR24AndroidTest.row(db,"r974_exact_real_receipt","target_issue,trade_id,candidate_id,model_hash,certificate_hash,proof_hash,committed_at",
                TARGET,17,a.candidate(),a.program,a.certificate,proof,at);
        String h=seal(TARGET,17,version,user.id,user.generation,proof,record,owner,at,inputs.body.digest);
        return new Object[]{TARGET,17,version,user.id,user.generation,proof,record,owner,at,inputs.body.digest,
                OriginBodyR24.CODEC,inputs.body.length,inputs.body.bytes,h,
                TARGET,user.id,user.generation,RealConsentR24.ALLOW,17,proof,at,version,a.candidate(),a.certificate,a.program,at,at};
    }
    @Test public void crossedIdentityRollbackDuplicateAndReferencedVersion(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            Object[] args;
            try{args=originals(db);}catch(Exception ex){throw new AssertionError(ex);}
            for(int i=14;i<args.length;i++){
                Object[] mismatch=args.clone();
                mismatch[i]=i==26?T+86400000L:i==25?T-1:i==20?T+8:i==16||i==18?748L:HashingSU1.text("replaced");
                db.execSQL(INSERT,mismatch);
                assertEquals("scope "+i,0,count(db));
            }
            db.beginTransaction();
            try{db.execSQL(INSERT,args);assertEquals(1,count(db));}finally{db.endTransaction();}
            assertEquals(0,count(db));
            tx(db,()->db.execSQL(INSERT,args));
            assertEquals(1,count(db));
            try{db.execSQL(INSERT,args);fail();}catch(RuntimeException expected){assertTrue(expected.toString(),expected.toString().contains("R24_ORIGIN_CONFLICT"));}
            for(String forbidden:new String[]{"UPDATE "+TABLE+" SET generation=3","DELETE FROM "+CertificateOriginR24.TABLE}){
                try{db.execSQL(forbidden);fail();}catch(RuntimeException expected){assertTrue(expected.toString().contains("R24_"));}
            }
            assertEquals(1,count(db));
            tx(db,()->RealConsentR24.change(db,null,"",T+10));
            assertTrue(RealConsentR24.original(db,TARGET,BUNDLE,(String)args[22],(String)args[23],T+5,false).isEmpty());
            assertFalse(RealConsentR24.original(db,TARGET,BUNDLE,(String)args[22],(String)args[23],T+5,true).isEmpty());
        }
    }
}
