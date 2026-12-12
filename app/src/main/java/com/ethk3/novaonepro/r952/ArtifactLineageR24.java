package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import java.util.*;

/** R958 single-learner training streams, never a count of strategies or successes. */
public final class ArtifactLineageR24 {
    private ArtifactLineageR24(){}
    public static String artifact(String candidate,String parent,String target,String delivery,String payloadHash) {
        return sha256("R958_ARTIFACT|"+candidate+'|'+parent+'|'+target+'|'+delivery+'|'+payloadHash);
    }
    static void requireHead(String candidate,String issue,String delivery,String artifact,String expected,
            String storedIssue,String storedDelivery,String parent,String kind,long recordedUpdates,
            CandidateCompilerR952.Model model){
        if(!expected.equals(model.hash())||!issue.equals(storedIssue)||!delivery.equals(storedDelivery)
                ||recordedUpdates!=model.updates||!"LEGACY_ONLINE".equals(kind)
                ||!artifact(candidate,parent,issue,delivery,expected).equals(artifact))
            throw new IllegalStateException("R24_NUMERIC_CURSOR_OR_LINEAGE_CHANGED");
    }
    public static final class Chain {
        private final Map<String,String[]> heads=new LinkedHashMap<>();
        private final Set<String> deliveries=new HashSet<>(),checked=new HashSet<>();
        private int linked,retired,unavailable;
        public void accept(String candidate,String issue,String settlement,String label,String delivery,
                           String state,String error,String parent,String payload,String payloadHash,
                           String artifact,long updates,String kind,String development) {
            if(!RuntimeEventContractR952.deliveryHash(issue,candidate,settlement,label).equals(delivery)||
                    !deliveries.add(delivery))throw new IllegalStateException("R24_DELIVERY_CONFLICT");
            if("DEPENDENCY_RETIRED".equals(state)){
                if(artifact!=null||error==null||!error.startsWith("R969_PRIOR_NUMERIC_RULE_RETIRED"))
                    throw new IllegalStateException("R24_RETIRED_ARTIFACT");
                retired++;return;
            }
            if(!"COMPLETED".equals(state)){unavailable++;return;}
            if(!"LEGACY_ONLINE".equals(kind)||payload==null||payload.isEmpty()||!"".equals(development)
                    ||!sha256(payload).equals(payloadHash)||!artifact(candidate,parent,issue,delivery,payloadHash).equals(artifact))
                throw new IllegalStateException("R24_DELIVERY_PAYLOAD");
            CandidateCompilerR952.Model parsed=CandidateCompilerR952.Model.parse(payload);
            if(!parsed.isLegacy()||parsed.updates!=updates||!parsed.hash().equals(payloadHash))
                throw new IllegalStateException("R24_PAYLOAD_UPDATE_MISMATCH");
            String[] previous=heads.get(candidate);
            if(previous==null?(!"".equals(parent)||updates!=1)
                    :(!previous[0].equals(parent)||Long.parseLong(previous[2])+1!=updates||issue.compareTo(previous[3])<=0))
                throw new IllegalStateException("R24_BROKEN_OR_TRUNCATED_PARENT");
            heads.put(candidate,new String[]{artifact,delivery,Long.toString(updates),issue});
            linked++;
        }
        public void cursor(String candidate,String artifact,String delivery,String through) {
            String[] found=heads.get(candidate);
            if(found==null||!checked.add(candidate)||!found[0].equals(artifact)||!found[1].equals(delivery)
                    ||!found[3].equals(through))throw new IllegalStateException("R24_END_CURSOR");
        }
        public Map<String,Object> report(long rows,boolean complete) {
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("status",!complete?"UNVERIFIED_LIMIT":linked!=rows||heads.size()!=checked.size()?"INCOMPLETE_LINEAGE":
                    unavailable>0?"OPEN_OBLIGATIONS":linked==0?"NO_NUMERIC_SAMPLES":"RETAINED_LINEAGE_VERIFIED");
            out.put("linkedArtifacts",linked);out.put("distinctLearners",heads.size());out.put("retired",retired);
            out.put("pendingOrFailed",unavailable);out.put("cursorMatches",checked.size());out.put("legacyRows",rows);
            out.put("futureEvidence",false);out.put("scope","LEGACY_ONLINE_RETAINED_ONLY");
            return out;
        }
    }

    /** Bounded export of independently reopened outbox, artifacts and terminal cursors.
     * Missing archived parents never become a positive check. No weight bytes in the result. */
    public static Map<String,Object> read(SQLiteDatabase db){
        Chain chain=new Chain();int n=0;
        try{
            String sql="SELECT o.candidate_id,o.target_issue,o.settlement_hash,o.label_hash,o.delivery_hash,"
                +"o.state,o.last_error,a.parent_hash,CASE WHEN length(a.model_payload)<=65536 THEN a.model_payload END,"
                +"a.payload_hash,a.artifact_hash,a.numeric_updates,a.training_kind,a.development_receipt_hash"
                +" FROM r952_research_outbox o LEFT JOIN r952_artifact a ON a.delivery_hash=o.delivery_hash"
                +" AND a.candidate_id=o.candidate_id AND a.target_issue=o.target_issue"
                +" ORDER BY o.candidate_id,o.target_issue LIMIT 513";
            try(Cursor c=db.rawQuery(sql,null)){
                while(c.moveToNext()){
                    if(++n>512)return chain.report(-1,false);
                    chain.accept(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),
                        c.getString(6),c.getString(7),c.getString(8),c.getString(9),c.getString(10),c.getLong(11),c.getString(12),c.getString(13));
                }
            }
            try(Cursor c=db.rawQuery("SELECT a.candidate_id,c.artifact_hash,c.last_delivery_hash,c.trained_until_issue"
                    +" FROM r952_learning_cursor c JOIN r952_artifact a ON c.artifact_hash=a.artifact_hash"
                    +" AND c.consumer_id='R952:'||a.candidate_id WHERE a.training_kind='LEGACY_ONLINE' LIMIT 513",null)){
                while(c.moveToNext())chain.cursor(c.getString(0),c.getString(1),c.getString(2),c.getString(3));
            }
            try(Cursor c=db.rawQuery("SELECT COUNT(*) FROM r952_artifact WHERE training_kind='LEGACY_ONLINE'",null)){
                if(c.moveToFirst())return chain.report(c.getLong(0),true);
            }
            return chain.report(-1,false);
        }catch(IllegalStateException|IllegalArgumentException bad){
            Map<String,Object> out=chain.report(-1,false);
            out.put("status","UNVERIFIED_OR_CONFLICT");
            if(String.valueOf(bad.getMessage()).startsWith("R24_"))out.put("reason",bad.getMessage());
            return out;
        }
    }
}
