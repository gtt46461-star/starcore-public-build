package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import static com.ethk3.novaonepro.OriginBodyR24.*;

/** DC03/OW04. The transaction references an immutable issuer version and
 * preserves the per-target inputs before any training or rotation can change them.
 * This code does not select, authorize, settle or issue a certificate. */
final class ExactOriginR24 {
    static final String TABLE="research_exact_origin_r24";
    static final String COLUMNS="target_issue,trade_id,version_id,grant_id,generation,proof_hash,record_hash,owner_hash,"+
            "committed_at,body_hash,encoding,raw_bytes,original,seal";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"(target_issue TEXT PRIMARY KEY NOT NULL,"+
            "trade_id INTEGER NOT NULL UNIQUE CHECK(trade_id>0),version_id TEXT NOT NULL,grant_id TEXT NOT NULL,"+
            "generation INTEGER NOT NULL CHECK(generation>0),proof_hash TEXT NOT NULL,record_hash TEXT NOT NULL,"+
            "owner_hash TEXT NOT NULL,committed_at INTEGER NOT NULL,body_hash TEXT NOT NULL,encoding TEXT NOT NULL,"+
            "raw_bytes INTEGER NOT NULL,original BLOB NOT NULL,seal TEXT NOT NULL,"+
            "CHECK(raw_bytes BETWEEN 1 AND "+MAX_RAW+" AND typeof(original)='blob' AND length(original) BETWEEN 1 AND "+MAX_STORED+"))";
    static void ensure(SQLiteDatabase db){
        db.execSQL(DDL);
        db.execSQL("CREATE INDEX IF NOT EXISTS ix_exact_origin_version_r24 ON "+TABLE+"(version_id)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_origin_no_edit BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'R24_ORIGIN_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_origin_no_replace BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE target_issue=NEW.target_issue OR trade_id=NEW.trade_id)"+
                " BEGIN SELECT RAISE(ABORT,'R24_ORIGIN_CONFLICT'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_issued_origin_held BEFORE DELETE ON "+CertificateOriginR24.TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE version_id=OLD.version_id)"+
                " BEGIN SELECT RAISE(ABORT,'R24_CERTIFICATE_REFERENCED'); END");
    }
    static final class Prepared {
        final String version,grant,proof,target,owner;
        final long generation;
        final OriginBodyR24 body;
        Prepared(String version,String target,String proof,String owner,Map<String,Object> consent,Map<String,Object> fields){
            this.version=version;this.target=target;this.proof=proof;this.owner=owner;
            grant=string(consent,"grant_id");generation=number(consent,"generation");
            fields.put("version",version);fields.put("consent",consent);
            body=new OriginBodyR24(fields);
        }
    }
    static final String LOOKUP="SELECT version_id,issued_at FROM "+CertificateOriginR24.TABLE+
            " WHERE protocol=? AND certificate_hash=? AND candidate_id=? AND model_hash=? AND issued_at<=?"+
            " AND (expires_at=0 OR expires_at>?) ORDER BY issued_at DESC LIMIT 2";
    static String version(SQLiteDatabase db,CertifiedPredictionR974.Proof p,long at){
        RealConsentR24.Route lane=RealConsentR24.route(p.candidate);
        if(lane==null)return "";
        long issued=lane==RealConsentR24.Route.R31_R27?
                number(map(JsonR27.parse(p.recipe)),"certificateIssuedAt"):0;
        try(Cursor c=db.rawQuery(LOOKUP,new String[]{lane.name(),p.certificate,p.candidate,p.modelHash,
                Long.toString(at),Long.toString(at)})){
            if(!c.moveToFirst()||issued!=0&&c.getLong(1)!=issued)return "";
            String key=c.getString(0);
            return c.moveToNext()?"":key;
        }
    }
    static boolean indexed(SQLiteDatabase db,CertifiedPredictionR974.Proof p,long at){
        try{return !version(db,p,at).isEmpty();}
        catch(ResearchWorkBudgetR927.Yield yield){throw yield;}
        catch(RuntimeException unavailable){return false;}
    }
    static final String CONSENT="SELECT a.*,s.state_value AS event_value,s.updated_at AS event_time"+
            " FROM "+RealConsentR24.TABLE+" a JOIN app_state s ON s.state_key=?||a.grant_id WHERE a.target_issue=?";
    static Map<String,Object> consent(SQLiteDatabase db,String target){
        return one(db,CONSENT,RealConsentR24.EVENT,target);
    }
    static Map<String,Object> facts(SQLiteDatabase db,CertifiedPredictionR974.Proof p){
        Map<String,Object> facts=new TreeMap<>();
        var route=Objects.requireNonNull(RealConsentR24.route(p.candidate));
        long seq=TargetIssueResolver.sequenceOrdinalSU1(p.target);
        switch(route){
            case SU1:
                facts.put("head",one(db,"SELECT * FROM su1_mainline_head_event ORDER BY generation DESC LIMIT 1"));
                facts.put("preflight",one(db,"SELECT * FROM su1_preflight_r24 WHERE target_issue=?",p.target));
                facts.put("prediction",one(db,"SELECT d.*,s.source_version_hash FROM su1_prediction d"+
                        " JOIN su1_snapshot s ON s.snapshot_hash=d.snapshot_hash JOIN su1_preflight_r24 a"+
                        " ON a.prediction_id=d.prediction_id AND a.target_issue=d.target_issue WHERE a.target_issue=?",p.target));
                StrategyOriginR24.freeze(db,facts);
                break;
            case SU2:
                facts.put("choice",one(db,"SELECT * FROM su2_mainline_choice WHERE from_sequence<=? ORDER BY from_sequence DESC LIMIT 1",Long.toString(seq)));
                facts.put("forecast",LeagueOriginR24.freeze(db,p.candidate.substring(CertificateSU2.PREFIX.length()),p.target,
                        string(map(JsonR27.parse(p.recipe)),"original")));
                break;
            case R31_R27:
                facts.put("opening",one(db,"SELECT * FROM "+SelectionReceiptR24.TABLE+" WHERE target_issue=?",p.target));
                facts.put("choice",one(db,"SELECT * FROM r31_mainline_choice WHERE status='ACTIVE' AND choice_id=?",
                        string(map(JsonR27.parse(p.recipe)),"choiceId")));
                facts.put("forecast",one(db,"SELECT f.target_issue,f.position,hex(f.probabilities) AS original,f.n1,f.n2,f.n3,"+
                        "f.frozen_at,f.deadline_at,m.created_at FROM r27_live_frozen f JOIN r31_mainline_freeze m"+
                        " ON m.policy_hash=f.policy_hash AND m.target_ordinal=f.target_ordinal AND m.target_issue=f.target_issue"+
                        " WHERE f.policy_hash=? AND f.target_ordinal=? AND f.act=1 AND typeof(f.probabilities)='blob'"+
                        " AND length(f.probabilities)=80 AND m.proof_json=? AND m.proof_hash=?",p.structure,Long.toString(seq),p.recipe,p.evidence));
                break;
            case R958:
                // The complete frozen execution recipe is stored once in the body.
                // Never substitute a later current model for it.
                facts.put("sourceTree",SourceManifestR815.SOURCE_TREE_SHA256);
                break;
            default:throw new IllegalStateException("R24_ORIGIN_PROTOCOL");
        }
        return facts;
    }
    /** This runs before taking the writer; the owner rechecks the eligibility
     * and consent at commit. The archived model payload is never read here. */
    static Prepared prepare(SQLiteDatabase db,V51RuntimeResult result){
        if(!V51OwnerReceiptR24.applies(result))return null;
        var p=result.contract.certifiedPrediction;
        if(RealConsentR24.route(p.candidate)==RealConsentR24.Route.R958&&
                !OriginalRankR24.matches(p,result.selected.action,!db.inTransaction()))
            throw new IllegalStateException("R958_RANK_NOT_VERIFIED");
        // A coordinator replay must reach its existing complete readback even
        // after settlement or rotation. A first write still requires inputs.
        try(Cursor prior=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE target_issue=?",new String[]{p.target})){
            if(prior.moveToFirst())return null;
        }
        String raw=result.authorized.authorizationHash;
        String version=version(db,p,V51AuthorizationCore.authorizationTime(raw));
        if(version.isEmpty())throw new IllegalStateException("R24_CERTIFICATE_VERSION_MISSING");
        Map<String,Object> m=new TreeMap<>();
        m.put("format","R24_EXACT_V1");m.put("canonicalAuth",V51OwnerReceiptR24.CODEC);
        m.put("target",p.target);m.put("base",p.base);m.put("bundle",p.bundle);
        m.put("history",p.history);m.put("proof",p.hash);m.put("candidate",p.candidate);m.put("certificate",p.certificate);
        m.put("model",p.modelHash);m.put("structure",p.structure);m.put("evidence",p.evidence);m.put("recipe",p.recipe);
        m.put("action",p.actionHash);m.put("captured",p.capturedAt);m.put("deadline",p.deadlineAt);m.put("mono",p.deadlineMono);
        m.put("probability",Double.toHexString(p.selectedHitP));m.put("calibration",p.calibrationHash);
        m.put("selector",p.selectionHash);m.put("scope",p.scopePolicyHash);
        m.put("authorization",raw);m.put("build",V51BuildManifest.fingerprint());m.put("registry",V51FieldOwnerRegistry.fingerprint());
        m.put("artifact",V51ArtifactBundleManifest.BUNDLE_HASH);m.put("compiled",result.contract.checksum);
        m.put("decision",result.authorized.decisionId);m.put("contract",result.selected.contractHash);
        var x=result.selected.action;
        m.put("raw",Double.toHexString(x.rawActionP));m.put("position",x.position);m.put("n1",x.n1);m.put("n2",x.n2);m.put("n3",x.n3);
        m.put("facts",facts(db,p));
        return new Prepared(version,p.target,p.hash,HashingSU1.text(raw),consent(db,p.target),m);
    }

    static String seal(String target,long trade,String version,String grant,long generation,String proof,
                       String record,String owner,long committed,String digest){
        return HashingSU1.fields("R24_REAL_BOUND_V1",target,Long.toString(trade),version,grant,Long.toString(generation),
                proof,record,owner,Long.toString(committed),digest);
    }
    static final String INSERT="INSERT INTO "+TABLE+"("+COLUMNS+") SELECT ?,?,?,?,?,?,?,?,?,?,?,?,?,?"+
                " FROM "+CertificateOriginR24.TABLE+" v JOIN "+RealConsentR24.TABLE+" a"+
                " ON a.target_issue=? AND a.candidate_id=v.candidate_id AND a.certificate_hash=v.certificate_hash"+
                " AND a.lane=v.protocol AND a.grant_id=? AND a.generation=? AND a.decision=?"+
                " JOIN r974_exact_real_receipt e ON e.target_issue=a.target_issue AND e.candidate_id=a.candidate_id"+
                " AND e.certificate_hash=v.certificate_hash AND e.model_hash=v.model_hash AND e.trade_id=?"+
                " AND e.proof_hash=? AND e.committed_at=?"+
                " WHERE v.version_id=? AND v.candidate_id=? AND v.certificate_hash=? AND v.model_hash=?"+
                " AND v.issued_at<=? AND (v.expires_at=0 OR v.expires_at>?)";
    static void bind(SQLiteDatabase db,Prepared original,V51OwnerReceiptR24 owner,String record,long committed){
        var p=owner.proof;
        if(!db.inTransaction()||original==null||!original.target.equals(p.target)||!original.proof.equals(p.hash)
                ||!original.owner.equals(owner.digest.hex)||committed<=0||committed>=p.deadlineAt)
            throw new IllegalStateException("R24_ORIGINAL_SCOPE");
        String seal=seal(p.target,owner.trade,original.version,original.grant,original.generation,p.hash,
                record,owner.digest.hex,committed,original.body.digest);
        // Exactly one append. A retry never repairs a half-written legacy receipt.
        db.execSQL(INSERT,
                new Object[]{p.target,owner.trade,original.version,original.grant,original.generation,p.hash,record,
                        owner.digest.hex,committed,original.body.digest,CODEC,original.body.length,original.body.bytes,seal,
                        p.target,original.grant,original.generation,RealConsentR24.ALLOW,owner.trade,p.hash,committed,
                        original.version,p.candidate,p.certificate,
                        p.modelHash,committed,committed});
        if(!linked(db,owner,record,seal))throw new IllegalStateException("R24_ORIGINAL_READBACK");
    }
    static boolean linked(SQLiteDatabase db,V51OwnerReceiptR24 owner,String record,String expected){
        var p=owner.proof;
        String sql="SELECT x.version_id,x.grant_id,x.generation,x.committed_at,x.body_hash,x.seal"+
                " FROM "+TABLE+" x JOIN "+CertificateOriginR24.TABLE+" v ON v.version_id=x.version_id"+
                " JOIN "+RealConsentR24.TABLE+" a ON a.target_issue=x.target_issue AND a.grant_id=x.grant_id"+
                " AND a.generation=x.generation AND a.lane=v.protocol AND a.candidate_id=v.candidate_id"+
                " AND a.certificate_hash=v.certificate_hash AND a.decision=?"+
                " JOIN r974_exact_real_receipt e ON e.target_issue=x.target_issue AND e.trade_id=x.trade_id"+
                " AND e.committed_at=x.committed_at AND e.proof_hash=x.proof_hash"+
                " WHERE x.target_issue=? AND x.trade_id=? AND x.proof_hash=? AND x.record_hash=? AND x.owner_hash=?"+
                " AND v.candidate_id=? AND v.certificate_hash=? AND v.model_hash=?";
        try(Cursor c=db.rawQuery(sql,new String[]{RealConsentR24.ALLOW,p.target,Long.toString(owner.trade),
                p.hash,record,owner.digest.hex,p.candidate,p.certificate,p.modelHash})){
            if(!c.moveToFirst())return false;
            String hash=seal(p.target,owner.trade,c.getString(0),c.getString(1),c.getLong(2),p.hash,record,
                    owner.digest.hex,c.getLong(3),c.getString(4));
            return hash.equals(c.getString(5))&&(expected==null||hash.equals(expected))&&!c.moveToNext();
        }
    }
    private ExactOriginR24(){}
}
