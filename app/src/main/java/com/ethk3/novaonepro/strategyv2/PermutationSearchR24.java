package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.PermutationLearnerR24.*;

/**
 * A small rotating share of the existing operator pool. Every round gives
 * one mechanism a guaranteed turn. A second seat can only be earned by a
 * paired improvement on exposed development outcomes. It expires on a
 * rejected, duplicate, deferred, unpaired or non-surviving trial.
 */
final class PermutationSearchR24 {
    static final String VERSION="R24_PERMUTATION_SEARCH_1",KEY="permutationSearchR24";
    static final String[] LAWS={ROUTE,RISK,SHARE,NET}, ISLANDS={"I05","I02","I06","I08"};
    static final String[] EXPLANATION={
        "按来源位置的上次迁移估计本期来源槽，再还原为号码概率",
        "按等待期及参照位分组，从再现风险估计单号码条件概率",
        "根据已揭晓结果的对数损失，在频率、位置迁移、再现风险和均匀模型之间切换",
        "以迁移为基线，用两层神经网络学习条件概率偏差"
    };
    static final String[] TRANSFORMS={"SOURCE","ROBUST_FLOOR","DISAGREEMENT","REGIME","COACTIVATION","SLOW_SURPRISE"};
    static final int COUNT=4;
    private final long[] examined=new long[COUNT];
    private final int[] shape=new int[COUNT];
    private final String[] prior=new String[COUNT];
    private long round;
    private int earned=-1;
    private List<Map<String,Object>> pending=new ArrayList<>();
    private static String sha(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static boolean validHash(Object x){return x instanceof String&&((String)x).matches("[a-f0-9]{64}");}
    private static long number(Object o){return ((Number)o).longValue();}
    private static void check(boolean v){if(!v)throw new IllegalStateException("R24_PERMUTATION_SEARCH_CORRUPT");}

    static PolicySpecR27 frequency(int position){
        return new PolicySpecR27(leaf("freq",position,32),position,PolicySpecR27.Rule.QUANTILE,0,.30,3,
                true,0,0,IdeaFamilyR27.meta("I01","CONTROL",0,1,"固定频率对照"));
    }
    static PolicySpecR27 frequencyFor(PolicySpecR27 p){
        PolicySpecR27 legacy=frequency(p.position);
        return ScoreCalendarR24.uses(p)?ScoreCalendarR24.register(legacy):legacy;
    }
    static PolicySpecR27 strict(int position){
        return SetIntersectionPolicyR30.spec(position,8,32,IdeaFamilyR27.meta("I14","CONTROL",0,1,"原严格交集"));
    }
    static PolicySpecR27 policy(int arm,int target,int source,int form,long serial,int generation){
        if(arm<0||arm>=COUNT||target==source||!pos(target)||!pos(source)||form<0||form>=TRANSFORMS.length)
            throw new IllegalArgumentException("R24_BAD_SEARCH_TERM");
        Node a=leaf(LAWS[arm],source);
        Node f=leaf("freq",target,32);
        Node ast;
        switch(form){
            case 0:ast=a;break;
            case 1:ast=op("min",op("zscore",a),op("zscore",f));break;
            case 2:ast=op("sub",op("zscore",a),op("zscore",leaf("crosscond",source)));break;
            case 3:ast=op("if",leaf("regime",32),constant(.1),a,f);break;
            case 4:ast=op("mul",a,leaf("trans1"));break;
            case 5:ast=op("sub",a,op("ema",.1,a));break;
            default:throw new AssertionError();
        }
        return new PolicySpecR27(ast,target,PolicySpecR27.Rule.QUANTILE,0,.30,3,true,0,0,
                IdeaFamilyR27.meta(ISLANDS[arm],"R24_STREAM",generation,serial,
                EXPLANATION[arm]+" · "+TRANSFORMS[form]+" · 同期无配对改善则停止追加探索"));
    }
    static int reference(int target,long count){return 1+(target+(int)(count/10%9))%10;}
    private PolicySpecR27 propose(EvalContextR27 c,int generation,int arm,boolean bonus,Set<String> known){
        long before=examined[arm];
        int form=shape[arm];
        boolean scoreClock=ScoreCalendarR24.delayedTrain(c);
        // Each cycle visits every ordered pair. If a collision is known at
        // birth, advance rather than rename it or change its threshold.
        int duplicates=0;
        while(duplicates<8){
            long serial=examined[arm]++;
            int target=1+(int)(serial%10);
            int source=reference(target,serial);
            PolicySpecR27 s=policy(arm,target,source,form,serial,generation);
            if(scoreClock)s=ScoreCalendarR24.register(s);
            if(!known.add(s.policyHash())){
                duplicates++;
                form=(form+1)%TRANSFORMS.length;
                continue;
            }
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("source",c.data.datasetHash);m.put("generation",generation);m.put("round",round);
            m.put("from",c.split.selectFrom);m.put("to",c.split.selectTo);m.put("arm",arm);
            m.put("target",target);m.put("anchor",source);m.put("law",LAWS[arm]);m.put("method",TRANSFORMS[form]);
            m.put("variant",form);m.put("policy",s.policyHash());m.put("island",s.meta.idea);
            m.put("input",s.ast.toString());m.put("hypothesis",EXPLANATION[arm]);
            m.put("operator",s.meta.operator);m.put("structure",FormulaIdentityR341.structure(s));
            m.put("hypothesisHash",sha(Arrays.asList(ABI,LAWS[arm],ISLANDS[arm])));
            m.put("predecessor",prior[arm]);m.put("bonus",bonus);m.put("cursor",serial);
            m.put("firstCursor",before);m.put("skippedKnown",duplicates);
            if(scoreClock)m.put("scoreClock",ScoreCalendarR24.KEY);
            m.put("frequency",frequencyFor(s).policyHash());m.put("strict",strict(target).policyHash());
            m.put("rule","DEV_ONLY_POSITIVE_UTILITY_MATCHED_ACTS_AND_LOGLOSS_STABILITY");
            m.put("plan",sha(m));
            pending.add(m);
            return s;
        }
        shape[arm]=(form+1)%TRANSFORMS.length;
        return null;
    }
    List<PolicySpecR27> reserve(EvalContextR27 c,int generation,int remaining,Collection<String> used){
        List<PolicySpecR27> list=new ArrayList<>();
        if(c.labels!=c.data.draws||remaining<4||c.split.selectSize()<200||c.split.trainSize()<128)return list;
        check(pending.isEmpty());
        Set<String> taken=new HashSet<>(used);
        int arm=(int)(round%COUNT);
        PolicySpecR27 first=propose(c,generation,arm,false,taken);
        if(first!=null)list.add(first);
        if(earned>=0&&earned!=arm&&remaining>5){
            PolicySpecR27 second=propose(c,generation,earned,true,taken);
            if(second!=null)list.add(second);
        }
        earned=-1;round++;
        return list;
    }

    boolean tracks(PolicySpecR27 spec){
        if(spec==null||spec.meta==null||!"R24_STREAM".equals(spec.meta.operator))return false;
        for(Map<String,Object> m:pending)if(spec.policyHash().equals(m.get("policy")))return true;
        return false;
    }
    void discardUnfinished(){
        if(!pending.isEmpty()){
            for(Map<String,Object> m:pending){
                int arm=(int)number(m.get("arm"));
                shape[arm]=((int)number(m.get("variant"))+1)%TRANSFORMS.length;
            }
            pending.clear();
            earned=-1;
        }
    }
    static ReplayEvaluatorR27.Trace control(PolicySpecR27 s,EvalContextR27 c,EvolutionEvaluationR24 evaluations){
        java.util.function.Supplier<EvolutionLoopR27.ReplayResultR31> evaluate=()->{
            double tau=c.temperature(s);
            return new EvolutionLoopR27.ReplayResultR31(tau,c.selectTrace(s,tau),0);
        };
        return (evaluations==null?evaluate.get():evaluations.replay(s,evaluate)).trace;
    }
    private EvolutionLoopR27.Pending child(List<EvolutionLoopR27.Pending> proposals,Map<String,Object> m){
        for(EvolutionLoopR27.Pending p:proposals)
            if(tracks(p.spec)&&p.spec.policyHash().equals(m.get("policy")))return p;
        throw new IllegalStateException("R24_PERMUTATION_MISSING_TRIAL");
    }
    static boolean advantage(PolicyContrastR24 t,PolicyContrastR24 b,PolicyContrastR24.Pair pair){
        // A prospective research budget preference only. No selection by ROI,
        // no adjustment of qualification or consumption of confirmation rows.
        return advantage(pair.valid,pair.common,pair.distinct,pair.delta,pair.gain,t.net,
                t.available==0?Double.NaN:t.logLoss/t.available,b.available==0?Double.NaN:b.logLoss/b.available,
                t.opportunities,t.blocks,b.blocks,t.worst,b.worst);
    }
    // Frozen readback and fresh replay must agree on every cutoff.
    static boolean advantage(int valid,int common,int distinct,int hitDelta,double gain,double net,
                             double loss,double controlLoss,int opportunities,int blocks,int controlBlocks,
                             Double worst,Double controlWorst){
        return valid>=200&&common>=30&&distinct>0&&hitDelta>0&&gain>0
                &&net>0&&loss<controlLoss
                &&(opportunities<PolicyContrastR24.WINDOW||blocks>0&&blocks==controlBlocks
                        &&worst>=controlWorst&&worst>=StatsR27.BASE);
    }
    static Map<String,Object> compare(EvalContextR27 c,EvolutionLoopR27.Pending p,
                                      CreationBudgetR31 budget,EvolutionEvaluationR24 evaluations){
        Map<String,Object> obs=new LinkedHashMap<>();
        obs.put("state",p.state);obs.put("reason",p.reason);
        boolean improved=false;
        if("BORN".equals(p.state)){
            check(p.trace!=null&&p.trace.position==p.spec.position);
            PolicySpecR27 f=frequencyFor(p.spec),i=strict(p.spec.position);
            int limit=c.split.selectTo;
            PolicyContrastR24 current=new PolicyContrastR24(p.trace,c);
            obs.put("candidate",current.summary());
            long cost=CreationBudgetR31.costUnits(f,limit)+CreationBudgetR31.costUnits(i,limit);
            obs.put("controlCost",cost);
            if(!budget.reserveComparisonR24(p.spec.meta.idea,cost)){
                obs.put("comparison","CONTROL_DEFERRED");
            }else{
                ReplayEvaluatorR27.Trace ft=control(f,c,evaluations),it=control(i,c,evaluations);
                PolicyContrastR24 freq=new PolicyContrastR24(ft,c),original=new PolicyContrastR24(it,c);
                PolicyContrastR24.Pair a=new PolicyContrastR24.Pair(p.trace,ft,c);
                PolicyContrastR24.Pair b=new PolicyContrastR24.Pair(p.trace,it,c);
                obs.put("frequency",freq.summary());obs.put("strict",original.summary());
                obs.put("vsFrequency",a.summary());obs.put("vsStrict",b.summary());
                obs.put("strictComparable",b.common>=30&&b.valid>=200);
                // A sparse strict control is inconclusive. It never counts
                // as evidence of beating that control.
                improved=advantage(current,freq,a)&&(b.common<30||b.valid<200||advantage(current,original,b));
                obs.put("comparison",improved?"EXPLORATION_GAIN":"NO_RESEARCH_BONUS");
            }
        }else obs.put("comparison","NOT_REPLAYED");
        obs.put("explore",improved);
        return obs;
    }
    void measure(EvalContextR27 c,int generation,List<EvolutionLoopR27.Pending> proposals,
                 CreationBudgetR31 budget,EvolutionEvaluationR24 evaluations){
        for(Map<String,Object> m:pending){
            if(m.containsKey("observed"))continue;
            check(c.data.datasetHash.equals(m.get("source"))&&number(m.get("generation"))==generation
                    &&number(m.get("from"))==c.split.selectFrom&&number(m.get("to"))==c.split.selectTo);
            EvolutionLoopR27.Pending p=child(proposals,m);
            Map<String,Object> obs=compare(c,p,budget,evaluations);
            m.put("observed",obs);m.put("receipt",sha(Arrays.asList(m.get("plan"),obs)));
        }
    }

    @SuppressWarnings("unchecked")
    Map<String,Object> finish(List<EvolutionLoopR27.Pending> proposals,List<EvolutionLoopR27.Member> survivors){
        if(pending.isEmpty())return null;
        List<Map<String,Object>> results=new ArrayList<>();
        for(Map<String,Object> m:pending){
            EvolutionLoopR27.Pending p=child(proposals,m);
            int arm=(int)number(m.get("arm")),form=(int)number(m.get("variant"));
            Map<String,Object> obs=(Map<String,Object>)m.get("observed");
            check(obs!=null&&sha(Arrays.asList(m.get("plan"),obs)).equals(m.get("receipt")));
            boolean alive=false;
            if("BORN".equals(p.state))for(EvolutionLoopR27.Member survivor:survivors)
                if(survivor.hash().equals(m.get("policy"))){alive=true;break;}
            boolean reward=alive&&Boolean.TRUE.equals(obs.get("explore"))&&earned==-1;
            if(reward)earned=arm;
            shape[arm]=reward?form:(form+1)%TRANSFORMS.length;
            Map<String,Object> verdict=new LinkedHashMap<>(m);
            verdict.put("survived",alive);verdict.put("exitReason",p.reason);
            verdict.put("next",TRANSFORMS[shape[arm]]);
            verdict.put("bonusEligible",reward);
            verdict.put("scope","DEVELOPMENT_ONLY");
            prior[arm]=sha(verdict);
            verdict.put("feedback",prior[arm]);
            results.add(verdict);
        }
        pending.clear();
        Map<String,Object> record=new LinkedHashMap<>();
        record.put("version",VERSION);record.put("trials",results);record.put("scheduler",snapshot());
        return record;
    }
    boolean active(){return !pending.isEmpty();}
    Map<String,Object> snapshot(){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("version",VERSION);out.put("round",round);out.put("earned",earned);
        List<Map<String,Object>> arms=new ArrayList<>();
        for(int a=0;a<COUNT;a++){
            Map<String,Object> state=new LinkedHashMap<>();
            state.put("law",LAWS[a]);state.put("cursor",examined[a]);state.put("shape",shape[a]);
            state.put("prior",prior[a]);arms.add(state);
        }
        out.put("arms",arms);
        List<Map<String,Object>> trials=new ArrayList<>();
        for(Map<String,Object> m:pending)trials.add(new LinkedHashMap<>(m));
        out.put("pending",trials);out.put("checksum",sha(out));
        return out;
    }
    @SuppressWarnings("unchecked")
    static PermutationSearchR24 restore(Object obj){
        PermutationSearchR24 s=new PermutationSearchR24();
        if(obj==null)return s;
        Map<String,Object> in=new LinkedHashMap<>((Map<String,Object>)obj);
        Object checksum=in.remove("checksum");
        check(VERSION.equals(in.get("version"))&&sha(in).equals(checksum));
        s.round=number(in.get("round"));
        s.earned=(int)number(in.get("earned"));
        check(s.round>=0&&s.earned>=-1&&s.earned<COUNT);
        List<Map<String,Object>> states=(List<Map<String,Object>>)in.get("arms");
        check(states.size()==COUNT);
        for(int a=0;a<COUNT;a++){
            Map<String,Object> state=states.get(a);
            s.examined[a]=number(state.get("cursor"));
            s.shape[a]=(int)number(state.get("shape"));
            s.prior[a]=(String)state.get("prior");
            check(LAWS[a].equals(state.get("law"))&&s.examined[a]>=0&&s.shape[a]>=0
                    &&s.shape[a]<TRANSFORMS.length&&(s.prior[a]==null||validHash(s.prior[a])));
        }
        List<Map<String,Object>> trials=(List<Map<String,Object>>)in.get("pending");
        check(trials.size()<=2&&(trials.isEmpty()||s.earned==-1));
        Set<Long> used=new HashSet<>();
        for(Map<String,Object> m:trials){
            Map<String,Object> plan=new LinkedHashMap<>(m);
            Object receipt=plan.remove("receipt"),observed=plan.remove("observed"),root=plan.remove("plan");
            check(sha(plan).equals(root));
            check(observed==null?receipt==null:sha(Arrays.asList(root,observed)).equals(receipt));
            long serial=number(m.get("cursor")),index=number(m.get("arm"));
            int arm=(int)index,target=(int)number(m.get("target")),form=(int)number(m.get("variant"));
            check(index>=0&&index<COUNT&&used.add(index)&&serial+1==s.examined[arm]
                    &&target==1+serial%10&&number(m.get("round"))+1==s.round
                    &&Objects.equals(s.prior[arm],m.get("predecessor")));
            PolicySpecR27 spec=policy(arm,target,reference(target,serial),form,serial,(int)number(m.get("generation")));
            if(m.containsKey("scoreClock")){
                check(ScoreCalendarR24.KEY.equals(m.get("scoreClock")));
                spec=ScoreCalendarR24.register(spec);
            }
            check(frequencyFor(spec).policyHash().equals(m.get("frequency")));
            check(spec.policyHash().equals(m.get("policy"))&&LAWS[arm].equals(m.get("law"))
                    &&TRANSFORMS[form].equals(m.get("method"))&&spec.ast.toString().equals(m.get("input")));
            s.pending.add(new LinkedHashMap<>(m));
        }
        return s;
    }
}
