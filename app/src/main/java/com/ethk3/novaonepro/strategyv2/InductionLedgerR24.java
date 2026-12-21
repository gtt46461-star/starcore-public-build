package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24.*;

/** Compact, transactional search memory. A branch is a research hypothesis
 * until it has run, beaten its ablations and survived the normal funnel.
 * No eligibility, confirmation or live credit is minted in this class. */
@SuppressWarnings("unchecked")
final class InductionLedgerR24 {
    static final String KEY="symbolicInductionR24", ABI="R24_DATA_INDUCTION_1";
    private final int[] exclude=new int[10];
    private final String[] previous=new String[10];
    private final String[] accounts=new String[10],consumed=new String[10];
    private transient ObserverResidualR24 feedback;
    private transient DiscoveryDutyR24 obligation;
    void readObserver(android.database.sqlite.SQLiteDatabase db,EvalContextR27 c){
        int slot=axis()-1;
        obligation=DiscoveryDutyR24.oldest(db,slot+1,offset);
        feedback=obligation==null?ObserverResidualR24.read(db,c,accounts[slot],slot+1,consumed[slot]):
                obligation.read(db,c,next);
    }
    void bind(ResearchWriteQueueR27.Batch batch){
        if(feedback!=null&&active()&&pending.containsKey("observation")
                &&object(pending.get("fit")).containsKey("primaryLag")){
            feedback.guard(batch);
            if(obligation!=null)obligation.consume(batch,feedback,pending);
        }
        feedback=null;obligation=null;
    }
    private final LinkedHashSet<String> weak=new LinkedHashSet<>();
    private final LinkedHashMap<String,String> branches=new LinkedHashMap<>();
    private long next;
    final int offset;
    InductionLedgerR24(){this(0);}
    InductionLedgerR24(int offset){
        require(offset==0||offset==3||offset==7);
        this.offset=offset;
    }
    int axis(){return ((int)(next%10)+offset)%10+1;}
    private Map<String,Object> pending;
    private static void require(boolean valid){
        if(!valid)throw new IllegalStateException("R24_INDUCTION_RECEIPT");
    }
    private static Map<String,Object> object(Object obj){return (Map<String,Object>)obj;}
    private static String sha(Object value){return StatsR27.sha256(JsonR27.write(value));}
    private static int integer(Object x){return Math.toIntExact(((Number)x).longValue());}
    private static boolean proof(Object h){return h instanceof String&&((String)h).matches("[a-f0-9]{64}");}
    boolean active(){return pending!=null;}
    void invalidate(){
        pending=null;
        // Do not erase a tried graph or give a corrected record extra
        // chances. Its pre-correction preferences cannot guide the next fit.
        Arrays.fill(exclude,0);Arrays.fill(previous,null);weak.clear();
        feedback=null;obligation=null;Arrays.fill(consumed,null);Arrays.fill(accounts,null);
    }
    boolean tracks(PolicySpecR27 p){
        return active()&&p!=null&&p.meta!=null&&OP.equals(p.meta.operator)
                &&p.policyHash().equals(pending.get("candidate"));
    }
    boolean retired(PolicySpecR27 p){
        return tracks(p)&&pending.get("paired")!=null&&!Boolean.TRUE.equals(object(pending.get("paired")).get("retained"));
    }

    // A family may pass its internal ablations while losing to the
    // strongest descriptive alternative. Such a trial is still recorded,
    // but is ineligible to enter population halving or issue a descendant.
    String populationVeto(PolicySpecR27 policy){
        if(!tracks(policy)||!hasDescriptor(object(pending.get("fit")).get("version")))return null;
        if(pending.get("paired")==null)return "R24_INDUCED:REFERENCE_PENDING";
        Map<String,Object> obs=object(pending.get("paired"));
        if(!Boolean.TRUE.equals(obs.get("retained")))return reason();
        Object verdict=obs.get(DescriptorChallengeR24.POPULATION);
        if(!"CLEARED".equals(verdict))return "R24_INDUCED:"+(verdict==null?"REFERENCE_MISSING":verdict);
        return null;
    }

