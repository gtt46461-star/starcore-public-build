package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Outer K3 discrimination and domain support are separate from calibration
 * eligibility and from every prospective gate. Never selects a fit or cutoff. */
public final class ScoreSeparationR24 {
    private ScoreSeparationR24(){}
    static final String FIELD="outer_k3_discrimination_r24";
    static final String SCOPE="FROZEN_CANDIDATE_K3_AFTER_POSITION_SELECTION_OUTER120";
    static final class Rank {
        final int n,hits,unique,pairs,ties,concordant,discordant;
        final double min,max;
        final Double auc;
        Rank(double[] x,double[] y){
            if(x.length!=y.length||x.length==0||x.length>120)throw new IllegalArgumentException("R24_RANK_SHAPE");
            int yes=0,wins=0,draw=0;
            Set<Double> support=new HashSet<>();
            for(int i=0;i<x.length;i++){
                if(!Double.isFinite(x[i])||(y[i]!=0&&y[i]!=1))throw new IllegalArgumentException("R24_SCORE_LABEL");
                support.add(x[i]==0?0.0:x[i]);
                if(y[i]==1){
                    yes++;
                    for(int j=0;j<x.length;j++)if(y[j]==0){
                        if(x[i]==x[j])draw++;
                        else if(x[i]>x[j])wins++;
                    }
                }
            }
            n=x.length;hits=yes;unique=support.size();min=Collections.min(support);max=Collections.max(support);
            pairs=yes*(n-yes);ties=draw;concordant=wins;discordant=pairs-draw-wins;
            auc=pairs==0?null:(wins+.5*draw)/pairs;
        }
        String state(){
            if(unique<2)return "CONSTANT_SCORE";
            if(pairs==0)return "ONE_CLASS";
            if(concordant==discordant)return "NO_ORDERING";
            return concordant>discordant?"POSITIVE_ORDERING_ONLY":"INVERSE_ORDERING";
        }
        JSONObject json()throws JSONException{
            return new JSONObject().put("n",n).put("hits",hits).put("distinct",unique).put("min",min).put("max",max)
                .put("opposite_pairs",pairs).put("ties",ties).put("wins",concordant).put("losses",discordant)
                .put("auc",auc==null?JSONObject.NULL:auc).put("status",state());
        }
    }
    static final class Cut {
        final double value;final int below,equal,above;
        Cut(double[] earlier){
            if(earlier.length!=120)throw new IllegalArgumentException("R24_EARLIER_FIT_LENGTH");
            double[] sorted=earlier.clone();Arrays.sort(sorted);value=sorted[29];
            int lt=0,eq=0;
            for(double v:sorted){
                if(!Double.isFinite(v))throw new IllegalArgumentException("R24_EARLIER_SCORE");
                if(v<value)lt++;else if(v==value)eq++;
            }
            below=lt;equal=eq;above=120-lt-eq;
        }
        // No deterministic splitting of tied outcomes or post-hoc tail selection.
        boolean present(){return below>0&&above>0;}
    }
    static JSONObject measure(CandidateCalibrationR932.FitSnapshot f,JSONObject model)throws JSONException{
        double[] scores=Arrays.copyOfRange(f.scores,121,241),hits=Arrays.copyOfRange(f.hits,121,241);
        double[] adjusted=new double[120];
        Cut threshold=new Cut(Arrays.copyOfRange(f.scores,0,120));
        int low=0,lowHits=0,atCut=0;
        int[] support=new int[10],actual=new int[10];double[] total=new double[10],squares=new double[10];
        for(int i=0;i<120;i++){
            int at=i+121,k=f.positions[at]-1;
            if(k<0||k>=10)throw new IllegalArgumentException("R24_K3_POSITION");
            double p=ResearchLogisticCalibrationR932.predict(model,scores[i]),y=hits[i];
            if(!Double.isFinite(p)||p<0||p>1)throw new IllegalArgumentException("R24_K3_SUPPORT");
            adjusted[i]=p;support[k]++;actual[k]+=(int)y;total[k]+=p;squares[k]+=(p-y)*(p-y);
            if(threshold.present()&&scores[i]<threshold.value){low++;lowHits+=(int)y;}
            if(scores[i]==threshold.value)atCut++;
        }
        JSONArray groups=new JSONArray();
        for(int k=0;k<10;k++)groups.put(new JSONObject().put("position",k+1).put("n",support[k]).put("hits",actual[k])
                .put("expected",support[k]==0?JSONObject.NULL:total[k]/support[k])
                .put("brier",support[k]==0?JSONObject.NULL:squares[k]/support[k]));
        return new JSONObject().put("scope",SCOPE).put("study_hash",f.study).put("evidence_hash",f.evidenceHash)
                .put("first",f.issues[121]).put("last",f.issues[240]).put("raw",new Rank(scores,hits).json())
                .put("calibrated",new Rank(adjusted,hits).json()).put("positions",groups)
                .put("cut_rule","FIT120_ORDER30_STRICT_LT_EXCLUDE_TIES").put("cut",threshold.value)
                .put("fit_below",threshold.below).put("fit_ties",threshold.equal).put("fit_above",threshold.above)
                .put("outer_at_cut",atCut).put("outer_below",threshold.present()?low:JSONObject.NULL)
                .put("outer_below_hits",threshold.present()?lowHits:JSONObject.NULL);
    }
    static String note(JSONObject model)throws JSONException{
        if(!model.has(FIELD))return "历史模型没有保留区分力证据";
        JSONObject x=model.getJSONObject(FIELD),raw=x.getJSONObject("raw"),post=x.getJSONObject("calibrated");
        if(!SCOPE.equals(x.getString("scope"))||!model.getString("evidence_hash").equals(x.getString("evidence_hash"))
                ||!model.getString("study_hash").equals(x.getString("study_hash"))||!model.getString("validation_first").equals(x.getString("first"))
                ||!model.getString("validation_last").equals(x.getString("last"))||raw.getInt("n")!=120||post.getInt("n")!=120)
            throw new JSONException("R24_K3_SUPPORT_SOURCE");
        String outcome=raw.getInt("distinct")==1?"原始分数恒定，无法区分":"原始分数种类 "+raw.getInt("distinct");
        String report=outcome+"，原始 AUC "+(raw.isNull("auc")?"无正反样本对":raw.getString("auc"))
                +"，校准后 AUC "+(post.isNull("auc")?"无正反样本对":post.getString("auc"))
                +"，异类同分对 "+raw.getInt("ties")+"/"+raw.getInt("opposite_pairs");
        return report+(x.isNull("outer_below")?"，训练切点不足以划分低分组":"，外验严格低于训练切点 "+x.getInt("outer_below")+" 期")
                +"。仅核候选选位后 K3，未核正式动作或未来优势。";
    }
    public static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        String sql="SELECT m.model_json,m.model_hash,m.study_hash,q.state FROM "+CandidateCalibrationR932.MODEL+
                " m JOIN "+CandidateCalibrationR932.QUALITY_CP12+" q ON q.study_hash=m.study_hash AND q.model_hash=m.model_hash"
                +" ORDER BY m.validation_until DESC,m.study_hash LIMIT 1";
        try(Cursor c=db.rawQuery(sql,null)){
            if(!c.moveToFirst()){out.put("status","NO_STUDY");return out;}
            if(!V51ChecksumEngine.sha256(c.getString(0)).equals(c.getString(1)))throw new JSONException("R24_K3_SUPPORT_HASH");
            JSONObject model=new JSONObject(c.getString(0));
            if(!model.getString("study_hash").equals(c.getString(2)))throw new JSONException("R24_K3_SUPPORT_STUDY");
            out.put("note",note(model));out.put("calibration",c.getString(3));out.put("model",c.getString(1));
            out.put("status",model.has(FIELD)?"MEASURED":"LEGACY_UNKNOWN");
            if(model.has(FIELD))out.put("supportJson",model.getJSONObject(FIELD).toString());
        }catch(JSONException e){out.clear();out.put("status","SOURCE_CONFLICT");}
        return out;
    }
}
