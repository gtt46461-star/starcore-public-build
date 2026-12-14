package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.IOException;
import static com.ethk3.novaonepro.strategyv2.QualificationWindowR26.*;

/** One terminal receipt for each preregistered SU2 window. checked_sequence is a
 * scheduling hint and never a verdict. A previous process can leave a sealed
 * aggregate, alpha reservation, or certificate. None creates a replacement look. */
final class CohortFinalR24 {
    static final String FINAL="r24_cohort_final";
    static final String TURN="r24_cohort_turn",DEBT="r24_cohort_debt";
    static final String MIGRATION="r24_cohort_boundary";
    static final String SOURCE="R24_SU2_REGISTERED_WINDOWS_1";
    static void install(SQLiteDatabase db){
        // Commit one upgrade boundary from the actual folded cursor. Merely
        // having been checked proves nothing about the existence of a block.
        if(!SchemaR27.tableExists(db,MIGRATION)){
            db.execSQL("CREATE TABLE "+MIGRATION+"(id TEXT PRIMARY KEY NOT NULL,birth INTEGER NOT NULL,"+
                    "protocol TEXT NOT NULL,benchmark TEXT NOT NULL,through_ordinal INTEGER NOT NULL,chain TEXT NOT NULL)");
            if(SchemaR27.tableExists(db,"r26_evidence_cursor")&&SchemaR27.tableExists(db,"r26_cohort")&&SchemaR27.tableExists(db,"r26_live_model"))
                db.execSQL("INSERT INTO "+MIGRATION+" SELECT q.genome_key,q.from_sequence,q.protocol,q.incumbent,"+
                        "a.through_ordinal,a.source_chain FROM r26_cohort q JOIN r26_evidence_cursor a"+
                        " ON q.genome_key=a.policy_hash AND q.protocol=a.protocol JOIN r26_live_model l"+
                        " ON l.policy_hash=q.genome_key WHERE l.status='ACTIVE' AND q.protocol=?"+
                        " AND a.through_ordinal>=q.from_sequence AND length(a.source_chain)=64",new Object[]{PROTOCOL});
        }
        ResearchDutyR24.protect(db,MIGRATION);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FINAL+"(id TEXT PRIMARY KEY NOT NULL,policy TEXT NOT NULL,"
                +"protocol TEXT NOT NULL,birth INTEGER NOT NULL,first INTEGER NOT NULL,end_exclusive INTEGER NOT NULL,"
                +"look INTEGER NOT NULL,benchmark TEXT NOT NULL,family_alpha REAL NOT NULL,program TEXT NOT NULL,"
                +"evidence TEXT NOT NULL,case_proof TEXT NOT NULL,decision TEXT NOT NULL,reason TEXT NOT NULL,"
                +"certificate TEXT NOT NULL,finished_at INTEGER NOT NULL,proof TEXT NOT NULL,"
                +"CHECK(look>0 AND first=birth+(look-1)*720 AND end_exclusive=first+69120),"
                +"CHECK(decision IN ('ISSUED','REFUSED','INVALID','ALREADY_COVERED','SUPERSEDED')),"
                +"UNIQUE(policy,protocol,birth,look))");
        ResearchDutyR24.protect(db,FINAL);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TURN+"(phase TEXT,policy TEXT,turn INTEGER NOT NULL,"
                +"checked INTEGER NOT NULL,through_ordinal INTEGER NOT NULL,why TEXT NOT NULL,retry_at INTEGER NOT NULL,"
                +"PRIMARY KEY(phase,policy))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_cohort_ready ON "+TURN+"(phase,turn)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DEBT+"(policy TEXT,role TEXT,dependency TEXT NOT NULL,"
                +"ordinal INTEGER NOT NULL,condition TEXT NOT NULL,observed_at INTEGER NOT NULL,retry_at INTEGER NOT NULL,"
                +"PRIMARY KEY(policy,role),CHECK(role IN ('SELF','BENCHMARK')))");
    }
    static boolean available(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('"+
                FINAL+"','"+TURN+"','"+DEBT+"','"+QualificationCaseR24.CASES+"','"+QualificationCaseR24.WAIT+"')",null)){
            return c.moveToFirst()&&c.getLong(0)==5;
        }
    }
    static void checkRange(long next){
        if(next<1||next>50_000_001L)throw new IllegalArgumentException("R24_SU2_CALENDAR_RANGE");
        TargetIssueResolver.fromSequenceOrdinalSU1(Math.max(1,next-1));
    }
    static int finalized(SQLiteDatabase db,String policy,long birth){
        try(Cursor c=db.rawQuery("SELECT look FROM "+FINAL+" WHERE policy=? AND protocol=? AND birth=? ORDER BY look DESC LIMIT 1",
                new String[]{policy,PROTOCOL,Long.toString(birth)})){
            return c.moveToFirst()?c.getInt(0):0;
        }
    }
    static Window due(SQLiteDatabase db,String policy,long birth,long next){
        checkRange(next);
        if(birth<1||birth>=next||completed(birth,next)==null)return null;
        int prior=finalized(db,policy,birth);
        long end=Math.addExact(birth+LENGTH,Math.multiplyExact((long)prior,STRIDE));
        return end<=next?completed(birth,end):null;
    }
    static String claim(String policy,Window w){
        return HashingSU1.fields("R26_PREDECLARED_LOOK",policy,w.from+":"+w.to);
    }
    static String seal(String id,String policy,long birth,Window window,String benchmark,double alpha,String program,
            String digest,String original,String status,String reason,String certificate,long now){
        return HashingSU1.fields(SOURCE,id,policy,PROTOCOL,Long.toString(birth),Long.toString(window.from),
                Long.toString(window.to),Integer.toString(window.look),benchmark,Double.toHexString(alpha),program,
                digest,original,status,reason,certificate,Long.toString(now));
    }
    private static boolean active(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT 1 FROM r26_live_model l JOIN su2_model_genome g ON g.genome_key=l.policy_hash"
                +" WHERE l.policy_hash=? AND l.status='ACTIVE' AND g.state='LEAGUE'",new String[]{key})){
            return c.moveToFirst();
        }
    }
    static boolean paid(SQLiteDatabase db,String key,Window w,double alpha){
        try(Cursor c=db.rawQuery("SELECT origin,amount FROM su1_alpha_reservation WHERE reservation_id=?",
                new String[]{"SU1:"+HashingSU1.sha(claim(key,w))})){
            return c.moveToFirst()&&"SU1".equals(c.getString(0))&&!c.isNull(1)
                    &&Double.compare(c.getDouble(1),alpha/(double)w.look/(w.look+1d))==0;
        }
    }
    private static void charge(SQLiteDatabase db,String policy,Window w,String digest,double family){
        String cohort=w.from+":"+w.to;
        boolean exists;
        try(Cursor c=db.rawQuery("SELECT evidence_digest,look,family_alpha FROM r26_look WHERE genome_key=? AND cohort=?",
                new String[]{policy,cohort})){
            exists=c.moveToFirst();
            if(exists&&(!digest.equals(c.getString(0))||c.getLong(1)!=w.look
                    ||Double.compare(c.getDouble(2),family)!=0||c.moveToNext()))
                throw new IllegalStateException("R26_FIXED_WINDOW_EVIDENCE_CONFLICT");
        }
        AlphaLedgerSU1.reserveClaim(db,claim(policy,w),family,w.look);
        if(!paid(db,policy,w,family))throw new IllegalStateException("R24_COHORT_ALPHA_READBACK");
        if(!exists)db.execSQL("INSERT INTO r26_look VALUES(?,?,?,?,?)",new Object[]{policy,cohort,digest,w.look,family});
    }
    private static boolean missing(String health){
        return health.equals("CALENDAR_INCOMPLETE")||health.equals("BENCHMARK_CALENDAR_INCOMPLETE");
    }
    static boolean waiting(QualificationCaseR24.Look l){
        return l.metrics.total.pending>0||l.last>l.revealed||!l.compare||l.benchmark.isEmpty()
                ||!("SOURCE_COMPLETE".equals(l.health)||missing(l.health));
    }
    private static long originalThrough(SQLiteDatabase db,String policy,long birth,String benchmark){
        try(Cursor c=db.rawQuery("SELECT through_ordinal,chain FROM "+MIGRATION+
                " WHERE id=? AND birth=? AND protocol=? AND benchmark=?",new String[]{policy,Long.toString(birth),PROTOCOL,benchmark})){
            return c.moveToFirst()&&c.getString(1).matches("[a-f0-9]{64}")?c.getLong(0):-1;
        }
    }
    static boolean oldUnverifiable(SQLiteDatabase db,QualificationCaseR24.Look look){
        return look.compare&&look.metrics.total.pending==0&&"ORIGINAL_TIMING_UNVERIFIED".equals(look.health)
                &&originalThrough(db,look.policy,look.birth,look.benchmark)>=look.window.from;
    }
    static boolean family(SQLiteDatabase db,String policy,double alpha){
        String root=HashingSU1.fields("SU2_LIFETIME_FAMILY",policy);
        try(Cursor c=db.rawQuery("SELECT family_alpha FROM su1_family_budget WHERE family_root_hash=?",new String[]{root})){
            return c.moveToFirst()&&Double.isFinite(alpha)&&alpha>0&&Double.compare(c.getDouble(0),alpha)==0;
        }
    }
    static final class PendingIssue extends IllegalStateException{
        PendingIssue(){super("R26_CERT_COMMIT_REVALIDATION_REFUSED");}
    }
    /** Caller must roll back PendingIssue, leaving no uncharged result or
     * unbound permission. A retry uses the original evidence and look key. */
    static String finish(SQLiteDatabase db,QualificationCaseR24.Look l,long next,long now)throws IOException{
        if(!db.inTransaction())throw new IllegalStateException("R24_COHORT_WRITER");
        RuntimeCoordinatorR26.checkThreadFence(db);
        Window w=l.window;
        if(w.to>next||l.revealed>now||!available(db))return "R26_CERT_SCHEMA_OR_TIME_PENDING";
        try(Cursor c=db.rawQuery("SELECT evidence,case_proof,decision FROM "+FINAL+" WHERE id=?",new String[]{l.id})){
            if(c.moveToFirst())return l.original.digest.equals(c.getString(0))&&l.proof.equals(c.getString(1))?
                    "R24_ALREADY_FINAL:"+c.getString(2):"R26_FIXED_WINDOW_EVIDENCE_CONFLICT";
        }
        Window due=due(db,l.policy,l.birth,next);
        if(due==null||w.look!=due.look||!active(db,l.policy)||!family(db,l.policy,l.alpha))
            return "R24_FIRST_WINDOW_OR_FAMILY_MISMATCH";
        if(CertificateRevocationR30.blockedPolicy(db,"SU2",l.policy))return "R30_SOURCE_REVISION_REQUIRES_NEW_FUTURE_BINDING";
        boolean unverified=oldUnverifiable(db,l);
        if(waiting(l)&&!unverified)return "R26_CERT_WAIT:"+l.health;
        if(!QualificationCaseR24.metricsWithin(db,l))return "R26_FIXED_WINDOW_EVIDENCE_CONFLICT";
        // Replaying a case written on a previous compatible release must
        // reference that case's immutable versioned proof.
        String original;
        try(Cursor c=db.rawQuery("SELECT proof FROM "+QualificationCaseR24.CASES+
                " WHERE id=? AND evidence=? AND source_proof=? AND health=? AND reason=?",
                new String[]{l.id,l.original.digest,l.sourceProof,l.health,l.reason})){
            if(!c.moveToFirst())throw new PendingIssue();
            original=c.getString(0);
        }
        charge(db,l.policy,w,l.original.digest,l.alpha);
        String program=HashingSU1.text(l.program),decision,certificate="";
        if(missing(l.health)||unverified)decision="INVALID";
        else if(!"PASS".equals(l.reason))decision="REFUSED";
        else if(completed(l.birth,next).look>w.look)decision="SUPERSEDED";
        else if(CertificateSU2.read(db,l.policy,now)!=null)decision="ALREADY_COVERED";
        else{
            if(!CertificateSU2.issueWithin(db,l.policy,program,w,l.original.digest,now))throw new PendingIssue();
            certificate=HashingSU1.fields("R26_CERTIFICATE_V3",l.policy,program,Long.toString(w.from),
                    Long.toString(w.to),Integer.toString(w.look),l.original.digest);
            try(Cursor c=db.rawQuery("SELECT 1 FROM su2_certificate s JOIN r26_certificate_protocol p USING(certificate_id)"
                    +" WHERE s.certificate_id=? AND s.genome_key=? AND s.program_hash=? AND p.protocol=?"
                    +" AND p.evidence_digest=? AND s.issued_at=? AND s.expires_at=? AND s.look=?"
                    +" AND NOT EXISTS(SELECT 1 FROM r26_certificate_revocation v WHERE v.certificate_id=s.certificate_id)",
                    new String[]{certificate,l.policy,program,PROTOCOL,l.original.digest,Long.toString(now),
                            Long.toString(now+86400000L),Integer.toString(w.look)})){
                if(!c.moveToFirst())throw new PendingIssue();
            }
            decision="ISSUED";
        }
        write(db,l.id,l.policy,l.birth,w,l.benchmark,l.alpha,program,l.original.digest,original,decision,l.reason,certificate,now);
        if("ISSUED".equals(decision))return "SU2_CERT_ISSUED|look="+w.look;
        return "R24_FINAL_"+decision+":"+l.reason+"|look="+w.look;
    }
    private static void write(SQLiteDatabase db,String id,String policy,long birth,Window w,String benchmark,double alpha,
            String program,String evidence,String original,String decision,String reason,String certificate,long now){
        String proof=seal(id,policy,birth,w,benchmark,alpha,program,evidence,original,decision,reason,certificate,now);
        db.execSQL("INSERT INTO "+FINAL+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                id,policy,PROTOCOL,birth,w.from,w.to,w.look,benchmark,alpha,program,evidence,original,decision,reason,certificate,now,proof});
        try(Cursor c=db.rawQuery("SELECT proof FROM "+FINAL+" WHERE id=?",new String[]{id})){
            if(!c.moveToFirst()||!proof.equals(c.getString(0)))throw new PendingIssue();
        }
        db.execSQL("DELETE FROM "+QualificationCaseR24.WAIT+" WHERE id=?",new Object[]{id});
    }
    /** Legacy migration only. A complete block can be pruned only after 121
     * later block indices have committed. Earlier missing data may be an I/O
     * failure and is never declared a loss by this branch. */
    static boolean expired(SQLiteDatabase db,String policy,long birth,Window w,String canonical,
            String benchmark,double family,long now){
        if(!db.inTransaction())throw new IllegalStateException("R24_COHORT_WRITER");
        RuntimeCoordinatorR26.checkThreadFence(db);
        if(w.look!=finalized(db,policy,birth)+1||!active(db,policy)||!family(db,policy,family)
                ||!CurrentPolicyR26.matches(canonical,policy)||CertificateRevocationR30.blockedPolicy(db,"SU2",policy))return false;
        if(originalThrough(db,policy,birth,benchmark)<w.from+122L*STRIDE-1)return false;
        String id=QualificationCaseR24.identity(policy,birth,w);
        long cursor;String chain;
        try(Cursor c=db.rawQuery("SELECT a.through_ordinal,a.source_chain FROM r26_cohort q JOIN r26_evidence_cursor a"
                +" ON a.policy_hash=q.genome_key AND a.protocol=q.protocol JOIN su2_model_genome g USING(genome_key)"
                +" WHERE q.genome_key=? AND q.protocol=? AND q.from_sequence=? AND q.incumbent=? AND q.family_alpha=?"
                +" AND g.canonical_text=? AND NOT EXISTS(SELECT 1 FROM r26_evidence_block b WHERE b.policy_hash=q.genome_key AND b.from_ordinal=?)"
                +" AND NOT EXISTS(SELECT 1 FROM "+QualificationCaseR24.CASES+" WHERE id=?)",
                new String[]{policy,PROTOCOL,Long.toString(birth),benchmark,Double.toString(family),canonical,Long.toString(w.from),id})){
            if(!c.moveToFirst())return false;
            cursor=c.getLong(0);chain=c.getString(1);
            if(cursor<w.from+122L*STRIDE-1||chain==null||!chain.matches("[a-f0-9]{64}"))return false;
        }
        String absent=HashingSU1.fields(SOURCE,id,"PRUNED_BEFORE_UPGRADE",Long.toString(cursor),chain);
        String digest=absent;
        try(Cursor c=db.rawQuery("SELECT evidence_digest FROM r26_look WHERE genome_key=? AND cohort=?",
                new String[]{policy,w.from+":"+w.to})){
            if(c.moveToFirst())digest=c.getString(0);
        }
        charge(db,policy,w,digest,family);
        write(db,id,policy,birth,w,benchmark,family,HashingSU1.text(canonical),digest,absent,
                "INVALID","PRUNED_BEFORE_UPGRADE","",now);
        return true;
    }
    static boolean mayRetire(SQLiteDatabase db,String key,long born,long expiry,long nowTarget){
        if(!available(db)||born<1||expiry!=born+LENGTH||nowTarget<expiry||due(db,key,born,nowTarget)!=null)return false;
        Window w=completed(born,expiry);
        String id=QualificationCaseR24.identity(key,born,w);
        String sql="SELECT f.benchmark,f.family_alpha,f.program,f.evidence,f.case_proof,f.decision,f.reason,"
                +"f.certificate,f.finished_at,f.proof,g.canonical_text,k.proof,k.evidence,k.reason FROM "+FINAL+" f"
                +" JOIN r26_cohort q ON q.genome_key=f.policy AND q.protocol=f.protocol AND q.from_sequence=f.birth"
                +" AND q.to_sequence=f.end_exclusive AND q.family_alpha=f.family_alpha AND q.incumbent=f.benchmark"
                +" JOIN su2_model_genome g ON g.genome_key=f.policy AND g.state='LEAGUE'"
                +" JOIN r26_look a ON a.genome_key=f.policy AND a.cohort=? AND a.look=f.look"
                +" AND a.family_alpha=f.family_alpha AND a.evidence_digest=f.evidence"
                +" LEFT JOIN "+QualificationCaseR24.CASES+" k ON k.id=f.id"
                +" WHERE f.id=? AND f.policy=? AND f.protocol=? AND f.birth=? AND f.look=1"
                +" AND NOT EXISTS(SELECT 1 FROM "+QualificationCaseR24.WAIT+" WHERE policy=f.policy)"
                +" AND NOT EXISTS(SELECT 1 FROM "+DEBT+" WHERE policy=f.policy)"
                +" AND NOT EXISTS(SELECT 1 FROM "+QualificationCaseR24.CONFLICT+" x JOIN "+QualificationCaseR24.CASES+
                " m ON m.id=x.id WHERE m.policy=f.policy)";
        try(Cursor c=db.rawQuery(sql,new String[]{born+":"+expiry,id,key,PROTOCOL,Long.toString(born)})){
            if(!c.moveToFirst()||!c.getString(2).equals(HashingSU1.text(c.getString(10))))return false;
            if(!("INVALID".equals(c.getString(5))&&"PRUNED_BEFORE_UPGRADE".equals(c.getString(6)))
                    &&(!c.getString(4).equals(c.getString(11))||!c.getString(3).equals(c.getString(12))
                    ||!c.getString(6).equals(c.getString(13))))return false;
            String proof=seal(id,key,born,w,c.getString(0),c.getDouble(1),c.getString(2),c.getString(3),c.getString(4),
                    c.getString(5),c.getString(6),c.getString(7),c.getLong(8));
            return proof.equals(c.getString(9))&&paid(db,key,w,c.getDouble(1))&&family(db,key,c.getDouble(1));
        }
    }
}
