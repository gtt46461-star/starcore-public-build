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
    static native void order(double[] predictions,short[] keys);
    static native void innovation(double[] left,double[] right,double[] x,int off,double[] result);
    static native void derivative(double[] x,int off,double[] delta,double[] left,double[] right);
    static native void balance(double[] matrix,int offset);
    static native void movement(long query,int count,int[] latest,int[] flow,int[] previous,int[] order,
                                short[] same,short[] next,double[] out,int offset,int stride);
    static native void bridge(int earlier,int recent,int[] latest,int[] all,int[] tail,double[] out,int offset);
    static native void normalize(double[] basis,int first,int dim);
    static native void update(int dim,int horizon,double weight,double[] basis,int[] paid,
                              double[] original,double[] issued,double[] proposal,
                              double[] normal,double[] rhs,double[] receipt);
}
