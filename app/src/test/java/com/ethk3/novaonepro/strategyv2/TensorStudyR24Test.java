package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;
import static com.ethk3.novaonepro.strategyv2.RankFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.RetiredQuestionR24Test.*;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.reopened;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.read;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;

public final class TensorStudyR24Test {
    private static final Node SOURCE=leaf("crosscond",2),WINDOW=leaf("fdecay",6,128),INTERVAL=leaf("meangap",8,32);
    static Node model(){return op(TENSOR,SOURCE,WINDOW,INTERVAL);}
    @Test public void magnitudeAndThirdOrderMatterEvenWhenAllOrdinalRanksStayTheSame(){
        var geom=new RankFieldR24();
        var r=new Random(11);
        double[] a=new double[K],b=new double[K],c=new double[K],d=new double[K];
        double[][] x=new double[DIM][K],y=new double[DIM][K];
        for(int i=0;i<140;i++){
            for(int j=0;j<K;j++){
                a[j]=r.nextDouble();b[j]=r.nextDouble();c[j]=r.nextDouble();
                d[j]=c[j]*c[j]*c[j];
            }
            assertTrue(geom.tensor(a,b,c,0,Cut.FULL,x));
            for(int j=0;j<DIM;j++){
                assertEquals(0.,Arrays.stream(x[j]).sum(),1.e-11);
                assertTrue(dot(x[j],x[j])>1.e-14);
                if(j>=MAIN)for(int k=0;k<(j==7?7:4);k++)assertEquals(0.,dot(x[j],x[k]),1.e-11);
            }
            assertTrue(geom.tensor(a,b,d,0,Cut.FULL,y));
            assertFalse(Arrays.equals(x[7],y[7]));
            for(Cut cut:new Cut[]{Cut.OTHER,Cut.NO_THIRD}){
                assertTrue(geom.tensor(a,b,c,0,cut,x));assertTrue(geom.tensor(a,b,d,0,cut,y));
                for(int j=0;j<DIM;j++)assertArrayEquals(x[j],y[j],0.);
            }
            assertTrue(geom.tensor(a,b,c,0,Cut.PAIR_ONLY,x));
            assertTrue(geom.tensor(a,b,c,0,Cut.FULL,y));
            for(int j=0;j<7;j++)assertArrayEquals(x[j],y[j],0.);
            assertEquals(0.,dot(x[7],x[7]),0.);
        }
        Arrays.fill(c,1.);assertFalse(geom.tensor(a,b,c,0,Cut.FULL,x));
        c[3]=Double.NaN;assertFalse(geom.tensor(a,b,c,0,Cut.NO_THIRD,x));
    }

