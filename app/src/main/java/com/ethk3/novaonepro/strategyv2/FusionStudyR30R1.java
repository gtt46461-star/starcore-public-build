package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Paired forecasts on the original SELECT calendar, including periods with no action. */
public final class FusionStudyR30R1 {
    private FusionStudyR30R1(){}

    public static double loss(double[] p,int actual){
        if(p==null||p.length!=10||actual<1||actual>10)return Double.NaN;
        double sum=0,loss=0;
        for(int i=0;i<10;i++){
            if(!Double.isFinite(p[i])||p[i]<0)return Double.NaN;
            sum+=p[i];
            double error=p[i]-(i==actual-1?1:0);
            loss+=.5*error*error;
        }
        return Math.abs(sum-1)<1e-8?loss:Double.NaN;
    }

    public static final class Pair {
        public final int n,bothMiss,eitherMiss,leftOnlyHit,rightOnlyHit;
        public final long expected;
        public final double residualCorrelation;
        private final int[] actionCounts;
        final double meanJS;
        final static int BOTH_ACT=0,LEFT_ACT=1,RIGHT_ACT=2,BOTH_PASS=3,JOINT_FAILED=4,
                RESCUED_BY_LEFT=5,RESCUED_BY_RIGHT=6,OBSERVED=7;
        Pair(int n,long expected,int both,int either,int leftOnly,int rightOnly,double correlation){
            this(n,expected,both,either,leftOnly,rightOnly,correlation,null,0);
        }
        private Pair(int n,long expected,int both,int either,int leftOnly,int rightOnly,double correlation,int[] actions,double meanJS){
            this.meanJS=meanJS;
            actionCounts=actions;
            this.n=n;this.expected=expected;bothMiss=both;eitherMiss=either;
            leftOnlyHit=leftOnly;rightOnlyHit=rightOnly;residualCorrelation=correlation;
        }
        public boolean complementary(){
            return n>=200&&n==expected&&leftOnlyHit>0&&rightOnlyHit>0
                &&Double.isFinite(residualCorrelation)&&Math.abs(residualCorrelation)<FusionOpsR27.MAX_CORRELATION;
        }
        public Map<String,Object> json(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("calendarIssues",n);m.put("expectedCalendarIssues",expected);m.put("missingCalendarIssues",expected-n);
            m.put("residualCorrelation",Double.isFinite(residualCorrelation)?residualCorrelation:null);
            m.put("bothMiss",bothMiss);m.put("eitherMiss",eitherMiss);
            m.put("leftOnlyHit",leftOnlyHit);m.put("rightOnlyHit",rightOnlyHit);
            m.put("commonFailureRate",eitherMiss==0?null:bothMiss/(double)eitherMiss);
            m.put("complementaryResearchOnly",complementary());
            m.put("residualUnit","K3_HIT_PROBABILITY_MINUS_HIT_ON_MATCHED_FORECASTS");
            if(actionCounts!=null){
                m.put("resultRows",actionCounts[OBSERVED]);
                m.put("absentResultIssues",expected-actionCounts[OBSERVED]);
                m.put("unavailableForecastRows",actionCounts[OBSERVED]-n);
                m.put("bothAct",actionCounts[BOTH_ACT]);m.put("leftOnlyAct",actionCounts[LEFT_ACT]);
                m.put("rightOnlyAct",actionCounts[RIGHT_ACT]);m.put("bothPass",actionCounts[BOTH_PASS]);
                m.put("bothActFailed",actionCounts[JOINT_FAILED]);m.put("rescuedByLeft",actionCounts[RESCUED_BY_LEFT]);
                m.put("rescuedByRight",actionCounts[RESCUED_BY_RIGHT]);
            }
            return m;
        }
    }

