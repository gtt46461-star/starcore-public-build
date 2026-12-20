package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RankRepairR24.*;
import static com.ethk3.novaonepro.strategyv2.ResidualGrowthR24Test.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Planted effects and adversarial controls, never entered in an accuracy ledger. */
@SuppressWarnings("unchecked")
public final class RankRepairR24Test {
    private static ReplayDatasetR27 seeded(int lag,int source){
        return shift(ReplayDatasetR27.synthetic(5000,2983,null),0,lag,source);
    }
    @Test public void sparseDerivativesMatchAll1200ExecutedFeaturesIncludingTies(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(30,121,null);
        var tests=new ResidualGrowthR24.Statistic[1200];
        Arrays.setAll(tests,i->new ResidualGrowthR24.Statistic());
        int mask=1|8|64;
        for(int t=3;t<d.size();t++)scan(tests,d.draws,t,d.draws[t][0],mask);
        try(var cache=new FeatureCacheR27(d)){
            for(int k=0;k<1200;k++){
                Node x=ResidualGrowthR24.expression(k);
                try(var v=PolicyAstR27.evalLabeledR24(x,cache,1,d.draws,d.size())){
                    double g=0,ss=0;int n=0;
                    for(int t=3;t<d.size();t++){
                        int off=10*t;
                        double step=3*v.at(off+d.draws[t][0]-1)-v.at(off)-v.at(off+3)-v.at(off+6);
                        g+=step;ss+=step*step;if(step!=0)n++;
                    }
                    assertEquals(x.toString(),g,tests[k].gradient,0);
                    assertEquals(x.toString(),ss,tests[k].information,0);
                    assertEquals(n,tests[k].active);
                }
            }
        }
    }
    private static Candidate fitCandidate(ReplayDatasetR27 d,PolicySpecR27 parent,int stop,int avoid,Map<String,Object> out){
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            return choose(c,parent,stop,6,avoid,out);
        }
    }
    @Test public void recoversDifferentLagsUnderActualSelectorAndIgnoresAllLaterRows(){
        var trees=new HashSet<String>();
        for(int[] pair:new int[][]{{2,4},{3,8}}){
            var d=seeded(pair[0],pair[1]);
            int stop=SplitR27.of(d,null).trainTo-120;
            var out=new LinkedHashMap<String,Object>();
            var found=fitCandidate(d,source(),stop,0,out);
            assertNotNull(JsonR27.write(out),found);
            assertTrue(found.node.toString(),found.node.toString().contains(leaf("cross",pair[1],pair[0]).toString()));
            trees.add(found.node.toString());
            var changed=shift(d,stop,1,9);
            assertFalse(Arrays.deepEquals(changed.draws,d.draws));
            var again=new LinkedHashMap<String,Object>();
            assertEquals(found.node.toString(),fitCandidate(changed,source(),stop,0,again).node.toString());
            assertEquals(JsonR27.write(out),JsonR27.write(again));
            var notes=(Map<String,Object>)out.get(KEY);
            assertEquals(source().withAst(found.node,source().meta).policyHash(),notes.get("chosen"));
            assertEquals("TRAIN_CHALLENGER",notes.get("state"));
            for(Object element:(List<?>)notes.get("challengers")){
                var child=(Map<String,Object>)element;
                if(!notes.get("chosen").equals(child.get("formula")))continue;
                for(Object y:(List<?>)child.get("halves")){
                    var half=(Map<String,Object>)y;
                    assertEquals(true,half.get("pass"));
                    assertTrue((int)half.get("changed")>0);
                    assertTrue((int)half.get("netDeltaTenths")>0);
                }
            }
        }
        assertEquals(2,trees.size());
    }
    @Test public void refusesBadClocksUnchangedPositionsAndExcludedFamilies(){
        var d=seeded(2,4);int stop=SplitR27.of(d,null).trainTo;
        try{
            fitCandidate(d,source(),stop+1,0,new LinkedHashMap<>());
            fail("Read into selection");
        }catch(IllegalArgumentException expected){assertEquals("R24_RANK_BOUNDARY",expected.getMessage());}
        var out=new LinkedHashMap<String,Object>();
        assertNull(fitCandidate(d,source(),stop,15,out));
        assertNull(fitCandidate(d,source().withSelector(1,PolicySpecR27.Rule.ALWAYS,0,1,source().meta),stop,0,out));
        assertEquals("UNSUPPORTED_PARENT",((Map<?,?>)out.get(KEY)).get("state"));
        assertNull(fitCandidate(d,source(),600,0,out));
        assertEquals("SHORT_FIT",((Map<?,?>)out.get(KEY)).get("state"));
        Counts v=new Counts();
        v.available=240;v.both=v.own=v.ref=52;v.hits=28;v.base=18;v.oldLongest=v.longest=3;
        assertFalse(v.eligible());
        v.changed=12;v.raised=10;
        assertTrue(v.eligible());
        v.dropped=11;assertFalse(v.eligible());
        v.dropped=0;v.longest=4;assertFalse(v.eligible());
    }

    @Test public void oneSidedPlaysStillPayAndOnlyRealOverlapIsCredited(){
        var a=new ReplayEvaluatorR27.Trace(4,0,4,1,1,false);
        var b=new ReplayEvaluatorR27.Trace(4,0,4,1,1,false);
        for(int i=0;i<4;i++){
            a.skipped[i]=i==0;b.skipped[i]=i==3;a.act[i]=b.act[i]=true;
            a.hit[i]=(byte)(i==1?1:0);b.hit[i]=(byte)(i==0?1:0);
        }
        var k=new Counts();
        for(int i=0;i<4;i++)k.see(a,b,i);
        assertEquals(4,k.scheduled);assertEquals(2,k.available);assertEquals(2,k.both);
        assertEquals(3,k.own);assertEquals(3,k.ref);
        assertEquals(1,k.hits);assertEquals(1,k.base);assertEquals(0,k.net());
        assertEquals(1,k.raised);assertEquals(0,k.dropped);
        assertEquals(2,k.longest);assertEquals(2,k.oldLongest);
        assertFalse(k.eligible());
    }
    @Test public void realTailCanRejectAChosenFitWithoutChangingItsIdentity(){
        var d=seeded(2,4);var p=source();
        var prior=new LinkedHashMap<String,Object>();int end=SplitR27.of(d,null).trainTo;
        var top=fitCandidate(d,p,end-120,0,prior);
        var child=p.withAst(top.node,p.meta);prior.put("child",child.policyHash());
        assertFalse(clears(prior));
        var ref=new LinkedHashMap<>(prior);
        int[][] broken=d.draws.clone();
        int[][] held=ReplayDatasetR27.synthetic(5000,59720,null).draws;
        for(int t=end-120;t<broken.length;t++)broken[t]=held[t].clone();
        for(var data:Arrays.asList(d,d.withDraws(broken))){
            try(var f=new FeatureCacheR27(data);var ctx=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var m=new LinkedHashMap<>(prior);
                tail(ctx,p,child,end-120,end,m);
                var counts=(Map<?,?>)m.get(TAIL);
                assertEquals(120,counts.get("span"));
                assertEquals(JsonR27.write(counts),data==d,clears(m));
                m.put("child","tampered");assertFalse(clears(m));
                assertThrows(IllegalArgumentException.class,()->tail(ctx,p,child,end-120,end+1,m));
            }
        }
        assertEquals(prior,ref);
    }
}
