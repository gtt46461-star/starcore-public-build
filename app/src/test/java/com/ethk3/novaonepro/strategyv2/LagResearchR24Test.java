package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import static com.ethk3.novaonepro.strategyv2.LagResearchR24.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

@SuppressWarnings("unchecked")
public class LagResearchR24Test {
    static ReplayDatasetR27 data(int step,boolean copy){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1600,1983,null);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        long base=TargetIssueResolver.sequenceOrdinalSU1("202609101001");
        int[] last=null;
        for(int t=0;t<d.size();t++){
            int[] v=d.draws[t].clone();
            if(copy&&last!=null){
                int source=last[2];
                for(int i=0;i<10;i++)if(v[i]==source){v[i]=v[4];v[4]=source;break;}
            }
            long ord=base+t*step;
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(ord),ord,v));
            last=v;
        }
        return ReplayDatasetR27.of(rows);
    }
    static Map<String,Object> make(EvalContextR27 ctx){
        return ResearchObservatoryR30R1.compute("R03",ctx,Collections.emptyList(),19);
    }
    @Test public void everyTensorCellAndFourLossArms(){
        try(FeatureCacheR27 cache=new FeatureCacheR27(data(1,true));
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(cache.data,null),null)){
            Map<String,Object> frame=make(c);
            LagResearchR24.validate(frame,c,19);
            ResearchObservatoryR30R1.classifyFrameR335(frame);
            Map<String,Object> visible=ResearchFrameBoundR30R1.project(frame);
            assertEquals(Boolean.TRUE,frame.get("usableResearchProduct"));
            assertEquals(20,((List)visible.get("points")).size());
            assertTrue(((List)visible.get("edges")).size()>=9);
            Window w=new Window((String)visible.get(DATA),(String)frame.get(DIGEST));
            assertEquals(w.last(),c.data.ordinals[c.split.selectTo-1]);
            assertEquals(256,w.size());
            Map tensor=(Map)frame.get("directedLag");
            int cells=0;
            for(int p=1;p<=10;p++)for(int s=1;s<=10;s++)for(int k=0;k<LAGS.length;k++){
                Edge e=w.edge(s,p,LAGS[k]);
                assertEquals(256,e.n);
                double actual=((Number)((List)((List)tensor.get("values")).get(p-1)).get((s-1)*4+k)).doubleValue();
                assertEquals(actual,e.effect,1e-14);
                assertTrue(e.lower<=e.effect+1e-12&&e.effect<=e.upper+1e-12);
                if(p==s||e.lag>3)assertFalse(e.eligible);
                cells++;
            }
            Edge edge=w.edge(3,5,1);
            assertEquals(256,edge.match);
            assertTrue(edge.eligible);
            assertEquals(.9,edge.effect,1e-15);
            assertTrue(edge.cross<edge.baseline&&edge.cross<edge.self&&edge.cross<edge.shuffled);
            assertEquals(-.1,w.edge(4,5,1).effect,1e-15);
            assertTrue(w.sample(3,5,1,0).contains("打乱"));
            Map wrong=new LinkedHashMap(frame);wrong.put(DATA,frame.get(DATA)+" ");
            try{validate(wrong,c,19);fail();}catch(IllegalArgumentException expected){}
            try{new Window((String)wrong.get(DATA),(String)frame.get(DIGEST));fail();}catch(IllegalArgumentException expected){}
            System.out.println("R24_CH5 cells="+cells+" peers="+((List)visible.get("edges")).size()+
                " support="+edge.n+" plantedOnly=["+edge.baseline+","+edge.self+","+edge.cross+","+edge.shuffled+"]");
        }
    }
    @Test public void gapsAreNotZerosOrEdges(){
        try(FeatureCacheR27 cache=new FeatureCacheR27(data(2,false));
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(cache.data,null),null)){
            Map<String,Object> frame=make(c);
            ResearchObservatoryR30R1.classifyFrameR335(frame);
            Window w=new Window((String)frame.get(DATA),(String)frame.get(DIGEST));
            assertEquals(false,frame.get("usableResearchProduct"));
            assertTrue(((List)frame.get("edges")).isEmpty());
            assertTrue(((List)frame.get("points")).isEmpty());
            assertTrue(w.sample(3,5,1,0).contains("排除"));
            for(int k:LAGS){
                assertEquals(0,w.count(k));
                assertTrue(Double.isNaN(w.edge(1,2,k).effect));
            }
            assertTrue(choices((Map)frame.get("directedLag"),2).isEmpty());
        }
    }
    @Test public void onlyPeerArcsWithExactLagAndSufficientSupportCanBeProposed(){
        try(FeatureCacheR27 cache=new FeatureCacheR27(data(1,false));
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(cache.data,null),null)){
            Map<String,Object> frame=make(c);
            Map lag=(Map)frame.get("directedLag");
            List<Object> values=(List)((List)lag.get("values")).get(4);
            Collections.fill(values,-.01);
            values.set(16,.9);
            values.set(2,.9);values.set(3,.9);
            assertTrue(choices(lag,5).isEmpty());
            values.set(9,.1);
            assertArrayEquals(new int[]{3,2,9},choices(lag,5).get(0));
            for(String key:new String[]{"support","present","values"})
                Collections.swap((List)((List)lag.get(key)).get(4),9,2);
            Collections.swap((List)lag.get("columns"),9,2);
            assertArrayEquals(new int[]{3,2,2},choices(lag,5).get(0));
            ((List)((List)lag.get("support")).get(4)).set(2,199L);
            assertTrue(choices(lag,5).isEmpty());
            ((List)((List)lag.get("present")).get(4)).set(2,false);
            try{choices(lag,5);fail();}catch(IllegalArgumentException expected){}
        }
    }
}
