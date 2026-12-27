package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OperatorBudgetR24Test.*;

@SuppressWarnings("unchecked")
public final class GeneratorDraw35Test {
    @Test public void exactZeroDoesNotPickAnExcludedOperator(){
        double[] w=new double[MutationOpsR27.OPS.length];w[7]=1;
        var r=new StatsR27.SplitMix(-0x9E3779B97F4A7C15L);
        assertEquals(MutationOpsR27.OPS[7],MutationOpsR27.pick(w,r));
        assertEquals(0L,r.state);
    }
    @Test public void emptyAllocationDoesNotFallThroughToAnArbitraryOperator(){
        var r=new StatsR27.SplitMix(17);
        assertThrows(IllegalArgumentException.class,()->MutationOpsR27.pick(new double[MutationOpsR27.OPS.length],r));
        assertEquals(17,r.state);
    }
    private static OperatorBudgetR24 lottery()throws Exception{
        var b=build(evidence(true,256),costs(),ORIGINAL,31);
        var r=new StatsR27.SplitMix(33);
        for(int i=0;i<2;i++){
            var op=b.pick(r);
            var s=new PolicySpecR27(PolicyAstR27.leaf("cross",2,1),1,PolicySpecR27.Rule.ALWAYS,0,.35,1,true,.01,0,
                    IdeaFamilyR27.meta("I09",i==0?op:"OTHER",2,r.state,"fixture"));
            b.proposal(op,i,s);
        }
        var op=b.pick(r);b.proposal(op,2,null);
        return b;
    }
    private static void tamper(int index,String field,Object change)throws Exception{
        var b=lottery();var stats=new LinkedHashMap<String,Object>();b.publish(stats);
        String actual=JsonR27.write(b.probabilities);
        Map<?,?> cold=(Map<?,?>)JsonR27.parse(JsonR27.write(stats));
        assertTrue(OperatorBudgetR24.readback(cold,RUN,2,actual));
        var rows=(List<Map<String,Object>>)((Map<?,?>)cold.get(OperatorBudgetR24.KEY)).get("trials");
        rows.get(index).put(field,change);
        assertFalse("accepted altered "+field,OperatorBudgetR24.readback(cold,RUN,2,actual));
    }
    @Test public void duplicatedSlotIsNotUsage()throws Exception{tamper(1,"slot",0L);}
    @Test public void tamperedProducerIsNotUsage()throws Exception{tamper(0,"producedBy","OTHER");}
    @Test public void falseBirthIsNotUsage()throws Exception{tamper(2,"result","BORN");}
    @Test public void differentDrawCannotKeepTheSameReceipt()throws Exception{tamper(0,"rngBefore",77L);}
}
