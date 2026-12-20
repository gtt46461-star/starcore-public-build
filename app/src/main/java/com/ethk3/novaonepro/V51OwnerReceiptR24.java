package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import java.nio.charset.StandardCharsets;

/** AD02. The only constructor is reached after the original signature and all
 * canonical rows have been checked. A digest is never accepted as a credential. */
public final class V51OwnerReceiptR24 {
    public static final String CODEC="V51AUTH_FULL_UTF8_SHA256_V1";
    public static final class Digest {
        public final String hex;
        private Digest(Raw raw){hex=HashingSU1.bytes(raw.text.getBytes(StandardCharsets.UTF_8));}
    }
    static final class Raw {
        final String text;
        Raw(String text){
            if(!V51AuthorizationCore.isBetEnvelope(text))throw new IllegalArgumentException("SU1_EXPECTED_OWNER_ORIGINAL");
            this.text=text;
        }
        Digest digest(){return new Digest(this);}
    }

    public final long trade;
    final long committed;
    public final CertifiedPredictionR974.Proof proof;
    public final V51Models.PositionAction action;
    public final Digest digest;
    private V51OwnerReceiptR24(long id,V51RuntimeResult result,Raw raw,long at){
        committed=at;
        trade=id;proof=result.contract.certifiedPrediction;action=result.selected.action;digest=raw.digest();
    }

    // The observation can be inserted after the trade on the first commit. This
    // point check belongs after both, but before the canonical writer returns.
    static final String READ="SELECT e.trade_id,e.candidate_id,e.model_hash,e.certificate_hash,e.proof_hash,"+
            "e.recipe_hash,e.action_hash,e.authorization_hash,e.committed_at,t.position,t.n1,t.n2,t.n3,t.final_p,"+
            "a.decision_id,a.contract_hash,a.artifact_bundle_hash,f.calibration_hash,f.selection_hash,"+
            "f.scope_policy_hash,f.captured_at,f.committed_at,o.record_hash,o.history_hash,o.base_issue "+
            "FROM r974_exact_real_receipt e JOIN "+DbHelper.TABLE_TRADES+" t "+
            "ON t._id=e.trade_id AND t.target_issue=e.target_issue AND t.action='BET' AND t.stat_scope='REAL_TRADE' "+
            "AND t.authorization_id=e.authorization_hash AND t.authorization_probability=t.final_p "+
            "AND t.source_type='REALTIME' AND t.is_realtime_real=1 "+
            "JOIN research_exact_probability_f05 f ON f.target_issue=e.target_issue AND f.trade_id=t._id "+
            "AND f.game_code=? AND f.authorization_hash=e.authorization_hash AND f.candidate_id=e.candidate_id "+
            "AND f.certificate_hash=e.certificate_hash AND f.model_hash=e.model_hash AND f.selected_hit_p=t.final_p "+
            "AND f.action_hash=e.action_hash AND f.proof_hash=e.proof_hash "+
            "JOIN "+V51Repository.SELECTED+" s ON s.target_issue=f.target_issue AND s.game_code=f.game_code "+
            "AND s.authorization_hash=e.authorization_hash AND s.decision_action='BET' AND s.reject_code='NONE' "+
            "AND s.position=t.position AND s.n1=t.n1 AND s.n2=t.n2 AND s.n3=t.n3 AND s.selected_hit_p=t.final_p "+
            "JOIN "+V51Repository.AUTH+" a ON a.decision_id=s.decision_id AND a.target_issue=s.target_issue "+
            "AND a.authorization_hash=s.authorization_hash AND a.contract_hash=s.contract_hash AND a.game_code=s.game_code "+
            "AND a.bundle_hash=s.bundle_hash AND a.record_hash=s.record_hash AND a.created_at=f.committed_at "+
            "JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=s.target_issue AND o.game_code=s.game_code "+
            "AND o.authorization_hash=s.authorization_hash AND o.contract_hash=s.contract_hash AND o.bundle_hash=s.bundle_hash "+
            "AND o.pre_draw_frozen=1 AND o.decision_action='BET' AND o.reject_code='NONE' AND o.commit_at=f.committed_at "+
            "AND o.position=t.position AND o.n1=t.n1 AND o.n2=t.n2 AND o.n3=t.n3 AND o.selected_hit_p=t.final_p "+
            "JOIN "+V51Repository.CHAMPION+" h ON h.target_issue=e.target_issue AND h.action_hash=e.action_hash "+
            "WHERE e.target_issue=? LIMIT 2";

    static boolean applies(V51RuntimeResult result){
        return result.authorized.action==V51Enums.DecisionAction.BET&&result.contract!=null&&
                result.contract.certifiedPrediction!=null;
    }