    public static Pair pair(PolicySpecR27 left,PolicySpecR27 right,EvalContextR27 context){
        requireTarget(left,right,context);
        return reduce(left,right,context,trace(left,context),trace(right,context),false);
    }
    static Pair pair(PolicySpecR27 left,PolicySpecR27 right,EvalContextR27 context,
                     ReplayEvaluatorR27.Trace x,ReplayEvaluatorR27.Trace y){
        requireTarget(left,right,context);
        if(x.position!=left.position||y.position!=right.position||x.from!=context.split.trainFrom
                ||y.from!=x.from||x.to!=context.split.selectTo||y.to!=x.to)
            throw new IllegalArgumentException("FUSION_TRACE_SCOPE");
        return reduce(left,right,context,x,y,true);
    }
    private static Pair reduce(PolicySpecR27 left,PolicySpecR27 right,EvalContextR27 context,
                               ReplayEvaluatorR27.Trace x,ReplayEvaluatorR27.Trace y,boolean measureJS){
        double divergence=0;
        double dot=0,xx=0,yy=0,sx=0,sy=0;
        int paired=0,both=0,either=0,leftOnly=0,rightOnly=0;
        int[] actions=new int[8];
        actions[Pair.OBSERVED]=context.split.selectTo-context.split.selectFrom;
        long expected=context.split.selectFrom<context.split.selectTo
            ?context.data.ordinals[context.split.selectTo-1]-context.data.ordinals[context.split.selectFrom]+1:0;
        for(int row=context.split.selectFrom;row<context.split.selectTo;row++){
            if((row&31)==0)CooperativeContinuationR26.poll();
            double[] p=x.probabilityRows[row],q=y.probabilityRows[row];
            if(x.skipped[row]||y.skipped[row]||p==null||q==null)continue;
            if(!Double.isFinite(realized(x,context,row))||!Double.isFinite(realized(y,context,row)))continue;
            double u=x.pHit[row]-x.hit[row],v=y.pHit[row]-y.hit[row];
            if(measureJS){
                // Exactly the same availability mask as the residual and
                // joint action counts, including valid paired abstentions.
                double js=0;
                for(int k=0;k<10;k++){
                    double a=p[k],b=q[k],mid=(a+b)/2;
                    if(a>0)js+=.5*a*Math.log(a/mid);
                    if(b>0)js+=.5*b*Math.log(b/mid);
                }
                divergence+=js;
            }
            paired++;
            dot+=u*v;xx+=u*u;yy+=v*v;sx+=u;sy+=v;
            boolean leftMiss=x.hit[row]==0,rightMiss=y.hit[row]==0;
            if(x.act[row]&&y.act[row]){
                actions[Pair.BOTH_ACT]++;
                if(leftMiss&&rightMiss)actions[Pair.JOINT_FAILED]++;
                if(!leftMiss&&rightMiss)actions[Pair.RESCUED_BY_LEFT]++;
                if(leftMiss&&!rightMiss)actions[Pair.RESCUED_BY_RIGHT]++;
            }else if(x.act[row])actions[Pair.LEFT_ACT]++;
            else if(y.act[row])actions[Pair.RIGHT_ACT]++;
            else actions[Pair.BOTH_PASS]++;
            if(leftMiss&&rightMiss)both++;
            if(leftMiss||rightMiss)either++;
            if(!leftMiss&&rightMiss)leftOnly++;
            if(leftMiss&&!rightMiss)rightOnly++;
        }
        double correlation=Double.NaN;
        if(paired>0){
            double vx=xx-sx*sx/paired,vy=yy-sy*sy/paired;
            if(left.policyHash().equals(right.policyHash()))correlation=1;
            else if(vx>0&&vy>0)correlation=Math.max(-1,Math.min(1,(dot-sx*sy/paired)/Math.sqrt(vx*vy)));
        }
        return new Pair(paired,expected,both,either,leftOnly,rightOnly,correlation,actions,paired==0?0:divergence/paired);
    }

