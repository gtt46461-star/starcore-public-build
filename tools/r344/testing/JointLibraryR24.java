package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.ReplayEvaluatorR27.Trace;

/**
 * Run the whole production creation loop on exposed development slices.
 * Record every evaluated birth before halving. Revisit the first executable
 * and scale on all later nonoverlapping SELECT intervals, including losers.
 * The reusable snapshots live in a separate process-local catalog. No
 * confirmation, promotion to the live Android store, or wallet access.
 */
public final class JointLibraryR24 implements EvolutionLoopR27.Sink {
    private final Frame frame;
    private final List<Program> fixed;
    private final Set<String> here=new HashSet<>();
    private final Map<String,String> categories=new HashMap<>();
    private final Map<String,Integer> census=new TreeMap<>();
    private int looks;
    private final List<Object> gate=new ArrayList<>(),motions=new ArrayList<>();
    // Reopen the original after-replay, before-halving draft. This
    // supplies gate states even when the development sink never fired.
    private void afterReplay(EvolutionLoopR27 loop){
        var draft=(Map<?,?>)JsonR27.parse(loop.snapshot());
        gate.clear();motions.clear();
        for(Object row:(List<?>)draft.get("pending")){
            var line=(Map<?,?>)row;
            String source=(String)line.get("spec");
            if(source==null||!source.contains("R24_"))continue;
            var p=PolicySpecR27.parse(source);
            if(RemapStudyR24.tracks(p)||FlowStudyR24.tracks(p)||CircuitStudyR24.tracks(p))
                motions.add(Arrays.asList(p.fullJson(),line.get("state"),line.get("reason"),line.get("tau")));
            if(!SurfaceStudyR24.tracks(p))continue;
            gate.add(Arrays.asList(p.fullJson(),line.get("state"),line.get("reason"),line.get("tau")));
        }
    }
    private static void check(boolean b){if(!b)throw new IllegalStateException("R24_LIBRARY_AUDIT");}
    JointLibraryR24(Frame f,List<Program> p){frame=f;fixed=p;}
    public void policy(PolicySpecR27 s,String state,String why,int g,String dataset){
        check(frame.d.datasetHash.equals(dataset));
        census.merge(state,1,Integer::sum);
    }
    public void admitted(PolicySpecR27 s,String why,int g,String dataset,String category,boolean novel){
        policy(s,"BORN",why,g,dataset);
        categories.put(s.policyHash(),category);
    }
    public void lineage(String child,String parent,String role,String op,int g){}
    public void promote(PolicySpecR27 spec,double t,int g,String reason){}
    public void demote(String hash,String reason){}
    public void expert(ExpertProposalsR27.Proposal p,int g){}
    public void ablation(int generation,String champion,List<Object[]> rows){}
    public void holdoutLook(long block,String hash){looks++;throw new AssertionError("No holdout access");}
    public void behaviorDuplicate(BehaviorSignatureR30.Duplicate duplicate){}
    public void score(String hash,String data,ReplayScoreR27 value){}
    public void generation(Map<String,Object> m){
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("frame",frame.index);r.put("kind","generation");r.put("counter",new TreeMap<>(census));
        for(String k:new String[]{"mutationInvocations","crossoverInvocations","fusionInvocations","expertInvocations","generation","births","rejected","duplicates","noOp","population","submittedProposals",
                "archiveCells","champion","championHash","championHR","diagnosis","mutation","crossover","fusion"}){
            Object value=m.get(k);if(value instanceof String||value instanceof Number)r.put(k,value);
        }
        r.put("surfaceGateR24",new ArrayList<>(gate));
        r.put("motionGateR24",new ArrayList<>(motions));
        r.put("datasetHash",m.get("datasetHash"));
        for(String key:new String[]{"birthPolicyHashes","birthBuildR24","survivors",BirthCohortR24.KEY,
                "surfaceSlotsR24","factorSlotsR24","allocationSlotsR24","momentSlotsR24",SurfaceDesignR24.NEXT,SurfaceDesignR24.PREVIOUS,
                SurfaceStudyR24.KEY+HankelScreenR24.POINT,SurfaceStudyR24.PAIR+HankelScreenR24.POINT,
                SurfaceStudyR24.KEY+HankelScreenR24.PATH,SurfaceStudyR24.PAIR+HankelScreenR24.PATH,
                SurfaceStudyR24.KEY+AllocationPolicyR24.PAIR,SurfaceStudyR24.PAIR+AllocationPolicyR24.PAIR,
                SurfaceStudyR24.KEY+AllocationPolicyR24.CYCLE,SurfaceStudyR24.PAIR+AllocationPolicyR24.CYCLE,
                SurfaceStudyR24.KEY+FactorLawR24.TRIPLE,SurfaceStudyR24.PAIR+FactorLawR24.TRIPLE,
                SurfaceStudyR24.KEY+FactorLawR24.RANK,SurfaceStudyR24.PAIR+FactorLawR24.RANK,
                SurfaceStudyR24.KEY+FactorLawR24.PATH,SurfaceStudyR24.PAIR+FactorLawR24.PATH,
                SurfaceStudyR24.KEY+RankSurfaceR24.TENSOR,SurfaceStudyR24.PAIR+RankSurfaceR24.TENSOR,
                SurfaceStudyR24.KEY+RankSurfaceR24.JOINT,SurfaceStudyR24.PAIR+RankSurfaceR24.JOINT,
                SurfaceStudyR24.KEY+RankSurfaceR24.AREA,SurfaceStudyR24.PAIR+RankSurfaceR24.AREA,
                "actionSlotsR24",ProposalDiversityR24.KEY,ActionStudyR24.KEY+ActionSetR24.COVER,ActionStudyR24.PAIR+ActionSetR24.COVER,
                ActionStudyR24.KEY+ActionSetR24.EXCHANGE,ActionStudyR24.PAIR+ActionSetR24.EXCHANGE,ActionStudyR24.NEXT,
                ActionStudyR24.KEY+ActionSetR24.INNOVATION,ActionStudyR24.PAIR+ActionSetR24.INNOVATION,
                ActionStudyR24.KEY+ActionSetR24.PARTITION,ActionStudyR24.PAIR+ActionSetR24.PARTITION,
                EpisodeStudyR24.KEY,EpisodeStudyR24.PAIR,EpisodeStudyR24.NEXT,EpisodeStudyR24.PREVIOUS,
                CircuitLineageR24.SLOTS,CircuitLineageR24.PLAN,CircuitLineageR24.REVIEW,CircuitLineageR24.NEXT,CircuitLineageR24.PREVIOUS,
                MotionLineageR24.SLOTS,MotionLineageR24.PLAN,MotionLineageR24.REVIEW,MotionLineageR24.NEXT,MotionLineageR24.PREVIOUS,
                FlowStudyR24.SLOTS,FlowStudyR24.KEY+FlowPolicyR24.TREE,FlowStudyR24.PAIR+FlowPolicyR24.TREE,
                FlowStudyR24.KEY+FlowPolicyR24.PROJECTION,FlowStudyR24.PAIR+FlowPolicyR24.PROJECTION,
                BondStudyR24.KEY+DrawAlgebraR24.EVEN,BondStudyR24.PAIR+DrawAlgebraR24.EVEN,
                BondStudyR24.KEY+DrawAlgebraR24.ODD,BondStudyR24.PAIR+DrawAlgebraR24.ODD,BondStudyR24.NEXT,
                BondStudyR24.KEY+OrbitSpectrumR24.KERNEL,BondStudyR24.PAIR+OrbitSpectrumR24.KERNEL,
                BondStudyR24.KEY+OrbitSpectrumR24.TRANSPORT,BondStudyR24.PAIR+OrbitSpectrumR24.TRANSPORT,
                RuleStudyR24.KEY,RuleStudyR24.PAIR,RuleStudyR24.NEXT,
                ResearchSignalR24.INPUT,ResearchSignalR24.MEMORY,
                TrajectoryStudyR24.KEY,TrajectoryStudyR24.PAIR,TrajectoryStudyR24.NEXT,
                ArrivalStudyR24.KEY,ArrivalStudyR24.PAIR,ResponseStudyR24.KEY,ResponseStudyR24.PAIR,
                ConfidenceRepairR24.KEY,ConfidenceRepairR24.PAIR,ConfidenceRepairR24.NEXT,
                BoundaryStudyR24.KEY,BoundaryStudyR24.PAIR,BoundaryStudyR24.NEXT,
                SwitchStudyR24.KEY,SwitchStudyR24.PAIR,SwitchStudyR24.NEXT,JointStudyR24.KEY,JointStudyR24.PAIR,JointStudyR24.PREVIOUS,
                JointStudyR24.NEXT,ResidualGrowthR24.KEY,ResidualFeedbackR24.PAIR,ResidualFeedbackR24.NEXT}){
            if(m.containsKey(key))r.put(key,m.get(key));
        }
        r.put("seen",here.size());r.put("holdoutAccesses",looks);
        System.err.println(JsonR27.write(r));
        census.clear();
    }
    public void development(EvalContextR27 c,PolicySpecR27 s,int g,Trace t){
        check(c.split.selectTo==frame.s.selectTo&&c.data==frame.d);
        var rec=FormulaExecutionR24.measure(c,s,g,t);
        check(rec!=null&&rec.policy.equals(s.policyHash()));
        Program p=new Program(frame,s,t.temperature);
        if(!here.add(p.key))throw new AssertionError("DUPLICATE_EXECUTABLE");
        fixed.add(p);
        FormulaMechanismR24 identity=new FormulaMechanismR24(s);
        Map<String,Object> meta=new LinkedHashMap<>();
        meta.put("frame",frame.index);meta.put("kind","birth");meta.put("generation",g);
        meta.put("hash",p.key);meta.put("proof",rec.proof);meta.put("category",categories.get(p.key));
        meta.put("operator",s.meta==null?null:s.meta.operator);
        meta.put("parents",s.meta==null?Collections.emptyList():s.meta.parents);
        meta.put("policyFamily",s.meta==null?null:s.meta.idea);
        String category=categories.get(p.key);
        boolean structural=identity.substantive&&(category.startsWith("ROOT_PROPOSAL_")
                ||category.startsWith("STRUCTURAL_PROPOSAL_"))
                &&(s.meta==null||MutationOpsR27.structural(s.meta.operator));
        meta.put("structural",structural);meta.put("relationPresent",identity.substantive);
        meta.put("idea",identity.idea);
        meta.put("strategy",identity.strategy);meta.put("relation",identity.relation);
        meta.put("fit",rec.fit);meta.put("updates",rec.changed);meta.put("scheduled",frame.s.selectSize());
        // Independent local checker gets the label agreement on held
        // predictions too. No draw, chosen digit or timestamp is exported.
        StringBuilder outcome=new StringBuilder(c.split.selectSize());
        for(int i=c.split.selectFrom;i<c.split.selectTo;i++)
            outcome.append(t.skipped[i]?'x':t.hit[i]==1?'1':'0');
        meta.put("scoreAllR24",outcome.toString());
        meta.put("scored",rec.scored);meta.put("hits",rec.hits);meta.put("actions",rec.acts);
        System.err.println(JsonR27.write(meta));
        consume(p,frame,t,"DEVELOP",null,null,g);
    }

