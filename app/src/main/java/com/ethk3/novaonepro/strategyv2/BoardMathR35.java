package com.ethk3.novaonepro.strategyv2;

/** Numerical kernels with the same arithmetic and cancellation boundaries
 * as the independent Java paths. A missing ABI always keeps the Java path.
 * Exceptions inside a running kernel propagate without a second attempt. */
final class BoardMathR35 {
    private BoardMathR35(){}
    static final boolean AVAILABLE=load();

    private static boolean load(){
        try {
            System.loadLibrary("starcore_board_r35");
            return true;
        } catch (UnsatisfiedLinkError unavailable) {
            return false;
        }
    }

    private static void checkpoint(){CooperativeContinuationR26.poll();}

    static native double partition(double[] potential,double[] result);
    static native void normalize(double[] basis,int first,int dim);
    static native void update(int dim,int horizon,double weight,double[] basis,int[] paid,
                              double[] original,double[] issued,double[] proposal,
                              double[] normal,double[] rhs,double[] receipt);
}
