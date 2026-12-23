package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotionTreeR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardJourneyR24.TAG;

/** Mechanical checks, with planted and inverted conditional effects. None
 * of these outcomes represent a live issue, an asset or a real return. */
public final class BoardMotionTreeR24Test {
    private static int[] assignment(int shift){
        int[] y=new int[K];
        for(int i=0;i<K;i++)y[i]=(i+shift)%K;
        return y;
    }
    private static double[] baseline(){
        double[] p=new double[K*K];Arrays.fill(p,.1);return p;
    }
    private static final double[] UNIFORM={.25,.25,.25,.25};
    private static Stamp signal(int t){
        var s=new Stamp();s.x[0]=t&1;s.x[1]=(t>>>1)&1;return s;
    }
    private static void legal(double[] p){
        for(int i=0;i<K;i++){
            double row=0.,col=0.;
            for(int j=0;j<K;j++){
                assertTrue(p[i*K+j]>0.&&p[i*K+j]<1.);
                row+=p[i*K+j];col+=p[j*K+i];
            }
            assertEquals(1.,row,1.e-9);assertEquals(1.,col,1.e-9);
        }
    }
    @Test public void twoIndependentVerificationBandsAndNoCreditInheritance(){
        var good=new BoardMotionTreeR24();
        var reversed=new BoardMotionTreeR24();
        var flat=new BoardMotionTreeR24();
        for(int t=0;t<MIN;t++){
            for(var tree:List.of(good,reversed,flat)){
                var s=signal(t);
                double[] p=baseline();tree.issue(s,t,p,UNIFORM);
                assertArrayEquals(baseline(),p,0.);
                assertEquals(0,tree.passed);
                int shift=t&1;
                if(tree==flat)shift=3;
                if(tree==reversed&&t>=MIN-BLOCK)shift^=1;
                tree.learn(s,assignment(shift),t+1);
                final int time=t;
                assertThrows(IllegalArgumentException.class,()->tree.learn(s,assignment(0),time+2));
            }
        }
        assertEquals(1,good.passed);assertEquals(1,reversed.judged);assertEquals(0,reversed.passed);
        assertEquals(0,flat.nominated);
        var first=signal(MIN);var p=baseline();good.issue(first,MIN,p,UNIFORM);
        assertEquals(0.,first.mix,0.);assertFalse(first.forecast);
        assertArrayEquals(baseline(),p,0.);
        assertThrows(IllegalArgumentException.class,()->good.learn(first,assignment(0),MIN));
    }
    @Test public void conditionalEffectsCanNestAndReturnAndBadRegimesLoseInfluence(){
        var tree=new BoardMotionTreeR24();
        double[] fast={1.,0.,0.,0.};
        int prior=-1,returns=0;
        double before=0.,after=0.,back=0.;
        for(int t=0;t<2200;t++){
            var s=signal(t);double[] p=baseline();tree.issue(s,t,p,fast);
            legal(p);
            int shift=t&3;
            if(t>=760&&t<880){
                before+=s.mix;
                if(prior!=s.node)returns++;
                prior=s.node;
                assertTrue(p[shift]>.1);
            }
            if(t>=900&&t<1300)shift=(shift+5)%K;
            if(t>=1340&&t<1560)shift=(shift+5*(t/4%2))%K;
            if(t>=900&&t<928)after+=s.mix;
            if(t>=2072)back+=s.mix;
            tree.learn(s,assignment(shift),t+1);
        }
        assertTrue(tree.maximumDepth>=2&&tree.passed>=3&&returns>100);
        assertTrue(before/120.>after/28.);
        assertTrue(back/128.>.6);
        assertTrue(tree.nodes.size()<=1+2*tree.settled/MIN);
    }
    @Test public void lateSettlementIsNotReassignedToANewTest(){
        var tree=new BoardMotionTreeR24();var late=signal(4);
        for(int t=0;t<40;t++){
            var s=t==4?late:signal(t);tree.issue(s,t,baseline(),UNIFORM);
            if(t!=4)tree.learn(s,assignment(t&1),t+1);
        }
        int held=tree.nodes.get(0).fit.samples;tree.learn(late,assignment(4),41);
        assertEquals(held,tree.nodes.get(0).fit.samples);
        assertEquals(1,tree.stale);assertEquals(40,tree.settled);
        var r=new Stamp();tree.issue(r,42,baseline(),UNIFORM);
        assertThrows(IllegalArgumentException.class,()->tree.learn(r,assignment(2),42));
    }
    @Test public void evidenceMovesOnlyTheHorizonThatMadeTheOverconfidentForecast(){
        var s=new Stamp();s.issued=100;s.forecast=true;
        Arrays.fill(s.base,.1);Arrays.fill(s.candidate,.1);
        for(int i=0;i<K;i++)for(int j=0;j<K;j++)
            s.candidate[i*K+j]=i==j?.91:.01;
        var x=new Memory();var y=new Memory();
        x.learn(assignment(5),s,101,0);y.learn(assignment(5),s,101,1);
        assertEquals(StrictMath.log(10.),x.drawdown,1e-12);assertEquals(0.,y.drawdown,0.);
        x.age(500,0);assertEquals(StrictMath.log(10.),x.drawdown,1e-12);
        s.issued=500;x.learn(assignment(0),s,501,0);
        assertTrue(x.drawdown<.1);
    }
    static ReplayDatasetR27 changing(int n){
        var d=ReplayDatasetR27.synthetic(n,20261223,null);var r=new Random(4170);
        int[][] y=new int[n][];
        for(int t=0;t<n;t++){
            if(t<3||r.nextInt(7)==0){y[t]=d.draws[t].clone();continue;}
            long b=BoardJourneyR24.movement(y[t-2],y[t-1]);
            int diameter=0;
            for(int i=0;i<K;i++)diameter+=cycle(i,b);
            int shift=(diameter<=55?0:5)+r.nextInt(3);
            y[t]=new int[K];
            for(int i=0;i<K;i++)y[t][i]=y[t-2][(i+shift)%K];
            // Keep every board bijective, perturb two paths together.
            int i=r.nextInt(10),j=r.nextInt(10);
            int a=y[t][i];y[t][i]=y[t][j];y[t][j]=a;
        }
        return d.withDraws(y);
    }
    static PolicySpecR27 tree(){
        return BoardProgramR24.policy(PolicyAstR27.leaf(OP,TAG,TAG|1),
                IdeaFamilyR27.meta("I07","GENERATE",0,27,"test"));
    }
    @Test public void allSiteReplayNextIssueAndRealPolicyEncodingAgree(){
        var spec=tree();
        assertTrue(BoardProgramR24.contract(spec));
        assertTrue(FormulaMechanismR24.applicationInput(spec));
        assertTrue(spec.canonical().contains(ABI));
        assertFalse(BoardProgramR24.valid(PolicyAstR27.leaf(OP,0,1)));
        assertFalse(BoardProgramR24.valid(PolicyAstR27.leaf(OP,TAG,TAG)));
        assertEquals(spec.fullJson(),PolicySpecR27.parse(spec.fullJson()).fullJson());
        int gene=BoardPreferenceR24.code(CODE,2,5,1);
        assertTrue(BoardProgramR24.valid(PolicyAstR27.leaf(BoardPreferenceR24.OP,TAG,TAG|1,gene)));
        assertEquals(OP,BoardPreferenceR24.provider(BoardPreferenceR24.law(gene)));
        var d=changing(1630);
        int t=d.size()-1;
        var stream=new BoardFieldR24.Stream(spec.ast,d);
        for(int i=0;i<d.size();i++){
            var q=stream.advance(d.draws,i,true);
            if(q!=null)legal(stream.p);
        }
        var learner=stream.motion;
        assertTrue(learner.passed>0&&learner.applied>0&&learner.changed>0);
        var report=new LinkedHashMap<String,Object>();
        BoardTreeNoteR24.measured(report,stream);
        assertTrue(BoardTreeNoteR24.applied(report));
        assertEquals(learner.passed,new BoardTreeNoteR24.Record(report.get(BoardTreeNoteR24.KEY)).passed);
        try(var f=new FeatureCacheR27(d);var clean=new FeatureCacheR27(d)){
            var gate=new BirthGateR27(f,SplitR27.of(d,null).trainTo).checkCandidate(spec);
            assertTrue(gate.detail,gate.ok);
            var trace=ReplayEvaluatorR27.run(spec,f,d.draws,1.,0,d.size());
            BoardFieldR24.Frame[] box={null};
            double[] a=ReplayEvaluatorR27.predictNext(spec,clean,1,null,null,box);
            assertNotNull(box[0]);assertEquals(trace.at(t),box[0].selected);
            assertArrayEquals(stream.p,box[0].values,0.);
            assertArrayEquals(stream.rank,box[0].merit,0.);
            assertEquals(trace.at(t),a[14],0.);
            for(int i=0;i<K;i++)assertEquals(trace.lastProbs[i],a[i],0.);
            for(int i=0;i<3;i++)assertEquals(trace.k3[3*t+i],a[10+i],0.);
            assertEquals(trace.act[t]?1.:0.,a[13],0.);
        }
    }
    @Test public void changingTheUnrevealedSuffixCannotChangeAnyPreDrawChoiceOrBranch(){
        int end=684;var d=changing(900);
        var x=d.draws.clone();for(int i=end;i<x.length;i++){
            x[i]=d.draws[i].clone();int z=x[i][0];x[i][0]=x[i][8];x[i][8]=z;
        }
        var other=d.withDraws(x);var n=tree().ast;
        var a=new BoardFieldR24.Stream(n,d);var b=new BoardFieldR24.Stream(n,other);
        for(int i=0;i<=end;i++){
            a.advance(d.draws,i,true);b.advance(other.draws,i,true);
            assertEquals(a.chosen,b.chosen);
            assertArrayEquals(a.p,b.p,0.);
            assertArrayEquals(a.rank,b.rank,0.);
            assertEquals(a.motion.passed,b.motion.passed);
            assertEquals(a.motion.applied,b.motion.applied);
        }
        assertTrue(a.motion.applied>0);
    }
}
