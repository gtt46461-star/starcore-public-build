package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.*;
import com.ethk3.novaonepro.strategyv2.MainlineBridgeSU2.ProjectionR30;

/** DC03. Diagnostic only, after the V51 owner returns. No lookup may fall
 * through to a different protocol, regenerate a model, or choose a substitute. */
final class DecisionSourceR24 {
    private DecisionSourceR24(){}
    static boolean chosen(SQLiteDatabase db,String target,String bundle,String id,String cert,long captured){
        try(Cursor c=db.rawQuery("SELECT bundle_hash,candidate_id,certificate_hash,frozen_at,consumer FROM "+
                UnifiedResearchChoiceR932.TABLE+" WHERE target_issue=?",new String[]{target})){
            return c.moveToFirst()&&bundle.equals(c.getString(0))&&id.equals(c.getString(1))&&cert.equals(c.getString(2))
                    &&captured>0&&c.getLong(3)>=captured&&"INVENTED_ALGORITHM".equals(c.getString(4))&&!c.moveToNext();
        }
    }
    static void bind(ProjectionR30 x,String candidate,String cert,String model,String selector,
                     String originalSelector,boolean chosen){
        boolean same=candidate.equals(x.candidate);
        x.modelAvailable=Boolean.TRUE.equals(x.modelAvailable)&&same&&model.equals(x.modelHash);
        x.certificateActive=Boolean.TRUE.equals(x.certificateActive)&&same&&cert.equals(x.certificate);
        x.selectorConfirmed=Boolean.TRUE.equals(x.selectorConfirmed)&&same&&chosen
                &&cert.equals(x.certificate)&&selector.equals(originalSelector);
        x.sources.put("chosenForThisBundle",chosen);
        x.sources.put("originalSelector",originalSelector);
        x.sources.put("candidateMatches",same);
    }
    static ProjectionR30 read(DbStore store,long seq,long now,CertifiedPredictionR974.Proof p,V51Models.PositionAction action) {
        SQLiteDatabase db=store.readable();
        if(p==null)return MainlineBridgeSU2.projectionR30(db,seq,now,null);
        ProjectionR30 x=new ProjectionR30();
        var route=RealConsentR24.route(p.candidate);
        String selector="";
        try{
            if(route==null)throw new IllegalArgumentException("UNKNOWN_DECISION_OWNER");
            switch(route){
                case R31_R27:{
                    var observed=MainlineAdapterR31.observeExplanation(store,seq,now,p);
                    var a=observed.original;
                    x.sources.put("r27AuthorityMatches",observed.verified);
                    if(a==null)break;
                    x.member="R27:"+a.policy;x.candidate=a.candidate;x.modelHash=a.modelHash;
                    x.certificate=a.certificate;x.certificateActive=true;
                    selector=MainlineFreezeProofR31.SELECTOR;
                    x.modelAvailable=a.policy.equals(p.structure);
                    x.selectorConfirmed=true;
                    x.freezeComplete=a.proofHash.equals(p.evidence)&&a.recipe.equals(p.recipe)
                            &&a.calibrationHash.equals(p.calibrationHash)&&a.deadlineAt==p.deadlineAt
                            &&Double.compare(a.selectedHitP,p.selectedHitP)==0;
                    x.actRuleFired=action!=null&&action.position==a.position&&action.n1==a.n1
                            &&action.n2==a.n2&&action.n3==a.n3;
                    x.sources.put("choiceId",a.choiceId);x.sources.put("modelStateHash",a.modelStateHash);
                    x.sources.put("selectionFence",a.selectionFence);x.sources.put("frozenAt",a.frozenAt);
                    break;
                }
                case SU2:{
                    // projectionR30 filters the league member by this exact candidate.
                    x=MainlineBridgeSU2.projectionR30(db,seq,now,p.candidate);
                    selector=MainlineAdapterSU2.CONTRACT;
                    x.freezeComplete=Boolean.TRUE.equals(x.freezeComplete)
                            &&Su2CommitAuthorityR30.explainsOriginalR24(db,p,action,now);
                    break;
                }
                case SU1:{
                    var a=MainlineAdapterSU1.authority(store,p.candidate,p.structure,p.target,p.certificate);
                    if(a==null)break;
                    x.member=a.strategy;x.candidate=a.candidate();x.certificate=a.certificate;
                    x.certificateActive=a.evidence.equals(p.evidence);x.modelHash=a.artifact;
                    x.modelAvailable=a.program.equals(p.structure);selector=a.selector;
                    x.selectorConfirmed=true;
                    x.freezeComplete=a.calibration.equals(p.calibrationHash)&&MainlineAdapterSU1.verifyFrozen(db,p,action);
                    x.actRuleFired=Boolean.TRUE.equals(x.freezeComplete)&&action!=null;
                    x.sources.put("family",a.family);x.sources.put("issuedAt",a.issued);x.sources.put("expiresAt",a.expires);
                    break;
                }
                case R958:{
                    try(Cursor c=db.rawQuery("SELECT candidate_id,certificate_hash,model_hash,selection_hash,calibration_hash,"+
                            "issued_at,valid_until_issue,evidence_hash,valid_from_issue FROM "+ResearchPlatformStoreR929.TABLE_CERTIFICATE+
                            " WHERE certificate_hash=? AND candidate_id=? AND structural_hash=? AND bundle_hash=?"+
                            " AND state='ACTIVE' AND consumer='INVENTED_ALGORITHM' AND all_gates_pass=1",
                            new String[]{p.certificate,p.candidate,p.structure,p.bundle})){
                        if(!c.moveToFirst())break;
                        x.member=x.candidate=c.getString(0);x.certificate=c.getString(1);x.modelHash=c.getString(2);
                        selector=c.getString(3);
                        x.certificateActive=c.getLong(5)>0&&c.getLong(5)<p.capturedAt&&
                                !ResearchPlatformStoreR929.outsideCertificateIssueRange(p.target,c.getString(8),c.getString(6))
                                &&p.evidence.equals(c.getString(7));
                        x.selectorConfirmed=p.calibrationHash.equals(c.getString(4));
                        x.sources.put("issuedAt",c.getLong(5));x.sources.put("validUntil",c.getString(6));x.sources.put("validFrom",c.getString(8));
                    }
                    var f=FrozenCandidateAdapterR958.load(db,x.candidate);
                    x.modelAvailable=f!=null&&f.structure.equals(p.structure)&&f.modelHash.equals(x.modelHash)
                            &&ResearchEvaluationRunR967.consumerCompatible(db,f.id,p.target);
                    x.freezeComplete=action!=null&&CertifiedPredictionR974.exactCalibrationMatchesR24(db,p,action);
                    x.actRuleFired=action!=null&&action.rank==1&&p.actionHash.equals(action.checksum);
                    break;
                }
            }
            bind(x,p.candidate,p.certificate,p.modelHash,p.selectionHash,selector,
                    chosen(db,p.target,p.bundle,p.candidate,p.certificate,p.capturedAt));
        }catch(RuntimeException bad){
            x.sources.put("protocolReadFailure",bad.getClass().getSimpleName());
            x.freezeComplete=null;
        }
        x.sources.put("protocolR24",route==null?"UNKNOWN":route.name());
        x.sources.put("proofCandidate",p.candidate);x.sources.put("selectionHash",p.selectionHash);
        return x;
    }
}
