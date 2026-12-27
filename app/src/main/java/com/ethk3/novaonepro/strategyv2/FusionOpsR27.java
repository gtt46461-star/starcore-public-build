package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.List;

/** R27-025 fusion F_STACK (docs/05 5.4): 2–5 archive members with pairwise prediction correlation &lt; 0.6, combined
 * by (a) weighted standardized scores with weights fitted on H_TRAIN, (b) a regime gate, or (c) rank voting whose
 * temperature is then fitted on H_TRAIN. The product is a new policy (new hash); members are unchanged and recorded
 * as parents (multi-parent lineage edges). */
public final class FusionOpsR27 {
    private FusionOpsR27() {}
    public static final double MAX_CORRELATION = 0.6;
    static boolean trainableR24(PolicySpecR27 p) {
        return p != null && p.meta != null && p.meta.generation < Integer.MAX_VALUE &&
                !PolicyContractR30.controlOnly(p) && p.lr <= .5 && p.forget >= 0 && p.forget <= .5 &&
                (p.lr>0||p.lr==0&&p.forget==0&&BranchUpdateR24.intrinsic(p.ast)) &&
                !BranchUpdateR24.present(p.ast) && !SetIntersectionPolicyR30.exact(p) &&
                FailureProfileR30.legal(p);
    }

    // Embed both fitted temperatures and update rules. Parent selectors are evaluated
    // separately as controls. The final fixed-position K3 uses the first selector alone.
    static PolicySpecR27 pairedR24(PolicySpecR27 a, PolicySpecR27 b, double tauA, double tauB,
                                   String operation, long seed, int generation) {
        if (!trainableR24(a) || !trainableR24(b) || a.position != b.position ||
                generation <= Math.max(a.meta.generation, b.meta.generation) ||
                a.ast.equals(b.ast) || a.meta.idea.equals(b.meta.idea) ||
                !java.util.Arrays.asList("min", "max", "mul", "sub").contains(operation)) return null;
        if (!"sub".equals(operation) && a.policyHash().compareTo(b.policyHash()) > 0)
            return pairedR24(b,a,tauB,tauA,operation,seed,generation);
        PolicyAstR27.Node graph = PolicyAstR27.op(operation, BranchUpdateR24.branch(a, tauA, true),
                BranchUpdateR24.branch(b, tauB, true));
        if (graph.depth() > BirthGateR27.MAX_DEPTH || graph.size() > BirthGateR27.MAX_NODES ||
                graph.constants() > BirthGateR27.MAX_CONSTANTS || !StructureGeneratorRegistryR30.usableR23(graph))
            return null;
        PolicySpecR27.Meta meta = new PolicySpecR27.Meta("I11","F_STACK",
                java.util.Arrays.asList(a.policyHash(),b.policyHash()), generation, seed,
                "R24_DUAL_ONLINE " + operation + " SELECTOR_FIRST_PARENT");
        PolicySpecR27 paired = new PolicySpecR27(graph, a.position, a.rule, a.program, a.threshold, a.rate,
                1, false, 0, 0, meta);
        return FailureProfileR30.legal(paired) ? paired : null;
    }

    static final double[] WEIGHT_GRID = {0, 0.5, 1, 2};

