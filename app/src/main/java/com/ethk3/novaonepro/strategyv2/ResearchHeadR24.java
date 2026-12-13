package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import java.util.concurrent.CancellationException;

/** A scheduling hint is not a current reason. Bind every view to its actual
 * owner, immutable observation and exact dependencies before displaying it. */
public final class ResearchHeadR24 {
    private ResearchHeadR24(){}
    private static final String SOURCE=BuildConfig.SOURCE_COMMIT_R26;
    private static final String METHOD="ResearchObservatoryR30R1.step";
    private static final String WAIT="WAITING_STUDENT_DATASET";
    private static final String MARK="HEAD_OBSERVATION_R24";
    private static final String PRODUCER=StatsR27.sha256("RESEARCH_OBSERVATORY_SOURCE_ONLY");
    static boolean needsStudent(String id){
        switch(id){
            case "R05":case "R07":case "R08":case "R12":case "R13":return true;
            default:return false;
        }
    }
    static String key(String id,String dataset,long revision,String studentHash,String receiptHash){
        return StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|HEAD_R24|"+id+'|'+dataset+'|'+revision+'|'
                +studentHash+'|'+receiptHash+'|'+FrozenConfirmationR30.currentSemantics()+'|'+SOURCE);
    }
    static String decision(Map<?,?> frame){
        if(Boolean.TRUE.equals(frame.get("formalReadOnly")))return "FORMAL_READ_ONLY";
        if(Boolean.TRUE.equals(frame.get("usableResearchProduct")))return "PRODUCED";
        String reason=String.valueOf(frame.get("reason"));
        if(reason.contains("PARENT")||reason.contains("STUDENT"))return "WAITING_STUDENT";
        return "BLOCKED_DEPENDENCY".equals(frame.get("status"))?"WAITING_SOURCE":"INSUFFICIENT";
    }
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("R24_HEAD_NOT_PROVEN");}
    private static String hash(Object raw){
        require(raw instanceof String&&((String)raw).matches("[a-f0-9]{64}"));
        return (String)raw;
    }
    private static Map<?,?> object(Object raw){require(raw instanceof Map);return (Map<?,?>)raw;}
    private static String reason(Map<?,?> frame){return frame.containsKey("reason")?String.valueOf(frame.get("reason")):"";}
    private static void same(long n,Object v){require(v instanceof Number&&n==((Number)v).longValue()&&n==((Number)v).doubleValue());}
    private static final class Owner {
        final String dataset;
        final long revision,start,end;
        Owner(String d,long r,long s,long e){dataset=hash(d);revision=r;start=s;end=e;require(start<=end&&revision>=0);}
        static Owner get(SQLiteDatabase db,String active,CancellationSignal signal){
            String sql="SELECT d.dataset_hash,d.to_issue,d.built_at,p.source_revision,p.from_ordinal,p.through_ordinal,p.run_id "
                    +"FROM r27_replay_dataset d JOIN r30r1_analysis_run p ON d.dataset_hash=p.dataset_hash "
                    +"WHERE p.status='INPUT_DATASET_PINNED' AND p.role='SELECT' "
                    +(active!=null?"AND d.dataset_hash=? ":"")
                    +"ORDER BY d.to_issue DESC,d.built_at DESC,p.source_revision DESC LIMIT 2";
            try(Cursor q=db.rawQuery(sql,active==null?null:new String[]{active},signal)){
                if(!q.moveToFirst())return null;
                Owner o=new Owner(q.getString(0),q.getLong(3),q.getLong(4),q.getLong(5));
                String end=q.getString(1);long built=q.getLong(2);
                require(ResearchInputPinR30R1.id(o.dataset,o.revision).equals(q.getString(6)));
                if(q.moveToNext()&&Objects.equals(end,q.getString(1))&&built==q.getLong(2)&&!o.dataset.equals(q.getString(0)))return null;
                require(ResearchInputPinR30R1.admittedRevisionR341(db,o.dataset)==o.revision);
                return o;
            }
        }
    }
    private static String active(SQLiteDatabase db,CancellationSignal signal){
        try(Cursor q=db.rawQuery("SELECT dataset_hash FROM r27_evolution_cursor WHERE loop=?",new String[]{RuntimeR27.LOOP},signal)){
            return !q.moveToFirst()||q.isNull(0)?null:hash(q.getString(0));
        }
    }
    private static Map<String,Object> pending(ResearchGraphSpecsR30R1.Spec spec){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("view_id",spec.id);
        out.put("verified",false);
        out.put("authority","CURRENT_REASON_UNKNOWN");
        return out;
    }
    /** A page may share owner checks. Each item still requires its own original. */
    public static final class Reader {
        private final SQLiteDatabase db;
        private boolean loaded;
        private Owner latest,student;
        private String cursor;
        public Reader(SQLiteDatabase db){this.db=db;}
        private void load(CancellationSignal signal){
            if(loaded)return;
            latest=Owner.get(db,null,signal);
            cursor=active(db,signal);
            student=cursor==null?null:latest!=null&&cursor.equals(latest.dataset)?latest:Owner.get(db,cursor,signal);
            loaded=true;
        }
        boolean matrix(String kind,Map<?,?> hint){
            if(hint==null)return false;
            try{
                load(null);
                Owner owner=MatrixResearchR30R1.SOURCE_ONLY_KINDS_R31.contains(kind)?latest:student;
                if(owner==null)return false;
                String identity=hash(hint.get("inputIdentity"));
                if("PRODUCED".equals(hint.get("statusR31")))
                    return MatrixAuthorityR24.canSkip(db,kind,identity,hint,owner.dataset,owner.revision);
                return MatrixAuthorityR24.waiting(db,kind,hint,owner.dataset,owner.revision);
            }catch(CancellationException|OperationCanceledException e){throw e;}
            catch(RuntimeException unverified){return false;}
        }
        public Map<String,Object> read(ResearchGraphSpecsR30R1.Spec spec,CancellationSignal signal){
            Map<String,Object> unknown=pending(spec);
            if("R06".equals(spec.id)){unknown.put("authority","SEPARATE_PAIRED_PRODUCER");return unknown;}
            try{
                load(signal);
                boolean needs=needsStudent(spec.id);
                Owner owner=needs&&cursor!=null?student:latest;
                if(owner==null)return unknown;
                return readVerified(db,spec,owner,needs&&cursor==null,null,signal);
            }catch(CancellationException|OperationCanceledException e){throw e;}
            catch(RuntimeException absent){return unknown;}
        }
    }
    static Map<String,Object> capture(SQLiteDatabase db){
        Reader reader=new Reader(db);Map<String,Object> views=new LinkedHashMap<>();
        for(ResearchGraphSpecsR30R1.Spec s:ResearchGraphSpecsR30R1.ALL){
            Map<String,Object> item=new LinkedHashMap<>(reader.read(s,null));
            item.put("displayR24",VisualProofR24.audit(db,s,item));
            views.put(s.id,item);
        }
        return views;
    }
    private static String waitingKey(String view,Owner owner){
        return key(view,owner.dataset,owner.revision,StatsR27.sha256(""),StatsR27.sha256(WAIT));
    }
    private static String observation(String view,Owner owner){
        return JsonR27.write(Arrays.asList(MARK,view,owner.dataset,owner.revision,owner.start,owner.end,
                SOURCE,FrozenConfirmationR30.currentSemantics(),METHOD,"SELECT",WAIT,waitingKey(view,owner)));
    }
    // Distinct status, no research measure, no source_run and no trainable credit.
    // Repeated scans of the same waiting state reuse its first immutable observation.
    static void appendWait(ResearchWriteQueueR27.Batch batch,SQLiteDatabase db,String view,ReplayDatasetR27 data,long now){
        if(data==null||!needsStudent(view)||active(db,null)!=null)return;
        Owner owner=Owner.get(db,null,null);
        if(owner==null||!data.datasetHash.equals(owner.dataset))return;
        String note=observation(view,owner),hash=StatsR27.sha256(note),dependency=waitingKey(view,owner);
        batch.guardBefore(writer->{
            if(active(writer,null)!=null)throw new ResearchStoreR30R1.StaleResearch();
            ResearchInputPinR30R1.require(writer,owner.dataset,owner.revision);
            ResearchActionSchemaR33.requireReady(writer);
            return 0;
        });
        batch.add("INSERT OR IGNORE INTO r30r1_analysis_run VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",hash,owner.dataset,
                PRODUCER,"SELECT",SOURCE,owner.revision,owner.start,owner.end,hash,MARK,note,now);
        batch.add("INSERT OR REPLACE INTO r33_research_input_head(view_id,dependency_key,state,reason,source_run,"
                +"producer_method,input_hash,output_hash,observed_at) VALUES(?,?,?,?,?,?,?,?,?)",
                view,dependency,"WAITING_STUDENT",WAIT,null,METHOD,hash,null,now);
    }
    static boolean current(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,ReplayDatasetR27 data,
                           long revision,String dependency){
        Owner owner=new Owner(data.datasetHash,revision,data.ordinals[0],data.ordinals[data.size()-1]);
        try{
            Map<?,?> proof=readVerified(db,spec,owner,false,dependency,null);
            return Boolean.TRUE.equals(proof.get("verified"));
        }catch(IllegalArgumentException drift){return false;}
    }
    private static final String MATCH="SELECT h.dependency_key,h.state,h.reason,h.source_run,h.producer_method,"
            +"h.input_hash,h.output_hash,h.observed_at,r.run_id,r.role,r.from_ordinal,r.through_ordinal,r.contract_hash,"
            +"r.status,r.recorded_at,CASE WHEN length(CAST(r.summary_json AS BLOB))<=524288 THEN r.summary_json END,"
            +"m.kind,m.evaluated_calendar_issues FROM r33_research_input_head h "
            +"JOIN r30r1_analysis_run r ON r.run_id=coalesce(h.source_run,h.input_hash) "
            +"LEFT JOIN r30r1_research_measure m ON m.run_id=r.run_id AND m.measure_key=h.view_id "
            +"AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal AND m.parent_hash=r.policy_hash "
            +"AND m.payload_json=r.summary_json AND m.block_id='PREDECLARED_RESEARCH_OR_READONLY_FORMAL_SCOPE' "
            +"WHERE h.view_id=? AND r.policy_hash=? AND r.dataset_hash=? AND r.source_revision=? AND r.source_commit=? "
            +"AND ("+ResearchInputPinR30R1.validRunSql("r")+")";
    private static Map<String,Object> readVerified(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,Owner owner,
                                                   boolean waitingOnly,String expected,CancellationSignal signal){
        String view=spec.id;
        String[] args={view,PRODUCER,owner.dataset,String.valueOf(owner.revision),SOURCE};
        try(Cursor c=db.rawQuery(MATCH,args,signal)){
            if(!c.moveToFirst())return pending(spec);
            String dep=hash(c.getString(0)),state=c.getString(1),reason=c.getString(2),run=c.getString(3);
            String input=hash(c.getString(5)),output=c.getString(6),row=hash(c.getString(8));
            long stamp=c.getLong(7),from=c.getLong(10),to=c.getLong(11),recorded=c.getLong(14);
            String original=c.getString(15);
            require(METHOD.equals(c.getString(4))&&recorded>0&&stamp>=recorded&&input.equals(c.getString(12)));
            require(from>=owner.start&&from<=to&&to<=owner.end&&spec.role.equals(c.getString(9)));
            require(expected==null||expected.equals(dep));
            if(run==null){
                require(waitingOnly&&needsStudent(view)&&"WAITING_STUDENT".equals(state)&&WAIT.equals(reason));
                require(MARK.equals(c.getString(13))&&output==null&&c.isNull(16)&&input.equals(row));
                require(from==owner.start&&to==owner.end&&observation(view,owner).equals(original)
                        &&StatsR27.sha256(original).equals(input)&&waitingKey(view,owner).equals(dep));
            }else{
                require(!waitingOnly&&"COMMITTED".equals(c.getString(13))&&run.equals(row)&&input.equals(output));
                require(spec.measure.equals(c.getString(16))&&!c.isNull(17));
                require(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|"+view+'|'+owner.revision+'|'+input+'|'+SOURCE).equals(run));
                Map<?,?> source,frame;
                if(original!=null){
                    source=object(JsonR27.parse(original));
                    frame=object(source.get("frame"));
                    require(StatsR27.sha256(JsonR27.write(frame)).equals(input));
                }else{
                    ResearchOriginalR335 read=ResearchOriginalR335.read(db,run,signal);
                    source=read.fields;frame=read.headR24;
                    require(input.equals(read.frameHash));
                }
                require(ResearchDenominatorR24.required(frame)==c.getLong(17));
                require(view.equals(source.get("viewId"))&&input.equals(source.get("inputHash")));
                ResearchContractR30R1 contract=new ResearchContractR30R1(owner.dataset,PRODUCER,FrozenConfirmationR30.currentSemantics(),
                        SOURCE,input,ResearchContractR30R1.Role.valueOf(spec.role),from,to,recorded,owner.revision);
                require(JsonR27.write(PairedReplayRunnerR30R1.contractJson(contract)).equals(JsonR27.write(source.get("sourceContract"))));
                require(view.equals(frame.get("viewId"))&&owner.dataset.equals(frame.get("datasetHash"))&&spec.role.equals(frame.get("role")));
                same(from,frame.get("fromOrdinal"));same(to,frame.get("throughOrdinal"));
                require(reason(frame).equals(reason)&&decision(frame).equals(state));
                require("FORMAL_READ_ONLY".equals(state)==("CONFIRM".equals(spec.role)||"FUTURE".equals(spec.role)));
                require(dep.equals(frame.get("dependencyR24"))&&dep.equals(key(view,owner.dataset,owner.revision,
                        hash(frame.get("studentHashR24")),hash(frame.get("receiptHashR24")))));
            }
            Map<String,Object> result=pending(spec);
            result.put("verified",true);result.put("authority",run==null?"SCHEDULER_OBSERVATION_R24":"COMMITTED_RUN_R24");
            result.put("source_commit",SOURCE);result.put("abi",FrozenConfirmationR30.currentSemantics());
            result.put("dataset_hash",owner.dataset);result.put("source_revision",owner.revision);result.put("role",spec.role);
            result.put("from_ordinal",from);result.put("through_ordinal",to);result.put("dependency_key",dep);
            result.put("state",state);result.put("reason",reason);result.put("source_run",run);
            result.put("producer_method",METHOD);result.put("input_hash",input);result.put("output_hash",output);
            result.put("observation_id",run==null?row:null);result.put("recorded_at",recorded);result.put("observed_at",stamp);
            return result;
        }
    }
}
