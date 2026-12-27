package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

/** A model publication is not a consumer. A board consumer must resolve
 * ten distinct calls belonging to the same policy, clock, model, and
 * feature history. Never fill missing edges by replaying the current net. */
final class BoardPublicationR24 {
    private BoardPublicationR24(){}
    static boolean aligned(FeatureCacheR27 f,ModelSurfaceStoreR30.Prepared prepared,
                           long target,int row,long version){
        if(prepared==null||f==null||row!=f.data.size()-1||row<1||
                f.data.ordinals[row]!=target||version!=f.modelSourceVersion())return false;
        if(!BoardNeuralR24.read(f,row,null))return false;
        for(int pos=1;pos<=10;pos++){
            var raw=f.modelSurface(row,pos);
            if(raw==null||prepared.rows.get(key(row,pos))!=raw)return false;
            var ref=prepared.models.get(raw.modelHash);
            if(ref==null||!ref.modelHash.equals(raw.modelHash)||ref.availableAt!=raw.modelAvailableAt
                    ||ref.trainedThroughOrdinal!=raw.trainedThroughOrdinal)return false;
        }
        return f.modelSourceVersion()==version;
    }
    // Always read at most one row beyond a complete field to reject
    // duplicates, including ambiguous histories with the same probabilities.
    static boolean complete(SQLiteDatabase db,String policy,long target,long frozen,long deadline){
        return matches(db,policy,target,frozen,deadline,BoardNeuralR24.ALL,null);
    }
    // Accept only distinct positions actually required by this executable.
    // A scalar policy and a ten-position field can share a publication.
    static boolean matches(SQLiteDatabase db,String policy,long target,long frozen,long deadline,
                           int required,String model){
        if(required<=0||(required&~BoardNeuralR24.ALL)!=0)return false;
        String sql="SELECT c.position,c.call_key,c.model_hash,c.probability_hash,c.called_at,c.frozen_at,"+
                "c.required_count,s.history_hash,CASE WHEN typeof(s.probabilities)='blob' AND length(s.probabilities)=80 "+
                "THEN s.probabilities END,s.trained_through_ordinal,s.model_available_at,s.feature_through_ordinal,"+
                "s.feature_available_at,s.prepared_at,s.frozen_at,s.deadline_at "+
                "FROM r30_model_call c LEFT JOIN r30_model_surface s "+
                "ON c.target_ordinal=s.target_ordinal AND c.position=s.position AND c.model_hash=s.model_hash "+
                "AND c.probability_hash=s.probability_hash AND s.frozen_at<=c.called_at "+
                "WHERE c.policy_hash=? AND c.target_ordinal=? AND c.status='MATCHED' LIMIT 11";
        if(frozen<=0||frozen>=deadline)return false;
        int mask=0;
        Surface base=null;
        try(var c=db.rawQuery(sql,new String[]{policy,Long.toString(target)})){
            while(c.moveToNext()){
                int p=c.getInt(0);
                long called=c.getLong(4);
                if(!RankedResultR24.exact(c,0,0)||!RankedResultR24.exact(c,4,6)||!RankedResultR24.exact(c,9,15)
                        ||p<1||p>10||c.getLong(0)!=p||(mask&(1<<(p-1)))!=0||called<=0||called>frozen
                        ||c.getLong(5)!=frozen||model!=null&&!model.equals(c.getString(2))||
                        c.getLong(6)!=Integer.bitCount(required)||c.isNull(8)||!("MATCHED:"+policy+":"+target+":"+p).equals(c.getString(1)))return false;
                Surface next=archived(c.getString(2),c.getString(7),StoreR27.unpack(c.getBlob(8)),
                        target,c.getLong(9),c.getLong(10),c.getLong(11),c.getLong(12),
                        p,c.getLong(13),c.getLong(14),c.getLong(15));
                if(!next.probabilityHash.equals(c.getString(3))||next.deadlineAt!=deadline||next.deadlineAt<=frozen||
                        next.featureThroughOrdinal!=target-1||base!=null&&!BoardNeuralR24.same(base,next))return false;
                base=next;mask|=1<<(p-1);
            }
        }catch(ModelSurfaceProviderR30.Blocked invalid){return false;}
        return mask==required;
    }
}
