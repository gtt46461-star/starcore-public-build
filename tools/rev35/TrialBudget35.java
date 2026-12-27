package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static com.ethk3.novaonepro.SourceHistory35Test.add;
import static com.ethk3.novaonepro.AnalysisAttempts35Test.tx;
import static org.junit.Assert.*;
import org.junit.Test;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;
import com.ethk3.novaonepro.strategyv2.StatsR27;

/** Repeatable simulated feed. The measured path writes the original receipt,
 * prior, result and all arm transitions. Only after closing the writer do
 * we replay with a cold reader. No field or future samples are credited. */
public final class TrialBudget35 {
    static long cpu(){return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();}
    static String peak()throws IOException{
        for(String line:Files.readAllLines(Path.of("/proc/self/status")))
            if(line.startsWith("VmHWM:"))return line.replaceAll("[^0-9]","");
        throw new IOException("Linux high-water reading unavailable");
    }
    static long us(long[] a,double q){
        long[] sorted=a.clone();Arrays.sort(sorted);return sorted[(int)Math.ceil(q*a.length)-1]/1000L;
    }
    static void drawAt(Fixture f,String i,int n,boolean delay){
        var d=rows(i,1).get(0);d.id=f.d.id+n;d.fetchTime+=delay?5000:0;
        var random=new SplittableRandom(0x35aa00L+7919L*n);
        for(int k=9;k>0;k--){
            int x=random.nextInt(k+1),swap=d.numbers[k];d.numbers[k]=d.numbers[x];d.numbers[x]=swap;
        }
        tx(f.main,()->add(f.main,d,true));
        if(!delay)settlement(f,d);
        else{
            long due=d.openTime;
            // Preserve the real scheduled open time in the revision. Make
            // the task and receipt available strictly after observation.
            var db=f.main;
            String rev=SourceHistory35Test.sha("trial-settlement-"+i),hash=DrawHashR36.sha256V2(d);
            String no=SettlementReceipt35Test.NO;
            tx(db,()->{
                db.execSQL("INSERT INTO "+SettlementReceipt35Test.TASK+
                    "(target_issue,draw_issue,status,created_at,updated_at,completed_at,draw_hash,settlement_hash)"+
                    " VALUES(?,?,?,?,?,?,?,?)",new Object[]{i,i,no,due+5150,due+5200,due+5200,hash,rev});
                assertTrue(RuntimeEventLedgerR926.appendWithinTransaction(db,
                    RuntimeEventHooksR926.settlementEventR35(i,rev,no,hash)));
            });
        }
    }
    @Test public void roundTrip()throws Exception{
        int total=Integer.parseInt(System.getenv().getOrDefault("ROUNDS35","5000"));
        Path out=Path.of(System.getenv("OUT35"));Files.createDirectory(out);
        long[] ordinary=new long[total],learn=new long[total],inline=new long[total];
        long start=System.nanoTime(),ticks=cpu(),firstFit=0;
        int early=0,projections=0;
        try(var f=new Fixture(48)){
            first(f);String i=TARGET,parent="seed";boolean previousEarly=true;
            for(int n=1;n<=total;n++){
                long t=n*60000L;boolean late=n%7==3||n%31==6||n%37==1;
                drawAt(f,i,n,late);
                long at=System.nanoTime(),offset=t+(late?5250:250);
                var receipt=f.run(offset);var action=f.run(offset+1);
                ordinary[n-1]=System.nanoTime()-at;
                assertEquals(i+" "+receipt,"DURABLE",receipt.get("receiptAck"));
                assertEquals(i+" "+action,"DURABLE",action.get("trialAck"));
                var store=f.connection.trials();
                assertEquals(parent,store.head());
                if(!late){
                    at=System.nanoTime();var turn=f.run(t+4000);inline[n-1]=System.nanoTime()-at;
                    if("TEMPORARY_ONLY".equals(turn.get("projection")))projections++;
                }
                at=System.nanoTime();f.run(t+6000);var update=f.run(t+7000);
                learn[n-1]=System.nanoTime()-at;
                assertNotNull(i+" "+update,store.versionFor(i));
                var m=store.model(store.head());
                if(n==1)firstFit=System.nanoTime()-start;
                assertEquals(parent,m.prior);assertEquals(i,m.issue);
                parent=m.version;if(previousEarly)early++;previousEarly=!late;
                if(n%100==0)System.out.println("SYNTHETIC measured="+n+" early="+early+" projections="+projections+
                    " bytes="+f.f.length()+" elapsed_ms="+(System.nanoTime()-start)/1000000);
                i=next(i);
            }
            f.stop();
            long wall=System.nanoTime()-start,process=cpu()-ticks;
            System.out.println("SYNTHETIC_TIMED turns="+total+" early="+early+" projections="+projections+
                " first_fit_us="+firstFit/1000+" wall_us="+wall/1000+" process_us="+process/1000+" rss_peak_kib="+peak());
            int j=0;
            for(long[] x:new long[][]{ordinary,inline,learn}){
                System.out.println("SYNTHETIC_HOST_US "+new String[]{"seal","projection","apply"}[j++]+
                    " p50="+us(x,.50)+" p95="+us(x,.95)+" p99="+us(x,.99)+" max="+us(x,1));
            }
            try(var c=f.open();var report=Files.newBufferedWriter(out.resolve("scores.tsv"))){
                var store=c.trials();assertEquals(parent,store.head());
                var m=TrialStateR35.Models.from(store.model(parent));
                assertEquals(total,m.count);
                for(Arm arm:Arm.values()){
                    var state=m.get(arm);
                    int slow=arm==Arm.frozen?0:arm.slow?total:early;
                    int expert=arm==Arm.frozen?0:arm.expert?total:early;
                    assertEquals(slow,state.slow.count);assertEquals(expert,state.bank.count);
                    assertEquals(arm==Arm.frozen?0:early,state.dynamics.labels);
                    System.out.println("SYNTHETIC_TRAIN arm="+arm+" slow="+slow+" expert="+expert+
                        " dynamics="+state.dynamics.labels+" model="+StatsR27.sha256(state.encode()));
                }
                assertEquals(String.valueOf(total*8),f.sql("SELECT count(*) FROM s35_trial_arm_settled"));
                assertEquals("0",f.sql("SELECT count(*) FROM s35_trial_arm_settled WHERE real_allowed<>0"));
                report.write("issue\tarm\tcut\tfirst\tselected\tnatural\tslow\tpulse\tlast\treason\tmodel\tscores\n");
                String key=TARGET;
                for(int n=1;n<=total;n++){
                    var ds=TrialPipelineR35.replay(c,c.recorded(GAME,key));
                    for(Arm arm:Arm.values()){
                        var d=ds.get(arm);
                        report.write(key+"\t"+arm+"\t"+d.input.cut+"\t"+d.input.bank.matrix.latestFirst+"\t"+
                            d.selected+"\t"+d.natural+"\t"+d.slow+"\t"+d.pulse+"\t"+d.lastPulse+"\t"+d.why+"\t"+d.modelHash+"\t");
                        for(double v:new double[]{d.p,d.q,d.both,d.delta,d.margin,d.gap,d.shortTerm,d.midTerm,d.longTerm,d.gene})
                            report.write(Double.toHexString(v)+",");
                        for(double v:d.terms())report.write(Double.toHexString(v)+",");
                        report.write("\n");
                    }
                    if(n%500==0)System.out.println("SYNTHETIC independent="+n);
                    key=next(key);
                }
            }
            assertEquals("ok",f.sql("PRAGMA integrity_check"));
            assertFalse(new File(f.f+"-wal").length()>0);
            Files.copy(f.f.toPath(),out.resolve("stage.db"));
        }
    }
}
