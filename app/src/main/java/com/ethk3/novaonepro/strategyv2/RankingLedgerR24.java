package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.FormulaAccountsR24;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankedResultR24.*;

/** One scoped reader for RANKING, lineage and the three-score chart. Settled
 * shadow rows retain their own denominator, independently of real trades. */
final class RankingLedgerR24 {
    static final int LIMIT=2000;
    static final String ABI="R24_RANKING_SETTLED_1";
    private static final String PUT="INSERT OR REPLACE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) VALUES('report',?,?,?)";
    private final SQLiteDatabase db;
    private final long now;
    private final CancellationSignal cancellation;
    private final ResearchWriteQueueR27.Batch repairs;
    private RankSourcesR24 original;
    private String snapshot;
    private void checkSnapshot(){
        poll();
        String current=OriginalResearchR24.version(db);
        if(snapshot==null)snapshot=current;
        else if(!snapshot.equals(current))throw new IllegalStateException("R24_RANKING_SOURCE_CHANGED");
    }
    private final Map<String,Stats> inventory=new HashMap<>();
    RankingLedgerR24(SQLiteDatabase db,long now,CancellationSignal signal,boolean writing){
        this.db=db;this.now=now;this.cancellation=signal;
        repairs=writing?new ResearchWriteQueueR27.Batch():null;
    }
    private void poll(){
        if(cancellation!=null)cancellation.throwIfCanceled();
        CooperativeContinuationR26.poll();
    }
    static final class Totals {
        long n,hits;
        final long[] rank=new long[3];
        void add(RankedResultR24 r){
            n++;hits+=r.hit;
            for(int i=0;i<3;i++)if(r.rank[i]==r.actual)rank[i]++;
        }
        Map<String,Object> report(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("n",n);m.put("hits",hits);m.put("k3Rate",n==0?null:hits/(double)n);
            for(int i=0;i<3;i++){
                m.put("rank"+(i+1)+"Hits",rank[i]);
                m.put("rank"+(i+1)+"HitRate",n==0?null:rank[i]/(double)n);
            }
            return m;
        }
    }
    static final class Stats {
        final String policy;
        String formalRead="NOT_REQUESTED",chain=StatsR27.sha256(PROTOCOL);
        final Totals all=new Totals(),acted=new Totals(),formal=new Totals();
        final Map<String,Long> excluded=new TreeMap<>();
        String first,last;
        long checked,pending,unrecoverable,unmatched;
        Stats(String policy){this.policy=policy;}
        void observe(RankedResultR24 r,Map<String,Object> real){
            checked++;
            if(!"VERIFIED".equals(r.reason)){
                excluded.put(r.reason,excluded.getOrDefault(r.reason,0L)+1);
                if("PENDING".equals(r.reason)||r.reason.startsWith("PIN_"))pending++;
                if("UNRECOVERABLE".equals(r.reason)||"MISSING_PROBABILITIES".equals(r.reason))unrecoverable++;
                chain=StatsR27.sha256(chain+"|"+r.ordinal+"|"+r.reason);return;
            }
            if(last==null)last=r.issue;
            first=r.issue;
            all.add(r);if(r.act==1)acted.add(r);
            String bound="";
            if(real!=null&&"SETTLED_EXACT".equals(real.get("state"))){
                if(r.act==1&&r.issue.equals(real.get("targetIssue"))&&Integer.valueOf(r.pos).equals(real.get("position"))&&
                        Arrays.asList(r.a,r.b,r.c).equals(real.get("numbers"))&&Integer.valueOf(r.actual).equals(real.get("actualNumber"))
                        &&Integer.valueOf(r.hit).equals(real.get("hit"))){
                    formal.add(r);bound=String.valueOf(real.get("settlementHash"));
                }else unmatched++;
            }
            chain=StatsR27.sha256(chain+"|"+r.seal+"|"+bound);
        }
        Map<String,Object> report(){
            Map<String,Object> m=all.report();
            m.put("policy",policy);m.put("allFrozen",all.report());m.put("shadowActs",acted.report());
            m.put("formalRead",formalRead);
            m.put("formal","READ_OK".equals(formalRead)?formal.report():null);m.put("unmatched",unmatched);
            m.put("first",first);m.put("last",last);m.put("checked",checked);
            m.put("pending",pending);m.put("unrecoverable",unrecoverable);
            m.put("excluded",excluded);m.put("chain",chain);m.put("randomExpectation",0.10);
            return m;
        }
    }

