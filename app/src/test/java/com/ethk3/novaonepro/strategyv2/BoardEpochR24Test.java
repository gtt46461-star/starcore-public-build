package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static org.junit.Assert.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.BoardEpochR24.*;
import static com.ethk3.novaonepro.strategyv2.EpochFilterR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.CELL;

public final class BoardEpochR24Test {
    @Test public void all4050PairAssignmentsHaveTheClaimedMarginalAndLikelihood(){
        double[] a=new double[100],p=a.clone(),reference=p.clone();
        for(int i=0;i<100;i++)a[i]=1.+(i*451+i*i*3)%23;
        rows(a,0);marginal(a,0,p,0,new double[10]);
        int[] y={10,9,3,5,1,2,4,6,7,8};double prob=0.;
        for(int i=0;i<10;i++)for(int k=0;k<i;k++){
            double z=0.;
            for(int j=0;j<10;j++)for(int b=0;b<10;b++)if(j!=b)z+=a[10*i+j]*a[10*k+b];
            for(int j=0;j<10;j++)for(int b=0;b<10;b++)if(j!=b){
                double mass=a[10*i+j]*a[10*k+b]/(45.*z);
                reference[10*i+j]+=mass;reference[10*k+b]+=mass;
                for(int r=0;r<10;r++)if(r!=i&&r!=k)for(int s=0;s<10;s++)
                    if(s!=j&&s!=b)reference[10*r+s]+=mass/8.;
                if(y[i]==1+j&&y[k]==1+b)prob+=mass/40320.;
            }
        }
        assertArrayEquals(reference,p,1e-12);
        assertEquals(prob*3628800.,ratio(a,0,y),1e-12);
        for(int i=0;i<10;i++){
            double r=0.,c=0.;
            for(int j=0;j<10;j++){r+=p[10*i+j];c+=p[10*j+i];}
            assertEquals(1.,r,1e-12);assertEquals(1.,c,1e-12);
        }
        Arrays.fill(a,.1);assertEquals(1.,ratio(a,0,y),1e-13);
        marginal(a,0,p,0,new double[10]);assertArrayEquals(a,p,1e-13);
        a[0]=Double.NaN;assertThrows(IllegalArgumentException.class,()->rows(a,0));
    }
    static final int[] dates={3,5,7,15,18,55,204,355,1456,3001,8420};
    static double[] response(int k){
        double[] v=new double[N];
        for(int j=0;j<N;j++)v[j]=j==k%4?3.:.5+(k+2*j)%4/10.;
        v[6]=1.;return v;
    }
    // Slow chronological reference, with no compaction and no reuse.
    static double[] forward(boolean[] opened,int at){
        double[] state=new double[STATE];Arrays.fill(state,1./STATE);
        int last=0;
        for(int k=0;k<=dates.length;k++){
            if(k<dates.length&&!opened[k])continue;
            int target=k==dates.length?at:dates[k];
            double[] z=new double[STATE];double sum=0.;
            for(int h=0;h<H;h++){
                double retain=Math.exp(Math.log(.5)*(target-last)/BoardFieldR24.SPANS[h]);
                for(int j=0;j<N;j++){
                    for(int i=0;i<N;i++)z[h*N+j]+=state[h*N+i]*((i==j?retain:0.)+(1.-retain)/N);
                    if(k!=dates.length)z[h*N+j]*=response(k)[j];
                    sum+=z[h*N+j];
                }
            }
            for(int j=0;j<STATE;j++)state[j]=z[j]/sum;last=target;
        }
        return state;
    }
    @Test public void lateMiddleAndEarlierReceiptsAgreeAtEveryCutAndCannotSettleTwice(){
        EpochFilterR24 f=new EpochFilterR24();
        for(int t:dates)f.register(t);
        boolean[] opened=new boolean[dates.length];
        double[] source=new double[N],duration=new double[H];
        int at=8421;
        for(int k:new int[]{8,3,4,5,1,10,7,2,9,0,6}){
            f.reveal(dates[k],response(k));opened[k]=true;
            f.forecast(at++,source,duration);
            assertArrayEquals(forward(opened,at-1),f.vector,1.e-13);
            assertEquals(1.,Arrays.stream(source).sum(),1.e-13);
            assertEquals(1.,Arrays.stream(duration).sum(),1.e-13);
            assertThrows(IllegalStateException.class,()->f.reveal(dates[k],response(k)));
        }
        assertTrue(f.pending.isEmpty());assertEquals(8420,f.through);
        assertEquals(11,f.received);assertTrue(f.reordered>0);
        assertThrows(IllegalStateException.class,()->f.register(3001));
    }
    @Test public void competingFeedbackCanReverseTheLeaderAndRecoverTheUniformReference(){
        EpochFilterR24 f=new EpochFilterR24();
        double[] source=new double[N],duration=new double[H];
        for(int t=0;t<750;t++){
            f.forecast(t,source,duration);
            if(t==250)assertTrue(source[4]>.9);
            if(t==500)assertTrue(source[5]>.9);
            int trueArm=t<250?4:t<500?5:6;
            f.register(t);
            double[] evidence=new double[N];Arrays.fill(evidence,.65);
            evidence[6]=1.;if(trueArm!=6)evidence[trueArm]=1.8;
            f.reveal(t,evidence);
        }
        f.forecast(750,source,duration);assertTrue(source[6]>.9);
    }
    @Test public void productionBirthRoutesTheFullBoardAndAReplacedLabelOnlyChangesLaterDraws(){
        var d=ReplayDatasetR27.synthetic(1420,923043L,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(71,1L<<40,1L<<32),0,new LinkedHashMap<>());
            var p=new IdeaI06RegimeSwitchR27().propose(new StatsR27.SplitMix(2340),ctx);
            assertNotNull(p);assertEquals(DOMAIN,p.position);assertEquals(OP,BoardPreferenceR24.base(p.ast));
            assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
            g.bind(Collections.singletonList(p));
            var trial=g.issued.get(p.ast);
            assertTrue(trial.containsKey(EpochFitNoteR24.KEY));
            var sealed=new LinkedHashMap<String,Object>();EpochFitNoteR24.publish(sealed,List.of(trial));
            int n=((Number)trial.get("assignmentFit")).intValue();assertTrue(n>20);
            var info=new StringBuilder();EpochFitNoteR24.append(info,sealed,1,n);
            assertTrue(info.toString().contains("均匀基准"));
            assertThrows(RuntimeException.class,()->EpochFitNoteR24.append(new StringBuilder(),sealed,1,n-1));
            var tr=ReplayEvaluatorR27.run(p,cache,d.draws,1.,0,d.size());
            int changedAt=1072;var replaced=d.draws.clone();
            for(int t=changedAt;t<replaced.length;t++)replaced[t]=d.draws[t-750];
            var alternative=ReplayEvaluatorR27.run(p,cache,replaced,1.,0,d.size());
            int positions=0,changed=0;
            for(int t=0;t<d.size();t++){
                if(t<=changedAt){
                    assertEquals(tr.skipped[t],alternative.skipped[t]);
                    assertEquals(tr.signature(t),alternative.signature(t));
                    assertEquals(tr.pHit[t],alternative.pHit[t],0.);
                }else if(tr.signature(t)!=alternative.signature(t))changed++;
                if(tr.skipped[t]||!tr.act[t])continue;
                assertTrue(tr.at(t)>=1&&tr.at(t)<=K);
                positions|=1<<(tr.at(t)-1);
                int hits=0;
                for(int j=0;j<3;j++)if(tr.k3[3*t+j]+1==d.draws[t][tr.at(t)-1])hits++;
                assertEquals(hits,tr.hit[t]);
            }
            assertEquals(1023,positions);assertTrue(changed>0);
        }
    }
    @Test public void trainingSealsAllTenAlternativesWithoutPeekingAtTheDraw(){
        var d=ReplayDatasetR27.synthetic(380,954L,null);
        var s=new BoardFieldR24.Stream(PolicyAstR27.leaf(OP,2,1),d);
        int issued=0;
        for(int t=0;t<d.size();t++){
            var q=s.advance(d.draws,t,true);
            if(q==null)continue;
            assertEquals(t,q.issued);
            assertEquals(issued,s.epoch.filter.received);
            assertEquals(1,s.epoch.filter.pending.size());
            assertEquals(t,s.epoch.filter.pending.get(0).issued);
            assertTrue(s.chosen>=0&&s.chosen<10);
            for(int i=0;i<10;i++){
                assertEquals(3,Integer.bitCount(q.masks[i]));
                for(int j=0;j<FLAT;j++){
                    int off=j*CELL+10*i;
                    assertEquals(1.,Arrays.stream(q.hidden,off,off+10).sum(),1e-12);
                }
            }
            issued++;
        }
        assertTrue(issued>260);
    }
}
