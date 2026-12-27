package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PinColdR24AndroidTest.*;

public final class AtomSource35Test {
    static void publish(SQLiteDatabase w,ReplayDatasetR27 d,long revision)throws Exception{
        var b=new ResearchWriteQueueR27.Batch();long at=System.currentTimeMillis();
        ResearchInputPinR30R1.append(b,d,revision,at);
        ReplayKnowledgeStoreR31.appendR31(b,d,revision,"NEW_INPUT_PINNED",at);
        b.add("INSERT INTO r27_replay_dataset VALUES(?,?,?,?,?,?,?,?)",d.datasetHash,d.issues[0],
            d.issues[d.size()-1],d.size(),d.segments(),SplitR27.of(d,null).describe(),at,1);
        apply(w,b);
    }
    static ReplayDatasetR27 load(SQLiteDatabase w,int size)throws Exception{
        schema(w);
        w.beginTransaction();
        try{
            for(String ddl:AtomNetStoreR30.DDL)w.execSQL(ddl);
            for(String ddl:AtomNetPublicationR31.DDL)w.execSQL(ddl);
            AtomInputStoreR24.install(w);
            for(int k=0;k<size;k++){
                long ordinal=720L*3000+k;
                String issue=com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
                long at=com.ethk3.novaonepro.research.slowstage.StageClock.due(issue);
                int[] draw=ReplayDatasetR27.randomPermutation(new StatsR27.SplitMix(k+1));
                insert(w,new ReplayDatasetR27.Row(issue,ordinal,draw,at,at+120,
                        ReplayDatasetR27.READER_ABI_R35,"DRAW_FIRST_SEEN"));
            }
            w.setTransactionSuccessful();
        }finally{w.endTransaction();}
        return StoreR27.loadDataset(w,size);
    }
    static ReplayDatasetR27 old(ReplayDatasetR27 original,boolean miss){
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        int start=SplitR27.of(original,null).selectFrom;
        for(int k=0;k<original.size();k++){
            var raw=original.rowR31(k);
            rows.add(new ReplayDatasetR27.Row(raw.issue,raw.ordinal,raw.numbers,miss&&k==start?-1:raw.openTime,
                miss&&k==start?-1:raw.knownAt,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    @Test public void independentSuccessorUnblocksOnlyColdOwnerAndReopensAllTenPositions()throws Exception{
        for(boolean miss:new boolean[]{true,false}){
            File f=ColdPinR24AndroidTest.file();
            try{
                ReplayDatasetR27 current,earlier;long revision;
                try(var w=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    current=load(w,80);earlier=old(current,miss);
                    revision=SchemaR27.liveSourceRevision(w);
                    assertEquals(miss,AtomSourceR35.newClockAvailable(w,earlier));
                    assertFalse(AtomSourceR35.newClockAvailable(w,current));
                    publish(w,earlier,revision);
                    publish(w,current,revision);
                }
                String planHash;
                AtomNetSessionR30 state;
                try(var r=SQLiteDatabase.openOrCreateDatabase(f,null);
                    var before=new FeatureCacheR27(earlier);var ready=new FeatureCacheR27(current)){
                    before.attachReadbackR24(ReplayPinReadbackR24.verify(r,earlier,revision,false));
                    if(miss)assertThrows(IllegalStateException.class,()->AtomSourceR35.cold(r,earlier,before,ready));
                    ready.attachReadbackR24(ReplayPinReadbackR24.verify(r,current,revision));
                    var choice=AtomSourceR35.cold(r,earlier,before,ready);
                    assertEquals(miss?current.datasetHash:earlier.datasetHash,choice.plan.source);
                    state=AtomNetSessionR30.rankedR24(choice.plan,choice.revision);
                    assertTrue(AtomInputStoreR24.admitted(r,state));
                    planHash=choice.plan.planHash;
                    var batch=new ResearchWriteQueueR27.Batch();
                    AtomInputStoreR24.begin(batch,choice.plan,state,System.currentTimeMillis());
                    AtomInputStoreR24.guard(batch,state);apply(r,batch);
                    if(miss){
                        Map<String,Object> altered=new HashMap<>(ready.readbackR24());
                        altered.put("originalRecordedAt",((Number)altered.get("originalRecordedAt")).longValue()+1);
                        ready.attachReadbackR24(altered);
                        assertThrows(IllegalStateException.class,()->AtomSourceR35.cold(r,earlier,before,ready));
                    }
                }
                try(var r=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    var saved=AtomNetStoreR30.dataset(r,state.datasetHash);
                    var p=AtomInputStoreR24.reopen(r,saved,state);
                    assertEquals(planHash,p.planHash);
                    assertEquals(10,p.frame(0).frame.rows());
                    assertArrayEquals(earlier.originalBytesR31(),
                        ResearchInputPinR30R1.loadCurrentResult(r,earlier.datasetHash).pin.data.originalBytesR31());
                    assertEquals(2,Integer.parseInt(AtomLedgerR24AndroidTest.count(r,"r27_replay_dataset")));
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void unrelatedDirtyChangedOrInvertedClockNeverTriggersARebuild()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var fresh=load(db,80);var legacy=old(fresh,true);
            int first=SplitR27.of(legacy,null).selectFrom;
            assertTrue(AtomSourceR35.newClockAvailable(db,legacy));
            for(String sql:new String[]{"dirty=1","dirty=0,first_seen_at=open_time-1",
                    "first_seen_at=open_time+100,n1=99","open_time=NULL"}){
                db.execSQL("UPDATE draws SET "+sql+" WHERE issue=?",new Object[]{legacy.issues[first]});
                assertFalse(AtomSourceR35.newClockAvailable(db,legacy));
            }
        }
    }
}
