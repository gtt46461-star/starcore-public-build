package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.json.*;
import static com.ethk3.novaonepro.K3FailureDiagnosisEngine.*;
import static com.ethk3.novaonepro.K3ExchangeR35.hit;

/** A single paid target, never a retrospective search for a winning swap.
 * Keep the issue bundle and independent model bundle in different domains. */
final class K3PaidR35 {
    private static final String DRAW="d.open_time,d.dirty,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10";
    private static final String FIELDS="i.target_issue,i.history_hash,i.bundle_hash,i.contract_hash,i.record_hash,"
            +"i.created_at,i.actual_permutation,c.position,c.n1,c.n2,c.n3,c.action_hash,c.record_hash,j.snapshot_hash,"
            +DRAW;
    private static final String JOINS=" LEFT JOIN "+V51Repository.CHAMPION+" c ON c.target_issue=i.target_issue"
            +" AND c.frozen=1 AND c.bundle_hash=i.bundle_hash LEFT JOIN "+DbHelper.TABLE_R35_DEFERRED_EVIDENCE_JOB
            +" j ON j.target_issue=i.target_issue AND j.bundle_hash=i.bundle_hash LEFT JOIN "+DbHelper.TABLE_DRAWS
            +" d ON d.issue=i.target_issue";
    private static final String SELECT="SELECT "+FIELDS+" FROM "+V51Repository.ISSUE+" i"+JOINS+" WHERE i.settled=1";
    private static Cursor select(ReportReadContextCP4 ctx,SQLiteDatabase db,String sql,String... args){
        return ctx==null?db.rawQuery(sql,args):ctx.select(sql,args);
    }
    final String target,history,bundle,contract,record,source,champion;
    final int ordinal,original;
    final Models.Draw draw;
    private static void need(boolean ok){
        if(!ok)throw new IllegalArgumentException("R35_K3_SOURCE");
    }
    private K3PaidR35(Cursor row){
        target=row.getString(0);history=row.getString(1);bundle=row.getString(2);
        contract=row.getString(3);record=row.getString(4);champion=row.getString(11);source=row.getString(13);
        need(TargetIssueResolver.isValid(target)&&source!=null&&source.matches("[a-f0-9]{64}")
                &&champion!=null&&V51ChecksumEngine.sha256(record+"|CHAMPION|"+champion).equals(row.getString(12)));
        ordinal=K3ActionSpaceEngine.globalOrdinal(row.getInt(7),row.getInt(8),row.getInt(9),row.getInt(10));
        draw=new Models.Draw();draw.issue=target;draw.openTime=row.getLong(14);
        need(row.getLong(5)>0&&row.getLong(5)<draw.openTime&&!row.isNull(15)&&row.getInt(15)==0);
        need(!row.isNull(6));
        String[] paid=row.getString(6).trim().split("[ ,]+");
        need(paid.length==10);
        for(int j=0;j<10;j++){
            draw.numbers[j]=row.getInt(j+16);
            need(paid[j].matches("[0-9]{1,2}")&&draw.numbers[j]==Integer.parseInt(paid[j]));
        }
        need(draw.isValid());
        original=hit(ordinal,draw);
    }
    private void bind(JSONObject row)throws JSONException{
        need(target.equals(row.getString("target_issue"))&&source.equals(row.getString("source_hash"))
                &&record.equals(row.getString("recordR35"))&&bundle.equals(row.getString("bundleR35"))
                &&history.equals(row.getString("historyHashR35"))&&contract.equals(row.getString("contractR35"))
                &&K3ExchangeR35.actualKey(draw).equals(row.getString("originalDrawR35"))
                &&!row.getBoolean("may_authorize_real")&&row.getInt("formal_action_count")==1200
                &&ordinal==row.getInt("original_ordinal")&&original==row.getInt("original_hit")
                &&row.getBoolean("original_failure")==(original==0));
        int other=hit(row.getInt("counterfactual_ordinal"),draw);
        need(row.getInt("counterfactual_hit")==other&&row.getInt("delta_hit")==other-original);
    }
    static boolean unchanged(SQLiteDatabase db,JSONObject row){
        try(Cursor c=select(null,db,SELECT+" AND i.target_issue=?",row.optString("target_issue"))){
            if(!c.moveToFirst())return false;
            new K3PaidR35(c).bind(row);
            return !c.moveToNext();
        }catch(JSONException|IllegalArgumentException invalid){return false;}
    }
    /** Account for corrections or unavailable originals within the fixed
     * latest 240 records. Never replace a failed pair with an older one. */
    static ModuleAblationR932.Summary summary(ReportReadContextCP4 ctx,SQLiteDatabase db,ModuleReplayR932.Module module){
        String table=ModuleAblationR932.TABLE;
        try(Cursor c=select(ctx,db,"SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",table)){
            if(!c.moveToFirst())return new ModuleAblationR932.Summary(0,0,0);
        }
        String sql="SELECT "+FIELDS+",a.payload,a.payload_hash,a.target_issue,a.source_hash FROM (SELECT payload,payload_hash,"
                +"target_issue,source_hash FROM "+table+" WHERE code_hash=? AND module=? AND state='REEXECUTED'"
                +" ORDER BY target_issue DESC,source_hash LIMIT 240) a LEFT JOIN "+V51Repository.ISSUE
                +" i ON i.target_issue=a.target_issue AND i.settled=1"+JOINS;
        int valid=0,failed=0,brier=0,invalid=0;
        double benefit=0,loss=0;
        try(Cursor c=select(ctx,db,sql,SourceManifestR815.SOURCE_TREE_SHA256,module.name())){
            while(c.moveToNext()){
                if(ctx!=null)ctx.checkpoint();
                String raw=c.getString(26);
                if(!V51ChecksumEngine.sha256(raw).equals(c.getString(27)))throw new IllegalStateException("R932_ABLATION_REPORT_HASH");
                try{
                    if(c.isNull(0)){invalid++;continue;}
                    var paid=new K3PaidR35(c);
                    JSONObject r=new JSONObject(raw);
                    need(paid.target.equals(c.getString(28))&&paid.source.equals(c.getString(29))
                            &&module.name().equals(r.getString("module"))&&"REEXECUTED".equals(r.getString("state")));
                    paid.bind(r);
                    if(!r.isNull("delta_brier")){
                        double delta=r.getDouble("delta_brier");
                        need(Double.isFinite(delta)&&delta>=-1&&delta<=1);
                        loss+=delta;brier++;
                    }
                    if(paid.original==0)failed++;
                    benefit+=r.getInt("delta_hit");valid++;
                }catch(IllegalArgumentException|JSONException e){invalid++;}
            }
        }
        return new ModuleAblationR932.Summary(valid,failed,benefit,brier,loss,invalid);
    }
    private Map<String,JSONObject> modules(ReportReadContextCP4 ctx,SQLiteDatabase db)throws JSONException{
        var results=new LinkedHashMap<String,JSONObject>();
        try(Cursor rows=select(ctx,db,"SELECT module,state,payload,payload_hash FROM "+ModuleAblationR932.TABLE+
                " WHERE target_issue=? AND source_hash=? AND code_hash=? LIMIT 16",target,source,SourceManifestR815.SOURCE_TREE_SHA256)){
            while(rows.moveToNext()){
                if(ctx!=null)ctx.checkpoint();
                String text=rows.getString(2),name=rows.getString(0),state=rows.getString(1);
                need(text!=null&&text.length()<=32768&&V51ChecksumEngine.sha256(text).equals(rows.getString(3)));
                JSONObject data=new JSONObject(text);
                need(name.equals(data.getString("module"))&&state.equals(data.getString("state")));
                if(!"REEXECUTED".equals(state)&&!"BASELINE_PARITY_PASS".equals(state))continue;
                need("BASELINE".equals(name)=="BASELINE_PARITY_PASS".equals(state));
                bind(data);need(results.put(name,data)==null);
            }
        }
        return results;
    }
    private double probability(ReportReadContextCP4 ctx,SQLiteDatabase db,String model){
        String sql="SELECT p.probability,p.calibration_hash,p.status,p.proof_json,p.proof_hash,p.frozen_at,"
                +"f.prediction_hash,f.selection_hash,f.position,f.n1,f.n2,f.n3,f.frozen_at FROM "
                +FixedResearchWindowR932.CHAMPION+" f JOIN "+ChampionProbabilityEvidenceR82.TABLE+
                " p ON p.target_issue=f.target_issue AND p.bundle_hash=f.bundle_hash AND p.champion_prediction_hash=f.prediction_hash"
                +" AND p.input_hash=f.input_hash AND p.selection_hash=f.selection_hash AND p.position=f.position AND p.n1=f.n1"
                +" AND p.n2=f.n2 AND p.n3=f.n3 WHERE f.target_issue=? AND f.bundle_hash=? AND f.input_hash=?";
        try(Cursor c=select(ctx,db,sql,target,model,record)){
            if(!c.moveToFirst()||c.getLong(12)<=0||c.getLong(12)>=draw.openTime)return Double.NaN;
            int pos=c.getInt(8),a=c.getInt(9),b=c.getInt(10),d=c.getInt(11);
            if(ordinal!=K3ActionSpaceEngine.globalOrdinal(pos,a,b,d))return Double.NaN;
            return ChampionProbabilityEvidenceR82.verifiedProbability(c,0,target,model,c.getString(6),record,c.getString(7),pos,a,b,d,draw.openTime);
        }catch(android.database.sqlite.SQLiteException missing){return Double.NaN;}
    }
    private String outcome(int alternative){
        int label=hit(alternative,draw);
        return "alternative="+alternative+" hit="+label+" delta="+(label-original);
    }
    private static String branch(Layer layer){
        switch(layer){
            case REGIME:return "STATE_DURATION";
            case MOTIF:return "SHAPE";
            case RELATION:return "RELATION";
            case CONSENSUS:return "CONSENSUS";
            default:throw new IllegalArgumentException("R35_MODULE");
        }
    }
    private void read(ReportReadContextCP4 ctx,SQLiteDatabase db,LayerFinding[] layers)throws JSONException{
        var modules=modules(ctx,db);
        JSONObject base=modules.get("BASELINE");
        if(base==null)return;
        var audit=base.getJSONObject(K3ExchangeR35.KEY);
        int p=ordinal/120+1;
        need(audit.getInt("selected")==ordinal&&audit.getInt("position")==p&&audit.getInt("actual")==draw.numbers[p-1]);
        String prefix="target="+target+" source="+source+" selected="+ordinal+" hit="+original+" ";
        String model=base.getString("model_bundle_hash");
        LayerFinding[] updated=layers.clone();
        for(int i=0;i<layers.length;i++){
            LayerFinding old=layers[i];
            String value;
            switch(old.layer){
                case NUMBER:
                    value="actualRank="+audit.getInt("actualRank")+" numberBrier="+audit.getDouble("numberBrier")
                            +" site="+p+" P="+audit.getJSONArray("q");
                    break;
                case RANK:
                    value="selectedScore="+base.getDouble("original_rank_score")+" Q_only "+outcome(audit.getInt("numberOnly"));
                    break;
                case THIRD:
                    value="out="+audit.getInt("out")+" in="+audit.getInt("in")+" margin="+audit.getDouble("margin")
                            +" "+outcome(audit.getInt("thirdSwap"));
                    break;
                case WINDOW:
                    var windows=audit.getJSONObject("windows");
                    StringBuilder rows=new StringBuilder();
                    for(int width:V51TrajectoryFeatureEngine.WINDOWS){
                        if(width<12||width>audit.getInt("history"))continue;
                        int code=windows.getInt(""+width);
                        need(code/120+1==p);
                        rows.append("w").append(width).append(" ").append(outcome(code)).append(" ");
                    }
                    if(rows.length()==0)continue;
                    value=rows.toString();break;
                case CALIBRATION:
                    double q=probability(ctx,db,model);
                    if(!Double.isFinite(q)){
                        updated[i]=new LayerFinding(old.layer,State.BLOCKED,prefix+"model="+model,old.negative,
                                "EXACT_CALIBRATED_SELECTION_PROOF_MISSING_OR_MISMATCH",old.nextTest,0);
                        continue;
                    }
                    value="P="+q+" Brier="+((q-original)*(q-original))+" reference="+((.3-original)*(.3-original));
                    break;
                default:
                    String off=branch(old.layer);
                    var other=modules.get(off);
                    if(other==null){
                        updated[i]=new LayerFinding(old.layer,State.UNAVAILABLE,prefix+"off="+off,old.negative,
                                "EXACT_COUNTERFACTUAL_NOT_AVAILABLE",old.nextTest,0);
                        continue;
                    }
                    need(base.getString("original_ranking_hash").equals(other.getString("original_ranking_hash"))
                            &&model.equals(other.getString("model_bundle_hash")));
                    value="off="+off+" changedRank="+other.getBoolean("changed_rank")+" "+
                            outcome(other.getInt("counterfactual_ordinal"))+" deltaScore="+other.getDouble("delta_score");
            }
            updated[i]=new LayerFinding(old.layer,State.WATCH,prefix+value,
                    "单期同输入复算，保留反向和零变化结果。不能据此认定长期原因或授权。",
                    "EXACT_PAID_SAME_INPUT_R35",old.nextTest,0);
        }
        System.arraycopy(updated,0,layers,0,layers.length);
    }
    static void review(ReportReadContextCP4 ctx,SQLiteDatabase db,LayerFinding[] layers){
        if(db==null)return;
        try{
            K3PaidR35 source;
            try(Cursor c=select(ctx,db,SELECT+" ORDER BY i.target_issue DESC LIMIT 1")){
                if(!c.moveToFirst())return;
                source=new K3PaidR35(c);
            }
            source.read(ctx,db,layers);
        }catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException|ReportReadContextCP4.ReportReadFailureCP4 stopped){
            throw stopped;
        }catch(JSONException|RuntimeException unavailable){
            if(ctx!=null)ctx.checkpoint();
            Error fatal=com.ethk3.novaonepro.strategyv2.FailureDispositionR31.processFatalCause(unavailable);
            if(fatal!=null)throw fatal;
            // Never expose part of an unverifiable joint observation.
            for(int i=0;i<layers.length;i++){
                var old=layers[i];
                layers[i]=new LayerFinding(old.layer,old.state,old.positive,old.negative,
                        old.reason+"|PAID_REPLAY_UNAVAILABLE_"+unavailable.getClass().getSimpleName(),old.nextTest,old.confidence);
            }
        }
    }
}
