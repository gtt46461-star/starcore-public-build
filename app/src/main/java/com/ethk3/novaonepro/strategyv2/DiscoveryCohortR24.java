package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/**
 * Distinct rotating positions, one frozen hypothesis per active fit.
 * Sequential execution shares the original creation budget and only
 * one scratch lease. A channel never consumes another's current veto or
 * SELECT answers. A skipped channel retains its own cursor and last miss.
 */
final class DiscoveryCohortR24 {
    static final String KEY="inductionChannelsR24";
    private static final String ABI="R24_INDUCTION_CHANNELS_1";
    private final InductionLedgerR24[] lanes;
    private static final int[] OFFSET={0,3,7};
    DiscoveryCohortR24(){
        this(new InductionLedgerR24(),new InductionLedgerR24(3),new InductionLedgerR24(7));
    }
    private DiscoveryCohortR24(InductionLedgerR24 primary,InductionLedgerR24 delta,InductionLedgerR24 robust){
        lanes=new InductionLedgerR24[]{primary,delta,robust};
    }
    void readObserver(SQLiteDatabase db,EvalContextR27 c){
        for(InductionLedgerR24 lane:lanes)lane.readObserver(db,c);
    }
    void bind(ResearchWriteQueueR27.Batch b){for(InductionLedgerR24 lane:lanes)lane.bind(b);}
    void invalidate(){for(InductionLedgerR24 lane:lanes)lane.invalidate();}
    boolean active(){for(InductionLedgerR24 lane:lanes)if(lane.active())return true;return false;}
    boolean tracks(PolicySpecR27 s){for(InductionLedgerR24 lane:lanes)if(lane.tracks(s))return true;return false;}
    void verifyCursor(int step,int generation,String source,List<EvolutionLoopR27.Pending> submitted){
        for(InductionLedgerR24 lane:lanes)lane.verifyCursor(step,generation,source,submitted);
    }
    // A development gain can be vetoed by its separate frozen descriptor.
    // Validate the same selection on both outcomes, before writing either
    // a retirement or a population entry. Failed ablations stay final.
    String inspectSelection(EvalContextR27 c,EvolutionLoopR27.Pending p){
        for(InductionLedgerR24 lane:lanes)if(lane.retired(p.spec))return lane.reason();
        if(p.trace==null){
            if(Double.isNaN(p.tau))p.tau=c.temperature(p.spec);
            p.trace=c.selectTrace(p.spec,p.tau);
        }
        for(InductionLedgerR24 lane:lanes)lane.verifyRetained(c,p);
        return retirement(p.spec);
    }
    String retirement(PolicySpecR27 s){
        for(InductionLedgerR24 lane:lanes){
            if(lane.retired(s))return lane.reason();
            String reason=lane.populationVeto(s);
            if(reason!=null)return reason;
        }
        return null;
    }
    List<PolicySpecR27> reserve(EvalContextR27 c,int generation,int available,int depth,
                                CreationBudgetR31 budget,double pressure){
        if(active())throw new IllegalStateException("R24_UNFINISHED_INDUCTION");
        List<PolicySpecR27> generated=new ArrayList<>(3);
        int width=available<12||pressure>=.5?1:available<32||pressure>=.25?2:3;
        int axes=0;
        for(int i=0;i<width;i++){
            int mask=1<<lanes[i].axis();
            if((axes&mask)!=0)continue;
            if(i!=0){
                long units=SymbolicInductionR24.laneUnits(c,SymbolicInductionR24.MAX_TERMS,OFFSET[i]);
                // Never exhaust the ordinary birth/replay share to broaden a fit.
                if(units>budget.sliceCostUnits||units>(budget.generationCostUnits-budget.spentThisGeneration())/2)break;
            }
            CooperativeContinuationR26.poll();
            PolicySpecR27 result=lanes[i].reserve(c,generation,available-generated.size(),depth,budget);
            if(lanes[i].active())axes|=mask;
            if(result!=null)generated.add(result);
        }
        return generated;
    }
    void measure(EvalContextR27 c,int generation,List<EvolutionLoopR27.Pending> pending,CreationBudgetR31 b,
                 EvolutionEvaluationR24 pages){
        for(InductionLedgerR24 lane:lanes)lane.measure(c,generation,pending,b,pages);
    }
    void finish(List<EvolutionLoopR27.Pending> pending,List<EvolutionLoopR27.Member> survivors,Map<String,Object> records){
        // Population includes incumbents. Policy hash omits generation and
        // seed, so a rejected replay can have an older, valid namesake.
        // stepHalving carries the pending spec itself into each new member
        // after restore. Only that admission can earn this trial's credit.
        Set<PolicySpecR27> admitted=Collections.newSetFromMap(new IdentityHashMap<>());
        for(EvolutionLoopR27.Pending p:pending)
            if("BORN".equals(p.state)&&tracks(p.spec))admitted.add(p.spec);
        List<EvolutionLoopR27.Member> current=new ArrayList<>(lanes.length);
        for(EvolutionLoopR27.Member m:survivors)if(admitted.contains(m.spec)){
            InductionReadbackR24.check(retirement(m.spec)==null);
            current.add(m);
        }
        List<Object> extra=new ArrayList<>();
        for(int i=0;i<lanes.length;i++){
            Map<String,Object> trial=lanes[i].finish(pending,current);
            if(trial==null)continue;
            if(i==0)records.put(InductionLedgerR24.KEY,trial);
            else extra.add(trial);
        }
        if(!extra.isEmpty())records.put(KEY,extra);
    }
    Map<String,Object> snapshot(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put(InductionLedgerR24.KEY,lanes[0].snapshot());
        Map<String,Object> extra=new LinkedHashMap<>();
        extra.put("version",ABI);
        for(int i=1;i<lanes.length;i++)extra.put("offset"+OFFSET[i],lanes[i].snapshot());
        extra.put("binding",StatsR27.sha256(JsonR27.write(Arrays.asList(m.get(InductionLedgerR24.KEY),extra))));
        m.put(KEY,extra);
        return m;
    }
    @SuppressWarnings("unchecked")
    static DiscoveryCohortR24 restore(Map<String,Object> source){
        Object primary=source.get(InductionLedgerR24.KEY);
        if(!source.containsKey(KEY))
            return new DiscoveryCohortR24(InductionLedgerR24.restore(primary),new InductionLedgerR24(3),new InductionLedgerR24(7));
        Map<String,Object> m=new LinkedHashMap<>((Map<String,Object>)source.get(KEY));
        Object seal=m.remove("binding");
        if(!ABI.equals(m.get("version"))||!StatsR27.sha256(JsonR27.write(Arrays.asList(primary,m))).equals(seal)
                ||primary==null||m.get("offset3")==null||m.get("offset7")==null)
            throw new IllegalStateException("R24_INDUCTION_CHANNEL_BINDING");
        return new DiscoveryCohortR24(InductionLedgerR24.restore(primary),
                InductionLedgerR24.restore(m.get("offset3"),3),InductionLedgerR24.restore(m.get("offset7"),7));
    }
}
