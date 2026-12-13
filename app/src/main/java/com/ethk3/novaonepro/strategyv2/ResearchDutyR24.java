package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.io.IOException;
import java.util.*;

/**
 * A receipt of the learner which actually failed a development constraint.
 * Captured at checkpoint commit, before rolling source cleanup. Report exports
 * can reference this receipt but have no entry point to submit or change it.
 * Only an own-policy, unambiguous family observation can take this route.
 */
public final class ResearchDutyR24 {
    private ResearchDutyR24(){}
    public static final String STEP="R24_DEVELOPMENT_FAILURE_1";
    static final String SOURCE="r24_dev_failure", WORK="r24_dev_study", CONFLICT="r24_dev_conflict";
    static final String SCHEMA="R24_DEV_STUDY", OWNER="R26_CANDIDATE_STEP", REASON="COVERAGE_LT_0.15";
    static final int MAX_LAG=5000;
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SOURCE+"(id TEXT PRIMARY KEY NOT NULL,version TEXT NOT NULL,"
                +"abi TEXT NOT NULL,campaign TEXT NOT NULL,policy TEXT NOT NULL,program TEXT NOT NULL,family TEXT NOT NULL,"
                +"snapshot TEXT NOT NULL,checkpoint TEXT NOT NULL,prior TEXT NOT NULL,state_hash TEXT NOT NULL,"
                +"n INTEGER NOT NULL,acts INTEGER NOT NULL,hits INTEGER NOT NULL,last_ordinal INTEGER NOT NULL,"
                +"revealed INTEGER NOT NULL,proof TEXT NOT NULL,UNIQUE(campaign,policy,checkpoint),"
                +"CHECK(n BETWEEN 64 AND 5000 AND hits BETWEEN 0 AND acts AND 100*acts<15*(n-n*3/5)))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WORK+"(id TEXT PRIMARY KEY NOT NULL,status TEXT NOT NULL,"
                +"hypothesis TEXT,campaign TEXT,child TEXT,control TEXT,at INTEGER NOT NULL,"
                +"CHECK(status IN ('WAIT_INDEPENDENT_SELECT','WAIT_ADAPTER','BOUND','CONFLICT')))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CONFLICT+"(id TEXT,original TEXT,other TEXT,noticed INTEGER NOT NULL,"
                +"PRIMARY KEY(id,other))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_dev_queue ON "+SOURCE+"(abi,last_ordinal,id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_dev_progress ON "+WORK+"(status,id)");
        protect(db,SOURCE);
        protect(db,CONFLICT);
    }
    static void protect(SQLiteDatabase db,String name){
        for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+name+"_"+op+
                " BEFORE "+op+" ON "+name+" BEGIN SELECT RAISE(ABORT,'R24_RESEARCH_ORIGINAL_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+name+"_replace BEFORE INSERT ON "+name+
                " WHEN EXISTS(SELECT 1 FROM "+name+" WHERE id=NEW.id"+
                (name.equals(CONFLICT)?" AND other=NEW.other":"")+
                ") BEGIN SELECT RAISE(ABORT,'R24_DUPLICATE_ORIGINAL'); END");
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='"+WORK+"'",null)){
            return c.moveToFirst();
        }
    }
    static boolean hex(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    static String hash(Object... fields){return StatsR27.sha256(JsonR27.write(Arrays.asList(fields)));}
    static void require(boolean ok,String reason){if(!ok)throw new IllegalStateException("R24_STUDY_"+reason);}
    static final class Original {
        final String id,version,abi,campaign,policy,program,family,snapshot,checkpoint,prior,state,proof;
        final int n,acts,hits,support;
        final long through,revealed;
        Original(Cursor c){
            version=c.getString(0);abi=c.getString(1);campaign=c.getString(2);policy=c.getString(3);
            program=c.getString(4);family=c.getString(5);snapshot=c.getString(6);checkpoint=c.getString(7);
            prior=c.getString(8);state=c.getString(9);n=c.getInt(10);acts=c.getInt(11);hits=c.getInt(12);
            through=c.getLong(13);revealed=c.getLong(14);support=n-n*3/5;
            id=hash(SCHEMA,OWNER,campaign,policy,version,abi,snapshot,checkpoint,"capabilities:"+family,
                    through,"SELECT",REASON);
            proof=hash(id,program,prior,state,n,acts,hits,revealed);
        }
        ModelGenomeSU2 checked(){
            require(version!=null&&version.matches("[0-9a-f]{40}")&&!abi.isEmpty()&&hex(snapshot)
                    &&campaign.equals(HashingSU1.fields("R26_CAMPAIGN_V2",snapshot,abi))&&hex(state)
                    &&(prior.isEmpty()||hex(prior))&&revealed>0&&through>=n-1L
                    &&checkpoint.equals(PolicyIdentityR26.sha256("STARCORE_CHECKPOINT_R26_V1|"+policy+"|"+campaign+
                        "|"+prior+"|"+n+"|"+state)),"ORIGINAL_HASH");
            require(n>=64&&n<=5000&&support>=200&&hits>=0&&hits<=acts&&100L*acts<15L*support
                    &&CurrentPolicyR26.matches(program,policy),"ORIGINAL_SELECTION");
            ModelGenomeSU2 parent=ModelGenomeSU2.parse(program);
            require(family.equals(singleFamily(parent))&&parent.bindBirth(snapshot,through).text().equals(program),
                    "ORIGINAL_ROLE");
            return parent;
        }
        ResearchHypothesisR31.Hypothesis hypothesis(){
            return ResearchHypothesisR31.fromFailure(new ResearchHypothesisR31.Failure(policy,proof,
                    ResearchHypothesisR31.mechanismOf(REASON),REASON,"","SELECT",
                    Math.addExact(through,1),through,support,acts/(double)support));
        }
    }
    private static String singleFamily(ModelGenomeSU2 g){
        if(g.members.size()!=1||!"MASS".equals(g.gate)||WarmModelSeedR26.has(g)||StructuralProposalR26.control(g))return null;
        String kind=g.members.get(0).kind;
        return kind.startsWith("R26F")&&FamilyRegistryR26.EXECUTABLE.contains(kind.substring(3))?kind.substring(3):null;
    }

    /** Called only by the owner at the end of the same fenced transaction. */
    static void capture(SQLiteDatabase db,ModelGenomeSU2 g,String campaign,String snapshot,long through,String abi,
                        int samples,int actions,String checkpoint){
        int support=samples-samples*3/5;
        if(support<200||actions*100L>=15L*support||!installed(db))return;
        String family=singleFamily(g);
        if(family==null||!campaign.equals(HashingSU1.fields("R26_CAMPAIGN_V2",snapshot,abi)))return;
        require(db.inTransaction(),"FENCE");
        String q="SELECT ?,f.numerical_abi,f.campaign_id,c.policy_hash,c.canonical_text,?,f.snapshot_hash,"
                +"r.checkpoint_hash,r.parent_hash,r.state_hash,c.cursor,c.val_n,c.val_k,f.source_through,r.created_at"
                +" FROM r26_candidate c JOIN r26_foundry f USING(campaign_id) JOIN r26_checkpoint_receipt r"
                +" ON c.policy_hash=r.policy_hash AND c.campaign_id=r.snapshot_hash AND c.checkpoint_hash=r.checkpoint_hash"
                +" AND c.state_hash=r.state_hash AND c.cursor=r.through_sample"
                +" WHERE c.campaign_id=? AND c.policy_hash=? AND r.checkpoint_hash=? AND f.status='RUNNING'"
                +" AND c.status='DONE' AND r.scope='EXPOSED_HISTORY' AND f.source_through-f.source_first+1=c.cursor"
                +" AND length(f.snapshot)>0 AND f.created_at<=r.created_at";
        Original o;
        try(Cursor c=db.rawQuery(q,new String[]{BuildConfig.SOURCE_COMMIT_R26,family,campaign,g.key(),checkpoint})){
            require(c.moveToFirst(),"SOURCE_RECEIPT");
            o=new Original(c);
            require(o.through==through&&snapshot.equals(o.snapshot)&&abi.equals(o.abi)&&actions==o.acts
                    &&samples==o.n&&g.text().equals(o.program)&&!c.moveToNext(),"SOURCE_MISMATCH");
        }
        ModelGenomeSU2 parent=o.checked();
        try(Cursor c=db.rawQuery("SELECT id,proof FROM "+SOURCE+" WHERE campaign=? AND policy=? AND checkpoint=?",
                new String[]{campaign,o.policy,checkpoint})){
            if(c.moveToFirst()){
                if(!o.proof.equals(c.getString(1)))quarantine(db,c.getString(0),c.getString(1),o.proof);
                return;
            }
        }
        db.execSQL("INSERT INTO "+SOURCE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{o.id,o.version,
                abi,campaign,o.policy,o.program,family,snapshot,checkpoint,o.prior,o.state,samples,actions,o.hits,
                through,o.revealed,o.proof});
        db.execSQL("INSERT INTO "+WORK+"(id,status,at) VALUES(?,?,?)",new Object[]{o.id,
                parent.coverage<1?"WAIT_INDEPENDENT_SELECT":"WAIT_ADAPTER",o.revealed});
    }
    static void quarantine(SQLiteDatabase db,String id,String original,String other){
        db.execSQL("INSERT INTO "+CONFLICT+" SELECT ?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM "+CONFLICT+
                " WHERE id=? AND other=?)",new Object[]{id,original,other,System.currentTimeMillis(),id,other});
        db.execSQL("UPDATE "+WORK+" SET status='CONFLICT' WHERE id=?",new Object[]{id});
    }
    private static final String RECORD="SELECT s.version,s.abi,s.campaign,s.policy,s.program,s.family,s.snapshot,"
            +"s.checkpoint,s.prior,s.state_hash,s.n,s.acts,s.hits,s.last_ordinal,s.revealed,s.id,s.proof"
            +" FROM "+SOURCE+" s JOIN "+WORK+" w USING(id) WHERE w.status='WAIT_INDEPENDENT_SELECT' ";
    private static Original original(Cursor c){
        Original row=new Original(c);
        require(row.id.equals(c.getString(15))&&row.proof.equals(c.getString(16)),"TAMPER");
        return row;
    }
    static final class Study {
        final Original source;
        final ResearchHypothesisR31.Hypothesis h;
        final List<StructuralProposalR26.Proposal> proposals=new ArrayList<>();
        final String metadata;
        Study(Original o,ModelGenomeSU2 parent,String snapshot,long through){
            source=o;
            h=o.hypothesis();
            ResearchHypothesisR31.Registry registry=new ResearchHypothesisR31.Registry();
            registry.register(h);
            List<StructuralProposalR26.Proposal> edit=FailureDirectedResearchR26.routeR31(parent,h);
            require(edit.size()==1&&edit.get(0).genome.coverage>parent.coverage,"MISSING_ADAPTER");
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("schema",SCHEMA);m.put("sourceRole","SELECT");m.put("sourceId",o.id);m.put("sourceOwner",OWNER);
            m.put("executionCommit",o.version);m.put("sourceCheckpoint",o.checkpoint);m.put("parentPolicy",o.policy);
            m.put("failureEvidenceDigest",o.proof);m.put("failureReason",REASON);m.put("failureThrough",o.through);
            m.put("failureActs",o.acts);m.put("failureHits",o.hits);m.put("opportunities",o.support);
            m.put("researchSnapshot",snapshot);m.put("sourceThrough",through);m.put("hypothesisR31",h.json());
            m.put("dispatchR31",registry.dispatch(h));m.put("adapter","R26_FRESH_SELECTOR_RATE");
            m.put("targetRate",edit.get(0).genome.coverage);
            m.put("reject","INCOMPLETE_PAIR_OR_RATE_TARGET_MISSED_OR_NONINCREASE_OR_LOWER_UTILITY");
            m.put("inheritsEvidence",false);
            List<Map<String,Object>> children=new ArrayList<>();
            for(int i=0;i<2;i++){
                ModelGenomeSU2 fresh=(i==0?parent:edit.get(0).genome).bindBirth(snapshot,through);
                String operator=i==0?"PRESERVE_PARENT_STRUCTURE":h.action;
                String category=i==0?"NO_OP":"PARAMETER_VARIANT";
                Map<String,Object> event=new LinkedHashMap<>(m);
                event.put("operator",operator);event.put("category",category);event.put("childPolicy",fresh.key());
                proposals.add(new StructuralProposalR26.Proposal(fresh,o.policy,"FAILURE_GUIDED_V1:"+JsonR27.write(event),category));
                Map<String,Object> arm=new LinkedHashMap<>();
                arm.put("policy",fresh.key());arm.put("operator",operator);arm.put("category",category);
                children.add(arm);
            }
            m.put("children",children);
            metadata=JsonR27.write(m);
        }
        void attach(ModelPublicationR31.Plan plan){
            plan.put("RESEARCH_DUTY",source.id,source.id,source.proof,metadata);
        }
    }

    static Study select(SQLiteDatabase db,String snapshot,FoundryCampaignR26.Snapshot s,String abi,
                        List<FailureDirectedResearchR26.Batch> existing){
        int n=s.draws.length,from=n*3/5;
        if(n-from<200||!installed(db)||!HypothesisStoreR31.canAdmitResearchR31(db,n,existing.size()+1))return null;
        Set<String> occupied=new HashSet<>();
        for(FailureDirectedResearchR26.Batch b:existing)for(StructuralProposalR26.Proposal p:b.proposals)
            occupied.add(p.genome.key());
        String query=RECORD+" AND s.abi=? AND s.last_ordinal>=? AND s.last_ordinal<? AND s.revealed<?"
                +" ORDER BY s.last_ordinal,s.id LIMIT 16";
        try(Cursor c=db.rawQuery(query,new String[]{abi,Long.toString(s.through-MAX_LAG),
                Long.toString(s.ordinal[from]),Long.toString(s.opened[from])})){
            while(c.moveToNext()){
                ExecutionBudgetR26.poll();
                Original o=original(c);
                Study study=new Study(o,o.checked(),snapshot,s.through);
                if(!occupied.contains(study.proposals.get(1).genome.key()))return study;
            }
        }
        return null;
    }
    /** Extend the existing staged-byte check to bind the cutoff to the actual snapshot. */
    static void verifyCutoff(Object[] root,FoundryCampaignR26.Snapshot s)throws IOException{
        int n=s.draws.length,from=n*3/5;
        if(root.length<13||n-from<200||((Number)root[2]).longValue()!=s.through||((Number)root[9]).intValue()!=n
                ||((Number)root[11]).longValue()!=s.ordinal[from]||((Number)root[12]).longValue()!=s.opened[from])
            throw new IOException("R24_STUDY_CUTOFF");
    }
    static Original read(SQLiteDatabase db,String id,String proof){
        try(Cursor c=db.rawQuery(RECORD+" AND s.id=? AND s.proof=?",new String[]{id,proof})){
            require(c.moveToFirst(),"STALE_RECEIPT");
            return original(c);
        }
    }
    static ResearchHypothesisR31.Hypothesis contract(SQLiteDatabase db,Map<String,Object> m){
        Original o=read(db,(String)m.get("sourceId"),(String)m.get("failureEvidenceDigest"));
        require(o.policy.equals(m.get("parentPolicy"))&&REASON.equals(m.get("failureReason"))
                &&"SELECT".equals(m.get("sourceRole"))&&OWNER.equals(m.get("sourceOwner")),"WRONG_ROLE");
        return o.hypothesis();
    }
    static void publish(SQLiteDatabase db,ModelPublicationR31.Plan plan,Object[] root,Object[] item){
        String campaign=(String)root[0],snapshot=(String)root[1];
        long through=((Number)root[2]).longValue();
        int n=((Number)root[9]).intValue();
        Original o=read(db,(String)item[0],(String)item[1]);
        require(plan.count("RESEARCH_DUTY")==1&&db.inTransaction()&&o.abi.equals(root[6])&&through-o.through<=MAX_LAG
                &&o.through<((Number)root[11]).longValue()&&o.revealed<((Number)root[12]).longValue()
                &&plan.now>=o.revealed&&n-n*3/5>=200&&HypothesisStoreR31.canAdmitResearchR31(db,n,1),"BOUNDARY");
        Study study=new Study(o,o.checked(),snapshot,through);
        require(study.metadata.equals(item[2]),"PUBLICATION_CHANGED");
        for(StructuralProposalR26.Proposal p:study.proposals){
            try(Cursor c=db.rawQuery("SELECT 1 FROM r26_evolution WHERE campaign_id=? AND policy_hash=?"
                    +" AND parent=? AND operation=? AND category=?",new String[]{campaign,p.genome.key(),
                    o.policy,p.operation,p.category})){require(c.moveToFirst(),"ATTEMPT");}
        }
        HypothesisStoreR31.registerWithinR31(db,campaign,snapshot,n,(String)root[10],through,study.metadata,plan.now);
        String child=study.proposals.get(1).genome.key(),control=study.proposals.get(0).genome.key();
        try(Cursor c=db.rawQuery("SELECT 1 FROM r31_hypothesis_binding WHERE campaign_id=? AND child_policy=?"
                +" AND hypothesis_id=? AND control_policy=?",new String[]{campaign,child,study.h.id,control})){
            require(c.moveToFirst(),"BINDING");
        }
        db.execSQL("UPDATE "+WORK+" SET status='BOUND',hypothesis=?,campaign=?,child=?,control=?,at=?"
                +" WHERE id=? AND status='WAIT_INDEPENDENT_SELECT'",new Object[]{study.h.id,campaign,child,
                control,plan.now,o.id});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getInt(0)==1,"CAS");}
    }

    static String verdict(String status,String payload,String digest,String canonical){
        if(!"BOUND".equals(status))return status;
        if(payload==null)return "PROGRAM_AWAITS_PAIRED_TRAINING";
        if(!StatsR27.sha256(payload).equals(digest)||canonical==null)return "MISSING_OR_CHANGED_OUTCOME";
        Map<?,?> result=(Map<?,?>)JsonR27.parse(payload);
        if(!"PAIRED_SELECT_COMPLETE".equals(result.get("state")))return String.valueOf(result.get("state"));
        long acts=((Number)result.get("childActs")).longValue(),base=((Number)result.get("controlActs")).longValue();
        long n=((Number)result.get("pairedRows")).longValue();
        double gain=((Number)result.get("pairedUtilityGain")).doubleValue();
        return n>=200&&acts>base&&acts>=n*ModelGenomeSU2.parse(canonical).coverage&&gain>=0?
                "SELECT_SUPPORTS_NEW_CONFIRMATION_ONLY":"DEVELOPMENT_PREDICTION_REFUTED";
    }
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","DEVELOPMENT_ONLY");out.put("reportEnqueues",false);
        if(!installed(db)){out.put("state","SCHEMA_PENDING");return out;}
        Map<String,Long> counts=new TreeMap<>();
        try(Cursor c=db.rawQuery("SELECT status,count(*) FROM "+WORK+" GROUP BY status",null)){
            while(c.moveToNext())counts.put(c.getString(0),c.getLong(1));
        }
        out.put("byStatus",counts);
        List<Map<String,Object>> rows=new ArrayList<>();
        String query="SELECT s.id,s.version,s.family,s.policy,s.checkpoint,s.proof,s.last_ordinal,s.revealed,"
                +"w.status,w.hypothesis,w.campaign,w.child,w.control,o.payload,o.payload_hash,c.canonical_text,"
                +"s.snapshot,s.abi,s.acts,s.n FROM "+WORK+" w JOIN "+SOURCE+" s USING(id)"
                +" LEFT JOIN r31_hypothesis_outcome o ON w.campaign=o.campaign_id AND w.child=o.child_policy"
                +" AND w.hypothesis=o.hypothesis_id AND o.role='SELECT'"
                +" LEFT JOIN r26_candidate c ON w.campaign=c.campaign_id AND w.child=c.policy_hash"
                +" ORDER BY w.at DESC,w.id LIMIT 32";
        try(Cursor c=db.rawQuery(query,null)){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();
                String object="capabilities:"+c.getString(2);
                row.put("objectKey",object);row.put("caseKey",ReportRepairCaseIndexR335.key("R335_CASE_V1",
                        "capabilities",c.getString(2)));row.put("taskId",c.getString(0));row.put("executor",OWNER);
                row.put("executionCommit",c.getString(1));row.put("policy",c.getString(3));
                row.put("checkpoint",c.getString(4));row.put("proof",c.getString(5));row.put("through",c.getLong(6));
                row.put("revealed",c.getLong(7));row.put("status",c.getString(8));row.put("hypothesis",c.getString(9));
                row.put("campaign",c.getString(10));row.put("child",c.getString(11));row.put("control",c.getString(12));
                row.put("outcome",verdict(c.getString(8),c.getString(13),c.getString(14),c.getString(15)));
                row.put("snapshot",c.getString(16));row.put("abi",c.getString(17));row.put("acts",c.getLong(18));
                row.put("opportunities",c.getInt(19)-c.getInt(19)*3/5);row.put("mechanism",REASON);
                row.put("changeClass","PARAMETER_VARIANT");row.put("role","SELECT");
                rows.add(row);
            }
        }
        out.put("recent",rows);
        return out;
    }
}
