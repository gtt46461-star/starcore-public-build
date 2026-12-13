package com.ethk3.novaonepro;

import static org.junit.Assert.*;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;

/** Local diagnostic score stream. No enrollment in a versioned evaluation or a production ledger. */
public final class CalibrationInputsR24AndroidTest {
    private static final String OBS = CandidateCalibrationR932.OBS;
    private static final String STUDY = CandidateCalibrationR932.STUDY;
    private static final String FIRST = "202612121357";
    private static final String KEY = "algorithm:CAL-R24-DIAGNOSTIC";
    private static final String STRUCTURE = sha("ast"), BUNDLE = sha("bundle"), SELECTOR = sha("select");

    private static String sha(String value) { return V51ChecksumEngine.sha256(value); }

    private static SQLiteDatabase fixture() {
        SQLiteDatabase db = SQLiteDatabase.create(null);
        db.beginTransaction();
        CandidateCalibrationR932.schema(db);
        DrawDependencyInputCP12.schemaWithinMigration(db);
        ChampionProbabilityEvidenceR82.schema(db);
        db.execSQL("CREATE TABLE " + ResearchMultiplicityR932.IDENTITY
                + "(candidate_key TEXT PRIMARY KEY,hypothesis_hash TEXT,structure_hash TEXT)");
        db.execSQL("INSERT INTO " + ResearchMultiplicityR932.IDENTITY + " VALUES(?,?,?)",
                new Object[]{KEY,sha("hypothesis"),STRUCTURE});
        db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,open_time INTEGER,"
                + "n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER)");
        db.execSQL("CREATE TABLE " + FixedResearchWindowR932.CHAMPION
                + "(target_issue TEXT,bundle_hash TEXT,input_hash TEXT,selection_hash TEXT,position INTEGER,"
                + "n1 INTEGER,n2 INTEGER,n3 INTEGER,prediction_hash TEXT,frozen_at INTEGER,PRIMARY KEY(target_issue,bundle_hash))");
        db.setTransactionSuccessful();
        db.endTransaction();
        return db;
    }

    private static void save(SQLiteDatabase db,String issue,int position,int third,double score) {
        assertNull(CandidateCalibrationR932.captureOrPredict(db,KEY,STRUCTURE,BUNDLE,SELECTOR,
                issue,sha(KEY+issue),score,position,1,2,third));
    }

    private static String study(SQLiteDatabase db) {
        return CandidateCalibrationR932.study(db,KEY,STRUCTURE,BUNDLE,SELECTOR);
    }

    private static String sample(SQLiteDatabase db) {
        String target=FIRST;
        for(int j=0;j<241;j++){
            db.beginTransaction();
            try {
                save(db,target,5,3,.1+(j%19)/25.0);
                Models.Draw draw = new Models.Draw();
                draw.issue=target;
                draw.openTime=System.currentTimeMillis()+1;
                for(int i=0;i<10;i++) draw.numbers[i]=(i+j)%10+1;
                db.execSQL("INSERT INTO draws VALUES(?,0,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{target,draw.openTime,draw.numbers[0],draw.numbers[1],draw.numbers[2],draw.numbers[3],
                                draw.numbers[4],draw.numbers[5],draw.numbers[6],draw.numbers[7],draw.numbers[8],draw.numbers[9]});
                CandidateCalibrationR932.settle(db,draw);
                CandidateCalibrationR932.settle(db,draw);
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            if(j<240) target=TargetIssueResolver.next(target).targetIssue;
        }
        try(Cursor c=db.rawQuery("SELECT state,captured_n,settled_n FROM "+STUDY,null)){
            assertTrue(c.moveToFirst());
            assertEquals("READY",c.getString(0));
            assertEquals(241,c.getInt(1));
            assertEquals(241,c.getInt(2));
            assertFalse(c.moveToNext());
        }
        return target;
    }

    @Test public void samePredictionHashDoesNotAuthorizeAnotherAction() {
        try(SQLiteDatabase db=fixture()){
            db.beginTransaction();
            try {
                save(db,FIRST,5,3,.2);
                save(db,FIRST,5,3,.2);
                assertThrows(IllegalStateException.class,()->save(db,FIRST,5,3,.3));
                assertThrows(IllegalStateException.class,()->save(db,FIRST,5,4,.2));
                assertThrows(IllegalStateException.class,()->save(db,FIRST,6,3,.2));
            } finally { db.endTransaction(); }
        }
    }

    @Test public void fixedEndpointsAndReplayedSettlement() throws Exception {
        try(SQLiteDatabase db=fixture()){
            String last=sample(db);
            CandidateCalibrationR932.FitSnapshot fit=CandidateCalibrationR932.loadFit(db,study(db));
            assertEquals(last,fit.issues[240]);
            assertEquals(FIRST,fit.issues[0]);
            assertEquals(ResearchEvaluationRunR967.endpoint(KEY,FIRST,120),fit.issues[119]);
            assertEquals(ResearchEvaluationRunR967.endpoint(KEY,FIRST,121),fit.issues[120]);
            assertEquals(ResearchEvaluationRunR967.endpoint(KEY,FIRST,122),fit.issues[121]);
            for(int j=0;j<241;j++)assertEquals((j+4)%10<3?1:0,fit.hits[j],0);
            String model=CandidateCalibrationR932.fitModel(fit);
            db.beginTransaction();
            try {
                assertTrue(CandidateCalibrationR932.publishFit(db,fit,model));
                assertFalse(CandidateCalibrationR932.publishFit(db,fit,model));
                db.setTransactionSuccessful();
            } finally { db.endTransaction(); }
            assertFalse(CandidateCalibrationR932.qualificationForStudyCP12(db,fit.study).qualified());
        }
    }

    @Test public void mutablePreparedInputAndSameHitDifferentDrawCannotBePublished() {
        try(SQLiteDatabase db=fixture()) {
            String last=sample(db);
            CandidateCalibrationR932.FitSnapshot prepared=CandidateCalibrationR932.loadFit(db,study(db));
            String model=CandidateCalibrationR932.fitModel(prepared);
            db.beginTransaction();
            try {
                prepared.hits[5]=1-prepared.hits[5];
                assertThrows(IllegalStateException.class,()->CandidateCalibrationR932.publishFit(db,prepared,model));
                prepared.hits[5]=1-prepared.hits[5];
                db.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new Object[]{last});
                assertThrows(IllegalStateException.class,()->CandidateCalibrationR932.publishFit(db,prepared,model));
                try(Cursor c=db.rawQuery("SELECT count(*) FROM "+CandidateCalibrationR932.MODEL,null)){
                    assertTrue(c.moveToFirst());assertEquals(0,c.getInt(0));
                }
            } finally { db.endTransaction(); }
        }
    }

    @Test public void everyOriginalAndItsLabelMustReopen() {
        try(SQLiteDatabase db=fixture()){
            String last=sample(db);
            String key=study(db);
            CandidateCalibrationR932.FitSnapshot clean=CandidateCalibrationR932.loadFit(db,key);
            assertNotNull(clean);
            for(String change:new String[]{"candidate_key='other'","structure_hash='"+sha("wrong")+"'",
                    "bundle_hash='"+sha("foreign")+"'", "selection_hash='"+sha("leak")+"'",
                    "hit=1-hit","n2=n3","prediction_hash=''","position=0","frozen_at=0"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE "+OBS+" SET "+change+" WHERE target_issue=?",new Object[]{last});
                    assertThrows(change,IllegalStateException.class,()->CandidateCalibrationR932.loadFit(db,key));
                }finally{db.endTransaction();}
            }
            assertEquals(clean.evidenceHash,CandidateCalibrationR932.loadFit(db,key).evidenceHash);
            db.execSQL("UPDATE "+STUDY+" SET settled_n=240");
            assertThrows(IllegalStateException.class,()->CandidateCalibrationR932.loadFit(db,key));
        }
    }
}
