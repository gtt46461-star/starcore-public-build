package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public final class BoardPreferenceR24Test {
    static final int GENE=code(0,1,5,3);
    static PolicySpecR27 sample(String op){
        return policy(leaf(OP,1,3,code(index(op),1,5,3)),
                IdeaFamilyR27.meta(family(op),"GENERATE",0,944,"pair"));
    }
    static final class Pulse {
        final Ticket q=new Ticket();
        final double[] p=new double[100],mix={.25,.25,.25,.25},merit=new double[10];
        final int[] draw=new int[10];
        Pulse(int t,int target){
            q.issued=t;
            // Doubly stochastic, identical mass and same membership for all
            // t. The only useful change is a 2x2 exchange inside both sets.
            Arrays.fill(p,.07);
            for(int i=0;i<K;i++){
                q.row[i]=q.column[i]=i;int row=i*K;
                p[row+i]=.21;p[row+(i+1)%K]=.17;p[row+(i+2)%K]=.13;
            }
            int w=target,r=(w+1)%K,c=(w+2)%K;
            p[K*w+r]-=.025;p[K*w+c]+=.025;
            p[K*r+r]+=.025;p[K*r+c]-=.025;
            for(int i=0;i<K;i++){
                q.mass[i]=mass(p,K*i,q.masks[i]=top(p,K*i));
                assertEquals(.51,q.mass[i],1e-12);
                double sum=0.;for(int j=0;j<K;j++)sum+=p[j*K+i];assertEquals(1.,sum,1e-12);
                merit[i]=.48;
                // One correct membership, ordinary target-probability
                // classifier has no way to distinguish the ten rows.
                int u=(i+K-w)%K;
                draw[i]=(u==0?w:(w+1+(u+3)%9)%K)+1;
                assertEquals(i==target,(q.masks[i]&(1<<(draw[i]-1)))!=0);
            }
            assertEquals(10,Arrays.stream(draw).distinct().count());
            for(int j=0;j<4;j++)System.arraycopy(p,0,q.predictions,j*CELL,CELL);
            merit[(w+3)%K]+=.0001;
        }
    }
    @Test public void relativeMarginTransfersToEverySiteWithoutChangingTheProbabilityOrNumbers(){
        var a=new BoardPreferenceR24(GENE);
        int wins=0,bits=0;
        for(int t=0;t<160;t++){
            int w=(t*7+2)%10;
            var f=new Pulse(t,w);double[] p=f.p.clone();int[] k=f.q.masks.clone();
            a.predict(f.q,f.p,f.mix,f.merit);
            assertArrayEquals(p,f.p,0.);assertArrayEquals(k,f.q.masks);
            int chosen=best(f.merit);
            if(t>=80&&chosen==w){wins++;bits|=1<<w;}
            assertThrows(IllegalStateException.class,()->a.settle(f.q,f.draw,f.q.issued));
            a.settle(f.q,f.draw,t+1);
        }
        assertEquals(160,a.receipts);
        assertEquals(1023,bits);assertEquals(80,wins);
    }
    @Test public void noLabelNoSignalAndLateReceiptsUseTheOriginalInputs(){
        var a=new BoardPreferenceR24(GENE);
        var first=new Pulse(0,5);var second=new Pulse(1,3);
        a.predict(first.q,first.p,first.mix,first.merit);
        assertEquals(8,best(first.merit));
        double[] original=first.q.duel.x.clone();
        a.predict(second.q,second.p,second.mix,second.merit);
        assertEquals(6,best(second.merit));
        a.settle(second.q,second.draw,2);a.settle(first.q,first.draw,7);
        assertArrayEquals(original,first.q.duel.x,0.);
        assertEquals(2,a.receipts);
        for(var fit:a.models){
            assertEquals(7,fit.now);
            assertEquals(StrictMath.pow(fit.rate,5)+StrictMath.pow(fit.rate,6),fit.mass,1e-10);
        }
        var empty=new Ticket();empty.issued=7;
        a.settle(empty,new int[10],8);
        assertEquals(2,a.receipts);
    }
    @Test public void sameTypedActionAfterColdReadAndFutureSubstitution(){
        var d=BoardFieldR24Test.moving(810,360,5,2,7);
        int t=d.size()-1;int[][] labels=d.draws.clone();
        labels[t]=d.draws[t-1].clone();var altered=d.withDraws(labels);
        for(String op:OPS){
            var p=sample(op);
            assertTrue(FormulaMechanismR24.applicationInput(p));
            assertTrue(BoardProgramR24.contract(p));
            assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
            try(var f=new FeatureCacheR27(d);var changed=new FeatureCacheR27(altered)){
                var base=ReplayEvaluatorR27.run(p,f,d.draws,1,0,d.size());
                var box=new Frame[1];var second=new Frame[1];
                double[] first=ReplayEvaluatorR27.predictNext(p,f,1,null,null,box);
                double[] last=ReplayEvaluatorR27.predictNext(p,changed,1,null,null,second);
                assertNotNull(box[0]);assertArrayEquals(first,last,0.);
                assertArrayEquals(box[0].merit,second[0].merit,0.);
                assertEquals(base.at(t),box[0].selected);
                assertEquals(base.at(t),first[14],0.);
                for(int i=0;i<K;i++)assertEquals(base.lastProbs[i],first[i],0.);
                assertEquals(base.act[t]?1.:0.,first[13],0.);
            }
        }
    }
    @Test public void noSyntheticIdentityFromLagTuningOrNoncanonicalGenes(){
        assertFalse(validGene(GENE|0x100000));
        assertFalse(validGene(0));
        assertFalse(validGene(7|(1<<3)|(10<<7)));
        assertTrue(validGene(code(index(BoardSequenceR24.SWITCH),1,3,0)));
        assertFalse(validGene((2<<3)|(1<<7)));
        assertFalse(valid(leaf(OP,1,1,code(index(POOL),1,7,0))));
        assertFalse(valid(leaf(OP,1,3)));
        assertFalse(valid(leaf(OP,1,3,0)));
        assertEquals(relation(leaf(TRANSPORT,1,3),true),relation(sample(TRANSPORT).ast,true));
        assertNotEquals(relation(leaf(TRANSPORT,1,3),false),relation(sample(TRANSPORT).ast,false));
        assertEquals(relation(sample(TRANSPORT).ast,true),relation(leaf(OP,4,6,GENE),true));
        assertThrows(IllegalArgumentException.class,()->code(0,4,4,3));
    }
}
