package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;

/** Accelerated host turns with a synthetic clock. Elapsed times are host
 * observations only. The long-running Android soak is a separate gate. */
public final class TrialSoak35 {
    static long p(long[] nanos,double q){
        long[] copy=nanos.clone();Arrays.sort(copy);
        return copy[(int)Math.ceil(copy.length*q)-1]/1000;
    }
    @Test public void twoReproductiveBoundariesAndIndependentColdReplay()throws Exception{
        int total=390;
        try(var f=new Fixture(48)){
            first(f);String i=TARGET,parent="seed";
            long[] freeze=new long[total],inline=new long[total],learn=new long[total];
            int projections=0;
            for(int n=1;n<=total;n++){
                long t=n*60000L;String u=next(i);
                draw(f,i,n,true);
                long start=System.nanoTime();
                var receipt=f.run(t+250);var ordinary=f.run(t+251);
                freeze[n-1]=System.nanoTime()-start;
                assertEquals(i+" "+receipt,"DURABLE",receipt.get("receiptAck"));
                assertEquals(i+" "+ordinary,"DURABLE",ordinary.get("trialAck"));
                assertEquals(parent,f.connection.trials().head());
                start=System.nanoTime();var delta=f.run(t+4000);inline[n-1]=System.nanoTime()-start;
                if("TEMPORARY_ONLY".equals(delta.get("projection")))projections++;
                assertEquals(parent,f.connection.trials().head());
                start=System.nanoTime();f.run(t+6000);var update=f.run(t+7000);learn[n-1]=System.nanoTime()-start;
                var store=f.connection.trials();
                assertNotNull(i+" "+update,store.versionFor(i));
                var m=store.model(store.head());
                assertEquals(parent,m.prior);assertEquals(i,m.issue);
                parent=m.version;
                var projected=store.projection(u);
                if(n>=2&&projected!=null&&"TEMPORARY_ONLY".equals(projected.reason)){
                    assertEquals(projected.temporary,com.ethk3.novaonepro.strategyv2.StatsR27.sha256(
                            TrialStateR35.Models.from(m).get(Arm.inline).encode()));
                }
                if(n%48==0)System.out.println("SYNTHETIC_TURN n="+n+" projected="+projections+" bytes="+f.f.length());
                i=u;
            }
            f.stop();
            try(var c=f.open()){
                var store=c.trials();
                assertEquals(parent,store.head());assertEquals(total,TrialStateR35.Models.from(store.model(parent)).count);
                assertEquals(String.valueOf(total*8),f.sql("SELECT count(*) FROM s35_trial_arm_settled"));
                assertEquals("0",f.sql("SELECT count(*) FROM s35_trial_arm_settled WHERE real_allowed<>0"));
                assertEquals(total-1,projections);
                String sample=TARGET;
                for(int k=0;k<total;k++){
                    if(k==0||k==191||k==192||k==383||k==384||k==total-1){
                        var original=TrialPipelineR35.replay(c,c.recorded(GAME,sample));
                        int gen=original.after.genes.generations();
                        System.out.println("SYNTHETIC_BOUNDARY rank="+k+" geneDepth="+gen+" id="+original.get(Arm.evolve).id);
                        assertEquals(1+k/192,gen);
                        assertEquals(Math.max(0,192*(k/192)-1),original.after.genes.support);
                    }
                    sample=next(sample);
                }
            }
            for(int j=0;j<3;j++){
                long[] times=new long[][]{freeze,inline,learn}[j];
                System.out.println("SYNTHETIC_HOST_US stage="+new String[]{"freeze","inline","learn"}[j]+" n="+total+
                        " p50="+p(times,.5)+" p95="+p(times,.95)+" p99="+p(times,.99)+" max="+p(times,1));
            }
        }
    }
}
