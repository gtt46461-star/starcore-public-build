package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;
import static com.ethk3.novaonepro.strategyv2.ChampionPairR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class ConfirmReservationR24AndroidTest {
    static final long BLOCK=12L;
    private static final String DATA=sha256("precommitted");
    static String id(int index){return sha256("charged:"+index);}
    static void seed(SQLiteDatabase db,int n){
        db.execSQL(HoldoutLedgerR27.CONFIRM_DDL);
        for(String sql:SchemaR27.DDL)if(sql.startsWith("CREATE TABLE IF NOT EXISTS r27_holdout_exposure("))db.execSQL(sql);
        tx(db,()->{
            for(int i=0;i<n;i++)if(i<12)db.execSQL("INSERT INTO r27_holdout_exposure VALUES(?,?,?)",new Object[]{BLOCK,id(i),100L});
            else db.execSQL("INSERT INTO r30_confirm_read VALUES(?,?,?,20,740,150,0)",new Object[]{id(i),DATA,BLOCK});
        });
    }
    static HoldoutLedgerR27 stale(SQLiteDatabase db){
        HoldoutLedgerR27 h=new HoldoutLedgerR27();
        ConfirmReadStoreR30.restore(db,h);
        h.setConfirmPersistence(r->execute(db,"CONFIRM_READ",ConfirmReadStoreR30.reservation(r)));
        return h;
    }
    static int charged(SQLiteDatabase db){
        return Integer.parseInt(scalar(db,"SELECT count(*) FROM (SELECT policy_hash FROM r30_confirm_read WHERE block_id=12 AND control=0 "
                +"UNION SELECT policy_hash FROM r27_holdout_exposure WHERE block_id=12)"));
    }
    static boolean pass(HoldoutLedgerR27 h,int i,AtomicInteger evaluated){
        try{
            h.confirm(id(i),DATA,BLOCK,20,740);
            evaluated.incrementAndGet();return true;
        }catch(IllegalStateException rejected){
            if(!"R30_CONFIRM_BUDGET_EXHAUSTED".equals(rejected.getMessage())
                    &&!String.valueOf(rejected.getMessage()).contains(HoldoutLedgerR27.CONFIRM_REUSED))throw rejected;
            return false;
        }
    }
    @Test public void sixtyThreeAndTwoStaleViewsCanOnlySpendOneSlot(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,63);
            var a=stale(db);var b=stale(db);
            assertEquals(1,a.remaining(BLOCK));assertEquals(1,b.remaining(BLOCK));
            AtomicInteger reads=new AtomicInteger();
            assertTrue(pass(a,63,reads));
            pass(b,64,reads);
            assertEquals(64,charged(db));assertEquals(1,reads.get());
            assertEquals(0,b.drainUnsavedConfirmReads().size());
            assertFalse(b.confirmed(id(64),DATA,BLOCK));
            assertFalse(pass(stale(db),65,reads));
            assertEquals(0,stale(db).remaining(BLOCK));
            assertFalse(stale(db).degraded(BLOCK));
        }
    }

    @Test public void concurrentIndependentConnectionsAndRepeatAcrossReopen()throws Exception{
        for(boolean same:new boolean[]{false,true}){
            File file=File.createTempFile("n08-","-pairs.db");
            ExecutorService executor=Executors.newFixedThreadPool(2);
            AtomicInteger reads=new AtomicInteger();
            try{
                try(SQLiteDatabase first=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    seed(first,63);
                    try(SQLiteDatabase second=SQLiteDatabase.openOrCreateDatabase(file,null)){
                        CyclicBarrier barrier=new CyclicBarrier(2);
                        var one=stale(first);var two=stale(second);
                        var a=executor.submit(()->{barrier.await();return pass(one,63,reads);});
                        var b=executor.submit(()->{barrier.await();return pass(two,same?63:64,reads);});
                        assertNotEquals(a.get(120,TimeUnit.SECONDS),b.get(120,TimeUnit.SECONDS));
                        assertEquals(1,reads.get());assertEquals(64,charged(second));
                    }
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                    assertEquals(64,stale(db).exposures(BLOCK));
                    assertFalse(pass(stale(db),65,reads));
                    assertEquals(1,reads.get());
                    System.out.println("R24_N08 concurrent same="+same+" charged="+charged(db)+" reads="+reads);
                }
            }finally{executor.shutdownNow();SQLiteDatabase.deleteDatabase(file);}
        }
    }
    @Test public void controlRequiresAnExactRoleAndLegacyRowsRetainTheirUnknownDatasetQuarantine(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,64);
            var ledger=stale(db);
            for(String role:new String[]{"CONTROL_I00","CONTROL_NULL"}){
                String c=role+":"+id(3)+":0:0x1.0p0";
                ledger.confirm(c,DATA,BLOCK,20,740,true);
                assertThrows(IllegalStateException.class,()->stale(db).confirm(c,DATA,BLOCK,20,740,true));
                assertThrows(IllegalStateException.class,()->stale(db).confirm(c,sha256("other"),BLOCK,20,740,false));
            }
            for(String invalid:new String[]{id(65),"CONTROL_"+id(66),"CONTROL_OTHER:"+id(67)+":0:0x1.0p0",
                    "CONTROL_I00:"+id(68)+":2:0x1.0p0","CONTROL_NULL:"+id(69)+":2:NaN"})
                assertThrows(IllegalStateException.class,()->ledger.confirm(invalid,DATA,BLOCK,20,740,true));
            // One strategy, another dataset. No new distinct identity is charged.
            ledger.confirm(id(45),sha256("new dataset"),BLOCK,20,740);
            assertEquals(64,stale(db).exposures(BLOCK));
            assertEquals(2,stale(db).controlExposures(BLOCK));
            db.execSQL("INSERT INTO r27_holdout_exposure VALUES(?,?,?)",new Object[]{BLOCK,id(45),10L});
            // Neither a new ledger nor a stale one can use a historical look without dataset proof.
            assertThrows(IllegalStateException.class,()->ledger.confirm(id(45),sha256("another"),BLOCK,20,740));
            assertThrows(IllegalStateException.class,()->stale(db).confirm(id(45),sha256("another"),BLOCK,20,740));
            assertThrows(IllegalStateException.class,()->stale(db).confirm(id(0),DATA,BLOCK,20,740));
            assertEquals(64,charged(db));
            ledger.confirm(id(66),DATA,BLOCK+1,20,740);
            assertEquals(1,stale(db).exposures(BLOCK+1));
        }
    }
    @Test public void rollbackPreservesLastSlotAndReplayCannotSeeAnUncommittedLabel()throws Exception{
        var data=ReplayDatasetR27.synthetic(3000,85,null);
        SplitR27 split=SplitR27.of(data,null);
        int[][] blind=data.draws.clone();
        for(int i=split.holdoutFrom;i<split.holdoutTo;i++)blind[i]=null;
        var p=task(128,32).champion.spec();
        try(SQLiteDatabase db=SQLiteDatabase.create(null);
                FeatureCacheR27 cache=new FeatureCacheR27(data);
                EvalContextR27 ctx=new EvalContextR27(cache,split,blind)){
            seed(db,63);
            db.execSQL("UPDATE r27_holdout_exposure SET block_id=?",new Object[]{split.holdoutBlock});
            db.execSQL("UPDATE r30_confirm_read SET block_id=?",new Object[]{split.holdoutBlock});
            var original=stale(db);
            original.setConfirmPersistence(r->{
                var b=ConfirmReadStoreR30.reservation(r);
                b.guardAfter(write->{
                    assertNull(ctx.labels[r.from]);assertNull(ctx.labels[r.to-1]);
                    throw new IllegalStateException("ROLLBACK_AFTER_RESERVATION");
                });
                execute(db,"CONFIRM_READ",b);
            });
            var failure=assertThrows(IllegalStateException.class,()->ReplayEvaluatorR27.confirmTrace(
                    p,ctx,1,original,p.policyHash(),false));
            assertEquals("ROLLBACK_AFTER_RESERVATION",failure.getMessage());
            assertFalse(original.confirmed(p.policyHash(),data.datasetHash,split.holdoutBlock));
            assertNull(ctx.labels[split.holdoutFrom]);
            var recovered=stale(db);
            assertEquals(1,recovered.remaining(split.holdoutBlock));
            recovered.setConfirmPersistence(r->{
                execute(db,"CONFIRM_READ",ConfirmReadStoreR30.reservation(r));
                assertFalse(db.inTransaction());
                assertTrue(stale(db).confirmed(r.policyHash,r.datasetHash,r.block));
                System.arraycopy(data.draws,r.from,blind,r.from,r.to-r.from);
            });
            var trace=ReplayEvaluatorR27.confirmTrace(p,ctx,1,recovered,p.policyHash(),false);
            assertEquals(split.holdoutTo,trace.to);
            assertEquals(0,stale(db).remaining(split.holdoutBlock));
            assertThrows(IllegalStateException.class,()->ReplayEvaluatorR27.confirmTrace(
                    p,ctx,1,stale(db),p.policyHash(),false));
        }
    }

    @SuppressWarnings("unchecked")
    @Test public void traceWriterAndReaderRequireBoundControlRoleRangeAndReceiptTime(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,0);
            db.execSQL(FrozenConfirmationStoreR30.DDL[2]);
            var body=(java.util.Map<String,Object>)JsonR27.parse(task(128,32).json());
            var control=arm(64);control.put("kind","I00");body.put("i00",control);
            var t=FrozenConfirmationR30.Task.parse(JsonR27.write(body));
            var p=t.i00;
            var evidence=FrozenConfirmationStoreR30.evidence(db,(op,b)->execute(db,op,b));
            var trace=new ReplayEvaluatorR27.Trace(t.to,t.from,t.to,p.spec().position,p.temperature);
            assertThrows(IllegalStateException.class,()->evidence.save(t,p,trace));
            stale(db).confirm(p.experimentId,p.evaluationDatasetHash,t.block,t.from,t.to,true);
            db.execSQL("UPDATE r30_confirm_read SET control=0");
            assertThrows(IllegalStateException.class,()->evidence.save(t,p,trace));
            db.execSQL("UPDATE r30_confirm_read SET control=1");
            evidence.save(t,p,trace);
            assertEquals(t.to,evidence.load(t,p).to);
            for(String wrong:new String[]{"control=0","read_at=9223372036854775807","range_from=range_from+1","range_to=range_to-1"}){
                db.beginTransaction();
                try{
                    db.execSQL("UPDATE r30_confirm_read SET "+wrong);
                    assertThrows(IllegalStateException.class,()->evidence.load(t,p));
                }finally{db.endTransaction();}
                assertEquals(t.to,evidence.load(t,p).to);
            }
            assertEquals(1,count(db,"r30_confirm_read"));
        }
    }

    @Test public void multiPageRestoreIncludesOldKeysBothLedgersAndDuplicateExposures(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            seed(db,0);
            for(int i=0;i<131;i++){
                long k=i==0?Long.MIN_VALUE:i==130?Long.MAX_VALUE:i-64;
                db.execSQL("INSERT INTO r27_holdout_exposure(rowid,block_id,policy_hash,looked_at) VALUES(?,?,?,100)",
                        new Object[]{k,BLOCK,id(i)});
                db.execSQL("INSERT INTO r30_confirm_read(rowid,policy_hash,dataset_hash,block_id,range_from,range_to,read_at,control) VALUES(?,?,?,?,20,740,150,0)",
                        new Object[]{k,id(i+100),DATA,BLOCK});
            }
            var h=stale(db);
            for(int i=0;i<=230;i++)assertTrue("missing "+i,h.seen(BLOCK,id(i)));
            assertEquals(231,h.exposures(BLOCK));
            assertEquals(0,h.remaining(BLOCK));
            assertTrue(h.degraded(BLOCK));
            ConfirmReadStoreR30.restore(db,h);
            assertEquals(231,h.exposures(BLOCK));
        }
    }
}
