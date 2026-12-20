package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** GC01. Only an exact beta-only descendant can spend a calibration
 * result. Persist the complete parent and child projections separately
 * from observation metadata. A birth is not a training receipt. */
final class ActChangeR24 {
    static final String KEY="temperatureActionR24",OP="RESEARCH_TEMPERATURE",VERSION="R13_POLICY_1";
    static final String FEEDBACK="MATRIX:FEEDBACK",ERROR="MATRIX:STUDENT_ERROR";
    static boolean applies(PolicySpecR27 child,String view){
        return "R13".equals(view)||child.meta!=null&&OP.equals(child.meta.operator)&&(FEEDBACK.equals(view)||ERROR.equals(view));
    }
    static Map<String,Object> snapshot(PolicySpecR27 p){
        Map<String,Object> business=new LinkedHashMap<>();
        business.put("policyHash",p.policyHash());business.put("program",p.canonical());
        business.put("position",p.position);business.put("temperature",p.temperature);
        business.put("fitTemperature",p.fitTemperature);
        Map<String,Object> record=new LinkedHashMap<>();
        record.put("version",VERSION);record.put("businessFields",business);
        return record;
    }
    static void unchanged(Map<?,?> before,Map<?,?> after,PolicySpecR27 expected){
        for(Map<?,?> r:Arrays.asList(before,after)){
            equal(VERSION,r.get("version"),"POLICY_VERSION");
            equal(JsonR27.write(snapshot(expected).get("businessFields")),JsonR27.write(map(r.get("businessFields"))),"POLICY_MUTATION");
        }
    }
    static PolicySpecR27 lockedPolicy(String key,String raw){
        PolicySpecR27 expected=PolicySpecR27.parse(raw);
        equal(key,expected.policyHash(),"POLICY_KEY");
        Map<?,?> source=map(JsonR27.parse(raw));
        for(Map.Entry<String,Object> field:expected.executable().entrySet())
            equal(JsonR27.write(field.getValue()),JsonR27.write(source.get(field.getKey())),"POLICY_FIELDS");
        return expected;
    }
    private static PolicySpecR27 find(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT CASE WHEN length(spec_json)<=262144 THEN spec_json END FROM r27_policy WHERE policy_hash=?",
                new String[]{key})){
            if(!c.moveToFirst())return null;
            check(!c.isNull(0),"TRUNCATED_POLICY");
            return lockedPolicy(key,c.getString(0));
        }
    }
    // Both reads share the ordinary birth transaction. A previously unseen
    // rejection may acquire a historical row, but never a different program.
    static void refusal(ResearchWriteQueueR27.Batch b,PolicySpecR27 child){
        if(child.meta==null||!OP.equals(child.meta.operator)||child.meta.parents.size()!=1)return;
        String parent=child.meta.parents.get(0),key=child.policyHash();
        final PolicySpecR27[] prior=new PolicySpecR27[2];
        b.guardBefore(db->{
            prior[0]=find(db,parent);prior[1]=find(db,key);
            return 0;
        });
        b.guardAfter(db->{
            PolicySpecR27 now=find(db,parent),candidate=find(db,key);
            check((prior[0]==null)==(now==null),"PARENT_CHANGED");
            if(now!=null)unchanged(snapshot(prior[0]),snapshot(now),prior[0]);
            check(prior[1]==null||candidate!=null,"CANDIDATE_REMOVED");
            if(candidate!=null)unchanged(snapshot(prior[1]==null?child:prior[1]),snapshot(candidate),child);
            return 0;
        });
    }
    static Map<String,Object> record(PolicySpecR27 base,PolicySpecR27 child,Map<?,?> ledger){
        check(!SetIntersectionPolicyR30.exact(base)&&child.meta!=null&&OP.equals(child.meta.operator)&&
                Collections.singletonList(base.policyHash()).equals(child.meta.parents),"TEMPERATURE_PARENT");
        equal(base.policyHash(),ledger.get("parentHash"),"TEMPERATURE_ORIGINAL");
        check(base.position==number(ledger.get("position")),"TEMPERATURE_POSITION");
        @SuppressWarnings("unchecked") ResearchObservatoryR30R1.CalibrationR19 score=
                ResearchObservatoryR30R1.calibrationR19((Map<String,Object>)ledger);
        check(score!=null&&score.actionable(),"TEMPERATURE_SUPPORT");
        ActLedgerR24.Decision d=new ActLedgerR24.Decision(ledger,score.weighted.signum(),false);
        PolicySpecR27 wanted=new PolicySpecR27(base.ast,base.position,base.rule,base.program,base.threshold,base.rate,d.next,false,
                base.lr,base.forget,child.meta);
        check(d.next!=d.fitted&&!base.policyHash().equals(child.policyHash())&&wanted.canonical().equals(child.canonical()),
                "TEMPERATURE_NOT_EXACT_CHILD");
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("change","INVERSE_TEMPERATURE_ONLY");m.put("prior",snapshot(base));m.put("child",snapshot(child));
        m.put("priorFittedBeta",d.fitted);m.put("nextBeta",d.next);m.put("temperatureFactor",d.factor);
        m.put("parentEvent",d.eventHash);m.put("weightedError",score.weighted.doubleValue());
        return m;
    }
    static Map<String,Object> verify(SQLiteDatabase db,PolicySpecR27 child,String view,String run,Map<?,?> plan,
                                     String original,int generation,String proposal){
        String parent=hash(plan.get("beforeHash"));
        Map<?,?> views=map(plan.get("sourceViews"));
        boolean chart="R13".equals(view);
        check(view.equals(views.get(run))&&(chart?views.size()==1:
                views.size()==2&&views.containsValue(FEEDBACK)&&views.containsValue(ERROR)),"TEMPERATURE_OWNERS");
        PolicySpecR27 p;
        try(Cursor q=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND length(spec_json)<=262144",
                new String[]{parent})){
            check(q.moveToFirst()&&!q.isNull(0),"MISSING_ORIGINAL_PARENT");
            p=lockedPolicy(parent,q.getString(0));
        }
        Map<?,?> frame=map(map(JsonR27.parse(original)).get("frame"));
        Map<?,?> ledger=map((chart?frame:map(frame.get("details"))).get(ActLedgerR24.KEY));
        Map<String,Object> change=record(p,child,ledger);
        Map<?,?> candidate=map(plan.get(KEY));
        unchanged(map(candidate.get("prior")),map(change.get("prior")),p);
        unchanged(map(candidate.get("child")),map(change.get("child")),child);
        equal(JsonR27.write(change),JsonR27.write(candidate),"TEMPERATURE_PLAN");
        Map<String,Object> receipt=new LinkedHashMap<>();
        receipt.put("source",run);receipt.put("view",view);receipt.put("transition",change);
        receipt.put("nextTrainingId",StudyOutcomeR24.id(proposal,child.policyHash(),hash(plan.get("datasetHash")),generation));
        return receipt;
    }
    static void audit(SQLiteDatabase db,Map<String,Object> row,String view){
        if(!"R13".equals(view)&&!FEEDBACK.equals(view)&&!ERROR.equals(view))return;
        PolicySpecR27 child=lockedPolicy(hash(row.get("child")),(String)row.get("policy_spec"));
        if(!applies(child,view))return;
        Map<?,?> typed=map(ReportResearchConsumptionR343.json(row,"payload").get("resultContractR31"));
        Map<?,?> plan=map(ReportResearchConsumptionR343.json(row,"proposal_payload").get("actionContractR31"));
        Map<String,Object> verified=verify(db,child,view,hash(row.get("run")),plan,(String)row.get("original"),
                Math.toIntExact(number(row.get("generation"))),hash(row.get("proposal")));
        equal(JsonR27.write(verified),JsonR27.write(typed.get(KEY)),"TEMPERATURE_CONSUMPTION");
    }
}
