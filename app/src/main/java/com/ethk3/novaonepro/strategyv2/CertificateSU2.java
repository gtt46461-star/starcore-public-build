package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;

/**
 * Selective certificates for SU2 league members (P27/P28/P29).
 * Issued only from settled LIVE records (never from replay), at the alpha this look
 * may spend (shared legacy/SU1/SU2 lifetime ledger; summable family and look allocations), with post-
 * selection calibration of the shown probability (Platt on earlier ACT rows, ECE<=0.04).
 * Valid 24 hours; fixed overlapping 69120-period windows start every 720 periods; bounded 720-period aggregates preserve evidence beyond raw retention.
 * Family alpha is registered at birth, and every calendar look has its fixed ordinal. Replaces the SU1
 * requirement "coverage>=0.999", which made every 15-30% strategy uncertifiable.
 */
public final class CertificateSU2 {
    private CertificateSU2() {}
    public static final String PREFIX = "SU2-F-";

    public static final class Authority {
        public final String certificate, genome, program; public final double a, b; public final long issued, expires, windowEnd;
        Authority(String c, String g, String p, double a, double b, long i, long e) { this(c,g,p,a,b,i,e,0); }
        private Authority(String c,String g,String p,double a,double b,long i,long e,long end) {
            windowEnd=end;certificate = c; genome = g; program = p; this.a = a; this.b = b; issued = i; expires = e; }
        public String candidate() { return PREFIX + genome; }
    }

    public static Authority read(SQLiteDatabase db, String genome, long now) {
        if (!RuntimeSchemaR26.ready(db)) return null;
        String sql="SELECT c.*,p.protocol,p.paired_lower,p.evidence_digest,g.canonical_text FROM su2_certificate c"+
                " JOIN r26_certificate_protocol p ON p.certificate_id=c.certificate_id"+
                " JOIN su2_model_genome g ON g.genome_key=c.genome_key"+
                " WHERE NOT EXISTS(SELECT 1 FROM r26_certificate_revocation r WHERE r.certificate_id=c.certificate_id)"+
                " AND p.protocol=? AND c.genome_key=? AND c.issued_at<=? AND c.expires_at>? AND g.state='LEAGUE'"+
                " ORDER BY c.issued_at DESC,c.certificate_id LIMIT 2";
        try(Cursor c=db.rawQuery(sql,new String[]{QualificationWindowR26.PROTOCOL,genome,Long.toString(now),Long.toString(now)})){
            if(!c.moveToFirst())return null;
            var row=CertificateOriginR24.currentLeague(db,c);
            if(row==null)return null;
            LeagueOriginR24.certificate(row);
            long at=FrozenTradeR24.integer(row,"issued_at");
            if(c.moveToNext()&&c.getLong(c.getColumnIndexOrThrow("issued_at"))==at)return null;
            return new Authority(FrozenTradeR24.text(row,"certificate_id"),genome,FrozenTradeR24.text(row,"program_hash"),
                    FrozenTradeR24.value(row,"calibration_a"),FrozenTradeR24.value(row,"calibration_b"),
                    at,FrozenTradeR24.integer(row,"expires_at"),FrozenTradeR24.integer(row,"window_end"));
        }catch(ArithmeticException|IllegalArgumentException malformed){return null;}
    }

    /** Compatibility entry: all new live policies also receive independent round-robin checks. */
    public static String maintain(DbStore store,long seq){return maintainPolicy(store,ModelStoreSU2.currentChoice(store.readable(),seq),seq);}

