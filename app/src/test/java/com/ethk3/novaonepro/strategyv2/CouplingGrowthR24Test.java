package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.CouplingAxesR24.*;

public class CouplingGrowthR24Test {
    private static CouplingFitR24 planted(boolean pair,boolean reverse){
        var rng=new Random(79);
        var x=new double[3][10000];var y=new int[1000];
        for(int t=0;t<1000;t++){
            double high=Double.NEGATIVE_INFINITY;
            for(int j=0;j<K;j++){
                int p=K*t+j;
                for(double[] v:x)v[p]=rng.nextGaussian();
                double gain=pair?(x[0][p]>0.?x[1][p]:-x[1][p]):x[0][p]*x[1][p];
                if(reverse&&t>=800)gain=-gain;
                if(gain>high){high=gain;y[t]=j;}
            }
        }
        Node[] nodes={op("zscore",leaf(ReceiptMatrixR24.TRANSITION,3)),
                op("zscore",leaf(ReceiptMatrixR24.ORBIT,4)),op("zscore",leaf("path_lift",1))};
        return new CouplingFitR24(nodes,x,y,0,400,800,1000,pair);
    }
    @Test public void independentTailCanOnlyVetoTheOneFrozenEdge(){
        for(boolean pair:new boolean[]{true,false}){
            var a=planted(pair,false);var b=planted(pair,true);
            assertSame(a.train(),a.nested);assertEquals(1,a.confirmed);
            assertSame(b.train(),b.linear);assertEquals(0,b.confirmed);
            assertTrue(a.tailGain>0.&&b.tailGain<0.);
            assertEquals(9,a.queries);assertEquals(0,a.law);
            assertEquals(a.nested.toString(),b.nested.toString());
            assertEquals(a.linear.toString(),b.linear.toString());
            assertArrayEquals(new int[]{400,400,200},a.counts());
            assertTrue(BirthGateR27.fitsR24(a.nested,6));
            assertNull(RouteGuardR24.reject(a.nested));
            assertEquals(pair?"if":"mul",a.interaction(a.law).op);
        }
    }
    @Test public void agreementPenalizesReversalsAndCannotMintCopies(){
        var a=new Table();var b=new Table();var c=new Table();var d=new Table();
        for(int i=0;i<450;i++){
            a.add(i%10,i%10);b.add(i%10,i%10);c.add(i%10,9-i%10);d.add(0,0);
        }
        assertTrue(a.agreement(b)>0.);assertTrue(a.agreement(c)<0.);assertEquals(0.,a.agreement(d),0.);
        var m=new CouplingFitR24.SystemFit();
        double[][] x=new double[3][K];double[] edge=new double[K];
        for(int j=0;j<K;j++){
            x[0][j]=x[2][j]=j;x[1][j]=j%3;edge[j]=3.*x[1][j]-x[0][j];
        }
        for(int i=0;i<50;i++)m.score(x,0,edge,1,false);
        assertEquals(0.,m.scoreAgainst(new double[3]),0.);
    }
    static CreationBudgetR31 budget(){return new CreationBudgetR31(15,1L<<40,1L<<32);}
    static IdeaFamilyR27.Context scope(EvalContextR27 c,int generation,Map<String,Object> stats){
        var ctx=new IdeaFamilyR27.Context();ctx.generation=generation;
        ctx.evaluation=c;ctx.couplings=new CouplingGrowthR24(c,budget(),generation,6,stats,List.of());
        return ctx;
    }
    @Test public void actualProgramUsesTheLedgerAndPreservesARealParent(){
        var d=TriplePolicyR24Test.changes(1720,0,700,-1,872);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var stats=new LinkedHashMap<String,Object>();
            var ic=scope(c,0,stats);
            for(var family:List.of(new IdeaI01FrequencyReversionR27(),new IdeaI02GapCycleR27())){
                var p=family.propose(new StatsR27.SplitMix(8525),ic);
                assertTrue(stats.toString(),CouplingGrowthR24.owns(p));
                assertEquals(PolicySpecR27.Rule.SCORE_QUANTILE,p.rule);assertEquals(.30,p.rate,0.);
                assertTrue(FormulaMechanismR24.structural(p));assertTrue(BirthGateR27.candidateContract(p).ok);
                assertEquals(p.fullJson(),PolicySpecR27.parse(p.fullJson()).fullJson());
                assertTrue(FormulaDescriptionR24.read(p.policyHash(),p.fullJson()).recipe.startsWith("跨期联立"));
                assertTrue(FormulaMechanismR24.applicationInput(p));
                ic.couplings.bind(List.of(p));
                assertTrue(JsonR27.write(stats).contains(p.policyHash()));
                var result=FormulaExecutionR24.evaluate(c,p);
                var measured=FormulaExecutionR24.measure(c,p,0,result.trace);
                assertNotNull(measured);assertTrue(measured.trained()&&measured.used());
                assertTrue(measured.scored>0&&measured.changed>0);
                assertTrue(measured.scored<=c.split.selectSize());
                var rec=new LinkedHashMap<String,Object>();
                var child=family.mutate(p,new StatsR27.SplitMix(98),scope(c,1,rec));
                assertNotNull(rec.toString(),child);
                assertEquals(List.of(p.policyHash()),child.meta.parents);
                assertEquals(CouplingGrowthR24.REBUILD,child.meta.operator);
                assertEquals(p.position,child.position);assertEquals(p.rule,child.rule);
                assertNotEquals(p.ast.toString(),child.ast.toString());
                assertNull(family.mutate(p,new StatsR27.SplitMix(98),ic));
            }
        }
    }
    @Test public void actualGenerationSurvivesColdRestoreAndReturnsBothSelectionDecisions(){
        var d=TriplePolicyR24Test.changes(1330,0,802,-1,918);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;cfg.births=0;
        cfg.minPerFamily=1;
        var sink=new R27BirthGateTest.Recorder();
        String snapshot;
        try(var f=new FeatureCacheR27(d);var e=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            e.step();e.step();snapshot=e.snapshot();
        }
        var births=(Map<?,?>)((Map<?,?>)JsonR27.parse(snapshot)).get("genStats");
        var trials=(List<?>)births.get(CouplingGrowthR24.KEY);assertNotNull(trials);
        var sent=new HashSet<String>();
        for(var object:trials){
            var r=(Map<?,?>)object;
            assertEquals("H_TRAIN",r.get("scope"));assertEquals(false,r.get("formal"));
            assertEquals(false,r.get("independent"));assertEquals("PROPOSED",r.get("state"));
            assertTrue(sent.add((String)r.get("policy")));
        }
        assertEquals(2,sent.size());
        try(var f=new FeatureCacheR27(d);var e=EvolutionLoopR27.restore(snapshot,cfg,f,sink,()->0L)){
            e.step();e.step();e.step();
            assertEquals(6,e.step);
            var result=(Map<?,?>)((Map<?,?>)JsonR27.parse(e.snapshot())).get("genStats");
            var outcomes=(Map<?,?>)result.get("couplingSelectionR24");
            assertEquals(sent,outcomes.keySet());
            for(String id:sent){
                String state=(String)outcomes.get(id);
                assertTrue(state,state.startsWith("RETIRED/")||state.equals("SURVIVED_SELECT"));
                assertTrue(sink.events.toString(),sink.events.stream().anyMatch(a->a.equals("P|"+id+"|BORN")));
            }
        }
    }
    @Test public void batchArrivalCannotSupplyAFalseWindowOrAConstantSlotOrder(){
        var raw=TriplePolicyR24Test.changes(1790,0,1050,800,42);
        for(boolean constant:new boolean[]{false,true}){
            List<ReplayDatasetR27.Row> rows=new ArrayList<>();
            for(int i=0;i<raw.size();i++){
                long known=raw.openTimeR31[i>=395&&i<780?780:i]+500L;
                int[] x=constant?raw.draws[0].clone():raw.draws[i];
                rows.add(new ReplayDatasetR27.Row(raw.issues[i],raw.ordinals[i],x,raw.openTimeR31[i],
                        known,ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
            }
            var data=ReplayDatasetR27.of(rows);
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var a=new CouplingAxesR24(c,9,0,700);
                assertEquals(360,a.support[2]);assertEquals(395,a.right[2]);
                assertEquals(0,a.right[3]);
                for(int h=0;h<WIDTH.length;h++)if(a.right[h]>0){
                    int end=a.right[h];assertEquals(WIDTH[h],a.support[h]);
                    for(int t=end-WIDTH[h];t<end;t++)assertTrue(usable(c,t,700));
                }
                assertTrue(boundaries(c)[0]<395);
                var stats=new LinkedHashMap<String,Object>();
                var p=scope(c,0,stats).couplings.propose("I01",9,false,new StatsR27.SplitMix(855),null);
                if(constant){
                    assertNull(p);assertTrue(stats.toString().contains("NO_NEW_AXES"));
                }else{
                    assertNotNull(p);assertTrue(stats.toString().contains("intervals"));
                }
            }
        }
    }
    @Test public void heldBackLabelsDoNotEnterAnyChoiceOrCoefficient(){
        var d=TriplePolicyR24Test.changes(1720,0,720,80,80);var s=SplitR27.of(d,null);
        var flipped=d.draws.clone();
        for(int t=s.trainTo;t<d.size();t++){
            int[] row=d.draws[t].clone();
            for(int i=0;i<K;i++)row[i]=11-row[i];
            flipped[t]=row;
        }
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,s,null);
            var other=new EvalContextR27(cache,s,flipped)){
            assertFalse(usable(c,80,s.trainTo));
            var a=new LinkedHashMap<String,Object>();var b=new LinkedHashMap<String,Object>();
            for(boolean rank:new boolean[]{false,true}){
                var p=scope(c,0,a).couplings.propose(rank?"I02":"I01",10,rank,new StatsR27.SplitMix(97),null);
                var q=scope(other,0,b).couplings.propose(rank?"I02":"I01",10,rank,new StatsR27.SplitMix(97),null);
                assertNotNull(a.toString(),p);assertEquals(p.fullJson(),q.fullJson());
                assertEquals(JsonR27.write(a),JsonR27.write(b));
            }
            assertThrows(IllegalArgumentException.class,()->new CouplingAxesR24(c,1,0,s.trainTo+1));
            var narrow=new CreationBudgetR31(15,3000,300);var rejected=new LinkedHashMap<String,Object>();
            var g=new CouplingGrowthR24(c,narrow,0,6,rejected,List.of());
            assertNull(g.propose("I02",10,true,new StatsR27.SplitMix(1),null));
            assertEquals(0L,narrow.spentThisGeneration());assertTrue(rejected.isEmpty());
        }
    }
}