    public static PolicySpecR27 fuse(List<PolicySpecR27> archive,EvalContextR27 ctx,StatsR27.SplitMix r,int gen){return fuse(archive,ctx,r,gen,null);}
    public static PolicySpecR27 fuse(List<PolicySpecR27> archive, EvalContextR27 ctx, StatsR27.SplitMix r, int gen,ResearchContextR30R1 research) {
        if(research!=null){research.begin();archive=research.fusionParents(archive,r);}
        if (archive.size() < 2) return null;
        PolicySpecR27 first = archive.get(r.nextInt(archive.size()));
        if(BoardProgramR24.root(first)||SetIntersectionPolicyR30.exact(first))return null;
        if(first.meta==null||first.meta.generation>=gen)return null;
        int tp = first.position; List<PolicySpecR27> members = new ArrayList<>(); members.add(first);
        int want = 2 + r.nextInt(4);
        for (int attempt = 0; attempt < 24 && members.size() < want; attempt++) {
            PolicySpecR27 c = archive.get(r.nextInt(archive.size())); boolean ok = c.position==tp&&c.meta!=null&&c.meta.generation<gen&&!SetIntersectionPolicyR30.exact(c);
            if(!ok)continue;
            for (PolicySpecR27 m : members) if (m.policyHash().equals(c.policyHash()) || !FusionStudyR30R1.pair(m,c,ctx).complementary()) { ok = false; break; }
            if (ok) members.add(c);
        }
        if (members.size() < 2) return null;
        List<String> nominated=new ArrayList<>(),parents=new ArrayList<>();
        java.util.Map<String,String> excluded=new java.util.LinkedHashMap<>();
        for(PolicySpecR27 member:members)nominated.add(member.policyHash());
        double mode=r.nextDouble();
        double[] weights=null;
        String how;
        if(mode<0.5){
            weights=fitActive(members,ctx,excluded);
            if(weights==null)return null;
            how="TRAIN_WEIGHTED_ZSCORE";
        }else if(mode<0.75){
            for(int i=2;i<members.size();i++)excluded.put(members.get(i).policyHash(),"OUTSIDE_TWO_BRANCH_PROGRAM");
            members=new ArrayList<>(members.subList(0,2));how="REGIME_TWO_BRANCH";
        }else how="RANK_VOTE";
        if(members.size()<2)return null;
        // A rejected nominee is neither a selector nor an updater. Its
        // failure profile must not seed the next mutation either.
        first=members.get(0);
        FailureProfileR30 profile=ctx.failureProfile(first);
        for(PolicySpecR27 member:members)parents.add(member.policyHash());
        PolicyAstR27.Node ast=combineR341(members,weights,how,first);
        PolicySpecR27.Meta meta=new PolicySpecR27.Meta("I11","F_STACK",parents,gen,r.state,how+" | "+profile.reason());
        PolicySpecR27 child=versionR341(first,ast,meta);
        if(!BirthGateR27.fitsR24(child.ast,BirthGateR27.MAX_DEPTH)||!FailureProfileR30.legal(child))return null;
        java.util.Map<String,Object> evidence=FusionStudyR30R1.comparison(members,child,ctx);
        if(evidence==null)return null;
        List<Object> ablation=new ArrayList<>();
        for(int i=0;i<members.size();i++){
            List<PolicySpecR27> subset=new ArrayList<>(members);
            String removed=subset.remove(i).policyHash();
            double[] remaining=null;
            if(weights!=null){
                remaining=new double[weights.length-1];
                System.arraycopy(weights,0,remaining,0,i);
                System.arraycopy(weights,i+1,remaining,i,remaining.length-i);
            }
            PolicySpecR27 survivor=subset.get(0);
            PolicySpecR27 without=versionR341(survivor,combineR341(subset,remaining,how,survivor),null);
            java.util.Map<String,Object> effect=FusionStudyR30R1.componentAblationR341(child,without,ctx);
            if(((Number)effect.get("selectionChanges")).intValue()==0)return null;
            // Keep the original fixed-temperature diagnostic, then run the
            // removal from scratch. Neither uses confirmation or future data.
            double[] fresh=weights==null?null:fitActive(subset,ctx,new java.util.LinkedHashMap<>());
            if(weights!=null&&fresh==null)return null;
            survivor=subset.get(0);
            PolicySpecR27 refit=versionR341(survivor,combineR341(subset,fresh,how,survivor),null);
            var independentlyFit=FusionStudyR30R1.refitRemoval(child,refit,ctx);
            if(((Number)independentlyFit.get("selectionChanges")).intValue()==0)return null;
            effect.put("removedParent",removed);
            effect.put("survivingSelector",survivor.policyHash());
            effect.put("survivingProgram",refit.canonical());
            effect.put("refit",independentlyFit);
            ablation.add(effect);
        }
        evidence.put("selectorParent",first.policyHash());
        evidence.put("nominatedParents",nominated);evidence.put("executableParents",parents);
        evidence.put("excludedParents",excluded);evidence.put("fitWeights",weights);
        evidence.put("pairedComponentRemovals",ablation);
        double[] equalWeights=new double[members.size()];
        java.util.Arrays.fill(equalWeights,1d);
        PolicySpecR27 equal=weighted(members,equalWeights,first);
        java.util.Map<String,Object> equalControl=new java.util.LinkedHashMap<>();
        equalControl.put("policyHash",equal.policyHash());
        equalControl.put("combiner","EQUAL_STANDARDIZED_ACTIVE_PARENT_SCORES");
        equalControl.put("sameTargetPosition",tp);
        equalControl.put("comparison",FusionStudyR30R1.componentAblationR341(child,equal,ctx));
        evidence.put("fixedEqualControl",equalControl);
        PolicySpecR27 accepted=child.withMeta(new PolicySpecR27.Meta(meta.idea,meta.operator,meta.parents,meta.generation,
            meta.seed,meta.reason+" PAIRED_SELECT_R34="+JsonR27.write(evidence)));
        return research==null?accepted:research.annotate(accepted);
    }

