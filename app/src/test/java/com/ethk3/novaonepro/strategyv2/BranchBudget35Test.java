package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

@SuppressWarnings("unchecked")
public final class BranchBudget35Test {
    private static CreationBudgetR31 paid(int n){
        var b=new CreationBudgetR31(4,200,50);
        for(int i=0;i<n;i++){
            assertTrue(b.creditOperator("CROSS/X_INPUT","a","b"+i,"sel",.2,0));
            assertTrue(b.creditOperator("CROSS/X_SUBTREE","c","d"+i,"sel",-.2,0));
            assertTrue(b.creditOperator("FUSION/F_STACK","e","f"+i,"sel",.2,0));
        }
        return b;
    }
    private static Map<String,Object> op(CreationBudgetR31 b,boolean rollback,double exploration){
        var m=new LinkedHashMap<String,Object>();
        m.put("creditHeadR35",b.credit.proof());m.put("creditPartitionR35",b.credit.partition());
        m.put("explorationMass",exploration);m.put("restoredFixedR35",rollback);
        return m;
    }
    @Test public void restoreRestrictedAndSparseRetainAllOriginalSeatsAndRandomStream(){
        for(int support=0;support<4;support++){
            var b=paid(support);
            for(boolean restore:new boolean[]{true,false})for(double e:new double[]{0,.25}){
                if(support==3&&!restore&&e!=0)continue;
                var branch=new BranchBudgetR35(b,op(b,restore,e),20,10,true);
                assertEquals(20,branch.cross);assertEquals(10,branch.fusion);assertEquals(.6,branch.prob,0);
            }
        }
    }
    @Test public void discreteTransfersPreserveCountAndBothFloors(){
        var b=paid(3);var input=op(b,false,.25);
        for(int n=1;n<64;n++)for(int cx=0;cx<=n;cx++){
            var branch=new BranchBudgetR35(b,input,cx,n-cx,true);
            assertEquals(n,branch.cross+branch.fusion);
            assertTrue(branch.cross>=Math.min(cx,(int)Math.ceil(n*.125)));
            assertTrue(branch.fusion>=Math.min(n-cx,(int)Math.ceil(n*.125)));
            if(cx==0||cx==n)assertEquals(cx,branch.cross);
            assertTrue(branch.prob>.125&&branch.prob<.6);
        }
        var whole=new BranchBudgetR35(b,input,20,10,false);
        assertEquals(20,whole.cross);assertEquals(10,whole.fusion);
        var applied=new BranchBudgetR35(b,input,20,10,true);
        assertTrue(applied.cross<20&&applied.fusion>10);
    }
    @Test public void replayBindsSeedProducerAndCreditSource(){
        var b=paid(3);var input=op(b,false,.25);
        var branch=new BranchBudgetR35(b,input,20,10,true);
        var left=new PolicySpecR27(PolicyAstR27.leaf("repeat"),1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,null);
        var right=new PolicySpecR27(PolicyAstR27.leaf("freq",1,12),1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,null);
        var random=new StatsR27.SplitMix(987);var fixed=new StatsR27.SplitMix(987);
        var rows=new ArrayList<List<?>>();
        int changed=0;
        for(int i=0;i<branch.cross;i++){
            boolean actual=branch.subtree(random,left,right);
            if(actual!=fixed.chance(.6))changed++;
            assertEquals(random.state,fixed.state);
            rows.add(Arrays.asList("CROSS",actual?"X_SUBTREE":"X_INPUT",-1,null,null));
        }
        assertTrue(changed>0);
        var stats=new LinkedHashMap<String,Object>();
        stats.put(OperatorBudgetR24.KEY,input);
        stats.put("crossoverInvocations",branch.cross);stats.put("fusionInvocations",branch.fusion);
        branch.publish(stats);
        var cold=(Map<String,Object>)JsonR27.parse(JsonR27.write(stats));
        assertEquals(BranchBudgetR35.seal(stats),BranchBudgetR35.seal(cold));
        BranchBudgetR35.reopen(cold,rows);BranchBudgetR35.validateSource(cold,b);
        assertThrows(IllegalStateException.class,()->BranchBudgetR35.validateSource(cold,paid(2)));
        rows.remove(0);assertThrows(IllegalStateException.class,()->BranchBudgetR35.reopen(cold,rows));
        ((Map<String,Object>)cold.get(BranchBudgetR35.KEY)).put("baseFusion",11);
        assertThrows(IllegalStateException.class,()->BranchBudgetR35.validateSource(cold,b));
    }
}
