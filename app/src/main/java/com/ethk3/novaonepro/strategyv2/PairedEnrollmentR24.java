package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Prospective observer parameters are frozen when the original champion
 * packet is committed, before a single observation of the comparison block. */
final class PairedEnrollmentR24 {
    static final String CONTRACT="R24_MATCHED_PAIR_1";
    static void cuts(Map<String,Object> m,ReplayDatasetR27 d,SplitR27 sp){
        if(sp.trainTo==0||sp.selectFrom>=sp.selectTo||sp.holdoutFrom>=sp.holdoutTo||!sp.holdoutAvailable)return;
        m.put("trainThrough",d.ordinals[sp.trainTo-1]);m.put("selectedFrom",d.ordinals[sp.selectFrom]);
        m.put("selectedThrough",d.ordinals[sp.selectTo-1]);m.put("confirmFrom",d.ordinals[sp.holdoutFrom]);
        m.put("confirmThrough",d.ordinals[sp.holdoutTo-1]);m.put("snapshotThrough",d.ordinals[d.size()-1]);
        m.put("snapshotProvenance",d.provenanceHashR31);m.put("block",sp.holdoutBlock);
        m.put("confirmBeginIndex",(long)sp.holdoutFrom);m.put("confirmEndIndex",(long)sp.holdoutTo);
    }
    static long n(Map<?,?> m,String key){
        Object v=m.get(key);
        return v instanceof Long||v instanceof Integer?((Number)v).longValue():-1;
    }
    static boolean exactPacket(FrozenConfirmationR30.Task task,ReplayDatasetR27 data){
        if(task.selectionProcessR31==null||!task.datasetHash.equals(data.datasetHash))return false;
        var split=SplitR27.of(data,null);Map<String,Object> facts=new LinkedHashMap<>();
        cuts(facts,data,split);
        if(facts.isEmpty()||!split.describe().equals(task.selectionProcessR31.get("split")))return false;
        for(var item:facts.entrySet())
            if(!Objects.equals(item.getValue(),task.selectionProcessR31.get(item.getKey())))return false;
        return true;
    }
    static boolean usable(Map<?,?> s,long head,long from){
        long training=n(s,"trainThrough"),selected=n(s,"selectedFrom"),last=n(s,"selectedThrough");
        long test=n(s,"confirmFrom"),confirmed=n(s,"confirmThrough"),through=n(s,"snapshotThrough");
        return training>0&&training<selected&&selected<=last&&last<test&&test<=confirmed&&confirmed<=through
                &&through<=head&&head<from&&SplitR27.blockOf(test)==n(s,"block")&&SplitR27.blockOf(confirmed)==n(s,"block");
    }
    static String reason(FrozenConfirmationR30.Task t,long at,long head,long from){
        Map<String,Object> s=t.selectionProcessR31;
        if(s==null||!usable(s,head,from))return "SELECTION_OR_CONFIRMATION_REUSED";
        if(t.from!=n(s,"confirmBeginIndex")||t.to!=n(s,"confirmEndIndex")||t.block!=n(s,"block")
                ||t.from<0||t.to<=t.from||t.generation!=n(s,"generation")||t.frozenAt>at||t.frozenAt<=0
                ||!t.datasetHash.equals(s.get("datasetHash"))||!t.sourceCommit.equals(s.get("sourceCommit"))
                ||!t.researchSemanticHash.equals(s.get("semanticAbi"))||!ImprovementStoreR31.VERSION.equals(s.get("protocol"))
                ||!t.datasetHash.equals(t.champion.evaluationDatasetHash)||!t.datasetHash.equals(t.previous.evaluationDatasetHash)
                ||t.champion.control||t.previous.control||!(s.get("selectionStateSha256") instanceof String)
                ||!((String)s.get("selectionStateSha256")).matches("[a-f0-9]{64}"))return "PAIRED_INPUT_MIXED_VERSION";
        return null;
    }
    static boolean needsModel(FrozenConfirmationR30.Task t){
        return (t.previous.spec().ast.modelPositions|t.champion.spec().ast.modelPositions)!=0;
    }

