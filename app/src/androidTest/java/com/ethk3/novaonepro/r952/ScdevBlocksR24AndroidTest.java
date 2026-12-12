package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteConstraintException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import com.ethk3.novaonepro.r952.TrainingScanR24.*;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;
import static org.junit.Assert.*;

/** Test-only numbered inputs. Verifies the SCDEV parser and atomic block
 * store with the actual queue, with no future or permission records. */
@RunWith(AndroidJUnit4.class)
public class ScdevBlocksR24AndroidTest {
    @Test public void cursorAndBlockShareRollbackAndSurviveEveryReopen()throws Exception{
        File f=PreparedTurnsR24AndroidTest.fresh();
        File root=new File(f.getParentFile(),f.getName()+"-cas");assertTrue(root.mkdir());
        Map<String,Object> header=new TreeMap<>();
        header.put("revision","SCDEV1");header.put("game","PK10");header.put("build","test");
        header.put("scheduleRevision","fixture");header.put("bindings",Collections.emptyList());
        header.put("sourceManifestHash",sha("scdev-blocks"));
        DevelopmentInputCP9.Header h=new DevelopmentInputCP9.Header(StrictCanonicalJson.writeContext(header));
        List<Models.Draw> rows=new ArrayList<>();
        for(int i=0;i<590;i++)rows.add(row(i));
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DevelopmentInputCP9.Receipt r=DevelopmentInputCP9.write(bytes,h,rows);
        File source=new File(root,r.inputHash+TrainingCasCP12.INPUT_SUFFIX);
        try(FileOutputStream out=new FileOutputStream(source)){bytes.writeTo(out);}
        DevelopmentInputCP9.Split s=DevelopmentInputCP9.splitR24(rows.size(),20);
        Map<String,Object> p=new TreeMap<>();
        p.put("inputHash",r.inputHash);p.put("header",h.canonical);
        p.put("trainFirst",issue(s.trainFirst));p.put("trainLast",issue(s.trainEnd-1));
        p.put("validationFirst",issue(s.validationFirst));p.put("validationLast",issue(s.validationEnd-1));
        String protocol=sha(StrictCanonicalJson.writeContext(p));String[] id=new String[1];
        try{
            try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
                tx(db,()->{
                    ResearchTaskQueueR967.schema(db);TrainingSliceR24.install(db);TrainingScanR24.install(db);
                    id[0]=ResearchTaskQueueR967.enqueue(db,"TRAIN_CANDIDATE","blockReplay",issue(0),protocol,r.inputHash,"blockAction");
                });
            }
            Request q=new Request(id[0],r.inputHash,protocol,r.byteCount,20,s.trainN,p);
            int consumed=0,blocks=0;
            while(consumed<590)try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f)){
                Lease l=PreparedTurnsR24AndroidTest.claim(db,System.currentTimeMillis(),true);assertNotNull(l);
                Progress prior=TrainingScanR24.load(db,q);assertEquals(consumed,prior.rows);
                Progress n=TrainingCasCP12.scanR24(root,q,prior,Long.MAX_VALUE);
                if(consumed==0){
                    db.beginTransaction();
                    try{TrainingScanR24.commit(db,q,prior,n,l);}
                    finally{db.endTransaction();}
                    assertEquals("0",value(db,"SELECT count(*) FROM "+ScdevBlocksR24.TABLE));
                    assertEquals(0,TrainingScanR24.load(db,q).rows);
                }
                tx(db,()->{
                    TrainingScanR24.commit(db,q,prior,n,l);
                    assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"SCAN",0));
                });
                blocks++;consumed=n.rows;
                assertEquals(""+blocks,value(db,"SELECT count(*) FROM "+ScdevBlocksR24.TABLE));
            }
            assertEquals(5,blocks);
            MemoryBudgetCP4 memory=new MemoryBudgetCP4(8L<<20);
            try(SQLiteDatabase db=PreparedTurnsR24AndroidTest.open(f);
                TrainingCasCP12.LockedFile locked=TrainingCasCP12.open(root,q.input,TrainingCasCP12.INPUT_SUFFIX)){
                Progress complete=TrainingScanR24.load(db,q);
                assertTrue(complete.complete());
                assertEquals(5,ScdevBlocksR24.load(db,q,complete).size());
                for(int pass=0;pass<3;pass++){
                    try(DevelopmentInputCP9.Input in=ScdevBlocksR24.open(db,locked,q,complete,memory)){
                        DevelopmentProductionCP12.verifySeedRange(p,in,in.split(20));
                        for(int i=589;i>=0;i-=13){
                            assertEquals(issue(i),in.issue(i));assertEquals(rows.get(i).openTime,in.openTime(i));
                            assertEquals(rows.get(i).numbers[0],in.actual(i,1));
                        }
                    }
                    if(pass==0){
                        try{db.execSQL("UPDATE "+ScdevBlocksR24.TABLE+" SET first_time=last_time");fail();}
                        catch(SQLiteConstraintException expected){assertNotNull(expected.getMessage());}
                    }else if(pass==1){
                        db.execSQL("DROP TRIGGER r24_scdev_keep");
                        db.execSQL("DELETE FROM "+ScdevBlocksR24.TABLE+" WHERE lo=128");
                        assertNull(ScdevBlocksR24.load(db,q,complete));
                    }
                }
                db.execSQL("DROP TRIGGER r24_scdev_constant");
                db.execSQL("UPDATE "+ScdevBlocksR24.TABLE+" SET raw_hash=origin WHERE lo=0");
                try{ScdevBlocksR24.load(db,q,complete);fail();}
                catch(IllegalArgumentException expected){assertEquals("R24_SCDEV_BLOCK_CONFLICT",expected.getMessage());}
            }
            memory.trimReusableR24();assertEquals(0,memory.used());
            try(RandomAccessFile raw=new RandomAccessFile(source,"rw")){
                raw.seek(2000);int old=raw.read();raw.seek(2000);raw.write(old^8);
            }
            try(TrainingCasCP12.LockedFile bad=TrainingCasCP12.open(root,q.input,TrainingCasCP12.INPUT_SUFFIX)){fail();}
            catch(IllegalArgumentException e){assertEquals("TRAIN_CAS_HASH",e.getMessage());}
        }finally{
            SQLiteDatabase.deleteDatabase(f);source.delete();new File(root,"publication.lock").delete();root.delete();
        }
    }
}
