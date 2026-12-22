package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DrawDependencyInputCP12;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardFeedbackR24.*;

/**
 * Separate intake for actual ten-row research originals. Keep the independent
 * queue, control pairs and trades outside this reader. The order of rotation
 * is a function of identity and ordinal only. All 10 predictions travel
 * together even when the observer chose not to signal.
 */
final class BoardFeedReaderR24 {
    private static final String BOARD=" JOIN "+BoardOriginalR24.TABLE+
            " b ON b.policy_hash=f.policy_hash AND b.target_ordinal=f.target_ordinal ";
    private static final String ROSTER=" JOIN r27_live_shadow s ON s.policy_hash=f.policy_hash ";
    private static final String SQL=
            "WITH chosen AS (SELECT f.target_ordinal AS n,substr(min(substr(f.policy_hash,1+f.target_ordinal%64)"+
            "||substr(f.policy_hash,1,f.target_ordinal%64)||f.policy_hash),-64) AS id"+
            " FROM r27_live_frozen f INDEXED BY r27_live_frozen_order"+ROSTER+BOARD+
            " WHERE f.target_ordinal BETWEEN ? AND ? AND f.status='FROZEN' AND f.settled_at>0 AND f.settled_at<?"+
            " AND length(f.policy_hash)=64 AND s.global_index=0 AND s.semantic_abi=''"+
            " AND length(s.spec_json) BETWEEN 1 AND 16384"+
            " AND ((s.status='OBSERVE_REPAIR1' AND s.reason GLOB 'EXPLORATION_H_SELECT_G[0-9]*')"+
            " OR (s.status='OBSERVE_REPAIR1_RETIRED' AND s.reason GLOB 'LEFT_EXPLORATION_G[0-9]*'))"+
            " AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.policy_hash,s.base_policy))"+
            " AND NOT "+RankedResultR24.DENIED+
            " GROUP BY f.target_ordinal ORDER BY f.target_ordinal LIMIT "+LIMIT+") SELECT "+
            RankedResultR24.FIELDS.replace("f.probabilities","CASE WHEN length(f.probabilities)=80 THEN f.probabilities END")+
            ",b.base_policy,b.source_hash,b.source_revision,b.source_schema,b.frozen_at,"+
            "CASE WHEN typeof(b.board)='blob' AND length(b.board)="+BoardOriginalR24.BYTES+" THEN b.board END,"+
            "b.binding,s.base_policy,s.spec_json,s.temperature,t.stamp_hash,v.input_hash,v.result_hash,s.promoted_at"+
            " FROM chosen c JOIN r27_live_frozen f ON f.policy_hash=c.id AND f.target_ordinal=c.n"+ROSTER+BOARD+
            " LEFT JOIN "+FreezeReturnR24.STAMP+" t ON t.policy_hash=f.policy_hash AND t.target_ordinal=f.target_ordinal"+
            " LEFT JOIN "+FreezeReturnR24.RESULT+" v ON v.policy_hash=f.policy_hash AND v.target_ordinal=f.target_ordinal"+
            " ORDER BY c.n";
    private final SQLiteDatabase db;
    private String seal;
    private String[] args;
    BoardFeedReaderR24(SQLiteDatabase db){this.db=db;}
    boolean ready(){return available(db);}
    static boolean available(SQLiteDatabase db){
        if(!ResearchIntakeR24.supported(db))return false;
        for(String t:new String[]{BoardOriginalR24.TABLE,FreezeReturnR24.STAMP,FreezeReturnR24.RESULT,
                "r29_qual_calendar",DrawDependencyInputCP12.TABLE})
            if(!RankedResultR24.has(db,t))return false;
        try(Cursor r=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='view' AND name=?",
                new String[]{DrawDependencyInputCP12.SOURCE})){return r.moveToFirst();}
    }
    private static final class Entry {
        final RankedResultR24 frozen;
        final BoardFieldR24.Frame board;
        final FreezeReturnR24.Key key;
        final String stamp,input,result;
        Entry(Cursor r,RankedResultR24 row,String base){
            frozen=row;board=BoardOriginalR24.decode(r,row,base);
            key=new FreezeReturnR24.Key(row.policy,row.ordinal);
            stamp=r.getString(24);input=r.getString(25);result=r.getString(26);
        }
    }
    private static String read(SQLiteDatabase db,String[] args,List<Entry> rows){
        StringBuilder stamp=new StringBuilder(ABI);
        Map<String,String> known=new HashMap<>(),recheck=new HashMap<>();
        try(Cursor r=db.rawQuery(SQL,args)){
            while(r.moveToNext()){
                if(rows!=null)CooperativeContinuationR26.poll();
                for(int i=0;i<28;i++){
                    if(r.isNull(i))return null;
                    String str=i==4||i==19?StatsR27.sha256(r.getBlob(i)):i==22?StatsR27.sha256(r.getString(i)):
                            i==23?Double.toHexString(r.getDouble(i)):r.getString(i);
                    stamp.append('|').append(r.getType(i)).append('/').append(str.length()).append('#').append(str);
                }
                if(rows==null){recheck.put(r.getString(2),r.getString(25));continue;}
                var f=new RankedResultR24(r);
                String base=r.getString(21),spec=r.getString(22);
                if(!RuntimeR27.observerId(base).equals(f.policy)||r.getDouble(23)!=1.)return null;
                if(!known.containsKey(base)){
                    PolicySpecR27 p;
                    try{p=PolicySpecR27.parse(spec);}catch(RuntimeException malformed){return null;}
                    if(p.meta==null||!BoardProgramR24.root(p)||!BoardProgramR24.contract(p)||
                            PolicyContractR30.controlOnly(p)||!PolicyContractR30.violations(p).isEmpty()||
                            !base.equals(p.policyHash())||!spec.equals(p.fullJson())||!new FormulaMechanismR24(p).substantive)
                        return null;
                    known.put(base,spec);
                }
                if(!spec.equals(known.get(base)))return null;
                Entry e=new Entry(r,f,base);
                if(e.board==null)return null;
                rows.add(e);
            }
        }
        if(rows==null){
            var inputs=DrawDependencyInputCP12.originalsR24(db,recheck.keySet());
            for(var x:recheck.entrySet()){
                var draw=inputs.get(x.getKey());
                if(draw==null||!x.getValue().equals(draw.hash))return null;
            }
        }
        return StatsR27.sha256(stamp.toString());
    }
    private static boolean exact(EvalContextR27 c,List<Entry> entries,
                                 Map<String,FreezeReturnR24.Fact> facts,
                                 Map<String,DrawDependencyInputCP12.OriginalR24> originals,
                                 int stop,long through,List<Sample> values){
        ReplayDatasetR27 d=c.data;
        for(Entry e:entries){
            CooperativeContinuationR26.poll();
            var f=e.frozen;
            int t=Arrays.binarySearch(d.ordinals,f.ordinal);
            if(t<c.split.trainFrom+2||t>=stop||f.ordinal<=through||!d.issues[t].equals(f.issue)||
                    !d.recordedDrawKnownByR341(t,d.causal.before(stop))||f.settled<d.knownAtR31[t])return false;
            var fact=facts.get(e.key.key());
            var original=originals.get(f.issue);
            if(fact==null||fact.calendar||!fact.same(original)||!e.result.equals(fact.verdict.seal)||
                    !e.stamp.equals(fact.proof)||!e.input.equals(original.hash)||
                    original.opened!=d.openTimeR31[t]||f.pos!=fact.f.pos||f.freeze!=fact.f.freeze||
                    f.settled!=fact.f.settled||!Arrays.equals(f.raw,fact.f.raw)||f.act!=fact.f.act||
                    f.a!=fact.f.a||f.b!=fact.f.b||f.c!=fact.f.c||f.deadline!=fact.f.deadline||f.hit!=fact.f.hit)return false;
            for(int i=0;i<10;i++)if(original.at(i+1)!=d.draws[t][i])return false;
            values.add(new Sample(t,f.settled,e.board));through=f.ordinal;
        }
        return true;
    }
    int collect(EvalContextR27 c,int gen,int stop,Map<String,Object> stats){
        seal=null;args=null;
        if(c.labels!=c.data.draws||c.data.legacyIdentityR31||gen<1||stop>c.split.trainTo||
                stop<c.split.trainFrom+MIN+2||!available(db))return 0;
        long after=last(stats),low=Math.max(after+1,c.data.ordinals[c.split.trainFrom+2]),
                high=c.data.ordinals[stop-1],before=c.data.causal.before(stop);
        if(before<=0||low>high)return 0;
        var audit=new LinkedHashMap<String,Object>();
        stats.put(KEY,audit);
        audit.put("abi",ABI);audit.put("scope","H_TRAIN");audit.put("formal",false);
        audit.put("independent",false);audit.put("dataset",c.data.datasetHash);audit.put("generation",gen);
        audit.put("bounds",Arrays.asList(low,high,before));audit.put("positionMask",1023);
        String[] keys={String.valueOf(low),String.valueOf(high),String.valueOf(before)};
        List<Entry> entries=new ArrayList<>();
        String proof=read(db,keys,entries);
        audit.put("state","SOURCE_UNVERIFIED");
        if(proof==null)return 0;
        audit.put("available",entries.size());
        if(entries.size()<MIN){audit.put("state","WAIT_SETTLED_BOARDS");return 0;}
        List<FreezeReturnR24.Key> owners=new ArrayList<>();List<String> issues=new ArrayList<>();
        for(var item:entries){owners.add(item.key);issues.add(item.frozen.issue);}
        var facts=FreezeReturnR24.facts(db,owners);
        var originals=DrawDependencyInputCP12.originalsR24(db,issues);
        List<Sample> values=new ArrayList<>();
        if(!exact(c,entries,facts,originals,stop,after,values))return 0;
        long a=c.data.causal.before(values.get(values.size()/3).t),b=c.data.causal.before(values.get(2*values.size()/3).t);
        if(a<=0||a>=b||b>=before){audit.put("state","WAIT_CHRONOLOGY");return 0;}
        int result=nominate(c,stop,values,proof,stats,audit);
        seal=proof;args=keys;return result;
    }
    void guard(ResearchWriteQueueR27.Batch batch){
        if(seal==null)return;
        String observed=seal;String[] keys=args.clone();
        batch.guardBefore(write->{
            if(!observed.equals(read(write,keys,null)))throw new ResearchStoreR30R1.StaleResearch();
            return 0;
        });
    }
}
