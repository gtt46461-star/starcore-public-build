package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;

/** Cheap change detectors for a visible group. These hints can never establish
 * ownership. Only a verified read of the underlying products can do that. */
final class ResearchPageStampR24 {
    private final SQLiteDatabase db;
    private final CancellationSignal stop;
    private final Set<String> tables=new HashSet<>();
    private final Map<String,String> queries=new HashMap<>();
    final Map<String,String> keys=new LinkedHashMap<>();
    final String digest;
    boolean uncertain;

    private String query(String sql,String... args){
        if(stop!=null)stop.throwIfCanceled();
        String k=sql+Arrays.toString(args);
        String cached=queries.get(k);
        if(cached!=null)return cached;
        List<String> rows=new ArrayList<>();
        try(Cursor cursor=db.rawQuery(sql,args.length==0?null:args,stop)){
            while(cursor.moveToNext()){
                for(int i=0;i<cursor.getColumnCount();i++){
                    String s=cursor.isNull(i)?null:cursor.getString(i);
                    if(s!=null&&s.length()>2048)throw new IllegalStateException("RESEARCH_REVISION_LENGTH");
                    rows.add(s);
                }
            }
        }catch(SQLiteException e){
            uncertain=true;
            rows.clear();
            rows.add("UNREADABLE");
        }
        String address=JsonR27.write(rows);
        queries.put(k,address);
        return address;
    }

    private String end(String table,String cols){
        if(!tables.contains(table))return table+"/absent";
        return table+query("SELECT rowid"+(cols.isEmpty()?"":","+cols)+" FROM "+table+" ORDER BY rowid DESC LIMIT 1");
    }
    private void events(List<String> out,String... tables){
        for(String t:tables)out.add(end(t,""));
    }
    private String proof(String view,String input){
        List<String> fields=new ArrayList<>();
        fields.add(view);
        fields.add(BuildConfig.SOURCE_COMMIT_R26);
        if(!VisualProofR24.direct(view)){
            fields.add(input);
            if(tables.contains("r33_research_input_head")){
                fields.add(query("SELECT dependency_key,state,reason,source_run,producer_method,input_hash,output_hash,observed_at "+
                        "FROM r33_research_input_head WHERE view_id=?",view));
            }
            if(tables.contains("r30r1_chart_cache")){
                String sql="SELECT c.frame_id,c.payload_hash,c.updated_at,c.run_id,r.source_commit,r.source_revision,"+
                        "r.dataset_hash,r.role,r.through_ordinal,r.contract_hash,r.status,r.recorded_at "+
                        "FROM r30r1_chart_cache c JOIN r30r1_analysis_run r ON c.run_id=r.run_id WHERE c.view_id=? ";
                fields.add(query(sql+"ORDER BY c.updated_at DESC,c.frame_id LIMIT 1",view));
                if(tables.contains("r33_research_input_head"))
                    fields.add(query(sql+"AND c.run_id=(SELECT source_run FROM r33_research_input_head WHERE view_id=?) "+
                            "ORDER BY c.updated_at DESC,c.frame_id LIMIT 2",view,view));
                if("R06".equals(view))fields.add(VisualProofR24.componentFrame(db,VisualProofR24.student(db,stop),stop));
            }
        }
        switch(view){
            case "R02":fields.add(end("r24_structure_forecast","state,target,score_hash"));events(fields,"draws");break;
            case "R05":case "R06":case "R07":case "R08":case "R10":case "R12":case "R13":case "R17":
                events(fields,"r30r1_proposal","r30r1_consume","r24_study_development","r27_lineage","r27_policy");
                break;
            case "R09":events(fields,"r27_expert_proposal","r24_expert_gate","r27_lineage");break;
            case "R11":case "R18":
                fields.add(end("r30_frozen_confirm","task_key,state,verified,completed_at,registration_state,registration_experiment_id"));
                events(fields,"r30_confirm_trace");
                if("R18".equals(view)){
                    events(fields,"r30r1_proposal","r30r1_consume","r27_policy","r27_certificate","r27_eprocess");
                    fields.add(end("r974_exact_real_receipt","candidate_id,trade_id,proof_hash"));
                }
                break;
            case "R14":
                fields.add(end("r30_model_call","call_key,status,probability_hash,called_at,frozen_at"));
                fields.add(end("r30_model_artifact","model_hash,available_at"));
                fields.add(end("r30_model_surface","model_hash,target_ordinal,position,probability_hash"));
                fields.add(end("r27_live_frozen","target_ordinal,policy_hash,hit,settled_at"));
                events(fields,"r34_atomnet_optimizer_step");
                break;
            case "R16":events(fields,"r24_resource_grant","r24_resource_execution","r24_resource_birth");break;
        }
        return StatsR27.sha256(JsonR27.write(fields));
    }

    ResearchPageStampR24(SQLiteDatabase db,int group,CancellationSignal stop){
        this.db=db;
        this.stop=stop;
        try(Cursor c=db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'",null,stop)){
            while(c.moveToNext())tables.add(c.getString(0));
        }
        List<String> roots=new ArrayList<>();
        if(tables.contains("r27_evolution_cursor"))
            roots.add(query("SELECT dataset_hash FROM r27_evolution_cursor WHERE loop=?",RuntimeR27.LOOP));
        if(tables.contains("r27_replay_dataset")&&tables.contains("r30r1_analysis_run"))
            roots.add(query("SELECT d.dataset_hash,d.to_issue,d.built_at,r.run_id,r.source_revision,r.from_ordinal,r.through_ordinal "+
                    "FROM r27_replay_dataset d JOIN r30r1_analysis_run r ON r.dataset_hash=d.dataset_hash "+
                    "WHERE r.status='INPUT_DATASET_PINNED' AND r.role='SELECT' ORDER BY d.to_issue DESC,d.built_at DESC,"+
                    "r.source_revision DESC,r.run_id LIMIT 2"));
        String input=JsonR27.write(roots);
        for(ResearchGraphSpecsR30R1.Spec s:ResearchGraphSpecsR30R1.group(group))
            keys.put(s.id,proof(s.id,input));
        digest=StatsR27.sha256(JsonR27.write(keys));
    }
    boolean matches(ResearchPageStampR24 previous,String view){
        return previous!=null&&!uncertain&&!previous.uncertain&&Objects.equals(keys.get(view),previous.keys.get(view))
                &&keys.containsKey(view);
    }
}
