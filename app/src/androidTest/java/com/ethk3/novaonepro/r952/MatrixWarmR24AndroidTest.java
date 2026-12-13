package com.ethk3.novaonepro.r952;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.*;
import static com.ethk3.novaonepro.r952.MatrixPrefixR24AndroidTest.*;
import static com.ethk3.novaonepro.r952.RollingDutyR24AndroidTest.*;

@RunWith(AndroidJUnit4.class)
public final class MatrixWarmR24AndroidTest {
    static final long SCRATCH=1572864L;
    @Test public void onlyMatchingVisibleHistoryMayReuseTheSameReceipt()throws Exception{
        File f=file();
        List<Models.Draw> draws=FactorStudyR24AndroidTest.rows(-1);
        Spec request=spec(ref(CONDITIONAL,50,SELECTOR,METRIC));
        MemoryBudgetCP4 budget=new MemoryBudgetCP4(6L<<20);
        try{
            try(SQLiteDatabase db=open(f)){
                MatrixSourceR24AndroidTest.schema(db);
                tx(db,()->{
                    registerSpecCP12(db,MatrixRegistrationR75.spec(Type.FrequencyMatrix,"position:3"));
                    registerSpecCP12(db,request);
                });
                assertEquals(request.matrixId,MatrixWarmR24.next(db,"",Long.MAX_VALUE).matrixId);
                assertEquals(request.matrixId,MatrixWarmR24.next(db,request.matrixId,Long.MAX_VALUE).matrixId);
                try(MemoryBudgetCP4.Lease scratch=budget.acquire(SCRATCH)){
                    PITSnapshotContractR952 pit=pit(draws,150);
                    CheckpointCP4 frozen=MatrixWarmR24.capture(request,pit,Long.MAX_VALUE,budget);
                    assertSame(frozen,MatrixWarmR24.capture(request,pit(draws,150),Long.MAX_VALUE,budget));
                    assertThrows(MatrixWarmR24.Expired.class,()->MatrixWarmR24.capture(request,pit,0,budget));
                    assertThrows(IllegalArgumentException.class,()->MatrixWarmR24.capture(
                            new Spec(Type.TeacherMatrix,"a|b",300,hash("teacher")),pit,Long.MAX_VALUE,budget));
                    draws.get(1).fetchTime=draws.get(1).openTime+17;
                    PITSnapshotContractR952 later=pit(draws,150);
                    assertEquals(pit.snapshotHash,later.snapshotHash);
                    CheckpointCP4 measured=MatrixWarmR24.capture(request,later,Long.MAX_VALUE,budget);
                    assertNotSame(frozen,measured);
                    assertEquals(frozen.lastReceipt,measured.lastReceipt);
                    draws.get(1).openTime++;
                    CheckpointCP4 other=MatrixWarmR24.capture(request,pit(draws,150),Long.MAX_VALUE,budget);
                    assertNotEquals(frozen.lastReceipt,other.lastReceipt);
                    assertEquals(3,budget.reuseR24()[3]);
                    assertEquals(1,budget.reuseR24()[2]);
                    // Mandatory memory takes precedence and releases all unpinned hints.
                    try(MemoryBudgetCP4.Lease pressure=budget.acquire(budget.limit-SCRATCH)){
                        assertEquals(0,budget.reuseR24()[0]);
                        assertEquals(budget.limit,budget.used());
                        assertThrows(IllegalStateException.class,()->budget.acquire(1));
                    }
                    CheckpointCP4 cold=MatrixWarmR24.capture(request,pit,Long.MAX_VALUE,budget);
                    assertNotSame(frozen,cold);assertEquals(frozen.lastReceipt,cold.lastReceipt);
                    assertArrayEquals(frozen.payload(),cold.payload());
                    assertEquals("0",value(db,"SELECT COUNT(*) FROM research_matrix_checkpoint_v2"));
                }
            }
            budget.trimReusableR24();assertEquals(0,budget.used());
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    @Test public void coldSqlPagesResumeAcrossMidnightAndMidFlightCorrectionMissesTheCache()throws Exception{
        File f=file();
        List<Models.Draw> data=FactorStudyR24AndroidTest.rows(-1);
        Spec spec=spec(ref(CONDITIONAL,50,SELECTOR,METRIC));
        String target=issue(150);
        MemoryBudgetCP4 budget=new MemoryBudgetCP4(4L<<20);
        try(MemoryBudgetCP4.Lease scratch=budget.acquire(SCRATCH)){
            try(SQLiteDatabase db=open(f)){
                MatrixSourceR24AndroidTest.schema(db);
                tx(db,()->{for(int i=0;i<=150;i++)MatrixSourceR24AndroidTest.draw(db,data.get(i));});
                assertThrows(MatrixWarmR24.Expired.class,()->MatrixOfflineR24.step(db,spec,target,0,32,budget));
                assertEquals("READ|32|150",MatrixOfflineR24.step(db,spec,target,Long.MAX_VALUE,32,budget));
                assertEquals("READ|64|150",MatrixOfflineR24.step(db,spec,target,Long.MAX_VALUE,32,budget));
                // The offline page has copied row 139 already. Its bytes must
                // never be selected when that source becomes different.
                tx(db,()->db.execSQL("UPDATE draws SET fetch_time=19 WHERE issue=?",new Object[]{issue(139)}));
            }
            try(SQLiteDatabase db=open(f)){
                String outcome="";
                for(int i=0;i<10;i++){
                    outcome=MatrixOfflineR24.step(db,spec,target,Long.MAX_VALUE,32,budget);
                    if(outcome.startsWith("PREPARED|"))break;
                    assertTrue(outcome.startsWith("READ|")||outcome.startsWith("PROJECT|"));
                }
                assertTrue(outcome,outcome.startsWith("PREPARED|"));
                assertEquals("0",value(db,"SELECT count(*) FROM research_matrix_checkpoint_v2"));
                long misses=budget.reuseR24()[3];
                PITSnapshotContractR952 original=pit(data,150);
                CheckpointCP4 cached=MatrixWarmR24.capture(spec,original,Long.MAX_VALUE,budget);
                assertEquals(misses,budget.reuseR24()[3]);
                assertEquals("PREPARED|"+cached.lastReceipt+"|"+cached.payloadHash,outcome);
                CheckpointCP4 reference=MatrixHistoricalDrawCP12.replayR24(spec,original,Long.MAX_VALUE);
                assertArrayEquals(reference.payload(),cached.payload());
                assertEquals(reference.lastReceipt,cached.lastReceipt);
                data.get(139).fetchTime=19;
                assertNotSame(cached,MatrixWarmR24.capture(spec,pit(data,150),Long.MAX_VALUE,budget));
                assertEquals(misses+1,budget.reuseR24()[3]);
                tx(db,()->db.execSQL("UPDATE draws SET dirty=1 WHERE issue=?",new Object[]{issue(120)}));
                assertThrows(IllegalStateException.class,()->MatrixOfflineR24.step(db,spec,target,Long.MAX_VALUE,64,budget));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static long heap(){
        Runtime runtime=Runtime.getRuntime();
        return runtime.totalMemory()-runtime.freeMemory();
    }
    @Test public void fixedWidthIdentityMatchesIndependentEncodingAcrossAllBoundaries()throws Exception{
        List<Models.Draw> rows=new ArrayList<>();
        for(int i=0;i<5000;i++){Models.Draw r=row(i);r.fetchTime=r.openTime+i*173L;rows.add(r);}
        PITSnapshotContractR952 pit=pit(rows,5000);
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        java.io.DataOutputStream out=new java.io.DataOutputStream(bytes);
        Set<Integer> boundaries=new HashSet<>(Arrays.asList(1,19,20,31,64,120,239,240,256,720,2880,4999,5000));
        for(int i=0;i<5000;i++){
            Models.Draw original=rows.get(4999-i),visible=pit.history.get(i);
            assertEquals(original.issue,visible.issue);assertEquals(original.fetchTime,visible.fetchTime);
            assertEquals(original.openTime,visible.openTime);assertArrayEquals(original.numbers,visible.numbers);
            out.writeLong(Long.parseLong(original.issue));out.writeLong(original.openTime);out.writeLong(original.fetchTime);
            for(int n:original.numbers)out.writeByte(n);
            // Neither public Draw copy can change frozen bytes.
            visible.numbers[0]=0;original.numbers[0]=0;
            if(boundaries.contains(i+1))assertEquals(bytesHash(bytes.toByteArray()),pit.visiblePrefixR24(i+1,Long.MAX_VALUE));
        }
        assertThrows(MatrixWarmR24.Expired.class,()->pit.visiblePrefixR24(5000,0));
        assertThrows(IllegalArgumentException.class,()->pit.visiblePrefixR24(5001,Long.MAX_VALUE));
    }
    @Test public void maximumFiveThousandHistoryAndResourceBound(){
        MemoryBudgetCP4 budget=RuntimeMemoryGuardR811.algorithmAtomMatrixBudget();
        budget.trimReusableR24();
        long initial=budget.used();
        Spec spec=spec(ref(CONDITIONAL,4900,SELECTOR,METRIC));
        try(MemoryBudgetCP4.Lease scratch=budget.acquire(SCRATCH+1024L*5000)){
            List<Models.Draw> data=new ArrayList<>();
            for(int i=0;i<5000;i++){
                Models.Draw r=row(i);r.fetchTime=r.openTime+100;data.add(r);
            }
            PITSnapshotContractR952 pit=pit(data,5000);
            long before=heap(),t0=System.nanoTime(),c0=android.os.Debug.threadCpuTimeNanos();
            CheckpointCP4 projected=MatrixWarmR24.capture(spec,pit,Long.MAX_VALUE,budget);
            long t1=System.nanoTime(),c1=android.os.Debug.threadCpuTimeNanos();
            CheckpointCP4 reused=MatrixWarmR24.capture(spec,pit,Long.MAX_VALUE,budget);
            long t2=System.nanoTime(),c2=android.os.Debug.threadCpuTimeNanos(),after=heap();
            assertSame(projected,reused);
            assertEquals(4900,projected.sampleCount);
            // Prior one-pass V1 wire for these deterministic draw inputs.
            assertEquals("bd611b9ac945db872021b0dc843df3f9b89574084b77a528b9c1e7a056a3c233",projected.payloadHash);
            assertEquals("ee66fb8e312adcefc5e74f6d217d2b4f3af3bb0f1bc492763036e7f755f32929",projected.lastReceipt);
            assertTrue(projected.payloadLengthR24()<=MAX_BYTES);
            assertEquals(4900,decode(spec,reused.payload()).samples());
            assertTrue(c0>=0&&c1>=c0&&c2>=c1);
            assertTrue(budget.peakReservedR24()<=budget.limit);
            System.out.println("R24_MATRIX_RESOURCES rows=5000 samples="+reused.sampleCount+
                    " wallColdNs="+(t1-t0)+" wallWarmNs="+(t2-t1)+" cpuColdNs="+(c1-c0)+" cpuWarmNs="+(c2-c1)
                    +" heapBefore="+before+" heapAfter="+after+" reservedPeak="+budget.peakReservedR24()
                    +" retained="+budget.reuseR24()[0]+" limit="+budget.limit+" bytes="+reused.payloadLengthR24()
                    +" payload="+reused.payloadHash+" receipt="+reused.lastReceipt);
        }finally{budget.trimReusableR24();}
        assertEquals(initial,budget.used());
    }
}
