package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.RealConsentR24.*;

@RunWith(AndroidJUnit4.class)
public class RealConsentR24AndroidTest {
    static final String TARGET="202612100303",BUNDLE=HashingSU1.text("bundle"),ROSTER=HashingSU1.text("roster");
    static final long T=1795900000000L;
    static void tx(SQLiteDatabase db,Runnable action){
        db.beginTransaction();try{action.run();db.setTransactionSuccessful();}finally{db.endTransaction();}
    }
    static void minimal(SQLiteDatabase db){
        db.execSQL("CREATE TABLE app_state(state_key TEXT PRIMARY KEY,state_value TEXT,updated_at INTEGER)");
    }
    static void ledger(SQLiteDatabase db){
        minimal(db);RealConsentR24.ensure(db);
        db.execSQL("CREATE TABLE "+UnifiedResearchChoiceR932.TABLE+
                "(target_issue TEXT PRIMARY KEY,bundle_hash TEXT,consumer TEXT,candidate_id TEXT,certificate_hash TEXT,roster_hash TEXT,frozen_at INTEGER)");
    }
    static void select(SQLiteDatabase db,State s,String id,String certificate,long t,String target){
        tx(db,()->{
            db.execSQL("INSERT INTO "+UnifiedResearchChoiceR932.TABLE+" VALUES(?,?,?,?,?,?,?)",
                    new Object[]{target,BUNDLE,INVENTED,id,certificate,ROSTER,t+1});
            RealConsentR24.freeze(db,s,target,BUNDLE,INVENTED,id,certificate,ROSTER,t,t+1);
        });
    }
    static void grant(SQLiteDatabase db,ConsentDirectoryR24.Page p,long now){
        assertTrue(p.entries.get(0).display(),p.entries.get(0).valid());
        tx(db,()->ConsentDirectoryR24.commit(db,null,p,p.entries.get(0),now));
    }
    @Test public void switchingOffBeforeAnyResearchSchemaAndWithoutAnExistingSetting(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            minimal(db);
            for(Route r:Route.values()){
                assertFalse(enabled(db,r));
                assertTrue(ConsentDirectoryR24.page(db,null,r,"",T).entries.isEmpty());
            }
            tx(db,()->change(db,null,"",T));
            assertEquals(OFF,read(db).reason);assertEquals(1,read(db).generation);
            tx(db,()->change(db,null,"",T));
            assertEquals(OFF,read(db).reason);assertEquals(2,read(db).generation);
        }
    }
    @Test public void originalLeagueAuthorityAfterThirtyTwoOthersAndNoSu1Controls()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ledger(db);
            var a=CohortFinalR24AndroidTest.directoryFixture(db,32,T);
            var page=ConsentDirectoryR24.page(db,null,Route.SU2,"",T+2);
            assertEquals(32,page.entries.size());
            for(var v:page.entries)assertFalse(v.valid());
            assertFalse(page.next.isEmpty());
            var next=ConsentDirectoryR24.page(db,null,Route.SU2,page.next,T+2);
            assertEquals(1,next.entries.size());assertEquals("",next.next);
            assertEquals(a.candidate(),next.entries.get(0).candidate);
            assertEquals(a.certificate,next.entries.get(0).certificate);
            assertFalse(enabled(db,Route.SU2));
            grant(db,next,T+3);
            var s=read(db);
            for(Route r:Route.values())assertEquals(r==Route.SU2,enabled(db,r));
            select(db,s,a.candidate(),a.certificate,T+5,TARGET);
            assertEquals("",original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+5,true));
            assertFalse(original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+2,true).isEmpty());
            assertFalse(original(db,TARGET,ROSTER,a.candidate(),a.certificate,T+5,true).isEmpty());
            assertFalse(original(db,TARGET,BUNDLE,CertificateSU1.PREFIX+a.genome,a.certificate,T+5,true).isEmpty());
            assertFalse(original(db,TARGET,BUNDLE,a.candidate(),ROSTER,T+5,true).isEmpty());
            tx(db,()->change(db,null,"",T+7));
            assertEquals(OFF,original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+5,true));
            assertThrows(IllegalStateException.class,()->grant(db,next,T+8));
            var refresh=ConsentDirectoryR24.page(db,null,Route.SU2,page.next,T+9);
            grant(db,refresh,T+10);
            assertEquals(CHANGED,original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+5,true));
            assertEquals("",original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+5,false));
            assertThrows(RuntimeException.class,()->db.execSQL("DELETE FROM "+TABLE));
            String second="202612100304";
            select(db,s,a.candidate(),a.certificate,T+12,second);
            assertEquals(CHANGED,original(db,second,BUNDLE,a.candidate(),a.certificate,T+12,true));
            db.execSQL("UPDATE "+UnifiedResearchChoiceR932.TABLE+" SET roster_hash='tamper'");
            assertFalse(original(db,TARGET,BUNDLE,a.candidate(),a.certificate,T+5,false).isEmpty());
            System.out.println("R24_CONSENT_PAGES controlled=true page=32+1 event="+s.id+" oldRegrantRejected=true");
        }
    }

    @Test public void staleApprovalAndRollbackCannotEnableAccess()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ledger(db);
            var a=CohortFinalR24AndroidTest.directoryFixture(db,0,T);
            var first=ConsentDirectoryR24.page(db,null,Route.SU2,"",T+2);
            assertEquals(1,first.entries.size());assertTrue(first.entries.get(0).valid());
            db.beginTransaction();
            try{
                ConsentDirectoryR24.commit(db,null,first,first.entries.get(0),T+3);
                assertTrue(enabled(db,Route.SU2));
            }finally{db.endTransaction();}
            assertFalse(enabled(db,Route.SU2));
            assertThrows(IllegalStateException.class,()->grant(db,first,a.expires));
            assertFalse(enabled(db,Route.SU2));
            db.execSQL("INSERT INTO r26_certificate_revocation VALUES(?,'CONTROLLED_CLOSE',?)",new Object[]{a.certificate,T+4});
            assertThrows(IllegalStateException.class,()->grant(db,first,T+5));
            assertFalse(enabled(db,Route.SU2));
            var after=ConsentDirectoryR24.page(db,null,Route.SU2,"",T+6);
            assertFalse(after.entries.get(0).valid());
        }
    }
}
