package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.io.*;
import org.json.JSONObject;
import com.ethk3.novaonepro.CheckpointReportAuditR32;
import com.ethk3.novaonepro.StorageLedgerR31;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

public final class RecoveryBacklog35Test {
    @Test public void latestStatusOnlyAndRepeatedSamplesPreserveCursor(){
        try(var db=SQLiteDatabase.create(null)){
            db.beginTransaction();
            try{
                CheckpointRecoveryR335.ensureSchema(db);
                String key=StatsR27.sha256("checkpoint-under-recovery");
                String missing="NO_EXACT_BYTES_IN_HOT_COLD_OR_RECOVERY_INTAKE; OLD_IDENTITY_PRESERVED";
                RecoveryLedgerR341.record(db,key,1,"ref","WAIT_SOURCE","test","",null,null,missing,10);
                RecoveryLedgerR341.record(db,key,2,"ref","WAIT_BUDGET","test","",null,8L,"verification deferred",50);
                db.execSQL("INSERT INTO r335_checkpoint_recovery(expected_hash,owner_identity,status,attempts,child_cursor,updated_seq)"
                        +" VALUES(?,'ref','WAIT_BUDGET',2,17,2)",new Object[]{key});
                var observed=CheckpointRecoveryR335.report(db);
                System.out.println("SYNTHETIC historical missing -> awaiting verification "+observed);
                assertTrue(observed.containsKey("currentByObjectR35"));
                Map<?,?> latest=(Map<?,?>)observed.get("currentByObjectR35");
                assertNull(latest.get("MISSING"));
                assertEquals(1L,latest.get("AVAILABLE_UNVERIFIED"));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
    }

    @Rule public final TemporaryFolder temp=new TemporaryFolder();

    @Test public void independentAuditAndRestartSeparateAbsentOversizeAndCorrupt()throws Exception{
        File root=temp.newFolder("checkpoints").getCanonicalFile();
        Set<String> keys=new TreeSet<>();
        for(int i=0;i<575;i++){
            String key=StatsR27.sha256("synthetic-"+i);
            assertTrue(keys.add(key));
            if(i>=556)try(RandomAccessFile f=new RandomAccessFile(new File(root,key+".bin"),"rw")){
                f.setLength((8L<<20)+1);
            }
        }
        String corrupt=StatsR27.sha256("missing-original");
        keys.add(corrupt);
        try(FileOutputStream out=new FileOutputStream(new File(root,corrupt+".bin"))){out.write(1);}
        StringWriter observations=new StringWriter();
        JSONObject summary=CheckpointReportAuditR32.observe(root,keys,observations,()->true);
        assertEquals(556,summary.getInt("missingObjects"));
        assertEquals(19,summary.getInt("byteVerificationNotRun"));
        assertEquals(1,summary.getInt("corruptObjects"));
        assertFalse(summary.getBoolean("sourceClosureVerified"));
        File path=temp.newFile("census.db");
        String held=null;
        try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            String[] rows=observations.toString().split("\n");
            for(int page=0;page<keys.size();page+=4){
                db.beginTransaction();
                try{
                    if(page==0)CheckpointRecoveryR335.ensureSchema(db);
                    for(int i=page;i<page+4;i++){
                        JSONObject o=new JSONObject(rows[i]);
                        String hash=o.getString("expectedSha256");
                        String reason;
                        switch(o.getString("availability")){
                            case "MISSING_OBJECT":reason=CheckpointRecoveryR335.ABSENT_R35;break;
                            case "NOT_RUN_COMPACT_BYTE_BUDGET":reason="RECENSUS_TIME_BUDGET";held=hash;break;
                            case "CORRUPT_HASH_MISMATCH":reason="RECENSUS_INVALID";break;
                            default:throw new AssertionError(o);
                        }
                        CheckpointRecoveryR335.gapR35(db,hash,reason,1L+i);
                    }
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
            }
            assertNotNull(held);
            db.execSQL("UPDATE r335_checkpoint_recovery SET child_cursor=17 WHERE expected_hash=?",new Object[]{held});
        }
        try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.beginTransaction();
            try{
                CheckpointRecoveryR335.gapR35(db,held,"RECENSUS_TIME_BUDGET",1000);
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            try(var c=db.rawQuery("SELECT child_cursor FROM r335_checkpoint_recovery WHERE expected_hash=?",new String[]{held})){
                assertTrue(c.moveToFirst());assertEquals(17,c.getInt(0));
            }
            var report=CheckpointRecoveryR335.report(db);
            Map<?,?> current=(Map<?,?>)report.get("currentByObjectR35");
            System.out.println("SYNTHETIC measured files "+current+" after SQLite restart");
            assertEquals(556L,current.get("MISSING"));
            assertEquals(19L,current.get("AVAILABLE_UNVERIFIED"));
            assertEquals(1L,current.get("MISMATCH"));
            assertEquals(1L,report.get("oldestUnresolvedUpdateMsR35"));
        }
    }
    @Test public void storageUnmeasuredOrOvercommittedLimitsOnlyResearch(){
        Map<String,Object> sample=new HashMap<>();
        sample.put("freeDiskBytes",1L<<36);sample.put("unallocatedReservationBytes",0L);
        assertTrue(StorageLedgerR31.restrictResearchR35(sample));
        sample.put("physicalMeasurementComplete",true);
        assertFalse(StorageLedgerR31.restrictResearchR35(sample));
        sample.put("unallocatedReservationBytes",(1L<<36)-4096L);
        assertTrue(StorageLedgerR31.restrictResearchR35(sample));
    }
}
