package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;
import static com.ethk3.novaonepro.strategyv2.MetricEvaluatorR29.map;

/** Bounded report over all registered live candidates, including rejected
 * ones. Uses the original gate reader but never selects, authorizes or writes. */
final class QualityPortfolioR24 {
    static final String KEY="qualityPortfolioR24", FORMAT="R24_ALL_LIVE_EXPERIMENTS_1";
    static final String[] CHECKS={"Q01","Q03","Q04","Q05","Q06"};
    static final String CURRENT="('ACTIVE','ACTIVE_REPAIR1')";
    static long number(SQLiteDatabase db,String sql,CancellationSignal cancel){
        try(Cursor c=db.rawQuery(sql,null,cancel)){
            if(!c.moveToFirst()||c.isNull(0))throw new IllegalStateException("Q07_COUNT");
            return c.getLong(0);
        }
    }
    static final class Entry {
        final String id,status,digest,version;
        final long issued,expires;
        Entry(Cursor c){
            id=c.getString(0);status=c.isNull(1)?"UNASSESSED":c.getString(1);
            digest=c.getString(2);issued=c.getLong(3);expires=c.getLong(4);version=c.getString(5);
        }
        String problem(boolean revoked,long now,boolean validClock){
            if(revoked||"REVOKED".equals(status))return "REVOKED";
            if(!"ACTIVE".equals(status))return status.equals("NOT_ISSUED")||status.equals("UNASSESSED")?status:"INACTIVE";
            if(!CertificateGateR27.GATE_VERSION.equals(version))return "OTHER_GATE";
            if(issued<=0||issued>now||expires<=issued)return "ISSUANCE_CONFLICT";
            if(expires<=now)return "EXPIRED";
            if(!validClock)return "STALE_TARGET";
            if(digest==null||!digest.matches("[a-f0-9]{64}"))return "DIGEST_MISSING";
            return null;
        }
    }
    static Map<String,Object> missing(String state){
        var r=new LinkedHashMap<String,Object>();r.put("state",state);r.put("canGrant",false);
        r.put("qualityDecision","INSUFFICIENT");r.put("verifiedCertificates",null);
        return r;
    }
    static Map<String,Object> capture(SQLiteDatabase db,Object wall,boolean fixed,CancellationSignal cancel){
        if(!(wall instanceof Number)||!fixed)return missing("FIXED_READ_CLOCK_REQUIRED");
        try{return read(db,((Number)wall).longValue(),cancel);}
        catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException stopped){throw stopped;}
        catch(RuntimeException unavailable){
            if(cancel!=null)cancel.throwIfCanceled();
            Error fatal=FailureDispositionR31.processFatalCause(unavailable);if(fatal!=null)throw fatal;
            return missing("ORIGINAL_UNAVAILABLE_"+unavailable.getClass().getSimpleName());
        }
    }
    static Map<String,Object> read(SQLiteDatabase db,long now,CancellationSignal cancel){
        if(cancel!=null)cancel.throwIfCanceled();
        String issue;long open;
        try(Cursor c=db.rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null,cancel)){
            if(!c.moveToFirst())return missing("NO_PAID_FRONTIER");
            issue=c.getString(0);open=c.getLong(1);
        }
        long last=TargetIssueResolver.sequenceOrdinalSU1(issue);
        if(open<=0||open>now||!LiveInputR24.exact(issue,last))return missing("FRONTIER_CONFLICT");
        boolean timely=now-open<60000;
        long revision=SchemaR27.liveSourceRevision(db);
        if(revision<0||!SchemaR27.liveSourceTriggersValid(db))return missing("SOURCE_REVISION_UNPROVED");
        long revoked=number(db,"SELECT count(*) FROM r30_revoked_policy WHERE protocol='R27'",cancel);
        long revokedGrants=number(db,"SELECT count(*) FROM r30_revoked_certificate WHERE protocol='R27'",cancel);
        long recorded=number(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'",cancel);
        List<Entry> entries=new ArrayList<>();
        String sql="SELECT s.policy_hash,c.status,c.evidence_digest,c.issued_at,c.expires_at,c.gate_version "+
                "FROM r27_live_shadow s LEFT JOIN r27_certificate c ON c.policy_hash=s.policy_hash "+
                "WHERE s.status IN "+CURRENT+" ORDER BY s.policy_hash LIMIT "+(PortfolioActionsR24.CAP+1);
        try(Cursor c=db.rawQuery(sql,null,cancel)){
            while(c.moveToNext())entries.add(new Entry(c));
        }
        if(entries.size()>PortfolioActionsR24.CAP)return missing("ROSTER_OUTSIDE_REGISTERED_CAP");
        var rows=new LinkedHashMap<String,Object>();
        var assets=new ArrayList<PortfolioActionsR24.Member>();
        long active=0;
        for(Entry e:entries){
            if(cancel!=null)cancel.throwIfCanceled();
            if("ACTIVE".equals(e.status))active++;
            var row=new LinkedHashMap<String,Object>();
            var support=PairedSupportR27.read(db,e.id,last);
            var cal=MainlineFreezeProofR31.calibrationBinding(db,e.id);
            var lineage=LineageDecisionR24.evaluate(db,support.scope,last,now);
            var quality=QualityDecisionR24.review(e.id,support,cal,lineage);
            String reason=e.problem(CertificateRevocationR30.blockedPolicy(db,"R27",e.id),now,timely);
            if(reason==null){
                if(!quality.veto.isEmpty())reason="QUALITY_OR_ORIGINALS";
                else{
                    var a=MainlineFreezeProofR31.verifiedAsset(db,e.id,e.digest,null,revision,last+1,now);
                    if(a==null||!QualityDecisionR24.matches(a.gates.get(QualityDecisionR24.KEY),quality))
                        reason="STALE_OR_INVALID_ORIGINAL";
                    else{
                        assets.add(new PortfolioActionsR24.Member(e.id,support.scope.first,a.spec));
                        reason="VERIFIED";
                    }
                }
            }
            row.put("certificate",e.status);row.put("certificateDigest",e.digest);row.put("issued",e.issued);
            row.put("expires",e.expires);row.put("gate",e.version);row.put("reason",reason);
            row.put("calendarProblem",support.reason);row.put("lineageProblem",lineage.reason);
            row.put("quality",quality.document);
            var audit=quality.document.get(RegistrationAuditR35.KEY);
            if(audit instanceof Map)row.put("stable35","VERIFIED".equals(reason)&&
                    Boolean.TRUE.equals(((Map<?,?>)audit).get("passes35Conditions")));
            if(rows.put(e.id,row)!=null)return missing("DUPLICATE_POLICY");
        }
        var view=PortfolioActionsR24.read(db,assets,last,cancel);
        if(revision!=SchemaR27.liveSourceRevision(db)||!issue.equals(RuntimeR27.latestIssue(db)))
            return missing("FRONTIER_MOVED");
        var report=new LinkedHashMap<String,Object>();
        report.put("format",FORMAT);report.put("state","MEASURED");report.put("asOf",now);
        report.put("issue",issue);report.put("through",last);report.put("sourceRevision",revision);
        report.put("canGrant",false);report.put("currentTarget",timely);
        report.put("registered",entries.size());report.put("observations",rows);
        report.put("storedActive",recorded);report.put("outsideActiveRoster",recorded-active);
        report.put("revokedPolicies",revoked);report.put("revokedCertificates",revokedGrants);
        report.put("verifiedCertificates",assets.size());report.put("comparison",view);
        report.put("distinctBehaviors",view.get("distinctNonemptyBehaviors"));
        report.put("qualityDecision",assets.isEmpty()||n(view,"distinctNonemptyBehaviors")==0?"INSUFFICIENT":"PASS");
        report.put("proof",hash(report));
        return report;
    }
    private static long n(Map<?,?> m,String key){
        Object o=m.get(key);
        if(!(o instanceof Integer||o instanceof Long)||((Number)o).longValue()<0)
            throw new IllegalArgumentException("Q07_INTEGER");
        return ((Number)o).longValue();
    }
    static boolean sealed(Map<String,Object> body,String key){
        var copy=new LinkedHashMap<>(body);Object token=copy.remove(key);
        return hash(copy).equals(token);
    }
    static boolean consistent(Map<String,Object> report){
        if(!FORMAT.equals(report.get("format"))||!"MEASURED".equals(report.get("state"))||
                !Boolean.FALSE.equals(report.get("canGrant")))return false;
        try{
            if(!sealed(report,"proof"))return false;
            long last=n(report,"through"),now=n(report,"asOf");
            if(!LiveInputR24.exact((String)report.get("issue"),last)||now==0)return false;
            var rows=map(report.get("observations"));var matrix=map(report.get("comparison"));
            if(!(report.get("observations") instanceof Map)||rows.size()!=n(report,"registered")||
                    rows.size()>PortfolioActionsR24.CAP||!sealed(matrix,"proof")||
                    !PortfolioActionsR24.FORMAT.equals(matrix.get("format"))||last!=n(matrix,"through"))return false;
            long stored=0;
            var active=new TreeSet<String>();
            for(var item:rows.entrySet()){
                var row=map(item.getValue());var decision=map(row.get("quality"));
                if(!item.getKey().equals(decision.get("experiment"))||
                        !QualityDecisionR24.VERSION.equals(decision.get("version"))||!sealed(decision,"decisionHash"))return false;
                var gates=map(decision.get("checks"));
                if(!gates.keySet().equals(new HashSet<>(Arrays.asList(CHECKS))))return false;
                boolean passes=true;
                for(String gate:CHECKS){
                    Object state=map(gates.get(gate)).get("state");
                    if(!Arrays.asList("PASS","FAIL","INSUFFICIENT","INVALID").contains(state))return false;
                    passes&="PASS".equals(state);
                }
                if(!Boolean.valueOf(passes).equals(decision.get("passed")))return false;
                Object audit=decision.get(RegistrationAuditR35.KEY);
                if(audit instanceof Map){
                    boolean stable=passes&&"VERIFIED".equals(row.get("reason"))
                            &&Boolean.TRUE.equals(((Map<?,?>)audit).get("passes35Conditions"));
                    if(!Boolean.valueOf(stable).equals(row.get("stable35")))return false;
                }else if(row.containsKey("stable35"))return false;
                if("ACTIVE".equals(row.get("certificate")))stored++;
                if(!"VERIFIED".equals(row.get("reason")))continue;
                if(!passes||!Boolean.TRUE.equals(report.get("currentTarget"))||!"ACTIVE".equals(row.get("certificate"))||
                        !CertificateGateR27.GATE_VERSION.equals(row.get("gate"))||
                        !((String)row.get("certificateDigest")).matches("[0-9a-f]{64}")||
                        n(row,"issued")<=0||n(row,"issued")>now||n(row,"expires")<=now||
                        n(decision,"through")!=last||!active.add(item.getKey()))return false;
            }
            long verified=active.size();
            if(n(report,"storedActive")!=stored+n(report,"outsideActiveRoster")||
                    n(report,"verifiedCertificates")!=verified||n(matrix,"verifiedCertificates")!=verified||
                    !active.equals(map(matrix.get("assets")).keySet()))return false;
            var groups=map(matrix.get("identityGroups"));
            var derived=new TreeMap<String,List<String>>();
            long periods=n(matrix,"periods");
            if(verified>0&&(periods<CertificateGateR27.MIN_ACTS||periods>PortfolioActionsR24.WIDTH||
                    n(matrix,"from")!=last-periods+1))return false;
            for(String id:active){
                List<?> col=(List<?>)map(matrix.get("assets")).get(id);
                long acts=((Number)col.get(2)).longValue(),hits=((Number)col.get(3)).longValue();
                if(acts<0||hits<0||acts>periods||hits>acts||!((String)col.get(0)).matches("[a-f0-9]{64}"))return false;
                if(acts>0)derived.computeIfAbsent((String)col.get(0),k->new ArrayList<>()).add(id);
            }
            return groups.equals(derived)&&groups.size()==n(report,"distinctBehaviors")&&
                    groups.size()==n(matrix,"distinctNonemptyBehaviors")&&
                    ((List<?>)matrix.get("pairs")).size()==verified*(verified-1)/2&&
                    (verified>0&&!groups.isEmpty()?"PASS":"INSUFFICIENT").equals(report.get("qualityDecision"));
        }catch(RuntimeException damaged){return false;}
    }
    static void project(ReportR27.R30Input in,String key,Map<String,Object> metric){
        var report=map(in.data.get(KEY));
        metric.put("qualityDecision","INSUFFICIENT");metric.put("canGrant",false);
        if(!consistent(report)){
            metric.put("status","MEASURED".equals(report.get("state"))?"DATA_CONFLICT":"INSUFFICIENT");
            metric.put("missingReason","同一快照的资格原件不足或不一致，保留未验证状态");
            return;
        }
        var receipts=new LinkedHashMap<String,Object>();
        receipts.put("portfolioProof",report.get("proof"));receipts.put("through",report.get("through"));
        receipts.put("source","/"+KEY);
        if("Q07".equals(key)){
            long verified=n(report,"verifiedCertificates"),total=n(report,"registered");
            boolean pass="PASS".equals(report.get("qualityDecision"));
            MetricEvaluatorR29.observed(metric,verified,verified,total,total,"R27_REGISTERED_ACTIVE_LIVE_ONLY",
                    pass?"OBSERVED":"INSUFFICIENT",pass?"原门重验通过，行为去重与互补仅作观察":"暂无足额且可复核的有效资产");
            metric.put("role","OBSERVED_VERIFIED_PORTFOLIO");
            metric.put("qualityDecision",report.get("qualityDecision"));
            for(String field:new String[]{"currentTarget","storedActive","outsideActiveRoster","revokedPolicies",
                    "revokedCertificates","distinctBehaviors","comparison"})receipts.put(field,report.get(field));
        }else{
            var results=new TreeMap<String,Object>();
            long pass=0,fail=0;
            for(var e:map(report.get("observations")).entrySet()){
                var quality=map(map(e.getValue()).get("quality"));
                var cell=map(map(quality.get("checks")).get(key));
                String state=(String)cell.get("state");
                if("PASS".equals(state))pass++;
                if("FAIL".equals(state))fail++;
                results.put(e.getKey(),Arrays.asList(state,cell.get("reason"),quality.get("decisionHash")));
            }
            receipts.put("experiments",results);
            receipts.put("passed",pass);receipts.put("failed",fail);receipts.put("unknown",results.size()-pass-fail);
            // Preserve the original descriptive rate, with no overlapping
            // samples represented as independent. Do not select the best.
            if("Q01".equals(key))receipts.put("overlappingDescriptive",metric.get("observations"));
            if(!"Q01".equals(key)||metric.get("value")==null){
                metric.put("role","INDIVIDUAL_OBSERVATIONS_ONLY");
                metric.put("status",pass+fail==0?"INSUFFICIENT":"OBSERVED");
                metric.put("missingReason","按实验逐项列出证据，重叠期不能当成独立样本相加");
            }
            metric.put("qualityDecision",pass+fail>0?"PER_EXPERIMENT":"INSUFFICIENT");
        }
        metric.put("observations",receipts);
    }
    private QualityPortfolioR24(){}
}
