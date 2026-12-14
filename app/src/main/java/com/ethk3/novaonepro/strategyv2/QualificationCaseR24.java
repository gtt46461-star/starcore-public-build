package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.require;
import static com.ethk3.novaonepro.strategyv2.QualificationWindowR26.*;

/** Per-look originals owned by R26_QUALIFICATION_METRICS. The latest projection
 * remains for compatibility. Nothing in this queue issues a certificate,
 * reopens a retired policy, spends alpha or updates a future score. */
public final class QualificationCaseR24 {
    public static final String STEP="R24_QUALIFICATION_CASE_1";
    static final String CASES="r24_qualification_case",WORK="r24_qualification_work";
    static final String CONFLICT="r24_qualification_conflict",WAIT="r24_qualification_wait";
    static final String ADAPTER="R24_QUALIFICATION_ADAPTER_1";
    static final String LOW="OBSERVED_HIT_RATE_LT_035",PAIR="PAIRED_LCB_BELOW_PREREGISTERED_MINUS_001",
            CAL="HELD_LATER_ECE_GT_004",COVERAGE="COVERAGE_LT_0.15";
    private QualificationCaseR24(){}
    public static void install(SQLiteDatabase db){
        SettlementSourceR24.install(db);
        CohortFinalR24.install(db);
        QualificationTrialR24.install(db);
        StrictIntersectionR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CASES+"(id TEXT PRIMARY KEY NOT NULL,policy TEXT NOT NULL,"
                +"program TEXT NOT NULL,version TEXT NOT NULL,protocol TEXT NOT NULL,birth INTEGER NOT NULL,"
                +"benchmark TEXT NOT NULL,alpha REAL NOT NULL,first INTEGER NOT NULL,end_exclusive INTEGER NOT NULL,"
                +"look INTEGER NOT NULL,compared INTEGER NOT NULL,evidence TEXT NOT NULL,source_proof TEXT NOT NULL,health TEXT NOT NULL,"
                +"last_settled INTEGER NOT NULL,missing INTEGER NOT NULL,pending INTEGER NOT NULL,pair_missing INTEGER NOT NULL,"
                +"acts INTEGER NOT NULL,hits INTEGER NOT NULL,fit_acts INTEGER NOT NULL,validation_acts INTEGER NOT NULL,"
                +"paired_lower REAL,worst REAL NOT NULL,ece REAL,verdict TEXT NOT NULL,calibration TEXT NOT NULL,"
                +"reason TEXT NOT NULL,quarters BLOB NOT NULL,revealed INTEGER NOT NULL,proof TEXT NOT NULL,"
                +"CHECK(end_exclusive-first=69120 AND first=birth+720*(look-1) AND look>0),"
                +"CHECK(acts BETWEEN 0 AND 69120 AND hits BETWEEN 0 AND acts),"
                +"UNIQUE(policy,birth,protocol,look))");
        ResearchDutyR24.protect(db,CASES);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WORK+"(id TEXT PRIMARY KEY NOT NULL,status TEXT NOT NULL,"
                +"prerequisite TEXT NOT NULL,adapter TEXT NOT NULL,next_adapter TEXT NOT NULL,"
                +"hypothesis TEXT NOT NULL,trial TEXT NOT NULL,last_change INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_qualification_next ON "+WORK+"(status,last_change,id)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CONFLICT+"(id TEXT,prior TEXT NOT NULL,other TEXT NOT NULL,"
                +"noticed INTEGER NOT NULL,PRIMARY KEY(id,other))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WAIT+"(id TEXT PRIMARY KEY NOT NULL,policy TEXT NOT NULL,"
                +"birth INTEGER NOT NULL,first INTEGER NOT NULL,end_exclusive INTEGER NOT NULL,look INTEGER NOT NULL,"
                +"why TEXT NOT NULL,seen INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_wait_by_policy ON "+WAIT+"(policy,look)");
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name='"+CASES+"' AND type='table'",null)){
            return c.moveToFirst();
        }
    }
    static String identity(String policy,long birth,QualificationWindowR26.Window w){
        return hash(STEP,policy,birth,PROTOCOL,w.from,w.to,w.look);
    }
    /** Waits are provisional. They cannot satisfy a missing look or produce a model. */
    static void waitFor(DbStore store,String policy,long birth,QualificationWindowR26.Window w,String reason){
        if(w==null||!installed(store.readable()))return;
        String id=identity(policy,birth,w);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R26_QUALIFICATION_RECEIPT",db->{
            String why=reason;
            if("FOLD_NOT_READY".equals(why)){
                try(Cursor c=db.rawQuery("SELECT through_ordinal FROM r26_evidence_cursor WHERE policy_hash=?",
                        new String[]{policy})){
                    long through=c.moveToFirst()?c.getLong(0):birth-1;
                    if(through>=w.to-1)why="MISSING_SEALED_BLOCK";
                    else try(Cursor p=db.rawQuery("SELECT 1 FROM su2_live_decision WHERE sequence_ordinal=? AND hit IS NULL"
                            +" AND genome_key IN (?,(SELECT incumbent FROM r26_cohort WHERE genome_key=?)) LIMIT 1",
                            new String[]{Long.toString(through+1),policy,policy})){
                        if(p.moveToFirst())why="PENDING_LABELS";
                    }
                }
            }
            db.execSQL("INSERT OR REPLACE INTO "+WAIT+" SELECT ?,?,?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM "
                    +CASES+" WHERE id=?)",new Object[]{id,policy,birth,w.from,w.to,w.look,why,System.currentTimeMillis(),id});
            return 0;
        });
    }

    static byte[] pack(EvidenceBlockR26[] quarters)throws IOException{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(GZIPOutputStream zip=new GZIPOutputStream(bytes)){
            for(EvidenceBlockR26 block:quarters)zip.write(block.bytes());
        }
        return bytes.toByteArray();
    }
    static EvidenceAccumulatorR26.Window unpack(String digest,byte[] zipped)throws IOException{
        if(zipped==null||zipped.length>12000)throw new IOException("R24_LOOK_SIZE");
        EvidenceAccumulatorR26.Window out=new EvidenceAccumulatorR26.Window(digest);
        try(DataInputStream in=new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(zipped)))){
            for(int i=0;i<4;i++){
                byte[] data=new byte[2084];in.readFully(data);
                EvidenceBlockR26 block=EvidenceBlockR26.read(data);
                if(block.calendar!=LENGTH/4)throw new IOException("R24_LOOK_QUARTER");
                out.quarters[i]=block;
                (i<3?out.fit:out.validation).merge(block);
            }
            if(in.read()!=-1)throw new IOException("R24_LOOK_TRAILING");
        }
        return out;
    }
    static String statsDigest(EvidenceAccumulatorR26.Window original)throws IOException{
        List<String> digests=new ArrayList<>();
        for(EvidenceBlockR26 b:original.quarters)digests.add(LiveStateR26.hash(b.bytes()));
        return hash(original.digest,digests);
    }
    static String proof(String id,String canonical,String version,String benchmark,double alpha,String health,
                        String source,long last,boolean compare,EvidenceAccumulatorR26.Window original)throws IOException{
        return hash(id,canonical,version,benchmark,Double.toHexString(alpha),health,source,last,compare,statsDigest(original));
    }
    static final class Assessment {
        final SelectiveEvidenceSU2.Verdict verdict;
        final EvidenceBlockR26 total=new EvidenceBlockR26();
        final String calibration;
        final double ece;
        final int fit,validation;
        Assessment(EvidenceAccumulatorR26.Window input,int look,double alpha,boolean compare){
            for(EvidenceBlockR26 quarter:input.quarters)total.merge(quarter);
            require(total.calendar==LENGTH,"LENGTH");
            verdict=EvidenceBlockR26.evaluate(input.quarters,look,alpha,compare);
            fit=input.fit.acts;validation=input.validation.acts;
            ece=fit>=120&&validation>=120?input.validation.ece(EvidenceBlockR26.fit(input.fit)):Double.POSITIVE_INFINITY;
            calibration=!Double.isFinite(ece)?"CALIBRATION_INSUFFICIENT":ece>.04?CAL:"CALIBRATION_PASS";
        }
        String health(boolean compare,String benchmark,SettlementSourceR24.Window source,long now){
            if(total.pending>0)return "PENDING_LABELS";
            if(total.missing>0)return "CALENDAR_INCOMPLETE";
            if(compare&&benchmark.isEmpty())return "BENCHMARK_MISSING";
            if(compare&&total.benchmarkMissing>0)return "BENCHMARK_CALENDAR_INCOMPLETE";
            if(source.invalid!=0||source.latest>now)return "INVALID_OR_UNREVEALED_SOURCE";
            if(source.unknown!=0||source.latest<=0)return "ORIGINAL_TIMING_UNVERIFIED";
            return "SOURCE_COMPLETE";
        }
        String reason(String health){
            if(!"SOURCE_COMPLETE".equals(health))return health;
            if(!verdict.pass)return verdict.reason;
            return calibration.equals("CALIBRATION_PASS")?"PASS":calibration;
        }
    }
    static final class Look {
        final String id,policy,program,version,benchmark,health,reason,proof,sourceProof;
        final QualificationWindowR26.Window window;
        final long birth,revealed,last;
        final boolean compare;
        final double alpha;
        final Assessment metrics;
        final EvidenceAccumulatorR26.Window original;
        final byte[] quarters;
        Look(SQLiteDatabase db,String policy,String canonical,long birth,String benchmark,double alpha,
             boolean compare,QualificationWindowR26.Window window,EvidenceAccumulatorR26.Window original,long at)
                throws IOException{
            this.policy=policy;this.program=canonical;this.birth=birth;this.alpha=alpha;this.benchmark=benchmark;
            this.compare=compare;this.window=window;this.original=original;revealed=at;
            version=BuildConfig.SOURCE_COMMIT_R26;
            QualificationWindowR26.Window plan=completed(birth,window.to);
            require(plan!=null&&plan.look==window.look&&plan.from==window.from&&plan.to==window.to
                    &&CurrentPolicyR26.matches(program,policy)&&alpha>0&&alpha<1,"PROTOCOL");
            id=identity(policy,birth,window);
            metrics=new Assessment(original,window.look,alpha,compare);
            SettlementSourceR24.Window source=new SettlementSourceR24.Window(db,policy,benchmark,birth,window,original);
            health=metrics.health(compare,benchmark,source,at);last=source.latest;sourceProof=source.proof;
            reason=metrics.reason(health);quarters=pack(original.quarters);
            proof=proof(id,program,version,benchmark,alpha,health,sourceProof,last,compare,original);
        }
        void recheck(SQLiteDatabase db)throws IOException{
            require(db.inTransaction(),"WRITER");
            try(Cursor c=db.rawQuery("SELECT g.canonical_text,q.from_sequence,q.incumbent,q.protocol,q.family_alpha"
                    +" FROM su2_model_genome g JOIN r26_cohort q USING(genome_key) WHERE g.genome_key=?",
                    new String[]{policy})){
                require(c.moveToFirst()&&program.equals(c.getString(0))&&birth==c.getLong(1)
                        &&benchmark.equals(c.getString(2))&&PROTOCOL.equals(c.getString(3))
                        &&Double.compare(alpha,c.getDouble(4))==0,"COHORT_CHANGED");
            }
            EvidenceAccumulatorR26.Window current=EvidenceAccumulatorR26.read(db,policy,window,true);
            require(current!=null&&original.digest.equals(current.digest)
                    &&sourceProof.equals(new SettlementSourceR24.Window(db,policy,benchmark,birth,window,current).proof)
                    &&statsDigest(original).equals(statsDigest(current)),"WINDOW_CHANGED");
        }
    }

    private static String[] route(Look l){
        if(!"SOURCE_COMPLETE".equals(l.health))
            return new String[]{"PENDING_LABELS".equals(l.health)?"WAIT_SETTLEMENT":"REPAIR_SOURCE",l.health};
        if(!l.compare)return new String[]{"READ_ONLY","INCUMBENT_CONTROL"};
        if("PASS".equals(l.reason))return new String[]{"NO_FAILURE","ORIGINAL_ISSUER_ONLY"};
        if(!l.program.startsWith("SU2|ID=R26|"))return new String[]{"WAIT_ADAPTER","PROGRAM_TYPE"};
        ModelGenomeSU2 g=ModelGenomeSU2.parse(l.program);
        if(WarmModelSeedR26.has(g)||StructuralProposalR26.control(g))
            return new String[]{"WAIT_ADAPTER","FRESH_INITIALIZATION_FOR_PROGRAM_REQUIRED"};
        switch(l.reason){
            case PAIR:return new String[]{"WAIT_ABLATION","COMPONENT_NOT_IDENTIFIED"};
            case LOW:return new String[]{"WAIT_I14","LATER_DEVELOPMENT_WITH_SINGLE_SOURCE_CONTROLS"};
            case COVERAGE:case CAL:return new String[]{"WAIT_R26","NEW_PAIRED_DEVELOPMENT"};
            case "BLOCK_BELOW_FLOOR":return new String[]{"WAIT_ADAPTER","PAST_REGIME_ORIGINAL_REQUIRED"};
            default:return new String[]{"WAIT_ADAPTER","INSUFFICIENT_EXPLANATION_FOR_EDIT"};
        }
    }
    /** Replaying the same snapshot across upgrades keeps the original execution
     * version and reveal time. A second content cannot replace it. */
    static boolean publish(SQLiteDatabase db,Look l)throws IOException{
        l.recheck(db);
        try(Cursor c=db.rawQuery("SELECT version,proof FROM "+CASES+" WHERE id=?",new String[]{l.id})){
            if(c.moveToFirst()){
                String replay=proof(l.id,l.program,c.getString(0),l.benchmark,l.alpha,l.health,l.sourceProof,
                        l.last,l.compare,l.original);
                if(!replay.equals(c.getString(1))){
                    db.execSQL("INSERT OR IGNORE INTO "+CONFLICT+" VALUES(?,?,?,?)",
                            new Object[]{l.id,c.getString(1),replay,l.revealed});
                    db.execSQL("UPDATE "+WORK+" SET status='CONFLICT',prerequisite='DIFFERENT_WINDOW_CONTENT',"
                            +"last_change=? WHERE id=?",new Object[]{l.revealed,l.id});
                    return false;
                }
                try(Cursor w=db.rawQuery("SELECT status FROM "+WORK+" WHERE id=?",new String[]{l.id})){
                    require(w.moveToFirst(),"MISSING_OBLIGATION");
                    return !"CONFLICT".equals(w.getString(0));
                }
            }
        }
        Assessment a=l.metrics;
        SelectiveEvidenceSU2.Verdict v=a.verdict;
        db.execSQL("INSERT INTO "+CASES+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                new Object[]{l.id,l.policy,l.program,l.version,PROTOCOL,l.birth,l.benchmark,l.alpha,
                    l.window.from,l.window.to,l.window.look,l.compare?1:0,l.original.digest,l.sourceProof,l.health,l.last,
                    a.total.missing,a.total.pending,a.total.benchmarkMissing,v.acts,v.hits,a.fit,a.validation,
                    Double.isFinite(v.pairedLower)?v.pairedLower:null,v.worstBlock,Double.isFinite(a.ece)?a.ece:null,
                    v.reason,a.calibration,l.reason,l.quarters,l.revealed,l.proof});
        String[] action=route(l);
        String retry="WAIT_ADAPTER".equals(action[0])?"R24_QUALIFICATION_ADAPTER_2":"";
        db.execSQL("INSERT INTO "+WORK+" VALUES(?,?,?,?,?,'','',?)",new Object[]{l.id,action[0],action[1],
                ADAPTER,retry,l.revealed});
        db.execSQL("DELETE FROM "+WAIT+" WHERE id=?",new Object[]{l.id});
        return true;
    }
    /** Latest is a UI projection. Older windows cannot replace newer ones. */
    static boolean metricsWithin(SQLiteDatabase db,Look l)throws IOException{
        if(!publish(db,l))return false;
        recordLatest(db,l.policy,l.window,l.original,l.metrics,l.reason,l.revealed);
        return true;
    }
    static void recordLatest(SQLiteDatabase db,String genome,QualificationWindowR26.Window window,
                             EvidenceAccumulatorR26.Window original,Assessment a,String reason,long now){
        SelectiveEvidenceSU2.Verdict v=a.verdict;
        db.execSQL("INSERT OR REPLACE INTO r26_qualification_result SELECT ?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?"
                +" WHERE NOT EXISTS(SELECT 1 FROM r26_qualification_result WHERE policy_hash=? AND window_end>?)",
                new Object[]{genome,window.from,window.to,window.look,original.digest,v.acts,v.hits,v.rate,v.lower,
                v.coverage,v.worstBlock,Double.isFinite(v.pairedLower)?v.pairedLower:null,a.fit,a.validation,
                Double.isFinite(a.ece)?a.ece:null,reason,now,genome,window.to});
    }
    static boolean hasOwnCase(SQLiteDatabase db,String policy,long end){
        if(!installed(db))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+CASES+" WHERE policy=? AND end_exclusive=?",
                new String[]{policy,Long.toString(end)})){return c.moveToFirst();}
    }

    /** Executable reconstruction from the immutable sufficient statistics.
     * No dependency on latest, an ACTIVE live row, or a report invocation. */
    static final class Original {
        final String id,policy,program,version,proof,reason,evidence,benchmark;
        final long from,end,revealed;
        final int look;
        final Assessment a;
        Original(Cursor c)throws IOException{
            id=c.getString(0);policy=c.getString(1);program=c.getString(2);version=c.getString(3);
            long birth=c.getLong(4);
            benchmark=c.getString(5);
            double alpha=c.getDouble(6);
            from=c.getLong(7);end=c.getLong(8);look=c.getInt(9);
            evidence=c.getString(10);String source=c.getString(11),health=c.getString(12);
            long last=c.getLong(13);
            reason=c.getString(14);revealed=c.getLong(16);proof=c.getString(17);
            QualificationWindowR26.Window w=completed(birth,end);
            require(w!=null&&w.from==from&&w.to==end&&w.look==look&&identity(policy,birth,w).equals(id)
                    &&version.matches("[0-9a-f]{40}")&&CurrentPolicyR26.matches(program,policy)
                    &&last<=revealed&&last>0&&!benchmark.isEmpty()&&health.equals("SOURCE_COMPLETE"),"ARCHIVE_ID");
            EvidenceAccumulatorR26.Window stats=unpack(evidence,c.getBlob(15));
            a=new Assessment(stats,look,alpha,true);
            require(a.total.missing==0&&a.total.pending==0&&a.total.benchmarkMissing==0
                    &&a.verdict.reason.equals(c.getString(18))&&a.calibration.equals(c.getString(19))
                    &&a.reason(health).equals(reason)&&proof.equals(proof(id,program,version,benchmark,alpha,
                    health,source,last,true,stats)),"ARCHIVE_PROOF");
        }
        ResearchHypothesisR31.Hypothesis hypothesis(String component){
            double value=PAIR.equals(reason)?a.verdict.pairedLower:CAL.equals(reason)?a.ece:
                    COVERAGE.equals(reason)?a.verdict.coverage:a.verdict.rate;
            return ResearchHypothesisR31.fromFailure(new ResearchHypothesisR31.Failure(policy,proof,
                    ResearchHypothesisR31.mechanismOf(reason),reason,component,"REVEALED_FAILED_LOOK",
                    end,end-1,a.verdict.acts,value));
        }
    }
    private static final String SELECT="SELECT c.id,c.policy,c.program,c.version,c.birth,c.benchmark,c.alpha,"
            +"c.first,c.end_exclusive,c.look,c.evidence,c.source_proof,c.health,c.last_settled,c.reason,c.quarters,"
            +"c.revealed,c.proof,c.verdict,c.calibration FROM "+CASES+" c JOIN "+WORK+" w USING(id) "
            +"WHERE c.compared=1 AND c.protocol=? AND w.status=? AND w.adapter=? ";
    static Original next(SQLiteDatabase db,String status,long decisionOrdinal,long opened)throws IOException{
        if(!installed(db))return null;
        try(Cursor c=db.rawQuery(SELECT+" AND c.end_exclusive<=? AND c.revealed<?"
                +" ORDER BY w.last_change,w.id LIMIT 1",
                new String[]{PROTOCOL,status,ADAPTER,Long.toString(decisionOrdinal),Long.toString(opened)})){
            return c.moveToFirst()?new Original(c):null;
        }
    }
    static Original read(SQLiteDatabase db,String id,String proof,String status){
        try(Cursor c=db.rawQuery(SELECT+" AND c.id=? AND c.proof=?",new String[]{PROTOCOL,status,ADAPTER,id,proof})){
            require(c.moveToFirst(),"ARCHIVE_CAS");
            return new Original(c);
        }catch(IOException e){throw new IllegalStateException("R24_ARCHIVE_CORRUPT",e);}
    }
    static void advance(SQLiteDatabase db,Original o,String before,String after,String prerequisite,
                        String hypothesis,String trial,long at){
        require(db.inTransaction()&&at>=o.revealed,"ARCHIVE_WRITER");
        db.execSQL("UPDATE "+WORK+" SET status=?,prerequisite=?,hypothesis=?,trial=?,last_change=?,"
                +"next_adapter=? WHERE id=? AND status=? AND adapter=? AND EXISTS(SELECT 1 FROM "+CASES+
                " WHERE id=? AND proof=?)",new Object[]{after,prerequisite,hypothesis,trial,at,
                "WAIT_ADAPTER".equals(after)?"R24_QUALIFICATION_ADAPTER_2":"",o.id,before,ADAPTER,o.id,o.proof});
        try(Cursor c=db.rawQuery("SELECT changes()",null)){require(c.moveToFirst()&&c.getInt(0)==1,"ARCHIVE_WORK_CAS");}
    }

    static List<Map<String,Object>> rows(SQLiteDatabase db,String sql){
        List<Map<String,Object>> out=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,null)){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();
                for(int i=0;i<c.getColumnCount();i++){
                    String k=c.getColumnName(i);
                    switch(c.getType(i)){
                        case Cursor.FIELD_TYPE_NULL:row.put(k,null);break;
                        case Cursor.FIELD_TYPE_INTEGER:row.put(k,c.getLong(i));break;
                        case Cursor.FIELD_TYPE_FLOAT:row.put(k,c.getDouble(i));break;
                        case Cursor.FIELD_TYPE_STRING:row.put(k,c.getString(i));break;
                        default:throw new IllegalArgumentException("R24_CASE_REPORT_NON_SCALAR");
                    }
                }
                out.add(row);
            }
        }
        return out;
    }
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> r=new LinkedHashMap<>();
        if(!installed(db)){r.put("state","SCHEMA_PENDING");return r;}
        r.put("scope","RESEARCH_LEADS_ONLY");r.put("reportEnqueues",false);
        QualificationTrialR24.appendReport(db,r);
        r.put("cases",rows(db,"SELECT c.id,c.policy,c.protocol,c.version,c.birth,c.first,c.end_exclusive,c.look,"
                +"c.benchmark,c.evidence,c.health,c.source_proof,c.last_settled,c.missing,c.pending,c.pair_missing,"
                +"c.acts,c.hits,c.fit_acts,c.validation_acts,c.paired_lower,c.worst,c.ece,c.verdict,c.calibration,"
                +"c.reason,c.revealed,c.proof,w.status,w.prerequisite,w.hypothesis,w.trial,w.adapter,w.next_adapter"
                +" FROM "+CASES+" c JOIN "+WORK+" w USING(id) ORDER BY w.last_change DESC,c.id LIMIT 20"));
        r.put("awaiting",rows(db,"SELECT * FROM "+WAIT+" ORDER BY seen DESC,id LIMIT 12"));
        r.put("work",rows(db,"SELECT status,count(*) AS obligations FROM "+WORK+" GROUP BY status"));
        return r;
    }
}
