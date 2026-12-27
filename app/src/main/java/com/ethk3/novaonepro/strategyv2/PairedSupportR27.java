package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;
import static com.ethk3.novaonepro.strategyv2.PairedFenceR24.*;
import static com.ethk3.novaonepro.strategyv2.ControlRegistryR24.SCOPE;

/** R27 V1 scope. Establish comparison support before computing its original
 * lower bounds. Only the background worker walks labels. The certifier,
 * final writer and consumer reopen the same version by indexed keys. */
final class PairedSupportR27 {
    static final String KEY="pairedOriginalsR27V1";
    static final String BEFORE="SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal<? AND hit>=0 LIMIT 1";
    static final String AFTER="SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal>? AND hit>=0 LIMIT 1";
    private static final String[] ROLES={"POLICY","I00","SHUFFLED"};
    static boolean outside(SQLiteDatabase db,String sql,String id,long limit){
        try(Cursor c=db.rawQuery(sql,new String[]{id,String.valueOf(limit)})){return c.moveToFirst();}
    }
    static final class Source {
        final ControlRegistryR24.Scope scope;
        final String epoch,head,id,registration;
        final ClosedSegmentR24[] segments=new ClosedSegmentR24[3];
        final SequentialQualificationR27.State owner;
        final long revision;
        Source(SQLiteDatabase db,ControlRegistryR24.Scope scope){
            this.scope=scope;id=scope.id;epoch=PairedFenceR24.epoch(db);revision=SchemaR27.liveSourceRevision(db);
            String[] ids=scope.ids();
            for(int i=0;i<ids.length;i++)segments[i]=ClosedSegmentR24.read(db,ids[i]);
            owner=StoreR27.readEprocess(db,id);
            registration=PromotionLedgerR35.binding(db,id);
            head=hash(scope.proof,epoch,revision,digest(0),digest(1),digest(2));
        }
        private String digest(int i){return segments[i]==null?null:segments[i].digest;}
        boolean consistent(){
            if(registration.isEmpty()||owner==null||segments[0]==null||scope.first!=segments[0].first||scope.at!=segments[0].registered
                    ||owner.globalIndex!=segments[0].globalIndex||owner.n!=segments[0].n
                    ||!Double.isFinite(owner.targetActRate)||owner.targetActRate<=0||owner.targetActRate>1||revision<0)return false;
            for(int i=1;i<3;i++){
                var s=segments[i];var a=i==1?scope.pair.random:scope.pair.shuffled;
                if(s==null||s.globalIndex!=a.index||s.registered!=a.at||s.first!=a.first||s.first>scope.first)return false;
            }
            return true;
        }
        boolean current(SQLiteDatabase db){
            var now=ControlRegistryR24.scope(db,id);
            if(now==null)return false;
            Source x=new Source(db,now);
            return x.consistent()&&head.equals(x.head);
        }
        String problem(SQLiteDatabase db,long last){
            if(!consistent())return "PREFIX";
            for(int i=0;i<3;i++){
                var s=segments[i];
                if(!s.endsAt(last))return ROLES[i]+"_PREFIX";
                try(Cursor c=db.rawQuery("SELECT blocked_reason,consumed_total FROM r29_qual_cursor WHERE experiment_id=?",
                        new String[]{s.experiment})){
                    if(!c.moveToFirst()||c.getLong(1)!=s.n||!("NONE".equals(c.getString(0))||"NOT_DUE".equals(c.getString(0))))
                        return ROLES[i]+"_INCOMPLETE";
                }
            }
            if(outside(db,BEFORE,id,scope.first)||outside(db,AFTER,id,last))return "POLICY_SCOPE";
            return null;
        }
        PairedFoldR24 empty(){return new PairedFoldR24(scope.first,scope.proof,owner,registration);}
    }
    private static String tipProof(Source s,long through,String body,String scores){
        return hash("R24_PAIR_TIP_1",s.scope.proof,s.epoch,s.id,through,body,scores);
    }
    static final class Tip {
        final PairedFoldR24 fold;
        String previous,proof,reason;
        Tip(SQLiteDatabase db,Source s){
            fold=s.empty();
            try(Cursor c=db.rawQuery("SELECT scope,epoch,through_ordinal,fold_json,summary_hash,proof FROM "+TIP+
                    " WHERE id=?",new String[]{s.id})){
                if(!c.moveToFirst())return;
                previous=c.getString(5);
                if(!s.epoch.equals(c.getString(1)))return;
                reason="CHECKPOINT_CONFLICT";
                if(!s.scope.proof.equals(c.getString(0))||c.isNull(3)||c.getString(3).length()>16384||
                        !tipProof(s,c.getLong(2),c.getString(3),c.getString(4)).equals(previous))return;
                try{fold.restore(c.getString(3));}catch(RuntimeException damaged){return;}
                if(fold.through()!=c.getLong(2)||!hash(fold.summary()).equals(c.getString(4)))return;
                if(fold.paid.n%SupportRowsR24.LIMIT==0){
                    try(Cursor page=db.rawQuery("SELECT 1 FROM "+PAGE+" WHERE id=? AND summary_hash=? AND originals_hash=? "+
                            "AND epoch=? AND through_ordinal=? AND experiment=? AND scope=?",
                            new String[]{previous,c.getString(4),fold.root,s.epoch,String.valueOf(fold.through()),s.id,s.scope.proof})){
                        if(!page.moveToFirst())return;
                    }
                }
                proof=previous;reason=null;
            }
        }
    }

