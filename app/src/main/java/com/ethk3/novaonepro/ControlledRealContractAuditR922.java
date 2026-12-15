package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only audit of every row that claims to be a real controlled action.
 *
 * <p>The old report incorrectly required the number of BET observations to be zero.  That made a
 * healthy controlled ledger fail as soon as it contained a genuine action.  R922 instead verifies
 * the exact contract of every claimed REAL row: realtime source, one position, fixed K3, one row
 * per target, R915 authorization, controlled lane, and formal exact calibration; legacy engineering rows are separately labelled.</p>
 */
public final class ControlledRealContractAuditR922 {
    public static final String VERSION = "R922_CONTROLLED_REAL_CONTRACT_AUDIT_V1";
    public static final String EXACT_CONTRACT_STATUS = "R915_CONTROLLED_V51_CONTRACT_VALID";
    public static final String FORMAL_EXACT_STATUS = "R974_CERTIFIED_EXACT_CALIBRATED_V1";

    private ControlledRealContractAuditR922() {}

    public static Report capture(DbStore store) {
        if(store==null)return Report.readError("STORE_NULL");
        try{return captureOriginal(new TradeHistoryR24.Source(store.readable()));}
        catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
        catch(RuntimeException failure){return Report.readError(failure.getClass().getSimpleName());}
    }

    private static final String HEADS="SELECT target_issue,settled,action,stat_scope,source_type,is_realtime_real,"
                            + "authorization_valid,authorized_mode,authorization_id,contract_valid,"
                            + "contract_status,lane_candidate,position,n1,n2,n3,k3_mask,raw_p,"
                            + "calibrated_p,final_p,authorization_probability,"
                            + "EXISTS(SELECT 1 FROM " + V51Repository.AUTH + " a JOIN "
                            + V51Repository.SELECTED + " s ON s.decision_id=a.decision_id AND s.target_issue=a.target_issue"
                            + " JOIN " + DbHelper.TABLE_R35_SHADOW_OBSERVATION + " o ON o.target_issue=a.target_issue"
                            + " WHERE a.target_issue=t.target_issue AND a.authorization_hash=t.authorization_id"
                            + " AND s.authorization_hash=t.authorization_id AND o.authorization_hash=t.authorization_id"
                            + " AND a.contract_hash=s.contract_hash AND a.contract_hash=o.contract_hash"
                            + " AND s.decision_action='BET' AND o.decision_action='BET' AND o.pre_draw_frozen=1"
                            + " AND o.position=t.position AND o.n1=t.n1 AND o.n2=t.n2 AND o.n3=t.n3"
                            + " AND s.position=t.position AND s.n1=t.n1 AND s.n2=t.n2 AND s.n3=t.n3)"
                + " FROM "+DbHelper.TABLE_TRADES+" t WHERE upper(trim(action)) IN ('BET','REAL_BET','TRADE')"+
                " OR upper(trim(stat_scope)) IN ('REAL_TRADE','REAL') OR is_realtime_real=1"+
                " OR contract_status='"+FORMAL_EXACT_STATUS+"' ORDER BY target_issue ASC,_id ASC";