    PolicySpecR27 reserve(EvalContextR27 c,int generation,int remaining,int depth,CreationBudgetR31 budget){
        if(remaining<4||c.labels!=c.data.draws)return null;
        require(pending==null);
        int seat=axis()-1;
        Set<String> pressure=new LinkedHashSet<>(weak);
        if(feedback!=null&&feedback.problem()!=null)pressure.add(feedback.problem());
        int preferred=feedback==null?0:feedback.recoveryLag(exclude[seat]);
        Result r=infer(c,seat+1,generation,next,MAX_TERMS,depth,pressure,budget,exclude[seat],preferred,offset);
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("version",ABI);m.put("axisOffset",offset);m.put("source",c.data.datasetHash);m.put("role","EXPOSED_DEVELOPMENT");
        m.put("cursor",next);m.put("axis",seat+1);m.put("generation",generation);
        m.put("selectFrom",c.split.selectFrom);m.put("selectTo",c.split.selectTo);
        m.put("previous",previous[seat]);m.put("previousLag",exclude[seat]);
        m.put("negativePrior",new ArrayList<>(weak));
        if(feedback!=null){
            m.put("observation",feedback.audit);
            m.put("preferredLag",preferred);
            if(feedback.input()!=null&&r.paper.containsKey("primaryLag")){
                m.put("readback",feedback.input());
                m.put("priorChanged",pressure.size()!=weak.size());
                m.put("lagChanged",preferred!=0&&integer(r.paper.get("unassistedLag"))!=integer(r.paper.get("primaryLag")));
            }
        }
        WordInductionR24.verify(r.paper,r.proposal==null?null:r.proposal.ast);
        m.put("fit",r.paper);
        if(r.proposal!=null){
            PolicySpecR27 s=r.proposal;
            String relation=idea(s.ast);
            FormulaMechanismR24 kind=new FormulaMechanismR24(s);
            require(kind.substantive);
            SubtreeFrontierR24.verify(s.ast,r.paper);
            String idea=kind.idea;
            String structure=FormulaIdentityR341.structure(s);
            String strategy=kind.strategy;
            m.put("candidate",s.policyHash());m.put("ideaFamily",idea);m.put("strategyFamily",strategy);
            m.put("structuralKey",structure);m.put("relation",relation);
            m.put("previousBranch",branches.get(strategy));
            m.put("frequency",PermutationSearchR24.frequency(seat+1).policyHash());
            m.put("strict",PermutationSearchR24.strict(seat+1).policyHash());
        }
        m.put("plan",sha(m));pending=m;
        return r.proposal;
    }
    private EvolutionLoopR27.Pending locate(List<EvolutionLoopR27.Pending> submitted){
        for(EvolutionLoopR27.Pending p:submitted)if(tracks(p.spec))return p;
        throw new IllegalStateException("R24_INDUCED_PROGRAM_MISSING");
    }
    private void ablate(EvalContextR27 c,EvolutionLoopR27.Pending proposed,CreationBudgetR31 budget,
                        EvolutionEvaluationR24 pages,Map<String,Object> obs){
        List<Map<String,Object>> fit=(List<Map<String,Object>>)object(pending.get("fit")).get("leaveOneOut");
        require(fit!=null&&fit.size()>=2&&fit.size()<=ConditionalModelTreeR24.MAX_CONTROLS);
        int removedCount=fit.size();
        fit=DescriptorChallengeR24.withReference(object(pending.get("fit")),fit,proposed.spec);
        List<PolicySpecR27> controls=new ArrayList<>();
        long units=0;
        for(Map<String,Object> arm:fit){
            PolicySpecR27 reduced=InductionReadbackR24.control(proposed.spec,arm);
            controls.add(reduced);units+=CreationBudgetR31.costUnits(reduced,c.split.selectTo);
        }
        long temporalUnits=ChronologyControlR24.units(c.split.selectSize());
        units+=temporalUnits;
        obs.put("chronologyCost",temporalUnits);
        obs.put("ablationCost",units);
        if(!budget.reserveComparisonR24(ISLAND,units)){
            obs.put("decision","DEFERRED_ABLATIONS");return;
        }
        PolicyContrastR24 full=new PolicyContrastR24(proposed.trace,c);
        List<Map<String,Object>> actual=new ArrayList<>();
        boolean better=true;
        for(int i=0;i<controls.size();i++){
            PolicySpecR27 s=controls.get(i);
            ReplayEvaluatorR27.Trace t=PermutationSearchR24.control(s,c,pages);
            PolicyContrastR24 ablation=new PolicyContrastR24(t,c);
            PolicyContrastR24.Pair comparison=new PolicyContrastR24.Pair(proposed.trace,t,c);
            Map<String,Object> arm=new LinkedHashMap<>();
            arm.put("drop",fit.get(i).get("removed"));arm.put("control",s.policyHash());
            arm.put("trace",ablation.summary());arm.put("paired",comparison.summary());
            // A negative utility can follow from losing or from lower
            // volume. Demand both matched wins and lower class log loss.
            boolean improved=PermutationSearchR24.advantage(full,ablation,comparison);
            arm.put("gain",improved);
            if(i<removedCount)better&=improved;
            actual.add(arm);
        }
        obs.put("ablation",actual);
        String reference=DescriptorChallengeR24.disposition(object(pending.get("fit")),proposed.spec,actual);
        if(reference!=null)obs.put(DescriptorChallengeR24.POPULATION,reference);
        ChronologyControlR24.Verdict chronology=ChronologyControlR24.run(c,proposed.trace,
                Math.addExact(((Number)pending.get("cursor")).longValue(),1));
        obs.put("chronology",chronology.audit);
        String reason=InductionReadbackR24.decision(better,Boolean.TRUE.equals(obs.get("explore")),chronology);
        obs.put("retained","DEVELOPMENT_GAIN".equals(reason));
        obs.put("decision",reason);
    }
    void measure(EvalContextR27 c,int generation,List<EvolutionLoopR27.Pending> submitted,CreationBudgetR31 budget,
                 EvolutionEvaluationR24 pages){
        if(!active()||!pending.containsKey("candidate")||pending.containsKey("paired"))return;
        require(c.data.datasetHash.equals(pending.get("source"))&&generation==integer(pending.get("generation"))
                &&c.split.selectFrom==integer(pending.get("selectFrom"))&&c.split.selectTo==integer(pending.get("selectTo")));
        EvolutionLoopR27.Pending p=locate(submitted);
        Map<String,Object> obs=PermutationSearchR24.compare(c,p,budget,pages);
        obs.put("retained",false);obs.put("decision",obs.get("comparison"));
        if("BORN".equals(p.state))ablate(c,p,budget,pages,obs);
        pending.put("paired",obs);pending.put("receipt",sha(Arrays.asList(pending.get("plan"),obs)));
    }
    // The external Pending list is a different envelope from this ledger.
    // Neither side may move a measured decision before/after its replay.
    void verifyCursor(int step,int generation,String source,List<EvolutionLoopR27.Pending> submitted){
        if(!active()||!hasOriginalReplay(object(pending.get("fit")).get("version")))return;
        InductionReadbackR24.check(step>=3&&step<=5&&generation==integer(pending.get("generation"))
                &&Objects.equals(source,pending.get("source")));
        if(!pending.containsKey("candidate"))return;
        EvolutionLoopR27.Pending p=locate(submitted);
        Map<String,Object> pair=object(pending.get("paired"));
        InductionReadbackR24.check((step==5)==(pair!=null));
        if(pair!=null)InductionReadbackR24.check(Objects.equals(p.state,pair.get("state"))
                &&Objects.equals(p.reason,pair.get("reason")));
    }
    // The halving owner already needs this exact trace. Read it before
    // a retained study can consume population space. Never rescore a loser.
    void verifyRetained(EvalContextR27 c,EvolutionLoopR27.Pending p){
        if(!tracks(p.spec)||!hasOriginalReplay(object(pending.get("fit")).get("version")))return;
        Map<String,Object> obs=object(pending.get("paired"));
        InductionReadbackR24.check(obs!=null&&Boolean.TRUE.equals(obs.get("retained"))
                &&c.data.datasetHash.equals(pending.get("source"))&&c.split.selectFrom==integer(pending.get("selectFrom"))
                &&c.split.selectTo==integer(pending.get("selectTo"))&&p.trace.position==p.spec.position);
        InductionReadbackR24.same(obs.get("candidate"),new PolicyContrastR24(p.trace,c).summary());
        RegimeReadbackR24.reproduce(c,object(pending.get("fit")));
        DescriptorChallengeR24.reopenSelection(c,p,object(pending.get("fit")),obs);
        InductionReadbackR24.same(obs.get("chronology"),ChronologyControlR24.run(c,p.trace,Math.addExact(next,1)).audit);
    }
    String reason(){
        return "R24_INDUCED:"+object(pending.get("paired")).get("decision");
    }
    Map<String,Object> finish(List<EvolutionLoopR27.Pending> submitted,List<EvolutionLoopR27.Member> survivors){
        if(!active())return null;
        Map<String,Object> verdict=new LinkedHashMap<>(pending);
        int seat=integer(verdict.get("axis"))-1;
        Map<String,Object> fit=object(verdict.get("fit"));
        String why=(String)fit.get("result");
        boolean alive=false;
        if(verdict.containsKey("candidate")){
            EvolutionLoopR27.Pending trial=locate(submitted);
            Map<String,Object> obs=object(verdict.get("paired"));
            require(obs!=null&&sha(Arrays.asList(verdict.get("plan"),obs)).equals(verdict.get("receipt")));
            if("BORN".equals(trial.state)&&Boolean.TRUE.equals(obs.get("retained")))
                for(EvolutionLoopR27.Member m:survivors)if(m.hash().equals(trial.spec.policyHash())){alive=true;break;}
            why=alive?"RESEARCH_SURVIVOR":!"BORN".equals(trial.state)?trial.state:
                    retired(trial.spec)?(String)obs.get("decision"):"NOT_RETAINED_IN_POPULATION";
            if(!alive&&"BORN".equals(trial.state)&&Boolean.TRUE.equals(obs.get("retained"))){
                String veto=populationVeto(trial.spec);
                if(veto!=null)why=veto;
            }
            verdict.put("gateOrRetirement",trial.reason);
        }
        boolean ran=fit.containsKey("primaryLag");
        String relation=(String)fit.get(fit.containsKey("idea")?"idea":"rejectedIdea");
        if(ran){
            exclude[seat]=alive?0:integer(fit.get("primaryLag"));
            if(relation!=null){
                weak.remove(relation);
                if(!alive)weak.add(relation);
                if(weak.size()>12)weak.remove(weak.iterator().next());
            }
        }
        verdict.put("retained",alive);verdict.put("result",why);
        verdict.put("excludeNext",exclude[seat]);verdict.put("nextPrior",new ArrayList<>(weak));
        String link=sha(verdict);
        verdict.put("feedback",link);
        if(ran){
            previous[seat]=link;
            if(verdict.containsKey("readback")
                    &&Objects.equals(accounts[seat],object(verdict.get("observation")).get("owner")))
                consumed[seat]=(String)verdict.get("readback");
            if(alive&&!verdict.get("candidate").equals(accounts[seat])){
                accounts[seat]=(String)verdict.get("candidate");
                consumed[seat]=null;
            }
        }
        if(verdict.containsKey("strategyFamily")&&object(verdict.get("paired")).get("candidate")!=null){
            String branch=(String)verdict.get("strategyFamily");
            branches.remove(branch);branches.put(branch,link);
            if(branches.size()>96)branches.remove(branches.keySet().iterator().next());
        }
        if(ran)next++;
        pending=null;
        return verdict;
    }

