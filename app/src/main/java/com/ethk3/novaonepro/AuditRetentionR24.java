package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.List;
import java.util.Set;
import static com.ethk3.novaonepro.RetentionTableRegistryCP12.Rule;

/** CP12 pins are part of page preparation, independent verification and the final
 * generation-checked delete. Never release by age alone. */
final class AuditRetentionR24 {
    static final String F05="research_exact_probability_f05";
    static final String R974="r974_exact_real_receipt";
    static final String EXACT=ExactOriginR24.TABLE, CERT=CertificateOriginR24.TABLE, RESULT=ExposureResultR24.TABLE;
    static final Set<String> INPUTS=Set.of(V51Repository.SELECTED,V51Repository.AUTH,V51Repository.CHAMPION,
            DbHelper.TABLE_R35_SHADOW_OBSERVATION,UnifiedResearchChoiceR932.TABLE,R974,DbHelper.TABLE_TRADES,F05);
    static final Set<String> REQUIRED=Set.of(EXACT,CERT,RESULT,ExposureSegmentsR24.TABLE,ResearchPlatformStoreR929.TABLE_REVOCATION,
            "research_certificate_r929","research_fixed_window_r932","v57_settlement_task_r36","v57_deferred_evidence_job",
            "r952_research_outbox","v57_research_input_pin_r967","v57_research_task_r967",RealConsentR24.TABLE);
    private static final String CHECK="SELECT count(*) FROM main.sqlite_master WHERE type='table' AND name IN ('"+
            String.join("','",REQUIRED)+"','"+String.join("','",INPUTS)+"')";
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery(CHECK,null)){return c.moveToFirst()&&c.getInt(0)==REQUIRED.size()+INPUTS.size();}
    }

    static boolean revised(String table){
        return ExposureSegmentsR24.TABLE.equals(table)||INPUTS.contains(table)||EXACT.equals(table)||CERT.equals(table)||RESULT.equals(table);
    }
    static String calendarPin(String issue){
        return " AND (NOT EXISTS(SELECT 1 FROM app_state WHERE state_key='"+ExposureSegmentsR24.FIRST+
                "' AND state_value<="+issue+") OR EXISTS(SELECT 1 FROM "+ExposureSegmentsR24.TABLE+
                " g WHERE g.last_issue>="+issue+" AND g.first_issue<="+issue+"))";
    }
    static void extend(List<Rule> rules){
        String released=null;
        for(int i=0;i<rules.size();i++){
            Rule r=rules.get(i);
            if(!INPUTS.contains(r.table))continue;
            if(r.table.equals(F05))released=r.eligibleSql;
            String ref=r.table+".target_issue";
            String pin=" AND NOT EXISTS(SELECT 1 FROM "+EXACT+" x WHERE x.target_issue="+ref+")";
            if(!r.table.equals(F05)&&!r.table.equals(R974)&&!r.table.equals(DbHelper.TABLE_TRADES)){
                pin+=" AND NOT EXISTS(SELECT 1 FROM "+F05+" f WHERE f.target_issue="+ref+")";
            }
            rules.set(i,new Rule(r.table,r.policy,r.issueColumn,r.timeColumn,"("+r.eligibleSql+")"+pin+calendarPin(ref)));
        }
        if(released==null)throw new IllegalStateException("R24_F05_PARENT_REQUIRED");
        // Inherit the complete F05 predicate (pending/active studies, task input,
        // feedback, deferred work, retention cutoff) before the new back-edge.
        String eligible="EXISTS(SELECT 1 FROM "+F05+" JOIN "+R974+" e ON e.target_issue="+F05+".target_issue"+
                " AND e.trade_id="+F05+".trade_id AND e.proof_hash="+F05+".proof_hash AND e.certificate_hash="+F05+".certificate_hash"+
                " JOIN "+RESULT+" k ON k.target_issue=e.target_issue AND k.trade_id=e.trade_id AND k.proof_hash=e.proof_hash"+
                " JOIN trades v ON v._id=k.trade_id AND v.target_issue=k.target_issue AND v.settled=1 AND v.settled_at=k.settled_at"+
                " AND v.hit=k.hit AND v.pnl=k.pnl AND v.actual_number=k.actual_number AND v.authorization_id=e.authorization_hash"+
                " AND v.position=k.position AND v.n1=k.n1 AND v.n2=k.n2 AND v.n3=k.n3"+
                " AND v.result=CASE k.hit WHEN 1 THEN 'WIN' ELSE 'MISS' END"+
                " JOIN "+CERT+" z ON z.version_id=k.version_id AND z.certificate_hash=e.certificate_hash AND z.model_hash=e.model_hash"+
                " WHERE k.target_issue="+EXACT+".target_issue AND k.trade_id="+EXACT+".trade_id AND k.origin_seal="+EXACT+".seal"+
                " AND k.proof_hash="+EXACT+".proof_hash AND k.version_id="+EXACT+".version_id AND k.grant_id="+EXACT+".grant_id"+
                " AND k.generation="+EXACT+".generation AND k.authorization_digest="+EXACT+".owner_hash"+
                " AND k.committed_at="+EXACT+".committed_at AND k.candidate_id=e.candidate_id AND k.model_hash=e.model_hash"+
                " AND k.certificate_hash=e.certificate_hash AND length(k.seal)=64 AND ("+released+"))";
        rules.add(new Rule(EXACT,"ARCHIVE_RAW_TAIL","target_issue","committed_at",eligible+calendarPin(EXACT+".target_issue")));
        // Certificates without a wall-clock expiry must have an actual revocation.
        String expired="CASE WHEN "+CERT+".protocol='R958' THEN COALESCE((SELECT min(revoked_at) FROM "+
                ResearchPlatformStoreR929.TABLE_REVOCATION+" r WHERE r.certificate_hash="+CERT+".certificate_hash AND r.revoked_at>0),"+
                "9223372036854775807) ELSE "+CERT+".expires_at END";
        rules.add(new Rule(CERT,"ARCHIVE_RAW_TAIL","","issued_at",
                "("+CERT+".expires_at>0 OR "+CERT+".protocol='R958') AND ("+expired+")<CAST(? AS INTEGER)"+
                " AND NOT EXISTS(SELECT 1 FROM "+EXACT+" x WHERE x.version_id="+CERT+".version_id)"+
                " AND NOT EXISTS(SELECT 1 FROM "+R974+" e WHERE e.certificate_hash="+CERT+".certificate_hash)"+
                " AND NOT EXISTS(SELECT 1 FROM "+F05+" f WHERE f.certificate_hash="+CERT+".certificate_hash)"+
                " AND NOT EXISTS(SELECT 1 FROM research_certificate_r929 a WHERE a.certificate_hash="+CERT+".certificate_hash AND a.state='ACTIVE')"));
        rules.add(new Rule(ExposureSegmentsR24.TABLE,"PERMANENT_COMPACT","first_issue","","0"));
        rules.add(new Rule(RESULT,"PERMANENT_COMPACT","target_issue","settled_at","0"));
    }

    /** Heavy original validation runs outside the write lane. A missing proof
     * leaves the raw tables and their dependencies pinned. */
    static boolean readable(SQLiteDatabase db,long row){
        try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+RESULT+" WHERE target_issue="+
                "(SELECT target_issue FROM "+EXACT+" WHERE rowid=?)",new String[]{Long.toString(row)})){
            if(!c.moveToFirst())return false;
            ExposureResultR24 result=new ExposureResultR24(c);
            if(!result.valid()||c.moveToNext())return false;
            var v=TradeHistoryR24.read(db,result.target);
            if(!v.exact()||v.origin.trade!=result.id||!result.proof.equals(v.origin.proof))return false;
            if(v.origin.route==RealConsentR24.Route.R958){
                try{ModernOriginR24.fullRank(v.origin);}
                catch(IllegalArgumentException|IllegalStateException bad){return false;}
            }
            return true;
        }
    }
    private AuditRetentionR24(){}
}
