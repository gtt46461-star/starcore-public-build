package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DrawHashR36;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/**
 * An observation of the committed original, never an input to qualification.
 * The live writer stores K3 in numerical order. Rank is reconstructed from
 * the original probabilities, with the same deterministic tie rule.
 */
public final class RankedResultR24 {
    static final String PROTOCOL="R24_RANK3_DESC_PROB_ASC_NUMBER_1";
    // The report owner is BUSINESS_STATE. These exact keys are never display history.
    static final String PREFIX="r24-rank-result/";
    static final String REVOKED="r24-rank-revoked/";
    static final String FIELDS="f.policy_hash,f.target_ordinal,f.target_issue,f.position,f.probabilities,"+
            "f.n1,f.n2,f.n3,f.act,f.status,f.frozen_at,f.deadline_at,f.hit,f.settled_at";
    static final String DRAW="d.issue,d.dirty,d.open_time,d.first_seen_at,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10";
    static final String JOIN=" LEFT JOIN draws d ON d.issue=f.target_issue ";
    static final String KEY="CAST(f.target_ordinal AS TEXT)";
    static final String SEALED=" LEFT JOIN r27_chart_cache k ON k.panel_id='"+PREFIX+"'||f.policy_hash AND k.key="+KEY+
            " LEFT JOIN r27_chart_cache v ON v.panel_id='"+REVOKED+"'||f.policy_hash AND v.key="+KEY+" ";
    static final String DENIED="EXISTS(SELECT 1 FROM r30_pit_violation x WHERE x.policy_hash=f.policy_hash AND x.target_ordinal=f.target_ordinal)";
    static final String INSERT="INSERT OR IGNORE INTO r27_chart_cache(panel_id,key,payload_json,updated_at) ";
    static boolean has(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{table})){
            return c.moveToFirst();
        }
    }
    // Deleting a hot row is normal retention. Replacement, number changes,
    // dirtying or first-seen changes supersede a previously sealed version.
    private static String last(String action,String col){
        return "coalesce((SELECT z.event_seq FROM r31_source_event z WHERE z.operation='"+action+
                "' AND z."+col+"=f.target_ordinal AND z.source_name='draws' ORDER BY z.event_seq DESC LIMIT 1),0)";
    }
    static String revision(boolean journal){
        return !journal?"0":"max("+last("INSERT","new_ordinal")+","+last("UPDATE","old_ordinal")+","+last("UPDATE","new_ordinal")+")";
    }
    static String projection(boolean pit,boolean journal){
        return "SELECT "+FIELDS+","+DRAW+",k.payload_json,v.key,"+(pit?DENIED:"0")+","+revision(journal)+" FROM r27_live_frozen f "+JOIN+SEALED;
    }
    static boolean exact(Cursor c,int first,int last){
        for(int i=first;i<=last;i++)if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return false;
        return true;
    }
    static final class Opened {
        final Models.Draw draw;
        final long known;
        Opened(String issue,long time,long known,int[] numbers){
            this.known=known;
            draw=new Models.Draw();draw.issue=issue;draw.openTime=time;draw.numbers=numbers;
        }
        static Opened live(Cursor c){
            if(c.isNull(14)||!exact(c,15,27)||c.getLong(15)!=0)return null;
            int[] numbers=new int[10];for(int i=0;i<10;i++)numbers[i]=small(c,18+i);
            return new Opened(c.getString(14),c.getLong(16),c.getLong(17),numbers);
        }
        static Opened fromReceipt(String json,String issue){
            if(json==null||json.length()>4096)return null;
            try{
                Map<?,?> source=(Map<?,?>)JsonR27.parse(json);
                if(!issue.equals(source.get("issue")))return null;
                List<?> row=(List<?>)source.get("permutation");
                if(row.size()!=10)return null;
                int[] numbers=new int[10];
                for(int i=0;i<10;i++)numbers[i]=((Number)row.get(i)).intValue();
                return new Opened(issue,((Number)source.get("opened")).longValue(),
                        ((Number)source.get("known")).longValue(),numbers);
            }catch(RuntimeException bad){ChartFactsR24.failure(bad);return null;}
        }
    }
    static int small(Cursor c,int column){
        long v=c.getLong(column);return v<0||v>10?-3:(int)v;
    }
    final String policy,issue;
    final int pos,a,b,c,act;
    int hit;
    final long ordinal,freeze,deadline;
    long settled,revision;
    final byte[] raw;
    final boolean frozen,wellTyped;
    int[] rank;
    int actual;
    String reason,seal;
    Opened source;
    RankedResultR24(Cursor r){
        policy=r.getString(0);ordinal=r.getLong(1);issue=r.getString(2);pos=small(r,3);
        raw=r.getType(4)==Cursor.FIELD_TYPE_BLOB?r.getBlob(4):null;
        a=small(r,5);b=small(r,6);c=small(r,7);act=small(r,8);frozen="FROZEN".equals(r.getString(9));
        freeze=r.getLong(10);deadline=r.getLong(11);
        hit=r.getLong(12)==-1?-1:r.getLong(12)==-2?-2:small(r,12);settled=r.getLong(13);
        wellTyped=exact(r,1,1)&&exact(r,3,3)&&exact(r,5,8)&&exact(r,10,13);
    }
    boolean eligible(long now){
        if(!wellTyped||!frozen||policy==null||policy.isEmpty()||!TargetIssueResolver.isValid(issue)
                ||TargetIssueResolver.sequenceOrdinalSU1(issue)!=ordinal||pos<1||act<0||act>1
                ||a<1||a>=b||b>=c||freeze<=0||deadline<=LiveShadowsR27.FREEZE_MARGIN_MS
                ||freeze>=deadline-LiveShadowsR27.FREEZE_MARGIN_MS){reason="INVALID_FREEZE";return false;}
        if((hit==-1||hit==-2)&&settled==0){reason="PENDING";return false;}
        if(hit<0||hit>1||settled<=freeze||settled>now){reason="INVALID_SETTLEMENT";return false;}
        if(raw==null||raw.length!=80){reason="MISSING_PROBABILITIES";return false;}
        double[] p;
        try{p=ProbabilityOriginalR24.decode(raw,null,1e-7);}
        catch(IllegalArgumentException invalid){
            reason=ProbabilityOriginalR24.MASS.equals(invalid.getMessage())?"INVALID_MASS":"INVALID_PROBABILITIES";
            return false;
        }
        rank=MatrixConsistencyR27.rank3(MatrixConsistencyR27.surface(pos,p),pos);
        int[] k=rank.clone();Arrays.sort(k);
        if(k[0]!=a||k[1]!=b||k[2]!=c){reason="K3_CONFLICT";return false;}
        return true;
    }
    boolean resolve(Opened original,String sealed){
        if(original==null){reason=sealed==null?"UNRECOVERABLE":"INVALID_RECEIPT";return false;}
        Models.Draw d=original.draw;
        if(!issue.equals(d.issue)||!ReplayDatasetR27.legal(d.numbers)||freeze>=original.known||freeze>=d.openTime
                ||settled<original.known||settled<d.openTime){reason="DRAW_OR_TIME_CONFLICT";return false;}
        actual=d.numbers[pos-1];
        if((actual==a||actual==b||actual==c?1:0)!=hit){reason="HIT_CONFLICT";return false;}
        source=original;
        String json=encode();
        if(sealed!=null&&!json.equals(sealed)){reason="RECEIPT_CONFLICT";return false;}
        reason="VERIFIED";return true;
    }
    String encode(){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("abi",PROTOCOL);m.put("policy",policy);m.put("ordinal",ordinal);m.put("issue",issue);
        m.put("position",pos);m.put("k3",Arrays.asList(a,b,c));m.put("act",act);
        m.put("frozen",freeze);m.put("deadline",deadline);m.put("probabilities",StatsR27.sha256(raw));
        m.put("freezeHash",StatsR27.sha256(JsonR27.write(m)));
        m.put("rank",Arrays.asList(rank[0],rank[1],rank[2]));m.put("actual",actual);
        m.put("opened",source.draw.openTime);m.put("known",source.known);
        List<Integer> nums=new ArrayList<>(10);for(int n:source.draw.numbers)nums.add(n);
        m.put("permutation",nums);m.put("drawAbi",DrawHashR36.CURRENT_VERSION);
        m.put("drawHash",DrawHashR36.sha256V2(source.draw));
        m.put("sourceRevision",revision);m.put("hit",hit);m.put("settled",settled);
        seal=StatsR27.sha256(JsonR27.write(m));m.put("settlementHash",seal);
        return JsonR27.write(m);
    }

    public static final class Observation {
        public final int position,n1,n2,n3,hit,actual;
        public final String issue,status,rankReceipt;
        public final boolean acted;
        private final int[] permutation;
        int[] opened(){return permutation==null?null:permutation.clone();}
        Observation(RankedResultR24 r,String rawStatus){
            position=r.pos;n1=r.a;n2=r.b;n3=r.c;hit=r.hit;issue=r.issue;
            actual=r.actual;acted=r.act==1;rankReceipt=r.seal;
            boolean skip=r.wellTyped&&r.act==0&&("ABSTAIN_SET_SUPPORT".equals(rawStatus)
                    ||"SKIPPED_GAP".equals(rawStatus)||"DEADLINE_MISSED".equals(rawStatus))
                    &&TargetIssueResolver.isValid(issue)&&TargetIssueResolver.sequenceOrdinalSU1(issue)==r.ordinal
                    &&"INVALID_FREEZE".equals(r.reason);
            status=skip?"ABSTAIN":r.reason;
            permutation="VERIFIED".equals(status)&&r.source!=null?r.source.draw.numbers.clone():null;
        }
    }
    public static Deque<Observation> observations(SQLiteDatabase db,String policy,long before,int count,
            android.os.CancellationSignal signal){
        if(count<1||count>120)throw new IllegalArgumentException("OBSERVATION_LIMIT");
        RankSourcesR24 read=new RankSourcesR24(db);
        Deque<Observation> rows=new ArrayDeque<>();
        long now=System.currentTimeMillis();
        String sql=projection(read.pit,read.journal)+" WHERE f.policy_hash=? AND f.target_ordinal<? "+
                "ORDER BY f.target_ordinal DESC LIMIT "+count;
        try(Cursor c=db.rawQuery(sql,new String[]{policy,Long.toString(before)},signal)){
            while(c.moveToNext()){
                if(signal!=null)signal.throwIfCanceled();
                rows.addFirst(new Observation(read.check(c,now,null),c.getString(9)));
            }
        }
        return rows;
    }
    static boolean hasTimes(SQLiteDatabase db){
        boolean open=false,seen=false;
        try(Cursor fields=db.rawQuery("PRAGMA table_info(draws)",null)){
            while(fields.moveToNext()){
                open|="open_time".equals(fields.getString(1));
                seen|="first_seen_at".equals(fields.getString(1));
            }
        }
        return open&&seen;
    }
    /** A conditional insert immediately after the outcome UPDATE. A stale or
     * rolled back update cannot publish a ranking record. The original
     * qualification guard and the statement/bind budgets still apply. */
    static void append(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,String id,long ordinal,int value,
            long at,boolean pit,boolean journal,LiveInputR24 scope){
        String sql="SELECT "+FIELDS+","+DRAW+","+revision(journal)+" FROM r27_live_frozen f "+JOIN+
                " WHERE f.policy_hash=? AND f.target_ordinal=? AND f.hit IN(-1,-2) AND f.status='FROZEN'"+
                (pit?" AND NOT "+DENIED:"");
        try(Cursor q=db.rawQuery(scope.query(sql),new String[]{id,Long.toString(ordinal)})){
            if(!q.moveToFirst())return;
            RankedResultR24 r=new RankedResultR24(q);
            if(r.settled!=0)return;
            r.hit=value;r.settled=at;r.revision=q.getLong(28);
            if(!r.eligible(at)||!r.resolve(Opened.live(q),null)||q.moveToNext())return;
            r.save(batch,pit,true,journal,scope);
        }
    }
    void save(ResearchWriteQueueR27.Batch batch,boolean pit,boolean live,boolean journal,LiveInputR24 scope){
        String sql=INSERT+"SELECT ?,?,?,? FROM r27_live_frozen f "+JOIN+
                " WHERE f.policy_hash=? AND f.target_ordinal=? AND f.target_issue=? AND f.position=? "+
                "AND f.status='FROZEN' AND hex(f.probabilities)=? AND f.n1=? AND f.n2=? AND f.n3=? "+
                "AND f.act=? AND f.frozen_at=? AND f.deadline_at=? AND f.hit=? AND f.settled_at=?"+
                (pit?" AND NOT "+DENIED:"");
        StringBuilder bytes=new StringBuilder(160);
        for(byte n:raw)bytes.append(Character.forDigit(n>>4&15,16)).append(Character.forDigit(n&15,16));
        List<Object> args=new ArrayList<>(Arrays.asList(PREFIX+policy,Long.toString(ordinal),encode(),settled,
                policy,ordinal,issue,pos,bytes.toString().toUpperCase(Locale.ROOT),a,b,c,act,freeze,deadline,hit,settled));
        if(live){
            sql+=" AND d.dirty=0 AND d.open_time=? AND d.first_seen_at=?";
            args.add(source.draw.openTime);args.add(source.known);
            for(int i=0;i<10;i++){sql+=" AND d.n"+(i+1)+"=?";args.add(source.draw.numbers[i]);}
        }else sql+=" AND d.issue IS NULL";
        if(journal){sql+=" AND "+revision(true)+"=?";args.add(revision);}
        batch.add(scope.query(sql),args.toArray());
    }
}
