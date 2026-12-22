package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixCommonR24Test.budget;

public final class LagDesignR24Test {
    @Test public void everyIssuedCellAndEveryLearnerCounterAgreesWithFreshRuns()throws Exception{
        int n=1324;
        var data=changed(pairStream(n,4,305,518,1379),n,173,27);
        var b=budget(192);
        for(String law:new String[]{SYMMETRIC,ALTERNATING}){
            var root=ast(law,W);
            int comparisons=0;
            try(var table=LagDesignR24.open(b,root,data,5,n)){
                assertNotNull(table);assertEquals(1,b.explicitOwnerLeaseCountR31());
                for(Cut cut:Cut.values())if(LagDesignR24.compatible(cut)){
                    var a=new Audit();var other=new Audit();
                    double[] original=new double[K*n],memo=new double[K*n];
                    fill(root,data,5,data.draws,n,original,cut,a);
                    fill(root,data,5,data.draws,n,memo,cut,other,table);
                    assertTrue(a.donors>0&&a.tickets>0&&a.late>0&&a.cleared>0);
                    for(int i=0;i<memo.length;i++)
                        assertEquals(Double.doubleToRawLongBits(original[i]),Double.doubleToRawLongBits(memo[i]));
                    for(var field:Audit.class.getDeclaredFields()){
                        if(java.lang.reflect.Modifier.isStatic(field.getModifiers()))continue;
                        field.setAccessible(true);
                        assertTrue(field.getName(),Objects.deepEquals(field.get(a),field.get(other)));
                    }
                    comparisons++;
                }
            }
            assertEquals(14,comparisons);assertEquals(0,b.explicitOwnerLeaseCountR31());
        }
    }

    @Test public void neverShareIncompleteRotatedReversedForeignOrOtherClockInputs(){
        int n=373;var d=pairStream(n,1,n,-1,17);
        var root=ast(SYMMETRIC,W);var b=budget(192);
        var tape=LagDesignR24.open(b,root,d,5,n);
        try(tape){
            assertNotNull(tape);
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws,n,Cut.RECENT));
            fill(root,d,5,d.draws,n,new double[n*K],Cut.FULL,null,tape);
            for(Cut mode:new Cut[]{Cut.FULL,Cut.OPPOSITE,Cut.IMMEDIATE})
                assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws,n,mode));
            assertThrows(IllegalStateException.class,()->tape.begin(ast(ALTERNATING,W),d,5,d.draws,n,Cut.NO_SHARED));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,4,d.draws,n,Cut.NO_FACTOR));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws.clone(),n,Cut.ON_TIME));
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws,n-1,Cut.PAIR_ONLY));
            tape.begin(root,d,5,d.draws,n,Cut.NO_FACTOR);
            assertThrows(IllegalStateException.class,()->tape.freeze(350,new float[ROW],0,0));
            assertThrows(IllegalStateException.class,tape::finish);
            assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws,n,Cut.SINGLE));
        }
        assertEquals(0,b.explicitOwnerLeaseCountR31());
        assertThrows(IllegalStateException.class,()->tape.begin(root,d,5,d.draws,n,Cut.SINGLE));
        assertThrows(IllegalStateException.class,()->LagDesignR24.open(b,root,d,0,n));
        assertEquals(0,b.explicitOwnerLeaseCountR31());
        var small=budget(10);var report=new Audit();
        var fallback=LagDesignR24.open(small,root,d,5,n);
        assertNull(fallback);
        fill(root,d,5,d.draws,n,new double[n*K],Cut.FULL,report,fallback);
        assertTrue(report.issued>10);assertEquals(0,small.explicitOwnerLeaseCountR31());
    }
}