    Map<String,Object> snapshot(){
        Map<String,Object> x=new LinkedHashMap<>();
        x.put("version",ABI);if(offset!=0)x.put("axisOffset",offset);x.put("next",next);x.put("exclude",exclude.clone());
        x.put("previous",new ArrayList<>(Arrays.asList(previous)));
        x.put("negative",new ArrayList<>(weak));
        x.put("accounts",new ArrayList<>(Arrays.asList(accounts)));
        x.put("consumed",new ArrayList<>(Arrays.asList(consumed)));
        List<Object> seen=new ArrayList<>();
        for(Map.Entry<String,String> o:branches.entrySet())seen.add(Arrays.asList(o.getKey(),o.getValue()));
        x.put("branches",seen);x.put("trial",pending==null?null:new LinkedHashMap<>(pending));
        x.put("digest",sha(x));return x;
    }
    static InductionLedgerR24 restore(Object raw){
        return restore(raw,0);
    }
    static InductionLedgerR24 restore(Object raw,int expected){
        InductionLedgerR24 s=new InductionLedgerR24(expected);
        if(raw==null)return s;
        Map<String,Object> x=new LinkedHashMap<>(object(raw));
        Object sum=x.remove("digest");
        require(ABI.equals(x.get("version"))&&sha(x).equals(sum)&&integer(x.getOrDefault("axisOffset",0))==expected);
        s.next=((Number)x.get("next")).longValue();require(s.next>=0);
        int[] lags=x.get("exclude") instanceof int[]?(int[])x.get("exclude"):EvolutionLoopR27.ints(x.get("exclude"));
        List<?> prev=(List<?>)x.get("previous");
        require(lags.length==10&&prev.size()==10);
        for(int i=0;i<10;i++){
            require(lags[i]>=0&&lags[i]<=3&&(prev.get(i)==null||proof(prev.get(i))));
            s.exclude[i]=lags[i];s.previous[i]=(String)prev.get(i);
        }
        if(x.containsKey("accounts")){
            List<String> accounts=(List<String>)x.get("accounts"),consumed=(List<String>)x.get("consumed");
            require(accounts.size()==10&&consumed.size()==10);
            for(int i=0;i<10;i++){
                require(accounts.get(i)==null||proof(accounts.get(i)));
                require(consumed.get(i)==null||accounts.get(i)!=null&&proof(consumed.get(i)));
                s.accounts[i]=accounts.get(i);s.consumed[i]=consumed.get(i);
            }
        }
        for(String relation:(List<String>)x.get("negative"))require(s.weak.add(relation)&&s.weak.size()<=12);
        for(List<String> pair:(List<List<String>>)x.get("branches")){
            require(pair.size()==2&&proof(pair.get(0))&&proof(pair.get(1))&&s.branches.size()<96);
            require(s.branches.put(pair.get(0),pair.get(1))==null);
        }
        if(x.get("trial")==null)return s;
        s.pending=new LinkedHashMap<>(object(x.get("trial")));
        int seat=s.axis()-1;
        verifyTrial(s.pending,expected,s.next,seat,s.exclude[seat],s.previous[seat]);
        return s;
    }
    // A finalized record on the history page is read-only. Apply the same
    // per-trial checks as a resumed ledger without restoring or advancing it.
    static void verifyTrial(Map<String,Object> trial,int expected,long cursor,int seat,int excluded,String previous){
        Map<String,Object> m=new LinkedHashMap<>(trial);
        Object receipt=m.remove("receipt"),paired=m.remove("paired"),seal=m.remove("plan");
        require(ABI.equals(m.get("version"))&&sha(m).equals(seal)&&integer(m.getOrDefault("axisOffset",0))==expected);
        require(paired==null?receipt==null:sha(Arrays.asList(seal,paired)).equals(receipt));
        require(cursor==((Number)m.get("cursor")).longValue()&&seat+1==integer(m.get("axis"))
                &&integer(m.get("previousLag"))==excluded&&Objects.equals(previous,m.get("previous")));
        Map<String,Object> fit=object(m.get("fit"));
        if(hasWordSearch(fit.get("version"))&&fit.containsKey("primaryLag")){
            InductionReadbackR24.check(integer(fit.get("excludedLag"))==excluded
                    && integer(fit.get("target"))==seat+1
                    && (expected==0?"LEVELS":expected==3?"LEVEL_OR_INNOVATION":"ROBUST_INNOVATION")
                            .equals(fit.get("fitProfile")));
        }
        boolean prior="R24_SYMBOLIC_INDUCTION_1".equals(fit.get("version"));
        boolean stabilityKeys=hasOriginalReplay(fit.get("version"))||"R24_SYMBOLIC_INDUCTION_7".equals(fit.get("version"));
        boolean semanticKeys=stabilityKeys||"R24_SYMBOLIC_INDUCTION_6".equals(fit.get("version"));
        require((semanticKeys||"R24_SYMBOLIC_INDUCTION_5".equals(fit.get("version"))||"R24_SYMBOLIC_INDUCTION_4".equals(fit.get("version"))||"R24_SYMBOLIC_INDUCTION_3".equals(fit.get("version"))||"R24_SYMBOLIC_INDUCTION_2".equals(fit.get("version"))||prior)&&"TRAIN_ONLY".equals(fit.get("scope")));
        require(m.containsKey("candidate")=="SEND_TO_BIRTH_GATE".equals(fit.get("result")));
        if(!m.containsKey("candidate"))WordInductionR24.verify(fit,null);
        if(hasOriginalReplay(fit.get("version"))){
            InductionReadbackR24.check((trial.containsKey("receipt")== (receipt!=null))
                    &&(trial.containsKey("paired")== (paired!=null))
                    &&(m.containsKey("candidate")||paired==null));
            if(!m.containsKey("candidate"))SubtreeFrontierR24.verifySearch(fit);
        }
        if(m.containsKey("candidate")){
            PolicyAstR27.Node n=PolicyAstR27.parse((String)fit.get("expression"));
            WordInductionR24.verify(fit,n);
            PolicySpecR27 policy=executable(n,seat+1,integer(m.get("generation")),cursor,"已推导的表达式");
            require(prior!=fit.containsKey("margin"));
            policy=calibrated(policy,fit);
            if(hasOriginalReplay(fit.get("version")))SubtreeFrontierR24.verify(n,fit);
            if(stabilityKeys && expected==7)
                FitRegimesR24.verify(fit);
            if(semanticKeys){
                FormulaMechanismR24 kind=FormulaMechanismR24.replay(policy,fit.get("taxonomy"));
                require(kind.substantive&&kind.idea.equals(m.get("ideaFamily"))&&kind.strategy.equals(m.get("strategyFamily"))
                        &&kind.idea.equals(fit.get("ideaKey"))&&kind.strategy.equals(fit.get("strategyKey")));
            }
            require(policy.policyHash().equals(m.get("candidate"))&&policy.policyHash().equals(fit.get("policy"))
                    &&idea(n).equals(m.get("relation"))
                    &&FormulaIdentityR341.structure(policy).equals(m.get("structuralKey")));
            if(hasOriginalReplay(fit.get("version")))InductionReadbackR24.verify(policy,m,paired);
        }
        DescriptorChallengeR24.verify(fit);
    }
}
