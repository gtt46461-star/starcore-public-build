package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardChoiceR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;

public final class BoardChoiceR24Test {
    static int[] order(int first){
        int[] y=new int[K];for(int i=0;i<K;i++)y[i]=1+(i+first)%K;
        return y;
    }
    static int triple(int i){return (1<<(i%10))|(1<<((i+1)%10))|(1<<((i+2)%10));}
    static void matrix(double[] p,int off,int shift){
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)p[off+K*i+j]=(triple(i+shift)&(1<<j))==0?.025:.275;
    }
    @Test public void theCompleteDrawGetsExactlyOneMatchedUtilityIncrement(){
        int[] m=new int[7*K];
        for(int i=0;i<K;i++)m[i]=m[OFF+i]=triple(i);
        assertEquals(1.,ratio(m,0,order(0)),0.);
        m[0]=triple(2);
        assertEquals(.5,ratio(m,0,order(0)),0.);
        assertEquals(1.5,ratio(m,0,order(4)),0.);
        assertEquals(1.,ratio(m,0,order(2)),0.);
        assertEquals(1.,ratio(m,0,order(8)),0.);
        for(int i=0;i<K;i++)m[i]=triple(5+i);
        assertTrue(ratio(m,0,order(0))>0.);
        assertTrue(ratio(m,0,order(6))<2.);
        // Each cell of an assignment has marginal 1/10, even under
        // the hard exclusion of all other labels in the same column.
        for(int i=0;i<K;i++){
            m[i]=triple(3*i+7);double sum=0.;
            for(int j=0;j<K;j++)sum+=ratio(m,0,order(j));
            assertEquals(10.,sum,1e-12);
        }
    }
    @Test public void theK3GateChangesBothWaysAndKeepsEveryBoardDoublyStochastic(){
        var gate=new BoardChoiceR24();
        double[] a=new double[7*CELL];
        for(int h=0;h<REF;h++)matrix(a,h*CELL,h==0?4:h==1?7:0);
        for(int t=0;t<700;t++){
            double[] p=new double[CELL],w=new double[7];w[REF]=1.;
            matrix(p,0,0);
            Ticket q=new Ticket();q.issued=t;
            gate.propose(q,a,w,p);
            if(t==0)assertEquals(1.,gate.credit[REF],1e-15);
            if(t==200)assertTrue(gate.credit[0]>.95);
            if(t==400)assertTrue(gate.credit[1]>.95);
            if(t==699)assertTrue(gate.credit[REF]>.95);
            assertEquals(1.,Arrays.stream(w).sum(),1e-12);
            for(int i=0;i<K;i++){
                q.masks[i]=top(p,i*K);
                double row=0.,col=0.;
                for(int j=0;j<K;j++){row+=p[K*i+j];col+=p[K*j+i];}
                assertEquals(1.,row,1e-12);assertEquals(1.,col,1e-12);
            }
            gate.seal(q);
            int[] y=order(t<200?4:t<400?7:0);
            gate.reveal(q,y);
            assertThrows(IllegalStateException.class,()->gate.reveal(q,y));
            assertEquals(t+1,gate.ledger.received);
        }
        assertEquals(2000,gate.won[0]);assertEquals(3000,gate.lost[0]);
        assertEquals(2000,gate.won[1]);assertEquals(3000,gate.lost[1]);
        assertTrue(gate.better>gate.worse);assertTrue(gate.worse>0);
    }
    @Test public void newFeedbackUsesOnlyTheSealedSetsEvenWhenAnEarlierResultIsMissing(){
        var gate=new BoardChoiceR24();
        double[] a=new double[7*CELL],p=new double[CELL],w=new double[7];w[REF]=1.;
        var pending=new ArrayList<Ticket>();
        for(int t=0;t<12;t++){
            for(int h=0;h<REF;h++)matrix(a,h*CELL,h==0?3+t%4:0);
            matrix(p,0,0);
            var q=new Ticket();q.issued=t;
            gate.propose(q,a,w,p);
            for(int i=0;i<K;i++)q.masks[i]=top(p,i*K);
            gate.seal(q);pending.add(q);
        }
        Arrays.fill(a,Double.NaN);Arrays.fill(p,Double.NaN);
        for(int j:new int[]{6,7,8,2,0,1,3,4,5,9,10,11})gate.reveal(pending.get(j),order(3+j%4));
        assertEquals(120,gate.won[0]);assertEquals(0,gate.lost[0]);
        assertEquals(0,gate.changes[2]);assertTrue(gate.ledger.reordered>=4);
        assertEquals(0,gate.moved);assertTrue(gate.ledger.pending.isEmpty());
    }
    @Test public void productionBirthRoutesTheFullBoardAndAReplacedLabelOnlyChangesLaterDraws(){
        var d=ReplayDatasetR27.synthetic(1420,923043L,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var ctx=new IdeaFamilyR27.Context();ctx.evaluation=c;
            var g=ctx.board=new BoardGrowthR24(c,new CreationBudgetR31(71,1L<<40,1L<<32),0,new LinkedHashMap<>());
            var p=new IdeaI06RegimeSwitchR27().propose(new StatsR27.SplitMix(2340),ctx);
            assertNotNull(p);assertEquals(BoardProgramR24.DOMAIN,p.position);assertEquals(OP,BoardPreferenceR24.base(p.ast));
            assertEquals(p.policyHash(),PolicySpecR27.parse(p.fullJson()).policyHash());
            g.bind(Collections.singletonList(p));
            var trial=g.issued.get(p.ast);
            assertTrue(trial.containsKey(EpochFitNoteR24.KEY));
            var sealed=new LinkedHashMap<String,Object>();EpochFitNoteR24.publish(sealed,List.of(trial));
            int n=((Number)trial.get("assignmentFit")).intValue();assertTrue(n>20);
            var info=new StringBuilder();EpochFitNoteR24.append(info,sealed,1,n);
            EpochFitNoteR24.compare(info,sealed,1,n);
            assertTrue(info.toString().contains("重新组合"));
            assertThrows(RuntimeException.class,()->EpochFitNoteR24.compare(new StringBuilder(),sealed,1,n+1));
            assertTrue(p.fullJson().contains(ABI));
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
}
