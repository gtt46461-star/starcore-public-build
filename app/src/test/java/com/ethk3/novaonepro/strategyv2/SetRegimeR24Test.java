package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.row;
import static com.ethk3.novaonepro.strategyv2.SetMotionR24.FIRST;

/** Mechanism and refusal tests. No generated row is a forecast receipt. */
public final class SetRegimeR24Test {
    static final int LEFT=FIRST+4,RIGHT=FIRST+24;
    private static List<Example> sequence(boolean pair,boolean reverse,boolean explained){
        var rows=new ArrayList<Example>();
        for(int k=0;k<3;k++)for(int i=0;i<(k==0?128:64);i++){
            var x=new double[N];Arrays.fill(x,.1);
            boolean a=(i&1)!=0,b=(i&2)!=0;
            x[LEFT]=a?.13:.07;x[RIGHT]=b?.09:.11;
            int h=((pair?a!=b:a)^(reverse&&k==2))?1:0;
            if(explained)x[5]=h/3.;
            rows.add(new Example(x,h,false,k));
        }
        return rows;
    }
    @Test public void noMarginalCorrelationYetTheInducedProgramRecognizesTheJointState(){
        var q=sequence(true,false,false);
        var plan=new LinkedHashMap<String,Object>();
        var program=RuleInductionR24.learn(q,0,plan);
        assertNotNull(program);
        assertTrue(program.usesSetMotion());
        assertEquals(List.of(compare(SAME_SIDE,LEFT,RIGHT,8),TAKE,WAIT),program.code());
        var again=parse(JsonR27.parse(JsonR27.write(program.code())));
        for(var r:q)assertEquals(r.hit==1,again.choose(r.inputs));
        double[] x=q.get(1).inputs;
        x[LEFT]=Double.NaN;assertFalse(again.choose(x));
        x[LEFT]=.1;assertFalse(again.choose(x));
        var read=row(JsonR27.parse(JsonR27.write(plan)));
        var text=new StringBuilder();SetRegimeR24.describe(text,read);
        assertTrue(text.toString().contains("后两段均支持 1 次"));
        row(((List<?>)read.get(SetRegimeR24.KEY)).get(0)).put("accepted",false);
        assertThrows(RuntimeException.class,()->SetRegimeR24.describe(new StringBuilder(),read));
        assertNull(RuleInductionR24.learn(q,0,new LinkedHashMap<>(),false));
    }
    @Test public void laterReversalCannotReNominateANewPair(){
        var rows=sequence(true,true,false);var log=new ArrayList<Object>();
        assertEquals(0,SetRegimeR24.nominate(rows,log,1));
        assertEquals(1,log.size());
        assertEquals(compare(SAME_SIDE,LEFT,RIGHT,8),row(log.get(0)).get("op"));
        assertEquals(false,row(log.get(0)).get("accepted"));
        assertNull(RuleInductionR24.learn(rows,0,new LinkedHashMap<>()));
        assertEquals(0,SetRegimeR24.nominate(sequence(true,false,true),new ArrayList<>(),1));
        assertEquals(0,SetRegimeR24.nominate(rows.subList(0,200),new ArrayList<>(),1));
    }
    @Test public void aSingleResidualAlsoNeedsThreeDatedBlocksAndCompleteSupport(){
        var rows=sequence(false,false,false);
        var log=new ArrayList<Object>();
        int expected=compare(TEST,8,LEFT,0);
        assertEquals(expected,SetRegimeR24.nominate(rows,log,1));
        var rule=RuleInductionR24.learn(rows,0,new LinkedHashMap<>());
        assertEquals(List.of(expected,WAIT,TAKE),rule.code());
        for(var r:rows)assertEquals(r.hit==1,rule.choose(r.inputs));
        for(var r:rows)if(r.segment==1)r.inputs[LEFT]=Double.NaN;
        assertEquals(0,SetRegimeR24.nominate(rows,new ArrayList<>(),1));
        assertEquals(0,SetRegimeR24.nominate(sequence(false,false,true),new ArrayList<>(),1));
    }
    @Test public void inducedOperandsAreReallyReadOnReplayAndAtTheLiveBoundary(){
        var tree=RuleInductionR24.learn(sequence(true,false,false),0,new LinkedHashMap<>());
        var opposite=new RuleProgramR24(tree.code().get(0),WAIT,TAKE);
        var p=RuleProgramR24Test.policy(tree);
        var q=RuleProgramR24Test.policy(opposite);
        // Apply the executable to a completely different set of
        // permutations. Check the wiring, not its win rate.
        var d=ReplayDatasetR27.synthetic(2543,44271,null);
        try(var f=new FeatureCacheR27(d)){
            var a=ReplayEvaluatorR27.run(p,f,d.draws,1,0,d.size());
            var b=ReplayEvaluatorR27.run(q,f,d.draws,1,0,d.size());
            assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.k3,b.k3);
            assertArrayEquals(a.pActual,b.pActual,0.);assertArrayEquals(a.pHit,b.pHit,0.);
            int yes=0,no=0;
            for(int i=0;i<d.size();i++){
                if(i<1000)assertFalse(a.act[i]||b.act[i]);
                assertFalse(a.act[i]&&b.act[i]);
                if(a.act[i])yes++;
                if(b.act[i])no++;
            }
            assertTrue(yes+" "+no,yes>100&&no>100);
            var next=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(p.fullJson()),f,1);
            for(int j=0;j<10;j++)assertEquals(a.lastProbs[j],next[j],0.);
            assertEquals(a.act[d.size()-1]?1:0,next[13],0.);
            var partial=ReplayEvaluatorR27.run(p,f,d.draws,1,2200,d.size());
            for(int i=2200;i<d.size();i++)assertEquals(a.act[i],partial.act[i]);
        }
    }
    @Test public void blockClockIsFixedByPredrawInputsNotWinsOrTheDisclosureOfTheTargets(){
        int end=1000;var d=TriplePolicyR24Test.changes(2200,0,1400,-1,715);
        var tr=new ReplayEvaluatorR27.Trace(d.size(),0,end,4,1.,true);
        for(int i=0;i<end;i++){
            if(i>=500&&i<750)continue;
            tr.probabilityRows[i]=ChoiceGeometryR24Test.score(7);
            tr.skipped[i]=false;tr.hit[i]=(byte)(i%2);
        }
        var rows=(SetRegimeR24.Ordered)RuleInductionR24.examples(d,tr,0,end);
        assertEquals(500,rows.clock.split);
        assertEquals(896,rows.clock.second); // 50 rows to restart the score clock, then 96
        assertArrayEquals(new int[]{400,96,104},rows.clock.issued);
        assertArrayEquals(rows.clock.issued,rows.clock.known);
        for(int i=0;i<end;i++){tr.skipped[i]=i%3==0;tr.hit[i]=(byte)(1-tr.hit[i]);}
        var altered=(SetRegimeR24.Ordered)RuleInductionR24.examples(d,tr,0,end);
        assertEquals(rows.clock.split,altered.clock.split);assertEquals(rows.clock.second,altered.clock.second);
        assertArrayEquals(rows.clock.issued,altered.clock.issued);
        assertTrue(altered.clock.known[0]<rows.clock.known[0]);
        var plan=new LinkedHashMap<String,Object>();RuleInductionR24.learn(rows,0,plan);
        var page=row(JsonR27.parse(JsonR27.write(plan)));
        var text=new StringBuilder();SetRegimeR24.describe(text,page);
        assertTrue(text.toString().contains("可测 96"));
        var copy=new ArrayList<>(rows.clock.receipt());copy.set(8,97);
        page.put(SetRegimeR24.CALENDAR,copy);
        assertThrows(RuntimeException.class,()->SetRegimeR24.describe(new StringBuilder(),page));
    }
    @Test public void lateResultsCannotReopenAPreviousBlockOrIncreaseItsSampleCount(){
        var d=TriplePolicyR24Test.changes(2100,0,1000,-1,911);
        d=LagPolicyR24Test.changed(d,d.size(),499,5);
        var clock=new SetRegimeR24.Schedule(0,1000);
        for(int t=0;t<1000;t++)clock.offer(t);
        assertEquals(500,clock.split);assertEquals(750,clock.second);
        assertEquals(-1,clock.account(d,499));
        assertTrue(RankRepairR24.known(d,499,1000));
        assertEquals(1,clock.account(d,500));
        assertArrayEquals(new int[]{0,1,0},clock.known);
        var sparse=new SetRegimeR24.Schedule(0,1000);
        for(int i=640;i<1000;i++)sparse.offer(i);
        assertEquals(832,sparse.split);assertEquals(928,sparse.second);
        var cold=new SetRegimeR24.Schedule(0,1000);
        for(int i=900;i<1000;i++)cold.offer(i);
        assertEquals(1000,cold.split);assertEquals(1000,cold.second);
    }
    @Test public void missingOrUndatedMotionNeverMakesANewRule(){
        var rows=sequence(true,false,false);
        var log=new ArrayList<Object>();
        for(int i=0;i<rows.size();i++){
            var e=rows.get(i);
            rows.set(i,new Example(e.inputs,e.hit,true));
        }
        assertEquals(0,SetRegimeR24.nominate(rows,log,1));assertTrue(log.isEmpty());
        assertNull(RuleInductionR24.learn(rows,0,new LinkedHashMap<>()));
    }
}
