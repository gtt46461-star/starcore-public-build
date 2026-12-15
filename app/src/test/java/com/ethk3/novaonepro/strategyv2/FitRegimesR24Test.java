package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.SymbolicInductionR24Test.*;

@SuppressWarnings("unchecked")
public class FitRegimesR24Test {
    private static double[] channel(int n){
        double[] x=new double[(n+128)*10];
        for(int i=0;i<n;i++)x[10*i]=1;
        Arrays.fill(x,n*10,x.length,Double.NaN);
        return x;
    }
    @Test public void abruptBreakCannotWinJustOnPooledScore(){
        int n=256;
        int[] brief=new int[n],durable=new int[n];
        Arrays.fill(brief,192,n,1);
        for(int i=0;i<n;i++)durable[i]=(i%16<9)?0:1;
        double[] x=channel(n);
        FitRegimesR24 early=new FitRegimesR24(x,brief,n);
        FitRegimesR24 stable=new FitRegimesR24(x,durable,n);
        assertTrue(early.pooled>stable.pooled);
        assertTrue(early.safe<stable.safe);
        assertTrue(early.worst<0 && stable.worst>0);
        assertTrue(early.penalty>stable.penalty);
        assertTrue(early.safe<=early.pooled);
        assertTrue(stable.safe<=stable.pooled);
        assertEquals(early.pooled,n*StrictMath.log(10)-SymbolicInductionR24.fitGrid(x,brief,n).loss,0);
        System.out.println("R24_STABILITY transient="+early.pooled+" -> "+early.safe+" durable="+stable.pooled+" -> "+stable.safe);
    }
    @Test public void chooseScaleOnStrictPrefixWithUnevenPeriodsAndExcludeUnusedTail(){
        int n=253;
        double[] x=channel(n);
        int[] y=new int[n+12];
        for(int i=0;i<n;i++)y[i]=i%4==0?0:1;
        FitRegimesR24 a=new FitRegimesR24(x,y,n);
        for(int i=1;i<4;i++){
            double t=SymbolicInductionR24.fitGrid(x,y,a.start[i]).temperature;
            assertEquals(t,ReplayEvaluatorR27.TEMPERATURES[a.gridIndex[i]],0);
            int[] altered=y.clone();
            Arrays.fill(altered,a.start[i],n,0);
            FitRegimesR24 b=new FitRegimesR24(x,altered,n);
            assertEquals(a.gridIndex[i],b.gridIndex[i]);
            assertNotEquals(a.gain[i],b.gain[i],1e-6);
            for(int k=0;k<i;k++)assertEquals(a.gain[k],b.gain[k],0);
        }
        Arrays.fill(y,n,y.length,-1);
        Arrays.fill(x,10*n,x.length,Double.POSITIVE_INFINITY);
        FitRegimesR24 same=new FitRegimesR24(x,y,n);
        assertEquals(a.safe,same.safe,0);
        assertArrayEquals(a.gain,same.gain,0);
        y[n-1]=10;
        assertThrows(IllegalArgumentException.class,()->new FitRegimesR24(x,y,n));
        y[n-1]=0;
        x[3]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->new FitRegimesR24(x,y,n));
    }
    private static SymbolicInductionR24.Result infer(ReplayDatasetR27 d,int target){
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            return SymbolicInductionR24.infer(c,target,0,0,4,6,Collections.emptySet(),budget(),0,0,7);
        }
    }
    @Test public void auditBelongsToActualExpressionAndResistsRetimedAndRescoredRows(){
        ReplayDatasetR27 d=DiscoveryCohortR24Test.multiple();
        var result=infer(d,8);
        assertNotNull(result.proposal);
        String proof=JsonR27.write(result.paper);
        Map<String,Object> m=obj(JsonR27.parse(proof));
        FitRegimesR24.verify(m);
        assertEquals(result.proposal.ast.toString(),obj(m.get("fitStability")).get("selected"));
        assertEquals(result.proposal.policyHash(),m.get("policy"));
        for(String key:new String[]{"from","rows","through","calibrationRows","gainNats","temperature"}){
            Map<String,Object> bad=obj(JsonR27.parse(proof));
            Map<String,Object> r=obj(bad.get("fitStability"));
            obj(((List<?>)r.get("periods")).get(2)).put(key,-9999999L);
            assertThrows(key,IllegalArgumentException.class,()->FitRegimesR24.verify(bad));
        }
        for(String key:new String[]{"fit","adjustedNats","prefixScaledNats","weakestScaledNats","penaltyNats",
                                    "pooledNats","version","scope","changed","selected","selectedPriority","examined"}){
            Map<String,Object> bad=obj(JsonR27.parse(proof));
            obj(bad.get("fitStability")).put(key,-3L);
            assertThrows(key,IllegalArgumentException.class,()->FitRegimesR24.verify(bad));
        }
        try(FeatureCacheR27 f=new FeatureCacheR27(d);
            EvalContextR27 c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            long old=SymbolicInductionR24.laneUnits(c,4,3);
            long now=SymbolicInductionR24.laneUnits(c,4,7);
            assertTrue(now>old);
            CreationBudgetR31 b=new CreationBudgetR31(27,now,now-1);
            var deferred=SymbolicInductionR24.infer(c,8,0,0,4,6,Collections.emptySet(),b,0,0,7);
            assertNull(deferred.proposal);
            assertEquals("INSUFFICIENT_BUDGET",deferred.paper.get("result"));
            assertEquals(0,b.spentThisGeneration());
        }
    }
    @Test public void retainIndependentAblationOfWhichExpressionWon(){
        int switched=0,seen=0;
        for(int i=0;i<8;i++){
            var result=infer(source(1+i%4,2352L+i/4),1);
            Map<String,Object> score=obj(result.paper.get("fitStability"));
            assertNotNull(score);
            assertTrue(JsonR27.num(score.get("pooledBest"))>=JsonR27.num(score.get("selectedPriority")));
            if((Boolean)score.get("changed")){
                switched++;
                assertNotEquals(score.get("pooledExpression"),score.get("selected"));
            }
            if(result.proposal!=null){
                seen++;
                FitRegimesR24.verify(result.paper);
                assertEquals(result.proposal.ast.toString(),score.get("selected"));
            }
        }
        System.out.println("R24_STABILITY synthetic=8 changed="+switched+" sentToBirth="+seen+" independentFuture=0");
        assertTrue(switched>0);
    }
}
