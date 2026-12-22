package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** R08 is a label-blind TRAIN decision probe. The second, separately
 * sealed SELECT experiment (R12) may justify a new exploration ticket
 * at a later allocation. Neither observation is a qualification. */
final class MechanismStudyR24 {
    static final String KEY="mechanismExperimentsR24", GENERATOR="I09", OP="MECHANISM_EXTENSION_R24";
    static final double DUPLICATE=.95;
    static final int MIN_COMMON=200;

    @SuppressWarnings("unchecked")
    static Map<String,Object> probe(Map<String,Object> f,EvalContextR27 c,List<PolicySpecR27> ps){
        int end=c.split.trainTo,from=Math.max(0,end-BirthGateR27.PROBE);
        f.put("role","TRAIN");
        f.put("fromOrdinal",c.data.ordinals[from]);f.put("throughOrdinal",c.data.ordinals[end-1]);
        f.put("probeRule","R24_TRAIN_ORIGINAL_TARGET_ACTIVE_K3_JACCARD");
        f.put("nearDuplicate",DUPLICATE);
        BirthGateR27 gate=new BirthGateR27(c.cache,end);
        List<int[]> signatures=new ArrayList<>();
        Set<String> groups=new LinkedHashSet<>();
        for(PolicySpecR27 p:ps){
            CooperativeContinuationR26.poll();
            BirthGateR27.Verdict v=gate.check(p);
            FormulaMechanismR24 key=new FormulaMechanismR24(p);
            int support=v.ok?v.signature.length:0;
            String group=key.substantive?p.position+"/"+key.strategy:"";
            String reason=!v.ok?"GATE_"+v.reason:support==0?"ALL_PASS":!key.substantive?"CONTROL_OR_DESCRIPTOR":
                    groups.contains(group)?"SAME_STRATEGY":"DISTINCT";
            Map<String,Object> row=point(p.policyHash(),v.ok?(double)support:null,end-from,"");
            row.put("position",p.position);row.put("idea",p.meta==null?null:p.meta.idea);
            row.put("activeRows",v.ok?support:null);
            row.put("signatureHash",v.ok?StatsR27.sha256(Arrays.toString(v.signature)):null);
            row.put("gateReason",v.ok?"ACCEPTED_ORIGINAL_GATE":v.reason.name());
            key.describe(row);
            row.put("targetMechanism",group);row.put("probeFrom",f.get("fromOrdinal"));
            row.put("probeThrough",f.get("throughOrdinal"));
            StringBuilder edges=new StringBuilder();
            for(int i=0;i<signatures.size()&&support>0;i++){
                int[] other=signatures.get(i);
                if(other==null||other.length==0||p.position!=ps.get(i).position)continue;
                double similarity=BirthGateR27.jaccard(other,v.signature);
                Map<String,Object> e=map();e.put("from",p.policyHash());e.put("to",ps.get(i).policyHash());
                e.put("position",p.position);e.put("similarity",similarity);e.put("label","Jaccard="+similarity);
                e.put("support",Arrays.asList(support,other.length));
                ((List<Object>)f.get("edges")).add(e);
                edges.append(" · 与 ").append(ps.get(i).policyHash(),0,8).append(" 的 Jaccard ").append(similarity);
                if(similarity>=DUPLICATE&&"DISTINCT".equals(reason))reason="SAME_BEHAVIOR";
            }
            if("DISTINCT".equals(reason))groups.add(group);
            signatures.add(v.ok?v.signature:null);
            row.put("statusR24",reason);
            row.put("details",(p.position==0?"十位联选":"位置 "+p.position)+" · "+key.relation+" · TRAIN "+f.get("fromOrdinal")+"…"+
                    f.get("throughOrdinal")+" · 签名支持 "+(v.ok?Integer.toString(support):"不可用")+
                    " / "+(end-from)+" · "+reason+edges+"。探针仅比较行为。");
            points(f).add(row);
        }
        f.put("distinctSupportedMechanisms",groups.size());
        return ps.isEmpty()?blocked(f,"TRAIN_PROBE_REQUIRES_ORIGINAL_PROGRAMS"):f;
    }

