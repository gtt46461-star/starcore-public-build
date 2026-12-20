package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/**
 * One open research slot. Learn a correction to an actual concurrent
 * proposal on the early part of TRAIN. A score test searches across all
 * pairs of different prior lags, at all source positions. The parent and
 * the derived program still need separate admissions, replay and promotion.
 */
final class ResidualGrowthR24 {
    static final String KEY="residualGrowthR24", OP="R24_RESIDUAL_PROJECTION";
    private static final int MAX_ROWS=480, MIN_ROWS=128;
    static final int PAIRS=300, SHAPES=4;
    static final String ABI="R24_CATEGORICAL_RESIDUAL_3";
    private static final String[] JOIN={"sub","max","mul","abs"};
    private ResidualGrowthR24(){}

    // x is a sparse ten-way feature. The null logit is the standardized
    // parent score. Sum (x_truth - E_p x) and Var_p x for its score test.
    // With two distinct lags, the previous values can coincide. In that
    // case the mass must not be counted twice.
    static final class Statistic {
        int active;
        double gradient,information;
        void add(double actual,double mean,double second){
            active++;
            gradient+=actual-mean;
            information+=Math.max(0,second-mean*mean);
        }
        double strength(){
            return active<16||information<=1e-9?0:gradient*gradient/(information+1);
        }
    }
    static void observe(Statistic[] cells,int k,int a,int b,int actual,double[] p){
        double x=a==actual?1:0,y=b==actual?1:0,pa=p[a],pb=p[b];
        if(a==b){
            cells[k+1].add(x,pa,pa);       // union, one occupied number
            cells[k+2].add(x,pa,pa);       // collision
        }else{
            cells[k].add(x-y,pa-pb,pa+pb); // directed contrast
            cells[k+1].add(x+y,pa+pb,pa+pb);
            cells[k+3].add(x+y,pa+pb,pa+pb); // symmetric difference
        }
    }
    static void scan(Statistic[] cells,int[][] draws,int t,int target,double[] p){
        int k=0;
        for(int u=1;u<3;u++)for(int v=u+1;v<=3;v++){
            int[] x=draws[t-u],y=draws[t-v];
            for(int i=0;i<10;i++)for(int j=0;j<10;j++){
                observe(cells,k,x[i]-1,y[j]-1,target,p);k+=SHAPES;
            }
        }
    }
    static Node expression(int index){
        int n=index/SHAPES,pair=n/100,left=pair==2?2:1,right=pair==0?2:3;
        Node a=leaf("cross",1+n/10%10,left),b=leaf("cross",1+n%10,right);
        return index%SHAPES==3?op("abs",op("sub",a,b)):op(JOIN[index%SHAPES],a,b);
    }
    static long cost(EvalContextR27 c){
        // Parent fit, both real tail executables, and the independent
        // generation-gate reconstruction. Charge once before any fitting.
        return RankRepairR24.cost(c.split.trainTo)+RecursiveResidualR24.charge(MAX_ROWS)+2L*(3L*c.split.trainTo*BirthGateR27.MAX_NODES+
                (long)MAX_ROWS*(16+PAIRS*(SHAPES+1)));
    }
    private static Node graph(PolicySpecR27 parent,int index,int sign){
        return op(sign>0?"add":"sub",op("zscore",parent.ast),op("zscore",expression(index)));
    }