    static Map<String,Object> componentAblationR341(PolicySpecR27 full,PolicySpecR27 reduced,EvalContextR27 context){
        return removal(full,reduced,context,false);
    }
    static Map<String,Object> refitRemoval(PolicySpecR27 full,PolicySpecR27 reduced,EvalContextR27 context){
        return removal(full,reduced,context,true);
    }
    private static Map<String,Object> removal(PolicySpecR27 full,PolicySpecR27 reduced,EvalContextR27 context,boolean refit){
        requireTarget(full,reduced,context);
        double temperature=context.temperature(full);
        double other=refit?context.temperature(reduced):temperature;
        ReplayEvaluatorR27.Trace observed=ReplayEvaluatorR27.selectTraceWithProbabilities(full,context,temperature);
        ReplayEvaluatorR27.Trace counter=ReplayEvaluatorR27.selectTraceWithProbabilities(reduced,context,other);
        int shared=0,selectionChanges=0,actionChanges=0;
        String first=null;
        StringBuilder measurements=new StringBuilder("R341_FUSION_COMPONENT_REMOVAL|"+context.data.datasetHash);
        for(int row=context.split.selectFrom;row<context.split.selectTo;row++){
            if((row&31)==0)CooperativeContinuationR26.poll();
            if(observed.skipped[row]||counter.skipped[row])continue;
            shared++;
            int a=0,b=0;
            for(int digit=0;digit<3;digit++){
                a|=1<<observed.k3[row*3+digit];
                b|=1<<counter.k3[row*3+digit];
            }
            boolean dynamic=full.position==BoardProgramR24.DOMAIN;
            boolean changed=(a!=b||dynamic&&observed.at(row)!=counter.at(row))&&(observed.act[row]||counter.act[row]);
            if(observed.act[row]!=counter.act[row])actionChanges++;
            if(changed){selectionChanges++;if(first==null)first=context.data.issues[row];}
            if(dynamic)measurements.append("/slot=").append(observed.at(row)).append(',').append(counter.at(row));
            measurements.append('|').append(context.data.ordinals[row]).append(':').append(a).append(':').append(b)
                    .append(':').append(observed.act[row]).append(':').append(counter.act[row]);
        }
        Map<String,Object> evidence=new LinkedHashMap<>();
        if(refit){
            evidence.put("refitTemperature",other);
            evidence.put("refitRole",SplitR27.TRAIN);
        }
        evidence.put("remainingExecutable",reduced.policyHash());evidence.put("temperature",temperature);
        evidence.put("sameValidOpportunities",shared);evidence.put("selectionChanges",selectionChanges);
        evidence.put("actionChanges",actionChanges);evidence.put("firstChangedIssue",first);
        evidence.put("orderedK3AndActionHash",StatsR27.sha256(measurements.toString()));
        return evidence;
    }

