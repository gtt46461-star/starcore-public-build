package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24Test.contract;

public final class BoardMoleculeR24Test {
    private static void rejected(Runnable fn){
        try{fn.run();fail("expected rejection");}
        catch(IllegalArgumentException|IllegalStateException expected){}
    }
    @Test public void lastTwoSitesAffectTheScoreEvenIfFirstEightAreExactlyRight(){
        int[] y={1,2,3,4,5,6,7,8,9,10};
        double[] p=new double[100];for(int i=0;i<10;i++)p[11*i]=1.;
        double[] q=new double[100];Arrays.fill(q,.1);
        assertEquals(0.,BoardMoleculeR24.loss(p,null,y),0.);
        assertEquals(.45,BoardMoleculeR24.loss(q,null,y),1e-12);
        y[8]=10;y[9]=9;
        assertEquals(.2,BoardMoleculeR24.loss(p,null,y),1e-12);
        assertEquals(BoardMoleculeR24.loss(p,q,y),BoardMoleculeR24.loss(q,p,y),0.);
        y[8]=9;rejected(()->BoardMoleculeR24.loss(p,null,y));
        y[8]=10;p[4]=Double.NaN;rejected(()->BoardMoleculeR24.loss(p,null,y));
    }
    @Test public void noDuplicatedSourcesOrHiddenNestedThirdArm(){
        var a=contract(TRANSPORT,0,0);
        var b=contract(BoardSequenceR24.LINK,0,extend(0,1));
        var ab=BoardMoleculeR24.create(a,b);
        var ba=BoardMoleculeR24.create(b,a);
        assertEquals(ab.hashes,ba.hashes);
        assertEquals(ab.combined.policyHash(),ba.combined.policyHash());
        assertEquals(4,BoardMoleculeR24.cost(ab.combined));
        rejected(()->BoardMoleculeR24.create(ab.combined,a));
        rejected(()->BoardMoleculeR24.create(a,a));
        rejected(()->new MoleculeProofR24(ab.combined,List.of(ab.b,ab.a)));
    }
    @Test public void onePermutationPerDateAndOriginalMarginalsMatchIndependentParents(){
        var d=BoardFieldR24Test.moving(1760,950,7,2,4);
        var a=contract(TRANSPORT,0,0);var b=contract(BoardSequenceR24.LINK,0,extend(0,1));
        var proof=BoardMoleculeR24.create(a,b);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var row=proof.measure(c);int total=((Number)row.get("sharedObserved")).intValue();
            assertEquals(c.split.selectSize(),total);
            assertEquals(total/64*64,((Number)row.get("n")).intValue());
            assertTrue(((Number)row.get("differentSite")).intValue()>0);
            double[] sums=(double[])row.get("fourArmLossSums");
            assertEquals(total*.45,sums[0],1e-8);
            for(int j=0;j<2;j++){
                var s=new BoardFieldR24.Stream(proof.sources.get(j).ast,d,cache);
                double loss=0.;
                for(int t=0;t<c.split.selectTo;t++){
                    var forecast=s.advance(c.labels,t,t+1<c.split.selectTo);
                    if(t<c.split.selectFrom)continue;
                    assertNotNull(forecast);
                    for(int i=0;i<10;i++)for(int k=0;k<10;k++){
                        double e=s.p[i*10+k]-(k+1==c.labels[t][i]?1.:0.);
                        loss+=e*e/20.;
                    }
                }
                assertEquals(loss,sums[j+1],1e-7);
            }
            var reopened=MoleculeProofR24.reopen((Map<?,?>)JsonR27.parse(JsonR27.write(row)));
            assertEquals(proof.hashes,reopened.hashes);
            var context=new IdeaFamilyR27.Context();context.maxDepth=6;context.generation=17;
            var child=reopened.propose(context,new StatsR27.SplitMix(351));
            assertNotNull(child);assertEquals(0,child.position);
            assertTrue(BoardProgramR24.contract(child));assertTrue(BirthGateR27.candidateContract(child).ok);
            assertEquals(proof.hashes,child.meta.parents);
            row.put("nodeCost",1);rejected(()->MoleculeProofR24.reopen(row));
        }
    }
}
