package com.ethk3.novaonepro.strategyv2;
import java.util.*;

/** A restricted score-graph proposal. No persistence, reward, certificate or prediction authority.
 * Caller owns the versioned registry and must atomically recheck candidates before admission. */
public final class BranchR23 {
    private BranchR23(){}
    public static PolicySpecR27 propose(PolicySpecR27 a,PolicySpecR27 b,String op,long seed,Set<String> population){
        if(a==null||b==null||population==null||!Arrays.asList("min","max","mul","sub").contains(op))return null;
        if(!eligible(a)||!eligible(b)||a.position!=b.position||a.policyHash().equals(b.policyHash())||a.ast.equals(b.ast))return null;
        if(!"sub".equals(op)&&a.policyHash().compareTo(b.policyHash())>0){PolicySpecR27 q=a;a=b;b=q;}
        int parent=Math.max(a.meta.generation,b.meta.generation);
        if(parent==Integer.MAX_VALUE||a.ast.size()+b.ast.size()+1>64||Math.max(a.ast.depth(),b.ast.depth())>=8)return null;
        PolicyAstR27.Node graph=PolicyAstR27.op(op,a.ast,b.ast);
        PolicySpecR27 child=a.withAst(graph,new PolicySpecR27.Meta(a.meta.idea,"X_SUBTREE",
          Arrays.asList(a.policyHash(),b.policyHash()),parent+1,seed,"R23 score pair "+op));
        return PolicyContractR30.violations(child).isEmpty()&&StructureGeneratorRegistryR30.usableR23(graph)
               &&!population.contains(child.policyHash())?child:null;
    }
    private static boolean eligible(PolicySpecR27 x){
        if(!PolicyContractR30.violations(x).isEmpty()||x.rule!=PolicySpecR27.Rule.ALWAYS
           ||x.fitTemperature||x.temperature!=1||x.lr!=0||x.forget!=0||x.threshold!=0||x.rate!=1
           ||PolicyAstR27.type(x.ast)!=PolicyAstR27.Type.SCORE)return false;
        for(PolicyAstR27.Node n:PolicyAstR27.nodes(x.ast))
            if(!Arrays.asList("freq","zscore","min","max","mul","sub").contains(n.op))return false;
        return true;
    }
}
