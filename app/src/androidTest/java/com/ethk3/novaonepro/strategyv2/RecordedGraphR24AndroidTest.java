package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24AndroidTest.value;

/**
 * Optional offline replay on a real archived development frame. Transport is
 * deliberately separate from the APK. The isolated runner supplies a verified
 * projection in private cache. It is consumed once and never becomes evidence
 * for a live observation or an H_CONFIRM task. Each of the nine boundaries
 * gets a fresh cache, reader and loop, using only the SQLite cursor to resume.
 */
@SuppressWarnings("unchecked")
@RunWith(AndroidJUnit4.class)
public final class RecordedGraphR24AndroidTest {
    private static final String OWNER="R24_ISOLATED_GRAPH";
    private static final String FRAME="d7aee9d99b8e9b8451127dd646457b14ad0273ffff1c0d0004accf93129c1b06";
    private static ReplayDatasetR27 data(File file)throws Exception{
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(file),"UTF-8"))){
            assertTrue(file.length()>0&&file.length()<=512000);
            for(int t=0;t<5000;t++){
                String[] a=r.readLine().split(" ");assertEquals(14,a.length);
                int[] x=new int[10];for(int k=0;k<10;k++)x[k]=Integer.parseInt(a[4+k]);
                rows.add(new ReplayDatasetR27.Row(a[0],Long.parseLong(a[1]),x,
                        Long.parseLong(a[2]),Long.parseLong(a[3]),
                        ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            assertNull(r.readLine());
        }finally{assertTrue(file.delete());}
        var d=ReplayDatasetR27.of(rows);
        assertEquals(0,d.rejectedRows);assertEquals(5000,d.size());assertEquals(FRAME,d.datasetHash);
        var s=SplitR27.of(d,null);
        assertEquals(2950,s.trainSize());assertEquals(1229,s.selectSize());
        return d;
    }
    private static void schema(SQLiteDatabase db){
        for(String sql:SchemaR27.DDL)db.execSQL(sql);
        for(String sql:RuntimeSchemaR26.DDL)
            if(sql.startsWith("CREATE TABLE IF NOT EXISTS r26_evolution("))db.execSQL(sql);
        db.execSQL(BehaviorSignatureR30.DDL);
        FormulaCatalogR24.install(db);
        DiscoveryDutyR24.install(db);
    }
    private static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    /** Compare the physical restart points across runtimes, even when
     * their last policy counts differ. Only the isolated instrumentation
     * process writes this file. It contains no input rows or model text. */
    private static String category(Object raw){
        String r=String.valueOf(raw);
        if(r.startsWith("COST:predictMsPerPeriod"))return "COST_ELAPSED";
        for(var reason:BirthGateR27.Reason.values())if(r.startsWith(reason.name()+":"))return reason.name();
        return raw==null?"NONE":"OTHER";
    }
    private static void checkpoint(File path,int index,String snapshot,SQLiteDatabase db)throws Exception{
        var cursor=map(JsonR27.parse(snapshot));var detail=new LinkedHashMap<String,Object>();
        detail.put("boundary",index+1);detail.put("dataset",FRAME);
        detail.put("generation",cursor.get("generation"));detail.put("stage",cursor.get("step"));
        detail.put("random",cursor.get("rng"));detail.put("formal",false);detail.put("independent",false);
        detail.put("records",Long.parseLong(value(db,"SELECT count(*) FROM "+FormulaExecutionR24.TABLE)));
        if(index%9==1||index%9==2||index%9==3||index%9==4||index%9==8){
            for(String key:new String[]{"pending","population","live"}){
                List<?> raw=(List<?>)cursor.get(key);assertNotNull(raw);
                var panel=new ArrayList<Object>();
                for(Object item:raw){
                    var q=map(item);
                    var wire=(String)q.get("spec");
                    var fields=new ArrayList<Object>();
                    fields.add(q.get("state"));
                    fields.add(StatsR27.sha256(String.valueOf(q.get("reason"))));
                    if(wire!=null){
                        var policy=map(JsonR27.parse(wire));
                        Object meta=policy.remove("meta");
                        fields.add(StatsR27.sha256(JsonR27.write(policy)));
                        fields.add(StatsR27.sha256(JsonR27.write(policy.get("model"))));
                        fields.add(StatsR27.sha256(JsonR27.write(policy.get("selector"))));
                        fields.add(StatsR27.sha256(JsonR27.write(meta)));
                    }
                    fields.add(category(q.get("reason")));
                    fields.add(StatsR27.sha256(JsonR27.write(q.get("tau"))));
                    panel.add(fields);
                }
                detail.put(key,panel);
            }
        }
        if(index%9==3){
            // Distinguish a floating-point score difference from a change
            // in the stored outcome tape, without exporting any raw row.
            var executions=new TreeMap<String,Object>();
            try(Cursor rows=db.rawQuery("SELECT "+FormulaExecutionR24.COLUMNS+" FROM "+FormulaExecutionR24.TABLE+
                    " WHERE generation="+(index/9)+" ORDER BY policy",null)){
                while(rows.moveToNext()){
                    var r=FormulaExecutionR24.Record.read(rows);
                    var curve=FormulaCurveR24.reopen(db,new CancellationSignal(),r.policy,r.dataset,r.generation,true);
                    assertTrue(curve.complete());assertEquals(r.proof,curve.execution);
                    StringBuilder states=new StringBuilder(curve.n);
                    for(int j=0;j<curve.n;j++)states.append((char)('A'+curve.state(j)));
                    assertNull(executions.put(r.policy,Arrays.asList(r.scored,r.acts,r.hits,r.changed,
                            StatsR27.sha256(states.toString()),r.trace,r.proof)));
                }
            }
            detail.put("executions",executions);
        }
        var commits=new TreeMap<String,Object>();
        for(var e:map(cursor.get("genStats")).entrySet()){
            commits.put(e.getKey(),StatsR27.sha256(JsonR27.write(e.getValue())));
        }
        detail.put("components",commits);
        try(var out=new FileOutputStream(path,true)){
            out.write((JsonR27.write(detail)+"\n").getBytes("UTF-8"));out.getFD().sync();
        }
        assertTrue(path.length()<=4L*1024*1024);
    }
    private static void step(File store,ReplayDatasetR27 d,int index,File path)throws Exception{
        var cfg=new EvolutionLoopR27.Config();
        int stage=1+index%9;
        try(var db=SQLiteDatabase.openOrCreateDatabase(store,null);var cache=new FeatureCacheR27(d)){
            if(index==0)schema(db);
            var sink=new StoreR27.EvolutionSink(OWNER,d.issues[d.size()-1]);
            String previous=index==0?null:value(db,"SELECT snapshot FROM r27_evolution_cursor");
            try(var loop=index==0?new EvolutionLoopR27(cfg,cache,sink,()->777L)
                    :EvolutionLoopR27.restore(previous,cfg,cache,sink,()->777L)){
                assertEquals(stage,loop.step);assertEquals(index/9,loop.generation);
                if(stage==2)loop.stageObserverLearningR24(db);
                if(stage==3){
                    var page=FormulaCatalogR24.prepareImport(db);
                    if(index==2){assertNotNull(page);apply(db,page.batch);}
                    else assertNull(page);
                    loop.revalidateResearchAdmissions(db);
                    loop.bindCatalogR24(db,sink.batch);
                }
                loop.step();
                if(stage==2)loop.stageResearchHypotheses(sink.batch,777L);
                if(stage==5)loop.registerResearchSurvivorsR24(sink.batch);
                String text=loop.snapshot();
                sink.batch.add("INSERT OR REPLACE INTO r27_evolution_cursor VALUES(?,?,?,?,?,?,?)",
                        OWNER,loop.generation,loop.step,d.datasetHash,loop.rng.state,text,777);
                apply(db,sink.preparedRowsR24(db));
                assertEquals(text,value(db,"SELECT snapshot FROM r27_evolution_cursor"));
                assertEquals("0",value(db,"SELECT count(*) FROM r27_live_shadow"));
                checkpoint(path,index,text,db);
            }
        }
    }
    private static String check(SQLiteDatabase db,ReplayDatasetR27 d)throws Exception{
        var summary=new LinkedHashMap<String,Object>();
        var results=new ArrayList<Object>();int acts=0,hits=0,updates=0,learned=0;
        Object prior=null,readout=null,episode=null;
        for(int i=0;i<3;i++){
            var record=map(JsonR27.parse(value(db,
                    "SELECT detail_json FROM r27_generation WHERE generation="+i)));
            assertEquals(false,map(record.get("holdout")).get("verified"));
            var plan=map(record.get(JointStudyR24.KEY));
            assertNotNull(plan);
            assertEquals(prior,plan.get("prior"));
            var next=map(record.get(JointStudyR24.NEXT));
            if(next!=null){
                assertEquals(false,next.get("formal"));
                prior=next.get("digest");assertNotNull(prior);
            }else prior=null;
            if(i==0)assertNotNull(prior);
            if(i>0){
                var selected=map(record.get(BoundaryStudyR24.KEY));
                assertNotNull(selected);assertEquals(false,selected.get("formal"));
                assertNotNull(record.get(BoundaryStudyR24.NEXT));
            }
            if(readout!=null){
                var correction=map(record.get(ConfidenceRepairR24.KEY));
                assertNotNull(correction);assertEquals(readout,correction.get("prior"));
                assertEquals(false,correction.get("formal"));
                if("PROPOSED".equals(correction.get("state")))
                    assertEquals(false,map(record.get(ConfidenceRepairR24.PAIR)).get("formal"));
            }
            if(episode!=null){
                var study=map(record.get(EpisodeStudyR24.KEY));
                assertNotNull(study);assertEquals(episode,study.get("source"));
                assertEquals(false,study.get("formal"));
                if("PROPOSED".equals(study.get("state")))
                    assertEquals(false,map(record.get(EpisodeStudyR24.PAIR)).get("formal"));
            }
            var failed=map(record.get(ConfidenceRepairR24.NEXT));
            var errors=map(record.get(EpisodeStudyR24.NEXT));
            readout=failed==null?null:failed.get("digest");
            episode=errors==null?null:errors.get("digest");
            if(i==0)assertNotNull(readout);
            if(i==1)assertNotNull(episode);
        }
        var cancel=new CancellationSignal();
        var sample=new ArrayList<FormulaExecutionR24.Record>();
        try(Cursor c=db.rawQuery("SELECT "+FormulaExecutionR24.COLUMNS+" FROM "+FormulaExecutionR24.TABLE+
                " ORDER BY generation,policy",null)){
            while(c.moveToNext()){
                var rec=FormulaExecutionR24.Record.read(c);assertEquals(FRAME,rec.dataset);
                var curve=FormulaCurveR24.reopen(db,cancel,rec.policy,rec.dataset,rec.generation,true);
                assertTrue(curve.complete());assertEquals(1229,curve.n);assertEquals(rec.proof,curve.execution);
                int k=0,n=0;
                for(int j=0;j<curve.n;j++){
                    int state=curve.state(j);
                    if(state==FormulaCurveR24.HIT)k++;
                    if(state==FormulaCurveR24.HIT||state==FormulaCurveR24.MISS)n++;
                }
                assertEquals(n,rec.acts);assertEquals(k,rec.hits);
                results.add(Arrays.asList(rec.generation,rec.policy,n,k,curve.worst));
                acts+=n;hits+=k;updates+=rec.changed;
                if(rec.trained())learned++;
                if(sample.size()<4&&rec.acts>0)sample.add(rec);
            }
        }
        assertTrue(acts>0&&learned>0);assertEquals(4,sample.size());
        assertEquals(""+results.size(),value(db,"SELECT count(*) FROM "+FormulaCurveR24.SERIES));
        try(var cache=new FeatureCacheR27(d);var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            for(var rec:sample){
                var spec=PolicySpecR27.parse(value(db,"SELECT spec_json FROM r27_policy WHERE policy_hash='"+rec.policy+"'"));
                var replay=FormulaExecutionR24.evaluate(ctx,spec);
                assertEquals(rec.proof,FormulaExecutionR24.measure(ctx,spec,rec.generation,replay.trace).proof);
            }
        }
        summary.put("records",results.size());summary.put("hits",hits);summary.put("acts",acts);
        summary.put("updates",updates);summary.put("trained",learned);
        summary.put("checksum",StatsR27.sha256(JsonR27.write(results)));
        summary.put("dataset",FRAME);summary.put("steps",27);
        summary.put("formal",false);summary.put("independent",false);
        return JsonR27.write(summary);
    }
    /** Exercise the real bounded statistics reader against byte-for-byte
     * generation receipts from the isolated loop. The view DB contains no
     * grades, qualification or future events. The original remains intact. */
    private static void screen(SQLiteDatabase original)throws Exception{
        File path=ResearchDutyR24AndroidTest.file();
        try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){
            db.execSQL("CREATE TABLE r27_generation(loop TEXT,generation INTEGER,dataset_hash TEXT,detail_json TEXT,"+
                    "PRIMARY KEY(loop,generation))");
            String last=null;
            for(int generation=0;generation<3;generation++){
                last=value(original,"SELECT detail_json FROM r27_generation WHERE generation="+generation);
                db.execSQL("INSERT INTO r27_generation VALUES(?,?,?,?)",
                        new Object[]{RuntimeR27.LOOP,generation,FRAME,last});
            }
            CancellationSignal stop=new CancellationSignal();
            assertNotNull(last);
            String before=DiscoverySummaryR24.recent(db,stop);
            assertFalse(before,before.contains("未通过核对"));
            assertTrue(before,before.contains("历史机制检验")&&before.contains("整列复现")&&
                    before.contains("环结构复用")&&before.contains("关闭环路学习")&&
                    before.contains("共同坐标转移")&&before.contains("对称配对")&&before.contains("有向交换"));
            assertTrue(before,before.contains("回算")&&before.contains("轨迹学习")&&before.contains("出号条件"));
            // Trigger the paging path regardless of the sizes of unrelated
            // pipeline diagnostics. The authenticated subtrees are unchanged.
            var m=map(JsonR27.parse(last));m.put("unusedTest",new String(new char[400000]).replace('\0','x'));
            String expanded=JsonR27.write(m);
            db.execSQL("UPDATE r27_generation SET detail_json=? WHERE generation=2",new Object[]{expanded});
            assertEquals(before,DiscoverySummaryR24.recent(db,stop));
            var q=map(m.get(BondStudyR24.KEY+OrbitSpectrumR24.KERNEL));
            q.put("formal",true);
            db.execSQL("UPDATE r27_generation SET detail_json=? WHERE generation=2",new Object[]{JsonR27.write(m)});
            String after=DiscoverySummaryR24.recent(db,stop);
            assertEquals(after,1,after.split("未通过核对",-1).length-1);
            assertTrue(after,after.contains("历史机制检验"));
            assertEquals(last,value(original,"SELECT detail_json FROM r27_generation WHERE generation=2"));
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @Test public void archivedGenerationSurvivesEveryBoundary()throws Exception{
        Context app=ApplicationProvider.getApplicationContext();
        assumeTrue(app.getPackageName().endsWith(".inspection"));
        File input=new File(app.getCacheDir(),"r24-growth-test");
        assumeTrue(input.isFile());
        var d=data(input);File store=ResearchDutyR24AndroidTest.file();
        var output=new File(app.getCacheDir(),"r24-growth-checked");
        File path=new File(app.getCacheDir(),"r24-boundaries");
        assertFalse(output.exists());assertFalse(path.exists());
        try{
            for(int j=0;j<27;j++)step(store,d,j,path);
            try(var db=SQLiteDatabase.openOrCreateDatabase(store,null);
                var out=new FileOutputStream(output)){
                assertEquals("ok",value(db,"PRAGMA integrity_check"));
                String checked=check(db,d);
                screen(db);
                out.write(checked.getBytes("UTF-8"));out.getFD().sync();
            }
        }finally{SQLiteDatabase.deleteDatabase(store);}
    }
}
