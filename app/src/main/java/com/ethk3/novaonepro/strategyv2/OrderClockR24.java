package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.PolicySpecR27.Rule;
import static com.ethk3.novaonepro.strategyv2.OrderFieldR24.need;

/**
 * A clock is an input of the conditional ordering, so it must survive
 * serialization in the score program itself. The four tags are stable
 * ABI values, not enum ordinals. Conditional instructions use the existing
 * checked tree grammar. A test that depends on which digits were chosen
 * would create a circular definition here and is deliberately rejected.
 */
final class OrderClockR24 {
    static final int SCORE=1,QUANTILE=2,MARGIN=3,CONDITIONAL=4;
    static int[] encode(PolicySpecR27 donor){
        switch(donor.rule){
            case SCORE_QUANTILE:return new int[]{SCORE};
            case QUANTILE:return new int[]{QUANTILE};
            case MARGIN:return new int[]{MARGIN};
            case CONDITIONAL:
                need(donor.program!=null&&donor.program.joint==null&&!donor.program.usesTriples());
                int[] code=new int[1+donor.program.size()];
                code[0]=CONDITIONAL;
                int i=1;
                for(int instruction:donor.program.code())code[i++]=instruction;
                return code;
            default:throw new IllegalArgumentException("R24_ORDER_CLOCK_TAG");
        }
    }
    static double value(PolicySpecR27 donor){
        return donor.rule==Rule.MARGIN?donor.threshold:donor.rate;
    }
    static boolean matches(PolicySpecR27 donor){
        return Arrays.equals(donor.ast.ints,encode(donor))
                &&Double.compare(donor.ast.kids[8].param,value(donor))==0;
    }
    static PolicySpecR27 parse(Node n,int tp){
        need(n.ints.length>=1&&n.ints.length<=1+RuleProgramR24.MAX_NODES);
        var arg=n.kids[8];
        need("c".equals(arg.op)&&arg.kids.length==0&&arg.ints.length==0&&Double.isFinite(arg.param));
        Rule rule;
        RuleProgramR24 tree=null;
        switch(n.ints[0]){
            case SCORE:rule=Rule.SCORE_QUANTILE;break;
            case QUANTILE:rule=Rule.QUANTILE;break;
            case MARGIN:rule=Rule.MARGIN;break;
            case CONDITIONAL:
                tree=new RuleProgramR24(Arrays.copyOfRange(n.ints,1,n.ints.length));
                need(tree.joint==null&&!tree.usesTriples());
                rule=Rule.CONDITIONAL;break;
            default:throw new IllegalArgumentException("R24_ORDER_CLOCK_TAG");
        }
        need(tree!=null||n.ints.length==1);
        boolean m=rule==Rule.MARGIN;
        double x=arg.param;
        need(m?x>=-.30&&x<=.70:x>0.&&x<=1.);
        return new PolicySpecR27(n.kids[0],tp,rule,tree,m?x:0.,m?0.:x,
                n.kids[2].param,false,n.kids[3].param,n.kids[4].param,null);
    }
    final ReplayEvaluatorR27.SelectorStateR31 selector;
    final int[] order=new int[10],triple=new int[3];
    OrderClockR24(Node root,int tp){
        selector=new ReplayEvaluatorR27.SelectorStateR31(parse(root,tp));
    }
    boolean issue(ReplayDatasetR27 d,int t,double[] p){
        selector.beginRow(d,t);
        if(p==null)return false;
        ReplayEvaluatorR27.top3(p,order);
        if(selector.calendar!=null){
            for(int i=0;i<3;i++)triple[i]=order[i]+1;
            Arrays.sort(triple);
            if(!ReplayEvaluatorR27.pitReplaySampleR30(selector.spec,d,t,triple,p))return false;
        }
        // No access to label(t) or its future receipt. When an untimed
        // row failed to arrive the next beginRow resets its entire ring.
        return selector.step(d.ordinals[t],p[order[0]]+p[order[1]]+p[order[2]],p);
    }
}