    public static void main(String[] args)throws Exception{
        int count=Integer.parseInt(args[0]);check(count>0&&count<=30);
        long upper=Long.MIN_VALUE;
        int phases=0;
        List<Program> work=new ArrayList<>();
        for(Frame f:frames()){
            f.audit();
            // Never optimize retrospectively on late bulk imports. In
            // particular, R31 contributes no labels by its TRAIN cutoff.
            if(f.known==0||f.observed==0||f.start<=upper)continue;
            upper=f.last;phases++;
            try(var cache=new FeatureCacheR27(f.d)){
                if(!work.isEmpty()){
                    try(EvalContextR27 c=new EvalContextR27(cache,f.s,null)){
                        for(Program p:work){
                            check(p.source.last<f.start);
                            consume(p,f,c.selectTrace(p.model,p.scale),"LATER_EXPOSED",null,null,-1);
                        }
                    }
                }
                var cfg=new EvolutionLoopR27.Config();
                var sink=new JointLibraryR24(f,work);
                try(var loop=new EvolutionLoopR27(cfg,cache,sink,()->777L)){
                    for(int i=0;i<count;i++){
                        for(int j=1;j<=9;j++){
                            check(loop.step==j&&loop.generation==i);
                            loop.step();
                            if(j==4)sink.afterReplay(loop);
                        }
                        check(loop.generation==i+1&&loop.step==1&&sink.looks==0);
                    }
                }
            }
        }
        check(phases==3);
    }
}
