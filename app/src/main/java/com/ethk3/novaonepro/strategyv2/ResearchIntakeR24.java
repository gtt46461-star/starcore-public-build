package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

/**
 * Research-only settlement reader. Never consult a display cache, an
 * e-process, holdout result, formal action or profit as a training label.
 * Rotate the tie breaker by ordinal before reading results, so neither
 * selection on wins nor 24 copies of one outcome can nominate a path.
 */
final class ResearchIntakeR24 {
    private static final String SQL=
            "WITH chosen AS (SELECT f.target_ordinal AS t,substr(min("
            +"substr(f.policy_hash,1+f.target_ordinal%64)||substr(f.policy_hash,1, f.target_ordinal%64)||f.policy_hash),-64) AS id"
            +" FROM r27_live_frozen f INDEXED BY r27_live_frozen_order"
            +" JOIN r27_live_shadow s ON f.policy_hash=s.policy_hash"
            +" WHERE f.target_ordinal BETWEEN ? AND ? AND f.position=? AND length(f.policy_hash)=64"
            +" AND f.status='FROZEN' AND f.settled_at>0 AND f.settled_at<?"
            +" AND s.global_index=0 AND s.semantic_abi='' AND length(s.spec_json) BETWEEN 1 AND 16384"
            +" AND ((s.status='OBSERVE_REPAIR1' AND s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*')"
            +" OR (s.status='OBSERVE_REPAIR1_RETIRED' AND s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*'))"
            +" AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN(s.policy_hash,s.base_policy))"
            +" AND NOT "+RankedResultR24.DENIED
            +" GROUP BY f.target_ordinal ORDER BY f.target_ordinal LIMIT "+LIMIT+")"
            +" SELECT f.target_ordinal,f.policy_hash,f.target_issue,f.position,f.n1,f.n2,f.n3,f.act,"
            +" f.frozen_at,f.deadline_at,f.settled_at,f.hit,"
            +" CASE WHEN typeof(f.probabilities)='blob' AND length(f.probabilities)=80 THEN f.probabilities END,"
            +" s.base_policy,s.spec_json,s.temperature FROM chosen c"
            +" JOIN r27_live_frozen f ON f.policy_hash=c.id AND f.target_ordinal=c.t"
            +" JOIN r27_live_shadow s ON s.policy_hash=c.id ORDER BY c.t";
    // The trajectory model fits a declared physical site. A whole-board
    // original has its own reader, clock and one-vote-per-issue contract.
    static final String SITE_ONLY=SQL.replace(" GROUP BY f.target_ordinal",
            " AND instr(s.spec_json,'\"position\":0,')=0"+
            " AND NOT EXISTS(SELECT 1 FROM "+BoardOriginalR24.TABLE+
            " b WHERE b.policy_hash=f.policy_hash AND b.target_ordinal=f.target_ordinal) GROUP BY f.target_ordinal");
    final BoardFeedReaderR24 field;
    private final SQLiteDatabase db;
    private String[] args;
    private String digest;
    ResearchIntakeR24(SQLiteDatabase db){this.db=db;field=new BoardFeedReaderR24(db);}
    static boolean supported(SQLiteDatabase db){
        return RankedResultR24.has(db,"r30_pit_violation")&&RankedResultR24.has(db,"r27_live_shadow")
                &&RankedResultR24.has(db,"r27_live_frozen")&&RankedResultR24.has(db,"r27_eprocess");
    }
    private static boolean validate(Cursor r,ResearchSignalR24 sink,Map<String,PolicySpecR27> policies){
        String id=r.getString(1),base=r.getString(13);
        var d=sink.c.data;
        int t=Arrays.binarySearch(d.ordinals,r.getLong(0));
        if(t<0||t>=sink.stop||!d.issues[t].equals(r.getString(2))||sink.target!=r.getInt(3)
                ||r.getLong(8)<=0||r.getLong(9)>d.openTimeR31[t]||r.getLong(9)<=LiveShadowsR27.FREEZE_MARGIN_MS
                ||r.getLong(8)>=r.getLong(9)-LiveShadowsR27.FREEZE_MARGIN_MS
                ||r.getLong(10)<d.knownAtR31[t]||r.getLong(10)>=sink.before||!d.recordedDrawKnownByR341(t,sink.before)
                ||r.isNull(12)||base==null||!id.equals(RuntimeR27.observerId(base)))return false;
        PolicySpecR27 spec=policies.get(id);
        double[] q;
        try{
            if(spec==null){
                String json=r.getString(14);
                spec=PolicySpecR27.parse(json);
                double tau=r.getDouble(15);
                if(spec.position!=sink.target||spec.meta==null||!spec.fullJson().equals(json)
                        ||!spec.policyHash().equals(base)||!(tau>=.05&&tau<=20)
                        ||!spec.fitTemperature&&tau!=spec.temperature||!PolicyContractR30.violations(spec).isEmpty())return false;
                policies.put(id,spec);
            }
            q=ProbabilityOriginalR24.decode(r.getBlob(12),null,1.e-8);
        }catch(IllegalArgumentException malformed){return false;}
        int[] order=new int[K];
        ReplayEvaluatorR27.top3(q,order);
        int[] top={order[0]+1,order[1]+1,order[2]+1};Arrays.sort(top);
        int truth=d.draws[t][sink.target-1];
        if(r.getInt(4)!=top[0]||r.getInt(5)!=top[1]||r.getInt(6)!=top[2]
                ||(r.getInt(7)!=0&&r.getInt(7)!=1)||r.getInt(11)!=(Arrays.binarySearch(top,truth)>=0?1:0))return false;
        if(!new FormulaMechanismR24(spec).substantive||d.causal.depth(t)<2)return true;
        return sink.add(t,q,spec,r.getInt(7),r.getLong(10));
    }
    private static String read(SQLiteDatabase db,String[] args,ResearchSignalR24 sink){
        if(!supported(db))return null;
        StringBuilder out=new StringBuilder(ABI);
        Map<String,PolicySpecR27> owners=new HashMap<>();
        try(Cursor r=db.rawQuery(RankedResultR24.has(db,BoardOriginalR24.TABLE)?SITE_ONLY:SQL,args)){
            while(r.moveToNext()){
                if(sink!=null){
                    CooperativeContinuationR26.poll();
                    if(!validate(r,sink,owners))return null;
                }
                if(r.isNull(12))return null;
                // Include every selected source, also the ones which
                // were not substantive or lacked enough past context.
                for(int i=0;i<16;i++){
                    if(r.isNull(i))return null;
                    String value=i==12?StatsR27.sha256(r.getBlob(i)):
                            i==14?StatsR27.sha256(r.getString(i)):i==15?Double.toHexString(r.getDouble(i)):r.getString(i);
                    out.append('|').append(value.length()).append('#').append(value);
                }
            }
        }
        return StatsR27.sha256(out.toString());
    }
    Object collect(EvalContextR27 c,int gen,long blocked,Object memory){
        digest=null;
        if(c.labels!=c.data.draws||c.data.legacyIdentityR31)return null;
        int stop=upper(c);
        if(stop<c.split.trainFrom+MIN+2)return null;
        var q=new ResearchSignalR24(c,gen,stop,clock(memory)[(gen-1)%K]);
        if(q.low>q.high||q.before<=0)return null;
        args=new String[]{Long.toString(q.low),Long.toString(q.high),Integer.toString(q.target),Long.toString(q.before)};
        String seal=read(db,args,q);
        if(seal==null)return null;
        var proposal=q.resolve(blocked,seal);
        if(proposal!=null)digest=seal;
        return proposal;
    }
    void guard(ResearchWriteQueueR27.Batch batch){
        field.guard(batch);
        if(digest==null)return;
        final String[] exact=args.clone();final String observed=digest;
        batch.guardBefore(write->{
            if(!observed.equals(read(write,exact,null)))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
}
