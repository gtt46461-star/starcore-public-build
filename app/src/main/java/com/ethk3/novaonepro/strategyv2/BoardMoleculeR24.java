package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R07 on a common outcome space. Compare all ten marginals, never the
 * realized number at whichever site looks best in hindsight. One term
 * enters each block per observed issue. A and B may select different sites.
 * A uniform permutation has uniform row marginals and half-Brier 0.45.
 */
final class BoardMoleculeR24 {
    static final String ABI="R24_R07_WHOLE_PERMUTATION_BRIER_1";
    static final String BASIS="PRE_DRAW_TEN_MARGINALS_ONE_CALENDAR_ISSUE";
    private BoardMoleculeR24(){}
    static boolean source(PolicySpecR27 p){
        return root(p)&&!BoardBlendR24.blend(p.ast)&&BoardMatrixR24.legal(p);
    }
    static boolean pair(PolicySpecR27 a,PolicySpecR27 b){
        return source(a)&&source(b)&&!underlying(a.ast).equals(underlying(b.ast));
    }
    static MoleculeProofR24 create(PolicySpecR27 one,PolicySpecR27 two){
        check(pair(one,two),"BOARD_MOLECULE_PAIR");
        var node=BoardBlendR24.join(one.ast,two.ast,true);
        boolean first=BoardBlendR24.arm(node,0).equals(one.ast);
        PolicySpecR27 a=first?one:two,b=first?two:one;
        var meta=new PolicySpecR27.Meta("I11","RESEARCH_BOARD_MOLECULE",
                Arrays.asList(a.policyHash(),b.policyHash()),
                Math.max(a.meta==null?0:a.meta.generation,b.meta==null?0:b.meta.generation),
                0,"开奖前十位联合概率 · 逐期延迟更新 · 仅研究");
        return new MoleculeProofR24(policy(node,meta),Arrays.asList(a,b));
    }
    static void require(PolicySpecR27 ab,List<PolicySpecR27> sources){
        check(sources.size()==2&&pair(sources.get(0),sources.get(1))&&BoardMatrixR24.legal(ab)&&
                ab.program==null&&BoardBlendR24.blend(ab.ast)&&ab.ast.ints[0]==1,"BOARD_MOLECULE_CONTRACT");
        for(int i=0;i<2;i++)check(BoardBlendR24.arm(ab.ast,i).equals(sources.get(i).ast),"BOARD_MOLECULE_ARM");
    }
    static int cost(PolicySpecR27 p){
        // The joint grammar packs two programs into a single executable.
        // Do not charge one AST node for both parent computations.
        return root(p)?1+costOf(BoardBlendR24.arm(p.ast,0))+costOf(BoardBlendR24.arm(p.ast,1)):p.ast.size();
    }
    static int costOf(PolicyAstR27.Node arm){
        return 1+symbols(arm.ints[0])+symbols(arm.ints[1])+
                (BoardPreferenceR24.OP.equals(arm.op)?1:0);
    }
    static double loss(double[] p,double[] q,int[] y){
        double sum=0.;
        int seen=0;
        for(int r=0;r<K;r++){
            int value=y[r]-1;
            check(value>=0&&value<K&&(seen&(1<<value))==0,"BOARD_MOLECULE_PERMUTATION");
            seen|=1<<value;
            double mass=0.;
            for(int v=0;v<K;v++){
                int at=r*K+v;
                double x=q==null?p[at]:.5*(p[at]+q[at]);
                check(x>=0.&&x<=1.00000000001,"BOARD_MOLECULE_PROBABILITY");
                mass+=x;double e=x-(v==value?1.:0.);
                sum+=e*e;
            }
            check(StrictMath.abs(mass-1.)<1e-8,"BOARD_MOLECULE_MASS");
        }
        return sum/(2*K);
    }
    static Map<String,Object> measure(MoleculeProofR24 proof,EvalContextR27 c){
        int from=c.split.selectFrom,to=c.split.selectTo;
        check(c.labels==c.data.draws&&from<to&&to==ReplayEvaluatorR27.allowedRowsR24(to),"BOARD_MOLECULE_FENCE");
        var policy=proof.combined;
        long bytes=BoardFieldR24.bytes(policy.ast,c.data,to)+2048L*(to-from)+(512L<<10);
        var grant=c.cache.memoryBudgetR31().tryAcquire(ABI,MemoryBudgetR31.Kind.RESEARCH,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);
        try(var lease=grant.lease){
            var stream=new BoardFieldR24.Stream(policy.ast,c.data,c.cache);
            var left=stream.fusion.a;var right=stream.fusion.b;
            var synergy=MoleculeProofR24.window(c);
            var overA=MoleculeProofR24.window(c);var overB=MoleculeProofR24.window(c);
            var equalMix=MoleculeProofR24.window(c);
            int n=0,same=0,different=0,unresolved=0;
            double[] sums=new double[4];
            int[] picked=new int[K],byA=new int[K],byB=new int[K];
            for(int t=0;t<to;t++){
                if((t&3)==0)CooperativeContinuationR26.poll();
                var ticket=stream.advance(c.labels,t,t+1<to);
                if(ticket==null||t<from||!c.data.causal.label(t)||c.data.causal.placeholder(t))continue;
                // The same parent matrices used to predict are the ablations.
                // Selection/timing changes actions only, never these marginals.
                if(stream.chosen>=0)picked[stream.chosen]++;
                if(left.chosen>=0)byA[left.chosen]++;
                if(right.chosen>=0)byB[right.chosen]++;
                if(left.chosen<0||right.chosen<0)unresolved++;
                else if(left.chosen==right.chosen)same++;
                else different++;
                int[] truth=c.labels[t];
                double la=loss(left.p,null,truth),lb=loss(right.p,null,truth);
                double ab=loss(stream.p,null,truth),eq=loss(left.p,right.p,truth),uniform=.45;
                long ord=c.data.ordinals[t];
                synergy.add(ord,.5+(la+lb-ab-uniform)/4,.5);
                overA.add(ord,la,ab);overB.add(ord,lb,ab);equalMix.add(ord,eq,ab);
                sums[0]+=uniform;sums[1]+=la;sums[2]+=lb;sums[3]+=ab;n++;
            }
            if(!stream.current()||!left.current()||!right.current())
                throw new java.util.concurrent.CancellationException("BOARD_MOLECULE_MODEL_CHANGED");
            var gains=new ResearchGainR30R1[]{synergy,overA,overB,overA,overB,equalMix};
            Map<String,Object> row=proof.finish(c,gains,sums,n,Arrays.asList(1.,1.,1.,1.,1.));
            row.put("basis",BASIS);row.put("sitesA",byA);row.put("sitesB",byB);row.put("sitesAB",picked);
            row.put("sameSite",same);row.put("differentSite",different);row.put("noUniquePair",unresolved);
            row.put("details","十位共同评分，每期只计一次 · 双亲同位 "+same+" · 异位 "+different+
                    " · 未同时选位 "+unresolved+" · 对等权组合下界 "+MoleculeProofR24.bound(row,"overEqual")+
                    "\n"+row.get("details"));
            return row;
        }
    }
}
