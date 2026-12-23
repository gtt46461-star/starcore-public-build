package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24Test.series;
import static com.ethk3.novaonepro.strategyv2.MatrixCommonR24Test.budget;

public final class MatrixDesignR24Test {
    @Test public void aDifferentDisclosedPermutationCannotImportTheEarlierExpression(){
        int n=202;
        var d=ReplayDatasetR27.synthetic(n,4343,null);
        var root=series(MEMORY,10,40);
        double[] out=new double[n*K];
        try(var tape=MatrixCommonR24.open(budget(128),root,d,10,n)){
            assertNotNull(tape);
            fill(root,d,10,d.draws,n,out,Cut.FULL,-1,null,tape);
            assertTrue(tape.design.computed>0);
            int[] draw=d.draws[24];int v=draw[0];draw[0]=draw[9];draw[9]=v;
            var failure=assertThrows(IllegalStateException.class,()->
                    fill(root,d,10,d.draws,n,out,Cut.NO_SHORT,-1,null,tape));
            assertEquals("R24_MATRIX_DESIGN_CHANGED",failure.getMessage());
            assertEquals(0,tape.design.reused);
        }
    }
    @Test public void releaseTimeLabelSegmentAndOffsetMustMatchBeforeAnyCopy(){
        int n=123;
        var d=ReplayDatasetR27.synthetic(n,730,null);
        var root=series(DEEP,10,40);
        var shape=new MatrixExpressionR24(root.kids[0]);
        var word=new LagWordR24(LagWordR24.edge(0,1));
        var path=word.new Coordinates(d,n);
        var design=new MatrixDesignR24(root,n,new ArrayList<>());
        design.begin(root);
        for(int i=0;i<80;i++){
            path.release(i);design.release(true,path,i,i+1,true);
        }
        double[] sealed=new double[N];
        design.next(true,path,shape,79,false,0,sealed,0);
        System.arraycopy(shape.values[shape.root],0,sealed,0,N);
        design.end(true);design.begin(root);
        assertThrows(IllegalStateException.class,()->design.release(false,path,0,2,true));
        assertThrows(IllegalStateException.class,()->design.release(false,path,0,1,false));
        assertThrows(IllegalStateException.class,()->design.next(false,path,shape,79,false,0,sealed,0));
        for(int i=0;i<80;i++)design.release(false,path,i,i+1,true);
        Arrays.fill(shape.values[shape.root],37.);
        assertThrows(IllegalStateException.class,()->design.next(false,path,shape,78,false,0,sealed,0));
        assertThrows(IllegalStateException.class,()->design.next(false,path,shape,79,true,0,sealed,0));
        assertThrows(IllegalStateException.class,()->design.next(false,path,shape,79,false,1,sealed,0));
        path.start=1;
        assertThrows(IllegalStateException.class,()->design.next(false,path,shape,79,false,0,sealed,0));
        path.start=0;
        assertEquals(37.,shape.values[shape.root][0],0.);
        design.next(false,path,shape,79,false,0,sealed,0);
        assertArrayEquals(sealed,shape.values[shape.root],0.);
        design.end(false);
        root.kids[0].kids[0].ints[1]--;
        assertThrows(IllegalStateException.class,()->design.begin(root));
    }
}
