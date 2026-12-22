package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24;
import java.util.*;

/**
 * Predraw evidence for R27. An INSERT timestamp is a lower bound, not the
 * time the writer returned. Capture the before/after edges of the actual
 * writer call. A lost return has no reconstruction path. No draw is read
 * while publishing a stamp.
 */
final class FreezeReturnR24 {
    static final String STAMP="r29_freeze_return_r24", RESULT="r29_freeze_verdict_r24";
    static final String CREATE_STAMP="CREATE TABLE IF NOT EXISTS "+STAMP+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,target_issue TEXT NOT NULL,frozen_hash TEXT NOT NULL,"+
            "start_boot TEXT NOT NULL,start_wall INTEGER NOT NULL,start_elapsed INTEGER NOT NULL,"+
            "end_boot TEXT NOT NULL,returned_at INTEGER NOT NULL,end_elapsed INTEGER NOT NULL,"+
            "stamp_hash TEXT NOT NULL,on_time INTEGER NOT NULL CHECK(on_time IN(0,1)),PRIMARY KEY(policy_hash,target_ordinal))";
    static final String CREATE_RESULT="CREATE TABLE IF NOT EXISTS "+RESULT+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,target_issue TEXT NOT NULL,stamp_hash TEXT NOT NULL,"+
            "input_hash TEXT NOT NULL,open_time INTEGER NOT NULL,first_seen_at INTEGER NOT NULL,fetch_time INTEGER NOT NULL,"+
            "actual INTEGER NOT NULL,hit INTEGER NOT NULL,settled_at INTEGER NOT NULL,reason TEXT NOT NULL,"+
            "result_hash TEXT NOT NULL,PRIMARY KEY(policy_hash,target_ordinal))";
    static String immutable(String table,String op){
        return "CREATE TRIGGER IF NOT EXISTS "+table+"_no_"+op.toLowerCase(Locale.ROOT)+" BEFORE "+op+" ON "+table+
                ("INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+table+" r WHERE r.policy_hash=NEW.policy_hash AND r.target_ordinal=NEW.target_ordinal)":"")+
                " BEGIN SELECT RAISE(ABORT,'R24_FREEZE_EVIDENCE_APPEND_ONLY'); END";
    }
    static String proven(String row){
        return "EXISTS(SELECT 1 FROM "+RESULT+" v JOIN "+STAMP+" t ON t.policy_hash=v.policy_hash"+
                " AND t.target_ordinal=v.target_ordinal AND t.stamp_hash=v.stamp_hash AND t.target_issue=v.target_issue"+
                " WHERE v.policy_hash="+row+".policy_hash AND v.target_ordinal="+row+".target_ordinal"+
                " AND v.target_issue="+row+".target_issue AND v.hit="+row+".hit AND v.settled_at="+row+".settled_at"+
                " AND t.on_time=1 AND v.reason='VALID')";
    }
    static String key(String id,long n){return id+"/"+n;}
    static String hash(Object... fields){return StatsR27.sha256(JsonR27.write(Arrays.asList(fields)));}
    static final String SELECT="SELECT "+RankedResultR24.FIELDS+","+
            "q.first_ordinal,q.registered_at,q.origin,s.promoted_at,s.global_index,"+
            "t.target_issue,t.frozen_hash,t.start_boot,t.start_wall,t.start_elapsed,t.end_boot,t.returned_at,t.end_elapsed,t.stamp_hash,"+
            "v.target_issue,v.stamp_hash,v.input_hash,v.open_time,v.first_seen_at,v.fetch_time,v.actual,v.hit,v.settled_at,v.reason,v.result_hash"+
            " FROM r27_live_frozen f LEFT JOIN r29_qual_calendar q ON q.experiment_id=f.policy_hash"+
            " LEFT JOIN r27_live_shadow s ON s.policy_hash=f.policy_hash"+
            " LEFT JOIN "+STAMP+" t ON t.policy_hash=f.policy_hash AND t.target_ordinal=f.target_ordinal"+
            " LEFT JOIN "+RESULT+" v ON v.policy_hash=f.policy_hash AND v.target_ordinal=f.target_ordinal ";
    static final class Edge {
        final String boot;
        final long wall,elapsed;
        Edge(String b,long w,long m){boot=b;wall=w;elapsed=m;}
        static Edge now(){return new Edge(IssueTimelineWriterR30.bootId(),System.currentTimeMillis(),SystemClock.elapsedRealtime());}
    }
    private static String stamp(String frozen,Edge a,Edge b){
        return hash("R24_RETURN_1",frozen,a.boot,a.wall,a.elapsed,b.boot,b.wall,b.elapsed);
    }
    static final class Fact {
        final RankedResultR24 f;
        final String status,origin,freezeHash,proof,storedFreeze,storedIssue;
        final long first,registered;
        final Edge begin,end;
        final Verdict verdict;
        final boolean calendar;
        Fact(Cursor c){
            f=new RankedResultR24(c);status=c.getString(9);
            calendar=!c.isNull(14);
            first=calendar?c.getLong(14):0;
            registered=calendar?c.getLong(15):c.getLong(17);
            origin=calendar?c.getString(16):c.getLong(18)<=0&&!c.isNull(18)?"OBSERVER":"UNKNOWN";
            freezeHash=hash("R24_PREDRAW_1",f.policy,f.ordinal,f.issue,f.pos,
                    f.raw==null?"":StatsR27.sha256(f.raw),f.a,f.b,f.c,f.act,status,f.freeze,f.deadline,first,registered,origin);
            storedIssue=c.getString(19);storedFreeze=c.getString(20);
            begin=new Edge(c.getString(21),c.getLong(22),c.getLong(23));
            end=new Edge(c.getString(24),c.getLong(25),c.getLong(26));proof=c.getString(27);
            verdict=c.isNull(28)?null:new Verdict(this,c);
        }
        String key(){return FreezeReturnR24.key(f.policy,f.ordinal);}
        boolean hold(){return "ABSTAIN_SET_SUPPORT".equals(status)&&f.act==0&&f.a==0&&f.b==0&&f.c==0;}
        boolean validProbability(){
            return hold()?ProbabilityOriginalR24.abstention(f.raw)
                    :ProbabilityOriginalR24.valid(f.raw,PitGuardR30.PROB_SUM_TOLERANCE);
        }
        String predraw(){
            if(proof==null)return "RETURN_MISSING";
            if(!f.issue.equals(storedIssue)||!freezeHash.equals(storedFreeze)||!stamp(freezeHash,begin,end).equals(proof))
                return "RETURN_ORIGINAL_CHANGED";
            return predraw(begin,end);
        }
        String predraw(Edge begin,Edge end){
            if(!f.wellTyped||!LiveInputR24.exact(f.issue,f.ordinal)||f.pos<1)return "ISSUE_ORDINAL_OR_POSITION";
            if(!hold()&&(!f.frozen||f.act<0||f.act>1||f.a<1||f.b<1||f.c<1||f.a==f.b||f.a==f.c||f.b==f.c))
                return "MISSING_OR_INVALID_FREEZE";
            if(!validProbability())return "PREDICTION_INVALID";
            if(registered<=0||registered>=f.freeze||first>f.ordinal
                    ||(calendar?first<=0||!"REGISTERED_BEFORE_FUTURE".equals(origin):!"OBSERVER".equals(origin)))
                return "REGISTRATION_UNPROVEN";
            if(begin.boot==null||begin.boot.trim().isEmpty()||!begin.boot.equals(end.boot))return "BOOT_UNPROVEN";
            if(begin.wall<=0||begin.elapsed<0||end.elapsed<begin.elapsed||begin.wall>f.freeze||end.wall<f.freeze
                    ||Math.abs((end.wall-begin.wall)-(end.elapsed-begin.elapsed))>1000L)return "CLOCK_UNPROVEN";
            if(f.deadline<=0||end.wall>=f.deadline-LiveShadowsR27.FREEZE_MARGIN_MS)return "SCHEDULED_MARGIN_MISSED";
            return null;
        }
        String review(long opened,long seen,long fetched,long at){
            String issue=predraw();if(issue!=null)return issue;
            if(opened<=0||seen<opened||fetched<opened||seen>at||opened>at||fetched>at)return "DRAW_CLOCK_UNPROVEN";
            if(end.wall>=opened-LiveShadowsR27.FREEZE_MARGIN_MS)return "ACTUAL_MARGIN_MISSED";
            if(end.wall>=seen||end.wall>=fetched)return "FIRST_SEEN_BEFORE_RETURN";
            return null;
        }
        int hit(int actual){return f.frozen&&(actual==f.a||actual==f.b||actual==f.c)?1:0;}
        boolean valid(){
            return verdict!=null&&verdict.valid(this);
        }
        boolean same(OriginalR24 d){
            return d!=null&&valid()&&d.hash.equals(verdict.input)&&d.at(f.pos)==verdict.actual
                    &&d.opened==verdict.opened&&d.seen==verdict.seen&&d.fetched==verdict.fetched;
        }
    }
    static final class Verdict {
        final String issue,stamp,input,reason,seal;
        final long opened,seen,fetched,settled;
        final int actual,hit;
        Verdict(Fact fact,Cursor c){
            issue=c.getString(28);stamp=c.getString(29);input=c.getString(30);opened=c.getLong(31);seen=c.getLong(32);
            fetched=c.getLong(33);actual=c.getInt(34);hit=c.getInt(35);settled=c.getLong(36);reason=c.getString(37);seal=c.getString(38);
        }
        Verdict(Fact fact,OriginalR24 d,long now){
            issue=d.issue;stamp=fact.proof==null?"":fact.proof;input=d.hash;opened=d.opened;seen=d.seen;fetched=d.fetched;settled=now;
            String rejected=fact.review(opened,seen,fetched,now);
            actual=rejected==null?d.at(fact.f.pos):-1;hit=rejected==null?fact.hit(actual):-1;
            reason=rejected==null?"VALID":rejected;seal=digest(fact);
        }
        String digest(Fact fact){
            return hash("R24_FUTURE_LABEL_1",fact.freezeHash,issue,stamp,input,opened,seen,fetched,actual,hit,settled,reason);
        }
        boolean valid(Fact fact){
            return "VALID".equals(reason)&&issue!=null&&issue.equals(fact.f.issue)&&stamp!=null&&stamp.equals(fact.proof)&&actual>0&&actual<=10
                    &&hit==fact.hit(actual)&&fact.f.hit==hit&&settled==fact.f.settled
                    &&fact.review(opened,seen,fetched,settled)==null&&seal!=null&&seal.equals(digest(fact));
        }
        void append(ResearchWriteQueueR27.Batch batch,Fact fact){
            batch.add("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    fact.f.policy,fact.f.ordinal,issue,stamp,input,opened,seen,fetched,actual,hit,settled,reason,seal);
        }
    }
    static final class Key {
        final String policy;
        final long ordinal;
        Key(String id,long target){policy=id;ordinal=target;}
        String key(){return FreezeReturnR24.key(policy,ordinal);}
    }
    static Map<String,Fact> facts(SQLiteDatabase db,List<Key> ids){
        Map<String,Fact> result=new LinkedHashMap<>();
        for(int i=0;i<ids.size();i+=96){
            StringBuilder where=new StringBuilder();
            List<String> args=new ArrayList<>();
            for(Key k:ids.subList(i,Math.min(ids.size(),i+96))){
                if(where.length()>0)where.append(" OR ");
                where.append("(f.policy_hash=? AND f.target_ordinal=?)");
                args.add(k.policy);args.add(String.valueOf(k.ordinal));
            }
            try(Cursor c=db.rawQuery(SELECT+" WHERE "+where,args.toArray(new String[0]))){
                while(c.moveToNext()){
                    Fact f=new Fact(c);
                    if(result.put(f.key(),f)!=null)throw new IllegalStateException("R24_DUPLICATE_RETURN");
                }
            }
        }
        return result;
    }
    static Fact one(SQLiteDatabase db,String policy,long ordinal){
        Key key=new Key(policy,ordinal);return facts(db,Collections.singletonList(key)).get(key.key());
    }
    static List<Fact> range(SQLiteDatabase db,String policy,long first,long last){
        List<Fact> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery(SELECT+" WHERE f.policy_hash=? AND f.target_ordinal BETWEEN ? AND ? ORDER BY f.target_ordinal",
                new String[]{policy,String.valueOf(first),String.valueOf(last)})){
            while(c.moveToNext())rows.add(new Fact(c));
        }
        return rows;
    }

