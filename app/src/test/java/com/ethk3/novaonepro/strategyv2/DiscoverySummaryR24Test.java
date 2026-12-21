package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.DescriptorChallengeR24Test.*;
import static org.junit.Assert.*;

public class DiscoverySummaryR24Test {
    private static final class Capture extends R27BirthGateTest.Recorder{
        String text;
        @Override public void generation(Map<String,Object> r){text=JsonR27.write(r);}
    }
    static String runSteps(int i){
        var data=fixture(i);
        var cfg=BranchScheduleR24Test.config();cfg.nullControl=false;
        var sink=new Capture();
        try(var cache=new FeatureCacheR27(data);
            var loop=new EvolutionLoopR27(cfg,cache,sink,()->0L)){
            loop.sourceCommit=hash("descriptor challenge fixture").substring(0,40);
            loop.gateMaxDepth=6;
            for(int k=0;k<7;k++)loop.step();
        }
        assertNotNull(sink.text);
        return sink.text;
    }
    // Route complete records through the same byte and projection
    // boundaries as the SQLite reader, including all corruptions.
    private static String render(int id,String source,String text){
        byte[] bytes=text.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if(bytes.length<=DiscoverySummaryR24.BYTE_CAP)return DiscoverySummaryR24.describe(id,source,text);
        DiscoveryPagesR24.Fetch fetch=offset->Arrays.copyOfRange(bytes,offset,
                Math.min(bytes.length,offset+DiscoveryPagesR24.PAGE));
        try{
            String view=DiscoveryPagesR24.project(bytes.length,fetch);
            return DiscoverySummaryR24.describe(id,source,view);
        }catch(DiscoverySectionsR24.Overflow overflow){
            return DiscoverySectionsR24.describe(id,source,
                    part->DiscoveryPagesR24.project(bytes.length,fetch,part),bytes.length>3*DiscoverySummaryR24.BYTE_CAP);
        }
    }
    @Test public void validatesFinalizedRecordsForBothRetentionAndRejection(){
        for(int index:new int[]{33,-1}){
            String json=runSteps(index);
            var generation=obj(JsonR27.parse(json));
            int serial=((Number)generation.get("generation")).intValue();
            String id=(String)generation.get("datasetHash");
            String actual=render(serial,id,json);
            assertTrue(actual,actual.contains(index<0?"筛选区间配对比较未胜描述对照":"保留研究，仍需未来验证"));
            assertTrue(actual.contains("描述对照"));
            assertTrue(actual.contains("本轮关系式")&&actual.contains("拟合期最佳描述对照"));
            assertTrue(actual,actual.contains(index<0?"198 次，命中次数差（关系式减对照）+0 次":
                    "57 次，命中次数差（关系式减对照）+13 次"));
            assertTrue(actual.contains("思路 ")&&actual.contains("策略 "));
            assertFalse(actual.contains("盈亏"));
            assertThrows(IllegalStateException.class,()->render(serial+1,id,json));
            assertThrows(IllegalStateException.class,()->render(serial,hash("wrong"),json));
            for(int n=0;n<8;n++){
                var r=obj(JsonR27.parse(json));
                var t=obj(r.get(InductionLedgerR24.KEY));
                switch(n){
                    case 0:t.put("retained",index<0);break;
                    case 1:t.put("source",hash("other"));break;
                    case 2:t.put("result","ACTIVE");break;
                    case 3:t.put("receipt",hash("pending"));break;
                    case 4:obj(t.get("fit")).put("formal",true);break;
                    case 5:t.put("excludeNext",999);break;
                    case 6:obj(t.get("fit")).put("primaryLag",0);break;
                    case 7:t.put("feedback",hash("stale"));break;
                }
                if(n<7){t.remove("feedback");t.put("feedback",hash(t));}
                String corrupt=JsonR27.write(r);
                assertThrows("mutation "+n,IllegalStateException.class,
                        ()->render(serial,id,corrupt));
            }
        }
    }
    @Test public void channelOrderIncludesRobustEvenWhenChangeChannelIsAbsent(){
        var d=DiscoveryCohortR24Test.multiple();
        try(var cache=new FeatureCacheR27(d);
            var ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var pool=new DiscoveryCohortR24();
            var cost=SymbolicInductionR24Test.budget();
            var proposals=pool.reserve(ctx,0,72,6,cost,0);
            List<EvolutionLoopR27.Pending> pending=new ArrayList<>();
            for(var policy:proposals){
                var p=new EvolutionLoopR27.Pending();
                p.spec=policy;p.state="BORN";p.tau=ctx.temperature(policy);
                p.trace=ctx.selectTrace(policy,p.tau);pending.add(p);
            }
            pool.measure(ctx,0,pending,cost,null);
            var receipt=new LinkedHashMap<String,Object>();
            pool.finish(pending,List.of(),receipt);
            receipt.put("generation",0L);receipt.put("datasetHash",d.datasetHash);
            var extra=(List<?>)receipt.get(DiscoveryCohortR24.KEY);
            assertEquals(2,extra.size());
            String all=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(receipt));
            assertTrue(all,all.contains("第 1 位")&&all.contains("第 4 位")&&all.contains("第 8 位"));
            assertTrue(all.contains("未胜过全部去支对照"));
            receipt.put(DiscoveryCohortR24.KEY,List.of(extra.get(1)));
            String narrow=DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(receipt));
            assertTrue(narrow,narrow.contains("第 8 位 ·")&&!narrow.contains("第 4 位 ·"));
            for(var invalid:List.of(List.of(extra.get(0),extra.get(0)),List.of(extra.get(1),extra.get(0)))){
                receipt.put(DiscoveryCohortR24.KEY,invalid);
                assertThrows(IllegalStateException.class,
                        ()->DiscoverySummaryR24.describe(0,d.datasetHash,JsonR27.write(receipt)));
            }
        }
    }

}
