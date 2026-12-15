package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;

/**
 * The ordinary beam grows a single chain by one input at a time. Keep a
 * separate, bounded frontier of learned two-input subtrees to explore the
 * other shape of a four-input tree. Nothing can be added after TRAIN fit.
 * The two branches have disjoint input identities. They are hypotheses,
 * not live parents, so no optimizer state or certificate is inherited.
 */
final class SubtreeFrontierR24 {
    static final String MODEL="TWO_SUBTREES";
    static final int PER_OPERATOR=3;
    private static final int CAP=PER_OPERATOR*JOIN.length;
    private static final double SHAPE_COST=StrictMath.log(3.0);
    private final Column[] chosen=new Column[CAP];
    private final double[] strength=new double[CAP];
    private int comparisons;

    static long cost(int rows) {
        return rows*(long)CAP*(CAP-1)/2*JOIN.length;
    }

    private static boolean binary(Node node){
        if(node.kids.length!=2)return false;
        for(String op:JOIN)if(op.equals(node.op))return true;
        return false;
    }
    static boolean shape(Node root){
        return binary(root)&&binary(root.kids[0])&&binary(root.kids[1]);
    }
    static double extra(Node n){
        // Three distinct pairings of four distinct inputs. Every tested
        // expression also counts in the chronological veto penalty.
        return shape(n)?SHAPE_COST:0;
    }
    private static boolean linear(String op){
        return "add".equals(op)||"sub".equals(op);
    }
    private static boolean folds(String outer,String inner){
        return outer.equals(inner)||(linear(outer)&&linear(inner));
    }

    // A pooled impulse in only one half cannot monopolize a branch slot.
    // Select by the weaker signed standardized score per half. The existing
    // likelihood and independent omission tests still decide the full tree.
    void consider(int kind, Column branch, int fit, double first, double last, int early, int late){
        if(early<fit/8||late<fit/8||first*last<=0||!Double.isFinite(first+last))return;
        double stable=Math.min(first*first/(early+4.),last*last/(late+4.));
        int from=kind*PER_OPERATOR, at=from;
        for(int i=from;i<from+PER_OPERATOR;i++){
            if(chosen[i]==null){at=i;break;}
            if(strength[i]<strength[at])at=i;
        }
        if(chosen[at]!=null&&strength[at]>=stable)return;
        double[] retained=chosen[at]==null?new double[branch.values.length]:chosen[at].values;
        System.arraycopy(branch.values,0,retained,0,fit*10);
        chosen[at]=new Column(branch.expression,retained,branch.used,branch.inverted,branch.score);
        strength[at]=stable;
    }

    interface Visitor { void join(Column a,Column b,int kind); }
    void expand(Visitor visitor){
        for(int i=0;i<CAP;i++)for(int j=i+1;j<CAP;j++){
            Column a=chosen[i],b=chosen[j];
            if(a==null||b==null||(a.used&b.used)!=0)continue;
            if(!FormulaMechanismR24.hasRelation(a.expression)&&!FormulaMechanismR24.hasRelation(b.expression))continue;
            CooperativeContinuationR26.poll();
            for(int k=0;k<JOIN.length;k++){
                // Associative or signed-linear regroupings are already
                // reachable by the original chain. Do not count them twice.
                if(folds(JOIN[k],a.expression.op)||folds(JOIN[k],b.expression.op))continue;
                visitor.join(a,b,k);
                comparisons++;
            }
        }
    }
    private static void require(boolean ok){
        if(!ok)throw new IllegalStateException("R24_SUBTREE_EVIDENCE");
    }
    // Compare each omission with its actual input in the parsed program, not
    // only the caller's self-reported label or the checkpoint checksum.
    static void verify(Node expression,Map<String,Object> fit){
        Node root="neg".equals(expression.op)?expression.kids[0]:expression;
        boolean paired=shape(root);
        require(MODEL.equals(fit.get("model"))==paired);
        if(!paired)return;
        require(fit.get("subtrees") instanceof Map && fit.get("leaveOneOut") instanceof List);
        Map<?,?> history=(Map<?,?>)fit.get("subtrees");
        require(Boolean.TRUE.equals(history.get("fitOnly"))&&history.get("branches") instanceof List);
        double probes=JsonR27.num(history.get("comparisons"));
        require(probes>0&&probes<=cost(1)&&probes==Math.rint(probes)
                &&Math.abs(JsonR27.num(history.get("pairingCostNats"))-SHAPE_COST)<1e-12);
        List<?> ranked=(List<?>)history.get("branches");
        require(ranked.size()>=2&&ranked.size()<=CAP);
        Set<String> names=new HashSet<>();
        for(Object obj:ranked){
            require(obj instanceof List);
            List<?> item=(List<?>)obj;
            require(item.size()==2&&item.get(0) instanceof String&&names.add((String)item.get(0)));
            double score=JsonR27.num(item.get(1));
            require(score>0&&Double.isFinite(score));
        }
        Map<String,String> checks=new LinkedHashMap<>();
        checks.put("DROP_RIGHT",root.kids[0].toString());
        checks.put("DROP_LEFT",root.kids[1].toString());
        Set<String> inputs=new HashSet<>();
        for(Node parent:root.kids){
            require(names.contains(parent.toString())&&!folds(root.op,parent.op));
            for(Node term:parent.kids){
                require("zscore".equals(term.op));
                Node signal=term.kids[0];
                if("lagdiff".equals(signal.op))signal=signal.kids[0];
                require(signal.leaf()&&inputs.add(signal.toString()));
                checks.put(term.toString(),SymbolicInductionR24.drop(root,term).toString());
            }
        }
        List<?> controls=(List<?>)fit.get("leaveOneOut");
        require(controls.size()==6&&checks.size()==6);
        double weakest=Double.POSITIVE_INFINITY;
        for(Object obj:controls){
            require(obj instanceof Map);
            Map<?,?> control=(Map<?,?>)obj;
            String reduced=checks.remove(control.get("removed"));
            require(reduced!=null && (reduced.equals(control.get("remaining"))
                    ||("(neg "+reduced+")").equals(control.get("remaining"))));
            double gain=JsonR27.num(control.get("fullGainNats"));
            require(gain>0&&Double.isFinite(gain)&&Objects.equals(control.get("n"),fit.get("vetoFullRows")));
            weakest=Math.min(gain,weakest);
        }
        require(checks.isEmpty()&&weakest==JsonR27.num(fit.get("weakestGainNats")));
    }

    Map<String,Object> audit(){
        Map<String,Object> m=new LinkedHashMap<>();
        List<Object> retained=new ArrayList<>();
        for(int i=0;i<CAP;i++)if(chosen[i]!=null)
            retained.add(Arrays.asList(chosen[i].expression.toString(),strength[i]));
        m.put("fitOnly",true);m.put("branches",retained);m.put("comparisons",comparisons);
        m.put("pairingCostNats",SHAPE_COST);
        return m;
    }
}