    static PolicySpecR27 original(SQLiteDatabase db,String dataset,String hash){
        try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=? "+
                "AND length(CAST(spec_json AS BLOB))<=262144",new String[]{hash,dataset})){
            require(q.moveToFirst(),"MISSING_PROGRAM");
            PolicySpecR27 p=ActChangeR24.lockedPolicy(hash,q.getString(0));
            require(BoardMatrixR24.accepts("OBSERVATORY:R08",p)&&!q.moveToNext(),"UNSUPPORTED_OR_AMBIGUOUS_PROGRAM");
            return p;
        }
    }
    private static void require(boolean test,String why){
        if(!test)throw new IllegalArgumentException("MECHANISM_"+why);
    }
    private static List<?> list(Object o){
        require(o instanceof List,"EXPECTED_LIST");return (List<?>)o;
    }
    private static Map<?,?> row(Object o){
        require(o instanceof Map,"EXPECTED_ROW");return (Map<?,?>)o;
    }
    private static int count(Object o){
        require(o instanceof Number&&((Number)o).doubleValue()==((Number)o).intValue(),"EXPECTED_COUNT");
        return ((Number)o).intValue();
    }

    /** Reconstruct both observations from the canonical programs. Replaying a
     * TRAIN probe never invokes a SELECT trace or the temperature fitter. */
    static List<PolicySpecR27> validate(SQLiteDatabase db,EvalContextR27 c,String view,long revision,
            Map<?,?> f,Cursor r,long preparedAt){
        boolean probe="R08".equals(view);
        int begin=probe?Math.max(0,c.split.trainTo-BirthGateR27.PROBE):c.split.selectFrom;
        int end=probe?c.split.trainTo:c.split.selectTo;
        require((probe?"BEHAVIOR_DIVERSITY":"FUSION_COMPLEMENTARITY").equals(r.getString(9))&&
                r.getLong(6)==c.data.ordinals[begin]&&r.getLong(7)==c.data.ordinals[end-1]&&
                r.getLong(6)==r.getLong(10)&&r.getLong(7)==r.getLong(11)&&r.getString(8).equals(r.getString(12))&&
                r.getLong(5)>0&&r.getLong(5)<=preparedAt&&
                StatsR27.sha256(VERSION+"|R335|"+view+"|"+revision+'|'+r.getString(4)+'|'+BuildConfig.SOURCE_COMMIT_R26)
                        .equals(r.getString(2)),"OWNER");
        List<?> points=list(f.get("points"));
        require(!points.isEmpty()&&points.size()<=(probe?8:1),"POINTS");
        List<PolicySpecR27> ps=new ArrayList<>();
        if(probe){
            Set<String> ids=new HashSet<>();
            for(Object o:points){
                String id=String.valueOf(row(o).get("label"));
                require(ids.add(id),"REPEATED_PROGRAM");
                ps.add(original(db,c.data.datasetHash,id));
            }
        }else{
            List<?> domain=list(f.get(ActionScopeR24.KEY));
            require(domain.size()==3&&!domain.get(0).equals(domain.get(1)),"DOMAIN");
            for(int i=0;i<2;i++)ps.add(original(db,c.data.datasetHash,String.valueOf(domain.get(i))));
        }
        Map<String,Object> expected=compute(view,c,ps,revision);
        for(String key:expected.keySet())
            require(JsonR27.write(expected.get(key)).equals(JsonR27.write(f.get(key))),"REPLAY_"+view+"_"+key);
        return ps;
    }

    final List<PolicySpecR27> eligible=new ArrayList<>();
    final List<PolicySpecR27> children=new ArrayList<>();
    final Map<String,Object> ledger=map();
    final Map<String,Object> proposals=map();
    private final List<String> sources=new ArrayList<>();
    static MechanismStudyR24 join(Map<String,Map<String,Object>> frames,Map<String,String> runs,
            Map<String,String> sourceHashes,List<PolicySpecR27> originals){
        MechanismStudyR24 plan=new MechanismStudyR24();
        Map<String,Object> probe=frames.get("R08"),dev=frames.get("R12");
        if(probe==null||dev==null||originals==null||!Boolean.TRUE.equals(probe.get("usableResearchProduct"))||
                !Boolean.TRUE.equals(dev.get("usableResearchProduct")))return plan;
        Map<?,?> pair=row(list(dev.get("points")).get(0));
        if(!Boolean.TRUE.equals(pair.get("complementaryResearchOnly"))||count(pair.get("bothAct"))<MIN_COMMON||
                count(pair.get("rescuedByLeft"))<1||count(pair.get("rescuedByRight"))<1||
                count(pair.get("missingCalendarIssues"))!=0)return plan;
        List<?> pp=list(probe.get("points"));
        for(int i=0;i<originals.size();i++){
            PolicySpecR27 p=originals.get(i);Map<?,?> point=row(pp.get(i));
            if(!"DISTINCT".equals(point.get("statusR24"))||count(point.get("activeRows"))<MIN_COMMON)continue;
            if(p.policyHash().equals(pair.get("parentA"))||p.policyHash().equals(pair.get("parentB")))plan.eligible.add(p);
        }
        if(plan.eligible.size()!=2||plan.eligible.get(0).position!=plan.eligible.get(1).position||
                new FormulaMechanismR24(plan.eligible.get(0)).strategy.equals(new FormulaMechanismR24(plan.eligible.get(1)).strategy))
            return new MechanismStudyR24();
        for(String id:Arrays.asList("R08","R12")){
            String run=runs.get(id);
            plan.sources.add(run);plan.ledger.put(id,run);plan.ledger.put(id+"Original",sourceHashes.get(run));
        }
        plan.ledger.put("jointActions",pair.get("bothAct"));
        plan.ledger.put("residualCorrelation",pair.get("residualCorrelation"));
        plan.ledger.put("rescuedByLeft",pair.get("rescuedByLeft"));
        plan.ledger.put("rescuedByRight",pair.get("rescuedByRight"));
        plan.ledger.put("proposals",plan.proposals);
        return plan;
    }

    /** Keep the measured parent, grow a second relation from the grammar,
     * and reject any extension which only changes parameters or readout.
     * A private stream leaves neutral generation unchanged if all fail. */
    void prepare(IdeaFamilyR27.Context ctx,long seed){
        children.clear();proposals.clear();
        if(eligible.isEmpty())return;
        StatsR27.SplitMix r=new StatsR27.SplitMix(seed^0x213caf074a0e0193L^ctx.generation);
        Set<String> existing=new HashSet<>();
        for(PolicySpecR27 p:eligible)existing.add(new FormulaMechanismR24(p).strategy);
        String[] relations={"trans1","trans2","crosscond","knn","path_lift","renewal_odds","slot_match"};
        String[] ops={"sub","mul","max","min","add"};
        for(int j=0;j<eligible.size();j++){
            PolicySpecR27 p=eligible.get((j+ctx.generation)%eligible.size());
            if(BoardProgramR24.root(p)){
                if(ctx.board==null)continue;
                var extended=ctx.board.create(r,p,null);
                if(extended==null||!BoardMatrixR24.legal(extended))continue;
                var child=extended.withMeta(IdeaFamilyR27.meta(GENERATOR,OP,ctx.generation,extended.meta.seed,
                        "训练探针异构，开发期双向互补，重新学习十位对应关系，独立验收",p.policyHash()));
                var mechanism=new FormulaMechanismR24(child);
                if(mechanism.substantive&&existing.add(mechanism.strategy))children.add(child);
                continue;
            }
            if(p.ast.depth()+1>ctx.maxDepth)continue;
            for(int attempt=0;attempt<12;attempt++){
                CooperativeContinuationR26.poll();
                long start=r.state;
                Node relation=IdeaFamilyR27.Grow.leaf(relations[r.nextInt(relations.length)],p.position,r);
                if(r.chance(.5))relation=op("zscore",relation);
                Node extension=op(ops[r.nextInt(ops.length)],p.ast,relation);
                PolicySpecR27 child=p.withAst(extension,IdeaFamilyR27.meta(GENERATOR,OP,ctx.generation,start,
                        "训练探针异构，开发期有双向互补，扩展后重新验收",p.policyHash()));
                if(extension.depth()>ctx.maxDepth||!FailureProfileR30.legal(child))continue;
                FormulaMechanismR24 mechanism=new FormulaMechanismR24(child);
                if(!mechanism.substantive||!existing.add(mechanism.strategy))continue;
                children.add(child);break;
            }
        }
    }
    void commission(Map<String,Integer> neutral,Map<String,Integer> applied,Map<String,Object> stats){
        int n=applied.get(GENERATOR)-neutral.get(GENERATOR);
        if(n==0)return;
        require(n>0&&n<=children.size(),"QUOTA");
        ledger.put("neutral",new TreeMap<>(neutral));ledger.put("allocated",new TreeMap<>(applied));
        for(int i=0;i<n;i++){
            PolicySpecR27 child=children.get(i);
            for(PolicySpecR27 p:eligible)if(child.meta.parents.contains(p.policyHash())){
                Map<String,Object> m=map();new FormulaMechanismR24(p).describe(m);
                m.put("position",p.position);m.put("parent",p.policyHash());m.put("child",child.policyHash());
                var boundChild=new FormulaMechanismR24(child);
                m.put("childStrategy",boundChild.strategy);m.put("childTaxonomy",boundChild.taxonomy);m.put("granted",1);
                m.put("born",null);m.put("trained",null);m.put("passes",null);m.put("actions",null);
                proposals.put(child.policyHash(),m);
            }
        }
        require(proposals.size()==n,"UNBOUND_TICKET");stats.put(KEY,ledger);
    }
    void protect(ResearchWriteQueueR27.Batch b,String dataset,long revision){
        if(proposals.isEmpty())return;
        b.guardBefore(db->{
            ResearchInputPinR30R1.require(db,dataset,revision);
            recheck(db,ledger,dataset);
            return 0;
        });
    }

    static void recheck(SQLiteDatabase db,Map<?,?> ledger,String dataset){
        for(String id:Arrays.asList("R08","R12")){
            String run=String.valueOf(ledger.get(id));
            require(ResearchInputPinR30R1.runValid(db,run),"REVOKED_"+id);
            try(Cursor q=db.rawQuery("SELECT r.summary_json FROM r30r1_analysis_run r JOIN r30r1_research_measure m "+
                    "ON r.run_id=m.run_id AND r.summary_json=m.payload_json WHERE r.run_id=? AND m.measure_key=? "+
                    "AND r.dataset_hash=? AND r.status='COMMITTED' AND r.source_commit=? AND length(CAST(r.summary_json AS BLOB))<=262144",
                    new String[]{run,id,dataset,BuildConfig.SOURCE_COMMIT_R26})){
                require(q.moveToFirst()&&StatsR27.sha256(q.getString(0)).equals(ledger.get(id+"Original"))&&!q.moveToNext(),
                        "RECEIPT_"+id);
            }
        }
        for(Object value:row(ledger.get("proposals")).values()){
            Map<?,?> data=row(value);
            PolicySpecR27 p=original(db,dataset,String.valueOf(data.get("parent")));
            require(FormulaMechanismR24.replay(p,data.get("taxonomy")).strategy.equals(data.get("strategyKey")),"REPLACED_PARENT");
        }
    }

    @SuppressWarnings("unchecked")
    static void account(Map<String,Object> stats,List<EvolutionLoopR27.Pending> pending,EvalContextR27 c,boolean replay){
        if(!(stats.get(KEY) instanceof Map))return;
        Map<?,?> all=row(row(stats.get(KEY)).get("proposals"));
        Set<String> accounted=new HashSet<>();
        for(EvolutionLoopR27.Pending p:pending){
            if(p.spec==null||p.spec.meta==null||!OP.equals(p.spec.meta.operator))continue;
            String id=p.spec.policyHash();
            Map<String,Object> m=(Map<String,Object>)all.get(id);
            require(m!=null&&accounted.add(id)&&p.spec.meta.parents.equals(Collections.singletonList(m.get("parent")))
                    &&FormulaMechanismR24.replay(p.spec,m.getOrDefault("childTaxonomy",FormulaMechanismR24.KEY))
                            .strategy.equals(m.get("childStrategy")),"CHILD_ORIGIN");
            if(!replay){
                m.put("born","BORN".equals(p.state)?1:0);m.put("gate",p.state);
                if(!"BORN".equals(p.state))m.put("trained",0);
                else m.put("probeActions",p.sig.length);
                continue;
            }
            boolean trained="BORN".equals(p.state)&&p.trace!=null;
            m.put("trained",trained?1:0);m.put("replayState",p.state);
            if(!trained)continue;
            int actions=0,wins=0,passes=0,missing=0;
            for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
                if(p.trace.skipped[t])missing++;
                else if(p.trace.act[t]){actions++;if(p.trace.hit[t]==1)wins++;}
                else passes++;
            }
            long total=c.data.ordinals[c.split.selectTo-1]-c.data.ordinals[c.split.selectFrom]+1;
            m.put("fromOrdinal",c.data.ordinals[c.split.selectFrom]);
            m.put("throughOrdinal",c.data.ordinals[c.split.selectTo-1]);
            m.put("role","SELECT");m.put("calendar",total);m.put("actions",actions);m.put("wins",wins);
            m.put("passes",passes);m.put("unavailable",missing);
            m.put("gaps",total-(c.split.selectTo-c.split.selectFrom));
        }
        require(accounted.size()==all.size(),"MISSING_OUTCOME");
    }
}
