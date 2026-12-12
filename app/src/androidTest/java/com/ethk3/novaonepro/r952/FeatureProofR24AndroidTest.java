package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteConstraintException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.ResearchTaskQueueR967.Lease;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.r952.DevelopmentProductionCP12.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.sha;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.tx;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.value;
import static com.ethk3.novaonepro.r952.PreparedTurnsR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class FeatureProofR24AndroidTest {
    static final String PROOF=FeatureProofR24.TABLE;
    static long metric(String name){return count(FeatureProofR24.statistics(),name);}
    static Lease next(SQLiteDatabase db){
        Lease l=claim(db,System.currentTimeMillis()+1000,true);assertNotNull(l);return l;
    }
    static String page(SQLiteDatabase db,int n,AtomSpecCP4 spec,boolean hot){
        Lease l=next(db);Protocol p=readProtocol(db,l);
        FeaturePrefix before=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
        assertEquals(hot,before.applies(db));
        List<FeatureRow> rows=new ArrayList<>();
        String sum=before.hash;
        for(int i=0;i<n;i++){
            FeatureRow row=feature(l,spec,before.next+i);
            rows.add(row);sum=sha(sum+"|"+row.hash);
        }
        String verified=sum;
        tx(db,()->assertTrue(commitFeaturePage(db,l,p,before,rows,verified)));
        return verified;
    }
    static void reject(Runnable mutation){
        try{mutation.run();fail("immutable page accepted a mutation");}
        catch(SQLiteConstraintException expected){assertNotNull(expected.getMessage());}
    }
    @Test public void coldHotReopenAndRetainExactOriginalChain()throws Exception{
        File f=fresh();AtomSpecCP4 atom=original();String last=null;
        try{
            try(SQLiteDatabase db=open(f)){
                setupQueue(db,1);
                assertTrue(featureGuardsR80(db));
                long old=metric("oldPrefixRows"),observed=metric("newPageRows");
                int n=0;
                for(int width:new int[]{1,1,1,1,16,64,1,16,1}){
                    last=page(db,width,atom,true);n+=width;
                }
                assertEquals("9",value(db,"SELECT count(*) FROM "+PROOF));
                assertEquals("102",value(db,"SELECT count(*) FROM "+ROWS));
                assertEquals(old,metric("oldPrefixRows"));
                assertEquals(observed+n-1,metric("newPageRows"));
                reject(()->db.execSQL("UPDATE "+PROOF+" SET prefix_before=digest"));
                reject(()->db.execSQL("DELETE FROM "+PROOF));
                reject(()->db.execSQL("INSERT OR REPLACE INTO "+PROOF+" SELECT * FROM "+PROOF));
                reject(()->db.execSQL("INSERT OR REPLACE INTO "+QUEUE+" SELECT * FROM "+QUEUE));
                reject(()->db.execSQL("UPDATE "+ROWS+" SET actual_number=9"));
            }
            try(SQLiteDatabase db=open(f)){
                Lease l=next(db);Protocol p=readProtocol(db,l);
                long old=metric("oldPrefixRows");
                try{FeatureProofR24.read(db,l,p,0);fail();}
                catch(DevelopmentProductionCP12.Wait expected){assertEquals("TRAIN_PREFIX_REVIEW_PAGE",expected.reason);}
                FeaturePrefix verified=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
                assertEquals(102,verified.next);assertEquals(last,verified.hash);
                assertEquals(readPrefix(db,l,p,1320).hash,verified.hash);
                assertEquals(102,metric("oldPrefixRows")-old);
                tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"REOPEN",0)));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void triggerRestorationCannotHideMiddlePayloadOrProofChange()throws Exception{
        for(String mode:new String[]{"PAYLOAD","PROOF","GAP","CHANGE_AFTER_READ"}){
            File f=fresh();AtomSpecCP4 atom=original();
            try(SQLiteDatabase db=open(f)){
                setupQueue(db,1);page(db,16,atom,true);page(db,1,atom,true);page(db,1,atom,true);
                Lease l=next(db);Protocol p=readProtocol(db,l);
                FeaturePrefix checked=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
                switch(mode){
                    case "PROOF":
                        db.execSQL("DROP TRIGGER r24_feature_const");
                        db.execSQL("UPDATE "+PROOF+" SET prior=prefix_after WHERE lo=16");
                        tx(db,()->FeatureProofR24.install(db));break;
                    case "GAP":
                        db.execSQL("DROP TRIGGER r24_feature_keep");
                        db.execSQL("DELETE FROM "+PROOF+" WHERE lo=16");
                        tx(db,()->FeatureProofR24.install(db));break;
                    default:
                        db.execSQL("DROP TRIGGER cp12_feature_no_update");
                        db.execSQL("UPDATE "+ROWS+" SET feature_payload=zeroblob(18) WHERE row_index=7");
                        tx(db,()->DevelopmentProductionCP12.schema(db));break;
                }
                if(mode.equals("CHANGE_AFTER_READ")){
                    FeatureRow r=feature(l,atom,18);
                    try{
                        tx(db,()->commitFeaturePage(db,l,p,checked,Collections.singletonList(r),sha(checked.hash+"|"+r.hash)));
                        fail();
                    }catch(DevelopmentProductionCP12.Wait e){assertEquals("TRAIN_PREFIX_SCHEMA_CHANGED",e.reason);}
                }
                try{FeatureProofR24.read(db,l,p,Long.MAX_VALUE);fail(mode);}
                catch(IllegalStateException expected){assertEquals("TRAIN_FEATURE_PROOF_CONFLICT",expected.getMessage());}
                assertEquals("18",value(db,"SELECT count(*) FROM "+ROWS));
                tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"HOLD",0)));
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void incompleteGuardsNeverProduceAHotPrefix()throws Exception{
        File f=fresh();AtomSpecCP4 atom=original();
        try(SQLiteDatabase db=open(f)){
            setupQueue(db,1);page(db,16,atom,true);
            db.execSQL("DROP TRIGGER cp12_feature_no_update");
            long full=metric("unguardedReads");page(db,1,atom,false);
            assertEquals(full+1,metric("unguardedReads"));
            tx(db,()->DevelopmentProductionCP12.schema(db));
            long old=metric("oldPrefixRows");page(db,1,atom,true);
            assertEquals(old+17,metric("oldPrefixRows"));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void expiredBudgetDoesNotInvalidateAnAuthenticatedPrefix()throws Exception{
        File f=fresh();AtomSpecCP4 atom=original();
        try(SQLiteDatabase db=open(f)){
            setupQueue(db,1);page(db,16,atom,true);String digest=page(db,4,atom,true);
            Lease l=next(db);Protocol p=readProtocol(db,l);
            long old=metric("oldPrefixRows"),fresh=metric("newPageRows");
            for(int i=0;i<3;i++){
                ResearchWorkBudgetR927.Scope scope=ResearchWorkBudgetR927.enter(1L);
                try{
                    android.os.SystemClock.sleep(8L);
                    FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
                    fail("expired budget");
                }catch(ResearchWorkBudgetR927.Yield expected){
                    assertEquals("TRAIN_SLICE_EXHAUSTED",TrainingSliceR24.preemption(expected));
                }finally{ResearchWorkBudgetR927.leave(scope);}
            }
            FeaturePrefix verified=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
            assertEquals(20,verified.next);assertEquals(digest,verified.hash);
            assertEquals(old,metric("oldPrefixRows"));
            assertEquals(fresh+4,metric("newPageRows"));
            tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,l,l.cursor,"DONE",0)));
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    private static void migrateDeletion(SQLiteDatabase db){
        db.execSQL("CREATE TABLE research_retention_permit_v2(archive_id,source_rowid,source_table)");
        db.execSQL("CREATE TABLE research_evidence_archive_v2(archive_id,state)");
        db.execSQL("DROP TRIGGER r967_task_active_delete");
        db.execSQL(TaskBirthR24.PERMIT);
    }
    @Test public void permitAwareQueueRequiresMigrationAndMaintainsReviewContinuity()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupQueue(db,1);migrateDeletion(db);
            AtomSpecCP4 atom=original();
            page(db,3,atom,false);
            tx(db,()->TaskBirthR24.attach(db));
            long fallback=metric("unguardedReads");
            page(db,4,atom,true);page(db,2,atom,true);
            assertEquals(fallback,metric("unguardedReads"));
            assertEquals("9",value(db,"SELECT count(*) FROM "+ROWS));
            db.execSQL("DROP TRIGGER r24_train_birth_end");
            db.execSQL("CREATE TRIGGER r24_train_birth_end AFTER DELETE ON "+QUEUE+" BEGIN SELECT 1; END");
            page(db,1,atom,false);assertEquals(fallback+1,metric("unguardedReads"));
        }
    }
    @Test public void identicalReclaimedLeaseCannotInheritAnEarlierTasksPreemptedRows()throws Exception{
        for(boolean recreate:new boolean[]{false,true})try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupQueue(db,1);migrateDeletion(db);tx(db,()->TaskBirthR24.attach(db));
            Lease first=next(db);Protocol p=readProtocol(db,first);
            FeaturePrefix checked=FeatureProofR24.read(db,first,p,Long.MAX_VALUE);
            PreparedFeaturePageR77 waiting=new PreparedFeaturePageR77(first,db.getPath(),checked);
            assertTrue(waiting.add(feature(first,original(),0)));retainPreparedFeaturesR77(waiting);
            tx(db,()->assertTrue(ResearchTaskQueueR967.yield(db,first,first.cursor,"REALTIME_PRIORITY",0)));
            if(recreate){
                db.execSQL("CREATE TEMP TABLE saved AS SELECT * FROM "+QUEUE);
                db.execSQL("INSERT INTO research_evidence_archive_v2 VALUES('TEST','VERIFIED')");
                db.execSQL("INSERT INTO research_retention_permit_v2 SELECT 'TEST',rowid,? FROM "+QUEUE,new Object[]{QUEUE});
                db.execSQL("DELETE FROM "+QUEUE);
                db.execSQL("INSERT INTO "+QUEUE+" SELECT * FROM saved");
            }
            Lease replacement=next(db);
            assertTrue(replacement.generation>first.generation);
            FeaturePrefix rechecked=FeatureProofR24.read(db,replacement,p,Long.MAX_VALUE);
            assertEquals(rechecked.hash,checked.hash);
            PreparedFeaturePageR77 taken=takeForPrefixR24(replacement,db,rechecked);
            if(recreate)assertNull(taken);
            else{assertSame(waiting,taken);taken.close();}
            assertEquals("0",value(db,"SELECT count(*) FROM "+ROWS));
        }
    }
    @Test public void identicalLeaseAfterAuthorizedPruneCannotReusePreparedPage()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            setupQueue(db,1);migrateDeletion(db);tx(db,()->TaskBirthR24.attach(db));
            Lease l=next(db);Protocol p=readProtocol(db,l);
            FeaturePrefix prefix=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
            assertTrue(prefix.applies(db));assertEquals(0,prefix.epoch);
            FeatureRow row=feature(l,original(),0);
            db.execSQL("CREATE TEMP TABLE saved AS SELECT * FROM "+QUEUE);
            reject(()->db.execSQL("DELETE FROM "+QUEUE));
            db.execSQL("INSERT INTO research_evidence_archive_v2 VALUES('TEST','VERIFIED')");
            db.execSQL("INSERT INTO research_retention_permit_v2 SELECT 'TEST',rowid,? FROM "+QUEUE,new Object[]{QUEUE});
            db.execSQL("DELETE FROM "+QUEUE);
            db.execSQL("INSERT INTO "+QUEUE+" SELECT * FROM saved");
            assertTrue(FeatureProofR24.guardEpoch(db,l.id)>0);
            try{
                tx(db,()->commitFeaturePage(db,l,p,prefix,Collections.singletonList(row),sha(prefix.hash+"|"+row.hash)));
                fail("retired owner reused a prepared page");
            }catch(DevelopmentProductionCP12.Wait expected){assertEquals("TRAIN_PREFIX_SCHEMA_CHANGED",expected.reason);}
            assertEquals("0",value(db,"SELECT count(*) FROM "+ROWS));
            FeaturePrefix newRead=FeatureProofR24.read(db,l,p,Long.MAX_VALUE);
            assertTrue(newRead.applies(db));assertTrue(newRead.epoch>0);
            tx(db,()->assertTrue(commitFeaturePage(db,l,p,newRead,Collections.singletonList(row),sha(newRead.hash+"|"+row.hash))));
            assertEquals("1",value(db,"SELECT count(*) FROM "+ROWS));
        }
    }
}
