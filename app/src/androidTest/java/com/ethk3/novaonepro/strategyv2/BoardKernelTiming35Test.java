package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Paired measurement on identical inputs. The admission owner still measures
 * each complete program independently and decides if it fits the 5ms limit. */
public final class BoardKernelTiming35Test {
    private static final int COUNT=96;
    private final double[][] draws=new double[COUNT][100];
    private final double[][] reference=new double[COUNT][100],observed=new double[COUNT][100];
    private final double[] prefix=new double[1024],adjoint=new double[1024];
    private final BoardOrderR24.Partition solver=new BoardOrderR24.Partition();

    private long pass(boolean accelerated){
        long start=System.nanoTime();
        if(accelerated){
            for(int i=0;i<COUNT;i++)solver.solve(draws[i],observed[i]);
        }else{
            for(int i=0;i<COUNT;i++)BoardOrderR24.Partition.javaSolve(draws[i],reference[i],prefix,adjoint);
        }
        return System.nanoTime()-start;
    }
    @Test public void compareTheInstalledSolverWithTheSameJavaRecurrence(){
        assertTrue("board numerical library absent",BoardMathR35.AVAILABLE);
        Random r=new Random(35105173);
        for(double[] x:draws)for(int i=0;i<x.length;i++)x[i]=StrictMath.exp(r.nextDouble()*8.-4.);
        for(int round=0;round<6;round++){
            long a=pass((round&1)==1),b=pass((round&1)==0);
            for(int i=0;i<COUNT;i++)for(int k=0;k<100;k++)assertEquals(
                    Double.doubleToRawLongBits(reference[i][k]),Double.doubleToRawLongBits(observed[i][k]));
            System.out.println("R35_JOINT_PAIR round="+round+" count="+COUNT+
                    " javaNs="+((round&1)==1?b:a)+" nativeNs="+((round&1)==1?a:b));
        }
    }
}