    private static void requireTarget(PolicySpecR27 a,PolicySpecR27 b,EvalContextR27 c){
        if(!BoardProgramR24.contract(a)||!BoardProgramR24.contract(b))throw new IllegalArgumentException("FUSION_FORECAST_SCOPE");
        if(a.position!=b.position)throw new IllegalArgumentException("FUSION_DIFFERENT_TARGET");
        if(c.labels!=c.data.draws)throw new IllegalArgumentException("FUSION_ORIGINAL_SELECT_ONLY");
    }
    // Both participants must forecast the same calendar issue. The target
    // of an adaptive policy is the site it committed before that draw. Never
    // score the challenger against the incumbent's label or a post-hoc site.
    static double realized(ReplayEvaluatorR27.Trace tr,EvalContextR27 c,int row){
        double[] p=tr.probabilityRows[row];
        if(tr.skipped[row]||p==null)return Double.NaN;
        return loss(p,c.data.draws[row][tr.at(row)-1]);
    }
    static ReplayEvaluatorR27.Trace trace(PolicySpecR27 p,EvalContextR27 c){
        return ReplayEvaluatorR27.selectTraceWithProbabilities(p,c,c.temperature(p));
    }
    private static ResearchGainR30R1 gainWindow(EvalContextR27 c){
        return new ResearchGainR30R1(c.data.ordinals[c.split.selectFrom],
            c.data.ordinals[c.split.selectTo-1],64,4,200);
    }
    public static ResearchGainR30R1 gain(PolicySpecR27 base,PolicySpecR27 child,EvalContextR27 c){
        requireTarget(base,child,c);
        ResearchGainR30R1 result=gainWindow(c);
        ReplayEvaluatorR27.Trace a=trace(base,c),b=trace(child,c);
        for(int row=c.split.selectFrom;row<c.split.selectTo;row++){
            double x=realized(a,c,row),y=realized(b,c,row);
            if(Double.isFinite(x)&&Double.isFinite(y))result.add(c.data.ordinals[row],x,y);
        }
        return result;
    }
    public static boolean improvesEveryParent(List<PolicySpecR27> parents,PolicySpecR27 child,EvalContextR27 c){
        return comparison(parents,child,c)!=null;
    }
    /** Use the same complete blocks for every parent and the unweighted probability control. */
    static Map<String,Object> comparison(List<PolicySpecR27> parents,PolicySpecR27 child,EvalContextR27 c){
        if(parents.size()<2||c.split.selectTo<=c.split.selectFrom)return null;
        List<ReplayEvaluatorR27.Trace> inputs=new ArrayList<>();
        ResearchGainR30R1[] comparisons=new ResearchGainR30R1[parents.size()+1];
        for(int i=0;i<parents.size();i++){
            requireTarget(parents.get(i),child,c);
            inputs.add(trace(parents.get(i),c));
            comparisons[i]=gainWindow(c);
        }
        comparisons[parents.size()]=gainWindow(c);
        ReplayEvaluatorR27.Trace candidate=trace(child,c);
        double[] average=new double[10],parentLoss=new double[parents.size()];
        for(int row=c.split.selectFrom;row<c.split.selectTo;row++){
            if((row&31)==0)CooperativeContinuationR26.poll();
            double childLoss=realized(candidate,c,row);
            if(!Double.isFinite(childLoss))continue;
            int site=candidate.at(row);
            int actual=c.data.draws[row][site-1];
            java.util.Arrays.fill(average,0);
            boolean complete=true;
            for(int i=0;i<inputs.size();i++){
                // A pointwise probability ensemble is defined only when
                // every distribution describes exactly the same event.
                var trace=inputs.get(i);
                double[] p=trace.probabilityRows[row];
                if(p==null||trace.skipped[row]||trace.at(row)!=site){complete=false;break;}
                parentLoss[i]=loss(p,actual);
                if(!Double.isFinite(parentLoss[i])){complete=false;break;}
                for(int digit=0;digit<10;digit++)average[digit]+=p[digit]/inputs.size();
            }
            if(!complete)continue;
            for(int i=0;i<parentLoss.length;i++)comparisons[i].add(c.data.ordinals[row],parentLoss[i],childLoss);
            comparisons[parentLoss.length].add(c.data.ordinals[row],loss(average,actual),childLoss);
        }
        Map<String,Object> evidence=new LinkedHashMap<>();
        for(int i=0;i<comparisons.length;i++){
            ResearchGainR30R1.Estimate estimate=comparisons[i].estimate();
            if(!estimate.supported()||estimate.missingIssues!=0||estimate.incompleteFullBlocks!=0||estimate.lower95<=0)return null;
            evidence.put(i<parents.size()?parents.get(i).policyHash():"equalProbabilityAverage",
                java.util.Arrays.asList(estimate.evaluatedIssues,estimate.meanBlockGain,estimate.lower95,estimate.analysisContractHash));
        }
        Map<String,Object> controls=new LinkedHashMap<>();
        for(int i=0;i<parents.size();i++)controls.put(parents.get(i).policyHash(),inputs.get(i).temperature);
        evidence.put("frozenParentTemperatures",controls);evidence.put("candidateTemperature",candidate.temperature);
        evidence.put("trainingThrough",c.data.ordinals[c.split.trainTo-1]);
        evidence.put("sourceDataset",c.data.datasetHash);evidence.put("targetPosition",child.position);
        evidence.put("candidateProgram",child.policyHash());evidence.put("candidateNodes",child.ast.size());
        evidence.put("completeBlocks",comparisons[0].estimate().completeBlocks);
        evidence.put("independentQualification",false);
        return evidence;
    }
}
