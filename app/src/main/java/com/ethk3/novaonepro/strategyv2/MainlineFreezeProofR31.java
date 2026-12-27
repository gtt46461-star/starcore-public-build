package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;

/** R27's own typed, immutable freeze contract. This never issues a certificate
 * or writes a REAL action. The existing freeze writer publishes it; the existing
 * R974/DecisionGate/canonical writer independently read it before authorisation. */
public final class MainlineFreezeProofR31 {
    private MainlineFreezeProofR31() {}
    public static final String PREFIX="R31-R27-", FORMAT="R31_R27_TYPED_FREEZE_V1";
    public static final String SELECTOR=StatsR27.sha256("R31_R27_ORIGINAL_FROZEN_ACT_K3|TARGET_POSITION_ORIGINAL_P_OTHERS_UNIFORM|RAW_SCORE_PLATT_V1");
    public static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS r31_mainline_freeze(policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,target_issue TEXT NOT NULL,choice_id TEXT NOT NULL,certificate_digest TEXT NOT NULL,model_state_hash TEXT NOT NULL,source_revision INTEGER NOT NULL,source_schema INTEGER NOT NULL,selection_fence INTEGER NOT NULL,proof_json TEXT NOT NULL CHECK(length(CAST(proof_json AS BLOB))<=16384),proof_hash TEXT NOT NULL,created_at INTEGER NOT NULL,PRIMARY KEY(policy_hash,target_ordinal))",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_freeze_target ON r31_mainline_freeze(target_ordinal,choice_id)",
        "CREATE TRIGGER IF NOT EXISTS r31_mainline_freeze_no_update BEFORE UPDATE ON r31_mainline_freeze BEGIN SELECT RAISE(ABORT,'R31_MAINLINE_FREEZE_IMMUTABLE'); END",
        "CREATE TRIGGER IF NOT EXISTS r31_mainline_freeze_no_delete BEFORE DELETE ON r31_mainline_freeze BEGIN SELECT RAISE(ABORT,'R31_MAINLINE_FREEZE_IMMUTABLE'); END",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_qualification_open ON r29_qual_conflict(experiment_id) WHERE resolved_at=0",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_choice_current ON r31_mainline_choice(selection_fence DESC,created_at DESC) WHERE status IN ('ACTIVE','FALLBACK')",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_choice_fence ON r31_mainline_choice(selection_fence)",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_model_call ON r30_model_call(policy_hash,target_ordinal,position) WHERE status='MATCHED'",
        "CREATE INDEX IF NOT EXISTS idx_r31_mainline_model_publication ON r31_atomnet_publication(model_hash,weights_hash,published_at DESC,publication_id) WHERE status='PUBLISHED'"
    };
    public static boolean candidate(String value){return value!=null&&value.matches(PREFIX+"[0-9a-f]{64}");}
    private static final class FreezeDefinitions {
        final Map<String,String> definitions=new HashMap<>();
        final String[] names;
        final String sql;
        FreezeDefinitions(){
            for(String statement:DDL){
                String kind=statement.substring(7,statement.indexOf(' ',7)).toLowerCase(Locale.ROOT);
                String tail=statement.substring(statement.indexOf("IF NOT EXISTS ")+14);
                String name=tail.split("[ (]",2)[0];
                if(definitions.put(name,kind+"|"+statement.replace(" IF NOT EXISTS "," "))!=null)
                    throw new IllegalStateException("R31_FREEZE_REPEATED_OWNER");
            }
            names=definitions.keySet().toArray(new String[0]);
            sql="SELECT name,type,sql FROM sqlite_master WHERE name IN ("+
                    String.join(",",Collections.nCopies(names.length,"?"))+")";
        }
        boolean present(SQLiteDatabase db){
            // Authenticate the complete original set once per read. Even an
            // exact name with a modified body must fail. No readiness cache.
            int found=0;
            try(Cursor c=db.rawQuery(sql,names)){
                while(c.moveToNext()){
                    String expected=definitions.get(c.getString(0));
                    if(expected==null||!expected.equals(c.getString(1)+"|"+c.getString(2)))return false;
                    found++;
                }
            }
            return found==names.length;
        }
    }
    private static final FreezeDefinitions DEFINITIONS=new FreezeDefinitions();
    public static boolean ready(SQLiteDatabase db){
        return DEFINITIONS.present(db)
                &&SchemaDomainCoordinatorR926.mainlineContractsReadyR24(db);
    }
    public static Map<String,Object> gateEvidence(CertificateGateR27.Evidence e){
        Map<String,Object> m=new LinkedHashMap<>();m.put("policyHash",e.policyHash);m.put("gateVersion",e.gateVersion);m.put("sequentialState",e.sequentialState);m.put("logEUp",finite(e.logE));m.put("acts",e.acts);m.put("hits",e.hits);m.put("ece",finite(e.ece));m.put("worstBlock",finite(e.worstBlock));m.put("maxLosingStreak",(long)e.maxLosingStreak);m.put("abiEquivalent",e.abiEquivalent);m.put("pairedLcbVsI00",finite(e.pairedLcbVsI00));m.put("pairedLcbVsNull",finite(e.pairedLcbVsNull));return m;
    }
    private static Object finite(double n){return Double.isFinite(n)?n:null;}
    /** Snapshot the actual R27 raw-score calibrator; never the SU2 logit model. */
    public static Map<String,Object> calibrationBinding(SQLiteDatabase db,String policy){
        Map<String,Object> m=new LinkedHashMap<>();m.put("format","R27_RAW_SCORE_PLATT_V1");m.put("policyHash",policy);
        try(Cursor c=db.rawQuery("SELECT method,fit_source,fit_rows,validation_rows,a,b,ece,state,updated_at,reason,excluded_late,excluded_gap FROM r27_calibration WHERE policy_hash=?",new String[]{policy})){
            if(!c.moveToFirst()||!"PLATT".equals(c.getString(0))||!"REPLAY".equals(c.getString(1))||!"ROLLING_PLATT_PRIOR_ORDINAL_EMBARGO1_VALIDATED_FUTURE".equals(c.getString(9))||!"FITTED".equals(c.getString(7))||c.getInt(2)<CalibrationRowsR27.FIT||c.getInt(3)<CalibrationRowsR27.VALIDATION||c.isNull(4)||c.isNull(5)||c.isNull(6)||!Double.isFinite(c.getDouble(4))||!Double.isFinite(c.getDouble(5))||!Double.isFinite(c.getDouble(6))||c.getDouble(6)<0||c.getDouble(6)>CertificateGateR27.MAX_ECE||c.getLong(8)<=0){m.put("state","WAIT_CALIBRATION_BINDING");return m;}
            m.put("method",c.getString(0));m.put("fitSource",c.getString(1));m.put("fitRows",c.getLong(2));m.put("validationRows",c.getLong(3));m.put("a",c.getDouble(4));m.put("b",c.getDouble(5));m.put("ece",c.getDouble(6));m.put("updatedAt",c.getLong(8));m.put("reason",c.getString(9));m.put("excludedLate",c.getLong(10));m.put("excludedGap",c.getLong(11));m.put("fitRole","H_SELECT");m.put("validationRole","FUTURE_READ_ONLY");
            if(!CalibrationVersionR24.bind(db,policy,m)){m.put("state","WAIT_CALIBRATION_VERSION");return Collections.unmodifiableMap(m);}
            m.put("state","BOUND");m.put("calibrationSha256",StatsR27.sha256(JsonR27.write(m)));return Collections.unmodifiableMap(m);
        }
    }
    public static boolean calibrationStillCommitted(SQLiteDatabase db,Map<String,Object> binding){return "BOUND".equals(binding.get("state"))&&JsonR27.write(binding).equals(JsonR27.write(calibrationBinding(db,String.valueOf(binding.get("policyHash")))));}
    private static Map<String,Object> originalRow(SQLiteDatabase db,String sql,String policy){
        Map<String,Object> row=new LinkedHashMap<>();try(Cursor q=db.rawQuery(sql,new String[]{policy})){if(!q.moveToFirst())throw new IllegalStateException("R31_R27_QUALIFICATION_ROW_MISSING");for(int i=0;i<q.getColumnCount();i++){Object value;if(q.isNull(i))value=null;else if(q.getType(i)==Cursor.FIELD_TYPE_INTEGER)value=Long.valueOf(q.getLong(i));else if(q.getType(i)==Cursor.FIELD_TYPE_FLOAT)value=Double.valueOf(q.getDouble(i));else value=q.getString(i);row.put(q.getColumnName(i),value);}}return row;
    }
    /** The certifier verifies the complete contiguous prefix. Its immutable unique keys then leave
     * only the two ends open for additional receipts belonging to this experiment. Both endpoints
     * use the existing (experiment_id,target_ordinal) primary key on every authority read. */
    public static Map<String,Object> qualificationBinding(SQLiteDatabase db,String policy){
        Map<String,Object> out=new LinkedHashMap<>();out.put("policyHash",policy);out.put("format","R34_R27_QUALIFICATION_ORIGINALS_V2");
        try{
            QualificationInboxR29.requireLegacyReceiptGuardsR31(db);
            if(!QualificationInboxR29.provenReceiptsR24(db,policy)){
                out.put("state","WAIT_ORIGINAL_RETURN_PROOF");return out;
            }
            Map<String,Object> state=originalRow(db,"SELECT global_index,alpha,target_rate,log_e_up,log_e_down,n,acts,hits,sum_u,sum_u2,last_ordinal,state,updated_at FROM r27_eprocess WHERE policy_hash=?",policy);
            Map<String,Object> calendar=originalRow(db,"SELECT first_ordinal,registered_at,origin FROM r29_qual_calendar WHERE experiment_id=?",policy);
            Map<String,Object> cursor=originalRow(db,"SELECT blocked_ordinal,blocked_reason,consumed_total,cas_retries,updated_at FROM r29_qual_cursor WHERE experiment_id=?",policy);
            if(!SequentialQualificationR27.QUALIFIED.equals(state.get("state"))||number(state,"n")!=number(cursor,"consumed_total")||!(QualificationInboxR29.BLOCK_NONE.equals(cursor.get("blocked_reason"))||QualificationInboxR29.BLOCK_NOT_DUE.equals(cursor.get("blocked_reason")))||QualificationInboxR29.hasOpenConflict(db,policy)){out.put("state","WAIT_QUALIFICATION_ORIGINALS");return out;}
            long firstOrdinal = number(calendar, "first_ordinal");
            long lastOrdinal = number(state, "last_ordinal");
            long firstReceipt = qualificationEdge(db, policy, firstOrdinal, true);
            long lastReceipt = qualificationEdge(db, policy, lastOrdinal, false);
            if (firstOrdinal < 0 || lastOrdinal < firstOrdinal || lastOrdinal - firstOrdinal + 1 != number(state, "n")
                    || firstReceipt < 1 || lastReceipt < 1) {
                out.put("state", "WAIT_QUALIFICATION_ORIGINALS");
                return out;
            }
            // NONE -> NOT_DUE merely records the already frozen next period;
            // its wall timestamp/CAS retries are not new FUTURE evidence. The
            // complete exposure state/calendar/watermark stay exact, and both
            // allowed block states plus open conflicts are checked every read.
            Map<String,Object> exposure=new LinkedHashMap<>();exposure.put("consumed_total",cursor.get("consumed_total"));exposure.put("readCondition","NONE_OR_NOT_DUE_ONLY");
            out.put("eprocess",state);out.put("calendar",calendar);out.put("cursor",exposure);out.put("firstReceiptRowid",firstReceipt);out.put("lastReceiptRowid",lastReceipt);out.put("schemaVersion",SchemaR27.liveSourceSchemaVersion(db));out.put("state","BOUND");out.put("qualificationSha256",StatsR27.sha256(JsonR27.write(out)));return Collections.unmodifiableMap(out);
        }catch(RuntimeException missing){if(missing instanceof ResearchWorkBudgetR927.Yield)throw missing;out.put("state","WAIT_QUALIFICATION_ORIGINALS");return out;}
    }
    private static long qualificationEdge(SQLiteDatabase db, String policy, long expected, boolean first) {
        String order = first ? "ASC" : "DESC";
        try (Cursor c = db.rawQuery("SELECT target_ordinal,rowid FROM r29_qual_receipt WHERE experiment_id=? ORDER BY target_ordinal "
                + order + " LIMIT 1", new String[]{policy})) {
            return c.moveToFirst() && c.getLong(0) == expected ? c.getLong(1) : -1;
        }
    }

    public static boolean qualificationStillCommitted(SQLiteDatabase db,Map<String,Object> binding){return "BOUND".equals(binding.get("state"))&&JsonR27.write(binding).equals(JsonR27.write(qualificationBinding(db,String.valueOf(binding.get("policyHash")))));}
    static long number(Map<?,?> m,String key){Object value=m.get(key);if(!(value instanceof Number))throw new IllegalStateException("R31_R27_PROOF_NUMBER");return ((Number)value).longValue();}
    static double decimal(Map<?,?> m,String key){Object value=m.get(key);if(!(value instanceof Number)||!Double.isFinite(((Number)value).doubleValue()))throw new IllegalStateException("R31_R27_PROOF_DECIMAL");return ((Number)value).doubleValue();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){if(!(value instanceof Map))throw new IllegalStateException("R31_R27_PROOF_OBJECT");return (Map<String,Object>)value;}
    static String text(Map<?,?> m,String key){Object value=m.get(key);if(!(value instanceof String))throw new IllegalStateException("R31_R27_PROOF_TEXT");return (String)value;}
    static String gateContract(){return CertificateGateR27.GATE_VERSION+"|"+CertificateGateR27.contract().get("contractHash");}
    static final class Certificate {
        final MainlineChoiceStoreR31.Choice choice;final Map<String,Object> model,calibration;final String semanticAbi;final PolicySpecR27 spec;final long issuedAt,choiceCreatedAt;
        final Asset verified;
        Certificate(MainlineChoiceStoreR31.Choice c,Asset a,long created){
            choice=c;verified=a;model=a.model;calibration=a.calibration;semanticAbi=a.abi;
            spec=a.spec;issuedAt=a.issued;choiceCreatedAt=created;
        }
    }
    /** Authenticates the current original V1 verdict and all executable state. Old
     * certificates without these bindings remain history and grant no new lane. */
    static Certificate certificate(SQLiteDatabase db,long target,long now){
        if(!"TYPED_READ".equals(MainlineChoiceStoreR31.authorityMode(db)))return null;
        MainlineChoiceStoreR31.Authorization auth=MainlineChoiceStoreR31.authorizedChoice(db,now,target);if(!auth.authorized())return null;
        MainlineChoiceStoreR31.Choice choice=MainlineChoiceStoreR31.current(db);
        if(choice==null||choice.modelStateHash==null||!choice.policyHash.matches("[0-9a-f]{64}")||!choice.policyHash.equals(choice.experimentId)||!gateContract().equals(choice.gateContract)||choice.selectionFence<0||!SchemaR27.liveSourceTriggersValid(db)||choice.sourceRevision!=SchemaR27.liveSourceRevision(db))return null;
        var a=verifiedAsset(db,choice.policyHash,choice.certificateDigest,choice.modelStateHash,choice.sourceRevision,target,now);
        if(a==null)return null;
        long created;try(Cursor q=db.rawQuery("SELECT created_at FROM r31_mainline_choice WHERE choice_id=?",new String[]{choice.choiceId})){if(!q.moveToFirst())return null;created=q.getLong(0);}
        if(!DecisionClockR24.selected(db,target,choice,created))return null;
        return new Certificate(choice,a,created);
    }
    /** Asset verification does not make a selection or convey user authority. */
    static final class Asset {
        final Map<String,Object> model,calibration,gates;final String abi;final PolicySpecR27 spec;final long issued;
        private final String published;
        private Asset(Map<String,Object> m,Map<String,Object> c,Map<String,Object> g,String a,PolicySpecR27 p,long t,String published){
            this.published=published;
            model=m;calibration=c;gates=g;abi=a;spec=p;issued=t;
        }
    }
    /** Read-only scope discovery. It cannot appoint an incumbent or create a proof. */
    public static boolean usableCertificateR24(SQLiteDatabase db,String policy,String digest,long target,long now){
        return verifiedAsset(db,policy,digest,null,SchemaR27.liveSourceRevision(db),target,now)!=null;
    }
    /** The identical V1 arithmetic for the original issue. State, consent,
     * deadlines and eligibility remain in the live reader. */
    static CertificateGateR27.Evidence originalGates(Map<String,Object> g,String digest,String policy,long revision,long issued){
        Map<String,Object> digestInput=new LinkedHashMap<>(g);digestInput.remove("inputHash");digestInput.remove("evaluatedAt");
        if(!digest.equals(StatsR27.sha256(JsonR27.write(digestInput)))||!digest.equals(g.get("inputHash"))||!CertificateGateR27.GATE_VERSION.equals(g.get("gateVersion"))||!CertificateGateR27.GATE_VERSION.equals(g.get("authority"))||!CertificateGateR27.contract().get("contractHash").equals(g.get("thresholdContractHash"))||!(g.get("failing") instanceof List)||!((List<?>)g.get("failing")).isEmpty()||number(g,"sourceRevision")!=revision||number(g,"evaluatedAt")!=issued)return null;
        Map<String,Object> ev=map(g.get("gateEvidenceR31"));CertificateGateR27.Evidence evidence=new CertificateGateR27.Evidence();
        evidence.policyHash=text(ev,"policyHash");evidence.gateVersion=text(ev,"gateVersion");evidence.sequentialState=text(ev,"sequentialState");evidence.acts=number(ev,"acts");evidence.hits=number(ev,"hits");evidence.ece=decimal(ev,"ece");evidence.worstBlock=decimal(ev,"worstBlock");evidence.maxLosingStreak=Math.toIntExact(number(ev,"maxLosingStreak"));evidence.abiEquivalent=Boolean.TRUE.equals(ev.get("abiEquivalent"));evidence.pairedLcbVsI00=decimal(ev,"pairedLcbVsI00");evidence.pairedLcbVsNull=decimal(ev,"pairedLcbVsNull");
        if(!(ev.get("logEUp") instanceof Number))return null;
        evidence.logE=decimal(ev,"logEUp");
        CertificateGateR27.Verdict verdict=CertificateGateR27.evaluate(evidence);if(!policy.equals(evidence.policyHash)||!verdict.active||evidence.hits<0||evidence.hits>evidence.acts||evidence.maxLosingStreak<0)return null;
        for(Map.Entry<String,Object> gate:verdict.gates.entrySet())if(!"gateVersion".equals(gate.getKey())&&!JsonR27.write(gate.getValue()).equals(JsonR27.write(g.get(gate.getKey()))))return null;
        return evidence;
    }
    static String originalModel(Map<String,Object> model,String binding){
        return (String)model.getOrDefault("modelHash",binding);
    }
    static Asset verifiedAsset(SQLiteDatabase db,String policy,String digest,String modelHash,long revision,long target,long now){
        if(policy==null||!policy.matches("[0-9a-f]{64}")||digest==null||!digest.matches("[0-9a-f]{64}")||
                revision<0||target<=0||now<=0)return null;
        Map<String,Object> g;long issued;String published;
        try(Cursor c=db.rawQuery("SELECT gates_json,evidence_digest,issued_at FROM r27_certificate WHERE policy_hash=? AND status='ACTIVE' AND gate_version=? AND issued_at<=? AND expires_at>? AND length(CAST(gates_json AS BLOB))<=65536",new String[]{policy,CertificateGateR27.GATE_VERSION,String.valueOf(now),String.valueOf(now)})){
            if(!c.moveToFirst()||!digest.equals(c.getString(1)))return null;published=c.getString(0);g=map(JsonR27.parse(published));issued=c.getLong(2);
        }
        CertificateGateR27.Evidence evidence=originalGates(g,digest,policy,revision,issued);
        if(evidence==null)return null;
        Map<String,Object> model=map(g.get("modelStateBindingR31")),cal=map(g.get("calibrationBindingR31"));
        if(!policy.equals(model.get("policyHash"))||modelHash!=null&&!modelHash.equals(model.get("bindingSha256"))||!MainlineModelBindingR31.stillCommitted(db,model)||!calibrationStillCommitted(db,cal)||Double.compare(evidence.ece,decimal(cal,"ece"))!=0||number(cal,"updatedAt")>issued||!policy.equals(cal.get("policyHash")))return null;
        String abi=text(g,"semanticAbi");PolicySpecR27 spec;
        try(Cursor c=db.rawQuery("SELECT spec_json,semantic_abi FROM r27_live_shadow WHERE policy_hash=? AND status IN ('ACTIVE','ACTIVE_REPAIR1')",new String[]{policy})){
            if(!c.moveToFirst()||abi.isEmpty()||!abi.equals(c.getString(1)))return null;spec=PolicySpecR27.parse(c.getString(0));if(!spec.policyHash().equals(model.get("executablePolicyHash"))||!spec.canonical().equals(model.get("policyText")))return null;
        }
        if(spec.ast.modelPositions!=0&&!SchemaDomainCoordinatorR926.matches(db,SchemaDomainCoordinatorR926.r31AtomNetPublicationContract()))return null;
        if(!SemanticReceiptR24.matches(db,policy,g.get(SemanticReceiptR24.KEY),issued))return null;
        try(Cursor c=db.rawQuery("SELECT state,last_ordinal,acts,global_index,alpha FROM r27_eprocess WHERE policy_hash=?",new String[]{policy})){
            if(!c.moveToFirst()||!SequentialQualificationR27.QUALIFIED.equals(c.getString(0))||c.getLong(1)<number(g,"qualificationPrefix")||c.getLong(2)<evidence.acts||Double.compare(c.getDouble(4),SequentialQualificationR27.alpha(c.getLong(3)))!=0)return null;
        }
        Map<String,Object> qualification=map(g.get("qualificationBindingR31"));
        if(!policy.equals(qualification.get("policyHash"))||!qualificationStillCommitted(db,qualification)||CertificateRevocationR30.blockedPolicy(db,"R27",policy))return null;
        if (!DecisionClockR24.exact(g.get(DecisionClockR24.KEY),target,qualification)
                || !(g.get("registeredFutureR34") instanceof Map) || !(g.get("throughOrdinal") instanceof Long)
                || !(g.get("qualificationPrefix") instanceof Long) || target<=0 || number(g,"throughOrdinal")!=target-1
                || CertificateGateR27.futurePrefixProblem(qualification,evidence,number(g,"throughOrdinal"),
                        number(g,"qualificationPrefix"),map(g.get("registeredFutureR34")))!=null) return null;
        if(!QualityDecisionR24.current(db,policy,g,cal,
                number(map(qualification.get("calendar")),"first_ordinal"),target-1,evidence,now))return null;
        Map<String,Object> observed=map(qualification.get("eprocess"));
        Map<String,Object> future=CertificateGateR27.futureSummary(number(observed,"n"),evidence.acts,evidence.hits);
        if(!Boolean.TRUE.equals(future.get("coveragePass"))||!Boolean.TRUE.equals(future.get("expectedPayoffPositive"))
                ||g.containsKey("registeredFutureR34")&&!JsonR27.write(future).equals(JsonR27.write(g.get("registeredFutureR34"))))return null;
        return new Asset(model,cal,g,abi,spec,issued,published);
    }
    public static final class Authority {
        public final String candidate,policy,choiceId,certificate,modelStateHash,modelHash,calibrationHash,semanticAbi,target,freezeHash,recipe,proofHash;
        public final long targetOrdinal,deadlineAt,frozenAt,sourceRevision,sourceSchema,selectionFence;public final int position,n1,n2,n3;public final double selectedHitP;private final double[] probabilities;
        final BoardActionSurfaceR24 surface;
        private final String published;
        private final long issued,acts,hits,opportunities;
        private final double ece,worst;
        Authority(Certificate c,Map<String,Object> p,String json,String hash,double[] probabilities){
            // Copy metrics only from the digest-verified original. Never mix
            // an earlier proof and a later replacement certificate.
            published=c.verified.published;issued=c.issuedAt;
            var gates=c.verified.gates;
            var ev=map(gates.get("gateEvidenceR31"));
            var qualification=map(map(gates.get("qualificationBindingR31")).get("eprocess"));
            acts=number(ev,"acts");hits=number(ev,"hits");opportunities=number(qualification,"n");
            ece=decimal(ev,"ece");worst=decimal(ev,"worstBlock");
            policy=c.choice.policyHash;candidate=PREFIX+policy;choiceId=c.choice.choiceId;certificate=c.choice.certificateDigest;modelStateHash=c.choice.modelStateHash;modelHash=originalModel(c.model,modelStateHash);calibrationHash=text(c.calibration,"calibrationSha256");semanticAbi=c.semanticAbi;target=text(p,"targetIssue");targetOrdinal=number(p,"targetOrdinal");deadlineAt=number(p,"deadlineAt");frozenAt=number(p,"frozenAt");sourceRevision=c.choice.sourceRevision;sourceSchema=number(p,"sourceSchema");selectionFence=c.choice.selectionFence;position=Math.toIntExact(number(p,"position"));n1=Math.toIntExact(number(p,"n1"));n2=Math.toIntExact(number(p,"n2"));n3=Math.toIntExact(number(p,"n3"));selectedHitP=decimal(p,"selectedHitP");freezeHash=text(p,"freezeHash");recipe=json;proofHash=hash;this.probabilities=probabilities.clone();
            surface=BoardActionSurfaceR24.read(p,c.spec,policy,targetOrdinal,target,position,this.probabilities,
                    n1,n2,n3,deadlineAt,sourceRevision,sourceSchema);
        }
        public double[] probabilities(){return probabilities.clone();}

        /** This is a publication comparison only. Consent, proof validation,
         * revocation and the final SQLite check remain separate owners. */
        public boolean stillPublished(SQLiteDatabase db){
            return samePublication(db,policy,certificate,issued,published);
        }
        static boolean samePublication(SQLiteDatabase db,String policy,String certificate,long issued,String published){
            if(issued<=0 || published==null || published.isEmpty())return false;
            try(Cursor c=db.rawQuery("SELECT gates_json,expires_at FROM r27_certificate WHERE policy_hash=?"+
                    " AND evidence_digest=? AND status='ACTIVE' AND gate_version=? AND issued_at=?"+
                    " AND length(CAST(gates_json AS BLOB))<=65536",
                    new String[]{policy,certificate,CertificateGateR27.GATE_VERSION,Long.toString(issued)})){
                if(!c.moveToFirst()||c.getType(1)!=Cursor.FIELD_TYPE_INTEGER||!published.equals(c.getString(0)))return false;
                long expires=c.getLong(1);
                if(c.moveToNext())return false;
                long now=System.currentTimeMillis();
                return issued<=now&&expires>now;
            }
        }
        public Map<String,Double> metrics(){
            Map<String,Double> m=new HashMap<>();
            m.put("ACT_N",(double)acts);m.put("FUTURE_N",(double)opportunities);
            m.put("HIT_RATE",acts>0?hits/(double)acts:Double.NaN);
            m.put("COVERAGE",opportunities>0?acts/(double)opportunities:Double.NaN);
            m.put("WILSON_LOWER",acts>0?StatsR27.wilson(hits,acts,StatsR27.Z95_ONE_SIDED)[0]:Double.NaN);
            m.put("ECE",ece);m.put("WORST_BLOCK",worst);
            return Collections.unmodifiableMap(m);
        }
    }
    /** Called after the original INSERT/model-call operations, in that same
     * transaction. A shadow may freeze without REAL authority, never vice versa. */
    public static void publishWithinFreeze(SQLiteDatabase db,long target,String expectedChoice,long sourceRevision,long sourceSchema){
        if(!db.inTransaction())throw new IllegalStateException("R31_R27_FREEZE_WRITER_REQUIRED");if(!ready(db)||expectedChoice==null)return;
        long now=System.currentTimeMillis();Certificate c=certificate(db,target,now);if(c==null||!expectedChoice.equals(c.choice.choiceId)||c.choice.sourceRevision!=sourceRevision||sourceSchema!=SchemaR27.liveSourceSchemaVersion(db))return;
        Map<String,Object> p=freeze(db,c,target,now,sourceSchema);if(p==null)return;String json=JsonR27.write(p),hash=StatsR27.sha256(json);
        db.execSQL("INSERT OR IGNORE INTO r31_mainline_freeze VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{c.choice.policyHash,target,p.get("targetIssue"),c.choice.choiceId,c.choice.certificateDigest,c.choice.modelStateHash,sourceRevision,sourceSchema,c.choice.selectionFence,json,hash,now});
    }
    static Map<String,Object> freeze(SQLiteDatabase db,Certificate c,long target,long now,long schema){
        String policy=c.choice.policyHash;Map<String,Object> p=new LinkedHashMap<>();double[] probabilities;byte[] original;long frozen,deadline;int position,n1,n2,n3;String issue;
        try(Cursor q=db.rawQuery("SELECT target_issue,position,CASE WHEN typeof(probabilities)='blob' AND length(probabilities)=80 THEN probabilities END,n1,n2,n3,act,status,frozen_at,deadline_at,hit FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",new String[]{policy,String.valueOf(target)})){
            if(!q.moveToFirst()||q.getInt(6)!=1||!"FROZEN".equals(q.getString(7))||q.getInt(10)!=-1)return null;issue=q.getString(0);position=q.getInt(1);try{
                original=ProbabilityOriginalR24.raw(q,2);
                probabilities=ProbabilityOriginalR24.decode(original,null,PitGuardR30.PROB_SUM_TOLERANCE);
            }catch(IllegalArgumentException invalid){return null;}
            n1=q.getInt(3);n2=q.getInt(4);n3=q.getInt(5);frozen=q.getLong(8);deadline=q.getLong(9);
        }
        if(!TargetIssueResolver.isValid(issue)||TargetIssueResolver.sequenceOrdinalSU1(issue)!=target||!BoardOriginalR24.bindChoice(db,c.spec,policy,target,position,c.choice.sourceRevision,schema,p)||probabilities.length!=10||!DecisionGateEngine.b12K3(n1,n2,n3)||frozen<=0||frozen>deadline-LiveShadowsR27.FREEZE_MARGIN_MS||now>=deadline||c.issuedAt>frozen||c.choiceCreatedAt>frozen||number(c.calibration,"updatedAt")>frozen)return null;
        if(c.model.containsKey("publicationId")&&(number(c.model,"publishedAt")>frozen||number(c.model,"modelAvailableAt")>frozen||number(c.model,"trainedThroughOrdinal")>=target))return null;
        String base=TargetIssueResolver.fromSequenceOrdinalSU1(target-1);if(!TargetIssueResolver.exact(base,issue).valid||!LiveShadowsR27.sameDrawHead(db,base,deadline))return null;
        try(Cursor draw=db.rawQuery("SELECT 1 FROM draws WHERE issue=?",new String[]{issue})){if(draw.moveToFirst())return null;}
        if(c.spec.ast.modelPositions!=0){
            String modelHash=text(c.model,"modelHash");int count=0;
            try(Cursor q=db.rawQuery("SELECT position,model_hash,status FROM r30_model_call WHERE policy_hash=? AND target_ordinal=? AND status='MATCHED' LIMIT 11",new String[]{policy,String.valueOf(target)})){
                while(q.moveToNext()){int pos=q.getInt(0);if(pos<1||pos>10||(c.spec.ast.modelPositions&(1<<(pos-1)))==0||!modelHash.equals(q.getString(1)))return null;count|=1<<(pos-1);}
            }
            if(count!=c.spec.ast.modelPositions)return null;
        }
        double raw=probabilities[n1-1]+probabilities[n2-1]+probabilities[n3-1];double selected=CalibrationRowsR27.sigmoid(decimal(c.calibration,"a")*raw+decimal(c.calibration,"b"));if(!Double.isFinite(selected)||selected<=0||selected>=1)return null;
        p.put("format",FORMAT);p.put("policyHash",policy);p.put("choiceId",c.choice.choiceId);p.put("certificateDigest",c.choice.certificateDigest);p.put("certificateIssuedAt",c.issuedAt);p.put("choiceCreatedAt",c.choiceCreatedAt);p.put("modelStateHash",c.choice.modelStateHash);p.put("sourceRevision",c.choice.sourceRevision);p.put("sourceSchema",schema);p.put("selectionFence",c.choice.selectionFence);p.put("gateContract",c.choice.gateContract);p.put("semanticAbi",c.semanticAbi);p.put("selectorHash",SELECTOR);p.put("calibrationHash",c.calibration.get("calibrationSha256"));p.put("targetOrdinal",target);p.put("targetIssue",issue);p.put("baseIssue",base);p.put("position",(long)position);p.put("n1",(long)n1);p.put("n2",(long)n2);p.put("n3",(long)n3);p.put("probabilityHash",StatsR27.sha256(original));p.put("frozenAt",frozen);p.put("deadlineAt",deadline);p.put("selectedHitP",selected);p.put("readout","ORIGINAL_FROZEN_TARGET_POSITION_PROBABILITIES_OTHERS_UNIFORM");p.put("calibrationFormula","R27_SIGMOID_CLAMP30_A_TIMES_RAW_K3_SUM_PLUS_B");p.put("freezeHash",StatsR27.sha256(JsonR27.write(p)));return p;
    }
    /** Pure read, bounded to one typed choice/certificate/freeze and <=10 calls. */
    public static Authority read(SQLiteDatabase db,long target,long now){
        try{
            if(!ready(db))return null;Certificate c=certificate(db,target,now);if(c==null)return null;Map<String,Object> p;String json,hash;
            try(Cursor q=db.rawQuery("SELECT proof_json,proof_hash FROM r31_mainline_freeze WHERE policy_hash=? AND target_ordinal=? AND choice_id=? AND certificate_digest=? AND model_state_hash=? AND source_revision=? AND selection_fence=? AND length(CAST(proof_json AS BLOB))<=16384",new String[]{c.choice.policyHash,String.valueOf(target),c.choice.choiceId,c.choice.certificateDigest,c.choice.modelStateHash,String.valueOf(c.choice.sourceRevision),String.valueOf(c.choice.selectionFence)})){
                if(!q.moveToFirst())return null;json=q.getString(0);hash=q.getString(1);if(!hash.equals(StatsR27.sha256(json)))return null;p=map(JsonR27.parse(json));
            }
            long schema=SchemaR27.liveSourceSchemaVersion(db);if(schema!=number(p,"sourceSchema"))return null;Map<String,Object> actual=freeze(db,c,target,now,schema);if(actual==null||!json.equals(JsonR27.write(actual)))return null;
            var live=FreezeReturnR24.one(db,c.choice.policyHash,target);
            if(live==null||!live.calendar||live.predraw()!=null||live.end.wall>now||live.verdict!=null)return null;
            double[] probabilities;try(Cursor q=db.rawQuery("SELECT CASE WHEN typeof(probabilities)='blob' AND length(probabilities)=80 THEN probabilities END FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",new String[]{c.choice.policyHash,String.valueOf(target)})){if(!q.moveToFirst())return null;probabilities=ProbabilityOriginalR24.read(q,0,text(p,"probabilityHash"));}
            MainlineChoiceStoreR31.Choice finalChoice=MainlineChoiceStoreR31.effectiveChoice(db,System.currentTimeMillis());
            if(finalChoice==null||!c.choice.choiceId.equals(finalChoice.choiceId)||c.choice.sourceRevision!=SchemaR27.liveSourceRevision(db)||schema!=SchemaR27.liveSourceSchemaVersion(db))return null;
            return new Authority(c,p,json,hash,probabilities);
        }catch(RuntimeException unavailable){if(unavailable instanceof ResearchWorkBudgetR927.Yield)throw unavailable;return null;}
    }
    private static boolean uncontested(DbStore store,String target){
        if(!RealConsentR24.enabled(store.readable(),RealConsentR24.Route.R31_R27)
                ||store.hasDrawIssue(target)||store.getTradeByTargetIssue(target)!=null)return false;
        try(Cursor q=store.readable().rawQuery("SELECT 1 FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+
                " WHERE target_issue=? AND decision_action IN ('BET','REAL','REAL_TRADE') LIMIT 1",new String[]{target})){
            return !q.moveToFirst();
        }
    }
    /** Take one fresh, complete proof per check, with permission and
     * non-duplication checked across the read. No proof passes between
     * attempts and the transaction still independently reads all originals. */
    static Authority authorizedRead(DbStore store,String target){
        if(store==null||!TargetIssueResolver.isValid(target)||!uncontested(store,target))return null;
        Authority a=read(store.readable(),TargetIssueResolver.sequenceOrdinalSU1(target),System.currentTimeMillis());
        return a!=null&&target.equals(a.target)&&System.currentTimeMillis()<a.deadlineAt
                &&uncontested(store,target)?a:null;
    }
    public static boolean allows(DbStore store,Authority proof,String target,long deadline){
        if(proof==null||!proof.target.equals(target)||proof.deadlineAt!=deadline)return false;
        Authority actual=authorizedRead(store,target);
        return actual!=null&&proof.proofHash.equals(actual.proofHash)&&proof.choiceId.equals(actual.choiceId);
    }
}
