package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import static com.ethk3.novaonepro.OriginBodyR24.*;

/** DC03. This book stores evidence, never authority. The version includes the issue
 * instant: renewing the same R27 evidence digest creates a different version. */
public final class CertificateOriginR24 {
    public static final String TABLE="research_certificate_origin_r24";
    static final String COLUMNS="version_id,protocol,certificate_hash,issued_at,expires_at,candidate_id,model_hash,encoding,raw_bytes,original";
    public static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+
            "(version_id TEXT PRIMARY KEY NOT NULL,protocol TEXT NOT NULL,certificate_hash TEXT NOT NULL,"+
            "issued_at INTEGER NOT NULL,expires_at INTEGER NOT NULL,candidate_id TEXT NOT NULL,model_hash TEXT NOT NULL,"+
            "encoding TEXT NOT NULL,raw_bytes INTEGER NOT NULL,original BLOB NOT NULL,"+
            "UNIQUE(protocol,certificate_hash,issued_at),CHECK(issued_at>0 AND (expires_at=0 OR expires_at>issued_at)),"+
            "CHECK(length(version_id)=64 AND length(certificate_hash)=64 AND length(model_hash)=64),"+
            "CHECK(raw_bytes BETWEEN 1 AND "+MAX_RAW+" AND typeof(original)='blob' AND length(original) BETWEEN 1 AND "+MAX_STORED+"))";
    public static final String LOCK="CREATE TRIGGER IF NOT EXISTS r24_certificate_no_rewrite BEFORE UPDATE ON "+TABLE+
            " BEGIN SELECT RAISE(ABORT,'R24_CERTIFICATE_IMMUTABLE'); END";
    public static final String UNIQUE="CREATE TRIGGER IF NOT EXISTS r24_certificate_no_replace BEFORE INSERT ON "+TABLE+
            " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE (protocol=NEW.protocol AND certificate_hash=NEW.certificate_hash AND issued_at=NEW.issued_at AND version_id<>NEW.version_id)"+
            " OR (version_id=NEW.version_id AND (protocol<>NEW.protocol OR certificate_hash<>NEW.certificate_hash OR issued_at<>NEW.issued_at OR"+
            " expires_at<>NEW.expires_at OR candidate_id<>NEW.candidate_id OR model_hash<>NEW.model_hash OR encoding<>NEW.encoding OR raw_bytes<>NEW.raw_bytes OR original<>NEW.original)))"+
            " BEGIN SELECT RAISE(ABORT,'R24_CERTIFICATE_CONFLICT'); END";
    static void ensure(SQLiteDatabase db){db.execSQL(DDL);db.execSQL(LOCK);db.execSQL(UNIQUE);}
    private static final String INSERT="INSERT OR IGNORE INTO "+TABLE+"("+COLUMNS+") SELECT ?,?,?,?,?,?,?,?,?,?";
    private static Object[] encoded(RealConsentR24.Route route,String cert,long start,long end,String candidate,
                                    String model,Map<String,Object> content){
        if(route==null||route!=RealConsentR24.route(candidate)||!cert.matches("[0-9a-f]{64}")||!model.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("R24_CERTIFICATE_IDENTITY");
        content.put("format","R24_CERTIFICATE_V1");content.put("protocol",route.name());
        content.put("certificate",cert);content.put("issued",start);content.put("expires",end);
        content.put("candidate",candidate);content.put("model",model);
        OriginBodyR24 body=new OriginBodyR24(content);
        return new Object[]{body.digest,route.name(),cert,start,end,candidate,model,CODEC,body.length,body.bytes};
    }
    /** Prepared in the same batch as the live certificate, outside the writer.
     * Only the issuance which actually won the conditional insert can be recorded. */
    public static void r27(ResearchWriteQueueR27.Batch batch,String policy,String cert,long start,long end,
                           String model,String gates,String gateVersion){
        Map<String,Object> body=new TreeMap<>();body.put("policy",policy);body.put("gates",gates);body.put("gateVersion",gateVersion);
        Object[] args=encoded(RealConsentR24.Route.R31_R27,cert,start,end,MainlineFreezeProofR31.PREFIX+policy,model,body);
        Object[] all=Arrays.copyOf(args,args.length+6);
        System.arraycopy(new Object[]{policy,cert,start,end,gateVersion,gates},0,all,args.length,6);
        batch.add(INSERT+" FROM r27_certificate WHERE status='ACTIVE' AND policy_hash=? AND evidence_digest=? AND issued_at=? AND expires_at=? AND gate_version=? AND gates_json=?",all);
    }
    /** A filtered, editable table row is insufficient. Read the exact immutable issuer
     * version and compare every typed certificate field, including calibration. */
    public static Map<String,Object> currentLeague(SQLiteDatabase db,Cursor current){
        Map<String,Object> facts=row(current);
        String id=string(facts,"certificate_id");
        try(Cursor c=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+
                " WHERE protocol='SU2' AND certificate_hash=? AND issued_at=?",
                new String[]{id,Long.toString(number(facts,"issued_at"))})){
            if(!c.moveToFirst())return null;
            var issued=decode(c);
            if(c.moveToNext()||!string(facts,"program_hash").equals(issued.get("model"))
                    ||!(CertificateSU2.PREFIX+string(facts,"genome_key")).equals(issued.get("candidate"))
                    ||!JsonR27.write(facts).equals(JsonR27.write(map(issued.get("record")))))return null;
            return facts;
        }
    }

