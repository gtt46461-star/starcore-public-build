package com.ethk3.novaonepro.strategyv2;

import java.util.List;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** The target is scheduled before seeing any edge. The same one-site
 * transition is refitted with the additional measured displacement and
 * one-step conditional law. SELECT nominates a hypothesis only. */
final class DirectedFlowR35 {
    static final String OP="RESEARCH_LAG_TRANSITION_R35";
    private DirectedFlowR35(){}

    static int target(int generation){return 1+Math.floorMod(generation,10);}

    static int[] edge(Map<?,?> tensor,int target){
        List<int[]> choices=LagResearchR24.choices(tensor,target);
        int index=((List<?>)tensor.get("rows")).indexOf("targetPosition"+target);
        List<?> row=(List<?>)((List<?>)tensor.get("values")).get(index);
        int[] best=null;
        double score=0;
        for(int[] option:choices){
            double delta=((Number)row.get(option[2])).doubleValue();
            // Resolve exact ties by the logical coordinates, never by
            // storage order or any validation/confirmation observation.
            if(delta>score||(delta==score&&best!=null&&(option[0]<best[0]||
                    option[0]==best[0]&&option[1]<best[1]))){
                best=option;score=delta;
            }
        }
        return best;
    }
    static PolicySpecR27 program(int generation,int[] coordinate){
        Node self=op("zscore",leaf("trans1"));
        Node ast=coordinate==null?self:op("add",self,op("add",
                op("zscore",leaf("cross",coordinate[0],coordinate[1])),
                op("zscore",leaf("crosscond",coordinate[0]))));
        return new PolicySpecR27(ast,target(generation),PolicySpecR27.Rule.ALWAYS,0,1,1,true,0,0,
                IdeaFamilyR27.meta("I04",coordinate==null?"R35_WITHOUT_DIRECTED_LAG":OP,generation,generation,
                        "Development transition with a fixed site and independent temperature fit"));
    }
    static int[] check(PolicySpecR27 child,Map<?,?> tensor){
        int g=child.meta.generation;
        int[] best=edge(tensor,target(g));
        if(best==null||!program(g,best).policyHash().equals(child.policyHash())||
                !child.meta.parents.isEmpty()||!"I04".equals(child.meta.idea))
            throw new IllegalArgumentException("R35_DIRECTED_LAG_PROGRAM");
        return best;
    }
    static boolean fund(EvalContextR27 ctx,CreationBudgetR31 budget,PolicySpecR27 child,PolicySpecR27 control){
        int rows=Math.addExact(ctx.split.trainSize(),ctx.split.selectSize());
        long with=CreationBudgetR31.costUnits(child,rows),without=CreationBudgetR31.costUnits(control,rows);
        long replay=CreationBudgetR31.costUnits(child,ctx.split.selectSize());
        if(!budget.quoteR24(Math.addExact(Math.addExact(with,without),replay),Math.max(with,without),false))
            return false;
        if(!budget.reserveComparisonR24("I04",with)||!budget.reserveComparisonR24("I04",without))
            throw new IllegalStateException("R35_LAG_BUDGET_CHANGED");
        return true;
    }
}
