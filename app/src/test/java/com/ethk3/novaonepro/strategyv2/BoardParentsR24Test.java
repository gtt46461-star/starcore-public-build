package com.ethk3.novaonepro.strategyv2;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;

public final class BoardParentsR24Test {
    @Test public void allGramEntriesAgreeWithSamplingWithoutReplacement(){
        for(int site=1;site<=10;site++)for(int alt=1;alt<=10;alt++)for(int set:new int[]{7,14,28,56}){
            var a=new BoardParentsR24.Block();var b=new BoardParentsR24.Block();
            a.put((site<<11)|7);b.put((alt<<11)|set);
            int overlap=Integer.bitCount(7&set);
            int good=site==alt?9*overlap:9-overlap;
            assertEquals(10*good-81,a.dot(b));
            var pair=new BoardParentsR24.Pair();
            for(int i=0;i<64;i++)pair.put(i%2,(site<<11)|7,(alt<<11)|set);
            assertEquals(32*a.dot(b),pair.cross[0]);
            assertEquals(site==alt&&set==7,pair.residual()==0.);
        }
        var missing=new BoardParentsR24.Pair();
        for(int i=0;i<60;i++)missing.put(i%2,i%2==0?2055:0,i%2!=0?4110:-1);
        assertEquals(0.,missing.residual(),0.);
    }
    @Test public void supportedBlocksDoNotRepeatOrInventLongWindows(){
        assertArrayEquals(new int[0],BoardParentsR24.widths(19));
        assertArrayEquals(new int[]{10},BoardParentsR24.widths(20));
        assertArrayEquals(new int[]{10,100,150},BoardParentsR24.widths(301));
        assertArrayEquals(new int[]{10,100,1000},BoardParentsR24.widths(2001));
        assertArrayEquals(new int[]{10,100,1000,1733},BoardParentsR24.widths(3467));
        assertArrayEquals(new int[]{10,100,1000,4096},BoardParentsR24.widths(9700));
        var x=new BoardParentsR24.Block();var y=new BoardParentsR24.Block();
        x.put(2055);y.put(4103);
        assertEquals(0.,x.relativeChange(y),0.);
        x.put(2055);y.put(4103);
        double small=x.relativeChange(y),dist=x.distance(y);
        for(int i=2;i<100;i++){x.put(2055);y.put(4103);}
        assertEquals(dist,x.distance(y),1.e-12);
        assertTrue(x.relativeChange(y)>small*40);
        assertEquals(0.,x.relativeChange(x),0.);
    }
    static EvolutionLoopR27.Member path(EvalContextR27 c,String op,int lag,int profile){
        var m=new EvolutionLoopR27.Member();
        m.spec=BoardFieldR24Test.contract(op,lag,0);m.tau=1.;
        int stop=c.split.trainTo;
        var t=m.trace=new ReplayEvaluatorR27.Trace(c.data.size(),c.split.trainFrom,c.split.selectTo,0,1.);
        for(int i=t.from;i<t.to;i++){
            t.skipped[i]=false;
            t.act[i]=profile!=2||i<stop-100;
            t.bind(i,profile==1?(i<stop-100?1:10):profile==2?4:i%10+1);
            for(int k=0;k<3;k++)t.k3[3*i+k]=profile==2?k+3:k;
        }
        return m;
    }
    @Test public void trainingDecisionsChooseDifferentRepairsAndIgnoreLaterOutcomes(){
        var d=BoardFieldR24Test.moving(1880,440,7,8,4);
        var r=new StatsR27.SplitMix(12);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var a=path(c,TRANSPORT,1,1);var b=path(c,POOL,2,2);var z=path(c,RELATION,3,0);
            var list=new ArrayList<>(List.of(a,b,z));
            var stats=new LinkedHashMap<String,Object>();
            var growth=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var study=new BoardParentsR24(growth,list);
            assertSame(a.spec,study.repair);assertSame(b.spec,study.selector);
            assertNotNull(study.right);
            assertNotEquals(study.left.ast.op,study.right.ast.op);
            assertEquals(3*128L*c.split.trainSize(),growth.budget.spentThisGeneration());
            var saved=JsonR27.write(stats);
            for(var m:list){
                Arrays.fill(m.trace.hit,(byte)1);
                Arrays.fill(m.trace.act,c.split.selectFrom,c.split.selectTo,false);
                m.kept=new MemberChoicesR24(m,c);m.trace=null;
            }
            Collections.reverse(list);
            var restored=new LinkedHashMap<String,Object>();
            new BoardParentsR24(new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,restored),list);
            assertEquals(saved,JsonR27.write(restored));
            assertThrows(IllegalArgumentException.class,()->new BoardParentsR24.Path(a,c).at(c.split.selectFrom));
            var ruled=study.propose("I13",r);
            if(ruled!=null)assertEquals(List.of(b.hash()),ruled.meta.parents);
            assertTrue(stats.containsKey(BoardTimingR24.KEY));
            var fused=study.propose("I11",r);assertNotNull(fused);assertTrue(BoardBlendR24.blend(fused.ast));
            assertEquals(0,fused.position);assertEquals(2,fused.meta.parents.size());
            assertThrows(IllegalStateException.class,()->study.propose("I11",r));
            var repaired=study.propose("I10",r);
            if(repaired!=null){
                assertEquals(0,repaired.position);
                assertEquals(List.of(a.hash()),repaired.meta.parents);
            }
            var view=new StringBuilder();
            BoardParentsR24.append(view,InductionReadbackR24.row(JsonR27.parse(JsonR27.write(stats))),1,d.datasetHash);
            assertTrue(view.toString().contains("相邻两段各 100 期"));
            assertTrue(view.toString().contains("跨机制融合"));
            assertTrue(view.toString().contains("信号密度变化"));
            study.entry.put("formal",true);
            assertThrows(IllegalStateException.class,()->BoardParentsR24.append(new StringBuilder(),stats,1,d.datasetHash));
            assertFalse(new BoardParentsR24(new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,
                    new LinkedHashMap<>()),list).supports("I13"));
        }
    }
}
