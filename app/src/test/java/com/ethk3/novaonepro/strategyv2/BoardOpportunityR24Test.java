package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardOpportunityR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

/** Controlled labels exercise chronology, covariance and withholding.
 * These tests contain no estimates of independent future performance. */
public class BoardOpportunityR24Test {
    static BoardFieldR24.Tape fixture(int n){
        var tape=new BoardFieldR24.Tape(n);
        int[] masks={7,14,28,56,112,224,448,896,769,515};
        for(int t=0;t<n;t++){
            tape.position[t]=(byte)(t%K+1);
            for(int i=0;i<K;i++){
                int role=(t%K==i&&t%3==0)?3:0;
                tape.rows.matrix[t*K+i]=(char)(masks[i]|role<<10);
            }
        }
        return tape;
    }
    @Test public void onlinePairScatterEqualsAnExplicitWeightedCrossProduct(){
        var window=new Window(10);
        var rng=new Random(41);
        var all=new ArrayList<Issued>();
        for(int i=0;i<41;i++){
            var x=new Issued();for(int j=0;j<D;j++)x.x[j]=rng.nextDouble();
            x.x[1]=x.x[0];all.add(x);
            window.tick();window.observe(x,i%2,0);
        }
        var model=new BoardOpportunityR24();
        double estimate=model.estimate(window,all.get(1).x);
        assertTrue(estimate>0.&&estimate<1.);
        double pairs=0.;var vector=new double[D];var product=new double[D*D];
        for(int i=1;i<all.size();i+=2)for(int j=0;j<all.size();j+=2){
            double w=StrictMath.pow(window.decay,80-i-j);pairs+=w;
            for(int r=0;r<D;r++){
                double diff=all.get(i).x[r]-all.get(j).x[r];
                vector[r]+=w*diff;
                for(int c=0;c<D;c++)product[r*D+c]+=w*diff*(all.get(i).x[c]-all.get(j).x[c]);
            }
        }
        // Verify the original full linear system, not its Cholesky factors.
        for(int r=0;r<D;r++){
            double projected=(1./window.hit.mass+1./window.miss.mass)*model.beta[r];
            for(int c=0;c<D;c++)projected+=model.beta[c]*(product[r*D+c]/pairs-vector[r]*vector[c]/(pairs*pairs));
            assertEquals(2*vector[r]/pairs,projected,1.e-11);
        }
    }
    @Test public void settledSignalsMustEarnAdmissionAndLoseItWhenTheirContextReverses(){
        var d=ReplayDatasetR27.synthetic(600,4477,null);var tape=fixture(d.size());
        int[][] y=new int[d.size()][K];
        for(int t=0;t<y.length;t++){
            boolean hit=t<300?t%3==0:t%3==1;
            for(int i=0;i<K;i++)y[t][i]=(i+(hit?0:6))%K+1;
        }
        var gate=new BoardTimingR24(rule(KIND,0,1).joint,d,y,tape);
        int old=0,after=0;
        for(int t=0;t<y.length;t++){
            gate.advance(t);assertEquals(t,gate.learned);
            gate.utility(t,.30);
            boolean trigger=gate.accept(t%3==0,t%3==1);
            if(t<50)assertFalse(trigger);
            if(t>=175&&t<300&&trigger)old++;
            if(t>=500&&trigger)after++;
            assertEquals(1.,Arrays.stream(gate.ownership).sum(),1.e-12);
        }
        assertTrue("no response",old>25);assertEquals(0,after);
        assertThrows(IllegalStateException.class,()->gate.accept(true,true));
    }
    @Test public void delayedAndMissingResultsDoNotInventTrainingAndSkipsStillTeach(){
        var d=CausalRowsR24Test.dataset(220,175,95,220);
        var gate=new BoardTimingR24(rule(KIND,0,1).joint,d,d.draws,fixture(d.size()));
        for(int t=0;t<180;t++){
            gate.advance(t);
            if(t==95||t==96)assertEquals(95,gate.learned);
            if(t==97)assertEquals(97,gate.learned);
            if(t==175)assertEquals(0,gate.learned);
            if(t==179)assertEquals(4,gate.learned);
            gate.utility(t,.30);assertFalse(gate.accept(false,false));
        }
    }
    @Test public void directTimingKeepsTheOnePositionAndAllNumbersOfItsParent(){
        var d=ReplayDatasetR27.synthetic(1100,729,null);
        var p=BoardFieldR24Test.contract(BoardContrastR24.OP,1,2);
        var c=BoardTimingR24Test.child(p,KIND);
        assertEquals(BoardOpportunityR24.COST,c.program.setCost());
        assertTrue(c.program.describe().contains(LABEL));
        assertTrue(BoardProgramR24.contract(c));
        assertTrue(BirthGateR27.candidateContract(c).ok);
        assertEquals(c.policyHash(),PolicySpecR27.parse(c.fullJson()).policyHash());
        assertNotEquals(c.policyHash(),p.policyHash());
        try(var f=new FeatureCacheR27(d)){
            var a=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,d.size());
            var b=ReplayEvaluatorR27.run(c,f,d.draws,1.,0,d.size());
            assertArrayEquals(a.hit,b.hit);assertArrayEquals(a.k3,b.k3);
            assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.pHit,b.pHit,0.);
            assertArrayEquals(a.physical,b.physical);
            Set<Integer> all=new HashSet<>();
            for(int i=0;i<d.size();i++)if(!a.skipped[i]){
                assertEquals(a.at(i),b.at(i));all.add(b.at(i));
            }
            assertEquals(10,all.size());
        }
    }
}
