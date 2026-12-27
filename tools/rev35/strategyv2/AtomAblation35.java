package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import org.junit.Test;

/** Deterministic non-crediting experiments. Build features with the production
 * replay reader. Shuffle whole boards, never shuffle positions within an issue.
 * Later labels are first read by the scorer after all ten predictions. */
public final class AtomAblation35 {
    static final int PAST=210,NEXT=60;
    static final long FIRST=720L*3000;
    static final int NONE=0,FIXED=1,CANDIDATE=2;

    static List<ReplayDatasetR27.Row> stream(String kind){
        Random random=new Random(350612);
        List<int[]> draws=new ArrayList<>();
        var noise=new StatsR27.SplitMix(3541);
        for(int i=0;i<PAST+NEXT;i++){
            int[] board=new int[10];
            int offset=random.nextInt(10);
            if(kind.equals("null"))board=ReplayDatasetR27.randomPermutation(noise);
            else{
                // Matched marginals. A persistent latent shift changes after
                // each block, including the held-back test prefix.
                if(i%10!=0)offset=draws.get(i-1)[0]-1;
                for(int j=0;j<10;j++)board[j]=(j+offset)%10+1;
            }
            draws.add(board);
        }
        if(kind.equals("shuffle")){
            // Keep labels within their original chronological roles.
            int split=(int)Math.round(PAST*.7);
            for(int[] span:new int[][]{{0,split},{split,PAST},{PAST,PAST+NEXT}})
                Collections.shuffle(draws.subList(span[0],span[1]),random);
        }
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int i=0;i<draws.size();i++){
            String id=TargetIssueResolver.fromSequenceOrdinalSU1(FIRST+i);
            long at=StageClock.due(id);
            rows.add(new ReplayDatasetR27.Row(id,FIRST+i,draws.get(i),at,at+250,
                    ReplayDatasetR27.READER_ABI_R35,"DRAW_FIRST_SEEN"));
        }
        return rows;
    }
    static AtomNetSessionR30 restart(AtomNetSessionR30 s){
        byte[] raw=s.encode();
        var recovered=AtomNetSessionR30.decode(raw,StatsR27.sha256(raw));
        assertArrayEquals(raw,recovered.encode());
        return recovered;
    }
    static double[] isolate(double[] x,boolean ablate){
        double[] copy=x.clone();
        if(ablate)Arrays.fill(copy,0,x.length-10,.5);
        return copy;
    }
    static final class Experiment {
        final List<ReplayDatasetR27.Row> rows;
        final List<AtomNetTrainerR27.Sample> samples=new ArrayList<>(),later=new ArrayList<>();
        final boolean ablated;
        final AtomNetSessionR30 trained;
        final String label;
        int historicalSteps;
        Experiment(String label)throws Exception{
            this.label=label;ablated=label.equals("ablate");rows=stream(label);
            var d=ReplayDatasetR27.of(rows.subList(0,PAST));
            var plan=AtomInputPlanR23.prepare(d,d.knownAtR31[PAST-1]+1L);
            var state=AtomNetSessionR30.rankedR24(plan,352);
            for(int n=0;n<plan.rows();n++){
                ResearchWriteQueueR27.Batch block=new ResearchWriteQueueR27.Batch();
                assertEquals(10,AtomNetRuntimeR30.appendPositionInputs(block,plan,state));
                for(int j=0;j<10;j++){
                    var fields=block.ops.get(j).args;
                    byte[] bytes=(byte[])fields[4];
                    double[] x=StoreR27.unpack(bytes);
                    assertEquals(state.input,x.length);
                    for(int k=0;k<10;k++)assertEquals(k==j?1.:0.,x[x.length-10+k],0.);
                    samples.add(new AtomNetTrainerR27.Sample(isolate(x,ablated),(int)fields[5],(int)fields[6],
                        AtomNetSessionR30.eventKey((String)fields[2],j+1)));
                }
                state.materializedSamples+=10;state.cachePeriod++;
            }
            while(!state.ready()){
                long before=state.pretrainSamples;
                int n=state.work(samples::get);
                if(before!=state.pretrainSamples){
                    var g=state.trainer.net.lastStep();historicalSteps++;
                    assertTrue(n>0&&g.batchSize==n&&g.gradientNorm>=0&&g.parameterChange>=0);
                    assertNotEquals(g.parametersBefore,g.parametersAfter);
                    if(historicalSteps==1)state=restart(state);
                }
                assertTrue(state.units<5000);
            }
            trained=restart(state);
            assertTrue(trained.consumableR31());assertEquals(0,trained.trainer.onlineSteps);
            assertEquals(Long.valueOf(plan.trainRows),trained.independentTrainingCalendarIssuesR335());
            for(int n=PAST;n<rows.size();n++){
                var local=ReplayDatasetR27.of(rows.subList(0,n+1));
                var f=AtomReplayR27.buildAsOf(local,n,local.openTimeR31[n]-5000L);
                assertNotNull(f);
                var inputs=AtomPredrawR24.Inputs.from(f.frame);
                for(int j=0;j<10;j++)later.add(new AtomNetTrainerR27.Sample(isolate(inputs.values[j],ablated),
                    f.frame.hit[j],f.frame.actual[j]-1,AtomNetSessionR30.eventKey(local.issues[n],j+1)));
            }
            System.out.println("ATOM_FIXTURE "+label+" past="+PAST+" train="+plan.trainRows+" dev="+plan.selectRows+
                " calendar="+trained.independentTrainingCalendarIssuesR335()+" actualSteps="+historicalSteps+
                " trainExamples="+trained.pretrainSamples+" selectedStep="+trained.trainer.net.updatesR24()+
                " model="+StatsR27.sha256(trained.trainer.net.encode()));
        }
        Metrics evaluate(){
            var evidence=new Metrics();
            for(int i=0;i<NEXT;i++)evidence.score(trained.trainer.net,later,i);
            System.out.println("ATOM_BLIND "+label+" "+evidence.describe());
            return evidence;
        }
        void replay(int policy){
            var s=restart(trained);
            var keys=new HashSet<String>();
            var before=StatsR27.sha256(s.trainer.net.encode());
            var old=samples.subList(s.trainCount,s.trainCount+s.selectCount);
            var original=new Metrics();
            for(int k=0;k<old.size()/10;k++)original.score(s.trainer.net,old,k);
            var test=new Metrics();long used=0;
            for(int i=0;i<NEXT;i++){
                String issue=rows.get(PAST+i).issue;
                test.score(s.trainer.net,later,i);
                String source=StatsR27.sha256("synthetic|"+issue+"|"+Arrays.toString(rows.get(PAST+i).numbers));
                for(int j=0;j<10;j++){
                    if(policy==NONE)s.trainer.buffer.clear();
                    var sample=later.get(10*i+j);
                    assertTrue(keys.add(sample.issue));
                    if(policy==FIXED){
                        s.online(sample,issue,FIRST+PAST+i,j+1,source);
                    }else{
                        // Treatment arms are separate trainer copies with
                        // no deployment, allocation or validation receipt.
                        s.trainer.online(sample,policy==CANDIDATE);
                    }
                    var g=s.trainer.net.lastStep();
                    used+=g.batchSize-1;
                    assertEquals(10L*i+j+1,s.trainer.onlineSteps);
                    if(policy==NONE)assertEquals(1,g.batchSize);
                    if(policy==FIXED&&i==0&&j==8){
                        assertFalse(s.consumableR31());assertEquals(trained.completeIssue,s.completeIssue);
                        assertEquals(issue,s.partialIssue);assertEquals(10,s.nextPosition);
                        var recovered=restart(s);
                        var tenth=later.get(9);assertTrue(keys.add(tenth.issue));
                        recovered.online(tenth,issue,FIRST+PAST,10,source);
                        s.online(tenth,issue,FIRST+PAST,10,source);
                        assertArrayEquals(s.encode(),recovered.encode());
                        assertTrue(recovered.consumableR31());
                        used+=s.trainer.net.lastStep().batchSize-1;
                        s=recovered;break;
                    }
                }
                assertEquals((i+1)*10,keys.size());
                if(policy==FIXED){assertTrue(s.consumableR31());assertEquals(issue,s.completeIssue);}
            }
            var after=new Metrics();
            for(int k=0;k<old.size()/10;k++)after.score(s.trainer.net,old,k);
            assertEquals(NEXT,s.trainer.onlineSteps/10);assertNotEquals(before,StatsR27.sha256(s.trainer.net.encode()));
            assertEquals(before,StatsR27.sha256(trained.trainer.net.encode()));
            System.out.println("ATOM_ONLINE policy="+policy+" complete="+NEXT+" updates="+s.trainer.onlineSteps+
                " replaySamples="+used+" devNllBefore="+original.nll/old.size()+" devNllAfter="+after.nll/old.size()+
                " model="+StatsR27.sha256(s.trainer.net.encode())+" "+test.describe());
        }
    }
    static final class Metrics {
        double nll,brier;
        int hits;
        List<Integer> actions=new ArrayList<>();
        List<String> digest=new ArrayList<>();
        void score(AtomNetR27 n,List<AtomNetTrainerR27.Sample> rows,int i){
            var outputs=new AtomNetR27.Out[10];
            int[] mask=new int[10];double[] mass=new double[10];
            int chosen=0;
            for(int j=0;j<10;j++){
                outputs[j]=n.forward(rows.get(i*10+j).x,null);
                var p=new AtomReliabilityR24.Position(outputs[j].pHit,outputs[j].pClass,7);
                mask[j]=p.rankedK3;mass[j]=p.rankedMass;
                if(mass[j]>mass[chosen])chosen=j;
                digest.add(StatsR27.sha256(StoreR27.pack(p.classes())));
            }
            actions.add(1024*chosen+mask[chosen]);
            for(int j=0;j<10;j++){
                int y=rows.get(i*10+j).cls;
                nll-=Math.log(Math.max(1e-12,outputs[j].pClass[y]));
                if(j==chosen){
                    int hit=(mask[j]>>y)&1;hits+=hit;
                    brier+=Math.pow(hit-mass[j],2);
                }
            }
        }
        String describe(){return "n="+actions.size()+" hits="+hits+" nll="+nll/(10*actions.size())+
                " brier="+brier/actions.size()+" actionHash="+StatsR27.sha256(actions.toString())+
                " scoreHash="+StatsR27.sha256(digest.toString());}
    }
    @Test public void realNetworkUnderIndependentInputCuts()throws Exception{
        var signal=new Experiment("signal");var reference=signal.evaluate();
        for(String treatment:new String[]{"shuffle","null","ablate"}){
            var control=new Experiment(treatment);var measured=control.evaluate();
            int changed=0,scores=0;
            for(int i=0;i<NEXT;i++)if(!reference.actions.get(i).equals(measured.actions.get(i)))changed++;
            for(int i=0;i<NEXT*10;i++)if(!reference.digest.get(i).equals(measured.digest.get(i)))scores++;
            System.out.println("ATOM_PAIRED treatment="+treatment+" changed="+changed+" changedScores="+scores);
            assertTrue(scores>0);
        }
        for(int mode=NONE;mode<=CANDIDATE;mode++)signal.replay(mode);
    }
}
