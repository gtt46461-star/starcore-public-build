package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.*;

/** Read-only additional binding; all original SU2 authority and calibration owners remain unchanged. */
public final class Su2CommitAuthorityR30 {
    private Su2CommitAuthorityR30() {}
    /** Read-only final validation for the existing canonical REAL writer. */
    public static boolean verifyFrozen(DbStore store,android.database.sqlite.SQLiteDatabase db,CertifiedPredictionR974.Proof proof,V51Models.PositionAction action){
        return proof!=null&&action!=null&&matchesFrozenR30(store,db,proof.candidate,proof.certificate,
                proof.structure,proof.modelHash,proof.selectionHash,proof.calibrationHash,proof.target,
                proof.deadlineAt,proof.selectedHitP,action.position,action.n1,action.n2,action.n3);
    }
    /** Explanation reads the same prediction. Permission is reported separately. */
    public static boolean explainsOriginalR24(android.database.sqlite.SQLiteDatabase db,CertifiedPredictionR974.Proof p,
            V51Models.PositionAction action,long now){
        if(p==null||action==null||!p.candidate.startsWith(CertificateSU2.PREFIX))return false;
        return original(db,p.candidate,p.certificate,p.structure,p.modelHash,p.selectionHash,p.calibrationHash,
                p.target,p.deadlineAt,p.selectedHitP,action.position,action.n1,action.n2,action.n3,now);
    }
    static boolean matchesFrozenR30(DbStore store,android.database.sqlite.SQLiteDatabase db,String candidate,String certificate,
            String program,String model,String selector,String calibration,String target,long deadline,double probability,
            int position,int n1,int n2,int n3){
        try{
            if(!RealAuthoritySU2.allows(store,candidate,certificate,target,deadline))return false;
            return original(db,candidate,certificate,program,model,selector,calibration,target,deadline,probability,
                    position,n1,n2,n3,System.currentTimeMillis());
        }catch(RuntimeException unavailable){
            if(unavailable instanceof ResearchWorkBudgetR927.Yield)throw unavailable;
            return false;
        }
    }
    private static boolean original(android.database.sqlite.SQLiteDatabase db,String candidate,String certificate,
            String program,String model,String selector,String calibration,String target,long deadline,double probability,
            int position,int n1,int n2,int n3,long now){
        try{
            String genome=candidate.substring(CertificateSU2.PREFIX.length());
            CertificateSU2.Authority a=CertificateSU2.read(db,genome,now);
            if(a==null||!a.certificate.equals(certificate)||!a.program.equals(program)||!a.program.equals(model)||!MainlineAdapterSU2.CONTRACT.equals(selector))return false;
            if(position<1||position>10||n1<1||n1>10||n2<1||n2>10||n3<1||n3>10||n1==n2||n1==n3||n2==n3)return false;
            int mask=(1<<(n1-1))|(1<<(n2-1))|(1<<(n3-1));
            var fact=Su2OriginalR24.read(db,genome,TargetIssueResolver.sequenceOrdinalSU1(target));
            return fact!=null&&fact.live(now,EventFrameBuilderSU1.generation(db))&&now<deadline&&System.currentTimeMillis()<deadline
                    &&fact.prediction.deadline==deadline&&fact.matches(a,calibration,probability,position,mask);
        }catch(RuntimeException unavailable){
            if(unavailable instanceof ResearchWorkBudgetR927.Yield)throw unavailable;
            return false;
        }
    }

}
