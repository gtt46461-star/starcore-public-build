package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import java.util.*;
import java.nio.file.*;
import java.util.function.Supplier;

import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.R343TypedRuleDonorAndroidTest.*;

/** Off-device synthetic calendar. Production task, actual writer, SQLite,
 * JNI artifact store and immutable production checkpoint decoder. */
public final class AtomOwnerR35Host {
    static String value(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){assertTrue(sql,c.moveToFirst());return c.getString(0);}
    }
    static int count(SQLiteDatabase db,String table){
        return Integer.parseInt(value(db,"SELECT COUNT(*) FROM "+table));
    }
    static ResearchPoolR27.Outcome step(DbStore store,RuntimeR27 rt,ResearchPoolR27.Task task)throws Exception{
        R344B05CheckpointNativeTest.drainWriter(store);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim(store,task.id()));
        try(var read=SQLiteDatabase.openDatabase(store.readable().getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            return task.step(rt.pool().new Worker(read,"R35-ATOM-OWNER"));
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
    static String issue(long ordinal){return TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);}
    static Models.Draw draw(long ordinal){
        Models.Draw d=new Models.Draw();
        d.issue=issue(ordinal);d.openTime=StageClock.due(d.issue);d.fetchTime=d.openTime+200L;
        for(int k=0;k<10;k++)d.numbers[k]=1+(int)((k*3+ordinal)%10);
        return d;
    }
    static void prepare(DbStore store)throws Exception{
        var context=DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,"R35_SYNTHETIC_ATOM_OWNER");
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(context,w->{
            RuntimeSchemaR26.ensure(w);SchemaR27.ensure(w);
            for(String ddl:EvolutionPublicationStoreR31.DDL)w.execSQL(ddl);
            return 0;
        });
        SchemaDomainCoordinatorR926.prepareResearchFunnelR344(store.readable(),store.coordinatorForResearchR952(),()->false);
        // Mirror the lifecycle owner. A bare DatasetTask alone does not install
        // the original CAS graph, in which case immutable hot files cannot spill.
        var read=store.readable();
        for(int i=0;i<400&&!LifecycleSchemaR31.ready(read);i++){
            final var result=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                    DatabaseCoordinator.WriteContext.of(DatabaseCoordinator.WriteClass.MIGRATION,
                            "R31_LIFECYCLE_SCHEMA_UNIT"),w->LifecycleSchemaR31.advanceWithinMigration(w).ready);
            if(i%25==0)System.out.println("ATOM_OWNER lifecycleUnit="+i+" ready="+result);
        }
        assertTrue(LifecycleSchemaR31.ready(read));
        assertTrue(CheckpointGcStoreR31.ready(read));
        // Start with a stale historical head. Never register a window until
        // after the actual online feed is available.
        // The historical fixture intentionally has no HTTP origin. Leave
        // a full independent live suffix to be acquired after publication.
        // No row imported by the trainer can enter this decision as a
        // reconstructed HTTP observation.
        long end=CalendarUseR35Host.nowOrdinal()-4-R36AnalysisHistoryPolicyR364.MAX_FROZEN_HISTORY;
        List<Models.Draw> history=new ArrayList<>();
        for(long n=end-3L*SplitR27.BLOCK+1;n<=end;n++)history.add(draw(n));
        assertEquals(0,count(store.readable(),"draws"));
        assertEquals(3*SplitR27.BLOCK,R344B05CheckpointNativeTest.saveHistory(store,history));
        var d=StoreR27.loadDataset(store.readable(),5000);
        assertTrue(d.foldsR35);assertEquals(3*SplitR27.BLOCK,d.size());
        var p=AtomInputPlanR23.prepare(d,System.currentTimeMillis());
        System.out.println("ATOM_OWNER simulated "+p.trainRows+"+"+p.selectRows+" dataset="+p.source);
    }
    static AtomNetSessionR30 read(DbStore store,AtomNetSessionR30 state)throws Exception{
        try(var ro=SQLiteDatabase.openDatabase(store.readable().getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            var loaded=AtomNetStoreR30.restore(ro);
            assertNotNull(loaded);
            assertArrayEquals(state.encode(),loaded.encode());
            assertEquals(StatsR27.sha256(loaded.encode()),AtomNetPublicationR31.currentStateHash(ro));
            return loaded;
        }
    }
    static boolean train(DbStore store,boolean first)throws Exception{
        var db=store.readable();
        try(var rt=new RuntimeR27(store,TEST_OWNER)){
            if(first){
                for(int turn=0;turn<20&&rt.evoData==null;turn++){
                    var progress=step(store,rt,rt.new DatasetTask());
                    System.out.println("ATOM_OWNER pin="+turn+" units="+progress.units+" reason="+progress.reason);
                }
                assertNotNull(rt.evoData);
            }
            for(int slice=0;slice<8400;slice++){
                var before=rt.atomSessionR30;
                var r=step(store,rt,rt.new AtomNetTask());
                var s=rt.atomSessionR30;
                String what=s==null?"unbound":s.phase+" cache="+s.cachePeriod+" trained="+s.pretrainSamples+
                    " step="+s.trainer.net.updatesR24()+" epoch="+s.epoch;
                if(slice%10==0||s==null||s.consumableR31()||r.reason!=null)
                    System.out.println("ATOM_OWNER "+slice+" "+what+" work="+r.units+" reason="+r.reason);
                assertNotNull(String.valueOf(r.reason),s);
                if(slice==0||s.consumableR31()||s.pretrainSamples>0&&(before==null||before.pretrainSamples==0)){
                    read(store,s);
                    if(s.pretrainSamples>0&&first){
                        assertEquals(1,count(db,"r34_atomnet_optimizer_step"));
                        System.out.println("ATOM_OWNER before-restart "+StatsR27.sha256(s.encode()));
                        return false;
                    }
                    if(!first&&slice==0)System.out.println("ATOM_OWNER after-restart "+StatsR27.sha256(s.encode()));
                }
                if(s.consumableR31()){
                    assertTrue(count(db,"r34_atomnet_optimizer_step")>1);
                    assertTrue(count(db,"r24_rank_validation")>0);
                    var files=CheckpointArtifactsR26.forStore(store);
                    assertTrue(files.bytes()<=(256L<<20));
                    long cold=0;
                    var directory=ColdCheckpointR324.directory(files.rootDirectoryR324());
                    if(directory.exists())try(var entries=Files.walk(directory.toPath())){
                        cold=entries.filter(Files::isRegularFile).count();
                    }
                    System.out.println("ATOM_OWNER hotBytes="+files.bytes()+" coldFiles="+cold+
                        " registered="+count(db,"r31_gc_artifact"));
                    assertTrue(count(db,"r31_gc_artifact")>0);
                    assertNotNull(rt.atomPublicationR30.model);
                    assertArrayEquals(s.trainer.net.encode(),rt.atomPublicationR30.model.weights());
                    System.out.println("ATOM_OWNER published="+rt.atomPublicationR30.model.modelHash+
                        " trainedSamples="+s.pretrainSamples+" stepRows="+count(db,"r34_atomnet_optimizer_step")+
                        " selectedStep="+s.trainer.net.updatesR24()+" completeOnline="+s.trainer.onlineSteps/10);
                    return true;
                }
                assertTrue("training stopped "+what+" "+r.reason,r.units>0);
            }
            throw new AssertionError("ATOM_OWNER_TEST_BOUND");
        }
    }
    static void board(SQLiteDatabase db,long ordinal,String hash){
        String target=issue(ordinal);
        assertEquals(10,count(db,"r30_atomnet_forecast f JOIN r30_model_surface m"
                +" ON m.target_ordinal="+ordinal+" AND m.position=f.position AND m.model_hash=f.model_hash"
                +" AND m.trained_through_ordinal=f.trained_through_ordinal"
                +" WHERE f.target_issue='"+target+"' AND f.model_hash='"+hash+"'"
                +" AND f.trained_through_ordinal<"+ordinal+" AND f.frozen_at<f.deadline_at"));
        assertEquals(1,count(db,"r24_atom_predraw WHERE target='"+target+"' AND model='"+hash+"'"
                +" AND latest_known<=cutoff AND cutoff<=frozen_at AND frozen_at<deadline AND kind='FIRST_FREEZE'"));
        System.out.println("ATOM_READBACK target="+target+" 10 positions model="+hash);
    }
    static void feed(DbStore store,long n)throws Exception{
        CalendarUseR35Host.await(StageClock.due(issue(n))+5L);
        assertEquals(1,CalendarUseR35Host.save(store,Collections.singletonList(draw(n))));
    }
    static void close(DbStore store,long n,int shadows){
        var result=SettlementCoordinatorR815.closeCurrentExactR906(store,store.getDrawByIssue(issue(n)),
                shadows==1?SettlementCoordinatorR815.Reason.AUTHORITATIVE_LATEST:
                SettlementCoordinatorR815.Reason.RECONCILER);
        assertEquals(result.detail,shadows,result.shadowSettledCount);
    }
    static void learningCheck(DbStore store,RuntimeR27 rt,long n,int expected,String prior)throws Exception{
        var r=step(store,rt,rt.new AtomNetTask());
        var s=read(store,rt.atomSessionR30);
        System.out.println("ATOM_FEEDBACK target="+issue(n)+" steps="+s.trainer.onlineSteps+" complete="+
                s.completeIssue+" partial="+s.partialIssue+" next="+s.nextPosition+" reason="+r.reason);
        assertEquals(r.reason,1,r.units);
        assertEquals(expected,s.trainer.onlineSteps);
        var db=store.readable();
        assertEquals(expected,count(db,"r24_atom_feedback WHERE target='"+issue(n)+"' AND settled_at<=recorded_at"));
        assertEquals(expected,count(db,"r34_atomnet_optimizer_step WHERE role='ONLINE_RESEARCH'"));
        assertEquals(1+expected%10,s.nextPosition);
        assertEquals(expected==10,s.consumableR31());
        if(expected<10){
            assertEquals(issue(n),s.partialIssue);
            assertNotEquals(issue(n),s.completeIssue);
            assertEquals(prior,rt.atomPublicationR30.model.modelHash);
        }else{
            assertEquals(issue(n),s.completeIssue);
            assertEquals("",s.partialIssue);
            assertNotEquals(prior,rt.atomPublicationR30.model.modelHash);
            assertArrayEquals(s.trainer.net.encode(),rt.atomPublicationR30.model.weights());
        }
    }
    static long firstUse(DbStore store,RuntimeR27 rt,String model)throws Exception{
        var db=store.readable();
        String source=rt.atomSessionR30.datasetHash;
        assertEquals(0,count(db,"r30r1_analysis_run WHERE role='ONLINE_RESEARCH'"));
        long head=CalendarUseR35Host.nowOrdinal();
        if(StageClock.due(issue(head+1))-System.currentTimeMillis()<12000L)head++;
        List<Models.Draw> missed=new ArrayList<>();
        for(long k=TargetIssueResolver.sequenceOrdinalSU1(store.getLatestDrawIssue())+1;k<head;k++)missed.add(draw(k));
        if(!missed.isEmpty())assertEquals(missed.size(),CalendarUseR35Host.save(store,missed));
        assertTrue(missed.size()>=R36AnalysisHistoryPolicyR364.MAX_FROZEN_HISTORY);
        while(StageClock.due(issue(head+1))-System.currentTimeMillis()<12000L){
            feed(store,head);head++;
        }
        System.out.println("ATOM_HTTP_SUFFIX observed="+missed.size()+" first="+missed.get(0).issue+" trainingUnbound=true");
        feed(store,head);
        close(store,head,0);
        long n=head+2;
        var registered=step(store,rt,rt.new AtomNetTask());
        var window=OnlineResearchWindowR30R1.find(db,source,n);
        assertNotNull(registered.reason,window);
        assertEquals(n,window.first);
        assertEquals(issue(n),OnlineResearchWindowR30R1.firstOwed(db,source,rt.atomSessionR30.completeIssue,""));
        assertEquals(0,rt.atomSessionR30.trainer.onlineSteps);
        System.out.println("ATOM_REGISTERED first="+issue(n)+" head="+issue(head)+" reason="+registered.reason);
        feed(store,n-1);
        CalendarUseR35Host.predict(store,issue(n));
        close(store,n-1,0);
        step(store,rt,rt.new AtomNetTask());
        assertEquals(0,rt.atomSessionR30.trainer.onlineSteps);
        board(db,n,model);
        assertEquals(0,count(db,"r24_atom_feedback"));
        feed(store,n);
        var unconfirmed=step(store,rt,rt.new AtomNetTask());
        assertEquals("WAITING_EXACT_AUTHORITATIVE_SETTLEMENT:"+issue(n),unconfirmed.reason);
        assertEquals(0,rt.atomSessionR30.trainer.onlineSteps);
        close(store,n,1);
        for(int i=1;i<=9;i++)learningCheck(store,rt,n,i,model);
        board(db,n+1,model);
        return n;
    }
    static void resume(DbStore store,long n,String old)throws Exception{
        try(var rt=new RuntimeR27(store,TEST_OWNER)){
            var r=step(store,rt,rt.new AtomNetTask());
            assertTrue(r.reason,r.units>0);
            var s=read(store,rt.atomSessionR30);
            assertEquals(9,s.trainer.onlineSteps);assertEquals(issue(n),s.partialIssue);
            assertEquals(old,rt.atomPublicationR30.model.modelHash);
            learningCheck(store,rt,n,10,old);
            var updated=rt.atomPublicationR30.model;
            assertEquals(n,updated.trainedThroughOrdinal);
            var idle=step(store,rt,rt.new AtomNetTask());
            assertEquals("WAIT_OLDEST_REGISTERED_DRAW:"+issue(n+1),idle.reason);
            assertEquals(10,rt.atomSessionR30.trainer.onlineSteps);
            board(store.readable(),n+1,old);
            feed(store,n+1);
            step(store,rt,rt.new AtomNetTask());
            board(store.readable(),n+2,updated.modelHash);
            assertEquals(10,count(store.readable(),"r24_atom_feedback"));
            assertEquals(10,rt.atomSessionR30.trainer.onlineSteps);
            System.out.println("ATOM_ONLINE COMPLETE synthetic first="+issue(n)+" used="+issue(n+2)+" real=0");
        }
    }
    private static void archive(Path database,Path root,Path cold)throws Exception{
        Path out=Path.of(System.getenv("R35_HOST_OUTPUT"),"trained-synthetic");
        Files.createDirectory(out);
        for(String suffix:new String[]{"","-wal","-shm"}){
            Path from=Path.of(database+suffix);
            if(Files.exists(from))Files.copy(from,out.resolve("owner.db"+suffix));
        }
        int files=0;
        for(Path folder:new Path[]{root,cold})if(Files.isDirectory(folder)){
            try(var entries=Files.walk(folder)){
                var walk=entries.iterator();
                while(walk.hasNext()){
                    Path original=walk.next();
                    Path copy=out.resolve(folder.getFileName()).resolve(folder.relativize(original));
                    if(Files.isDirectory(original))Files.createDirectories(copy);
                    else{Files.copy(original,copy,StandardCopyOption.COPY_ATTRIBUTES);files++;}
                }
            }
        }
        System.out.println("ATOM_ARCHIVE closedBeforeUse=true artifacts="+files+" name="+database.getFileName());
    }
    public static void run(Supplier<DbStore> factory,String mode)throws Exception{
        DbStore store=factory.get();
        Path database=Path.of(store.readable().getPath());
        try{
            prepare(store);
            assertFalse(train(store,true));
            store.close();store=factory.get();
            assertTrue(train(store,false));
            var hot=CheckpointArtifactsR26.forStore(store).rootDirectoryR324();
            var cold=ColdCheckpointR324.directory(hot);
            store.close();
            if("atomlive".equals(mode))archive(database,hot.toPath(),cold.toPath());
            store=factory.get();
            String initial;
            long first=0;
            try(var rt=new RuntimeR27(store,TEST_OWNER)){
                var r=step(store,rt,rt.new AtomNetTask());
                assertTrue(r.reason,r.units>0);
                var state=read(store,rt.atomSessionR30);
                var ref=rt.atomPublicationR30.model;
                assertTrue(state.consumableR31());assertNotNull(ref);
                assertArrayEquals(state.trainer.net.encode(),ref.weights());
                initial=ref.modelHash;
                System.out.println("ATOM_OWNER fresh="+initial+" partial="+state.partialIssue);
                if("atomlive".equals(mode))first=firstUse(store,rt,initial);
            }
            if(first>0){
                store.close();store=factory.get();
                resume(store,first,initial);
            }
            assertEquals(0,count(store.readable(),DbHelper.TABLE_REAL_TRADE_LEDGER));
        }finally{
            store.close();Path out=Path.of(System.getenv("R35_HOST_OUTPUT"));
            for(String suffix:new String[]{"","-wal","-shm"}){
                Path file=Path.of(database+suffix);
                if(Files.exists(file))Files.copy(file,out.resolve("owner.db"+suffix));
            }
        }
    }
}
