package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.RetainedSettlementR24AndroidTest.apply;

/** Deliberately artificial, isolated opportunities for the R27 authority.
 * Exercise the original owners. No provider, external action or field data. */
public final class PairedOwnerR24 implements AutoCloseable {
    final SQLiteDatabase db;
    final DbStore store;
    final RuntimeR27 rt;
    final String owner="LAB_R27_"+UUID.randomUUID();
    final long origin,FIRST;
    private static final int LIVE_START=1415;
    private final boolean clocked;
    final FrozenConfirmationR30.Task task;
    final String id;
    final ReplayDatasetR27 data;
    final ControlRegistryR24.Scope scope;
    final Window window;
    final Deque<ReplayDatasetR27.Row> prior=new ArrayDeque<>();
    final StatsR27.SplitMix outcomes;
    // Controlled positive and shared-low-rank-signal negative. Identical
    // learners and gates. The planted label is set before any training.
    final int planted;
    final boolean permutation;
    public PairedOwnerR24(DbStore store,int planted,boolean permutation)throws Exception{
        this(store,planted,permutation,false);
    }
    public PairedOwnerR24(DbStore store,int planted,boolean permutation,boolean scheduled)throws Exception{
        this(store,planted,permutation,scheduled,scheduled);
    }
    public PairedOwnerR24(DbStore store,int planted,boolean permutation,boolean scheduled,boolean single)throws Exception{
        clocked=scheduled;
        outcomes=new StatsR27.SplitMix(single?351021:6102026);
        if(clocked)System.out.println("R35_CONTROL_ONLY mixture=15/16+uniform/16 "+
                (single?"law=trans1 train=351011 future=351021 ":"law=binary train=419 future=6102026 ")
                +"n=1440 firstAlignedLook=720 newLedger=true naturalQuality=false");
        // Reserve the final 24 paid draws and the new source minute up front.
        // Compressed historical controls never satisfy the live history check.
        long first=scheduled?ClockedHistoryR35.nextBase(10000)+40-1439:CalibrationVersionR24AndroidTest.Original.FIRST;
        // Reserve one complete, globally aligned 720-opportunity comparison block.
        // If registration lands on the boundary, the next full block would close on
        // the live source itself. Reserve the following minute before any data exists.
        FIRST=scheduled&&block(first)==first?first+1:first;
        origin=scheduled?ClockedHistoryR35.due(FIRST):System.currentTimeMillis()-1445*60000L;
        this.permutation=permutation;
        this.planted=planted;
        this.store=store;db=store.readable();
        assertTrue(db.getPath().contains("r30-synthetic-decision-"));
        assertEquals(0,number(db,"SELECT count(*) FROM draws"));
        assertEquals(0,number(db,"SELECT count(*) FROM trades"));
        rt=new RuntimeR27(store,owner);
        rt.ensureGolden();
        db.beginTransaction();
        try{
            for(var sql:MainlineChoiceStoreR31.DDL)db.execSQL(sql);
            RuntimeCoordinatorR26.registerSessionR34(db,owner);
            task=ControlSupportR24AndroidTest.confirmed(db,origin-60000,true,true,planted,permutation,FIRST,clocked,single);
            id=task.champion.policyHash;
            // These are timestamps of the isolated historical test calendar only.
            db.execSQL("UPDATE r30_confirm_read SET read_at=?",new Object[]{origin-59000});
            db.execSQL("UPDATE r30_confirm_trace SET recorded_at=?",new Object[]{origin-58000});
            db.execSQL("UPDATE r30_frozen_confirm SET completed_at=?",new Object[]{origin-57000});
            data=FrozenConfirmationStoreR30.originalDataset(db,task);
            if(read(db,task.key)==null){
                try(var rows=db.rawQuery("SELECT * FROM "+REQUEST+" WHERE id=?",new String[]{task.key})){
                    assertTrue("Missing lineage request",rows.moveToFirst());
                    throw new AssertionError("Lineage request rejected "+rows.getString(10));
                }
            }
            QualificationInboxR29.ensureLegacyReceiptGuardsR31(db);
            var plan=new ControlRegistryR24.Plan(db,task,rt::semanticAbi);
            assertTrue("paired controls",plan.valid());
            long at=origin-50000;
            String head=RuntimeR27.latestIssue(db);
            var pair=ControlRegistryR24.enroll(db,task,plan,head,FIRST,at,null);
            String abi=rt.semanticAbi(task.champion.spec());
            assertFalse(abi.isEmpty());
            StoreR27.insertShadow(db,task.champion.spec(),task.champion.temperature,
                    "INDEPENDENT_CONFIRMATION:"+task.key,abi,id,id,()->at);
            String proof=RegistrationProofR24.verify(db,task,abi,id,head,origin-60000,at,true);
            assertNotNull(proof);
            pair.bind(db,id,task.key,FIRST,at,proof);
            db.execSQL("UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED',registration_experiment_id=?"+
                    " WHERE task_key=?",new Object[]{at,id,task.key});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(!clocked)for(int i=data.size()-320;i<data.size();i++)
            prior.addLast(new ReplayDatasetR27.Row(data.issues[i],data.ordinals[i],data.draws[i],
                    data.openTimeR31[i],data.knownAtR31[i],ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        scope=ControlRegistryR24.scope(db,id);assertNotNull("calendar",scope);
        long at=origin-45000;
        var selection=schedule(db,at,()->at);
        assertNotNull("schedule",selection);apply(db,selection,true);
        window=open(db,number(db,"SELECT max(id) FROM "+SLOT));
        assertNotNull("lineage",window);
        assertEquals(clocked&&!single?4:2,window.e.arms);
        if(single){
            assertEquals(Set.of(LineageProgramsR24.CHILD,LineageProgramsR24.SELECT),window.e.programs.roles.keySet());
            assertEquals(1,window.e.tests);
        }else if(clocked){
            // Both branches of the binary formula require fixed removals,
            // even when the planted signal is redundant across those branches.
            assertEquals(Set.of(LineageProgramsR24.CHILD,LineageProgramsR24.SELECT,
                    "NODE_1_DROP_LEFT","NODE_1_DROP_RIGHT"),window.e.programs.roles.keySet());
            assertEquals(3,window.e.tests);
        }
        assertEquals(next(FIRST),window.from);
        assertTrue(window.from>FIRST && window.to<=FIRST+1438);
        assertEquals(720,window.to-window.from+1);
        apply(db,LineageObserverR24.route(db,at+1),true);
        System.out.println("R24_LAB_R27 enrolled=3 lineage="+window.e.arms+" first="+scope.first+" until="+window.to);
    }
    private FutureTask<Void> observations;
    private Thread observer;
    public void joinObservations()throws Exception{
        if(observations!=null)observations.get(60,TimeUnit.SECONDS);
    }
    @Override public void close(){
        try{
            if(observer!=null&&observer.isAlive()){
                observer.join(60000L);
                if(observer.isAlive())throw new AssertionError("R27 observer did not return");
            }
        }catch(InterruptedException interrupted){
            Thread.currentThread().interrupt();
            throw new AssertionError(interrupted);
        }finally{rt.close();}
    }

    // Synthetic original table coverage in the lab. Do not issue a live
    // prediction from these fixtures. Only the next fresh target uses the app.
    void before(int i,long open)throws Exception{
        long ord=FIRST+i;
        String issue=TargetIssueResolver.fromSequenceOrdinalSU1(ord);
        boolean live=clocked&&i>=LIVE_START;
        if(live)ClockedHistoryR35.await(open-45000L);
        var begin=live?FreezeReturnR24.Edge.now():null;
        long stamp=live?begin.wall:open-11000;
        if(live)assertTrue("real previous result required before paired forecast",stamp>=open-60000L&&stamp<open-5000L);
        var b=new ResearchWriteQueueR27.Batch();
        var keys=new ArrayList<FreezeReturnR24.Key>();
        var roster=LiveShadowsR27.shadows(db,LiveShadowsR27.LIVE_STATES);
        assertEquals(3,roster.size());
        var compare=ord>=window.from&&ord<=window.to?LiveShadowsR27.shadows(db,LineageObserverR24.STATES):
                Collections.<LiveShadowsR27.Shadow>emptyList();
        // Scheduled enrollment must see the same history as RuntimeR27's
        // live reader. A fixed 320-row suffix changes the transition counts
        // even when both calendar and law are identical. Keep the legacy
        // compressed control on its own original input.
        var known=clocked?StoreR27.loadDataset(db,RuntimeR27.DATASET_ROWS):
                ReplayDatasetR27.of(new ArrayList<>(prior));
        assertEquals(0,known.rejectedRows);
        assertEquals(clocked?Math.min(RuntimeR27.DATASET_ROWS,data.size()+i):320,known.size());
        if(clocked){
            assertTrue(known.recordedDrawKnownByR341(known.size()-1,stamp));
            if(i==0||i%240==0||i>=LIVE_START)
                System.out.println("R35_PAIRED_INPUT issue="+issue+" size="+known.size()+" sha="+known.datasetHash);
        }
        assertEquals(ord-1,known.ordinals[known.size()-1]);
        assertTrue(known.knownAtR31[known.size()-1]<stamp);
        var input=known.append(new ReplayDatasetR27.Row("PLACEHOLDER",ord,new int[]{1,2,3,4,5,6,7,8,9,10}));
        var costs=new HashMap<String,Long>();
        var values=new HashMap<String,double[]>();
        try(var cache=new FeatureCacheR27(input,64)){
            for(var group:List.of(roster,compare)){
                OpportunityR24.register(b,group,ord,issue,stamp-60);
                for(var row:group){
                    long start=android.os.Debug.threadCpuTimeNanos();
                    double[] out=ReplayEvaluatorR27.predictNext(row.spec,cache,row.tau);
                    long cost=LiveShadowsR27.measuredPairCpu(start,android.os.Debug.threadCpuTimeNanos());
                    if(group==compare)costs.put(row.id,cost);
                    assertTrue(row.id,Double.isFinite(out[0]));
                    assertTrue(out[13]==0d||out[13]==1d);
                    var other=values.put(row.spec.policyHash(),out);
                    if(other!=null)assertArrayEquals(other,out,0);
                    b.add("INSERT INTO r27_live_frozen VALUES(?,?,?,?,?,?,?,?,?,'FROZEN',?,?,-1,0)",
                            row.id,ord,issue,row.spec.position,StoreR27.pack(Arrays.copyOf(out,10)),
                            1+(int)out[10],1+(int)out[11],1+(int)out[12],(int)out[13],stamp,open);
                    keys.add(new FreezeReturnR24.Key(row.id,ord));
                }
            }
        }
        if(!compare.isEmpty())LineageObserverR24.guard(window,compare,ord,costs,b);
        var f=new FreezeReturnR24.Attempt(b,keys,live?begin:new FreezeReturnR24.Edge("test-boot",stamp-50,50));
        apply(db,b,true);
        for(var a:f.returned(live?FreezeReturnR24.Edge.now():new FreezeReturnR24.Edge("test-boot",stamp+50,150)))apply(db,a,true);
    }
    private Models.Draw drawAfter(int i,long open){
        assertTrue(System.currentTimeMillis()>=open);
        // The generator is fixed before the test, and sees no prediction.
        int[] numbers=clocked?ControlSupportR24AndroidTest.mixture35(outcomes,planted):ReplayDatasetR27.randomPermutation(outcomes);
        if(!clocked&&i%4!=0)for(int j=1;j<10;j++)if(numbers[j]==planted){
            numbers[j]=numbers[0];numbers[0]=planted;break;
        }
        var draw=CalibrationVersionR24AndroidTest.Original.sample(i,numbers);
        draw.issue=ClockedHistoryR35.issue(FIRST+i);
        draw.openTime=open;draw.fetchTime=open+10;
        return draw;
    }
    public void prefix(int length)throws Exception{
        final long start=System.currentTimeMillis();
        for(int i=0;i<length;i++){
            long open=origin+60000L*i;before(i,open);
            if(clocked)ClockedHistoryR35.await(open);
            var draw=drawAfter(i,open);
            if(clocked&&i>=LIVE_START){
                assertEquals(1,ClockedHistoryR35.save(store,Collections.singletonList(draw)));
                draw=store.getLatestDraw();
                assertEquals(ClockedHistoryR35.issue(FIRST+i),draw.issue);
                assertTrue(draw.fetchTime>=open);
                System.out.println("R35_PAIRED_OBSERVED "+draw.issue+" receipt="+(draw.fetchTime-open));
            }else RollingFixtureR24.save(db,draw);
            if(clocked&&i==1399){
                for(int k=(int)(window.from-FIRST);k<=i;k+=8)LineageReviewR24AndroidTest.pay(db,FIRST+Math.min(k+7,i));
                closeThrough(i+1,i+1);
                System.out.println("R35_PAIRED_PREFIX "+(i+1));
            }
            if(clocked&&i>=1400){
                LineageReviewR24AndroidTest.pay(db,FIRST+i);
                closeThrough(i+1,1);
            }
            if(!clocked){
                prior.removeFirst();prior.addLast(new ReplayDatasetR27.Row(draw.issue,FIRST+i,draw.numbers,
                        draw.openTime,draw.fetchTime,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            if((i+1)%240==0)System.out.println("R24_LAB_R27 draws="+(i+1)+" ms="+(System.currentTimeMillis()-start));
        }
        if(!clocked&&length>719)for(int i=719;i<length;i+=8)
            LineageReviewR24AndroidTest.pay(db,FIRST+Math.min(i+7,length-1));
        if(!clocked)closeThrough(length,length);
        else assertEquals(1439,length);
        System.out.println("R24_LAB_R27 paid="+length+" ms="+(System.currentTimeMillis()-start));
        if(length>=1439){
            for(int i=0;i<=LineageReviewR24.PAGES;i++){
                var page=LineageReviewR24.step(db,System.currentTimeMillis());
                assertNotNull("lineage page "+i,page);apply(db,page,true);
            }
            try(var cursor=db.rawQuery("SELECT decision,details FROM "+CLOSED,null)){
                while(cursor.moveToNext())System.out.println("R24_LAB_LINEAGE "+cursor.getString(0)+" "+cursor.getString(1));
            }
            var lineage=LineageDecisionR24.evaluate(db,scope,window.to,System.currentTimeMillis());
            if(!permutation){
                assertEquals("COMPARISONS_NO_UPGRADE",lineage.reason);
                assertEquals(0,number(db,"SELECT count(*) FROM r27_certificate WHERE status='ACTIVE'"));
                return;
            }
            assertNull(lineage.reason,lineage.reason);
        }
        prepare(length);
    }
    void closeThrough(int length,int expected)throws Exception{
        var n=PairedCalendarR24AndroidTest.close(db,length-1,FIRST);
        assertEquals(3L*expected,n);
        assertEquals(length,ClosedSegmentR24.read(db,id).n);
    }
    void prepare(int length)throws Exception{
        long end=FIRST+length-1;
        int pages=0;
        for(;pages<64;pages++){
            var next=PairedSupportR27.prepare(db,id,end);
            if(next==null)break;
            apply(db,next,true);
        }
        var support=PairedSupportR27.read(db,id,end);
        assertNull(support.reason,support.reason);
        System.out.println("R24_LAB_R27 pages="+pages+" random="+support.fold.random.n+" coverage="+length);
        var s=LiveShadowsR27.shadows(db,"('ACTIVE','ACTIVE_REPAIR1')").get(0);
        var b=new ResearchWriteQueueR27.Batch();
        try(var features=new FeatureCacheR27(data);var ctx=new EvalContextR27(features,SplitR27.of(data,null),null)){
            String verdict=CalibrationVersionR24.append(db,b,s,ctx);
            System.out.println("R24_LAB_R27_CALIBRATION "+verdict);
            assertEquals("PUBLISHED",verdict);
            apply(db,b,true);
        }
        Map<String,Object> cal=MainlineFreezeProofR31.calibrationBinding(db,id);
        // A published fit can still fail the independent frozen admission gate.
        // Keep its actual validation metrics when the binding refuses to expose them.
        if(!"BOUND".equals(cal.get("state"))){
            var head=new CalibrationVersionR24.Head(db,id);
            var metrics=QualificationCalibrationR24.read(db,id,head);
            try(var c=db.rawQuery("SELECT method,fit_rows,validation_rows,ece,state,reason,updated_at "+
                    "FROM r27_calibration WHERE policy_hash=?",new String[]{id})){
                assertTrue(c.moveToFirst());
                System.out.println("R35_PAIRED_REJECT binding="+cal.get("state")+" input="+head.input+
                        " blocked="+head.blocked+" published="+head.published+" updatedAt="+c.getLong(6)+
                        " method="+c.getString(0)+" fit="+c.getLong(1)+" validation="+c.getLong(2)+
                        " ece="+c.getString(3)+" state="+c.getString(4)+" reason="+c.getString(5)+
                        " metrics="+JsonR27.write(metrics));
            }
        }
        var review=QualityDecisionR24.review(id,support,cal,
                LineageDecisionR24.evaluate(db,scope,end,System.currentTimeMillis()));
        System.out.println("R24_LAB_R27_REVIEW "+review.veto+" "+JsonR27.write(cal.get(QualificationCalibrationR24.KEY)));
        if(length>=1439){
            if(planted==9){
                assertEquals(List.of("Q05_SUPPORT"),new ArrayList<>(review.veto));
                return;
            }
            assertTrue(review.veto.toString(),review.veto.isEmpty());
        }
    }

    public void semantic()throws Exception{
        var task=rt.new AbiTask();
        var lease=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("SYNTHETIC_R27_SEMANTICS"),
                w->RuntimeCoordinatorR26.claimWithinR31(w,task.id(),owner,"R27",null));
        assertNotNull("r27-abi lease",lease);
        RuntimeCoordinatorR26.bindBackgroundClaim(lease);
        try{
            var w=rt.pool.new Worker(db,task.id());
            assertEquals(3,LiveShadowsR27.semanticCheck(rt,w));
            assertEquals(0,LiveShadowsR27.semanticCheck(rt,w));
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
        assertEquals(3,number(db,"SELECT count(*) FROM r27_semantic_fingerprint WHERE build=? AND length(fingerprint)>0 AND length(operator_abi)>0",BuildConfig.SOURCE_COMMIT_R26));
    }
    public Models.Draw head()throws Exception{
        long open=clocked?ClockedHistoryR35.due(FIRST+1439):System.currentTimeMillis()+11500;
        before(1439,open);
        long wait;
        while((wait=open-System.currentTimeMillis())>0)Thread.sleep(wait);
        Models.Draw current=drawAfter(1439,open);
        current.fetchTime=System.currentTimeMillis();
        if(clocked){
            assertEquals(1,ClockedHistoryR35.save(store,Collections.singletonList(current)));
            current=store.getLatestDraw();
        }else assertEquals(1,store.saveDraws(Collections.singletonList(current)));
        assertEquals(current.issue,RuntimeR27.latestIssue(db));
        return current;
    }

    // The ordinary registered owner signals only after the original freeze
    // returns. Its remaining observation work must still finish and be checked.
    // This listener receives no permission, candidate, certificate or choice.
    private void liveStep()throws Exception{
        var task=rt.new LiveTask();
        var claim=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01(
                RuntimeCoordinatorR26.controlContextR31("SYNTHETIC_R27_CLAIM"),
                w->RuntimeCoordinatorR26.claimWithinR31(w,task.id(),owner,"R27",null));
        assertNotNull("r27-live original lease",claim);
        RuntimeCoordinatorR26.bindBackgroundClaim(claim);
        try{
            var worker=rt.pool.new Worker(db,task.id());
            task.step(worker);
        }finally{RuntimeCoordinatorR26.unbindBackgroundClaimR31();}
    }
    public String select(Models.Draw current)throws Exception{
        if(!clocked){liveStep();return auditCertificate(current);}
        long target=FIRST+1440;
        assertEquals(ClockedHistoryR35.issue(target-1),current.issue);
        long remaining=current.openTime+4000L-System.currentTimeMillis();
        assertTrue("No legal opening left",remaining>0);
        CountDownLatch arrived=new CountDownLatch(1);
        var signal=new AtomicReference<RuntimeCoordinatorR26.Claim>();
        LiveOpeningR24.Listener listener=lease->{
            if(signal.compareAndSet(null,lease))arrived.countDown();
        };
        long until=android.os.SystemClock.elapsedRealtime()+remaining;
        assertTrue(rt.openingR24.attach(target,until,listener));
        try{
            observations=new FutureTask<>(()->{
                try{liveStep();return null;}
                finally{arrived.countDown();}
            });
            observer=new Thread(observations,"R35-isolated-live-observer");
            observer.start();
            assertTrue("R27 freeze never returned in the input window",arrived.await(remaining,TimeUnit.MILLISECONDS));
            var ownerClaim=signal.get();
            if(ownerClaim==null){
                joinObservations();
                fail("R27 owner returned without a current live freeze");
            }
            assertEquals("r27-live",ownerClaim.task);
            assertTrue(System.currentTimeMillis()<current.openTime+4000L);
            System.out.println("R35_ORIGINAL_FREEZE_RETURN ms="+(System.currentTimeMillis()-current.openTime));
        }finally{rt.openingR24.detach(listener);}
        // Production review and the independent gate re-read the complete
        // evidence before grant and commit. Repeat the diagnostic audit after
        // the commit and before settlement, not while delaying the request.
        try(var c=db.rawQuery("SELECT status,evidence_digest FROM r27_certificate WHERE policy_hash=?",new String[]{id})){
            assertTrue("live certificate absent",c.moveToFirst());
            assertEquals("ACTIVE",c.getString(0));
            String digest=c.getString(1);
            assertFalse(c.moveToNext());
            return digest;
        }
    }

    public String auditCertificate(Models.Draw current)throws Exception{
        long end=FIRST+1439;
        var paid=ClosedSegmentR24.read(db,id);
        var support=PairedSupportR27.read(db,id,end);
        System.out.println("R24_LAB_LIVE paid="+paid.n+" paired="+support.reason+
                " freeze="+number(db,"SELECT count(*) FROM r27_live_frozen WHERE target_ordinal=?",Long.toString(end+1))+
                " ms="+(System.currentTimeMillis()-current.openTime));
        try(var c=db.rawQuery("SELECT status,evidence_digest,gates_json,issued_at FROM r27_certificate WHERE policy_hash=?",new String[]{id})){
            assertTrue("live certificate absent",c.moveToFirst());
            var gates=(Map<String,Object>)JsonR27.parse(c.getString(2));
            System.out.println("R24_LAB_CERT status="+c.getString(0)+" failing="+gates.get("failing"));
            assertEquals(1440,paid.n);
            assertEquals("ACTIVE",c.getString(0));
            var e=MainlineFreezeProofR31.originalGates(gates,c.getString(1),id,SchemaR27.liveSourceRevision(db),c.getLong(3));
            assertNotNull("reparsed original gates",e);
            var cal=(Map<String,Object>)gates.get("calibrationBindingR31");
            var model=(Map<String,Object>)gates.get("modelStateBindingR31");
            var q=(Map<String,Object>)gates.get("qualificationBindingR31");
            assertTrue("calibration",MainlineFreezeProofR31.calibrationStillCommitted(db,cal));
            assertTrue("model",MainlineModelBindingR31.stillCommitted(db,model));
            assertTrue("qualification",MainlineFreezeProofR31.qualificationStillCommitted(db,q));
            assertTrue("current",QualityDecisionR24.current(db,id,gates,cal,FIRST,end,e,System.currentTimeMillis()));
            assertTrue("certificate gate bytes="+c.getString(2).length(),
                    MainlineFreezeProofR31.usableCertificateR24(db,id,c.getString(1),end+1,System.currentTimeMillis()));
            return c.getString(1);
        }
    }
}