    private final class Formal {
        final Stats s;
        final String id;
        Map<String,Map<String,Object>> current=Collections.emptyMap();
        String low;
        boolean done;
        Formal(Stats s){
            this.s=s;id=MainlineFreezeProofR31.PREFIX+s.policy;
            s.formalRead=has(db,"r974_exact_real_receipt")?"READ_OK":"SOURCE_MISSING";
        }
        Map<String,Object> read(String issue){
            if(!"READ_OK".equals(s.formalRead))return null;
            if(!done&&(low==null||issue.compareTo(low)<0)){
                try{
                    Set<String> issues=new LinkedHashSet<>();
                    try(Cursor c=db.rawQuery("SELECT target_issue FROM r974_exact_real_receipt WHERE candidate_id=? "+
                            "AND target_issue<=? ORDER BY target_issue DESC LIMIT 60",new String[]{id,issue},cancellation)){
                        while(c.moveToNext()){
                            low=c.getString(0);
                            if(!issues.add(low))throw new IllegalStateException("DUPLICATE_TRADE");
                        }
                    }
                    done=issues.size()<60;
                    current=issues.isEmpty()?Collections.emptyMap():FormulaAccountsR24.originalResults(db,issues);
                    if(current.size()!=issues.size())s.formalRead="UNVERIFIED_RECEIPTS";
                }catch(RuntimeException error){
                    s.formalRead=ChartFactsR24.failure(error);current=Collections.emptyMap();
                }
            }
            Map<String,Object> row=current.get(issue);
            return row!=null&&id.equals(row.get("policy"))?row:null;
        }
    }
    Stats policy(String id){
        Stats cached=inventory.get(id);if(cached!=null)return cached;
        if(original==null){checkSnapshot();original=new RankSourcesR24(db);}
        Stats s=new Stats(id);
        Formal real=new Formal(s);
        String sql=projection(original.pit,original.journal)+" WHERE f.policy_hash=? AND f.status='FROZEN' "+
                "ORDER BY f.target_ordinal DESC";
        // Do not LIMIT raw rows. A pending target or malformed label cannot displace a valid older one.
        try(Cursor q=db.rawQuery(sql,new String[]{id},cancellation)){
            long previous=Long.MAX_VALUE;
            while(s.all.n<LIMIT&&q.moveToNext()){
                poll();
                if(q.getLong(1)>=previous)throw new IllegalStateException("AMBIGUOUS_RANKING_ORDINAL");
                previous=q.getLong(1);
                RankedResultR24 r=original.check(q,now,repairs);
                s.observe(r,"VERIFIED".equals(r.reason)?real.read(r.issue):null);
            }
        }
        inventory.put(id,s);return s;
    }
    Map<String,Object> capture(){
        checkSnapshot();
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("schema",ABI);m.put("rule",PROTOCOL);
        m.put("window","每个策略从最新期倒查，最多 2000 条合格已结冻结。影子动作与正式结算均为这个窗口的子集。");
        m.put("source","原冻结、原结算和开奖版本。命中标签只做核对。");
        m.put("authorizesReal",false);
        try(Cursor c=db.rawQuery("SELECT max(issue) FROM draws WHERE dirty=0",null,cancellation)){
            if(!c.moveToFirst())throw new IllegalStateException("RANKING_WATERMARK");
            m.put("sourceIssue",c.getString(0));
        }
        List<Object> rows=new ArrayList<>();
        long n=0,excluded=0;
        try(Cursor ids=db.rawQuery("SELECT policy_hash FROM r27_live_shadow WHERE status IN "+
                LiveShadowsR27.LIVE_STATES+" ORDER BY policy_hash",null,cancellation)){
            while(ids.moveToNext()){
                poll();Stats s=policy(ids.getString(0));
                n+=s.all.n;excluded+=s.checked-s.all.n;
                rows.add(s.report());
            }
        }
        m.put("rows",rows);m.put("eligible",n);m.put("excluded",excluded);
        m.put("status",n==0?"INSUFFICIENT":excluded==0?"READ_OK":"PARTIAL");
        checkSnapshot();
        m.put("contentHash",StatsR27.sha256(JsonR27.write(m)));
        return m;
    }
    void publish(ResearchWriteQueueR27.Batch target){
        Map<String,Object> state=new LinkedHashMap<>();
        state.put("schema",ABI);state.put("attempt",now);
        try{
            Map<String,Object> packet=capture();
            String json=JsonR27.write(packet);
            if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>98304)
                throw new IllegalStateException("RANKING_REPORT_ENVELOPE");
            state.put("status","READ_OK");state.put("contentHash",packet.get("contentHash"));
            if(original!=null)state.put("sourcePins",new ArrayList<>(original.pinsUsed));
            if(repairs!=null)target.ops.addAll(repairs.ops);
            target.add(PUT,"ranking",json,now);
        }catch(RuntimeException failure){
            state.put("status",ChartFactsR24.failure(failure));
            state.put("reason",failure.getClass().getSimpleName());
            // Never stamp a failed result with the previous payload or its date.
        }
        target.add(PUT,"ranking-state",JsonR27.write(state),now);
    }

    /** Compare the cached content address against a fresh computation in the
     * report's pinned read transaction. No use of the cache as a label. */
    static Map<String,Object> reopen(SQLiteDatabase db,CancellationSignal cancellation){
        Map<String,Object> report=new LinkedHashMap<>();
        String packet=null,lastState="NO_PUBLICATION";
        String version=OriginalResearchR24.version(db);
        long attempt=-1,published=-1;
        String lastHash=null;
        try(Cursor c=db.rawQuery("SELECT key,payload_json,updated_at FROM r27_chart_cache WHERE panel_id='report' "+
                "AND key IN('ranking','ranking-state') ORDER BY key",null,cancellation)){
            while(c.moveToNext()){
                String value=c.getString(1);
                if(value==null||value.length()>98304)continue;
                try{
                    Map<?,?> fields=(Map<?,?>)JsonR27.parse(value);
                    if(!ABI.equals(fields.get("schema")))continue;
                    if("ranking-state".equals(c.getString(0))){
                        if(!(fields.get("attempt") instanceof Number)||((Number)fields.get("attempt")).longValue()!=c.getLong(2))continue;
                        attempt=c.getLong(2);lastState=String.valueOf(fields.get("status"));
                        lastHash=String.valueOf(fields.get("contentHash"));
                    }else{
                        Object sha=fields.remove("contentHash");
                        if(!StatsR27.sha256(JsonR27.write(fields)).equals(sha))continue;
                        packet=value;published=c.getLong(2);
                    }
                }catch(RuntimeException malformed){ChartFactsR24.failure(malformed);}
            }
        }catch(RuntimeException error){lastState=ChartFactsR24.failure(error);}
        report.put("lastValidCacheAt",published>0?published:null);
        report.put("lastAttemptAt",attempt>0?attempt:null);report.put("cacheRead",lastState);
        try{
            long now=System.currentTimeMillis();
            Map<String,Object> raw=new RankingLedgerR24(db,now,cancellation,false).capture();
            if(!version.equals(OriginalResearchR24.version(db)))throw new IllegalStateException("R24_RANKING_SOURCE_CHANGED");
            boolean match="READ_OK".equals(lastState)&&attempt==published&&attempt>0&&attempt<=now
                    &&raw.get("contentHash").equals(lastHash)&&JsonR27.write(raw).equals(packet);
            report.put("cacheMatchesSnapshot",match);
            report.put("snapshot",raw);
            report.put("status",match?raw.get("status"):"ORIGINALS_ONLY");
        }catch(RuntimeException error){
            report.put("status",ChartFactsR24.failure(error));report.put("cacheMatchesSnapshot",false);
            report.put("snapshot",null);
        }
        return report;
    }
}
