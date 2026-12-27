package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.AtomReplayR27;
import java.util.*;

/** Provenance and model consumption use the same existing short transaction as the actual policy freeze. */
public final class ModelSurfaceStoreR30 {
    private ModelSurfaceStoreR30(){}
    public static final String[] DDL={
        "CREATE TABLE IF NOT EXISTS r30_model_artifact(model_hash TEXT PRIMARY KEY,feature_abi TEXT NOT NULL,weights BLOB NOT NULL,trained_through_ordinal INTEGER NOT NULL,available_at INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS r30_model_surface(target_ordinal INTEGER NOT NULL,position INTEGER NOT NULL,model_hash TEXT NOT NULL,history_hash TEXT NOT NULL,probabilities BLOB NOT NULL,probability_hash TEXT NOT NULL,trained_through_ordinal INTEGER NOT NULL,model_available_at INTEGER NOT NULL,feature_through_ordinal INTEGER NOT NULL,feature_available_at INTEGER NOT NULL,prepared_at INTEGER NOT NULL,frozen_at INTEGER NOT NULL,deadline_at INTEGER NOT NULL,PRIMARY KEY(target_ordinal,position,model_hash,history_hash))",
        "CREATE TABLE IF NOT EXISTS r30_model_call(call_key TEXT PRIMARY KEY,policy_hash TEXT NOT NULL,model_hash TEXT,target_ordinal INTEGER NOT NULL,position INTEGER NOT NULL,status TEXT NOT NULL,reason TEXT NOT NULL,probability_hash TEXT,required_count INTEGER NOT NULL,called_at INTEGER NOT NULL,frozen_at INTEGER)"
    };
    public static void surface(ResearchWriteQueueR27.Batch b,ModelSurfaceProviderR30.Surface s,ModelSurfaceProviderR30.FrozenModelRef ref){
        if(ref!=null&&(!ref.modelHash.equals(s.modelHash)||ref.trainedThroughOrdinal!=s.trainedThroughOrdinal||ref.availableAt!=s.modelAvailableAt))throw new ModelSurfaceProviderR30.Blocked("SURFACE_ARTIFACT_VERSION_MISMATCH");
        if(ref!=null)b.add("INSERT OR IGNORE INTO r30_model_artifact VALUES(?,?,?,?,?)",ref.modelHash,AtomNetSessionR30.ABI,ref.storedWeightsR31(),ref.trainedThroughOrdinal,ref.availableAt);
        b.add("INSERT OR IGNORE INTO r30_model_surface VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",s.targetOrdinal,s.position,s.modelHash,s.historyHash,StoreR27.pack(s.probabilities()),s.probabilityHash,s.trainedThroughOrdinal,s.modelAvailableAt,s.featureThroughOrdinal,s.featureAvailableAt,s.preparedAt,s.frozenAt,s.deadlineAt);
    }
    static final class Prepared {
        final Map<Long,ModelSurfaceProviderR30.Surface> rows=new HashMap<>();final Map<Long,String> blocked=new HashMap<>();
        final Map<String,ModelSurfaceProviderR30.FrozenModelRef> models=new HashMap<>();
        BoardArchiveR24.Archive archive=new BoardArchiveR24.Archive();
        int beforeRow=Integer.MAX_VALUE;
        void bind(FeatureCacheR27 cache){
            cache.bindModelSurfaces(archive.bind(ModelSurfaceProviderR30.source(rows,blocked),beforeRow));
        }