    /** Called in the same short transaction that publishes a policy, before its future outcomes. */
    public static void preregister(SQLiteDatabase db,String genome,long birth){
        if(!db.inTransaction())throw new IllegalStateException("R26_COHORT_WRITER");
        try(Cursor c=db.rawQuery("SELECT 1 FROM r26_cohort WHERE genome_key=?",new String[]{genome})){if(c.moveToFirst())return;}
        String benchmark="";for(String[] m:ModelStoreSU2.league(db))if(m[1].equals("XI_INCUMBENT")){benchmark=m[3];break;}
        // Birth, benchmark availability and alpha reservation commit in the same writer.
        if(benchmark.isEmpty()){IncumbentLoopSU2.seedWithin(db,birth);benchmark=IncumbentLoopSU2.KEY;}
        double alpha=AlphaLedgerSU1.family(db,HashingSU1.fields("SU2_LIFETIME_FAMILY",genome));
        db.execSQL("INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol,family_alpha) VALUES(?,?,?,?,?,?)",new Object[]{genome,birth,Math.addExact(birth,QualificationWindowR26.LENGTH),benchmark,QualificationWindowR26.PROTOCOL,alpha});
    }
    public static long maintainOne(DbStore store,long seq){
        String policy=CohortQueueR24.assessment(store.readable(),seq,System.currentTimeMillis());
        if(policy==null)return 0;
        long through=CohortQueueR24.progress(store.readable(),policy);
        String result=maintainPolicy(store,"SU2:"+policy,seq);
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R26_QUALIFICATION_RECEIPT",db->{
            CohortQueueR24.checked(db,policy,seq,result,System.currentTimeMillis(),through);return 0;
        });
        return 1;
    }
    private static String maintainPolicy(DbStore store,String member,long seq){
        SQLiteDatabase r=store.readable();
        boolean incumbent = member.startsWith("XI_INCUMBENT:");                  // the old method is certified by the same rule
        if (!member.startsWith("SU2:") && !incumbent) return "SU2_CERT_NO_SU2_MAINLINE";
        String genome = member.substring(member.indexOf(':') + 1);
        if(CertificateRevocationR30.blockedPolicy(r,"SU2",genome))return "R30_SOURCE_REVISION_REQUIRES_NEW_FUTURE_BINDING";
        CohortFinalR24.checkRange(seq);
        if(!CohortFinalR24.available(r))return "R26_CERT_SCHEMA_PENDING";
        if (!RuntimeSchemaR26.ready(r)) return "R26_CERT_SCHEMA_PENDING";
        final String canonical;
        try(Cursor c=r.rawQuery("SELECT canonical_text FROM su2_model_genome WHERE genome_key=?",new String[]{genome})){
            if(!c.moveToFirst())return "R26_CERT_POLICY_MISSING";
            canonical=c.getString(0);
            if(!CurrentPolicyR26.matches(canonical,genome))return "R26_CERT_NUMERICAL_ABI_OR_CLOSED_IDENTITY_CHANGED";
        }

        long birth=-1;String benchmark="",protocol="";double registeredAlpha=0;
        try(Cursor c=r.rawQuery("SELECT from_sequence,incumbent,protocol,family_alpha FROM r26_cohort WHERE genome_key=?",new String[]{genome})){
            if(c.moveToFirst()){birth=c.getLong(0);benchmark=c.getString(1);protocol=c.getString(2);registeredAlpha=c.getDouble(3);}
        }
        if(birth<0){store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R26_COHORT_PREREGISTER",db->{preregister(db,genome,seq);return 0;});return "R26_CERT_COHORT_PREREGISTERED";}
        if(!QualificationWindowR26.PROTOCOL.equals(protocol)||!(registeredAlpha>0))return "R26_CERT_PREREGISTRATION_REBIND_REQUIRED";
        QualificationWindowR26.Window window=CohortFinalR24.due(r,genome,birth,seq);
        if(window==null&&read(r,genome,System.currentTimeMillis())!=null)return "SU2_CERT_VALID";
        if(!incumbent&&benchmark.isEmpty()){
            QualificationCaseR24.waitFor(store,genome,birth,window,"BENCHMARK_MISSING_FROM_BIRTH");
            return "R26_CERT_BENCHMARK_MISSING_FROM_BIRTH_REQUIRES_NEW_IDENTITY";
        }
        if(window==null)return QualificationWindowR26.completed(birth,seq)!=null?"R24_LOOK_UP_TO_DATE":
                "R26_CERT_ACCUMULATING:"+Math.max(0,seq-birth)+"/"+QualificationWindowR26.LENGTH;
        final long born=birth;
        final String base=benchmark;
        final double familyAlpha=registeredAlpha;
        final EvidenceAccumulatorR26.Window aggregate;
        final QualificationCaseR24.Look look;
        // Persist the exact evidence and research obligation before the latest
        // result can be overwritten, independent of the policy's later status.
        if(!QualificationCaseR24.installed(r))return "R26_CERT_SCHEMA_PENDING";
        try{
            aggregate=EvidenceAccumulatorR26.read(r,genome,window,true);
            if(aggregate==null){
                if(CohortQueueR24.progress(r,genome)>=window.from+122L*QualificationWindowR26.STRIDE-1
                        &&store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R26_QUALIFICATION_METRICS",
                        db->CohortFinalR24.expired(db,genome,born,window,canonical,base,familyAlpha,System.currentTimeMillis())))
                    return "R24_FINAL_INVALID:PRUNED_BEFORE_UPGRADE";
                QualificationCaseR24.waitFor(store,genome,birth,window,"FOLD_NOT_READY");
                return "R26_CERT_AGGREGATES_NOT_COMPLETE";
            }
            look=new QualificationCaseR24.Look(r,genome,canonical,birth,benchmark,registeredAlpha,
                    !incumbent,window,aggregate,System.currentTimeMillis());
        }catch(java.io.IOException corrupt){
            QualificationCaseR24.waitFor(store,genome,birth,window,"AGGREGATE_CORRUPT");
            android.util.Log.e("STARCORE_R26","qualification aggregate corrupt",corrupt);
            return "R26_CERT_AGGREGATE_CORRUPT:"+corrupt.getMessage();
        }
        if(CohortFinalR24.waiting(look)&&!CohortFinalR24.oldUnverifiable(r,look)){
            QualificationCaseR24.waitFor(store,genome,birth,window,look.health);
            return "R26_CERT_WAIT:"+look.health;
        }
        // This is one atomic claim. The same owner checks original blocks,
        // writes the look and alpha, issues when eligible and seals its verdict.
        try{
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU2_CERT_LOOK",
                    db->CohortFinalR24.finish(db,look,seq,System.currentTimeMillis()));
        }catch(IllegalStateException failure){
            for(Throwable cause=failure;cause!=null&&cause.getCause()!=cause;cause=cause.getCause())
                if(cause instanceof CohortFinalR24.PendingIssue){
                    QualificationCaseR24.waitFor(store,genome,birth,window,"COMMIT_REVALIDATION_REFUSED");
                    return "R26_CERT_COMMIT_REVALIDATION_REFUSED";
                }
            throw failure;
        }
    }
    /** Single production issuance path, also exercised on an isolated SYNTHETIC Android database. */
    static boolean issueWithin(SQLiteDatabase db,String genome,String program,QualificationWindowR26.Window window,String digest,long now)throws java.io.IOException {
        if(!db.inTransaction())throw new IllegalStateException("R26_CERTIFICATE_WRITER");
        double family;long birth;String benchmark,canonical;
        try(Cursor c=db.rawQuery("SELECT q.family_alpha,q.from_sequence,q.incumbent,g.canonical_text FROM r26_cohort q JOIN su2_model_genome g ON g.genome_key=q.genome_key WHERE q.genome_key=? AND q.protocol=? AND g.state='LEAGUE'",new String[]{genome,QualificationWindowR26.PROTOCOL})){if(!c.moveToFirst())return false;family=c.getDouble(0);birth=c.getLong(1);benchmark=c.getString(2);canonical=c.getString(3);}
        QualificationWindowR26.Window planned=QualificationWindowR26.completed(birth,window.to);
        if(planned==null||planned.from!=window.from||planned.look!=window.look||!CurrentPolicyR26.matches(canonical,genome)||!HashingSU1.text(canonical).equals(program))return false;
        try(Cursor c=db.rawQuery("SELECT evidence_digest,look,family_alpha FROM r26_look WHERE genome_key=? AND cohort=?",new String[]{genome,window.from+":"+window.to})){if(!c.moveToFirst()||!digest.equals(c.getString(0))||c.getInt(1)!=window.look||Double.compare(family,c.getDouble(2))!=0)return false;}
        EvidenceAccumulatorR26.Window aggregate=EvidenceAccumulatorR26.read(db,genome,window);if(aggregate==null||!digest.equals(aggregate.digest)||benchmark.isEmpty())return false;
        SelectiveEvidenceSU2.Verdict v=EvidenceBlockR26.evaluate(aggregate.quarters,window.look,family,true);SelectiveCalibrationSU2.Platt cal=EvidenceBlockR26.fit(aggregate.fit);double ece=aggregate.validation.ece(cal);
        if(!v.pass||aggregate.fit.acts<120||aggregate.validation.acts<120||!Double.isFinite(ece)||ece>.04)return false;
        String id=HashingSU1.fields("R26_CERTIFICATE_V3",genome,program,String.valueOf(window.from),String.valueOf(window.to),String.valueOf(window.look),digest);
        try(Cursor c=db.rawQuery("SELECT 1 FROM su2_certificate WHERE certificate_id=?",new String[]{id})){if(c.moveToFirst())return true;}
        db.execSQL("INSERT INTO su2_certificate(certificate_id,genome_key,program_hash,window_start,window_end,acts,hits,lower_bound,coverage,worst_block,paired_upper,look,alpha,calibration_a,calibration_b,ece,issued_at,expires_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{id,genome,program,window.from,window.to,v.acts,v.hits,v.lower,v.coverage,v.worstBlock,v.pairedUpper,window.look,SelectiveEvidenceSU2.alphaForLook(family,window.look),cal.a,cal.b,ece,now,now+86400000L});
        db.execSQL("INSERT INTO r26_certificate_protocol VALUES(?,?,?,?)",new Object[]{id,QualificationWindowR26.PROTOCOL,v.pairedLower,digest});
        CertificateOriginR24.su2(db,id);return true;
    }

}
