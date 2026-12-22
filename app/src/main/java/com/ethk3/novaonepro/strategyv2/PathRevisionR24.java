package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PathInductionR24.Parent;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24.*;

/** Only the previous failure category crosses the generation boundary
 * here. Every moment, pivot and rule is reconstructed from TRAIN. */
final class PathRevisionR24 {
    static final String KEY="pathRevision",CLOCK="newCalendar";
    static final class Moment {
        final int[] left=new int[CELLS],right=new int[CELLS];
        int n;
    }
    // Predict relative to the output of a previous permutation rather
    // than memorising any digit. L=Y X', R=X' Y are bijections. Two
    // disjoint bands must agree after removing uniform and identity.
    static double cross(int[] a,int an,int[] b,int bn){
        if(an<24||bn<24)return Double.NEGATIVE_INFINITY;
        double product=0.,l=0.,r=0.;
        for(int j=0;j<CELLS;j++)product+=(double)a[j]*b[j];
        for(int i=0;i<K;i++){l+=a[i*K+i];r+=b[i*K+i];}
        return (product-(double)an*bn-(l-an)*(r-bn)/(K-1))/StrictMath.sqrt((double)an*bn);
    }
    private static void observe(Moment m,PathArchiveR24 d,int t,int ref,boolean backwards){
        byte[] x=backwards?d.reverse:d.forward;
        byte[] ix=backwards?d.forward:d.reverse;
        int a=t*K,b=ref*K;
        // Left maps the actual origin back through the inverse input.
        // Right maps the input origin to the actual one.
        for(int j=0;j<K;j++){
            int y=d.forward[a+j];
            m.left[j*K+ix[b+y]]++;m.right[x[b+j]*K+y]++;
        }
        m.n++;
    }
    static int pivot(PathArchiveR24 d,int previous,int generation,int phase,long cutoff,boolean recent){
        int old=d.lower(recent?360:8000),middle=d.lower(recent?100:1000);
        if(!recent&&middle-old<48)middle=d.lower(360);
        if(middle-old<24||d.n-middle<24)return 0;
        int winner=0;double best=0.;
        for(int k=0;k<12;k++){
            int letter=k<6?k+1:7+Math.floorMod(6*(generation%5)+k-6+phase*3,29);
            if(letter==(previous&MASK))continue;
            int width=lag(letter);
            for(int side=0;side<2;side++){
                Moment former=new Moment(),current=new Moment();
                for(int t=old;t<d.n;t++){
                    if((t&127)==0)CooperativeContinuationR26.poll();
                    if(!d.witness(t,cutoff)||!d.visible(t,t-width))continue;
                    observe(t<middle?former:current,d,t,t-width,side!=0);
                }
                double l=cross(former.left,former.n,current.left,current.n);
                double r=cross(former.right,former.n,current.right,current.n);
                double value=Math.max(l,r);
                if(value>best){best=value;winner=letter|(side<<6);}
            }
        }
        return winner;
    }
    static int redirect(PathArchiveR24 d,Parent prior,int gen,int phase,long cutoff){
        int retained=prior.b&127;
        boolean recent="REVERSAL".equals(prior.diagnosis);
        if(!recent&&!"RANK".equals(prior.diagnosis))return retained;
        int p=pivot(d,retained,gen,phase,cutoff,recent);
        if(p==0)return retained;
        return recent?push(p,retained):push(push(p,retained),p^64);
    }
    static long clockWork(int end){
        return (PathMarketR24.ROUTED_WORK+WindowContestR24.WORK+WindowAdmissionR24.WORK+ChoiceGeometryR24.MAX_WORK+InvariantRuleR24.WORK+4096L)*end;
    }
    static PolicySpecR27 parentClock(PolicySpecR27 s){
        return new PolicySpecR27(s.ast,s.position,PolicySpecR27.Rule.SCORE_QUANTILE,0,.30,
                s.temperature,s.fitTemperature,s.lr,s.forget,s.meta);
    }
    // Fitness in SELECT tells us what to investigate, never the answer.
    // Learn a new executable predicate in a TRAIN prefix. It must beat
    // the original clock in EACH of the remaining three disjoint parts.
    static PolicySpecR27 clock(EvalContextR27 c,PolicySpecR27 base,Map<String,Object> claim){
        var record=new LinkedHashMap<String,Object>();
        claim.put(CLOCK,record);
        record.put("original",base.policyHash());record.put("formal",false);
        var v=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        if(v==null){record.put("state","NO_PREFIX");return base;}
        need(v[4]==c.split.trainTo&&v[0]>=c.split.trainFrom);
        record.put("cuts",Arrays.asList(v[0],v[1],v[2],v[3],v[4]));
        record.put("continuous",v[5]);
        // Fit sees only the formation prefix. The later evaluation owns
        // a different trace, after training rows and tree search are gone.
        PolicySpecR27 trial;
        try(var held=lease(c,(768L<<10)+InvariantRuleR24.BYTES+1920L*v[1]+SetMotionR24.bytes(v[1]))){
            var fit=ReplayEvaluatorR27.ruleTrainR24(base,c,base.temperature,v[1]);
            var rows=RuleInductionR24.examples(c.data,fit,v[0],v[1]);
            var logic=InvariantRuleR24.learn(rows,0,record);
            if(logic==null){record.put("state","NO_SUPPORTED_RULE");return base;}
            int selected=0;
            for(var row:rows)if(logic.choose(row.inputs,row.act))selected++;
            if(selected==0||selected==rows.size()){record.put("state","NO_VARIATION");return base;}
            var m=base.meta;
            var meta=new PolicySpecR27.Meta(m.idea,m.operator,m.parents,m.generation,m.seed,
                    m.reason+" · 由训练前段推导出手条件，后三段分别复核");
            trial=base.withProgram(logic,selected/(double)rows.size(),meta);
            if(!BirthGateR27.candidateContract(trial).ok){record.put("state","INVALID");return base;}
        }
        // Materialize the score buffer BEFORE allocating fold scratch.
        // The scorer closes its matrix state before this lease starts.
        try(var replay=new ReplayEvaluatorR27.RulePassR24(c,base,base.temperature,true);
                var held=lease(c,(768L<<10)+1920L*v[4]+SetMotionR24.bytes(v[4]))){
            var folds=new ArrayList<Object>();boolean qualifies=true;
            var reference=replay.apply(base);var child=replay.apply(trial);
            for(int i=1;i<4;i++){
                var f=new RuleInductionR24.Fold(c.data,reference,child,v[i],v[i+1]);
                qualifies&=supported(f);folds.add(f.report());
            }
            record.put("folds",folds);
            record.put("state",qualifies?"REBUILT":"DID_NOT_REPLICATE");
            return qualifies?trial:base;
        }
    }
    static boolean supported(RuleInductionR24.Fold f){
        return f.stronger()&&PathPairR24.net(f.actions,f.wins)>PathPairR24.net(f.oldActions,f.oldWins)&&
                100*(f.wins-f.oldWins)>=WinEnvelopeR24.MIN*(f.actions-f.oldActions);
    }
    static boolean confirm(EvalContextR27 c,PolicySpecR27 s,ReplayEvaluatorR27.Trace ref,Map<String,Object> out){
        if(s.program==null)return true;
        PolicySpecR27 original=parentClock(s);
        var simple=control(c,original,PathMarketR24.Cut.FULL,null);
        PathPairR24.mask(c.data,c.split.selectFrom,c.split.selectTo,simple);
        var test=new RuleInductionR24.Fold(c.data,simple,ref,c.split.selectFrom,c.split.selectTo);
        out.put("clockControl",Arrays.asList(original.policyHash(),test.report(),supported(test)));
        return supported(test);
    }
    static void show(StringBuilder out,Map<String,Object> claim,PolicySpecR27 s,int end){
        String correction=String.valueOf(claim.get(KEY));
        switch(correction){
            case "TIMING":out.append("，时机复训");break;
            case "RANK":out.append("，重新拟合位置关系");break;
            case "REVERSAL":out.append("，近期反转后重建");break;
            case "INSUFFICIENT":case "MIXED":case "BOTH_SEGMENTS":case "NONE":break;
            default:throw new IllegalStateException("R24_PATH_DIAGNOSIS");
        }
        if(!claim.containsKey(CLOCK)){need(s.program==null);return;}
        var record=row(claim.get(CLOCK));
        need("TIMING".equals(correction)&&Boolean.FALSE.equals(record.get("formal"))
                &&parentClock(s).policyHash().equals(record.get("original")));
        if(record.containsKey("cuts")){
            var cuts=PathReceiptR24.list(record.get("cuts"),5);
            int p=-1;
            for(Object value:cuts){int t=number(value);need(t>p);p=t;}
            int support=number(record.get("continuous"));
            need(p==end&&support>=384&&support<=p-number(cuts.get(0)));
        }
        InvariantRuleR24.describe(out,record);
        String status=String.valueOf(record.get("state"));
        if(s.program==null){
            need(Arrays.asList("NO_PREFIX","NO_SUPPORTED_RULE","NO_VARIATION","INVALID","DID_NOT_REPLICATE").contains(status));
            out.append("，新时机缺少一致支持，沿用原规则");return;
        }
        need("REBUILT".equals(status)&&digest(record.get("code")).equals(digest(s.program.code())));
        var parts=PathReceiptR24.list(record.get("folds"),3);
        for(var part:parts)need(Boolean.TRUE.equals(PathReceiptR24.list(part,8).get(7)));
        out.append("，重建规则通过三个训练分段，另与原规则对照");
    }
    private PathRevisionR24(){}
}
