package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ModelSurfaceProviderR30.*;

/**
 * The first valid edge for position i need not belong to the first
 * complete publication of all ten positions. Preserve single-position
 * replay semantics and bind a separate coherent view for board consumers.
 * Read one target at a time, without sorting a model BLOB ten times.
 */
final class BoardArchiveR24 {
    private BoardArchiveR24(){}
    private static final int K=10;
    static final class Bound implements Source {
        final Source single;
        private final Map<Integer,Surface[]> routed;
        final Source joint;
        Bound(Source base,Map<Integer,Surface[]> overrides,int beforeRow){
            single=base;
            // Published arrays belong to a sealed Builder. A live placeholder
            // must always resolve the newly prepared row, never an old target.
            routed=overrides;
            joint=new Source(){
                public Surface at(int row,int pos){
                    Surface[] a=row<beforeRow?routed.get(row):null;
                    return a==null?single.at(row,pos):a[pos-1];
                }
                public String reason(int row,int pos){return single.reason(row,pos);}
            };
        }
        public Surface at(int row,int pos){return single.at(row,pos);}
        public String reason(int row,int pos){return single.reason(row,pos);}
    }

    static final class Archive {
        private final Map<Integer,Surface[]> chosen=new HashMap<>();
        private final Map<String,Map<Long,Surface>> additional=new HashMap<>();
        Source bind(Source base,int beforeRow){
            return chosen.isEmpty()?base:new Bound(base,chosen,beforeRow);
        }
        void restore(Map<Long,Surface> dst,String model,long target){
            var supplement=additional.get(model);
            if(supplement==null)return;
            int i=0;
            for(var e:supplement.entrySet()){
                if((i++&63)==0)ExecutionBudgetR26.poll();
                var s=e.getValue();
                if(s.targetOrdinal!=target&&model.equals(s.modelHash))dst.put(e.getKey(),s);
            }
        }
    }
    private static final class Cohort {
        final Surface[] cells=new Surface[K];
        long closed;
        int count;
        Surface first;
        boolean mixed;
        void accept(Surface s){
            if(cells[s.position-1]!=null||first!=null&&!BoardNeuralR24.same(first,s))mixed=true;
            if(first==null)first=s;
            cells[s.position-1]=s;
            closed=Math.max(closed,s.frozenAt);count++;
        }
        boolean earlier(Cohort old){
            if(count!=K||mixed)return false;
            return old==null||closed<old.closed||closed==old.closed&&first.modelHash.compareTo(old.first.modelHash)<0;
        }
    }
    private static final class Builder {
        final ModelSurfaceStoreR30.Prepared out=new ModelSurfaceStoreR30.Prepared();
        final Map<String,Cohort> models=new HashMap<>();
        int active=-1;
        void closeRow(){
            if(active<0)return;
            Cohort best=null;
            for(Cohort c:models.values())if(c.earlier(best))best=c;
            if(best!=null)for(int j=1;j<=K;j++){
                if(out.rows.get(key(active,j))!=best.cells[j-1]){
                    out.archive.chosen.put(active,best.cells);break;
                }
            }
            models.clear();active=-1;
        }
        void accept(int row,Surface s){
            if(active!=row){closeRow();active=row;}
            long k=key(row,s.position);
            Surface old=out.rows.putIfAbsent(k,s);
            if(old!=null)out.archive.additional.computeIfAbsent(s.modelHash,m->new HashMap<>()).put(k,s);
            else out.blocked.remove(k);
            models.computeIfAbsent(s.modelHash,h->new Cohort()).accept(s);
        }
    }
    private static FrozenModelRef model(SQLiteDatabase db,String hash){
        try(var c=db.rawQuery("SELECT feature_abi,weights,trained_through_ordinal,available_at "+
                "FROM r30_model_artifact WHERE model_hash=?",new String[]{hash})){
            if(!c.moveToFirst()||!AtomNetSessionR30.ABI.equals(c.getString(0)))
                throw new Blocked("ARCHIVED_FEATURE_ABI");
            return FrozenModelRef.archived(db,hash,c.getBlob(1),c.getLong(2),c.getLong(3));
        }
    }
    private static void propagate(RuntimeException failure){
        if(failure instanceof BudgetTokenSU1.Yield||failure instanceof java.util.concurrent.CancellationException)
            throw failure;
    }
    static ModelSurfaceStoreR30.Prepared load(SQLiteDatabase db,ReplayDatasetR27 data){
        var collector=new Builder();
        var p=collector.out;
        if(data.size()==0)return p;
        // Remember only verified timestamps. No full network is retained
        // for each issue. The current model is prepared separately.
        Map<String,long[]> verified=new HashMap<>();
        Map<Long,Integer> indices=new HashMap<>();
        for(int i=0;i<data.size();i++){
            if((i&63)==0)ExecutionBudgetR26.poll();
            indices.put(data.ordinals[i],i);
        }
        String sql="SELECT target_ordinal,position,model_hash,history_hash,"+
                "CASE WHEN typeof(probabilities)='blob' AND length(probabilities)=80 THEN probabilities END,"+
                "probability_hash,trained_through_ordinal,model_available_at,feature_through_ordinal,"+
                "feature_available_at,prepared_at,frozen_at,deadline_at FROM r30_model_surface "+
                "WHERE target_ordinal>=? AND target_ordinal<=? "+
                "ORDER BY target_ordinal,position,frozen_at,model_hash,history_hash";
        String[] range={Long.toString(data.ordinals[0]),Long.toString(data.ordinals[data.size()-1])};
        int last=-1,read=0;
        String history=null;
        try(var c=db.rawQuery(sql,range)){
            while(c.moveToNext()){
                if((read++&15)==0)ExecutionBudgetR26.poll();
                int pos=c.getInt(1);Integer row=indices.get(c.getLong(0));
                if(row==null||pos<1||pos>K)continue;
                long k=key(row,pos);
                if(row!=last){last=row;history=historyHash(data,last);}
                if(!history.equals(c.getString(3))){
                    if(!p.rows.containsKey(k))p.blocked.put(k,"ARCHIVED_HISTORY_MISMATCH");
                    continue;
                }
                try{
                    if(c.isNull(4))throw new Blocked("ARCHIVED_PROBABILITY_WIDTH");
                    String hash=c.getString(2);
                    long[] stamp=verified.get(hash);
                    if(stamp==null){
                        FrozenModelRef m=model(db,hash);
                        stamp=new long[]{m.trainedThroughOrdinal,m.availableAt};
                        verified.put(m.modelHash,stamp);
                    }
                    if(stamp[0]!=c.getLong(6)||stamp[1]!=c.getLong(7))
                        throw new Blocked("ARCHIVED_ARTIFACT_BOUNDARY_MISMATCH");
                    var surface=archived(hash,history,StoreR27.unpack(c.getBlob(4)),c.getLong(0),
                            stamp[0],stamp[1],c.getLong(8),c.getLong(9),pos,c.getLong(10),c.getLong(11),c.getLong(12));
                    if(!surface.probabilityHash.equals(c.getString(5)))throw new Blocked("ARCHIVED_PROBABILITY_HASH");
                    collector.accept(row,surface);
                }catch(RuntimeException invalid){
                    propagate(invalid);
                    if(!p.rows.containsKey(k)){
                        boolean waiting=FailureDispositionR31.classify(invalid).disposition==FailureDispositionR31.Disposition.DEPENDENCY;
                        p.blocked.put(k,(waiting?"UNAVAILABLE_ARCHIVED_SURFACE:":"INVALID_ARCHIVED_SURFACE:")+invalid.getMessage());
                    }
                }
            }
        }catch(RuntimeException interrupted){
            propagate(interrupted);
            // A cursor that stopped mid-scan cannot certify an earliest
            // complete set. Do not publish a partial arbitrary selection.
            var empty=new ModelSurfaceStoreR30.Prepared();
            empty.blocked.put(-1L,"MODEL_SCHEMA_UNAVAILABLE");
            return empty;
        }
        collector.closeRow();
        return p;
    }
}
