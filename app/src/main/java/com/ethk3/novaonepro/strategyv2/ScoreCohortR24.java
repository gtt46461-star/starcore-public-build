package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;

/** Bind every split to one published dataset. An explicit zero exposure
 * blocks fallback even when the previous generation had a perfect score. */
final class ScoreCohortR24 {
    final String key;
    String dataset="未记录",error="";
    long version;
    static final class Score {
        long n=-1,hits;
        double value(){return n<=0?Double.NaN:hits/(double)n;}
        String text(){return n<0?"缺测":n==0?"无动作 / N=0":pct(value())+" · "+hits+" / "+n;}
    }
    final Score select=new Score(),holdout=new Score();
    ScoreCohortR24(SQLiteDatabase db,String policy){
        key=policy;
        try(Cursor c=db.rawQuery("SELECT dataset_hash,max(computed_at) AS at_time FROM r27_replay_score "+
                "WHERE policy_hash=? GROUP BY dataset_hash ORDER BY at_time DESC,dataset_hash LIMIT 2",new String[]{key})){
            if(!c.moveToFirst())return;
            if(c.isNull(0)||c.getString(0).isEmpty()||!RankedResultR24.exact(c,1,1)||c.getLong(1)<=0){
                error="INVALID_DATASET";return;
            }
            dataset=c.getString(0);version=c.getLong(1);
            if(c.moveToNext()&&c.getLong(1)==version){error="AMBIGUOUS_DATASET";return;}
        }catch(RuntimeException e){error=ChartFactsR24.failure(e);return;}
        try(Cursor r=db.rawQuery("SELECT split,hits,n_act FROM r27_replay_score "+
                "WHERE policy_hash=? AND dataset_hash=? AND split IN ('H_SELECT','H_HOLDOUT')",new String[]{key,dataset})){
            while(r.moveToNext()){
                Score s="H_SELECT".equals(r.getString(0))?select:holdout;
                if(s.n>=0||!RankedResultR24.exact(r,1,2)||r.getLong(1)<0||r.getLong(1)>r.getLong(2)){
                    error="INVALID_SPLIT";select.n=holdout.n=-1;return;
                }
                s.n=r.getLong(2);s.hits=r.getLong(1);
            }
        }catch(RuntimeException e){error=ChartFactsR24.failure(e);select.n=holdout.n=-1;}
    }
    String details(){
        return "策略 "+key+"\n数据集 "+dataset+" · 计算时间 "+version+(error.isEmpty()?"":" · "+error)+
                "\n历史筛选 H_SELECT  "+select.text()+"\n历史留出 H_HOLDOUT  "+holdout.text();
    }
    static String detail(RankingLedgerR24.Stats s){
        return "\n逐期冻结 "+s.policy+" · 影子动作 "+s.acted.hits+" / "+s.acted.n+
                " · 全冻结 "+s.all.n+(s.first==null?"":" · "+s.first+" 至 "+s.last)+
                "\n待结或待核 "+s.pending+" · 原件缺失 "+s.unrecoverable+" · 排除明细 "+s.excluded;
    }
    static String descendants(SQLiteDatabase db,String policy,RankingLedgerR24 ledger){
        StringBuilder detail=new StringBuilder();
        try(Cursor c=db.rawQuery("SELECT policy_hash,status FROM r27_live_shadow WHERE policy_hash=? OR base_policy=? "+
                "ORDER BY policy_hash",new String[]{policy,policy})){
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                String key=c.getString(0),state=c.getString(1);
                detail.append("\n实验状态 ").append(state);
                if(state!=null&&state.startsWith("OBSERVE"))detail.append(" · 观察账独立列示 ").append(key);
                else detail.append(detail(ledger.policy(key)));
            }
        }catch(RuntimeException error){detail.append("\n逐期实验 ").append(ChartFactsR24.failure(error));}
        return detail.length()==0?"\n未查到同键逐期实验":detail.toString();
    }
}