    static Report captureOriginal(TradeHistoryR24.Source source){
        java.util.ArrayList<Row> rows=new java.util.ArrayList<>();
        int exact=0,exactSettled=0,unknown=0,legacy=0;
        Map<String,Integer> later=new LinkedHashMap<>();
        try(Cursor cursor=source.query(HEADS)){
            while(cursor.moveToNext()){
                Row row = new Row(
                        safe(cursor.getString(0)), cursor.getInt(1), safe(cursor.getString(2)),
                        safe(cursor.getString(3)), safe(cursor.getString(4)), cursor.getInt(5),
                        cursor.getInt(6), safe(cursor.getString(7)), safe(cursor.getString(8)),
                        cursor.getInt(9), safe(cursor.getString(10)), safe(cursor.getString(11)),
                        cursor.getInt(12), cursor.getInt(13), cursor.getInt(14), cursor.getInt(15),
                        cursor.getInt(16), cursor.getDouble(17), cursor.getDouble(18),
                        cursor.getDouble(19), cursor.getDouble(20));
                row.durableEvidenceMatches = cursor.getInt(21) == 1;
                var verdict=TradeHistoryR24.read(source,row.targetIssue);
                if(verdict.exact()){
                    row.exactCertificateEvidenceMatches=true;
                    if(verdict.origin.route==RealConsentR24.Route.R958){
                        try{ModernOriginR24.fullRank(verdict.origin);}
                        catch(ResearchWorkBudgetR927.Yield pause){throw pause;}
                        catch(IllegalArgumentException|IllegalStateException bad){
                            row.originalIssue="R958_ARCHIVED_RANK_NOT_VERIFIED";
                        }
                    }
                    if(!verdict.later.isEmpty())for(String marker:verdict.later.split("[|]"))increment(later,marker);
                    if(invalidReason(row).isEmpty()){
                        exact++;
                        if(row.settled==1)exactSettled++;
                    }
                }else if(verdict.state==TradeHistoryR24.State.LEGACY){
                    legacy++;
                    if(!EXACT_CONTRACT_STATUS.equals(row.contractStatus))row.originalIssue="LEGACY_NEEDS_REVIEW";
                }else{
                    if(verdict.state==TradeHistoryR24.State.UNKNOWN)unknown++;
                    row.originalIssue=verdict.state.name()+"_"+verdict.reason;
                }
                rows.add(row);
            }
        }
        Report result=evaluate(rows.toArray(new Row[0]));
        return new Report(result,exact,exactSettled,legacy,unknown,later);
    }

