package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardActionStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardTimingR24.*;

public final class BoardActionStudyR24Test {
    @Test public void learnsAnInteractionEvenWhenBothMarginalEffectsAreZero(){
        var tape=new BoardFieldR24.Tape(240);
        var fit=new Fit();
        int[] opened=new int[10];int[] masks={7,14,28,56,112,224,448,896,769,515};
        for(int t=0;t<240;t++){
            int x=t%2,y=t/2%2;
            tape.position[t]=(byte)(1+t%10);
            for(int i=0;i<10;i++){
                tape.rows.matrix[t*10+i]=(char)(masks[i]|(x<<11)|(y<<13));
                opened[i]=1+(i+(x==y?0:5))%10;
            }
            fit.add(tape,t,opened);
        }
        var best=fit.nominate();
        assertEquals(CONTEXT,best.law);assertEquals(1,best.a);assertEquals(3,best.b);
        assertTrue(best.evidence()>0);
        assertEquals(240.,Arrays.stream(best.n).sum(),1e-8);
        assertNull(new Fit().nominate());
    }
    static Comparison segment(boolean failed){
        var c=new Comparison();
        for(int t=0;t<120;t++){
            int hit=(t%3==0||t%5==0)?1:0;
            c.add(t%4==0,failed?t%6==1:t%6==0,hit);
        }
        return c;
    }
    @Test public void eachGateMayRejectAndAnEmptyChildCannotPass(){
        assertTrue(keep(segment(false),segment(false)));
        assertFalse(keep(segment(true),segment(false)));
        assertFalse(keep(segment(false),segment(true)));
        assertFalse(keep(segment(false),new Comparison()));
    }
    static Map<String,Object> input(ReplayDatasetR27 d,PolicySpecR27 p){
        Map<String,Object> stats=new LinkedHashMap<>();
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var member=new EvolutionLoopR27.Member();member.spec=p;
            var growth=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var q=propose(growth,List.of(member));
            var raw=(Map<?,?>)stats.get(KEY);
            assertNotNull(raw);assertEquals(p.policyHash(),raw.get("parent"));
            assertNotNull(raw.get("question"));
            if(q!=null){
                assertTrue(uses(q));assertEquals(q.policyHash(),raw.get("policy"));
                assertEquals(Collections.singletonList(p.policyHash()),q.meta.parents);
                assertTrue(BoardProgramR24.contract(q));assertTrue(BirthGateR27.candidateContract(q).ok);
            }else assertEquals("VETO",raw.get("state"));
            assertNull(propose(growth,List.of(member)));
            stats.put("generation",1L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String info=DiscoverySummaryR24.describe(1,d.datasetHash,JsonR27.write(stats));
            assertTrue(info,info.contains("十位联选 · 出手条件研究")&&info.contains("原规则")&&info.contains("后段"));
            assertTrue(DiscoveryPagesR24.keep(KEY));
            stats.put("generation",2L);
            assertThrows(RuntimeException.class,()->DiscoverySummaryR24.describe(2,d.datasetHash,JsonR27.write(stats)));
            return stats;
        }
    }
    @Test public void selectionAndFutureRowsCannotNominateOrReplaceAnActionRule(){
        var d=ReplayDatasetR27.synthetic(1800,811,null);
        var p=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        int end=SplitR27.of(d,null).trainTo;
        var labels=d.draws.clone();
        for(int j=end;j<d.size();j++)labels[j]=d.draws[(j+11)%d.size()].clone();
        var x=(Map<?,?>)input(d,p).get(KEY);
        var y=(Map<?,?>)input(d.withDraws(labels),p).get(KEY);
        for(String k:List.of("code","question","state","blocks","policy","tested"))
            assertEquals(k,JsonR27.write(x.get(k)),JsonR27.write(y.get(k)));
    }
}