    private static boolean matches(byte[] stored,String weightsHash){
        if(stored==null||weightsHash==null)return false;
        return weightsHash.equals(CheckpointArtifactsR26.reference(stored)?
                CheckpointArtifactsR26.referenceHash(stored):sha256(stored));
    }
    static String modelProof(SQLiteDatabase db,ModelSurfaceProviderR30.FrozenModelRef ref,long cutoff,long head){
        if(ref==null||ref.legacyWeightsOnlyIdentity||ref.trainedThroughOrdinal>head||ref.availableAt>cutoff
                ||!SchemaR27.tableExists(db,FutureModelRegistrationR34.TABLE)
                ||!SchemaR27.tableExists(db,"r31_atomnet_publication"))return null;
        try(Cursor c=db.rawQuery("SELECT publication_id,state_hash,dataset_hash,published_at,weights_ref FROM r31_atomnet_publication"+
                " WHERE model_hash=? AND weights_hash=? AND through_ordinal=? AND model_available_at=? AND status='PUBLISHED'"+
                " AND model_available_at<=published_at AND published_at<=? ORDER BY published_at,publication_id LIMIT 1",
                new String[]{ref.modelHash,ref.weightsHash,Long.toString(ref.trainedThroughOrdinal),
                        Long.toString(ref.availableAt),Long.toString(cutoff)})){
            if(!c.moveToFirst()||!matches(c.getBlob(4),ref.weightsHash))return null;
            return HashingSU1.fields(CONTRACT,AtomNetSessionR30.ABI,c.getString(0),c.getString(1),c.getString(2),
                    Long.toString(c.getLong(3)),sha256(c.getBlob(4)),ref.weightsHash,ref.modelHash,ref.learningProtocol,
                    Long.toString(ref.availableAt),Long.toString(ref.trainedThroughOrdinal));
        }
    }
    static boolean dynamic(Map<String,Object> m,String arm){
        return Boolean.TRUE.equals(m.get(arm+"NeedsPublication"));
    }
    static void attach(SQLiteDatabase db,Map<String,Object> m,ModelSurfaceProviderR30.FrozenModelRef model){
        for(String arm:new String[]{"parent","child"}){
            if(!dynamic(m,arm))continue;
            String id=(String)m.get(arm+"RuntimeId");
            if(!FutureModelRegistrationR34.register(db,id,model,n(m,"registeredAt"))||!bound(db,m,arm))
                throw new IllegalStateException("R24_PAIR_REGISTRATION_CAS");
        }
    }
    static boolean bound(SQLiteDatabase db,Map<String,Object> m,String arm){
        if(!dynamic(m,arm))return true;
        String id=(String)m.get(arm+"RuntimeId");
        if(!SchemaR27.tableExists(db,FutureModelRegistrationR34.TABLE))return false;
        try(Cursor c=db.rawQuery("SELECT p.publication_id,p.state_hash,p.dataset_hash,p.published_at,p.weights_ref,"+
                "p.weights_hash,p.model_hash,p.model_available_at,p.through_ordinal FROM "+FutureModelRegistrationR34.TABLE+
                " f JOIN r31_atomnet_publication p ON p.publication_id=f.publication_id AND p.model_hash=f.model_hash"+
                " AND p.weights_hash=f.weights_hash WHERE f.experiment_id=? AND f.feature_abi=? AND f.registered_at=?"+
                " AND p.status='PUBLISHED' AND p.published_at<=? AND p.model_available_at<=p.published_at",
                new String[]{id,AtomNetSessionR30.ABI,Long.toString(n(m,"registeredAt")),Long.toString(n(m,"packetAt"))})){
            if(!c.moveToFirst()||!matches(c.getBlob(4),c.getString(5))||c.getLong(8)>n(m,"headOrdinal")
                    ||!c.getString(5).equals(m.get("weightsHash"))||!c.getString(6).equals(m.get("modelHash"))
                    ||c.getLong(8)!=n(m,"modelThrough")||c.getLong(7)!=n(m,"modelAvailableAt")
                    ||!(m.get("learningProtocol") instanceof String))return false;
            String proof=HashingSU1.fields(CONTRACT,AtomNetSessionR30.ABI,c.getString(0),c.getString(1),c.getString(2),
                    Long.toString(c.getLong(3)),sha256(c.getBlob(4)),c.getString(5),c.getString(6),(String)m.get("learningProtocol"),
                    Long.toString(c.getLong(7)),Long.toString(c.getLong(8)));
            return proof.equals(m.get("modelProof"));
        }
    }
    static boolean valid(SQLiteDatabase db,Map<String,Object> m){
        if(!CONTRACT.equals(m.get("comparison"))||!(m.get("selectionProcess") instanceof Map))return false;
        Map<?,?> s=(Map<?,?>)m.get("selectionProcess");
        return usable(s,n(m,"headOrdinal"),n(m,"windowFrom"))
                &&LiveInputR24.exact((String)m.get("sourceHead"),n(m,"headOrdinal"))
                &&sha256(JsonR27.write(s)).equals(m.get("selectionProcessHash"))&&n(m,"packetAt")<=n(m,"registeredAt")
                &&bound(db,m,"parent")&&bound(db,m,"child");
    }
}