    static PolicySpecR27 versionR341(PolicySpecR27 basis,PolicyAstR27.Node program,PolicySpecR27.Meta meta){
        return new PolicySpecR27(program,basis.position,basis.rule,basis.program,basis.threshold,basis.rate,1.0,true,basis.lr,basis.forget,meta);
    }

    static PolicyAstR27.Node combineR341(List<PolicySpecR27> members,double[] weights,String how,PolicySpecR27 first){
        if(weights!=null)return weighted(members,weights,first).ast;
        if("REGIME_TWO_BRANCH".equals(how)){
            PolicyAstR27.Node left=PolicyAstR27.op("zscore",members.get(0).ast);
            if(members.size()==1)return left;
            return PolicyAstR27.op("if",PolicyAstR27.leaf("regime",128),PolicyAstR27.constant(0.1),left,
                    PolicyAstR27.op("zscore",members.get(1).ast));
        }
        PolicyAstR27.Node sum=PolicyAstR27.op("rank",members.get(0).ast);
        for(int i=1;i<members.size();i++)sum=PolicyAstR27.op("add",sum,PolicyAstR27.op("rank",members.get(i).ast));
        return sum;
    }

    // A zero-weight nominee may have changed other coefficients during a
    // coordinate sweep. Restart without it, including the initial selector.
    // Each restart removes at least one member. The original grid and two
    // sweeps are fixed before observing the development split.
    static double[] fitActive(List<PolicySpecR27> members,EvalContextR27 ctx,
                              java.util.Map<String,String> excluded){
        while(!members.isEmpty()){
            double[] w=new double[members.size()];
            java.util.Arrays.fill(w,1d);
            for(int sweep=0;sweep<2;sweep++)for(int i=0;i<w.length;i++){
                double best=w[i],loss=Double.POSITIVE_INFINITY;
                for(double candidate:WEIGHT_GRID){
                    CooperativeContinuationR26.poll();
                    w[i]=candidate;
                    if(firstActive(w)<0)continue;
                    double observed=ctx.trainLogLoss(weighted(members,w,members.get(0)),1.0);
                    if(Double.isFinite(observed)&&observed<loss){loss=observed;best=candidate;}
                }
                if(!Double.isFinite(loss))return null;
                w[i]=best;
            }
            boolean refit=false;
            for(int i=w.length-1;i>=0;i--)if(w[i]==0){
                excluded.put(members.remove(i).policyHash(),"FITTED_ZERO_WEIGHT");
                refit=true;
            }
            if(!refit)return w;
        }
        return null;
    }

    private static int firstActive(double[] weights){
        int index=-1;
        for(int i=0;i<weights.length;i++){
            double w=weights[i];
            if(!Double.isFinite(w)||w<0)throw new IllegalArgumentException("R35_INVALID_FUSION_WEIGHT");
            if(w>0&&index<0)index=i;
        }
        return index;
    }

    static PolicySpecR27 weighted(List<PolicySpecR27> members, double[] w, PolicySpecR27 nomination) {
        if(w==null||members==null||w.length!=members.size())throw new IllegalArgumentException("R35_FUSION_DIMENSION");
        int index=firstActive(w);
        if(index<0)throw new IllegalArgumentException("R35_NO_ACTIVE_FUSION_BRANCH");
        PolicySpecR27 first=members.get(index);
        PolicyAstR27.Node sum = null;
        for (int i = 0; i < members.size(); i++) {
            if (w[i] == 0) continue;
            if(members.get(i).position!=first.position)throw new IllegalArgumentException("FUSION_DIFFERENT_TARGET");
            PolicyAstR27.Node term = PolicyAstR27.op("mul", PolicyAstR27.constant(w[i]), PolicyAstR27.op("zscore", members.get(i).ast));
            sum = sum == null ? term : PolicyAstR27.op("add", sum, term);
        }
        return new PolicySpecR27(sum, first.position, first.rule, first.program, first.threshold, first.rate, 1.0, true, first.lr, first.forget, null);
    }
}
