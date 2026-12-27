package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

/** These comparisons are made after original gate verification, never as a credential. */
public final class PublishedProof35Test {
    private static final String POLICY=StatsR27.sha256("policy");
    private static final String GATES="{\"gateEvidenceR31\":{\"hits\":600,\"acts\":1440}}";
    private static final String DIGEST=StatsR27.sha256(GATES);
    private static boolean matches(SQLiteDatabase db,long issued) {
        return MainlineFreezeProofR31.Authority.samePublication(db,POLICY,DIGEST,issued,GATES);
    }
    private static void seed(SQLiteDatabase db,long issued) {
        db.execSQL("CREATE TABLE r27_certificate(policy_hash TEXT,evidence_digest TEXT,gates_json TEXT,"+
                "gate_version TEXT,status TEXT,issued_at INTEGER,expires_at INTEGER)");
        db.execSQL("INSERT INTO r27_certificate VALUES(?,?,?,?,'ACTIVE',?,?)",
                new Object[]{POLICY,DIGEST,GATES,CertificateGateR27.GATE_VERSION,issued,issued+3600000});
    }
    @Test public void aChangedOriginalCannotSupplyMetricsToThePreviousProof() throws Exception {
        File f=File.createTempFile("typed35",".db");
        long issued=System.currentTimeMillis()-1000;
        try {
            try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)) {
                seed(db,issued);
                assertTrue(matches(db,issued));
                for(String expression:new String[]{"policy_hash='changed'","evidence_digest='changed'",
                        "status='REVOKED'","gate_version='other'","issued_at=issued_at-1",
                        "gates_json=replace(gates_json,'600','601')","expires_at=issued_at",
                        "expires_at='tomorrow'","expires_at=NULL","gates_json=NULL"}){
                    db.beginTransaction();
                    try{
                        db.execSQL("UPDATE r27_certificate SET "+expression);
                        assertFalse(expression,matches(db,issued));
                    }finally{db.endTransaction();}
                    assertTrue("rolled back "+expression,matches(db,issued));
                }
                db.execSQL("UPDATE r27_certificate SET status='REVOKED'");
            }
            try(var fresh=SQLiteDatabase.openOrCreateDatabase(f,null)){
                assertFalse(matches(fresh,issued));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void duplicateRowsFutureAndOversizePublicationCannotBeAmbiguous() throws Exception {
        File f=File.createTempFile("typed35",".db");
        long issued=System.currentTimeMillis()-1000;
        try(var db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            seed(db,issued);
            assertTrue(matches(db,issued));
            db.beginTransaction();
            try{
                db.execSQL("INSERT INTO r27_certificate SELECT * FROM r27_certificate");
                assertFalse(matches(db,issued));
            }finally{db.endTransaction();}
            db.beginTransaction();
            try{
                db.execSQL("UPDATE r27_certificate SET issued_at=issued_at+120000");
                assertFalse(matches(db,issued+120000));
            }finally{db.endTransaction();}
            String large=new String(new char[65537]).replace('\0','1');
            db.execSQL("UPDATE r27_certificate SET gates_json=?",new Object[]{large});
            assertFalse(MainlineFreezeProofR31.Authority.samePublication(db,POLICY,DIGEST,issued,large));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