    private static V51OwnerReceiptR24 read(SQLiteDatabase db,V51RuntimeResult result,long id,String canonical){
        var auth=result.authorized;
        var selected=result.selected;
        var proof=result.contract.certifiedPrediction;
        if(auth.selected!=selected||selected!=result.contract.selected||auth.rejectCode!=V51Enums.RejectCode.NONE||
                !V51AuthorizationCore.verify(auth,result.contract)||!proof.target.equals(selected.context.targetIssue))
            throw new IllegalStateException("SU1_INVALID_OWNER_SIGNATURE");
        Raw raw=new Raw(auth.authorizationHash);
        long at=V51AuthorizationCore.authorizationTime(raw.text);
        var x=selected.action;
        try(Cursor c=db.rawQuery(READ,new String[]{V51Repository.GAME_CODE,proof.target})){
            if(!c.moveToFirst()||id>0&&id!=c.getLong(0)||!proof.candidate.equals(c.getString(1))||
                    !proof.modelHash.equals(c.getString(2))||!proof.certificate.equals(c.getString(3))||
                    !proof.hash.equals(c.getString(4))||!V51ChecksumEngine.sha256(proof.recipe).equals(c.getString(5))||
                    !proof.actionHash.equals(x.checksum)||!proof.actionHash.equals(c.getString(6))||!raw.text.equals(c.getString(7))||
                    c.getLong(8)>=proof.deadlineAt||x.position!=c.getInt(9)||x.n1!=c.getInt(10)||x.n2!=c.getInt(11)||
                    x.n3!=c.getInt(12)||Double.compare(proof.selectedHitP,c.getDouble(13))!=0||
                    !auth.decisionId.equals(c.getString(14))||!selected.contractHash.equals(c.getString(15))||
                    !V51ArtifactBundleManifest.BUNDLE_HASH.equals(c.getString(16))||
                    !proof.calibrationHash.equals(c.getString(17))||!proof.selectionHash.equals(c.getString(18))||
                    !proof.scopePolicyHash.equals(c.getString(19))||proof.capturedAt!=c.getLong(20)||
                    proof.capturedAt>at||at>c.getLong(21)||c.getLong(21)>c.getLong(8)||!canonical.equals(c.getString(22))||
                    !proof.history.equals(c.getString(23))||!proof.base.equals(c.getString(24)))
                throw new IllegalStateException("SU1_OWNER_RECEIPT_MISMATCH");
            long trade=c.getLong(0),committed=c.getLong(8);
            try(Cursor row=db.rawQuery(TradeHistoryR24.ORIGINAL_OWNER,new String[]{proof.target})){
                if(!TradeHistoryR24.owner(row,trade,proof.base,result.contract.checksum,selected.contractHash,
                        auth.decisionId,raw.text,x.position,x.n1,x.n2,x.n3,proof.selectedHitP,x.rawActionP,c.getLong(21)))
                    throw new IllegalStateException("R24_ORIGINAL_TRADE_MISMATCH");
            }
            if(trade<=0||c.moveToNext())throw new IllegalStateException("SU1_AMBIGUOUS_OWNER");
            return new V51OwnerReceiptR24(trade,result,raw,committed);
        }
    }

    /** The selected record must be the very same object that the compiled
     * contract binds. The envelope check then reopens that prediction,
     * checks both clocks and verifies the signature. No fresh authority is
     * acquired here. A reason is a bounded refusal, never a retry token. */
    static String canonicalRefusal(boolean transaction,long trade,V51CompiledActionContract contract,
            V51Models.AuthorizedDecision auth,V51Models.SelectedActionEnvelope selected){
        if(!transaction)return "TRANSACTION_REQUIRED";
        if(trade<=0)return "TRADE_NOT_INSERTED";
        if(contract==null||auth==null)return "MISSING_AUTHORIZED_CONTRACT";
        if(selected==null||selected!=contract.selected)return "SELECTION_REBOUND";
        return V51CandidateRealGateR915.envelopeRefusalR24(contract,auth);
    }

    static void finish(SQLiteDatabase db,V51RuntimeResult result,long trade,String canonical,ExactOriginR24.Prepared inputs){
        if(!applies(result))return;
        String refusal=canonicalRefusal(db.inTransaction(),trade,result.contract,result.authorized,result.selected);
        if(refusal!=null)throw new IllegalStateException("SU1_CANONICAL_PROOF_REQUIRED|"+refusal);
        V51OwnerReceiptR24 original=read(db,result,trade,canonical);
        if(original.proof.candidate.startsWith(CertificateSU1.PREFIX)){
            MainlineAdapterSU1.bind(db,original);
            if(!MainlineAdapterSU1.bound(db,original))throw new IllegalStateException("SU1_BINDING_READBACK");
        }
        ExactOriginR24.bind(db,inputs,original,canonical,original.committed);
        String late=original.proof.deadlineRefusalR24();
        if(late!=null)throw new IllegalStateException("R24_ORIGIN_LATE|"+late);
    }

    /** Idempotent receipt audit only. No new choice, permission or writes on
     * duplicate requests, and no expiry check on already committed obligations. */
    static boolean committed(SQLiteDatabase db,V51RuntimeResult result,String canonical){
        if(!applies(result))return result.authorized.action!=V51Enums.DecisionAction.BET;
        try{
            var owner=read(db,result,0,canonical);
            var reopened=TradeHistoryR24.read(db,owner.proof.target);
            return reopened.exact()&&owner.trade==reopened.origin.trade&&owner.proof.hash.equals(reopened.origin.proof)
                    &&owner.proof.matchesOriginal(result.selected)&&ExactOriginR24.linked(db,owner,canonical,null)
                    &&(!owner.proof.candidate.startsWith(CertificateSU1.PREFIX)||MainlineAdapterSU1.bound(db,owner));
        }
        catch(IllegalStateException|IllegalArgumentException mismatch){return false;}
    }
}
