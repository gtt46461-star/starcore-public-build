package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import java.util.*;

/** Exact model projection into the existing R974 lane. This class never creates a REAL trade. */
public final class MainlineAdapterSU1 {
    public static final String CONTRACT=HashingSU1.text("SU1_MAINLINE_V1|ORIGINAL_R974_GATE_AND_DBSTORE_OWNER|EXACT_HEAD_V2|PRECOMMITTED_1200|FROZEN_CALIBRATION|NO_COVERAGE_QUOTA");
    private MainlineAdapterSU1() {}
    public static CertificateSU1.Authority authority(DbStore store,String candidate,String structure,String target,String certificate){
        if(candidate==null||!candidate.startsWith(CertificateSU1.PREFIX)||!TargetIssueResolver.isValid(target)||!target.equals(ModelBundleRuntimeR932.currentTarget())||store.hasDrawIssue(target))return null;
        String strategy=candidate.substring(CertificateSU1.PREFIX.length());HashingSU1.sha(strategy);
        try(Cursor c=store.readable().rawQuery("SELECT certificate_id FROM su1_certificate WHERE strategy_id=? AND (?='' OR certificate_id=?) ORDER BY issued_at DESC,certificate_id LIMIT 1",new String[]{strategy,certificate,certificate})){
            if(!c.moveToFirst())return null;CertificateSU1.Authority a=CertificateSU1.read(store.readable(),c.getString(0),System.currentTimeMillis(),true);
            return a!=null&&a.program.equals(structure)&&a.issued<ModelBundleRuntimeR932.capturedAt()?a:null;
        }
    }
    public static CertificateSU1.Authority first(DbStore store,String target){
        Su1PreflightR24.Receipt r=Su1PreflightR24.first(store,target,new ArrayList<>());
        return r==null?null:r.authority;
    }
    public static final class Prepared {
        public final CertificateSU1.Authority authority;
        public final V51Models.PositionAction[] actions;
        public final V51Models.PositionAction rankOne;
        public final String recipe;
        public final double selectedHitP;
        Prepared(CertificateSU1.Authority a,V51Models.PositionAction[] actions,V51Models.PositionAction rankOne,String recipe,double p){authority=a;this.actions=actions;this.rankOne=rankOne;this.recipe=recipe;selectedHitP=p;}
    }
    public static Prepared prepare(DbStore store,CertificateSU1.Authority a,V51Models.PredictionContext context,V51Models.PositionAction[] actions){
        K3ActionSpaceEngine.validateOrThrow(actions);EventFrameSU1 frame=EventFrameBuilderSU1.capture(store,context.targetIssue);
        if(!String.valueOf(frame.sourceMaxIssue).equals(context.baseIssue))throw new IllegalStateException("SU1_EXACT_SOURCE_SCOPE");
        Su1PreflightR24.Receipt receipt=Su1PreflightR24.frozen(store,a,frame);
        EvidenceLoopSU1.Prediction original=receipt.replay.p;
        int[] head={original.position,original.numbers[0],original.numbers[1],original.numbers[2]};
        int headOrdinal=K3ActionSpaceEngine.globalOrdinal(head[0],head[1],head[2],head[3]);
        double[][] probabilities=probabilities(original.probabilities);
        double[] mass=new double[1200];int headIndex=-1;for(int i=0;i<1200;i++){V51Models.PositionAction action=actions[i];int ordinal=K3ActionSpaceEngine.globalOrdinal(action.position,action.n1,action.n2,action.n3);if(ordinal==headOrdinal)headIndex=i;double[] p=probabilities[action.position-1];mass[i]=Math.round((p[action.n1-1]+p[action.n2-1]+p[action.n3-1])*1e9)/1e9;}
        final int selectedIndex=headIndex;Integer[] order=new Integer[1200];for(int i=0;i<1200;i++)order[i]=i;Arrays.sort(order,(x,y)->{if(x==selectedIndex)return y==selectedIndex?0:-1;if(y==selectedIndex)return 1;int d=Double.compare(mass[y],mass[x]);return d!=0?d:Integer.compare(K3ActionSpaceEngine.globalOrdinal(actions[x].position,actions[x].n1,actions[x].n2,actions[x].n3),K3ActionSpaceEngine.globalOrdinal(actions[y].position,actions[y].n1,actions[y].n2,actions[y].n3));});
        if(headIndex<0||!receipt.replay.action(actions[headIndex]))throw new IllegalStateException("SU1_EXACT_FROZEN_ACTION_CHANGED");
        double p=original.calibrated;
        String prediction=receipt.key.prediction,record=receipt.replay.record;
        Map<String,Object> recipe=new TreeMap<>();recipe.put("contract",CONTRACT);recipe.put("strategy",a.strategy);recipe.put("certificate",a.certificate);recipe.put("program",a.program);recipe.put("artifact",a.artifact);recipe.put("selector",a.selector);recipe.put("calibration",a.calibration);recipe.put("target",context.targetIssue);recipe.put("source",frame.sourceVersionHash);recipe.put("generation",frame.sourceGeneration);recipe.put("prediction",prediction);recipe.put("record",record);
        recipe.put("cohort",receipt.key.cohort.id);recipe.put("preflight",receipt.seal);
        recipe.put("deadline",receipt.replay.deadline);
        String wire=StrictCanonicalJson.write(recipe),digest=HashingSU1.text(wire);
        V51Models.PositionAction[] out=new V51Models.PositionAction[1200];for(int rank=0;rank<1200;rank++){int i=order[rank];V51Models.PositionAction x=actions[i];out[i]=new V51Models.PositionAction(x.position,x.n1,x.n2,x.n3,x.n4,mass[i],mass[i],rank==1199?0:Math.max(0,mass[i]-mass[order[rank+1]]),x.thirdMargin,x.entropy,x.stability,x.metaFeatures,x.fingerprint,rank+1,V51ChecksumEngine.sha256(CertifiedPredictionR974.LANE+'|'+x.checksum+'|'+digest+'|'+i+'|'+rank+'|'+mass[i]));}K3ActionSpaceEngine.validateOrThrow(out);return new Prepared(a,out,out[headIndex],wire,p);
    }
    static double[][] probabilities(String wire){
        String prefix="SU1_PROBABILITY_V1|";
        if(!wire.startsWith(prefix))throw new IllegalArgumentException("SU1_PROBABILITY_CODEC");
        String[] fields=wire.substring(prefix.length()).split(",",-1);
        if(fields.length!=101||!fields[100].isEmpty())throw new IllegalArgumentException("SU1_PROBABILITY_SHAPE");
        double[][] out=new double[10][10];
        for(int p=0;p<10;p++){
            double total=0;
            for(int n=0;n<10;n++){
                double value=Double.valueOf(fields[p*10+n]);
                if(!Double.isFinite(value)||value<0||value>1)throw new IllegalArgumentException("SU1_PROBABILITY_DOMAIN");
                out[p][n]=value;total+=value;
            }
            if(Math.abs(total-1)>1e-12)throw new IllegalArgumentException("SU1_PROBABILITY_MASS");
        }
        return out;
    }
    public static boolean verifyFrozen(SQLiteDatabase db,CertifiedPredictionR974.Proof proof,V51Models.PositionAction action){
        Map<String,Object> r=StrictCanonicalJson.readObject(proof.recipe);if(!CONTRACT.equals(r.get("contract"))||!proof.candidate.equals(CertificateSU1.PREFIX+r.get("strategy"))||!proof.certificate.equals(r.get("certificate"))||!proof.target.equals(r.get("target"))||!proof.modelHash.equals(r.get("artifact"))||!proof.calibrationHash.equals(r.get("calibration"))||!proof.selectionHash.equals(r.get("selector")))return false;
        if(!Su1PreflightR24.verify(db,proof,r)||!MainlineHeadSU1.isHead(db,(String)r.get("strategy"),proof.certificate))return false;
        if(!(r.get("generation") instanceof Number))return false;
        try(Cursor clock=db.rawQuery("SELECT generation FROM su1_source_clock WHERE singleton=1",null)){if(!clock.moveToFirst()||clock.getLong(0)!=((Number)r.get("generation")).longValue())return false;}
        try(Cursor c=db.rawQuery("SELECT p.record_hash,p.position,p.n1,p.n2,p.n3,p.selected_hit_p,p.calibration_hash,s.source_version_hash FROM su1_prediction p JOIN su1_snapshot s ON s.snapshot_hash=p.snapshot_hash WHERE p.prediction_id=? AND p.strategy_id=? AND CAST(p.target_issue AS TEXT)=?",new String[]{(String)r.get("prediction"),(String)r.get("strategy"),proof.target})){
            if(!c.moveToFirst()||!r.get("record").equals(c.getString(0))||c.isNull(5)||Double.compare(proof.selectedHitP,c.getDouble(5))!=0||!proof.calibrationHash.equals(c.getString(6))||!r.get("source").equals(c.getString(7)))return false;
            return action==null||action.position==c.getInt(1)&&action.n1==c.getInt(2)&&action.n2==c.getInt(3)&&action.n3==c.getInt(4);
        }
    }
    public static boolean bound(SQLiteDatabase db,V51OwnerReceiptR24 owner){
        var p=owner.proof;
        Map<String,Object> recipe=StrictCanonicalJson.readObject(p.recipe);
        try(Cursor c=db.rawQuery("SELECT b.strategy_id,b.certificate_id,b.prediction_id,b.adapter_contract_hash,"+
                "b.original_owner_receipt_hash,x.trade_id,x.encoding,x.proof_hash,x.receipt_digest "+
                "FROM su1_mainline_binding b JOIN su1_owner_encoding_r24 x ON x.target_issue=b.target_issue "+
                "JOIN su1_preflight_r24 s ON s.target_issue=b.target_issue AND s.prediction_id=b.prediction_id "+
                "AND s.certificate_id=b.certificate_id WHERE b.target_issue=? AND s.seal=?",
                new String[]{p.target,(String)recipe.get("preflight")})){
            return c.moveToFirst()&&p.candidate.equals(CertificateSU1.PREFIX+c.getString(0))
                    &&p.certificate.equals(c.getString(1))&&c.getString(2).equals(recipe.get("prediction"))
                    &&CONTRACT.equals(c.getString(3))&&owner.digest.hex.equals(c.getString(4))
                    &&owner.trade==c.getLong(5)&&V51OwnerReceiptR24.CODEC.equals(c.getString(6))
                    &&p.hash.equals(c.getString(7))&&owner.digest.hex.equals(c.getString(8))&&!c.moveToNext();
        }
    }

