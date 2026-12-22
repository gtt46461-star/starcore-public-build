package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PairedReplayRunnerR30R1.*;
import static com.ethk3.novaonepro.strategyv2.RepairPairedResearchR30Test.contract;

public final class BoardPairR24Test {
    static PairedReplayRunnerR30R1 pair(PolicySpecR27 p,EvalContextR27 c,Protocol protocol){
        return new PairedReplayRunnerR30R1(contract(c,p),p,"selector",c,1.,2,64,protocol);
    }
    @Test public void theActualJointOwnerAndItsDisabledSelectorAreComparedOnTheSamePhysicalRow(){
        var d=CausalRowsR24Test.dataset(1431,328,694,1431).withDraws(
                ReplayDatasetR27.synthetic(1431,78813,null).draws);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var base=BoardFieldR24Test.contract(TRANSPORT,0,0);
            for(var p:List.of(base,BoardTimingR24Test.child(base,BoardTimingR24.CHANGE),BoardBlendR24Test.mix())){
                var tr=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,c.split.selectTo);
                assertNotNull(c.scores(p));assertFalse(c.holdsScoresR31(p));
                try(var scoped=c.borrowScoresR31(p)){assertNotNull(scoped.board);}
                assertTrue(ResearchStudyTaskR30R1.componentsR31(p,2).stream()
                        .anyMatch(a->a.supported()&&a.path.equals("selector")));
                for(var protocol:Protocol.values()){
                    var test=pair(p,c,protocol);
                    assertFalse(BoardProgramR24.contract(test.without));
                    test=restore(test.snapshot(),c);
                    while(!test.complete()){
                        int before=test.cursor(),delta=test.advance(c,95);
                        assertTrue(delta<=95&&delta>0);
                        assertEquals(before+delta,test.cursor());assertEquals(test.cursor()*4,test.boardProof.length());
                        if(before==285||before==855)c.trimUnusedScoresR31();
                        test=restore(test.snapshot(),c);
                    }
                    List<?> rows=(List<?>)((Map<?,?>)JsonR27.parse(test.snapshot())).get("observations");
                    int n=0;Set<Integer> seen=new HashSet<>();
                    for(int t=c.split.selectFrom;t<c.split.selectTo;t++){
                        int code=Integer.parseInt(test.boardProof.substring(t*4,t*4+4),16);
                        if(tr.skipped[t]){assertEquals(0,code);continue;}
                        int pos=tr.at(t);seen.add(pos);assertEquals(pos,(code>>>10)&15);
                        assertEquals(tr.act[t],(code&BoardPairR24.TAKE)!=0);
                        int mask=0;for(int k=0;k<3;k++)mask|=1<<tr.k3[3*t+k];assertEquals(mask,code&1023);
                        var observed=(List<?>)rows.get(n++);
                        assertEquals(d.ordinals[t],((Number)observed.get(0)).longValue());
                        assertEquals(tr.hit[t]==1?0.:1.,((Number)observed.get(1)).doubleValue(),1e-12);
                        assertEquals(!tr.act[t]?.70:tr.hit[t]==1?0.:1.,((Number)observed.get(2)).doubleValue(),1e-12);
                    }
                    String desc=p.ast+" eligible="+n+" selected="+seen;
                    assertTrue(desc,n>0);assertEquals(n,rows.size());
                    assertTrue(desc,seen.size()>1);
                    var straight=pair(p,c,protocol);
                    while(!straight.complete())straight.advance(c,256);
                    assertEquals(straight.snapshot(),test.snapshot());
                }
            }
        }
    }
    @Test public void aForcedExposureControlCannotBeInstalledAsTheReplacement(){
        var d=ReplayDatasetR27.synthetic(3000,30,null);
        var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
        assertFalse(SwitchGraphR24.open(p.ast));
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var r=pair(p,c,Protocol.RETRAIN_REMOVED);
            var a=r.contract;
            var g=new ResearchGainR30R1(a.fromOrdinal,a.throughOrdinal,64,4,200,r.lossR31());
            for(long i=a.fromOrdinal;i<=a.throughOrdinal;i++)g.add(i,0.,1.);
            var e=g.estimate();long now=System.currentTimeMillis();
            assertEquals(ResearchAdviceR30R1.Action.PRUNE_COMPONENT,
                    ResearchAdviceR30R1.component(a,"selector",e,a.throughOrdinal+1,now).action);
            assertEquals(ResearchAdviceR30R1.Action.NONE,ResearchAdviceR30R1.field(a,e,a.throughOrdinal+1,now).action);
        }
    }
    @Test public void resealingAnInventedSiteCannotMakeItAnOriginal(){
        var d=BoardFieldR24Test.moving(1250,430,1,2,4);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var p=BoardFieldR24Test.contract(TRANSPORT,0,0);
            var r=pair(p,c,Protocol.RETRAIN_REMOVED);
            while(!r.complete())r.advance(c,128);
            for(String changed:new String[]{BoardPairR24.KEY,"observations","withBias","selectorWith"}){
                var m=(Map<String,Object>)JsonR27.parse(r.snapshot());m.remove("stateHash");
                if(BoardPairR24.KEY.equals(changed))m.put(changed,"0001"+r.boardProof.substring(4));
                else if("observations".equals(changed))((List<?>)m.get(changed)).remove(0);
                else if("selectorWith".equals(changed))m.put(changed,new LinkedHashMap<>());
                else ((List<Object>)m.get(changed)).set(0,.1);
                m.put("stateHash",StatsR27.sha256(JsonR27.write(m)));
                c.trimUnusedScoresR31();
                assertThrows(IllegalArgumentException.class,()->restore(JsonR27.write(m),c));
            }
        }
    }
}
