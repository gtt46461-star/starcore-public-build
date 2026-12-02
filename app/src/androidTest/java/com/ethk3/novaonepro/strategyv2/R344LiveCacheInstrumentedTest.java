package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Field173NativeEvidence;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.Arrays;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class R344LiveCacheInstrumentedTest {
    @Test public void sourceRevisionAndPITIdentityControlRollingLiveReuse() throws Exception {
        Field173NativeEvidence.run((app, checks) -> {
            DbStore store=new DbStore(app);
            RuntimeR27 runtime=new RuntimeR27(store,"R344-live-cache-"+UUID.randomUUID());
            try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                db.execSQL("CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty INTEGER,n1 INTEGER,n2 INTEGER,"
                        +"n3 INTEGER,n4 INTEGER,n5 INTEGER,n6 INTEGER,n7 INTEGER,n8 INTEGER,n9 INTEGER,n10 INTEGER,"
                        +"open_time INTEGER,first_seen_at INTEGER)");
                ReplayDatasetR27 supply=ReplayDatasetR27.synthetic(5001,924L,null);
                long start=TargetIssueResolver.sequenceOrdinalSU1("202611250001");
                db.beginTransaction();
                try {
                    for(int i=0;i<4999;i++) insert(db,supply,start,i);
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                ResearchPoolR27.Worker worker=runtime.pool.new Worker(db,"CACHE_PROVENANCE_FIXTURE");
                runtime.operatorAbiHash=StatsR27.sha256("R344_ROLLING_OPERATOR_FIXTURE");
                FeatureCacheR27 prefix=runtime.liveCacheWithPlaceholder(worker,start+4998,1,1);
                probabilities(prefix);
                long maxSampledHeap=sampleStorageR344(prefix,checks);
                checks.require(prefix==runtime.liveCacheWithPlaceholder(worker,start+4998,1,1),
                        "Same snapshot, ABI, source revision and schema reuse the live owner");

                insert(db,supply,start,4999);
                FeatureCacheR27 expanded=runtime.liveCacheWithPlaceholder(worker,start+4999,2,1);
                checks.require(prefix!=expanded,"Appended input has its own cache");
                exactProbabilities(expanded, checks,"4999 to 5000 bit-for-bit");
                double[] priorCross=finiteLeaf(expanded,"cross",0,3,2);
                double[] priorRepeat=finiteLeaf(expanded,"repeat",5,0,0);
                checks.require(priorCross.length==50010 && priorRepeat.length==50010,
                        "Previous immutable finite-lag leaves were available");
                try(FeatureCacheR27 appendedReference=new FeatureCacheR27(expanded.data)){
                    checks.require(Arrays.equals(priorCross,appendedReference.leaf("cross",0,3,2))
                                    && Arrays.equals(priorRepeat,appendedReference.leaf("repeat",5,0,0)),
                            "Every finite-lag value from 4999 to 5000 equalled a full causal rebuild");
                }
                maxSampledHeap=Math.max(maxSampledHeap,sampleStorageR344(expanded,checks));
                insert(db,supply,start,5000);
                FeatureCacheR27 rolled=runtime.liveCacheWithPlaceholder(worker,start+5000,3,1);
                checks.require(rolled!=expanded&&rolled.data.ordinals[0]==start+1,
                        "Expired leading input is excluded by the original 5000-row boundary");
                long rollingStarted=System.nanoTime();
                double[] rollingCross=finiteLeaf(rolled,"cross",0,3,2);
                double[] rollingRepeat=finiteLeaf(rolled,"repeat",5,0,0);
                long rollingElapsed=System.nanoTime()-rollingStarted;
                long fullElapsed;
                try(FeatureCacheR27 full=new FeatureCacheR27(rolled.data)){
                    long fullStarted=System.nanoTime();
                    double[] fullCross=full.leaf("cross",0,3,2);
                    double[] fullRepeat=full.leaf("repeat",5,0,0);
                    fullElapsed=System.nanoTime()-fullStarted;
                    checks.require(Arrays.equals(rollingCross,fullCross)&&Arrays.equals(rollingRepeat,fullRepeat),
                            "Every rolling row of both finite-lag leaves equalled a full causal rebuild");
                    maxSampledHeap=Math.max(maxSampledHeap,sampleStorageR344(full,checks));
                }
                java.util.Map<String,Object> usage=rolled.memorySnapshotR31();
                checks.require(((Number)usage.get("rollingCopiedLeafRowsR344")).longValue()==9995L,
                        "Only verified overlapping rows with every lag input present were copied");
                checks.record("rollingCopiedLeafRows",usage.get("rollingCopiedLeafRowsR344"));
                checks.record("liveComparisonNanos",usage.get("liveComparisonNanosR344"));
                checks.record("rollingLeafReadNanos",rollingElapsed);
                checks.record("fullLeafReadNanos",fullElapsed);
                checks.record("measuredOutputValues",rollingCross.length+rollingRepeat.length);
                exactProbabilities(rolled, checks,"Stateful family rebuilt on the same 5000 rows bit-for-bit");
                maxSampledHeap=Math.max(maxSampledHeap,sampleStorageR344(rolled,checks));

                String repaired=TargetIssueResolver.fromSequenceOrdinalSU1(start+2700);
                db.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new String[]{repaired});
                FeatureCacheR27 corrected=runtime.liveCacheWithPlaceholder(worker,start+5000,4,1);
                checks.require(!corrected.data.datasetHash.equals(rolled.data.datasetHash),
                        "Correction at the same head changes the source and cache");
                checks.require(((Number)corrected.memorySnapshotR31().get("rollingOverlapRowsR344")).intValue()==0,
                        "An old number changed so no prior rolling block is eligible");
                exactProbabilities(corrected,checks,"Corrected original between identical heads");

                db.execSQL("UPDATE draws SET first_seen_at=first_seen_at+100 WHERE issue=?",new String[]{repaired});
                FeatureCacheR27 timeChanged=runtime.liveCacheWithPlaceholder(worker,start+5000,5,1);
                checks.require(!timeChanged.data.datasetHash.equals(corrected.data.datasetHash),
                        "Knowledge timestamp changes the causal source while the numbers remain the same");
                FeatureCacheR27 revised=runtime.liveCacheWithPlaceholder(worker,start+5000,6,1);
                checks.require(revised!=timeChanged,"Source revision change releases old cache ownership");
                FeatureCacheR27 newSchema=runtime.liveCacheWithPlaceholder(worker,start+5000,6,2);
                checks.require(newSchema!=revised,"Source schema changes invalidate cache ownership");
                runtime.operatorAbiHash=StatsR27.sha256("ENGINEERING_FIXTURE_ABI_CHANGE");
                FeatureCacheR27 abi=runtime.liveCacheWithPlaceholder(worker,start+5000,6,2);
                checks.require(abi!=newSchema,"ABI changes cannot reuse a prior family stream");
                exactProbabilities(abi,checks,"Changed ABI rebuilt identical inputs through original algorithm");
                runtime.invalidateTaskDraftR31("r27-live");
                checks.require(abi!=runtime.liveCacheWithPlaceholder(worker,start+5000,6,2),
                        "Revoked compute state is actually discarded");
                checks.database("ENGINEERING_SYNTHETIC",TargetIssueResolver.fromSequenceOrdinalSU1(start+5001),
                        start+5000,abi.data.datasetHash);
                checks.record("datasetHash",abi.data.datasetHash);
                checks.record("maxSampledHeapBytes",maxSampledHeap);
                checks.record("processHeapLimitBytes",Runtime.getRuntime().maxMemory());
                checks.record("sampledHeapPoints",4);
                checks.record("roles","r27-live source identity and 10-position numerical equivalence");
            }finally{
                runtime.close();
                checks.require(runtime.pool.awaitResourcesTerminatedR31(5000L),"Trial worker and readers terminated");
                checks.require(runtime.releaseTerminatedCachesR31(),"Live and shared cache ownership is released");
                store.close();
            }
        });
    }

    private static long sampleStorageR344(FeatureCacheR27 cache,Field173NativeEvidence.Checks checks) {
        java.util.Map<String,Object> usage=cache.memorySnapshotR31();
        java.util.Map<?,?> shared=(java.util.Map<?,?>)usage.get("sharedStore");
        checks.require(((Number)usage.get("rawCacheBytes")).longValue()
                        <=((Number)usage.get("rawCacheCapacityBytes")).longValue(),"Raw cache remained within its byte budget");
        checks.require(((Number)shared.get("declaredBytes")).longValue()
                        <=((Number)shared.get("capacityBytes")).longValue(),"Shared backing remained within its byte budget");
        var memory=cache.memoryBudgetR31().sample();
        long used=((Number)memory.get("heapUsedBytes")).longValue();
        checks.require(used>0 && used<=((Number)memory.get("maxHeapBytes")).longValue(),
                "Measured process heap remained within the runtime allocation limit");
        return used;
    }

    private static void insert(SQLiteDatabase db,ReplayDatasetR27 values,long first,int i) {
        Object[] row=new Object[13];
        row[0]=TargetIssueResolver.fromSequenceOrdinalSU1(first+i);
        for(int p=0;p<10;p++)row[1+p]=values.draws[i][p];
        row[11]=1795500000000L+60000L*i;
        row[12]=(Long)row[11]+100L;
        db.execSQL("INSERT INTO draws VALUES(?,0,?,?,?,?,?,?,?,?,?,?,?,?)",row);
    }

    private static double[] finiteLeaf(FeatureCacheR27 owner,String kind,int position,int a,int b){
        try(SharedFeatureStoreR31.Reader read=owner.acquireLeafR31(kind,position,a,b)){
            double[] out=new double[read.length()];
            read.copyTo(out,0);
            return out;
        }
    }

    private static double[][] probabilities(FeatureCacheR27 cache) {
        double[][] result=new double[10][];
        for(int position=1;position<=10;position++){
            PolicySpecR27 p=new PolicySpecR27(PolicyAstR27.leaf("family",12),position,
                    PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,null);
            result[position-1]=ReplayEvaluatorR27.predictNext(p,cache,1.0);
        }
        return result;
    }

    private static void exactProbabilities(FeatureCacheR27 candidate,Field173NativeEvidence.Checks checks,
                                           String reason) {
        try(FeatureCacheR27 reference=new FeatureCacheR27(candidate.data)){
            checks.require(Arrays.deepEquals(probabilities(reference),probabilities(candidate)),reason);
        }
    }
}
