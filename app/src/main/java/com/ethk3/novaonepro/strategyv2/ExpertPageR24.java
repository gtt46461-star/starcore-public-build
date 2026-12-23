package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** The expert denominator is prescriptions, not surviving joins. A single
 * production pass has a finite frontier, even if new proposals keep arriving.
 * The independent audit reader pages all candidates on one read snapshot. */
final class ExpertPageR24 {
    private static final String PANEL="R24_EXPERT_PRESCRIPTION_CURSOR",KEY=BuildConfig.SOURCE_COMMIT_R26;
    private static final String DOC="CASE WHEN length(CAST(proposal_json AS BLOB))<=262144 THEN proposal_json END";
    private static final String PROG="CASE WHEN length(CAST(spec_json AS BLOB))<=262144 THEN spec_json END";
    private static final int PAGE=16,COMPARISONS=4;
    private static final String ROWS="SELECT rowid,generation,expert,"+DOC+",policy_hash,recorded_at FROM r27_expert_proposal";
    static final class Row {
        final Map<String,Object> record=map();
        final long id;
        final int generation;
        final String expert,doc,child;
        PolicySpecR27 p,a;
        boolean original;
        Row(Cursor q){
            id=q.getLong(0);generation=q.getInt(1);expert=q.getString(2);doc=q.getString(3);child=q.getString(4);
            record.put("prescriptionRow",id);record.put("generation",generation);record.put("expert",expert);
            record.put("childHash",child);record.put("recordedAt",q.getLong(5));
        }
        void status(String reason){record.put("audit",reason);}
        void resolve(SQLiteDatabase db,String evaluationData,boolean full){
            try{follow(db,evaluationData,full);}
            catch(IllegalArgumentException|ClassCastException|IndexOutOfBoundsException broken){status("INVALID_ORIGINAL");p=a=null;}
        }
        void follow(SQLiteDatabase db,String evaluationData,boolean full){
            if(doc==null){status("OVERSIZE_ORIGINAL");return;}
            String ticket=StatsR27.sha256(doc);
            Map<String,Object> m=PruneLinkR24.decode(doc);
            record.put("ticket",ticket);
            if(full)record.put("prescription",m);
            if(!expert.equals(m.get("expert"))||!Objects.equals(child,m.get("policyHash"))){status("PRESCRIPTION_CHANGED");return;}
            for(String key:Arrays.asList("failureCluster","hypothesis","structuralChange","mechanism","refutation")){
                String raw=PruneLinkR24.text(m,key);
                record.put(key,full||raw.length()<=128?raw:raw.substring(0,128));
            }
            Map<?,?> src=m.get("sourceInputs") instanceof Map?(Map<?,?>)m.get("sourceInputs"):Collections.emptyMap();
            original=ExpertTraceR24.VERSION.equals(src.get("version"));
            for(String key:Arrays.asList("datasetHash","chance","sourceRunR09","draw","ordinal","source"))record.put(key,src.get(key));
            if(child==null){status("NO_PROGRAM");return;}
            if(original){
                String source=PruneLinkR24.text(src,"source"),data=PruneLinkR24.text(src,"datasetHash");
                PolicySpecR27 proposed=ExpertOriginR24.read(PruneLinkR24.text(src,"program"));
                if(!child.equals(proposed.policyHash())||PruneLinkR24.value(src,"generation")!=generation||
                        !proposed.ast.toString().equals(m.get("executableAst"))){status("WRONG_PROGRAM");return;}
                if(!gate(db,ticket,source,data))return;
                if(evaluationData!=null&&(!data.equals(evaluationData)||!source.equals(KEY))){status("OTHER_SCOPE");return;}
                evaluationData=data;
            }
            String data;
            try(Cursor q=db.rawQuery("SELECT "+PROG+",dataset_hash,birth_generation,state,substr(state_reason,1,256) "+
                    "FROM r27_policy WHERE policy_hash=?",new String[]{child})){
                if(!q.moveToFirst()){status("NO_POLICY_RECORD");return;}
                data=q.getString(1);record.put("datasetHash",data);record.put("stage",q.getString(3));record.put("stageReason",q.getString(4));
                if("REJECTED".equals(q.getString(3))){status("REJECTED");return;}
                if(evaluationData!=null&&!evaluationData.equals(data)||q.getLong(2)!=generation){status("OTHER_BIRTH");return;}
                if(q.isNull(0)){status("CHILD_TOO_LARGE");return;}
                p=ExpertOriginR24.read(q.getString(0));
                if(!p.policyHash().equals(child)||!p.ast.toString().equals(m.get("executableAst"))){status("CHILD_CHANGED");return;}
                if(full)record.put("actualChild",q.getString(0));
            }
            training(db,data);
            if(original&&(src.containsKey("originVersion")||src.containsKey(ExpertOriginR24.KEY))){
                if(!ExpertOriginR24.matches(src,p,expert,generation)){
                    status("EXPERT_ORIGIN_CHANGED");return;
                }
                record.put("originR24",src.get(ExpertOriginR24.KEY));
                record.put("parentsR24",p.meta.parents);
                record.put("contextChampionR24",src.get("contextChampionR24"));
                if(src.containsKey(ExpertSeedR24.KEY)){
                    record.put("position",p.position);
                    record.put(ExpertSeedR24.KEY,src.get(ExpertSeedR24.KEY));
                }
                // A no-parent proposal has no baseline for single-parent
                // credit. A real multi-parent fusion requires every member
                // and its own ablations, never just the first returned row.
                if(p.meta.parents.size()!=1){nonPair(db,data,full);return;}
            }
            lineage(db,data,full);
        }
        boolean gate(SQLiteDatabase db,String ticket,String source,String data){
            if(!SchemaR27.tableExists(db,"r24_expert_gate")){status("GATE_SOURCE_UNAVAILABLE");return false;}
            try(Cursor q=db.rawQuery("SELECT outcome,reason,recorded,proof FROM r24_expert_gate "+
                    "WHERE ticket=? AND source=? AND dataset=? AND generation=? AND child=?",
                    new String[]{ticket,source,data,Integer.toString(generation),child})){
                if(!q.moveToFirst()){status("PENDING_OR_MISSING_GATE");return false;}
                String proof=ExpertTraceR24.proof(ticket,source,data,generation,child,q.getString(0),q.getString(1),q.getLong(2));
                if(!proof.equals(q.getString(3))){status("GATE_PROOF_CHANGED");return false;}
                record.put("gate",q.getString(0));record.put("gateReason",q.getString(1));record.put("gateAt",q.getLong(2));
                if(!"BORN".equals(q.getString(0))){status("NOT_BORN");return false;}
                return true;
            }
        }
        void training(SQLiteDatabase db,String data){
            if(!SchemaR27.tableExists(db,"r27_replay_score")){record.put("training","MISSING_SOURCE");return;}
            Map<String,Object> scores=map();
            try(Cursor q=db.rawQuery("SELECT split,n_sched,n_act,hits,brier,paired_u_mean,computed_at "+
                    "FROM r27_replay_score WHERE policy_hash=? AND dataset_hash=? AND split IN ('H_TRAIN','H_SELECT') ORDER BY split",
                    new String[]{child,data})){
                while(q.moveToNext()){
                    Map<String,Object> x=map();
                    x.put("calendar",q.getLong(1));x.put("active",q.getLong(2));x.put("hits",q.getLong(3));
                    if(!q.isNull(4))x.put("brier",q.getDouble(4));
                    x.put("pairedUtility",q.getDouble(5));x.put("computed",q.getLong(6));
                    scores.put(q.getString(0),x);
                }
            }
            record.put("scores",scores);
            record.put("training",scores.containsKey("H_SELECT")?"DEVELOPMENT_SCORE_RECORDED":
                    scores.containsKey("H_TRAIN")?"TRAIN_SCORE_ONLY":"NO_SCORE_RECORDED");
        }
        // A succession records a frozen comparison, not an ancestor.
        private static final String ANCESTRY="SELECT parent_hash,operator,role FROM r27_lineage "+
                "WHERE child_hash=? AND generation=? AND NOT "+
                "(role='CHAMPION_FROZEN_FOR_CONFIRMATION' AND operator='SUCCESSION') "+
                "ORDER BY parent_hash,role LIMIT 6";
        private void nonPair(SQLiteDatabase db,String data,boolean full){
            Set<String> expected=new LinkedHashSet<>(p.meta.parents);
            try(Cursor q=db.rawQuery(ANCESTRY,new String[]{child,Integer.toString(generation)})){
                while(q.moveToNext()){
                    if(!expected.remove(q.getString(0))||!p.meta.operator.equals(q.getString(1))||
                            !EvolutionLoopR27.role(p.meta.operator).equals(q.getString(2))){
                        status("LINEAGE_CHANGED");return;
                    }
                }
            }
            if(!expected.isEmpty()){status("WAITING_LINEAGE");return;}
            if(p.meta.parents.isEmpty()){
                status(ExpertOriginR24.imported(p)?"VERIFIED_IMPORT_WITHOUT_PAIR":"VERIFIED_DRAFT_WITHOUT_PAIR");
                return;
            }
            List<String> verified=new ArrayList<>();
            for(String id:p.meta.parents){
                try(Cursor q=db.rawQuery("SELECT "+PROG+",birth_generation FROM r27_policy "+
                        "WHERE policy_hash=? AND dataset_hash=?",new String[]{id,data})){
                    if(!q.moveToFirst()||q.isNull(0)){status("PARENT_UNAVAILABLE");return;}
                    PolicySpecR27 parent=ExpertOriginR24.read(q.getString(0));
                    if(!id.equals(parent.policyHash())||parent.position!=p.position||
                            q.getLong(1)>=generation){status("PARENT_CHANGED");return;}
                    if(full)verified.add(q.getString(0));
                }
            }
            if(full)record.put("actualParents",verified);
            record.put("position",p.position);
            status("VERIFIED_FUSION_REQUIRES_JOINT_STUDY");
        }
        void lineage(SQLiteDatabase db,String data,boolean full){
            String parent;
            try(Cursor q=db.rawQuery(ANCESTRY,new String[]{child,Integer.toString(generation)})){
                if(!q.moveToFirst()){status("WAITING_LINEAGE");return;}
                parent=q.getString(0);
                record.put("operator",q.getString(1));record.put("role",q.getString(2));
                if(q.moveToNext()){status("AMBIGUOUS_LINEAGE");return;}
            }
            record.put("parentHash",parent);
            if(original&&(p.meta==null||!Collections.singletonList(parent).equals(p.meta.parents)||
                    !p.meta.operator.equals(record.get("operator"))||p.meta.generation!=generation||
                    (record.containsKey("originR24")&&!EvolutionLoopR27.role(p.meta.operator).equals(record.get("role"))))){
                status("LINEAGE_CHANGED");return;
            }
            try(Cursor q=db.rawQuery("SELECT "+PROG+",birth_generation FROM r27_policy WHERE policy_hash=? AND dataset_hash=?",
                    new String[]{parent,data})){
                if(!q.moveToFirst()||q.isNull(0)){status("PARENT_UNAVAILABLE");return;}
                a=ExpertOriginR24.read(q.getString(0));
                if(BoardProgramR24.root(p)&&(q.getLong(1)>=generation||a.meta==null||
                        q.getLong(1)!=a.meta.generation)){status("PARENT_CHANGED");return;}
                if(full)record.put("actualParent",q.getString(0));
            }
            if(!a.policyHash().equals(parent)||parent.equals(child)){status("PARENT_CHANGED");return;}
            if(p.position!=a.position){status("TARGET_CHANGED");return;}
            record.put("position",p.position);
            if(BoardProgramR24.root(p)||BoardProgramR24.root(a)){
                // Leave the scalar component/ablation checker untouched. It
                // cannot evaluate domain zero or an arbitrary nested board.
                if(!original||!"PARENTED".equals(record.get("originR24"))||
                        !ExpertBoardR24.eligible(a)||!ExpertBoardR24.eligible(p)||
                        !ExpertBoardR24.executable(expert)||"E10".equals(expert)||
                        !ExpertBoardR24.familyLaw(expert,a.ast).equals(BoardPreferenceR24.base(p.ast))){
                    status("UNSUPPORTED_PAIR");return;
                }
                record.put("jointLossR24",ExpertFieldGainR24.ABI);
            }else if(!ResearchStudyTaskR30R1.supported(p)||!ResearchStudyTaskR30R1.supported(a)){
                status("UNSUPPORTED_PAIR");return;
            }
            record.put("changedStructure",!FormulaIdentityR341.structure(p).equals(FormulaIdentityR341.structure(a)));
            status(original?"ORIGINAL_PAIR":"HISTORICAL_PAIR_WITHOUT_GATE_PROOF");
        }
        boolean comparable(){
            return "ORIGINAL_PAIR".equals(record.get("audit"))||
                    "HISTORICAL_PAIR_WITHOUT_GATE_PROOF".equals(record.get("audit"));
        }
    }
    private static long number(SQLiteDatabase db,String sql,String[] args){
        try(Cursor c=db.rawQuery(sql,args)){
            if(!c.moveToFirst())throw new IllegalStateException("R09_NO_DENOMINATOR");return c.getLong(0);
        }
    }
    private static String fingerprint(SQLiteDatabase db){
        StringBuilder k=new StringBuilder();
        for(String table:Arrays.asList("r27_expert_proposal","r27_lineage","r24_expert_gate","r27_policy","r27_replay_score")){
            if(!SchemaR27.tableExists(db,table)){k.append("|missing");continue;}
            // An isolated count and max(rowid) use SQLite's table-size and
            // rightmost-key operations. Combining them scans every document.
            // These owners insert or replace originals. In-place status
            // changes are re-read at every display and action.
            try(Cursor c=db.rawQuery("SELECT (SELECT count(*) FROM "+table+"),"+
                    "coalesce((SELECT max(rowid) FROM "+table+"),0)",null)){
                if(!c.moveToFirst())throw new IllegalStateException("R09_NO_WATERMARK");
                for(int i=0;i<c.getColumnCount();i++)k.append('|').append(c.getLong(i));
            }
        }
        return StatsR27.sha256(k.toString());
    }

