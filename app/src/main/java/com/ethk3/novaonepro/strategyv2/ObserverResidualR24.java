package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/**
 * A prior explorer can suggest a new question after its independent
 * scheduled predictions have aged into TRAIN. Never read a qualification
 * stream or use a verdict. Validation checks the original issue, forecast
 * and settlement, against the corrected, pinned development input.
 */
final class ObserverResidualR24 {
    static final String ABI="R24_MATURE_OBSERVER_1";
    static final int CAP=160;
    final Map<String,Object> audit=new LinkedHashMap<>();
    final String base,id;
    final int position;
    final long begin,end,cut;
    private String witness;
    private PolicySpecR27 policy;
    private int[][] missed;
    private int count;
    private String negative;
    private ObserverResidualR24(String source,int position,long start,long through,long before){
        base=source;id=RuntimeR27.observerId(source);this.position=position;begin=start;end=through;cut=before;
        audit.put("schema",ABI);audit.put("scope","RESEARCH_OBSERVER_FIT_PREFIX");
        audit.put("owner",source);audit.put("observer",id);audit.put("position",position);
        audit.put("from",start);audit.put("through",through);audit.put("before",before);
    }
    private ObserverResidualR24 finish(String state){audit.put("state",state);return this;}
    String problem(){return negative;}
    String input(){return witness;}
    /** Pick a hypothesis about the misses, not a replacement prediction. */
    int recoveryLag(int omit){
        if(negative==null)return 0;
        int select=0;double gain=0;
        for(int lag=1;lag<=3;lag++)if(lag!=omit){
            double dev=0;
            for(int n:missed[lag-1])if(n>0)dev+=n*StrictMath.log(10.0*n/count);
            if(dev>gain){gain=dev;select=lag;}
        }
        return select;
    }

    static ObserverResidualR24 read(SQLiteDatabase db,EvalContextR27 ctx,String source,int position,
                                    String consumed){
        if(ctx.labels!=ctx.data.draws||ctx.data.legacyIdentityR31||source==null)return null;
        int[] rows=SymbolicInductionR24.sample(ctx);
        if(rows.length<SymbolicInductionR24.MIN_ROWS)return null;
        int stop=rows[rows.length*2/3-1];
        long through=ctx.data.ordinals[stop],at=ctx.data.openTimeR31[stop+1]-LiveShadowsR27.FREEZE_MARGIN_MS;
        if(at<=0)return null;
        return new ObserverResidualR24(source,position,ctx.data.ordinals[ctx.split.trainFrom+3],through,at).collect(db,ctx,consumed);
    }
    private static final String OWNER=
            "SELECT s.spec_json,s.temperature FROM r27_live_shadow s WHERE s.policy_hash=? AND s.base_policy=?"
            +" AND s.global_index=0 AND length(s.spec_json) BETWEEN 1 AND 16384 AND s.semantic_abi=''"
            +" AND ((s.status='OBSERVE_REPAIR1' AND s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*')"
            +" OR (s.status='OBSERVE_REPAIR1_RETIRED' AND s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*'))"
            +" AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash=s.policy_hash)";
    private static final String ORIGINAL=
            "SELECT target_ordinal,target_issue,position,frozen_at,deadline_at,settled_at,hit,n1,n2,n3,"
            +" CASE WHEN length(probabilities)=80 THEN probabilities ELSE NULL END FROM r27_live_frozen"
            +" WHERE policy_hash=? AND target_ordinal BETWEEN ? AND ? AND act=1 AND status='FROZEN'"
            +" AND settled_at>0 AND settled_at<? ORDER BY target_ordinal DESC LIMIT "+CAP;
    private static final class Row {
        final long ordinal,frozen,deadline,settled;
        final String issue;
        final int target,hit,a,b,c;
        final byte[] scores;
        Row(Cursor r){
            ordinal=r.getLong(0);issue=r.getString(1);target=r.getInt(2);
            frozen=r.getLong(3);deadline=r.getLong(4);settled=r.getLong(5);
            hit=r.getInt(6);a=r.getInt(7);b=r.getInt(8);c=r.getInt(9);scores=r.getBlob(10);
        }
        void seal(StringBuilder bld){
            bld.append(ordinal).append('/').append(issue).append('/').append(target).append('/')
                    .append(frozen).append('/').append(deadline).append('/').append(settled).append('/')
                    .append(hit).append('/').append(a).append('/').append(b).append('/').append(c)
                    .append('/').append(scores==null?"INVALID":StatsR27.sha256(scores)).append('|');
        }
    }
    private List<Row> rows(SQLiteDatabase db){
        List<Row> out=new ArrayList<>();
        try(Cursor c=db.rawQuery(ORIGINAL,new String[]{id,Long.toString(begin),Long.toString(end),Long.toString(cut)})){
            while(c.moveToNext())out.add(new Row(c));
        }
        return out;
    }
    private String digest(List<Row> records){
        StringBuilder b=new StringBuilder(ABI).append('|').append(id).append('|').append(position).append('|');
        for(Row r:records)r.seal(b);
        return StatsR27.sha256(b.toString());
    }
    private boolean owner(SQLiteDatabase db,boolean verify){
        String json;double temperature;
        try(Cursor c=db.rawQuery(OWNER,new String[]{id,base})){
            if(!c.moveToFirst())return false;
            json=c.getString(0);temperature=c.getDouble(1);
        }
        if(verify)return policy!=null&&policy.fullJson().equals(json)&&temperature==policy.temperature;
        try{
            policy=PolicySpecR27.parse(json);
            if(!policy.fullJson().equals(json)||!base.equals(policy.policyHash())||policy.meta==null
                    ||!SymbolicInductionR24.OP.equals(policy.meta.operator)
                    ||policy.position!=position||policy.rule!=PolicySpecR27.Rule.MARGIN
                    ||policy.fitTemperature||policy.temperature!=temperature||policy.threshold<.04
                    ||!PolicyContractR30.violations(policy).isEmpty())return false;
        }catch(IllegalArgumentException malformed){return false;}
        return true;
    }
    private double checked(ReplayDatasetR27 d,Row r,int t){
        if(t<0||t>=d.size()||!d.issues[t].equals(r.issue)||position!=r.target||
                !d.recordedDrawKnownByR341(t,cut)||!d.causal.consecutive(t,3)||!d.causal.label(t)||
                r.scores==null||r.scores.length!=80||r.frozen<=0||
                r.deadline<=LiveShadowsR27.FREEZE_MARGIN_MS||r.deadline>d.openTimeR31[t]||
                r.frozen>=r.deadline-LiveShadowsR27.FREEZE_MARGIN_MS||
                r.settled<d.knownAtR31[t]||r.settled>=cut)return Double.NaN;
        int actual=d.draws[t][position-1];
        double[] p=StoreR27.unpack(r.scores);
        double sum=0;
        for(double v:p){if(!Double.isFinite(v)||v<0||v>1)return Double.NaN;sum+=v;}
        if(Math.abs(sum-1)>1e-8)return Double.NaN;
        int[] order=new int[10];ReplayEvaluatorR27.top3(p,order);
        double strength=p[order[0]]+p[order[1]]+p[order[2]];
        int[] top={order[0]+1,order[1]+1,order[2]+1};Arrays.sort(top);
        if(strength-StatsR27.BASE<policy.threshold||top[0]!=r.a||top[1]!=r.b||top[2]!=r.c
                ||r.hit!=(actual==r.a||actual==r.b||actual==r.c?1:0))return Double.NaN;
        return -StrictMath.log(Math.max(1e-12,p[actual-1]));
    }

