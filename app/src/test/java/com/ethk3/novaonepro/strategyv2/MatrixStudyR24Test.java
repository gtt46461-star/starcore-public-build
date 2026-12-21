package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixLineageR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.record;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.BUILD;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.budget;

@SuppressWarnings("unchecked")
public final class MatrixStudyR24Test {
    static ReplayDatasetR27 data(){return TripleSearchR24Test.overlap(1470,6702);}
    static void bind(Map<String,Object> stats,EvalContextR27 c,List<EvolutionLoopR27.Pending> all,int g){
        List<String> ids=new ArrayList<>();
        for(var p:all)ids.add(p.spec.policyHash());
        stats.put("birthPolicyHashes",ids);stats.put("birthBuildR24",BUILD);
        stats.put("datasetHash",c.data.datasetHash);
        BirthCohortR24.record(stats,BUILD,g,c.split.selectSize(),all,new SuccessiveHalvingR27.Result());
        nominate(stats,c,g,BUILD);
    }
    @Test public void paidExpressionsAreRecreatedAfterRestartAndSplicedReceiptsAreRejected(){
        var d=data();
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var small=new CreationBudgetR31(0,120,100);
            var rejected=new LinkedHashMap<String,Object>();
            assertTrue(propose(c,0,6,1,small,rejected,BUILD).isEmpty());
            assertEquals("BUDGET_WAIT",plan(rejected,0).get("state"));
            assertEquals(0,small.spentThisGeneration());
            Map<String,Object> previous=null;
            Set<String> laws=new HashSet<>(),shapes=new HashSet<>();
            for(int g=0;g<4;g++){
                Map<String,Object> stats=new LinkedHashMap<>();
                var b=budget();
                if(previous!=null){
                    assertNull(carry(previous,c,g,"WRONG_BUILD"));
                    stats.put(PREVIOUS,carry(previous,c,g,BUILD));
                    assertNotNull(stats.get(PREVIOUS));
                }
                var specs=propose(c,g,6,g==0?20:1,b,stats,BUILD);
                var all=new ArrayList<EvolutionLoopR27.Pending>();
                long before=b.spentThisGeneration(),bill=0;
                for(var p:plans(stats))bill+=((Number)row(p).get("cost")).longValue();
                assertEquals(before,bill);
                if(g==0)assertTrue(specs.size()>=2);
                for(var s:specs){
                    int i=index(s);var r=plan(stats,i);
                    laws.add(s.ast.op);shapes.add(topology(s.ast,true));
                    assertTrue(valid(s.ast));
                    assertEquals(s.policyHash(),r.get("child"));
                    assertEquals(s.fullJson(),r.get("formula"));
                    assertNotNull(admitted(reopened(stats),s,c,g,6,b,BUILD));
                    assertEquals(before,b.spentThisGeneration());
                    assertFalse(inherited(s,Collections.emptyMap()));
                    if(g==0&&i==0){
                        var tampered=reopened(stats);
                        ((Map<String,Object>)row(plan(tampered,i).get("bank"))).put("attempts",0);
                        assertNull(admitted(tampered,s,c,g,6,b,BUILD));
                        assertNull(admitted(stats,s,c,g,6,small,BUILD));
                        assertNull(admitted(stats,s.withSelector(s.position,s.rule,0,.4,s.meta),c,g,6,b,BUILD));
                    }
                    all.add(record(c,s));
                }
                measure(stats,all,c,BUILD);
                StringBuilder display=new StringBuilder();
                MatrixReceiptR24.append(display,reopened(stats),g,c.data.datasetHash);
                if(!all.isEmpty()){
                    assertTrue(display.toString().contains("校正"));
                    assertTrue(display.toString().contains("跨窗交互合并"));
                    assertTrue(display.toString().contains("近 10 期 × 此前 90 期"));
                    assertTrue(display.toString().contains("超长期 1000 期"));
                }
                for(var p:all){
                    var s=p.spec;int i=index(s);
                    var saved=row(row(stats.get(REVIEW)).get(Integer.toString(i)));
                    assertEquals(false,saved.get("independent"));assertEquals(false,saved.get("formal"));
                    assertEquals(true,saved.get("executed"));assertEquals("BORN",saved.get("admission"));
                    assertEquals(digest(plan(stats,i)),saved.get("plan"));
                    assertEquals(s.ast.size()-2+MatrixPolicyR24.Cut.values().length-1
                            +s.meta.parents.size()+(s.program==null?0:1),((List<?>)saved.get("controls")).size());
                    System.out.println("PROBE MATRIX_DEVELOPMENT "+g+" #"+i+" "+s.position+" "+s.ast+" "+saved.get("state"));
                    if(g==0&&i==0){
                        assertEquals(saved.get("passed"),inspect(reopened(stats),p,c,g,6,b,BUILD)==null);
                        var fake=reopened(stats);
                        var result=(Map<String,Object>)row(row(fake.get(REVIEW)).get("0"));
                        result.put("weak",12345);
                        assertThrows(RuntimeException.class,()->inspect(fake,p,c,0,6,b,BUILD));
                    }
                }
                bind(stats,c,all,g);
                assertNotNull(stats.get(NEXT));
                var forged=reopened(stats);int next=g+1;
                ((Map<String,Object>)row(forged.get(NEXT))).put("origin","replaced");
                assertThrows(RuntimeException.class,()->carry(forged,c,next,BUILD));
                previous=reopened(stats);
            }
            assertEquals(new HashSet<>(LAWS),laws);assertTrue(shapes.size()>=4);
        }
    }
    @Test public void noReadBeyondFormationAndInsufficientHistoryCannotCreateLongSpans(){
        int n=1870,limit=980;
        var d=TriplePolicyR24Test.changes(n,0,900,-1,41);
        var swapped=TriplePolicyR24Test.changes(n,0,n,-1,42).draws.clone();
        for(int i=0;i<limit;i++)swapped[i]=d.draws[i].clone();
        var changed=d.withDraws(swapped);
        var panel=new MatrixPanelR24(d,0,limit);
        var alternate=new MatrixPanelR24(changed,0,limit);
        assertTrue(panel.spans.contains(10)&&panel.spans.contains(100));assertFalse(panel.spans.contains(1000));
        var a=new MatrixGrowthR24(panel,MEMORY,6,1,Collections.emptySet());
        var b=new MatrixGrowthR24(alternate,MEMORY,6,1,Collections.emptySet());
        a.grow(null,null,-1);b.grow(null,null,-1);
        assertEquals(digest(a.record()),digest(b.record()));
        var longer=new MatrixPanelR24(TriplePolicyR24Test.changes(3400,0,1600,-1,2),0,3100);
        assertTrue(longer.spans.contains(1000));
        var exact=new MatrixExpressionR24(MatrixProgramR24Test.series(DEEP,10,1000).kids[0]);
        assertFalse(longer.offer(999,exact));assertTrue(longer.offer(1000,exact));
    }
}
