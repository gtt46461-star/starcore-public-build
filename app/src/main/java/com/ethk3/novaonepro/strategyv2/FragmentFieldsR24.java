package com.ethk3.novaonepro.strategyv2;

import java.util.Collections;
import java.util.List;
import static com.ethk3.novaonepro.strategyv2.FragmentArchiveR24.BANDS;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;

/**
 * Exact normalized projections for one chronological SELECT comparison.
 * Current movements, historical joint tables and the expression determine
 * the design for (target, t, band). The outcome and all fitted quantities
 * are deliberately downstream. The full arm can populate a row only after
 * its local archive has read t. Every control still advances its own
 * archive, checks local support and trains and settles its own predictors.
 */
final class FragmentFieldsR24 {
    static final int WIDTH=FragmentFitR24.D*K;
    private final int[] start=new int[BANDS];
    private final int[] shape;
    private final double[] rows;
    private final int limit;
    int computed,reused;

    static int entries(int end){
        int n=0;
        for(int j=0;j<BANDS;j++)n+=Math.max(0,end-MARKS[j+1]);
        return n;
    }
    static long bytes(int end){
        return 1024L+entries(end)*(4L+8L*WIDTH);
    }
    FragmentFieldsR24(int end,List<Object> arrays){
        limit=end;
        int at=0;
        for(int j=0;j<BANDS;j++){
            start[j]=at-MARKS[j+1];
            at+=Math.max(0,end-MARKS[j+1]);
        }
        if(at!=entries(end))throw new IllegalStateException("R24_FRAGMENT_SHAPE");
        rows=new double[WIDTH*at];shape=new int[at];
        Collections.addAll(arrays,start,shape,rows);
    }

    void project(boolean write,int t,int j,FragmentArchiveR24 a,double[] x,FragmentFitR24.Head h){
        if(j<0||j>=BANDS||t<MARKS[j+1]||t>=limit||!a.supports(j))
            throw new IllegalStateException("R24_FRAGMENT_ROW");
        int key=start[j]+t;
        var table=a.tables[j];
        // Both counts fit in 14 bits and a supported table is nonempty.
        int state=(table.n<<14)|table.external;
        if(shape[key]!=0){
            if(write||shape[key]!=state)throw new IllegalStateException("R24_FRAGMENT_SUPPORT");
            System.arraycopy(rows,key*WIDTH,h.design,0,WIDTH);reused++;
            return;
        }
        // Different timing may request a band the full arm did not use.
        // Do not populate the full arm from a control.
        h.project(a,table,x);
        if(write){
            System.arraycopy(h.design,0,rows,key*WIDTH,WIDTH);
            shape[key]=state;computed++;
        }
    }
}
