package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.strategyv2.AtomNetSessionR30;

/** Separate the durable training cursor, a complete model publication,
 * a recorded ten-row forecast and an actual frozen formula call. Bounded
 * reads on the progress worker. No optimizer scan or model loading. */
final class NetworkProgressR24 {
    private NetworkProgressR24(){}
    static final String HEADER="SELECT p.model_hash,p.through_ordinal,p.model_available_at,"+
            "a.trained_through_ordinal,a.available_at,a.feature_abi,length(a.weights),p.published_at "+
            "FROM r31_atomnet_publication p LEFT JOIN r30_model_artifact a ON a.model_hash=p.model_hash "+
            "WHERE p.owner=? AND p.dataset_hash=? AND p.status='PUBLISHED' AND p.model_hash IS NOT NULL "+
            "ORDER BY p.through_ordinal DESC,p.published_at DESC,p.publication_id DESC LIMIT 1";
    static final String FORECAST="SELECT f.model_hash,count(*),min(f.frozen_at),max(f.frozen_at),"+
            "min(f.deadline_at),max(f.deadline_at),min(f.trained_through_ordinal),max(f.trained_through_ordinal) "+
            "FROM r30_atomnet_forecast f WHERE f.target_issue=? AND f.position BETWEEN 1 AND 10 GROUP BY f.model_hash";
    // The opportunity index limits the outer loop to this target. A
    // partial match, blocked call or missing frozen original contributes 0.
    static final String CALLS="SELECT count(*) FROM (SELECT m.policy_hash FROM r29_opportunity_member_r24 m "+
            "CROSS JOIN r27_live_frozen f CROSS JOIN r30_model_call c "+
            "WHERE m.target_ordinal=? AND m.target_issue=? AND f.policy_hash=m.policy_hash "+
            "AND f.target_ordinal=m.target_ordinal AND f.target_issue=m.target_issue "+
            "AND f.status='FROZEN' AND f.frozen_at>0 AND f.frozen_at<f.deadline_at "+
            "AND c.policy_hash=m.policy_hash AND c.target_ordinal=m.target_ordinal "+
            "AND c.status='MATCHED' AND c.position BETWEEN 1 AND 10 AND c.required_count=10 "+
            "AND c.frozen_at=f.frozen_at AND length(c.model_hash)=64 AND length(c.probability_hash)=64 "+
            "GROUP BY m.policy_hash HAVING count(*)=10 AND count(DISTINCT c.position)=10 AND count(DISTINCT c.model_hash)=1)";
    static String issue(SQLiteDatabase db,String issue,long ordinal,String label,CancellationSignal stop){
        String[] args={issue};
        String rows="无十位预测记录";
        try(var c=db.rawQuery(FORECAST,args,stop)){
            if(c.moveToFirst()){
                boolean complete=c.getString(0)!=null&&c.getString(0).matches("[0-9a-f]{64}")&&
                        c.getInt(1)==10&&c.getLong(2)>0&&c.getLong(3)<c.getLong(4)&&c.getLong(4)==c.getLong(5)&&
                        c.getLong(6)==c.getLong(7)&&c.getLong(6)<ordinal&&!c.moveToNext();
                rows=complete?"已存十位预测":"预测记录不完整或不一致";
            }
        }
        try(var c=db.rawQuery(CALLS,new String[]{Long.toString(ordinal),issue},stop)){
            if(!c.moveToFirst())throw new IllegalStateException("MODEL_PROGRESS_CALL");
            return label+" "+issue+" 期 · "+rows+" · 十位调用 "+c.getInt(0)+" 条公式";
        }
    }
    static void describe(SQLiteDatabase db,ResearchProgressR24.Snapshot v,String dataset,String phase,CancellationSignal stop){
        String summary,detail;
        try(var p=db.rawQuery(HEADER,new String[]{AtomNetSessionR30.OWNER,dataset},stop)){
            if(!p.moveToFirst()){
                summary="ONLINE".equals(phase)?"未查到完整模型发布":"待训练与复核完成";
                detail="本批尚无完整模型发布记录。保存训练进度不代表已能供公式调用。";
            }else if(!p.getString(0).matches("[0-9a-f]{64}")||p.isNull(3)||p.getLong(1)!=p.getLong(3)
                    ||p.getLong(1)<0||p.getLong(2)<=0||p.getLong(2)!=p.getLong(4)
                    ||!AtomNetSessionR30.ABI.equals(p.getString(5))||p.getLong(6)<=0||p.getLong(7)<=0){
                summary="模型发布记录待核对";
                detail="本批最近的模型发布与权重存档未能核对。";
            }else{
                summary="已有完整模型发布记录";
                detail="本批最近发布模型的训练截止期 "+TargetIssueResolver.fromSequenceOrdinalSU1(p.getLong(1))+
                        "。调用还要逐期核对预测时间与输入。";
            }
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException missing){v.modelDetail+="\n模型发布记录暂时无法核对。";return;}
        v.modelSummary+="\n十位网络 · "+summary;
        v.modelDetail+="\n"+detail;
        if(!TargetIssueResolver.isValid(v.issue))return;
        try{
            long ordinal=TargetIssueResolver.sequenceOrdinalSU1(v.issue);
            String current=issue(db,v.issue,ordinal,"最近开奖",stop);
            String next=issue(db,TargetIssueResolver.fromSequenceOrdinalSU1(ordinal+1),ordinal+1,"下一期",stop);
            v.modelDetail+="\n"+current+"\n"+next+"\n调用按实际保存的十行匹配记录统计，含观察与对照。不能据此认定正式出手。";
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException missing){v.modelDetail+="\n逐期预测或调用记录暂时无法核对。";}
    }
}