    static final class Page {
        final Map<String,Object> details=new LinkedHashMap<>();
        final Map<String,Long> failures=new LinkedHashMap<>();
        final int[] gaps=new int[3],pairs=new int[2];
        final long from,to,expected;
        int valid;
        String reason;
        Page(SQLiteDatabase db,Source s,PairedFoldR24 fold,long last){
            from=fold.through()+1;
            to=Math.min(last,from+SupportRowsR24.LIMIT-1-fold.paid.n%SupportRowsR24.LIMIT);
            expected=last-s.scope.first+1;
            if(to<from){reason="PREFIX_AHEAD";return;}
            Map<String,com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24> labels=SupportRowsR24.labels(db,from,to);
            SupportRowsR24[] arms=new SupportRowsR24[3];
            PolicySpecR27[] programs={s.scope.spec,s.scope.pair.random.spec,s.scope.pair.shuffled.spec};
            for(int i=0;i<arms.length;i++)arms[i]=new SupportRowsR24(db,s.segments[i],from,to,labels,programs[i]);
            for(int k=0;k<=to-from;k++){
                boolean ok=true;
                for(int i=0;i<3;i++){
                    String fault=arms[i].gap[k];
                    if(fault!=null){
                        ok=false;gaps[i]++;
                        String key=ROLES[i]+"_"+fault;
                        if(reason==null)reason=key;
                        failures.put(key,failures.getOrDefault(key,0L)+1);
                    }else if(i>0&&arms[0].gap[k]==null)pairs[i-1]++;
                }
                if(!ok)continue;
                valid++;
                // A page with any gap is discarded atomically. Later dates
                // remain visible in diagnostics but cannot repair a hole.
                if(reason==null&&!fold.add(arms[0].valid[k],arms[1].valid[k],arms[2].valid[k]))
                    reason="E_PROCESS_OR_ROLE_CONFLICT";
            }
            details.put("from",from);details.put("to",to);details.put("registeredFirst",s.scope.first);
            details.put("targetThrough",last);details.put("opportunitiesDue",expected);
            details.put("notVisited",last-to);details.put("validTriplesInPage",valid);
            details.put("policyGaps",gaps[0]);details.put("i00Gaps",gaps[1]);details.put("shuffledGaps",gaps[2]);
            details.put("pairsI00",pairs[0]);details.put("pairsShuffled",pairs[1]);details.put("gaps",failures);
            details.put("versions",Arrays.asList(s.scope.candidateVersion,s.scope.pair.random.proof,s.scope.pair.shuffled.proof));
        }
    }
    static boolean calendar(long ordinal){
        try{
            return ordinal>0&&LiveInputR24.exact(TargetIssueResolver.fromSequenceOrdinalSU1(ordinal),ordinal);
        }catch(IllegalArgumentException invalid){return false;}
    }
    static ResearchWriteQueueR27.Batch prepare(SQLiteDatabase db,String id,long last){
        if(!calendar(last))return null;
        var scope=ControlRegistryR24.scope(db,id);
        if(scope==null||last<scope.first||!calendar(scope.first))return null;
        Source s=new Source(db,scope);
        if(!s.consistent())return null;
        Tip t=new Tip(db,s);
        if(t.reason!=null||t.fold.through()>=last)return null;
        Page p=new Page(db,s,t.fold,last);
        if(p.reason==null&&p.to==last){
            p.reason=s.problem(db,last);
            if(p.reason==null&&!t.fold.exact(s.owner))p.reason="PAID_REPLAY_MISMATCH";
        }
        var b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(write->{
            if(!s.current(write))return -1;
            Tip current=new Tip(write,s);
            return current.reason==null&&Objects.equals(current.previous,t.previous)?0:-1;
        });
        long now=System.currentTimeMillis();
        if(p.reason!=null){
            String detail=JsonR27.write(p.details);
            try(Cursor c=db.rawQuery("SELECT 1 FROM "+DEBT+" WHERE id=? AND through_ordinal=? AND reason=? AND detail_json=?",
                    new String[]{id,String.valueOf(last),p.reason,detail})){
                if(c.moveToFirst())return null;
            }
            return b.add("INSERT OR REPLACE INTO "+DEBT+" VALUES(?,?,?,?,?)",id,last,p.reason,detail,now);
        }
        var fold=t.fold;
        String body=fold.save(),scores=hash(fold.summary()),proof=tipProof(s,p.to,body,scores);
        if(fold.paid.n%SupportRowsR24.LIMIT==0){
            long lo=p.to-SupportRowsR24.LIMIT+1;
            String predecessor="";
            if(lo>scope.first){
                predecessor=QualificationGapRepairR30R1.text(db,"SELECT id FROM "+PAGE+
                        " WHERE experiment=? AND through_ordinal=? AND scope=? AND epoch=?",
                        id,String.valueOf(lo-1),scope.proof,s.epoch);
                if(predecessor==null)return null;
            }
            b.add("INSERT INTO "+PAGE+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",proof,id,scope.proof,s.epoch,
                    lo,p.to,predecessor,fold.root,scores,s.revision,now);
        }
        b.add("INSERT OR REPLACE INTO "+TIP+" VALUES(?,?,?,?,?,?,?)",id,scope.proof,s.epoch,p.to,body,scores,proof);
        b.add("DELETE FROM "+DEBT+" WHERE id=?",id);
        b.guardAfter(write->s.current(write)&&proof.equals(new Tip(write,s).proof)?0:-1);
        return b;
    }
    static long advance(SQLiteDatabase db,QualificationInboxR29.Commit sink,long through)throws Exception{
        List<String> active=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT r.id FROM r27_live_shadow s JOIN "+SCOPE+
                " r ON r.id=s.policy_hash WHERE s.status IN('ACTIVE','ACTIVE_REPAIR1') ORDER BY s.global_index",null)){
            while(c.moveToNext())active.add(c.getString(0));
        }
        long pages=0;
        for(String id:active){
            CooperativeContinuationR26.poll();
            var b=prepare(db,id,through);
            if(b==null)continue;
            try{if(sink.commit("R29_PAIRED_PREFIX",b))pages++;}
            catch(IllegalStateException race){if(!QualificationInboxR29.precondition(race))throw race;}
        }
        return pages;
    }
    static final class Review {
        final String reason;
        final PairedFoldR24 fold;
        final ControlRegistryR24.Scope scope;
        final Map<String,Object> record;
        Review(String reason){
            this.reason=reason;fold=null;scope=null;record=null;
        }
        Review(Source s,Tip t){
            scope=s.scope;fold=t.fold;reason=null;
            Map<String,Object> m=fold.summary();
            m.put("policy",s.id);m.put("I00",scope.pair.random.id);m.put("shuffled",scope.pair.shuffled.id);
            m.put("first",scope.first);m.put("through",fold.through());m.put("registeredScope",scope.proof);
            m.put("candidateVersion",scope.candidateVersion);m.put("randomVersion",scope.pair.random.proof);
            m.put("shuffleVersion",scope.pair.shuffled.proof);
            m.put("epoch",s.epoch);m.put("prefixHead",s.head);m.put("sourceRevision",s.revision);m.put("tipProof",t.proof);
            m.put("validPairsI00",fold.random.n);m.put("validPairsShuffled",fold.shuffled.n);
            m.put("policyGaps",0L);m.put("controlGaps",0L);
            record=Collections.unmodifiableMap(m);
        }
        double lcb(String control){
            if(fold==null||control==null||fold.paid.n<2)return Double.NaN;
            if(control.equals(scope.pair.random.id))return fold.random.lcb(StatsR27.Z95_ONE_SIDED);
            if(control.equals(scope.pair.shuffled.id))return fold.shuffled.lcb(StatsR27.Z95_ONE_SIDED);
            return Double.NaN;
        }
        double[] blocks(){
            return fold==null?new double[]{Double.NaN,-1}:new double[]{fold.worstBlock(),fold.longest()};
        }
        boolean agrees(CertificateGateR27.Evidence e){
            return reason==null&&e.policyHash.equals(scope.id)&&fold.paid.acts==e.acts&&fold.paid.hits==e.hits
                    &&Double.compare(fold.paid.logUp,e.logE)==0&&fold.paid.state.equals(e.sequentialState)
                    &&Double.compare(fold.worstBlock(),e.worstBlock)==0&&fold.longest()==e.maxLosingStreak
                    &&Double.compare(lcb(scope.pair.random.id),e.pairedLcbVsI00)==0
                    &&Double.compare(lcb(scope.pair.shuffled.id),e.pairedLcbVsNull)==0;
        }
    }
    static Review read(SQLiteDatabase db,String id,long through){
        if(!SchemaR27.tableExists(db,SCOPE)||!SchemaR27.tableExists(db,TIP))return new Review("SCHEMA_PENDING");
        var scope=ControlRegistryR24.scope(db,id);
        if(scope==null){
            String status=QualificationGapRepairR30R1.text(db,"SELECT status FROM r27_live_shadow WHERE policy_hash=?",id);
            return new Review("RETIRED_TO_ARCHIVE".equals(status)?"TERMINAL_NEGATIVE_TEST":"CONTROL_IDENTITY");
        }
        if(!calendar(scope.first)||!calendar(through))return new Review("CALENDAR");
        if(through<scope.first)return new Review("NOT_DUE");
        Source s=new Source(db,scope);
        String problem=s.problem(db,through);
        if(problem!=null)return new Review(problem);
        Tip tip=new Tip(db,s);
        if(tip.reason!=null)return new Review(tip.reason);
        if(tip.proof==null||tip.fold.through()!=through){
            String why=QualificationGapRepairR30R1.text(db,"SELECT reason FROM "+DEBT+
                    " WHERE id=? AND through_ordinal=?",id,String.valueOf(through));
            return new Review(why==null?"PAGING":why);
        }
        if(!tip.fold.exact(s.owner))return new Review("PAID_REPLAY_MISMATCH");
        if(!s.epoch.equals(PairedFenceR24.epoch(db)))return new Review("SOURCE_CHANGED");
        return new Review(s,tip);
    }
    static boolean current(SQLiteDatabase db,String id,Object stored,long first,long through,CertificateGateR27.Evidence e){
        if(!(stored instanceof Map))return false;
        Review v=read(db,id,through);
        return v.reason==null&&v.scope.first==first&&v.agrees(e)&&JsonR27.write(stored).equals(JsonR27.write(v.record));
    }
    private PairedSupportR27(){}
}