    @Test public void rejectShadowOperandsAndForgedThirdParents(){
        var s=RankSurfaceR24Test.spec(model());
        for(var bad:Arrays.asList(op(TENSOR,SOURCE,WINDOW,WINDOW),op(TENSOR,WINDOW,SOURCE,INTERVAL),
                op(TENSOR,SOURCE,leaf("oddeven",4,8),INTERVAL),op(TENSOR,SOURCE,INTERVAL,WINDOW))){
            assertThrows(IllegalArgumentException.class,()->type(bad));
            assertFalse(BirthGateR27.candidateContract(s.withAst(bad,s.meta)).ok);
        }
        var p=op(TENSOR,leaf("crosscond",7),leaf("fdecay",9,64),leaf("meangap",3,8));
        assertEquals(new FormulaMechanismR24(s).strategy,
                new FormulaMechanismR24(s.withAst(p,s.meta)).strategy);
        assertNotEquals(new FormulaMechanismR24(s).idea,
                new FormulaMechanismR24(s.withAst(op(JOINT,SOURCE,WINDOW),s.meta)).idea);
        assertTrue(BirthGateR27.candidateContract(s).ok);
        assertEquals(s.fullJson(),PolicySpecR27.parse(s.fullJson()).fullJson());
    }
    static double[] trial(ReplayDatasetR27 d,int end,Cut cut,Audit a){
        int n=10*d.size();double[] out=new double[n];
        RankSurfaceR24.run(model(),d,1,d.draws,end,out,new double[n],new double[n],cut,a);
        return out;
    }
    @Test public void allSixBoundInterventionsAndTheLiveReaderConserveIssuedProbabilities(){
        int n=2381;var d=RankSurfaceR24Test.data(n,1603,622,50,-1,false);
        var a=new Audit();a.tape=new RankTapeR24(n);
        var full=trial(d,n,Cut.FULL,a);
        assertArrayEquals(full,trial(d,n,Cut.FULL,null),0.);
        assertEquals(1,a.third.late);assertTrue(a.interactions>0);
        for(Cut mode:RankTapeR24.MODES)
            assertArrayEquals(mode.name(),trial(d,n,mode,null),a.tape.stream(mode),0.);
        var changed=RankSurfaceR24Test.data(n,1603,622,50,622,false);
        var second=trial(changed,n,Cut.FULL,null);
        assertArrayEquals(Arrays.copyOf(full,6730),Arrays.copyOf(second,6730),0.);
        assertFalse(Arrays.equals(full,second));
        var live=RankSurfaceR24Test.data(n,1603,622,50,n-1,true);
        var s=RankSurfaceR24Test.spec(model());
        // An unsupported final row must remain unavailable, even if
        // it would have produced a winner. Then test the last earlier
        // supported prefix without depending on its label or success.
        try(var f=new FeatureCacheR27(live);var real=new FeatureCacheR27(d)){
            var ref=ReplayEvaluatorR27.run(s,real,d.draws,1,0,n);
            var p=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(s.fullJson()),f,1);
            assertTrue(ref.skipped[n-1]);assertTrue(Double.isNaN(full[10*(n-1)]));
            for(double x:p)assertTrue(Double.isNaN(x));
        }
        int cut=n;
        while(cut>0&&!Double.isFinite(full[10*(cut-1)]))cut--;
        assertTrue(cut>1610&&cut<n);
        var prefix=RankSurfaceR24Test.data(cut,1603,622,50,-1,false);
        var next=RankSurfaceR24Test.data(cut,1603,622,50,cut-1,true);
        try(var f=new FeatureCacheR27(next);var real=new FeatureCacheR27(prefix)){
            var ref=ReplayEvaluatorR27.run(s,real,prefix.draws,1,0,cut);
            var p=ReplayEvaluatorR27.predictNext(PolicySpecR27.parse(s.fullJson()),f,1);
            assertFalse(ref.skipped[cut-1]);
            for(int j=0;j<10;j++){
                assertEquals(ref.lastProbs[j],p[j],0.);
                assertEquals(full[10*(cut-1)+j],p[j],0.);
            }
            for(int j=0;j<3;j++)assertEquals(ref.k3[3*(cut-1)+j],p[10+j],0.);
            assertEquals(ref.act[cut-1]?1:0,p[13],0.);
        }
    }
    static Map<String,Object> donors(EvalContextR27 c){
        var r=ActionStudyR24Test.pair(c,WINDOW,1);
        var z=RankSurfaceR24Test.spec(INTERVAL);
        r.survivors.add(execute(c,z));
        var snapshot=question(c,r);
        nominate(snapshot,r,c,0,6,budget());return reopened(snapshot);
    }
    @Test public void threeSourcesAreRequiredAndEachHasItsOwnIntervention(){
        var data=ReplayDatasetR27.synthetic(4500,45,null);
        try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
            var note=donors(c);
            var selected=read(read(read(note,NEXT),"designs"),TENSOR);
            assertEquals(model().toString(),decode(selected).child(TENSOR,1).ast.toString());
            assertEquals(3,decode(selected).parents().length);
            var forged=reopened(note);
            read(read(read(read(forged,NEXT),"designs"),TENSOR),"interval").put("index",0);
            SurfaceStudyR24Test.reseal(read(forged,NEXT));
            assertThrows(IllegalStateException.class,()->carry(forged,c,1,BUILD));
            var live=new LinkedHashMap<String,Object>();live.put(PREVIOUS,carry(note,c,1,BUILD));
            var paid=budget();var proposal=SurfaceStudyR24.propose(c,1,6,TENSOR,paid,live);
            assertNotNull(proposal);assertEquals(3,proposal.meta.parents.size());
            assertEquals(3,SurfaceStudyR24.admitted(reopened(live),proposal,c,1,6,paid).length);
            var child=JointStudyR24Test.record(c,proposal);
            SurfaceStudyR24.measure(live,Collections.singletonList(child),c);
            var result=read(live,SurfaceStudyR24.PAIR+TENSOR);
            assertEquals("NO_RELIABLE_GAIN",result.get("state"));
            var arms=(List<?>)result.get("controls");
            assertEquals(3+SurfaceStudyR24.controls(TENSOR).size(),arms.size());
            var kinds=new HashSet<String>();
            for(Object k:arms)assertTrue(kinds.add((String)((Map<?,?>)k).get("arm")));
            assertTrue(kinds.containsAll(Arrays.asList("PAIR_ONLY","NO_LEFT","NO_RIGHT","NO_THIRD","OTHER")));
            ResearchSheetR24.seal(live);
            assertTrue(ResearchSheetR24.read(reopened(live),1,c.data.datasetHash).contains("三元作用"));
        }
    }
}