    /** Bound inside the writer to the original actually inserted by this call.
     * Neither a second callback nor an existing row can obtain a new time. */
    static final class Attempt {
        final List<Key> keys;
        final Edge before;
        private final Map<String,Fact> captured=new LinkedHashMap<>();
        private boolean finished;
        Attempt(ResearchWriteQueueR27.Batch batch,List<Key> scheduled,Edge start){
            before=start;keys=Collections.unmodifiableList(new ArrayList<>(scheduled));
            batch.guardBefore(db->facts(db,keys).isEmpty()?0:-1);
            batch.guardAfter(db->{
                captured.clear();
                for(Fact f:facts(db,keys).values()){
                    if(f.proof!=null||f.verdict!=null||f.f.hit!=-1||f.f.settled!=0)return -1;
                    captured.put(f.key(),f);
                }
                return 0;
            });
        }
        synchronized List<ResearchWriteQueueR27.Batch> returned(Edge after){
            if(finished)return Collections.emptyList();
            finished=true;
            List<ResearchWriteQueueR27.Batch> out=new ArrayList<>();
            List<Fact> originals=new ArrayList<>(captured.values());
            for(int i=0;i<originals.size();i+=20){
                List<Fact> part=originals.subList(i,Math.min(i+20,originals.size()));
                ResearchWriteQueueR27.Batch batch=new ResearchWriteQueueR27.Batch();
                List<Key> selected=new ArrayList<>();
                for(Fact f:part){
                    selected.add(new Key(f.f.policy,f.f.ordinal));
                    batch.add("INSERT INTO "+STAMP+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                            f.f.policy,f.f.ordinal,f.f.issue,f.freezeHash,before.boot,before.wall,before.elapsed,
                            after.boot,after.wall,after.elapsed,stamp(f.freezeHash,before,after),f.predraw(before,after)==null?1:0);
                }
                batch.guardBefore(db->{
                    Map<String,Fact> read=facts(db,selected);
                    for(Fact f:part){
                        Fact current=read.get(f.key());
                        if(current==null||!current.freezeHash.equals(f.freezeHash)||current.f.hit!=-1
                                ||current.f.settled!=0||current.proof!=null||current.verdict!=null)return -1;
                    }
                    return 0;
                });
                Set<Long> touched=new LinkedHashSet<>();
                for(Fact f:part)touched.add(f.f.ordinal);
                for(Long n:touched)OpportunityR24.project(batch,n);
                QualificationInboxR29.requireBudgetR31(batch,1,part.size()*96L);
                out.add(batch);
            }
            return out;
        }
    }
    static Attempt attach(ResearchWriteQueueR27.Batch b,List<LiveShadowsR27.Shadow> roster,long target){
        List<Key> scheduled=new ArrayList<>();
        for(LiveShadowsR27.Shadow row:roster)scheduled.add(new Key(row.id,target));
        // An all-position policy must publish exactly the unique selected
        // site and its supporting board in this same writer transaction.
        for(var s:roster)if(BoardProgramR24.root(s.spec)){
            final String id=s.id;final PolicySpecR27 spec=s.spec;
            b.guardAfter(db->{
                Fact x=one(db,id,target);
                if(x==null)return -1;
                if(!x.f.frozen)return x.f.pos==0&&x.f.act==0&&"SKIPPED_GAP".equals(x.status)?0:-1;
                return BoardOriginalR24.matches(db,spec,id,target,x.f.pos)?0:-1;
            });
        }
        return new Attempt(b,scheduled,Edge.now());
    }
    private FreezeReturnR24(){}
}