        // Preserve the complete publication even when a scalar policy
        // actually used only one site. Keep its real call mask separate.
        private java.lang.ref.WeakReference<ResearchWriteQueueR27.Batch> written;
        private long targetWritten=Long.MIN_VALUE;
        void preserve(ResearchWriteQueueR27.Batch batch,int row,long target){
            if(written!=null&&written.get()==batch&&target==targetWritten)return;
            var all=new ModelSurfaceProviderR30.Surface[10];
            for(int pos=1;pos<=10;pos++){
                var s=rows.get(ModelSurfaceProviderR30.key(row,pos));
                if(s==null)throw new ModelSurfaceProviderR30.Blocked("R35_INCOMPLETE_PUBLICATION");
                if(s.targetOrdinal!=target||s.position!=pos||s.featureThroughOrdinal!=target-1
                        ||pos>1&&!BoardNeuralR24.same(all[0],s))
                    throw new ModelSurfaceProviderR30.Blocked("R24_SURFACE_CROSS_TARGET");
                all[pos-1]=s;
            }
            var ref=models.get(all[0].modelHash);
            if(ref==null||!ref.modelHash.equals(all[0].modelHash)||ref.availableAt!=all[0].modelAvailableAt
                    ||ref.trainedThroughOrdinal!=all[0].trainedThroughOrdinal)
                throw new ModelSurfaceProviderR30.Blocked("R35_INCONSISTENT_PUBLICATION");
            byte[] storage=ref.storedWeightsR31();
            for(int i=0;i<all.length;i++)surface(batch,all[i],i==0?ref:null);
            batch.guardAfter(db->AtomBoardR35.check(db,ref,target,all[0].historyHash,all,storage));
            written=new java.lang.ref.WeakReference<>(batch);targetWritten=target;
        }
    }
    static Prepared archived(SQLiteDatabase ro,ReplayDatasetR27 data){
        return BoardArchiveR24.load(ro,data);
    }
    public static void bindHistorical(SQLiteDatabase ro,FeatureCacheR27 cache){archived(ro,cache.data).bind(cache);}
    static Prepared prepareLive(Prepared original,FeatureCacheR27 cache,long deadline,
            ModelSurfaceProviderR30.FrozenModelRef ref,boolean fixed){
        Prepared p=new Prepared();
        int row=cache.data.size()-1;
        int copied=0;
        if(ref!=null)for(Map.Entry<Long,ModelSurfaceProviderR30.Surface> entry:original.rows.entrySet()){
            if((copied++&63)==0)ExecutionBudgetR26.poll();
            ModelSurfaceProviderR30.Surface surface=entry.getValue();
            if(surface.targetOrdinal!=cache.data.ordinals[row]&&(!fixed||ref!=null&&ref.modelHash.equals(surface.modelHash)))
                p.rows.put(entry.getKey(),surface);
        }
        if(ref!=null){
            if(fixed)original.archive.restore(p.rows,ref.modelHash,cache.data.ordinals[row]);
            else {p.archive=original.archive;p.beforeRow=row;}
        }
        p.blocked.putAll(original.blocked);
        long observedAt=System.currentTimeMillis();
        AtomReplayR27.VisibleFrame visible=ref==null?null:AtomReplayR27.buildAsOf(cache.data,row,observedAt);
        ModelSurfaceProviderR30.FrozenNetwork net=null;
        int complete=0;
        for(int pos=1;pos<=10;pos++){
            long key=ModelSurfaceProviderR30.key(row,pos);
            try{
                if(ref==null)throw new ModelSurfaceProviderR30.Blocked(fixed
                    ?"WAIT_PREREGISTERED_FROZEN_MODEL":"ATOMNET_NOT_TRAINED");
                if(visible==null||visible.frame.values[pos-1]==null)
                    throw new ModelSurfaceProviderR30.Blocked("INSUFFICIENT_VISIBLE_FEATURE_HISTORY");
                AtomReplayR27.Frame frame=visible.frame;
                double[] x=AtomNetR27.positionedInput(AtomReplayR27.features(frame.values[pos-1],frame.present[pos-1],true),pos);
                long now=System.currentTimeMillis();
                ModelSurfaceProviderR30.Pit pit=new ModelSurfaceProviderR30.Pit(cache.data.ordinals[row],
                    cache.data.ordinals[row-1],pos,visible.historyHash,x,visible.lastKnownAt,now,now,deadline);
                if(net==null)net=new ModelSurfaceProviderR30.FrozenNetwork(ref);
                var surface=net.predict(pit).surface;
                p.rows.put(key,surface);p.blocked.remove(key);complete++;
            }catch(RuntimeException invalid){
                if(invalid instanceof BudgetTokenSU1.Yield||invalid instanceof java.util.concurrent.CancellationException)throw invalid;
                p.blocked.put(key,invalid.getMessage());
            }
        }
        if(complete==10)p.models.put(ref.modelHash,ref);
        else for(int pos=1;pos<=10;pos++){
            long key=ModelSurfaceProviderR30.key(row,pos);
            p.rows.remove(key);
            p.blocked.putIfAbsent(key,"TEN_POSITIONS_REQUIRE_ONE_PUBLICATION");
        }
        p.bind(cache);
        return p;
    }
    static void calls(ResearchWriteQueueR27.Batch b,String policy,PolicySpecR27 spec,long target,FeatureCacheR27 cache,Prepared prepared,boolean valid,String reason){
        int count=Integer.bitCount(spec.ast.modelPositions);if(count==0)return;int row=cache==null?-1:cache.data.size()-1;long now=System.currentTimeMillis();
        var expected=valid?new ModelSurfaceProviderR30.Surface[10]:null;
        for(int pos=1;pos<=10;pos++)if((spec.ast.modelPositions&(1<<(pos-1)))!=0){
            ModelSurfaceProviderR30.Surface s=cache==null?null:cache.modelSurface(row,pos);
            if(valid){
                if(s==null||s.position!=pos||s.targetOrdinal!=target||s.frozenAt>now)
                    throw new ModelSurfaceProviderR30.Blocked("R35_CALL_INPUT_MISSING");
                expected[pos-1]=s;
                if(prepared==null)surface(b,s,null);
                else{
                    if(prepared.rows.get(ModelSurfaceProviderR30.key(row,pos))!=s)
                        throw new ModelSurfaceProviderR30.Blocked("R24_SURFACE_CALL_DRIFT");
                    prepared.preserve(b,row,target);
                }
                b.add("INSERT OR IGNORE INTO r30_model_call SELECT ?,?,?,?,?,'MATCHED','',?,?,?,frozen_at FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=? AND status='FROZEN'",
                        "MATCHED:"+policy+":"+target+":"+pos,policy,s.modelHash,target,pos,s.probabilityHash,count,now,policy,target);
            }else{
                String why=s==null&&cache!=null?cache.modelBlockReason(row,pos):reason;if(why==null||why.isEmpty())why="POLICY_PREDICTION_UNAVAILABLE";
                String key="BLOCKED:"+policy+":"+target+":"+pos+":"+now+":"+StatsR27.sha256(why);
                b.add("INSERT OR IGNORE INTO r30_model_call VALUES(?,?,?,?,?,'BLOCKED',?,?,?,?,NULL)",key,policy,s==null?null:s.modelHash,target,pos,why,s==null?null:s.probabilityHash,count,now);
            }
        }
        if(valid)b.guardAfter(db->checkCalls(db,policy,target,expected,count,now));
    }