    public static void su2(SQLiteDatabase db,String id){
        Map<String,Object> cert=one(db,"SELECT c.*,p.protocol,p.paired_lower,p.evidence_digest,g.canonical_text"+
                " FROM su2_certificate c JOIN r26_certificate_protocol p ON p.certificate_id=c.certificate_id"+
                " JOIN su2_model_genome g ON g.genome_key=c.genome_key WHERE c.certificate_id=?",id);
        Map<String,Object> body=new TreeMap<>();body.put("record",cert);
        db.execSQL(INSERT,encoded(RealConsentR24.Route.SU2,id,number(cert,"issued_at"),number(cert,"expires_at"),
                CertificateSU2.PREFIX+string(cert,"genome_key"),string(cert,"program_hash"),body));
    }
    public static void su1(SQLiteDatabase db,String id){
        Map<String,Object> cert=one(db,"SELECT c.*,r.kernel_hash,r.quality_hash,r.family_root_hash,r.descriptor_hash,"+
                "v.program_hash,v.artifact_hash,v.selector_hash,v.calibration_hash,v.action_contract_hash,p.canonical_text,p.coverage"+
                " FROM su1_certificate c JOIN su1_certificate_runtime r ON r.certificate_id=c.certificate_id"+
                " JOIN su1_strategy_version v ON v.strategy_id=c.strategy_id JOIN su1_runtime_program p ON p.strategy_id=v.strategy_id"+
                " WHERE c.certificate_id=?",id);
        String model=string(cert,"artifact_hash");
        Map<String,Object> body=new TreeMap<>();body.put("record",cert);
        Map<String,Object> artifact=one(db,"SELECT * FROM su1_model_artifact WHERE artifact_hash=?",model);
        body.put("artifact",artifact);
        body.put("weights",CampaignStateSU1.localBlob(db,string(artifact,"weights_hash")));
        body.put("quality",CampaignStateSU1.localBlob(db,string(cert,"quality_hash")));
        body.put("calibration",CampaignStateSU1.localBlob(db,string(cert,"calibration_hash")));
        for(String key:new String[]{"evidence_hash","baseline_evidence_hash"})
            body.put(key,one(db,"SELECT e.*,c.family_alpha,c.global_claim_ordinal AS claim_index FROM su1_evidence_look e"+
                    " JOIN su1_eval_cohort c ON c.cohort_id=e.cohort_id WHERE e.evidence_hash=?",string(cert,key)));
        body.put("controls",rows(db,2,"SELECT m.model_kind,min(e.evidence_hash) AS evidence_hash FROM su1_eval_cohort c"+
                " JOIN su1_evidence_look e ON e.cohort_id=c.cohort_id JOIN su1_strategy_version v ON v.strategy_id=c.strategy_id"+
                " JOIN su1_model_artifact m ON m.artifact_hash=v.artifact_hash JOIN su1_eval_cohort x ON x.cohort_id=(SELECT cohort_id FROM su1_evidence_look WHERE evidence_hash=?)"+
                " WHERE c.first_issue=x.first_issue AND c.planned_opportunities=x.planned_opportunities AND c.family_root_hash=?"+
                " AND c.claim_kind='NULL_CONTROL' AND e.result_state='FAIL' AND e.coverage>=0.95 AND m.model_kind IN('NULL_BASELINE','SU1_SHUFFLED_LABEL_CONTROL')"+
                " GROUP BY m.model_kind ORDER BY m.model_kind",string(cert,"baseline_evidence_hash"),string(cert,"family_root_hash")));
        db.execSQL(INSERT,encoded(RealConsentR24.Route.SU1,id,number(cert,"issued_at"),number(cert,"expires_at"),
                CertificateSU1.PREFIX+string(cert,"strategy_id"),model,body));
    }
    static void r958(SQLiteDatabase db,String id){
        Map<String,Object> cert=one(db,"SELECT c.*,h.canonical FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE+
                " c JOIN "+ResearchPlatformStoreR929.TABLE_CERT_HISTORY+" h ON h.certificate_hash=c.certificate_hash"+
                " AND h.candidate_key=c.candidate_key AND h.evidence_hash=c.evidence_hash AND h.issued_at=c.issued_at WHERE c.certificate_hash=?",id);
        cert.remove("updated_at");
        String candidate=string(cert,"candidate_id");
        Map<String,Object> body=new TreeMap<>();body.put("record",cert);
        body.put("gates",rows(db,64,"SELECT * FROM "+ResearchPlatformStoreR929.TABLE_CERT_GATE+
                " WHERE certificate_hash=? ORDER BY gate_id",id));
        body.put("lifetime",rows(db,1,"SELECT lifetime_id,identity_json,identity_hash,policy_hash,registration_json,candidate_key"+
                " FROM "+ResearchGatePlanR967.CP4_LIFETIME+" WHERE lifetime_id=(SELECT source_hash FROM "+
                ResearchPlatformStoreR929.TABLE_CERT_GATE+" WHERE certificate_hash=? AND gate_id='CP4_LIFETIME')",id));
        body.put("frozen",one(db,"SELECT candidate_id,learner_id,ast,model_payload,structural_hash,model_hash,trained_until_issue,created_issue,"+
                "run_hash,rule_hash,integrity_epoch,update_endpoint,created_at,source_artifact FROM "+ResearchEvaluationRunR967.ALL+" WHERE candidate_id=?",candidate));
        body.put("calibration",one(db,"SELECT * FROM "+CandidateCalibrationR932.MODEL+" WHERE model_hash=?",string(cert,"calibration_hash")));
        body.put("quality",rows(db,1,"SELECT * FROM "+CandidateCalibrationR932.QUALITY_CP12+" WHERE study_hash=?",
                string(map(body.get("calibration")),"study_hash")));
        db.execSQL(INSERT,encoded(RealConsentR24.Route.R958,id,number(cert,"issued_at"),0,candidate,string(cert,"model_hash"),body));
    }
    static Map<String,Object> decode(Cursor c){
        Map<String,Object> body=read(c.getString(0),c.getString(7),c.getInt(8),c.getBlob(9));
        if(!"R24_CERTIFICATE_V1".equals(body.get("format"))||!c.getString(1).equals(body.get("protocol"))
                ||!c.getString(2).equals(body.get("certificate"))||c.getLong(3)!=number(body,"issued")||c.getLong(4)!=number(body,"expires")
                ||!c.getString(5).equals(body.get("candidate"))||!c.getString(6).equals(body.get("model"))
                ||RealConsentR24.route(c.getString(5))!=RealConsentR24.Route.valueOf(c.getString(1)))
            throw new IllegalArgumentException("R24_CERTIFICATE_REBIND");
        return body;
    }
    private CertificateOriginR24(){}
}
