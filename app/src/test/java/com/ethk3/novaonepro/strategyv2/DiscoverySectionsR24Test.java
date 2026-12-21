package com.ethk3.novaonepro.strategyv2;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.DiscoveryPagesR24.*;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.NEXT;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;

public final class DiscoverySectionsR24Test {
    private static byte[] wide(String source,String extension,boolean formal){
        var r=new LinkedHashMap<String,Object>();
        r.put("datasetHash",source);r.put("generation",0);
        var x=new LinkedHashMap<String,Object>();
        x.put("dataset",source);x.put("generation",0);x.put("independent",false);x.put("formal",false);
        x.put("state","BUDGET_WAIT");x.put("scope","TRAIN_INDUCTION");
        x.put("version",TripleRuleR24.ABI);x.put("law",TripleLineageR24.law(0));
        x.put("extension","参".repeat(72000));
        r.put(TripleLineageR24.PLAN,x);
        var y=new LinkedHashMap<>(x);
        y.put("formal",formal);y.put("index",0);y.put("version",MatrixLineageR24.ABI);
        y.put("scope","TRAIN");y.put("extension",extension);
        r.put(MatrixLineageR24.PLAN,List.of(y));r.put(MatrixLineageR24.REVIEW,Map.of());
        ResearchSheetR24.seal(r);
        return JsonR27.write(r).getBytes(StandardCharsets.UTF_8);
    }
    private static String grouped(String source,byte[] first,byte[] tail){
        int[] reads={0};
        String rendered=DiscoverySectionsR24.describe(0,source,part->{
            byte[] b=++reads[0]>=4?tail:first;
            return project(b.length,pos->Arrays.copyOfRange(b,pos,Math.min(b.length,pos+PAGE)),part);
        });
        assertEquals(4,reads[0]);return rendered;
    }
    @Test public void wholeRelationPairsStayTogetherAcrossLargeNonSurfaceReceipts(){
        String source=StatsR27.sha256("test");
        var a=wide(source,"甲".repeat(76000),false);var b=wide(source,"乙".repeat(76000),false);
        var invalid=wide(source,"乙".repeat(76000),true);
        assertEquals(a.length,b.length);
        String expected=DiscoverySummaryR24.describe(0,source,new String(wide(source,"",false),StandardCharsets.UTF_8));
        assertTrue(expected.contains("三项条件交互")&&expected.contains("多窗口矩阵"));
        assertEquals(expected,grouped(source,a,a));assertEquals(expected,grouped(source,b,b));
        assertThrows(IllegalStateException.class,()->grouped(source,a,b));
        assertThrows(IllegalStateException.class,()->grouped(source,invalid,invalid));
        var tampered=new String(a,StandardCharsets.UTF_8).replace("参","伪").getBytes(StandardCharsets.UTF_8);
        assertThrows(IllegalStateException.class,()->grouped(source,a,tampered));
        var huge=wide(source,"甲".repeat(140000),false);
        assertThrows(DiscoverySectionsR24.Overflow.class,()->grouped(source,huge,huge));
    }
    static String scan(String source,int generation,byte[] first,byte[] second){
        int[] calls={0};
        String text=DiscoverySectionsR24.describe(generation,source,part->{
            byte[] b=(calls[0]++==0?first:second);int[] cursor={0};
            var r=project(b.length,pos->{
                assertEquals(cursor[0],pos);cursor[0]+=PAGE;
                return Arrays.copyOfRange(b,pos,Math.min(b.length,pos+PAGE));
            },part);
            assertTrue(cursor[0]>=b.length);
            return r;
        });
        assertEquals(2,calls[0]);return text;
    }
    private static String envelope(Map<String,Object> record,String extension){
        var m=JointStudyR24Test.reopened(record);
        var note=read(m,NEXT);
        note.put("extension",Arrays.asList(extension,List.of(-0.,.1,2.e-230)));
        SurfaceStudyR24Test.reseal(note);
        ResearchSheetR24.seal(m);
        m.put("archive","无关".repeat(80000));
        return JsonR27.write(m);
    }
    @Test public void bothPassesCheckTheSameEntireReceiptBeforeDisplayingAnything(){
        var d=ReplayDatasetR27.synthetic(3500,45,null);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var note=AllocationReviewR24Test.selected(c).get(NEXT);
            var r=new LinkedHashMap<String,Object>();
            r.put("generation",0);r.put("datasetHash",d.datasetHash);r.put(NEXT,note);
            ResearchSheetR24.seal(r);
            var expected=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(r));
            assertTrue(expected.contains("全排列候选"));
            var view=envelope(r,"甲\n\\\"世".repeat(15000));
            var changed=view.replace("甲","乙");
            byte[] a=view.getBytes(StandardCharsets.UTF_8),bad=changed.getBytes(StandardCharsets.UTF_8);
            byte[] b=envelope(r,"乙\n\\\"世".repeat(15000)).getBytes(StandardCharsets.UTF_8);
            assertEquals(a.length,b.length);
            assertTrue(a.length>DiscoverySummaryR24.BYTE_CAP&&a.length<=LIMIT);
            assertEquals(expected,scan(d.datasetHash,0,a,a));
            assertEquals(expected,scan(d.datasetHash,0,b,b));
            // A different but equally valid second receipt, forged data
            // outside the first projection, and identity drift all fail.
            assertThrows(IllegalStateException.class,()->scan(d.datasetHash,0,a,b));
            assertThrows(IllegalStateException.class,()->scan(d.datasetHash,0,bad,a));
            assertThrows(IllegalStateException.class,()->scan(d.datasetHash,0,a,bad));
            assertThrows(IllegalStateException.class,()->scan(d.datasetHash,1,a,a));
            assertThrows(IllegalStateException.class,()->scan(StatsR27.sha256("other"),0,a,a));
            var tooBig=envelope(r,"极".repeat(140000)).getBytes(StandardCharsets.UTF_8);
            assertThrows(DiscoverySectionsR24.Overflow.class,()->scan(d.datasetHash,0,tooBig,tooBig));
            assertThrows(IllegalStateException.class,()->scan(d.datasetHash,0,a,Arrays.copyOf(a,a.length-1)));
        }
    }
}