    // The live owner installs idx_r31_mainline_model_call. Check the actual
    // AST sites, including extraneous matches, separately from the ten inputs.
    private static int checkCalls(SQLiteDatabase db,String policy,long target,
            ModelSurfaceProviderR30.Surface[] expected,int count,long called){
        String sql="SELECT c.position,c.call_key,c.model_hash,c.probability_hash,c.required_count,"
                +"c.called_at,c.frozen_at,f.deadline_at FROM r30_model_call c LEFT JOIN r27_live_frozen f "
                +"ON f.policy_hash=c.policy_hash AND f.target_ordinal=c.target_ordinal "
                +"AND f.frozen_at=c.frozen_at AND f.status='FROZEN' "
                +"WHERE c.policy_hash=? AND c.target_ordinal=? AND c.status='MATCHED' LIMIT 11";
        int seen=0;
        try(Cursor c=db.rawQuery(sql,new String[]{policy,Long.toString(target)})){
            while(c.moveToNext()){
                int pos=c.getInt(0);
                if(pos<1||pos>10||(seen&(1<<(pos-1)))!=0)return -1;
                var s=expected[pos-1];
                if(s==null||!("MATCHED:"+policy+":"+target+":"+pos).equals(c.getString(1))
                        ||!s.modelHash.equals(c.getString(2))||!s.probabilityHash.equals(c.getString(3))
                        ||c.getInt(4)!=count||c.getLong(5)<s.frozenAt||c.getLong(5)>called
                        ||c.getLong(6)<called||c.isNull(7)
                        ||c.getLong(6)>=s.deadlineAt||c.getLong(7)!=s.deadlineAt)return -1;
                seen|=1<<(pos-1);
            }
        }
        return Integer.bitCount(seen)==count?0:-1;
    }
    static long count(SQLiteDatabase db,String sql){try(Cursor c=db.rawQuery(sql,null)){if(!c.moveToFirst())throw new IllegalStateException("MODEL_METRIC_UNAVAILABLE");return c.getLong(0);}}
    public static Map<String,Object> report(SQLiteDatabase db){return ModelConsumptionCensusR30R1.report(db);}
}