    static PolicySpecR27 propose(EvalContextR27 c,PolicySpecR27 parent,int gen,int depth,
            CreationBudgetR31 budget,Map<String,Object> stats){
        return fit(c,parent,gen,depth,budget,stats,false);
    }
    private static PolicySpecR27 fit(EvalContextR27 c,PolicySpecR27 parent,int gen,int depth,
            CreationBudgetR31 budget,Map<String,Object> stats,boolean reconstruct){
        if(c.labels!=c.data.draws||c.split.trainSize()<MIN_ROWS||c.split.selectSize()<200||
                parent==null||parent.meta==null||!"R24_STREAM".equals(parent.meta.operator)
                ||parent.meta.generation!=gen||!parent.meta.parents.isEmpty()||depth<4
                ||parent.ast.depth()+2>depth||!BirthGateR27.candidateContract(parent).ok)return null;
        Map<String,Object> m=new LinkedHashMap<>();
        stats.put(KEY,m);
        int end=c.split.trainTo,start=Math.max(c.split.trainFrom,end-MAX_ROWS),cut=end-(end-start)/4;
        m.put("version",ABI);m.put("generation",gen);m.put("dataset",c.data.datasetHash);
        m.put("from",start);m.put("cut",cut);m.put("to",end);m.put("parent",parent.policyHash());
        m.put("scope","EXPLORATORY_TRAIN_ONLY");m.put("formal",false);m.put("reservedCost",cost(c));
        Object prior=stats.get(ResidualFeedbackR24.PREVIOUS);
        int avoid=ResidualFeedbackR24.avoid(prior,c,gen);
        m.put("consumedFeedback",prior==null?null:((Map<?,?>)prior).get("digest"));
        m.put("excludedRelations",avoid);
        if(reconstruct?budget.spentThisGeneration()<cost(c):!budget.reserveComparisonR24(parent.meta.idea,cost(c))){m.put("state","BUDGET_WAIT");return null;}
        Statistic[] cells=new Statistic[PAIRS*SHAPES];
        for(int i=0;i<cells.length;i++)cells[i]=new Statistic();
        RecursiveResidualR24 recursive=new RecursiveResidualR24(c.data,parent,start,cut,depth,avoid);
        int seen=0;
        double[] z=new double[10],p=new double[10];
        try(ScopedScoresR31 scores=c.borrowScoresR24(parent,end)){
            for(int t=start;t<cut;t++){
                if((t&7)==0)CooperativeContinuationR26.poll();
                if(!c.data.causal.consecutive(t,3)||!RankRepairR24.known(c.data,t,cut)
                        ||!ReplayEvaluatorR27.standardizeScopedR31(scores,t,z))continue;
                ReplayEvaluatorR27.softmax(z,1,null,p);
                int target=c.labels[t][parent.position-1]-1;
                scan(cells,c.data.draws,t,target,p);
                recursive.add(t,target,z);
                seen++;
            }
        }
        m.put("fitRows",seen);m.put("searched",cells.length);
        if(seen<80){m.put("state","INSUFFICIENT_CAUSAL_SUPPORT");return null;}
        int winner=-1,eligible=0;
        double best=0;
        for(int i=0;i<cells.length;i++){
            double score=cells[i].strength();
            if(score<=0)continue;
            if((avoid&(1<<(i%SHAPES)))!=0||(depth<5&&i%SHAPES==3))continue;
            eligible++;
            if(score>best){winner=i;best=score;}
        }
        m.put("eligible",eligible);
        if(winner<0){m.put("state","NO_VARIABLE_RESIDUAL");return null;}
        Statistic s=cells[winner];
        int sign=s.gradient>0?1:-1;
        Node model=graph(parent,winner,sign);
        RecursiveResidualR24.Step chosen=recursive.grow(m);
        if(chosen!=null){
            m.put("singleStepIndex",winner);
            model=chosen.model;sign=chosen.sign;winner=chosen.index;
            s=chosen.cell;best=s.strength();
        }
        RankRepairR24.Candidate exchange=null;
        if(chosen==null){
            exchange=RankRepairR24.choose(c,parent,cut,depth,avoid,m);
            if(exchange!=null){
                m.put("singleStepIndex",winner);
                model=exchange.node;sign=exchange.sign;winner=exchange.index;
                s=exchange.statistic;best=s.strength();
            }
        }
        if(!BirthGateR27.fitsR24(model,depth)){m.put("state","PROGRAM_BUDGET");return null;}
        PolicySpecR27 derived=parent.withAst(model,IdeaFamilyR27.meta(parent.meta.idea,OP,gen,
                parent.meta.seed,(exchange!=null?"训练期两段比较前三名实际换号及连失后选择 "+model:
                        chosen==null?"从训练前段的预测残差学习跨期对照项 "+expression(winner):
                        "逐层重算条件误差并逐项剔除对照后得到 "+model)
                +"，仅供探索，须单独通过筛选和验证",parent.policyHash()));
        if(!BirthGateR27.candidateContract(derived).ok){m.put("state","INVALID_DERIVED_PROGRAM");return null;}
        m.put("winner",winner);m.put("sign",sign);m.put("support",s.active);
        m.put("gradient",s.gradient);m.put("information",s.information);m.put("score",best);
        m.put("child",derived.policyHash());m.put("feature",expression(winner).toString());
        // Probe the actual executable formulas on a later disjoint TRAIN tail.
        // Do not search again on that tail or turn an exploratory contrast into
        // evidence of confirmed gain. SELECT and confirmation remain separate.
        int common=0;
        double gain=0;
        try(ScopedScoresR31 a=c.borrowScoresR24(parent,end);
            ScopedScoresR31 b=c.borrowScoresR24(derived,end)){
            if(chosen!=null)recursive.verify(b);
            double[] w=new double[10],q=new double[10];
            for(int t=cut;t<end;t++){
                if((t&15)==0)CooperativeContinuationR26.poll();
                if(!c.data.causal.label(t)||!c.data.causal.consecutive(t,3)||
                        !ReplayEvaluatorR27.standardizeScopedR31(a,t,z)
                        ||!ReplayEvaluatorR27.standardizeScopedR31(b,t,w))continue;
                ReplayEvaluatorR27.softmax(z,1,null,p);ReplayEvaluatorR27.softmax(w,1,null,q);
                int y=c.labels[t][parent.position-1]-1;
                gain+=StrictMath.log(q[y]/p[y]);common++;
            }
        }
        if(exchange!=null)RankRepairR24.tail(c,parent,derived,cut,end,m);
        m.put("pairedRows",common);m.put("unitTemperatureLogGain",common>0?gain:null);
        if(common<24){m.put("state","NO_PAIRED_TAIL");return null;}
        m.put("state","PROPOSED");
        return derived;
    }

    /** Never resolve through a stale state field or an expert draft. Only a
     * parent admitted on this pass can support its matching derived policy. */
    static PolicySpecR27 admitted(Object receipt,Object prior,PolicySpecR27 child,
            List<EvolutionLoopR27.Pending> admitted,EvalContextR27 c,int gen,int depth,
            CreationBudgetR31 budget){
        if(!(receipt instanceof Map)||child.meta.parents.size()!=1)return null;
        Map<?,?> m=(Map<?,?>)receipt;
        String id=child.meta.parents.get(0);
        if(!"PROPOSED".equals(m.get("state"))||!id.equals(m.get("parent"))
                ||!child.policyHash().equals(m.get("child"))||!c.data.datasetHash.equals(m.get("dataset")))return null;
        for(EvolutionLoopR27.Pending p:admitted){
            if(!"BORN".equals(p.state)||p.spec==null||!id.equals(p.spec.policyHash()))continue;
            Map<String,Object> check=new LinkedHashMap<>();
            if(prior!=null)check.put(ResidualFeedbackR24.PREVIOUS,prior);
            PolicySpecR27 expected=fit(c,p.spec,gen,depth,budget,check,true);
            return expected!=null&&expected.fullJson().equals(child.fullJson())&&
                    JsonR27.write(m).equals(JsonR27.write(check.get(KEY)))?p.spec:null;
        }
        return null;
    }
}