    public static void bind(SQLiteDatabase db,V51OwnerReceiptR24 owner){
        var p=owner.proof;
        if(!db.inTransaction()||!p.candidate.startsWith(CertificateSU1.PREFIX)||p.expired()||
                !verifyFrozen(db,p,owner.action))throw new IllegalStateException("SU1_CANONICAL_OWNER_BINDING");
        if(bound(db,owner))return;
        // Never reinterpret or overwrite a historical unversioned digest.
        if(StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_mainline_binding WHERE target_issue=?",p.target))
            throw new IllegalStateException("SU1_PREVIOUS_BINDING_UNVERIFIED");
        Map<String,Object> r=StrictCanonicalJson.readObject(p.recipe);
        long target=Long.parseLong(p.target);
        StrategyRepositorySU1.row(db,"su1_mainline_binding","target_issue",target,"strategy_id",r.get("strategy"),
                "certificate_id",p.certificate,"prediction_id",r.get("prediction"),"adapter_contract_hash",CONTRACT,
                "original_owner_receipt_hash",owner.digest.hex,"bound_at",System.currentTimeMillis());
        db.execSQL("INSERT INTO su1_owner_encoding_r24 VALUES(?,?,?,?,?)",
                new Object[]{target,owner.trade,V51OwnerReceiptR24.CODEC,p.hash,owner.digest.hex});
    }
}
