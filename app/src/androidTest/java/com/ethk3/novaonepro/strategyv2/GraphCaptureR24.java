package com.ethk3.novaonepro.strategyv2;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import com.ethk3.novaonepro.BuildConfig;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import static org.junit.Assert.*;

/** Test-side observation of controlled D12 transactions. Only this runner
 * creates the capture archive. Indexing on a host cannot set business fields.
 * No selected model, real ledger, confirmation or deployment is modified. */
final class GraphCaptureR24 implements Closeable {
    static final String VERSION="R24_D12_CONTROLLED_OBSERVATION_1";
    static final String PKG="com.ethk3.novaonepro.strategyv2.";
    static final String COMMIT=BuildConfig.SOURCE_COMMIT_R26;
    final File file;
    private final ZipOutputStream archive;
    GraphCaptureR24()throws Exception{
        Context context=ApplicationProvider.getApplicationContext();
        file=File.createTempFile("r24-evidence-",".zip",context.getCacheDir());
        archive=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(file)));
    }
    @Override public void close()throws IOException{
        archive.close();
        System.out.println("D12_ENGINEERING_SOURCE "+COMMIT+" "+file.getAbsolutePath()+" bytes="+file.length());
    }
    String put(String member,Object value){
        String body=value instanceof String?(String)value:JsonR27.write(value);
        assertFalse(body.isEmpty());
        try{
            archive.putNextEntry(new ZipEntry(member));
            archive.write(body.getBytes(StandardCharsets.UTF_8));archive.closeEntry();
        }catch(IOException failure){throw new UncheckedIOException(failure);}
        return StatsR27.sha256(body);
    }
    static Map<String,Object> obj(Object... raw){
        assertTrue(raw.length%2==0);
        Map<String,Object> m=new LinkedHashMap<>();
        for(int i=0;i<raw.length;i+=2)m.put((String)raw[i],raw[i+1]);
        return m;
    }
    static long n(Map<?,?> m,String key){return ((Number)m.get(key)).longValue();}
    static String s(Map<?,?> m,String key){
        Object v=m.get(key);assertTrue(key,v instanceof String&&!((String)v).isEmpty());return (String)v;
    }
    static String id(Object raw){
        return StatsR27.sha256(raw instanceof String?(String)raw:JsonR27.write(raw));
    }
    static long writes(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT total_changes()",null)){assertTrue(c.moveToFirst());return c.getLong(0);}
    }

    final class Product {
        final String view,run,product;
        final Map<String,Object> domain;
        final long preparedAt,decisionOrdinal;
        final SQLiteDatabase db;

        Product(SQLiteDatabase db,String chart,String entry,String original,Map<String,Object> dimensions,
                boolean labeled,long lastLabel,long decision){
            this.db=db;view=chart;domain=dimensions;run=s(domain,"sourceRun");
            product=put(chart+"/product.json",original);
            Map<String,Object> event=event("PRODUCED",entry,"original");
            event.put("domain",domain);event.put("labelsUsed",labeled);event.put("latestLabelOrdinal",lastLabel);
            event.put("queryKey",run);
            put(chart+"/produced.json",event);
            preparedAt=System.currentTimeMillis();decisionOrdinal=decision;
            if(decision>=0)assertTrue(decision>n(domain,"throughOrdinal")&&preparedAt>=n(domain,"availableAt"));
        }
        private Map<String,Object> event(String phase,String entry,String path){
            return obj("entry",PKG+entry,"eventKey",id(Arrays.asList(COMMIT,view,run,product,entry,path)),
                    "scope","ENGINEERING","chart",view,"phase",phase,"sourceCommit",COMMIT,"productHash",product);
        }
        private Map<String,Object> response(String entry,String name,String status,int count){
            Map<String,Object> m=event("CONSUMED",entry,name);
            m.put("sourceDomain",domain);m.put("name",name);m.put("status",status);
            m.put("consumerVersion",entry+"@"+COMMIT);m.put("changedObjects",count);
            if(decisionOrdinal>=0){m.put("decisionOrdinal",decisionOrdinal);m.put("preparedAt",preparedAt);}
            return m;
        }
        String object(Map<String,Object> event,String moment,Map<String,Object> state,Object full){
            String name=s(event,"name"),object=s(event,"objectId"),kind=s(event,"kind");
            String digest=put(view+"/"+name+"/"+moment+".json",
                    obj("objectId",object,"kind",kind,"businessFields",state,"raw",full,"at",System.currentTimeMillis()));
            event.put(moment+"RawSha256",digest);
            return digest;
        }
        final class Change {
            final Map<String,Object> event,before;
            Change(String entry,String kind,String target,Map<String,Object> before,Object raw){
                this.before=before;
                event=response(entry,"applied","APPLIED",1);
                event.put("kind",kind);event.put("objectId",target);
                object(event,"before",before,raw);
            }
            void finish(Map<String,Object> after,Object raw,String key,Number budget){
                assertEquals(before.keySet(),after.keySet());
                assertNotEquals(view,JsonR27.write(before),JsonR27.write(after));
                String digest=object(event,"after",after,raw);
                // In-memory selections do not issue a birth receipt. Identify
                // the action by the actual result, never a synthetic birth id.
                if(key==null)key=id(Arrays.asList(run,event.get("entry"),event.get("objectId"),digest));
                event.put("consumeKey",key);
                if(budget!=null)event.put("budget",budget);
                put(view+"/applied/consumed.json",event);
                System.out.println("D12_APPLIED "+view+" "+event.get("entry")+" "+event.get("kind"));
            }
        }
        Change start(String entry,String kind,String target,Map<String,Object> before,Object full){
            return new Change(entry,kind,target,before,full);
        }
        private Map<String,Object> databaseState(){
            Map<String,Object> state=obj("receiver",run,"totalChanges",writes(db));
            for(String table:Arrays.asList("r30r1_consume","r33_research_applied","r27_policy","r27_proposal","r30r1_proposal")){
                if(SchemaR27.tableExists(db,table))
                    try(Cursor c=db.rawQuery("SELECT count(*) FROM "+table,null)){
                        assertTrue(c.moveToFirst());state.put(table,c.getLong(0));
                    }
            }
            return state;
        }
        /** Enter the ordinary action source gate. A real product is deliberately
         * evaluated for a different revision. Read-only roles must fail earlier.
         * Both samples of the business state are read directly from SQLite. */
        void reject(){
            String entry="ResearchActionPolicyR33$Source#requireAction";
            Map<String,Object> refusal=response(entry,"rejected","REJECTED",0);
            refusal.put("objectId",run);refusal.put("kind","RESEARCH_ADMISSION");
            Map<String,Object> start=databaseState();
            object(refusal,"before",obj("actionHash",id(start)),start);
            long current=n(domain,"revision"),requested=current+1;
            ResearchActionPolicyR33.Source src=new ResearchActionPolicyR33.Source(view,run,s(domain,"datasetHash"),
                    s(domain,"abi"),COMMIT,s(domain,"role"),s(domain,"inputHash"),product,current,
                    n(domain,"throughOrdinal"),n(domain,"availableAt"));
            String why;
            try{
                src.requireAction(src.dataset,requested,src.abi,src.commit,src.throughOrdinal+1,preparedAt);
                throw new AssertionError("FOREIGN_REVISION_ADMITTED");
            }catch(IllegalArgumentException rejected){why=rejected.getMessage();}
            assertNotNull(why);
            if(ResearchActionPolicyR33.READ_ONLY.contains(view))assertTrue(why.startsWith("FORMAL_VIEW_READ_ONLY"));
            else assertTrue(why,why.contains("IDENTITY")||why.contains("SCOPE")||why.contains("DOMAIN"));
            Map<String,Object> end=databaseState();assertEquals(start,end);
            object(refusal,"after",obj("actionHash",id(end)),end);
            refusal.put("reason",why);
            Map<String,Object> gate=obj("eventKey",refusal.get("eventKey"),"status","REJECTED","chart",view,
                    "sourceRun",run,"sourceDomain",domain,"requestedRevision",requested,"reason",why,
                    "changedObjects",0,"entry",PKG+entry,"decisionOrdinal",src.throughOrdinal+1,"preparedAt",preparedAt);
            refusal.put("gateHash",put(view+"/rejected/gate.json",gate));
            put(view+"/rejected/consumed.json",refusal);
            System.out.println("D12_REJECTED "+view+" "+why);
        }
        void observe(String name,String filter,boolean empty){
            long start=writes(db);
            Map<String,Object> data=new OriginalResearchR24.Reader(db,view,filter,10).read(0);
            assertEquals(start,writes(db));assertEquals(view,data.get("viewId"));
            List<?> observations=(List<?>)(data.containsKey("sourceRecords")?data.get("sourceRecords"):data.get("points"));
            long count=n(data,"pageRows");
            assertEquals(count,observations.size());
            if(empty){
                assertEquals(0,n(data,"totalRows"));assertEquals("EMPTY",data.get("status"));
            }else assertTrue(count>0);
            List<String> keys=new ArrayList<>();
            for(Object item:observations)keys.add(id(item));
            assertEquals(count,new HashSet<>(keys).size());
            Map<String,Object> result=response("OriginalResearchR24$Reader#read",name,"READ_ONLY",0);
            result.put("complete",count==n(data,"totalRows"));result.put("rowCount",count);
            result.put("queryKey",view+"/filter="+filter);result.put("snapshotKey",data.get("snapshot"));
            result.put("sourceKeys",keys);result.put("sourceKeyScheme","SHA256_OF_EXACT_ORIGINAL_RECORD");
            result.put("writesBefore",start);result.put("writesAfter",writes(db));
            result.put("readbackHash",put(view+"/"+name+"/readback.json",data));
            put(view+"/"+name+"/consumed.json",result);
            System.out.println("D12_READ_ONLY "+view+" rows="+count+" changes="+(writes(db)-start));
        }
    }
    void observe(SQLiteDatabase db,String view){
        long start=writes(db);
        Map<String,Object> rows=OriginalResearchR24.page(db,view,"",0,10);
        assertEquals(start,writes(db));assertTrue(n(rows,"pageRows")>0);
        String snapshot=OriginalResearchR24.version(db);
        String entry=("R11".equals(view)?"ConfirmationReadR24":"R14".equals(view)?"NeuralReadR24":"ExactGraphR24")+"#page";
        Map<String,Object> domain=obj("datasetHash",id(Arrays.asList(snapshot,view,rows.get("sourceRecords"),rows.get("points"))),
                "inputHash",id(rows),"abi",FrozenConfirmationR30.currentSemantics(),
                "role","R11".equals(view)?"CONFIRM":"FUTURE","sourceRun",id(Arrays.asList(view,snapshot,rows)),
                "revision",0,"target","ORIGINAL:"+view,"parent","READ_ONLY_SOURCE_SET",
                "availableAt",System.currentTimeMillis(),"throughOrdinal",0,
                "addressRule","LOCAL_SQLITE_SNAPSHOT_RECORD_SET_WITHOUT_SELECT_LABELS");
        Product p=new Product(db,view,entry,JsonR27.write(rows),domain,false,-1,-1);
        p.observe("records","",false);
        p.observe("empty",id("CONTROLLED_ABSENT_"+view),true);
        p.reject();assertEquals(start,writes(db));
    }
    Product published(SQLiteDatabase db,String view,String run,EvalContextR27 ctx){
        boolean arm="R06".equals(view);
        try(Cursor c=db.rawQuery("SELECT r.summary_json,r.source_revision,r.dataset_hash,r.source_commit,r.role,"+
                "r.from_ordinal,r.through_ordinal,r.recorded_at,r.policy_hash FROM r30r1_analysis_run r "+
                "WHERE r.run_id=? AND r.status='COMMITTED' AND EXISTS (SELECT 1 FROM r30r1_research_measure m "+
                "WHERE r.run_id=m.run_id AND "+(arm?"m.kind='ATOM_PAIRED_GAIN'":"m.measure_key=?")+" AND m.payload_json=r.summary_json)",
                arm?new String[]{run}:new String[]{run,view})){
            assertTrue(view+" original missing",c.moveToFirst());
            String raw=c.getString(0);
            Map<?,?> original=(Map<?,?>)JsonR27.parse(raw),contract=(Map<?,?>)original.get("sourceContract");
            assertEquals(COMMIT,c.getString(3));assertEquals(COMMIT,contract.get("source"));
            assertEquals(ctx.data.datasetHash,c.getString(2));assertEquals(ctx.data.datasetHash,contract.get("dataset"));
            assertEquals(c.getLong(1),n(contract,"revision"));assertEquals(c.getString(4),contract.get("role"));
            assertEquals(c.getString(8),contract.get("policy"));assertEquals(c.getLong(5),n(contract,"from"));
            assertEquals(c.getLong(6),n(contract,"through"));
            if(!arm)assertEquals(view,original.get("viewId"));
            Map<String,Object> domain=obj("datasetHash",c.getString(2),"inputHash",s(contract,"input"),
                    "abi",s(contract,"abi"),"role",c.getString(4),"sourceRun",run,"revision",c.getLong(1),
                    "target",view+"@"+c.getLong(5)+".."+c.getLong(6),"parent",c.getString(8),
                    "throughOrdinal",c.getLong(6),"availableAt",Math.max(c.getLong(7),n(contract,"available")));
            boolean labels=!"R16".equals(view);
            return new Product(db,view,arm?"ResearchStoreR30R1#paired":"ResearchObservatoryR30R1#product",
                    raw,domain,labels,labels?c.getLong(6):-1,ctx.data.ordinals[ctx.data.size()-1]+1);
        }
    }
}
