package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixAttributionR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProductsR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProductsR24Test.prior;
import static com.ethk3.novaonepro.strategyv2.MatrixProductsR24Test.series;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.D;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixWarmR24Test.formula;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.op;

@SuppressWarnings("unchecked")
public final class MatrixAttributionR24Test {
    @Test public void removingOneTermIsAnExactNewNormalizationNotALocalSlope(){
        Row f=new Row();f.form(series(K*D,701),series(K*D,105));
        double[] w=series(L,87),base=prior();
        for(int j=0;j<L;j++){
            f.predict(base,w);double[] prob=f.p.clone(),delta=new double[K];
            for(int i=0;i<K;i++)delta[i]=without(f,w[j],j,i);
            double save=w[j];w[j]=0.;f.predict(base,w);w[j]=save;
            for(int i=0;i<K;i++)assertEquals(Math.log(prob[i]/f.p[i]),delta[i],1.e-12);
        }
    }
    private static Map<String,Object> study(boolean opposite){
        var a=new MatrixAttributionR24(220,285);
        Row f=new Row();
        double[] w=new double[L];w[1]=1.;w[2]=.25;
        f.z[1]=.8;f.z[L+1]=-.8;
        f.z[2]=f.z[L+2]=.7; // contender helps in both intervals
        for(int t=100;t<284;t++){
            f.predict(prior(),w);
            a.pay(t,0,f,w,t>=220&&opposite?1:0);
        }
        return (Map<String,Object>)JsonR27.parse(JsonR27.write(a.record()));
    }
    @Test public void disjointValidationCanVetoAndCannotPickTheRunnerUp(){
        var fit=study(false);var fail=study(true);
        assertEquals(fit.get("search"),fail.get("search"));
        assertEquals(1L,fit.get("chosen"));assertEquals(fit.get("chosen"),fail.get("chosen"));
        assertEquals(1,read(fit,220,285));assertEquals(-1,read(fail,220,285));
        fail.put("field",2);
        assertThrows(IllegalArgumentException.class,()->read(fail,220,285));
        fit.put("chosen",2);fit.put("field",2);
        assertThrows(IllegalArgumentException.class,()->read(fit,220,285));
        var forged=study(false);forged.put("scope","EXPOSED_SELECT");
        assertThrows(IllegalArgumentException.class,()->read(forged,220,285));
        var now=study(false);assertThrows(IllegalArgumentException.class,()->read(now,221,285));
    }
    @Test public void compiledFieldsAreExecutableAndOnlyTopologyAddsAClass(){
        var parent=formula(DEEP,10);var mechanisms=new HashSet<String>();
        var byDate=new HashSet<String>();
        for(int k=0;k<COUNT;k++){
            var n=op(DEEP,MatrixGrowthR24.fromInteraction(parent,k));
            assertEquals(n,PolicyAstR27.parse(n.toString()));
            byDate.add(n.toString());mechanisms.add(topology(n,true));
            assertTrue(n.toString(),valid(n));
        }
        assertEquals(COUNT,byDate.size());assertTrue(mechanisms.size()>=36&&mechanisms.size()<COUNT);
        assertNotEquals(topology(parent.ast,true),topology(op(DEEP,MatrixGrowthR24.fromInteraction(parent,1)),true));
        var bad=op(DEEP,MatrixGrowthR24.fromInteraction(parent,COUNT-1));
        assertFalse(BirthGateR27.fitsR24(bad,5)); // a shallower generation cannot admit this depth
        var p=op(DEEP,MatrixGrowthR24.fromInteraction(parent,1));
        var q=op(DEEP,MatrixGrowthR24.fromInteraction(parent,L+1));
        assertNotEquals(p,q);assertEquals(topology(p,true),topology(q,true));
        assertEquals(topology(p,false),topology(q,false));
    }
    @Test public void onlyAColdRefitOfTheActualChildCanEarnPerformance(){
        var d=MatrixContextR24Test.regime(1600,0,1600);
        var parent=formula(MEMORY,10);
        var g=new MatrixGrowthR24(new MatrixPanelR24(d,0,1450),MEMORY,6,0,Collections.emptySet());
        int id=read(study(false),220,285);
        g.grow(parent,null,-1,-1,id);
        var trial=MotionLineageR24.row(g.diary.get(0));
        var child=op(MEMORY,MatrixGrowthR24.fromInteraction(parent,id));
        assertEquals(child.toString(),trial.get("program"));assertEquals("COMPILE_PRODUCT",trial.get("edit"));
        var a=new MatrixPolicyR24.Audit();double[] out=new double[d.size()*K];
        MatrixPolicyR24.fill(child,d,10,d.draws,d.size(),out,MatrixPolicyR24.Cut.FULL,-1,a);
        for(int i=0;i<100*K;i++)assertTrue(Double.isNaN(out[i]));
        assertEquals(1499,a.trained);assertEquals(1,a.open);
        assertNotEquals(parent.ast,child);
    }
}