    private final long start,fence;
    private final String mark,initial;
    private final SQLiteDatabase db;
    private long end;
    ExpertPageR24(SQLiteDatabase read){
        db=read;mark=fingerprint(db);
        long from=0,through=number(db,"SELECT coalesce(max(rowid),0) FROM r27_expert_proposal",null);
        String snapshot=mark;
        if(SchemaR27.tableExists(db,"r27_chart_cache")){
            try(Cursor q=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id=? AND key=? AND length(payload_json)<1024",
                    new String[]{PANEL,KEY})){
                if(q.moveToFirst()){
                    try{
                        Map<String,Object> prior=PruneLinkR24.decode(q.getString(0));
                        long after=PruneLinkR24.value(prior,"end"),cap=PruneLinkR24.value(prior,"fence"),before=PruneLinkR24.value(prior,"start");
                        String saved=PruneLinkR24.text(prior,"initial");
                        if(before>=0&&after>=before&&after<=cap&&cap<=through&&(after<cap||mark.equals(saved))){
                            from=after<cap?after:before;
                            through=cap;snapshot=saved;
                        }
                    }catch(IllegalArgumentException ignored){/* An unreadable scheduling hint restarts the scan. */}
                }
            }
        }
        start=end=from;fence=through;initial=snapshot;
    }
    String address(){return mark+"|"+start+"|"+fence;}
    Map<String,Object> cursor(){
        Map<String,Object> result=map();result.put("start",start);result.put("end",end);
        result.put("fence",fence);result.put("initial",initial);
        return result;
    }
    static void advance(ResearchWriteQueueR27.Batch batch,Map<String,Object> f,long now){
        if(f.get("expertCursorR24") instanceof Map)batch.add("INSERT OR REPLACE INTO r27_chart_cache VALUES(?,?,?,?)",
                PANEL,KEY,JsonR27.write(f.get("expertCursorR24")),now);
    }
    void evaluate(EvalContextR27 ctx,Map<String,Object> f,SortedSet<Long> matches){
        List<Map<String,Object>> records=new ArrayList<>();Set<String> seen=new HashSet<>();
        List<Long> ids=new ArrayList<>();
        try(Cursor q=db.rawQuery("SELECT rowid FROM r27_expert_proposal WHERE rowid>? AND rowid<=? ORDER BY rowid LIMIT "+(PAGE+1),
                new String[]{Long.toString(start),Long.toString(fence)})){
            while(q.moveToNext())ids.add(q.getLong(0));
        }
        for(long id:ids){
            if(records.size()>=PAGE||points(f).size()>=COMPARISONS)break;
            CooperativeContinuationR26.poll();
            Row row=load(db,id);
            row.resolve(db,ctx.data.datasetHash,false);
            end=row.id;records.add(row.record);
            if(!row.comparable())continue;
            String pair=row.a.policyHash()+"|"+row.child;
            if(!seen.add(pair)){row.status("REPEATED_EXPERIMENT");continue;}
            Map<String,Object> result=compare(row,ctx,matches);
            points(f).add(result);
        }
        if(records.size()==ids.size())end=fence;
        f.put("expertCursorR24",cursor());f.put("auditedProposalsR24",records);
        f.put("proposalsOnPage",records.size());f.put("moreProposals",end<fence);
        f.put("recordedExpertProposals",number(db,"SELECT count(*) FROM r27_expert_proposal",null));
        f.put("denominator","ALL_PRESCRIPTIONS_BY_STABLE_ROW; CREDIT_PER_VERIFIED_SAME_POSITION_SELECT_PAIR");
    }
    private static Row load(SQLiteDatabase db,long id){
        try(Cursor q=db.rawQuery(ROWS+" WHERE rowid=?",new String[]{Long.toString(id)})){
            if(!q.moveToFirst())throw new ResearchStoreR30R1.StaleResearch();
            return new Row(q);
        }
    }
    private static Map<String,Object> compare(Row row,EvalContextR27 ctx,SortedSet<Long> matches){
        String parent=row.a.policyHash(),child=row.child;
        var board=BoardProgramR24.root(row.p)?new ExpertFieldGainR24(row.a,row.p,ctx):null;
        ResearchGainR30R1 gain=board==null?FusionStudyR30R1.gain(row.a,row.p,ctx):board.gain;
        if(matches!=null)gain.addMatchedOrdinalsR24(matches);
        Map<String,Object> out=point(row.expert+" · "+row.id,null,0,
                (board==null?"":board.describe()+"\n")+"同目标 SELECT 期配对损失差，父代减子代\n父 "+parent+"\n子 "+child+
                "\n处方 "+row.record.get("ticket")+"\n"+row.record.get("hypothesis")+"\n反证 "+row.record.get("refutation"));
        estimate(out,gain,1);
        if(board!=null){
            out.put("jointLossR24",ExpertFieldGainR24.ABI);
            out.put("matchedBoards",board.paired);out.put("rankedBoards",board.bothRanked);
            out.put("siteDifferences",board.different);
            List<Integer> counts=new ArrayList<>();
            for(int j=0;j<10;j++){counts.add(board.parentChoices[j]);counts.add(board.childChoices[j]);}
            out.put("siteChoicesR24",counts);
            List<Integer> field=new ArrayList<>(100);
            for(int value:board.matrix)field.add(value);
            out.put("sitePairsR24",field);
        }
        out.put("expert",row.expert);out.put("parentHash",parent);out.put("childHash",child);
        out.put("actualAst",row.p.ast.toString());out.put("position",row.p.position);
        out.put("prescriptionRow",row.id);out.put("ticket",row.record.get("ticket"));
        out.put("structural",row.record.get("changedStructure"));
        out.put("gateVerifiedR24",row.original);return out;
    }

    static void validate(SQLiteDatabase db,EvalContextR27 ctx,Map<String,Object> frame){
        List<?> selected=points(frame);
        if(selected.isEmpty()||selected.size()>COMPARISONS)throw new IllegalArgumentException("R09_EMPTY_OR_UNBOUNDED");
        Set<String> trials=new HashSet<>();
        for(Object raw:selected){
            Map<String,Object> point=PruneLinkR24.map(raw);
            Row row=load(db,PruneLinkR24.value(point,"prescriptionRow"));
            row.resolve(db,ctx.data.datasetHash,false);
            if(!row.comparable()||!trials.add(row.a.policyHash()+"|"+row.child))
                throw new IllegalArgumentException("R09_PAIR_CHANGED");
            if(!JsonR27.write(compare(row,ctx,null)).equals(JsonR27.write(point)))
                throw new IllegalArgumentException("R09_OUTCOME_CHANGED");
        }
    }
    static void page(SQLiteDatabase db,Map<String,Object> frame,String filter,long from,int limit){
        boolean all=filter==null||filter.isEmpty();
        String where=all?"":" WHERE (expert=? OR policy_hash=? OR cast(rowid AS TEXT)=?)";
        String[] args=all?null:new String[]{filter,filter,filter};
        long total=number(db,"SELECT count(*) FROM r27_expert_proposal"+where,args);
        List<Object> records=new ArrayList<>();
        try(Cursor q=db.rawQuery(ROWS+where+" ORDER BY rowid DESC LIMIT "+limit+" OFFSET "+from,args)){
            while(q.moveToNext()){
                Row row=new Row(q);row.resolve(db,null,true);records.add(row.record);
            }
        }
        frame.put("totalRows",total);frame.put("pageRows",(long)records.size());frame.put("moreOriginals",total>from+records.size());
        frame.put("sourceRecords",records);frame.put("formalReadOnly",false);
        frame.put("status",records.isEmpty()?"EMPTY":"READ_ONLY");
    }
}
