package com.ethk3.novaonepro;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static com.ethk3.novaonepro.PreparedDebit35Test.*;
import static org.junit.Assert.*;

/** Private child processes and fixture capacity only. Proves storage ownership,
 * not Android process delivery or admission of an incomplete recovery image. */
public final class PreparedLease35 {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    static final int LOGICAL=1582840;
    private static byte[] original(int n){
        byte[] data=new byte[n];new Random(351215).nextBytes(data);return data;
    }
    static StorageBudgetR31 store(File root)throws Exception{return budget(root,ignored->200L<<20);}

    public static void main(String[] args)throws Exception {
        File root=new File(args[0]),path=new File(root,SCOPE);
        int n=Integer.parseInt(args[1]);
        try(var r=reserve(store(root),LOGICAL)){
            if(n>0)try(FileOutputStream out=new FileOutputStream(new File(path,"prepared"))){
                out.write(original(n));out.getFD().sync();
            }
            System.out.println("OWNED "+r.id);
            System.out.flush();
            // The test process never writes to stdin. Unexpected parent exit closes the pipe.
            System.in.read();
        }
    }

    @Test public void killAfterDebitLeavesRealBytesAndOneRecoverableOwner()throws Exception{
        for(int size:new int[]{0,65539,LOGICAL}){
            File root=temp.newFolder(),path=new File(root,SCOPE);assertTrue(path.mkdirs());
            File older=new File(path,"old");Files.write(older.toPath(),original(4096));
            var child=new ProcessBuilder(new File(System.getProperty("java.home"),"bin/java").getAbsolutePath(),
                    "-Xmx128m","-XX:ActiveProcessorCount=1","-cp",System.getProperty("java.class.path"),
                    getClass().getName(),root.getCanonicalPath(),Integer.toString(size))
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            String id;
            try{
                String ready=new BufferedReader(new InputStreamReader(child.getInputStream())).readLine();
                assertNotNull(ready);assertTrue(ready,ready.matches("OWNED [a-f0-9]{64}"));
                id=ready.substring(6);
                assertEquals(0,store(root).recoverReservations());
                assertEquals("SCOPE_ALREADY_OWNED",assertThrows(StorageBudgetR31.Rejected.class,
                        ()->reserve(store(root),LOGICAL)).reason);
            }finally{
                child.destroyForcibly();
                assertTrue(child.waitFor(30,TimeUnit.SECONDS));
            }
            assertNotEquals(0,child.exitValue());
            assertEquals(1,store(root).recoverReservations());
            assertEquals(0,store(root).recoverReservations());
            File output=new File(path,"prepared");
            if(size==0)assertFalse(output.exists());
            else assertArrayEquals(original(size),Files.readAllBytes(output.toPath()));
            assertArrayEquals(original(4096),Files.readAllBytes(older.toPath()));
            try(var next=reserve(store(root),LOGICAL)){assertNotEquals(id,next.id);}
            System.out.println("R35_KILLED_PREPARED owner="+id+" bytes="+size+" recovered=1 repeated=0");
        }
    }

    @Test public void compareOriginalAndCombinedAdmissionOnEqualEnvelopes()throws Exception{
        File[] roots={temp.newFolder(),temp.newFolder()};
        long[][] cpu=new long[2][40],wall=new long[2][40];
        var clock=ManagementFactory.getThreadMXBean();
        for(File root:roots)assertTrue(new File(root,SCOPE).mkdirs());
        for(int i=-5;i<40;i++)for(int k=0;k<2;k++){
            int arm=(i+k)&1;
            StorageBudgetR31 b=store(roots[arm]);
            long limit=PreparedCanonicalAdmissionR343.physicalGrowthBound(LOGICAL);
            long t=System.nanoTime(),begin=clock.getCurrentThreadCpuTime();
            try(var r=arm==0?b.reserve(OWNER,9,StorageBudgetR31.Category.CACHE,SCOPE,limit,limit,true):reserve(b,LOGICAL)){
                if(arm==0)r.beforeChunk(LOGICAL);
                long duration=clock.getCurrentThreadCpuTime()-begin,elapsed=System.nanoTime()-t;
                if(i>=0){cpu[arm][i]=duration;wall[arm][i]=elapsed;}
                assertEquals(limit,r.maximumGrowthBytes());
            }
        }
        for(int k=0;k<2;k++)System.out.println("R35_DEBIT_CLOCK combined="+(k==1)+" cpuNs="+Arrays.toString(cpu[k])+
                " wallNs="+Arrays.toString(wall[k]));
    }
}