    private ObserverResidualR24 collect(SQLiteDatabase db,EvalContextR27 ctx,String consumed){
        if(!owner(db,false))return finish("NO_RESEARCH_ONLY_OWNER");
        List<Row> data=rows(db);
        audit.put("read",data.size());
        if(data.size()<30)return finish("FEW_MATURE_ACTIONS");
        int hits=0;double total=0;
        missed=new int[3][10];
        for(Row r:data){
            CooperativeContinuationR26.poll();
            int t=Arrays.binarySearch(ctx.data.ordinals,r.ordinal);
            double loss=checked(ctx.data,r,t);
            if(!Double.isFinite(loss)||t<ctx.split.trainFrom||t>=ctx.split.trainTo)
                return finish("ROW_CONFLICT_OR_MISSING_PREFIX");
            total+=loss;hits+=r.hit;
            if(r.hit==0){
                count++;int actual=ctx.data.draws[t][position-1];
                for(int lag=1;lag<=3;lag++)for(int j=0;j<10;j++)
                    if(ctx.data.draws[t-lag][j]==actual)missed[lag-1][j]++;
            }
        }
        String seen=digest(data);
        audit.put("digest",seen);
        if(seen.equals(consumed))return finish("ALREADY_READ");
        witness=seen;
        audit.put("hits",hits);audit.put("misses",count);audit.put("logLoss",total/data.size());
        audit.put("missedSources",Arrays.asList(missed));
        if(count<12||hits>StatsR27.BASE*data.size()||total<=data.size()*StrictMath.log(10))
            return finish("NO_DIRECTIONAL_PENALTY");
        negative=SymbolicInductionR24.idea(policy.ast);
        audit.put("suppressedRelation",negative);
        return finish("INVESTIGATE_MISSES");
    }
    void withhold(String reason){
        witness=null;negative=null;missed=null;count=0;
        audit.remove("suppressedRelation");audit.remove("missedSources");
        finish(reason);
    }
    void guard(ResearchWriteQueueR27.Batch batch){
        if(witness==null)return;
        batch.guardBefore(db->{
            if(!owner(db,true)||!witness.equals(digest(rows(db))))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
}
