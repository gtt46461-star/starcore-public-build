package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.strategyv2.StrategySchemaSU1;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Isolated continuation diagnostic. Never credit a failed first open as a cold-start pass. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34,shadows={ShadowReopenR24Host.HostBlocks.class,ShadowReopenR24Host.RealDirectorySync.class,
        ShadowReopenR24Host.RealHostElapsed.class,AuthorityR24Host.CpuClock.class,AuthorityR24Host.HostJce.class})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class WarmOwner35Host {
    @Test public void modernOnReopenedStorage()throws Exception{
        var app=RuntimeEnvironment.getApplication();
        var worker=Executors.newSingleThreadExecutor();
        try{
            worker.submit(()->{
                AuthorityR24Host.prepare(app);
                long begin=System.nanoTime();
                DbStore cold=null;
                try{
                    cold=R343TrainingNativeTest.open(app);
                    assertTrue(StrategySchemaSU1.ready(cold.readable()));
                    System.out.println("R35_DIAGNOSTIC_COLD_READY elapsed="+(System.nanoTime()-begin)/1000000L);
                }catch(AssertionError failure){
                    if(!("INITIALIZING|cursor="+StrategySchemaSU1.STEP+"|error=").equals(failure.getMessage()))throw failure;
                    System.out.println("R35_DIAGNOSTIC_COLD_FAILED elapsed="+(System.nanoTime()-begin)/1000000L+" "+failure);
                }finally{if(cold!=null)cold.close();}
                DbStore prior=new DbStore(app);
                try(var q=prior.readable().rawQuery("SELECT count(*),min(unit),max(unit) FROM "+StrategySchemaSU1.JOURNAL,null)){
                    assertTrue(q.moveToFirst());
                    assertTrue(q.getInt(0)>0);assertEquals(0,q.getInt(1));assertEquals(q.getInt(0)-1,q.getInt(2));
                    System.out.println("R35_DIAGNOSTIC_REOPEN_PREFIX "+q.getInt(0));
                }finally{prior.close();}
                R343TrainingNativeTest.pairedOwnersR24(app,new Field173NativeEvidence.Checks(),true);
                return true;
            }).get();
        }finally{worker.shutdownNow();}
    }
}
