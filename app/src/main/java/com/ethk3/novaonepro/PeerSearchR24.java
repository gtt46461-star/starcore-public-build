package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.r952.*;
import java.util.*;
import static com.ethk3.novaonepro.ResearchFeedbackCP12.*;
import static com.ethk3.novaonepro.FindingWorkR24.h;
import static com.ethk3.novaonepro.FindingWorkR24.read;

/** One checkpointed lexicographic scan per frozen source. A page is
 * evidence of work, never a terminal "no complementary parent" answer. */
final class PeerSearchR24 {
    private PeerSearchR24(){}
    static final int PAGE=16,REQUIRED=100;
    static final String STEP="R24_FROZEN_PEER_SEARCH_1",JOBS="r24_peer_search",TRIAL="r24_peer_verdict";
    static final String OBS="research_formal_observation_cp12",REV="research_row_revision_v2";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+JOBS+"(job TEXT PRIMARY KEY,source TEXT NOT NULL,receipt TEXT NOT NULL,"
                +"life TEXT NOT NULL,position INTEGER NOT NULL,through_issue TEXT NOT NULL,cut INTEGER NOT NULL,"
                +"last_life TEXT NOT NULL,last_key TEXT NOT NULL,best_life TEXT NOT NULL,best_key TEXT NOT NULL,"
                +"best_proof TEXT NOT NULL,best_parent TEXT NOT NULL,best_loss REAL NOT NULL,visited INTEGER NOT NULL,"
                +"pages INTEGER NOT NULL,state TEXT NOT NULL,chain TEXT NOT NULL,commit_id TEXT NOT NULL,at_ms INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_peer_source ON "+JOBS+"(source,through_issue)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TRIAL+"(job TEXT NOT NULL,life TEXT NOT NULL,candidate TEXT NOT NULL,"
                +"learner TEXT NOT NULL,n INTEGER NOT NULL,reason TEXT NOT NULL,loss REAL,proof TEXT NOT NULL,"
                +"input_root TEXT NOT NULL,page INTEGER NOT NULL,PRIMARY KEY(job,life,candidate))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_peer_page ON "+TRIAL+"(job,page)");
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_peer_withdrawal(job TEXT NOT NULL,proof TEXT NOT NULL,reason TEXT NOT NULL,"
                +"changed_proof TEXT NOT NULL,at_ms INTEGER NOT NULL,PRIMARY KEY(job,proof))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_peer_rank ON "+TRIAL+
                "(job,reason,loss,learner,life,candidate)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_peer_verdict_frozen BEFORE UPDATE ON "+TRIAL+
                " BEGIN SELECT RAISE(ABORT,'R24_PEER_VERDICT_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_peer_source_frozen BEFORE UPDATE OF job,source,receipt,life,position,"
                +"through_issue,cut,commit_id ON "+JOBS+" BEGIN SELECT RAISE(ABORT,'R24_PEER_SOURCE_IMMUTABLE'); END");
    }
    static final class Pending extends IllegalStateException{Pending(String reason){super(reason);}}
    static final class Member{
        final String life,key;
        Member(String life,String key){this.life=life;this.key=key;}
    }
    static String job(Source s){
        return h("PEER_1|"+BuildConfig.SOURCE_COMMIT_R26+'|'+s.fingerprint+'|'+s.life+'|'+s.hash+'|'+s.key+'|'
                +s.parentHash+'|'+s.freezeHash+'|'+s.modelHash+'|'+s.manifestHash+'|'+s.issue+'|'+s.position);
    }
    static final class Scan{
        final String id,life,key,bestLife,bestKey,bestProof,bestParent,chain;
        final double loss;
        final int visited,pages;
        final long cut;
        final boolean done;
        Scan(String id,Cursor c){
            this.id=id;cut=c.getLong(0);life=c.getString(1);key=c.getString(2);
            bestLife=c.getString(3);bestKey=c.getString(4);bestProof=c.getString(5);
            bestParent=c.getString(6);loss=c.getDouble(7);visited=c.getInt(8);pages=c.getInt(9);
            done="COMPLETE".equals(c.getString(10));chain=c.getString(11);
        }
    }
    static Scan load(SQLiteDatabase db,Source s){
        String id=job(s);
        try(Cursor c=db.rawQuery("SELECT cut,last_life,last_key,best_life,best_key,best_proof,best_parent,best_loss,"
                +"visited,pages,state,chain FROM "+JOBS+" WHERE job=? AND source=? AND receipt=?"
                +" AND life=? AND position=? AND through_issue=? AND commit_id=?",new String[]{id,s.hash,s.fingerprint,
                s.life,""+s.position,s.issue,BuildConfig.SOURCE_COMMIT_R26})){
            return c.moveToFirst()?new Scan(id,c):null;
        }
    }
    static Scan begin(SQLiteDatabase db,Source s,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_PEER_TX");
        Scan old=load(db,s);if(old!=null)return old;
        // Use the original CP8 monotonically increasing generation, not
        // rowid or the wall clock. Late inserts and rowid reuse are excluded.
        String gen=read(db,"SELECT coalesce((SELECT seq FROM sqlite_sequence WHERE name=?),0)",REV);
        if(!"1".equals(read(db,"SELECT 1 FROM sqlite_master WHERE type='trigger'"
                +" AND name='cp12_revision_research_formal_observation_cp12_insert'")))
            throw new Pending("PEER_SOURCE_JOURNAL_WAIT");
        long cut=FamilyHistoryR24.peerCut(db,s,Long.parseLong(gen));String id=job(s);
        db.execSQL("INSERT INTO "+JOBS+" VALUES(?,?,?,?,?,?,?,'','','','','','',2,0,0,'SCANNING',?,?,?)",
                new Object[]{id,s.hash,s.fingerprint,s.life,s.position,s.issue,cut,h(id+"|"+cut),BuildConfig.SOURCE_COMMIT_R26,now});
        Scan fresh=load(db,s);
        if(fresh==null||fresh.cut!=cut)throw new IllegalStateException("R24_PEER_CUT");
        return fresh;
    }
    static String version(String a){
        return " JOIN "+REV+" r"+a+" ON r"+a+".source_table='"+OBS+"' AND r"+a+".source_rowid="+a+".rowid";
    }
    static List<Member> page(SQLiteDatabase db,Source s,Scan scan){
        List<Member> out=new ArrayList<>();
        if(scan.done)return out;
        String sql="SELECT DISTINCT o.lifetime_id,o.candidate_key FROM "+OBS+" o"+version("o")
                +" WHERE o.lifetime_id>=? AND (o.lifetime_id>? OR o.candidate_key>?)"
                +" AND o.position=? AND o.lifetime_id<>? AND o.target_issue<=? AND ro.generation<=?"
                +" ORDER BY o.lifetime_id,o.candidate_key LIMIT "+(PAGE+1);
        try(Cursor c=db.rawQuery(sql,new String[]{scan.life,scan.life,scan.key,""+s.position,s.life,s.issue,""+scan.cut})){
            while(c.moveToNext())out.add(new Member(c.getString(0),c.getString(1)));
        }
        return out;
    }
    static final class Trial {
        final Member member;final String reason,proof,input,parent;
        final Peer selected;
        final int n;final double loss;
        Trial(Scan scan,Member m,String reason,int n,String input,Peer p){
            member=m;this.reason=reason;this.n=n;this.input=input;selected=p;
            parent=p==null?"":p.parent;loss=p==null?2:p.jointMiss;
            proof=h("PEER_VERDICT_R24|"+scan.id+'|'+scan.cut+'|'+m.life+'|'+m.key+'|'+reason+'|'+n+'|'+input+'|'
                    +(p==null?"":parent+'|'+p.freezeHash+'|'+p.parentHash+'|'+p.modelHash+'|'+p.manifestHash+'|'
                        +p.versions+'|'+Double.toHexString(loss)+'|'+Double.toHexString(p.corr)+'|'+Double.toHexString(p.overlap)));
            if(p!=null){p.key=m.key;p.life=m.life;p.proof=proof;p.aligned=input;p.cut=scan.cut;p.job=scan.id;}
        }
    }
    static boolean prior(String life,String key,Member m){
        int order=life.compareTo(m.life);return order<0||order==0&&key.compareTo(m.key)<0;
    }
    static boolean save(SQLiteDatabase db,Source source,Scan old,List<Trial> decisions,boolean complete,long now){
        if(!db.inTransaction()||old.done||decisions.size()>PAGE||decisions.isEmpty()&&!complete)
            throw new IllegalStateException("R24_PEER_PAGE");
        Scan owner=load(db,source);
        if(owner==null||owner.pages!=old.pages||owner.cut!=old.cut||!owner.chain.equals(old.chain)||owner.done)return false;
        String life=old.life,key=old.key,bestLife=old.bestLife,bestKey=old.bestKey,bestParent=old.bestParent;
        String proof=old.bestProof,chain=old.chain;double loss=old.loss;
        for(Trial row:decisions){
            if(!prior(life,key,row.member))throw new IllegalStateException("R24_PEER_SEEK");
            life=row.member.life;key=row.member.key;
            db.execSQL("INSERT INTO "+TRIAL+" VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{old.id,life,key,row.parent,row.n,row.reason,
                            row.selected==null?null:row.loss,row.proof,row.input,old.pages+1});
            if(row.selected!=null&&(row.loss<loss||row.loss==loss&&row.parent.compareTo(bestParent)<0)){
                bestLife=life;bestKey=key;bestParent=row.parent;proof=row.proof;loss=row.loss;
            }
            chain=h(chain+'|'+row.proof);
        }
        int visited=old.visited+decisions.size();
        db.execSQL("UPDATE "+JOBS+" SET last_life=?,last_key=?,best_life=?,best_key=?,best_proof=?,best_parent=?,"
                +"best_loss=?,visited=?,pages=pages+1,state=?,chain=?,at_ms=? WHERE job=? AND pages=? AND state='SCANNING'",
                new Object[]{life,key,bestLife,bestKey,proof,bestParent,loss,visited,complete?"COMPLETE":"SCANNING",
                        chain,now,old.id,old.pages});
        Scan stored=load(db,source);
        if(stored==null||!chain.equals(stored.chain)||stored.visited!=visited||stored.done!=complete||
                !proof.equals(stored.bestProof)||!Integer.toString(decisions.size()).equals(
                        read(db,"SELECT count(*) FROM "+TRIAL+" WHERE job=? AND page=?",old.id,""+(old.pages+1))))
            throw new IllegalStateException("R24_PEER_PAGE_NOT_DURABLE");
        return true;
    }
    static boolean eligible(SQLiteDatabase db,String key,String learner,String structure){
        try(Cursor c=db.rawQuery("SELECT c.state,l.state FROM r952_candidate c LEFT JOIN "+ResearchLifecycleR932.TABLE
                +" l ON l.candidate_key=? WHERE c.candidate_id=? AND c.structural_hash=?",new String[]{key,learner,structure})){
            if(!c.moveToFirst()||c.isNull(0)||c.isNull(1))return false;
            for(int i=0;i<2;i++)if(Arrays.asList("QUARANTINED","QUALITY_PRUNED","RESOURCE_RETIRED","RETIRED","PAUSED",
                    "REVOKED","ARCHIVED","INVALIDATED").contains(c.getString(i)))return false;
            return true;
        }
    }
    static String reason(int n,double residual,double joint,double overlap){
        if(n<REQUIRED)return "INSUFFICIENT_COMMON_TARGETS";
        if(n!=REQUIRED||!Double.isFinite(residual)||!Double.isFinite(joint)||!Double.isFinite(overlap))
            return "UNDEFINED_COMPLEMENT";
        if(joint>.45)return "JOINT_MISS";
        if(residual>=.5)return "RESIDUAL_CORRELATION";
        if(overlap>=.8)return "FEATURE_OVERLAP";
        return "QUALIFIED_PEER";
    }
    static final String PREDRAW="r958_frozen_predraw";
    static String columns(String side){
        String p="p"+side;
        return side+".source_hash,"+side+".label_hash,"+side+".receipt_hash,"+side+".prediction_mask,"
                +side+".hit,"+side+".selected_hit_p,"+side+".frozen_at,"+p+".record_hash,"+p+".label_hash,"
                +p+".settlement_hash,"+p+".captured_at,"+p+".position,"+p+".n1,"+p+".n2,"+p+".n3,"
                +p+".hit,"+p+".settled,"+p+".proof_error";
    }
    static String original(String side){
        return " LEFT JOIN "+PREDRAW+" p"+side+" ON p"+side+".candidate_id=substr("+side+".candidate_key,11)"
                +" AND p"+side+".target_issue="+side+".target_issue";
    }
    static boolean bound(Cursor c,int off,int digit,String settlement,int position,Set<String> distinct){
        for(int i=0;i<18;i++)if(c.isNull(off+i))return false;
        String hash=c.getString(off),label=c.getString(off+1);
        int mask=c.getInt(off+3),hit=c.getInt(off+4);double p=c.getDouble(off+5);
        return distinct.add(hash)&&distinct.add(label)&&distinct.add(c.getString(off+2))&&hash.equals(c.getString(off+7))
                &&label.equals(h("R958_EVAL_LABEL|"+hash+'|'+settlement+'|'+digit))&&label.equals(c.getString(off+8))
                &&settlement.equals(c.getString(off+9))&&c.getLong(off+6)>0&&c.getLong(off+6)==c.getLong(off+10)
                &&position==c.getInt(off+11)&&Integer.bitCount(mask)==3&&mask>0&&mask<1024
                &&mask==AppConfig.buildK3Mask(c.getInt(off+12),c.getInt(off+13),c.getInt(off+14))
                &&hit==((mask>>(digit-1))&1)&&hit==c.getInt(off+15)&&c.getInt(off+16)==1
                &&c.getString(off+17).isEmpty()&&Double.isFinite(p)&&p>=0&&p<=1;
    }
    static final class Paired {
        final List<PairedDiversityMetricsR81.Pair> data=new ArrayList<>();
        String why="",root;
    }
    static Paired pairs(SQLiteDatabase db,Source s,Member m,Scan scan,Map<String,Integer> left,Map<String,Integer> right,
                        long deadline){
        Paired out=new Paired();Set<String> seen=new HashSet<>();Set<String> issues=new HashSet<>();
        out.root=h(scan.id+"|"+m.life+"|"+m.key+"|"+scan.cut);
        String sql="SELECT a.target_issue,a.actual_digit,a.settlement_hash,"+columns("a")+","+columns("b")
                +" FROM "+OBS+" a JOIN "+OBS+" b ON a.target_issue=b.target_issue AND a.position=b.position"
                +" AND a.actual_digit=b.actual_digit AND a.settlement_hash=b.settlement_hash"
                +version("a")+version("b")+original("a")+original("b")
                +" WHERE a.lifetime_id=? AND a.candidate_key=? AND b.lifetime_id=? AND b.candidate_key=?"
                +" AND a.position=? AND a.target_issue<=? AND ra.generation<=? AND rb.generation<=?"
                +" ORDER BY a.target_issue DESC LIMIT "+REQUIRED;
        try(Cursor c=db.rawQuery(sql,new String[]{s.life,s.key,m.life,m.key,""+s.position,s.issue,""+scan.cut,""+scan.cut})){
            while(c.moveToNext()){
                check(deadline);
                String issue=c.getString(0),settlement=c.getString(2);int actual=c.getInt(1);
                if(!issues.add(issue)||!TargetIssueResolver.isValid(issue)||actual<1||actual>10
                        ||!bound(c,3,actual,settlement,s.position,seen)||!bound(c,21,actual,settlement,s.position,seen)){
                    out.why="ORIGINAL_OR_LABEL_MISMATCH";break;
                }
                Integer a=left.get(issue),b=right.get(issue);
                boolean verified=a!=null&&a.equals(b);
                out.data.add(new PairedDiversityMetricsR81.Pair(c.getDouble(8),c.getDouble(26),
                        c.getInt(7),c.getInt(25),c.getInt(6),c.getInt(24),verified?"FROZEN_REGIME4:"+a:"",verified));
                out.root=h(out.root+'|'+issue+'|'+actual+'|'+settlement+'|'+c.getString(5)+'|'+c.getString(23)
                        +'|'+c.getString(4)+'|'+c.getString(22)+'|'+c.getInt(6)+'|'+c.getInt(24)+'|'
                        +Double.toHexString(c.getDouble(8))+'|'+Double.toHexString(c.getDouble(26)));
            }
        }
        if(out.why.isEmpty()&&out.data.size()<REQUIRED)out.why="INSUFFICIENT_COMMON_TARGETS";
        return out;
    }
    // Recompute the precise version vector on each hand-off. A correction
    // on a different issue must neither invalidate this pair nor extend it.
    // CP8 predraw generations may be zero on unmodified pre-migration rows.
    static String versions(SQLiteDatabase db,String life,String key,String peer,String peerKey,int pos,String issue,long cut){
        String sql="SELECT count(*),group_concat(v,'|') FROM (SELECT a.target_issue||':'||ra.generation||':'"
                +"||rb.generation||':'||ifnull(rpa.generation,0)||':'||ifnull(rpb.generation,0) v "
                +"FROM "+OBS+" a JOIN "+OBS+" b ON a.target_issue=b.target_issue AND a.position=b.position"
                +" AND a.actual_digit=b.actual_digit AND a.settlement_hash=b.settlement_hash"
                +version("a")+version("b")+original("a")+original("b")
                +" LEFT JOIN "+REV+" rpa ON rpa.source_table='"+PREDRAW+"' AND rpa.source_rowid=pa.rowid"
                +" LEFT JOIN "+REV+" rpb ON rpb.source_table='"+PREDRAW+"' AND rpb.source_rowid=pb.rowid"
                +" WHERE a.lifetime_id=? AND a.candidate_key=? AND b.lifetime_id=? AND b.candidate_key=?"
                +" AND a.position=? AND a.target_issue<=? AND ra.generation<=? AND rb.generation<=?"
                +" AND pa.record_hash=a.source_hash AND pb.record_hash=b.source_hash"
                +" AND pa.label_hash=a.label_hash AND pb.label_hash=b.label_hash"
                +" AND pa.settled=1 AND pb.settled=1 AND pa.proof_error='' AND pb.proof_error=''"
                +" AND ifnull(rpa.generation,0)<=? AND ifnull(rpb.generation,0)<=?"
                +" ORDER BY a.target_issue DESC LIMIT "+REQUIRED+")";
        try(Cursor c=db.rawQuery(sql,new String[]{life,key,peer,peerKey,""+pos,issue,""+cut,""+cut,""+cut,""+cut})){
            return c.moveToFirst()&&c.getInt(0)==REQUIRED?h("R24_PAIR_V1|"+c.getString(1)):null;
        }
    }
    static Trial evaluate(SQLiteDatabase db,Source s,Member m,Scan scan,Map<String,Integer> regimes,long deadline){
        check(deadline);
        String identity=h(m.life+'|'+m.key);
        if(m.life.equals(s.life)||m.key.equals(s.key))return new Trial(scan,m,"SAME_SOURCE",0,identity,null);
        if(!m.key.startsWith("algorithm:"))return new Trial(scan,m,"WRONG_KIND",0,identity,null);
        // Cheap support bound before either frozen model is deserialized.
        String n=read(db,"SELECT count(*) FROM (SELECT o.rowid FROM "+OBS+" o"+version("o")
                +" WHERE o.lifetime_id=? AND o.candidate_key=? AND o.position=? AND o.target_issue<=?"
                +" AND ro.generation<=? LIMIT "+REQUIRED+")",m.life,m.key,""+s.position,s.issue,""+scan.cut);
        if(Integer.parseInt(n)<REQUIRED)return new Trial(scan,m,"INSUFFICIENT_HISTORY",Integer.parseInt(n),identity,null);
        FrozenCandidateAdapterR958.Frozen frozen;
        try{frozen=FrozenCandidateAdapterR958.load(db,m.key.substring(10));}
        catch(IllegalStateException invalid){
            if(!"R958_FROZEN_IDENTITY_DRIFT".equals(invalid.getMessage()))throw invalid;
            return new Trial(scan,m,"FROZEN_IDENTITY_MISMATCH",0,identity,null);
        }
        if(frozen==null||s.ast.formatVersion!=3||frozen.ast.formatVersion!=3||frozen.ast.position!=s.position
                ||frozen.createdIssue.compareTo(s.issue)>0||frozen.trainedUntil.compareTo(s.issue)>=0)
            return new Trial(scan,m,"FROZEN_GRAPH_OR_TIME_MISMATCH",0,identity,null);
        if(s.freezeHash.equals(frozen.structure)||s.parent.equals(frozen.learner)
                ||s.parentHash.equals(frozen.ast.structuralHash)||s.modelHash.equals(frozen.modelHash))
            return new Trial(scan,m,"SAME_SOURCE",0,identity,null);
        if(!eligible(db,m.key,frozen.learner,frozen.ast.structuralHash)||!eligible(db,s.key,s.parent,s.parentHash))
            return new Trial(scan,m,"RETIRED_OR_REVOKED",0,identity,null);
        Peer peer=new Peer();
        peer.ast=frozen.ast;peer.parent=frozen.learner;peer.parentHash=frozen.ast.structuralHash;
        peer.freezeHash=frozen.structure;peer.modelHash=frozen.modelHash;
        peer.manifestHash=FeatureManifestR952.forAst(frozen.ast).hash;
        Map<String,Integer> other=frozenRegimesR81(db,m.life,s.issue,REQUIRED,peer.freezeHash,deadline);
        Paired both=pairs(db,s,m,scan,regimes,other,deadline);
        if(!both.why.isEmpty())return new Trial(scan,m,both.why,both.data.size(),both.root,null);
        peer.versions=versions(db,s.life,s.key,m.life,m.key,s.position,s.issue,scan.cut);
        if(peer.versions==null)return new Trial(scan,m,"PAIR_VERSIONS_CHANGED",both.data.size(),both.root,null);
        peer.metrics=PairedDiversityMetricsR81.compute(both.data,new HashSet<>(s.ast.graphSpec.manifest.atomSpecHashes),
                new HashSet<>(frozen.ast.graphSpec.manifest.atomSpecHashes));
        peer.n=peer.metrics.n;peer.corr=peer.metrics.residualCorrelation;
        peer.jointMiss=peer.metrics.jointMiss;peer.overlap=peer.metrics.featureOverlap;
        String why=reason(peer.n,peer.corr,peer.jointMiss,peer.overlap);
        return new Trial(scan,m,why,peer.n,both.root,"QUALIFIED_PEER".equals(why)?peer:null);
    }
    static Peer search(DbStore store,Source source,long deadline){
        SQLiteDatabase db=store.readable();
        Scan reading=load(db,source);
        if(reading==null){
            reading=store.coordinatorForResearchR952().runAtomicWrite("R24_BEGIN_PEER_SEARCH",tx->
                    FeedbackCursorR24.current(tx,source.ticket)?begin(tx,source,System.currentTimeMillis()):null,null);
            if(reading==null)throw new Pending("PEER_WAIT_FENCE");
        }
        final Scan scan=reading;
        if(scan.done&&scan.bestKey.isEmpty())return null;
        Map<String,Integer> regimes=frozenRegimesR81(db,source.life,source.issue,REQUIRED,source.freezeHash,deadline);
        if(!scan.done){
            List<Member> roster=page(db,source,scan);
            List<Trial> results=new ArrayList<>();
            for(Member m:roster){
                if(results.size()>=PAGE||!results.isEmpty()&&System.nanoTime()+8_000_000L>=deadline)break;
                try{results.add(evaluate(db,source,m,scan,regimes,deadline));}
                catch(DevelopmentProductionCP12.Wait budget){if(results.isEmpty())throw budget;break;}
            }
            boolean done=roster.size()==results.size();
            boolean wrote=Boolean.TRUE.equals(store.coordinatorForResearchR952().runAtomicWrite(
                    "R24_COMMIT_PEER_SEARCH",tx->FeedbackCursorR24.current(tx,source.ticket)
                            &&save(tx,source,scan,results,done,System.currentTimeMillis()),false));
            if(!wrote||!done)throw new Pending(wrote?"PEER_SEARCH_CURSOR":"PEER_SEARCH_RACE");
            reading=load(db,source);
        }
        if(reading==null||!reading.done)throw new Pending("PEER_SEARCH_WAIT");
        if(reading.bestKey.isEmpty())return null;
        // Do not sign a stale winner. Reload both source graphs, original
        // receipts and all paired labels after the last page and on recovery.
        Trial rechecked=evaluate(db,source,new Member(reading.bestLife,reading.bestKey),reading,regimes,deadline);
        if(rechecked.selected==null||!reading.bestProof.equals(rechecked.proof)){
            final Scan failed=reading;
            store.coordinatorForResearchR952().runAtomicWrite("R24_PEER_RECHECK",tx->{
                if(!FeedbackCursorR24.current(tx,source.ticket))return false;
                return retire(tx,failed,rechecked,System.currentTimeMillis());
            },false);
            throw new Pending("PEER_WINNER_RECHECK");
        }
        rechecked.selected.chain=reading.chain;return rechecked.selected;
    }
    static boolean retire(SQLiteDatabase db,Scan old,Trial invalid,long now){
        if(!db.inTransaction()||!old.done||old.bestProof.isEmpty())throw new IllegalStateException("R24_PEER_RETIRE");
        if(!old.bestProof.equals(read(db,"SELECT best_proof FROM "+JOBS+" WHERE job=?",old.id)))return false;
        String why=invalid.selected==null?invalid.reason:"PROOF_CHANGED";
        db.execSQL("INSERT INTO r24_peer_withdrawal VALUES(?,?,?,?,?)",new Object[]{
                old.id,old.bestProof,why,invalid.proof,now});
        String life="",key="",proof="",parent="";double loss=2;
        try(Cursor c=db.rawQuery("SELECT life,candidate,proof,learner,loss FROM "+TRIAL+" t WHERE job=? "
                +" AND reason='QUALIFIED_PEER' AND NOT EXISTS(SELECT 1 FROM r24_peer_withdrawal w"
                +" WHERE w.job=t.job AND w.proof=t.proof) ORDER BY loss,learner,life,candidate LIMIT 1",new String[]{old.id})){
            if(c.moveToFirst()){
                life=c.getString(0);key=c.getString(1);proof=c.getString(2);parent=c.getString(3);loss=c.getDouble(4);
            }
        }
        db.execSQL("UPDATE "+JOBS+" SET best_life=?,best_key=?,best_proof=?,best_parent=?,best_loss=?,chain=?,at_ms=?"
                +" WHERE job=? AND best_proof=?",new Object[]{life,key,proof,parent,loss,h(old.chain+'|'+why+'|'+invalid.proof),
                now,old.id,old.bestProof});
        if(!"1".equals(read(db,"SELECT changes()")))throw new IllegalStateException("R24_CHANGED_PEER");
        return true;
    }
    static final class Withdrawn extends IllegalStateException {
        Withdrawn(String reason){super("R24_PEER_"+reason);}
    }
    static boolean originalBound(SQLiteDatabase db,String key,String life,String learner,String hash,String model,
                                 String manifest,String structure,int position,String through){
        if(key==null||!key.startsWith("algorithm:")||!eligible(db,key,learner,structure))return false;
        if(!"1".equals(read(db,"SELECT 1 FROM research_cp4_frozen_lifetime l JOIN "+ResearchEvaluationRunR967.ALL+
                " f ON l.candidate_key='algorithm:'||f.candidate_id WHERE l.lifetime_id=? AND l.candidate_key=?"
                +" AND f.learner_id=? AND f.structural_hash=? AND f.model_hash=? AND f.trained_until_issue<?"
                +" AND f.created_issue<=? AND l.first_issue<=? AND l.last_issue>=?",
                life,key,learner,hash,model,through,through,through,through)))return false;
        if(db.inTransaction())return true; // no deserialization in the writer
        FrozenCandidateAdapterR958.Frozen f=FrozenCandidateAdapterR958.load(db,key.substring(10));
        return f!=null&&structure.equals(f.ast.structuralHash)&&position==f.ast.position&&f.ast.formatVersion==3
                &&hash.equals(f.structure)&&model.equals(f.modelHash)&&manifest.equals(FeatureManifestR952.forAst(f.ast).hash);
    }
    static String field(Map<String,Object> m,String k){
        Object v=m.get(k);
        if(!(v instanceof String)||((String)v).isEmpty())throw new Withdrawn("MISSING_"+k);
        return (String)v;
    }
    static long number(Map<String,Object> m,String k){
        Object v=m.get(k);
        if(!(v instanceof Number)||!String.valueOf(((Number)v).longValue()).equals(v.toString()))
            throw new Withdrawn("MISSING_"+k);
        return ((Number)v).longValue();
    }
    @SuppressWarnings("unchecked")
    static void authorize(SQLiteDatabase db,String id,String json){
        Map<String,Object> proposal=StrictCanonicalJson.readContextObject(json);
        Object raw=proposal.get("paired_witness_r24");
        if(!(raw instanceof Map))throw new Withdrawn("UNBOUND_ACTION");
        Map<String,Object> w=(Map<String,Object>)raw;
        String source=field(w,"source"),life=field(w,"primary_lifetime"),issue=field(w,"through");
        if(!"1".equals(read(db,"SELECT 1 FROM "+FindingWorkR24.CHARGE+" WHERE action=? AND life=? AND source=?"
                        +" AND issue=? AND protocol=?",id,life,source,issue,h(json))))
            throw new Withdrawn("ACTION_BINDING");
        validate(db,proposal,w);
    }
    static void validate(SQLiteDatabase db,Map<String,Object> p,Map<String,Object> w){
        int pos=Math.toIntExact(number(w,"position"));long cut=number(w,"cut");
        String source=field(w,"source"),issue=field(w,"through"),life=field(w,"primary_lifetime"),
                other=field(w,"secondary_lifetime"),key=field(w,"primary_key"),peer=field(w,"secondary_key"),
                left=field(w,"primary_learner"),right=field(w,"secondary_learner"),
                a=field(w,"primary_freeze"),b=field(w,"secondary_freeze"),
                x=field(w,"primary_model"),y=field(w,"secondary_model"),
                u=field(w,"primary_manifest"),v=field(w,"secondary_manifest");
        if(life.equals(other)||key.equals(peer)||left.equals(right)||a.equals(b)||x.equals(y)
                ||pos<1||pos>10||number(w,"n")!=REQUIRED||!(("FUSION".equals(p.get("action_type"))
                &&"FIXED_TWO_EXPERT_MIX".equals(p.get("operator")))||("CROSSOVER".equals(p.get("action_type"))
                &&"CROSSOVER_SAME_TYPE".equals(p.get("operator"))))||!life.equals(p.get("parent_lifetime"))
                ||!left.equals(p.get("parent_id"))||!right.equals(p.get("secondary_id"))||!issue.equals(p.get("source_issue"))
                ||!StrictCanonicalJson.writeContext(Arrays.asList(expert(a,x,u,pos),expert(b,y,v,pos)))
                        .equals(StrictCanonicalJson.writeContext(p.get("experts"))))
            throw new Withdrawn("EXPERT_BINDING");
        if(!"1".equals(read(db,"SELECT 1 FROM "+JOBS+" j JOIN "+TRIAL+" t ON j.job=t.job"
                +" AND j.best_proof=t.proof AND t.candidate=j.best_key AND j.best_life=t.life AND t.learner=j.best_parent"
                +" WHERE j.job=? AND j.source=? AND j.receipt=? AND j.life=? AND j.through_issue=? AND j.position=?"
                +" AND j.cut=? AND j.chain=? AND j.best_proof=? AND j.state='COMPLETE'"
                +" AND t.life=? AND t.candidate=? AND t.learner=? AND t.n=100 AND t.input_root=? AND t.reason='QUALIFIED_PEER'"
                +" AND NOT EXISTS (SELECT 1 FROM r24_peer_withdrawal r WHERE r.job=j.job AND r.proof=t.proof)",
                field(w,"scan"),source,field(w,"source_receipt"),life,issue,""+pos,""+cut,field(w,"roster_root"),
                field(w,"proof"),other,peer,right,field(w,"aligned"))))throw new Withdrawn("ROSTER_CHANGED");
        if(!originalBound(db,key,life,left,a,x,u,field(p,"parent_hash"),pos,issue)
                ||!originalBound(db,peer,other,right,b,y,v,field(p,"secondary_hash"),pos,issue))
            throw new Withdrawn("LIFETIME_CHANGED");
        if(!field(w,"version_root").equals(versions(db,life,key,other,peer,pos,issue,cut)))
            throw new Withdrawn("PAIRS_CHANGED");
    }
    @SuppressWarnings("unchecked")
    static void requireWitness(SQLiteDatabase db,Source s,Finding f){
        Map<String,Object> proposal=StrictCanonicalJson.readContextObject(f.proposal);
        Object raw=proposal.get("paired_witness_r24");
        if(!(raw instanceof Map))throw new IllegalStateException("R24_PEER_WITNESS_MISSING");
        Map<String,Object> w=(Map<String,Object>)raw;
        validate(db,proposal,w);
        if(!s.key.equals(w.get("primary_key"))||!s.fingerprint.equals(w.get("source_receipt")))
            throw new Withdrawn("SOURCE_CHANGED");
        // validate() binds the recorded search row, including its actual commit.
        // A later APK must not silently re-run an older deferred choice on today's roster.
        if(!s.hash.equals(w.get("source"))||!s.life.equals(w.get("primary_lifetime"))
                ||!s.parent.equals(w.get("primary_learner"))||!s.parentHash.equals(proposal.get("parent_hash"))
                ||!s.freezeHash.equals(w.get("primary_freeze"))||!s.modelHash.equals(w.get("primary_model"))
                ||!s.manifestHash.equals(w.get("primary_manifest"))||!s.issue.equals(w.get("through"))
                ||s.position!=number(w,"position"))throw new Withdrawn("WITNESS_CHANGED");
    }
}
