package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.DatabaseCoordinator.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OnlineStructureR24.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class OnlineStructureR24AndroidTest {
    static final String LAST="202611241115";
    static final long ORD=TargetIssueResolver.sequenceOrdinalSU1(LAST);
    static void setup(SQLiteDatabase db){
        SchemaR27.ensureR31Observations(db);
        SchemaR27.ensureR31WriteProtocol(db);
        db.execSQL(HistoryImportR27.DDL);
        for(String sql:SchemaR27.sourceRevisionDefinitionsR31())db.execSQL(sql);
        db.execSQL("INSERT OR IGNORE INTO r30_live_source_revision VALUES(1,0)");
        for(String sql:ResearchSchemaR30R1.DDL)db.execSQL(sql);
        ResearchSourceJournalR31.ensureSchemaR31(db);
    }
    static void insert(SQLiteDatabase db,int delta,long lastTime){
        long open=lastTime+delta*60000L;
        Object[] args=new Object[14];
        args[0]=TargetIssueResolver.fromSequenceOrdinalSU1(ORD+delta);
        args[1]=open;args[2]=args[3]=open+100;
        for(int p=0;p<10;p++)args[4+p]=(600+p+delta)%10+1;
        db.execSQL("INSERT INTO draws(issue,open_time,first_seen_at,fetch_time,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10)"
            +" VALUES(?,?,?,?,0,?,?,?,?,?,?,?,?,?,?)",args);
    }
    static String commit(DbStore store,String op,ResearchWriteQueueR27.Batch b,int seq,boolean replay){
        String input=StatsR27.sha256("R24_CONTROLLED_EXPERIMENT"+seq);
        ResearchWriteQueueR27.ImmutableBatch plan=b.prepareR31(op,StatsR27.sha256("page-"+input),
                "r27-live","R24_CONTROLLED",1,input,seq,"R24_CONTROLLED_ONLY");
        WriteClass mode=SCORE.equals(op)?WriteClass.RESEARCH_DATA:WriteClass.LIVE_FREEZE;
        WriteContext context=WriteContext.of(mode,"R27_"+op).withWorkload(plan.opCount,plan.bindBytes,plan.opCount,0,false);
        CommitResultR31<Integer> result=store.coordinatorForResearchR952().runIdempotentAtomicWriteR31(
                context,plan.identityR31,db->{ResearchWriteQueueR27.execute(db,plan,op);return 1;},0);
        assertEquals(replay,result.replay);
        return plan.identityR31.commitKey;
    }
    @Test public void realCoordinatorReceiptsAndNewConnectionUseTheSameTarget()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            String key=experiment(app);
            checks.require(key.length()==64,"Committed exact forecast and reopened both original writes");
            checks.record("syntheticPredraw",key);
            DbStore store=new DbStore(app);try{
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(store.readable()),
                        "Controlled clock and labels. No external future or settlement evidence.");
            }finally{store.close();}
        });
    }

    @Test public void historyAssetTeachesOnlyBeforeTheCurrentTrainPartition()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                var migration=WriteContext.of(WriteClass.MIGRATION,"R24_LIVE_STRUCTURE_PREPARE");
                store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,tx->{
                    tx.execSQL(HistoryImportR27.DDL);
                    HistoryImportR27.ensureR31PublicationSchema(tx);
                    return 0;
                });
                var db=store.readable();
                var reader=new PathArchiveR24.Reader(store,db);
                long last=TargetIssueResolver.sequenceOrdinalSU1("202603110295");
                assertNull(reader.load(last,Long.MAX_VALUE));
                var archive=reader.load(ORD,Long.MAX_VALUE);
                assertNotNull(archive);assertEquals(PathArchiveR24.SEED,archive.identity);
                assertEquals(PathArchiveR24.BUILT,archive.provenance);
                assertEquals(10000,archive.n);assertEquals(6,archive.gaps);
                assertEquals(190,archive.late);assertEquals(last,archive.ordinal[archive.n-1]);
                assertFalse(archive.before(ORD,archive.known[archive.n-1]));
                checks.require(archive.n-archive.lower(8000)==5471,"Verified historical archive with physical gaps");
                checks.record("descriptiveOnly",archive.identity);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "Isolated cursor and packaged archive only. No independent forecast, consent or booking.");
            }finally{store.close();}
        });
    }

    @Test public void currentCalendarComesFromCanonicalRowsAndExpiresOnKnownAtCorrection()throws Exception{
        Field173NativeEvidence.run((app,checks)->{
            DbStore store=new DbStore(app);
            try{
                var writer=store.coordinatorForResearchR952();
                var migration=WriteContext.of(WriteClass.MIGRATION,"R24_LIVE_STRUCTURE_PREPARE");
                long open=System.currentTimeMillis()-800,deadline=open+60_000;
                writer.runAtomicWriteOrThrowF01(migration,db->{
                    setup(db);
                    for(int i=-510;i<=0;i++)insert(db,i,open);
                    return 0;
                });
                var db=store.readable();
                long revision=SchemaR27.liveSourceRevision(db),schema=SchemaR27.liveSourceSchemaVersion(db);
                assertNull(LiveShadowsR27.matchStructure(db,()->true,ORD,deadline,revision,schema));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema+1));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD-1,deadline,revision,schema));
                var current=LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema);
                assertNotNull(current);assertTrue(current.available>300);assertEquals(ORD,current.through);
                assertEquals(StoreR27.loadDatasetThrough(db,RuntimeR27.DATASET_ROWS,LAST).datasetHash,current.source);
                assertEquals(revision,current.revision);
                writer.runAtomicWriteOrThrowF01(migration,db2->{
                    db2.execSQL("UPDATE draws SET first_seen_at=? WHERE issue=?",new Object[]{deadline+1,LAST});
                    return 0;
                });
                long newRevision=SchemaR27.liveSourceRevision(db);
                assertTrue(newRevision>revision);
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,revision,schema));
                assertNull(LiveShadowsR27.matchStructure(db,()->false,ORD,deadline,newRevision,schema));
                checks.require(current.score>0,"Resolved the pending structure from settled positions");
                checks.record("syntheticCalendar",current.seal);
                checks.databaseWithoutTarget("ENGINEERING_SYNTHETIC",RuntimeObservationScopeR341.databaseIdentity(db),
                        "Controlled migration and known-at correction only. No independent future or booking.");
            }finally{store.close();}
        });
    }

    public static String experiment(Context app)throws Exception{
        DbStore store=new DbStore(app);
        String digest;long lastTime;
        WriteContext migration=WriteContext.of(WriteClass.MIGRATION,"R24_LIVE_STRUCTURE_PREPARE");
        try{
            DatabaseCoordinator writer=store.coordinatorForResearchR952();
            writer.runAtomicWriteOrThrowF01(migration,db->{setup(db);return 0;});
            SQLiteDatabase db=store.readable();
            assertTrue(SchemaR27.liveSourceTriggersValid(db));
            assertTrue(ResearchSourceJournalR31.readySchemaR31(db));
            assertEquals("0",AtomLedgerR24AndroidTest.count(db,"draws"));
            lastTime=System.currentTimeMillis()-900;
            writer.runAtomicWriteOrThrowF01(migration,tx->{
                for(int i=-32;i<=0;i++)insert(tx,i,lastTime);
                return 0;
            });
            ReplayDatasetR27 prefix=StoreR27.loadDatasetThrough(db,513,LAST);
            assertEquals(33,prefix.size());
            long revision=SchemaR27.liveSourceRevision(db),schema=SchemaR27.liveSourceSchemaVersion(db);
            Freeze f=new Freeze(prefix,System.currentTimeMillis(),revision,schema);
            assertEquals(ORD+1,f.ordinal);assertEquals(lastTime+60000,f.deadline);
            assertFalse(f.current(db,f.deadline-MARGIN));
            assertFalse(f.current(db,f.prepared-1));
            try{new Freeze(prefix,f.deadline-MARGIN,revision,schema);fail();}catch(IllegalArgumentException expected){}
            ResearchWriteQueueR27.Batch operations=f.batch();
            String freeze=commit(store,FREEZE,operations,1,false);
            commit(store,FREEZE,operations,1,true);
            digest=f.digest;
            try(SQLiteDatabase ro=SQLiteDatabase.openDatabase(db.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                Saved item=saved(ro,f.ordinal);
                assertEquals(freeze,item.key);assertEquals("FROZEN",item.state);
                assertTrue(item.valid(ro,System.currentTimeMillis(),false));
                assertFalse(item.valid(ro,System.currentTimeMillis(),true));
                ResearchWriteQueueR27.Batch reopen=seal(ro,f,System.currentTimeMillis());
                assertNotNull(reopen);commit(store,SEAL,reopen,2,false);
            }
            Saved original=saved(db,ORD+1);
            assertEquals(digest,original.hash);assertTrue(original.valid(db,System.currentTimeMillis(),true));
            assertNull(seal(db,f,System.currentTimeMillis()));
            assertNull(resolve(db,label(db,f.issue),lastTime+61000));
            writer.runAtomicWriteOrThrowF01(migration,tx->{insert(tx,1,lastTime);insert(tx,2,lastTime);return 0;});
            assertFalse(f.current(db,System.currentTimeMillis()));
            assertNull(resolve(db,label(db,f.issue),lastTime+59999));
            ResearchWriteQueueR27.Batch result=resolve(db,label(db,f.issue),lastTime+61000);
            assertNotNull(result);commit(store,SCORE,result,3,false);commit(store,SCORE,result,3,true);
            assertNull(resolve(db,label(db,f.issue),lastTime+62000));
            String missing=TargetIssueResolver.fromSequenceOrdinalSU1(ORD+2);
            commit(store,SCORE,resolve(db,label(db,missing),lastTime+121000),4,false);
            assertEquals("MISSING_FREEZE",saved(db,ORD+2).state);
            assertEquals("MEASURED",saved(db,ORD+1).state);
            try{score(original,label(db,missing));fail();}catch(IllegalArgumentException expected){}
        }finally{store.close();}

        DbStore reopened=new DbStore(app);
        try{
            SQLiteDatabase db=reopened.readable();
            OnlineStructureReadR24 reader=new OnlineStructureReadR24(db,"32/3");
            Map<String,Object> page=reader.read(0,()->true);
            assertEquals(1L,page.get("verified"));assertEquals(1L,page.get("missing"));
            Map<?,?> row=(Map<?,?>)((List<?>)page.get("sourceRecords")).get(1);
            assertEquals(digest,row.get("preDrawHash"));
            assertEquals("VERIFIED_LIVE_STRUCTURE",row.get("status"));
            assertEquals(10,((List<?>)row.get("positions")).size());
            assertEquals(1.0/1764,((Number)row.get("model")).doubleValue(),1e-12);
            assertEquals(.01,((Number)row.get("baseline")).doubleValue(),1e-12);
            assertEquals(0L,new OnlineStructureReadR24(db,"128/2").read(0,()->true).get("verified"));
            String id=TargetIssueResolver.fromSequenceOrdinalSU1(ORD+1);
            reopened.coordinatorForResearchR952().runAtomicWriteOrThrowF01(migration,tx->{
                tx.execSQL("UPDATE draws SET n1=n2,n2=n1 WHERE issue=?",new String[]{id});return 0;
            });
            try{reader.read(0,()->true);fail();}catch(OriginalResearchR24.Changed expected){}
            assertEquals(0L,new OnlineStructureReadR24(db,"32/3").read(0,()->true).get("verified"));
            System.out.println("R24_ONLINE controlled="+digest+" measured=1 missing=1 corrected=0");
        }finally{reopened.close();}
        return digest;
    }
}
