package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R17 reopens the paired arms and the negative measure. A cache point,
 * an unsuccessful strategy or a signed point estimate alone cannot prune. */
final class MemoryProofR24 {
    static final String KEY="negativeArmR24",VIEW="R17",KIND="FAILED_MECHANISM_MEMORY";
    final String run,path,analysis,originalHash;
    final Map<String,Object> details;
    final Map<?,?> negative;
    final ResearchContractR30R1 c;
    final PolicySpecR27 parent,without;
    final long recorded;
    private MemoryProofR24(SQLiteDatabase db,Cursor q,String run,String dataset,long revision){
        this.run=run;String original=q.getString(0);originalHash=StatsR27.sha256(original);
        details=PruneLinkR24.decode(original);negative=map(JsonR27.parse(q.getString(1)));
        analysis=hash(q.getString(2));recorded=q.getLong(3);
        path=PruneLinkR24.text(details,"componentPath");
        c=PairedReplayRunnerR30R1.contractParse(map(details.get("sourceContract")));
        equal(PruneLinkR24.id(c,analysis,path),run,"MEMORY_RUN");
        equal(PruneLinkR24.PROTOCOL,details.get("protocol"),"MEMORY_PROTOCOL");
        equal(PruneLinkR24.index(run,original,details,analysis),PruneLinkR24.reopen(db,run,original,c.policyHash,path,analysis),"MEMORY_INDEX");
        equal(c.inputHash,MemoryDutyR24.input(dataset,c.policyHash,path,revision),"MEMORY_INPUT");
        check(c.sourceRevision==revision&&c.datasetHash.equals(dataset)&&c.role==ResearchContractR30R1.Role.SELECT&&
                c.abi.equals(FrozenConfirmationR30.currentSemantics())&&c.sourceCommit.equals(BuildConfig.SOURCE_COMMIT_R26)
                &&c.fromOrdinal==q.getLong(4)&&c.throughOrdinal==q.getLong(5)&&c.availableAt<=recorded,"MEMORY_SCOPE");
        equal(c.abi,negative.get("sourceAbi"),"MEMORY_ABI");equal("SELECT",negative.get("role"),"MEMORY_ROLE");
        equal(c.inputHash,negative.get("inputHash"),"MEMORY_ORIGINAL_INPUT");
        equal(MemoryDutyR24.mechanism(c.policyHash,path),negative.get("mechanismHash"),"MEMORY_MECHANISM");
        equal(Boolean.FALSE,negative.get("familyPermanentlyDisabled"),"MEMORY_FAMILY");
        equal(Boolean.TRUE,negative.get("retestAllowedForNewInputs"),"MEMORY_RETEST");
        equal("FAILURE_MEMORY:"+path,q.getString(10),"MEMORY_PATH");
        for(String field:Arrays.asList("sourceContract","loss","componentPath","counterfactualHash","mean","lower95","upper95",
                "completeBlocks","missingIssues","evaluatedIssues","excludedTailIssues","status"))
            equal(JsonR27.write(details.get(field)),JsonR27.write(negative.get(field)),"MEMORY_"+field);
        long evaluated=number(negative.get("evaluatedIssues")),blocks=number(negative.get("completeBlocks"));
        check(Boolean.TRUE.equals(details.get("supported"))&&evaluated>=200&&blocks>=4&&evaluated==blocks*64&&
                number(negative.get("missingIssues"))==0&&number(negative.get("incompleteFullBlocks"))==0&&
                number(negative.get("observedCalendarIssues"))==c.throughOrdinal-c.fromOrdinal+1&&
                number(negative.get("excludedTailIssues"))==c.throughOrdinal-c.fromOrdinal+1-evaluated&&
                q.getLong(6)==evaluated,"MEMORY_SUPPORT");
        int offset=7;
        for(String field:Arrays.asList("mean","lower95","upper95")){
            check(!q.isNull(offset)&&negative.get(field) instanceof Number&&
                    q.getDouble(offset)==JsonR27.num(negative.get(field))&&Double.isFinite(q.getDouble(offset)),"MEMORY_GAIN");
            offset++;
        }
        check(q.getDouble(8)<=q.getDouble(7)&&q.getDouble(7)<=q.getDouble(9)&&q.getDouble(9)<0,"MEMORY_SIGN");
        parent=ActChangeR24.lockedPolicy(c.policyHash,PruneLinkR24.text(details,"parent"));
        without=DirectedResearchPolicyR30R1.counterfactualR31(parent,path,0);
        check(!parent.policyHash().equals(without.policyHash())&&without.position==parent.position&&FailureProfileR30.legal(without)
                &&without.policyHash().equals(details.get("counterfactualHash")),"MEMORY_REMOVAL");
    }
    static MemoryProofR24 read(SQLiteDatabase db,String run,String dataset,long revision){
        try(Cursor q=db.rawQuery("SELECT r.summary_json,m.payload_json,r.contract_hash,r.recorded_at,r.from_ordinal,r.through_ordinal,"+
                "m.evaluated_calendar_issues,m.mean_gain,m.lower95,m.upper95,m.measure_key FROM r30r1_analysis_run r "+
                "JOIN r30r1_research_measure m ON r.run_id=m.run_id AND m.kind='FAILURE_MEMORY' AND m.parent_hash=r.policy_hash "+
                "AND m.block_id='REGISTERED_CALENDAR_BLOCKS' AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal "+
                "WHERE r.run_id=? AND r.dataset_hash=? AND r.source_commit=? AND r.source_revision=? "+
                "AND r.role='SELECT' AND r.status='COMMITTED' AND length(CAST(r.summary_json AS BLOB))<=1179648 "+
                "AND length(CAST(m.payload_json AS BLOB))<=16384 LIMIT 2",
                new String[]{run,dataset,BuildConfig.SOURCE_COMMIT_R26,Long.toString(revision)})){
            check(q.moveToFirst(),"NEGATIVE_MISSING");
            MemoryProofR24 proof=new MemoryProofR24(db,q,run,dataset,revision);
            check(!q.moveToNext(),"NEGATIVE_DUPLICATE");
            return proof;
        }
    }
    ResearchGainR30R1 confirm(EvalContextR27 ctx){
        check(c.fromOrdinal==ctx.data.ordinals[ctx.split.selectFrom]&&c.throughOrdinal==ctx.data.ordinals[ctx.split.selectTo-1],
                "MEMORY_INTERVAL");
        PairedReplayRunnerR30R1 r=PairedReplayRunnerR30R1.restore(PruneLinkR24.text(details,"checkpoint"),ctx);
        check(r.complete()&&PruneLinkR24.PROTOCOL.equals(r.protocol.name())&&r.path.equals(path)&&
                r.parent.policyHash().equals(parent.policyHash())&&r.without.policyHash().equals(without.policyHash()),"MEMORY_ARMS");
        PruneLinkR24.exact(PairedReplayRunnerR30R1.contractJson(r.contract),details.get("sourceContract"),"MEMORY_ORIGINAL");
        ResearchGainR30R1 gain=r.gain();ResearchGainR30R1.Estimate e=gain.estimate();
        check(e.supported()&&e.upper95<0&&e.blockSize==64&&e.missingIssues==0&&e.incompleteFullBlocks==0&&
                e.completeBlocks>=4&&e.evaluatedIssues>=200&&e.loss.name().equals(negative.get("loss"))&&
                analysis.equals(e.analysisContractHash)&&e.evaluatedIssues==number(negative.get("evaluatedIssues"))&&
                e.upper95==JsonR27.num(negative.get("upper95"))&&e.lower95==JsonR27.num(negative.get("lower95"))&&
                e.meanBlockGain==JsonR27.num(negative.get("mean")),"MEMORY_PAIRED");
        PruneLinkR24.exact(gain.blocks(),details.get("blocks"),"MEMORY_BLOCKS");
        return gain;
    }
    private Map<String,Object> signature(){
        Map<String,Object> record=new LinkedHashMap<>();
        record.put("armRun",run);record.put("original",originalHash);record.put("analysis",analysis);
        record.put("mechanism",negative.get("mechanismHash"));record.put("path",path);
        record.put("input",c.inputHash);record.put("recorded",recorded);
        record.put("parent",parent.policyHash());record.put("child",without.policyHash());
        record.put("loss",negative.get("loss"));record.put("direction","WITH_COMPONENT_MINUS_REMOVED_GAIN");
        return record;
    }
    private Map<String,Object> point(SQLiteDatabase db){
        Map<String,Object> p=ResearchObservatoryR30R1.point(parent.policyHash().substring(0,10)+" / "+path,
                negative.get("mean"),number(negative.get("evaluatedIssues")),"同目标移除组件并重训 · 有该组件相对移除后的配对收益");
        p.put("runId",run);p.put("parentHash",c.policyHash);p.put(KEY,signature());
        p.put("negativeContribution",negative);p.put("lower",negative.get("lower95"));p.put("upper",negative.get("upper95"));
        ImprovementStoreR31.readOperatorCost(db,p,c.policyHash,without.policyHash(),c.datasetHash,c.sourceRevision,c.inputHash);
        MemoryDutyR24.numbers(db,p,c,run);
        return p;
    }
    void requirePoint(Map<?,?> p){
        equal(run,p.get("runId"),"MEMORY_POINT");
        equal(c.policyHash,p.get("parentHash"),"MEMORY_POINT_PARENT");
        PruneLinkR24.exact(signature(),p.get(KEY),"MEMORY_SIGNATURE");
        PruneLinkR24.exact(negative,p.get("negativeContribution"),"MEMORY_NEGATIVE");
        for(String[] keys:new String[][]{{"value","mean"},{"n","evaluatedIssues"},{"lower","lower95"},{"upper","upper95"}})
            PruneLinkR24.exact(p.get(keys[0]),negative.get(keys[1]),"MEMORY_POINT_"+keys[0]);
    }
    static void page(SQLiteDatabase db,EvalContextR27 ctx,Map<String,Object> f){
        long revision=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        SortedSet<Long> matched=new TreeSet<>();
        int visited=0,refused=0;List<Object> out=ResearchObservatoryR30R1.points(f);
        List<String> failures=new ArrayList<>();
        try(Cursor q=db.rawQuery("SELECT r.run_id FROM r30r1_analysis_run r JOIN r30r1_research_measure m ON r.run_id=m.run_id "+
                "WHERE m.kind='FAILURE_MEMORY' AND r.dataset_hash=? AND r.source_commit=? AND r.source_revision=? "+
                "AND r.role='SELECT' AND r.status='COMMITTED' ORDER BY r.recorded_at DESC,r.run_id LIMIT 9",
                new String[]{ctx.data.datasetHash,BuildConfig.SOURCE_COMMIT_R26,Long.toString(revision)})){
            while(q.moveToNext()){
                if(visited++==8){f.put("morePairedArms",true);break;}
                CooperativeContinuationR26.poll();
                try{
                    MemoryProofR24 proof=read(db,q.getString(0),ctx.data.datasetHash,revision);
                    ResearchGainR30R1 confirmed=proof.confirm(ctx);
                    out.add(proof.point(db));confirmed.addMatchedOrdinalsR24(matched);
                }catch(IllegalArgumentException invalid){
                    refused++;failures.add(q.getString(0)+":"+ReportResearchConsumptionR343.reason(invalid));
                }
            }
        }
        ResearchDenominatorR24.paired(f,matched);
        f.put("unverifiedArms",refused);f.put("armRejections",failures);f.put("explorationFloor",.25);
        f.put("familyPermanentlyDisabled",false);f.put("protection","PARENT_PRESERVED");
        f.put("cpuSavingsNs",null);f.put("direction","WITH_COMPONENT_MINUS_REMOVED_GAIN");
    }
    static void validate(SQLiteDatabase db,EvalContextR27 ctx,long revision,long available,Map<?,?> frame){
        List<?> points=list(frame.get("points"));Set<String> ids=new HashSet<>();
        check(!points.isEmpty()&&points.size()<=8&&Boolean.FALSE.equals(frame.get("familyPermanentlyDisabled"))&&
                "PARENT_PRESERVED".equals(frame.get("protection")),"MEMORY_DOMAIN");
        for(Object p:points){
            CooperativeContinuationR26.poll();
            String run=hash(map(p).get("runId"));check(ids.add(run),"MEMORY_DUPLICATE");
            MemoryProofR24 t=read(db,run,ctx.data.datasetHash,revision);
            check(t.recorded<=available,"MEMORY_TIME");
            t.confirm(ctx);t.requirePoint(map(p));
        }
    }
    static Map<?,?> selected(PolicySpecR27 child,Map<?,?> frame){
        Map<?,?> found=null;
        for(Object raw:list(frame.get("points"))){
            Map<?,?> p=map(raw),sig=map(p.get(KEY));
            if(!child.policyHash().equals(sig.get("child"))||child.meta==null||
                    !child.meta.parents.equals(Collections.singletonList(sig.get("parent"))))continue;
            check(found==null,"AMBIGUOUS_MEMORY");
            found=p;
        }
        check(found!=null,"MEMORY_NOT_SELECTED");return found;
    }
    static Map<String,Object> use(SQLiteDatabase db,PolicySpecR27 child,Map<?,?> plan,String original,
                                  String proposal,int generation){
        Map<?,?> point=selected(child,map(map(JsonR27.parse(original)).get("frame")));
        String dataset=hash(plan.get("datasetHash"));long revision=number(plan.get("sourceRevision"));
        MemoryProofR24 t=read(db,hash(point.get("runId")),dataset,revision);
        t.requirePoint(point);
        PruneLinkR24.exact(t.signature(),plan.get(KEY),"MEMORY_PLAN");
        check(t.recorded<=number(plan.get("preparedAt"))&&t.c.policyHash.equals(plan.get("beforeHash"))
                &&child.canonical().equals(t.without.canonical())&&child.meta!=null&&"MEASURED_PRUNE".equals(child.meta.operator)
                &&map(plan.get("sourceViews")).size()==1&&map(plan.get("sourceViews")).containsValue(VIEW),"MEMORY_ACTUAL");
        try(Cursor c=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND length(spec_json)<=262144",
                new String[]{t.c.policyHash})){
            check(c.moveToFirst(),"MEMORY_PARENT_ABSENT");
            equal(t.parent.canonical(),ActChangeR24.lockedPolicy(t.c.policyHash,c.getString(0)).canonical(),"MEMORY_PARENT_CHANGED");
        }
        Map<String,Object> receipt=t.signature();
        receipt.put("nextTrainingId",StudyOutcomeR24.id(proposal,child.policyHash(),dataset,generation));
        return receipt;
    }
    static void audit(SQLiteDatabase db,Map<String,Object> row){
        PolicySpecR27 child=ActChangeR24.lockedPolicy(hash(row.get("child")),(String)row.get("policy_spec"));
        Map<?,?> typed=map(ReportResearchConsumptionR343.json(row,"payload").get("resultContractR31"));
        Map<?,?> plan=map(ReportResearchConsumptionR343.json(row,"proposal_payload").get("actionContractR31"));
        PruneLinkR24.exact(use(db,child,plan,(String)row.get("original"),hash(row.get("proposal")),
                Math.toIntExact(number(row.get("generation")))),typed.get(KEY),"MEMORY_SPEND");
    }
}