    /** Pure host-testable contract evaluator. */
    public static Report evaluate(Row[] rows) {
        Row[] input = rows == null ? new Row[0] : rows;
        int total = 0, settled = 0, open = 0, invalid = 0, duplicates = 0;
        LinkedHashMap<String, Integer> reasons = new LinkedHashMap<String, Integer>();
        LinkedHashMap<String, Integer> targets = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < input.length; i++) {
            Row row = input[i];
            if (row == null) {
                invalid++;
                increment(reasons, "NULL_ROW");
                continue;
            }
            total++;
            if (row.settled == 1) settled++;
            else open++;
            Integer count = targets.get(row.targetIssue);
            targets.put(row.targetIssue, Integer.valueOf(count == null ? 1 : count.intValue() + 1));
            String reason = invalidReason(row);
            if (reason.length() > 0) {
                invalid++;
                increment(reasons, reason);
            }
        }
        for (Integer count : targets.values())
            if (count != null && count.intValue() > 1) duplicates += count.intValue() - 1;
        if (duplicates > 0) incrementBy(reasons, "DUPLICATE_TARGET", duplicates);
        boolean passed = invalid == 0 && duplicates == 0;
        // open>1 is reported by settlement backlog diagnostics, not a duplicate-game-target violation.
        String status = passed ? "PASS_EXACT_CONTROLLED_LEDGER" : "FAIL_CONTRACT";
        return new Report("OK", passed, total, settled, open, invalid, duplicates, reasons, status, "");
    }

    private static String invalidReason(Row r) {
        if(!r.originalIssue.isEmpty())return r.originalIssue;
        if (!TargetIssueResolver.isValid(r.targetIssue)) return "TARGET_INVALID";
        if (!"BET".equals(r.action)) return "ACTION_NOT_BET";
        if (!AppConfig.STAT_SCOPE_REAL_TRADE.equals(r.statScope)) return "SCOPE_NOT_REAL_TRADE";
        if (!Models.SOURCE_TYPE_REALTIME.equals(r.sourceType)) return "SOURCE_NOT_REALTIME";
        if (r.isRealtimeReal != 1) return "REALTIME_FLAG_INVALID";
        if (r.authorizationValid != 1 || !"BET".equals(r.authorizedMode))
            return "AUTHORIZATION_MODE_INVALID";
        if (!r.authorizationId.matches("[0-9a-f]{64}")
                && !V51AuthorizationCore.isBetEnvelope(r.authorizationId)) return "AUTHORIZATION_ID_INVALID";
        if (!r.durableEvidenceMatches) return "AUTHORIZATION_EVIDENCE_MISMATCH";
        if (r.contractValid != 1 || (!EXACT_CONTRACT_STATUS.equals(r.contractStatus)&&!FORMAL_EXACT_STATUS.equals(r.contractStatus)))
            return "CONTRACT_STATUS_INVALID";
        if (!V51Enums.Lane.CONTROLLED_PROBE.name().equals(r.lane))
            return "LANE_NOT_CONTROLLED_PROBE";
        if (r.position < 1 || r.position > 10 || !DecisionGateEngine.b12K3(r.n1, r.n2, r.n3))
            return "FIXED_K3_INVALID";
        if (r.k3Mask != 0 && r.k3Mask != AppConfig.buildK3Mask(r.n1, r.n2, r.n3))
            return "K3_MASK_INVALID";
        if (!finite(r.rawP)) return "RAW_SCORE_INVALID";
        if (FORMAL_EXACT_STATUS.equals(r.contractStatus)) {
            if(!r.exactCertificateEvidenceMatches)return "EXACT_CALIBRATION_RECEIPT_MISMATCH";
            if(!CertifiedPredictionR974.validSelectedProbability(r.finalP)
                    ||Double.compare(r.calibratedP,r.finalP)!=0
                    ||Double.compare(r.authorizationProbability,r.finalP)!=0)
                return "EXACT_CALIBRATION_PROBABILITY_MISMATCH";
        } else {
            if(r.rawP<0||r.rawP>1)return "LEGACY_RAW_SCORE_INVALID";
            if (!zeroOrUnavailable(r.calibratedP)||!zeroOrUnavailable(r.finalP)||!zeroOrUnavailable(r.authorizationProbability))
                return "LEGACY_UNPROVEN_CALIBRATION_MUST_BE_ZERO";
        }
        if (r.settled != 0 && r.settled != 1) return "SETTLED_FLAG_INVALID";
        return "";
    }

    private static boolean zeroOrUnavailable(double value) {
        return Double.isNaN(value) || Math.abs(value) <= 1.0e-12d;
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static void increment(Map<String, Integer> map, String key) {
        incrementBy(map, key, 1);
    }

    private static void incrementBy(Map<String, Integer> map, String key, int amount) {
        Integer old = map.get(key);
        map.put(key, Integer.valueOf((old == null ? 0 : old.intValue()) + Math.max(0, amount)));
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public static final class Row {
        // evaluate(Row[]) is a pure field-contract test. capture() also checks persisted witnesses.
        private boolean durableEvidenceMatches = true;
        private boolean exactCertificateEvidenceMatches = false;
        private String originalIssue="";
        public final String targetIssue, action, statScope, sourceType, authorizedMode;
        public final String authorizationId, contractStatus, lane;
        public final int settled, isRealtimeReal, authorizationValid, contractValid;
        public final int position, n1, n2, n3, k3Mask;
        public final double rawP, calibratedP, finalP, authorizationProbability;

        public Row(
                String targetIssue, int settled, String action, String statScope,
                String sourceType, int isRealtimeReal, int authorizationValid,
                String authorizedMode, String authorizationId, int contractValid,
                String contractStatus, String lane, int position, int n1, int n2, int n3,
                int k3Mask, double rawP, double calibratedP, double finalP,
                double authorizationProbability) {
            this.targetIssue = safe(targetIssue);
            this.settled = settled;
            this.action = safe(action);
            this.statScope = safe(statScope);
            this.sourceType = safe(sourceType);
            this.isRealtimeReal = isRealtimeReal;
            this.authorizationValid = authorizationValid;
            this.authorizedMode = safe(authorizedMode);
            this.authorizationId = safe(authorizationId);
            this.contractValid = contractValid;
            this.contractStatus = safe(contractStatus);
            this.lane = safe(lane);
            this.position = position;
            this.n1 = n1;
            this.n2 = n2;
            this.n3 = n3;
            this.k3Mask = k3Mask;
            this.rawP = rawP;
            this.calibratedP = calibratedP;
            this.finalP = finalP;
            this.authorizationProbability = authorizationProbability;
        }
    }

    public static final class Report {
        public final String readStatus, status, error;
        public final boolean passed;
        public final int total, settled, open, invalid, duplicateTargets;
        public final Map<String, Integer> rejectReasons;
        public final Map<String,Integer> laterChanges;
        public final int exactSubmitted,exactSettled,historicalOnly,unknownOriginals;
        private Report(Report r,int exact,int closed,int legacy,int unknown,Map<String,Integer> later){
            readStatus=r.readStatus;passed=r.passed;total=r.total;settled=r.settled;open=r.open;
            invalid=r.invalid;duplicateTargets=r.duplicateTargets;rejectReasons=r.rejectReasons;
            status=r.status;error=r.error;
            exactSubmitted=exact;exactSettled=closed;historicalOnly=legacy;unknownOriginals=unknown;
            laterChanges=java.util.Collections.unmodifiableMap(new LinkedHashMap<>(later));
        }

        Report(String readStatus, boolean passed, int total, int settled, int open,
                int invalid, int duplicateTargets, Map<String, Integer> reasons,
                String status, String error) {
            this.readStatus = safe(readStatus);
            exactSubmitted=exactSettled=historicalOnly=unknownOriginals=0;
            laterChanges=java.util.Collections.emptyMap();
            this.passed = passed;
            this.total = Math.max(0, total);
            this.settled = Math.max(0, settled);
            this.open = Math.max(0, open);
            this.invalid = Math.max(0, invalid);
            this.duplicateTargets = Math.max(0, duplicateTargets);
            this.rejectReasons = java.util.Collections.unmodifiableMap(
                    new LinkedHashMap<String, Integer>(reasons == null
                            ? java.util.Collections.<String, Integer>emptyMap() : reasons));
            this.status = safe(status);
            this.error = safe(error);
        }

        static Report readError(String error) {
            return new Report("READ_ERROR", false, 0, 0, 0, 0, 0,
                    new LinkedHashMap<String, Integer>(), "READ_ERROR", error);
        }

        public String summary() {
            return VERSION + "|read=" + readStatus + "|status=" + status + "|total=" + total
                    + "|settled=" + settled + "|open=" + open + "|invalid=" + invalid
                    + "|duplicate=" + duplicateTargets + "|reasons=" + rejectReasons
                    + (error.length() == 0 ? "" : "|error=" + error)
                    + "|exactSubmitted="+exactSubmitted+"|exactClosed="+exactSettled+"|exactOpen="+(exactSubmitted-exactSettled)
                    + "|historicalOnly="+historicalOnly+"|unknownOriginals="+unknownOriginals+"|laterChanges="+laterChanges
                    + "|rawScoreIsCalibratedProbability=FALSE";
        }

        public String frequencyText(int opportunities) {
            if (opportunities <= 0) return "N/A";
            return String.format(Locale.US, "%.2f%%", 100.0d * total / opportunities);
        }
    }

public static Report captureSnapshotCP4(ReportReadContextCP4 report,ReportReadContextCP4 store) {
    if(report==null||store==null)return Report.readError("STORE_NULL");
    // Only report owns the pinned transaction. The compatibility argument
    // cannot provide live state, the clock, or a substitute witness.
    try{return captureOriginal(new TradeHistoryR24.Source(report));}
    catch(ReportReadContextCP4.ReportReadFailureCP4 error){throw error;}
    catch(RuntimeException failure){throw new ReportReadContextCP4.ReportReadFailureCP4("REPORT_QUERY_OR_FORMAT_FAILED",failure);}
}

public static String safeSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, String value) {
        return value == null ? "" : value.trim();
    }

public static Report evaluateSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, Row[] rows) {
        Row[] input = rows == null ? new Row[0] : rows;
        int total = 0, settled = 0, open = 0, invalid = 0, duplicates = 0;
        LinkedHashMap<String, Integer> reasons = new LinkedHashMap<String, Integer>();
        LinkedHashMap<String, Integer> targets = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < input.length; i++) {
            Row row = input[i];
            if (row == null) {
                invalid++;
                incrementSnapshotCP4(report, reasons, "NULL_ROW");
                continue;
            }
            total++;
            if (row.settled == 1) settled++;
            else open++;
            Integer count = targets.get(row.targetIssue);
            targets.put(row.targetIssue, Integer.valueOf(count == null ? 1 : count.intValue() + 1));
            String reason = invalidReasonSnapshotCP4(report, row);
            if (reason.length() > 0) {
                invalid++;
                incrementSnapshotCP4(report, reasons, reason);
            }
        }
        for (Integer count : targets.values())
            if (count != null && count.intValue() > 1) duplicates += count.intValue() - 1;
        if (duplicates > 0) incrementBySnapshotCP4(report, reasons, "DUPLICATE_TARGET", duplicates);
        boolean passed = invalid == 0 && duplicates == 0;
        // open>1 is reported by settlement backlog diagnostics, not a duplicate-game-target violation.
        String status = passed ? "PASS_EXACT_CONTROLLED_LEDGER" : "FAIL_CONTRACT";
        return new Report("OK", passed, total, settled, open, invalid, duplicates, reasons, status, "");
    }

public static void incrementBySnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, Map<String, Integer> map, String key, int amount) {
        Integer old = map.get(key);
        map.put(key, Integer.valueOf((old == null ? 0 : old.intValue()) + Math.max(0, amount)));
    }

public static void incrementSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, Map<String, Integer> map, String key) {
        incrementBySnapshotCP4(report, map, key, 1);
    }

public static String invalidReasonSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, Row r) {
        if (!TargetIssueResolver.isValid(r.targetIssue)) return "TARGET_INVALID";
        if (!"BET".equals(r.action)) return "ACTION_NOT_BET";
        if (!AppConfig.STAT_SCOPE_REAL_TRADE.equals(r.statScope)) return "SCOPE_NOT_REAL_TRADE";
        if (!Models.SOURCE_TYPE_REALTIME.equals(r.sourceType)) return "SOURCE_NOT_REALTIME";
        if (r.isRealtimeReal != 1) return "REALTIME_FLAG_INVALID";
        if (r.authorizationValid != 1 || !"BET".equals(r.authorizedMode))
            return "AUTHORIZATION_MODE_INVALID";
        if (!r.authorizationId.matches("[0-9a-f]{64}")
                && !V51AuthorizationCore.isBetEnvelope(r.authorizationId)) return "AUTHORIZATION_ID_INVALID";
        if (!r.durableEvidenceMatches) return "AUTHORIZATION_EVIDENCE_MISMATCH";
        if (r.contractValid != 1 || (!EXACT_CONTRACT_STATUS.equals(r.contractStatus)&&!FORMAL_EXACT_STATUS.equals(r.contractStatus)))
            return "CONTRACT_STATUS_INVALID";
        if (!V51Enums.Lane.CONTROLLED_PROBE.name().equals(r.lane))
            return "LANE_NOT_CONTROLLED_PROBE";
        if (r.position < 1 || r.position > 10 || !DecisionGateEngine.b12K3(r.n1, r.n2, r.n3))
            return "FIXED_K3_INVALID";
        if (r.k3Mask != 0 && r.k3Mask != AppConfig.buildK3Mask(r.n1, r.n2, r.n3))
            return "K3_MASK_INVALID";
        if (!finite(r.rawP)) return "RAW_SCORE_INVALID";
        if (FORMAL_EXACT_STATUS.equals(r.contractStatus)) {
            if(!r.exactCertificateEvidenceMatches)return "EXACT_CALIBRATION_RECEIPT_MISMATCH";
            if(!CertifiedPredictionR974.validSelectedProbability(r.finalP)
                    ||Double.compare(r.calibratedP,r.finalP)!=0
                    ||Double.compare(r.authorizationProbability,r.finalP)!=0)
                return "EXACT_CALIBRATION_PROBABILITY_MISMATCH";
        } else {
            if(r.rawP<0||r.rawP>1)return "LEGACY_RAW_SCORE_INVALID";
            if (!zeroOrUnavailable(r.calibratedP)||!zeroOrUnavailable(r.finalP)||!zeroOrUnavailable(r.authorizationProbability))
                return "LEGACY_UNPROVEN_CALIBRATION_MUST_BE_ZERO";
        }
        if (r.settled != 0 && r.settled != 1) return "SETTLED_FLAG_INVALID";
        return "";
    }

public static boolean zeroOrUnavailableSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, double value) {
        return Double.isNaN(value) || Math.abs(value) <= 1.0e-12d;
    }

public static boolean finiteSnapshotCP4(com.ethk3.novaonepro.ReportReadContextCP4 report, double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
