package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.*;

/**
 * Observe four counterfactual probability streams inside one paid run.
 * The residual predictor never learns from the downstream choice. Thus
 * these streams can share the upstream fields and still have independent
 * clocks for their final selectors and timing calibration. Replays in
 * isolation are required to agree with this capture, bit for bit.
 */
final class RankTapeR24 {
    static final List<Cut> MODES=Collections.unmodifiableList(Arrays.asList(Cut.DENSE_ONLY,
            Cut.RAW_RESPONSE,Cut.NO_SWAP,Cut.NO_TIME,Cut.LAG_ONLY,Cut.JOINT_ONLY));
    private final double[][] scores=new double[MODES.size()][];
    private final RankChoiceR24 all=new RankChoiceR24(false,true);
    private final double[] scratch=new double[10];
    RankTapeR24(int n){
        for(int i=0;i<scores.length;i++){
            scores[i]=new double[n*10];Arrays.fill(scores[i],Double.NaN);
        }
    }
    double[] stream(Cut mode){return scores[MODES.indexOf(mode)];}
    void reset(){all.reset();}
    void settle(Ticket ticket,int t,int y){if(ticket.mirror!=null)all.release(ticket.mirror,t,y);}
    void marginal(Ticket ticket,double left,double right,int n,int joint){
        int at=ticket.t*10;
        if(n>=RankFieldR24.MAIN&&density(scratch,ticket.marginal,left,ticket.combined,0.,n))
            System.arraycopy(scratch,0,scores[4],at,10);
        if(joint>=RankFieldR24.MAIN&&density(scratch,ticket.marginal,0.,ticket.combined,right,joint))
            System.arraycopy(scratch,0,scores[5],at,10);
    }
    void capture(Ticket ticket,boolean base,boolean proposed,boolean shift,boolean dominant){
        int at=ticket.t*10;
        if(base)System.arraycopy(ticket.original,0,scores[0],at,10);
        if(proposed)System.arraycopy(ticket.forecast,0,scores[1],at,10);
        System.arraycopy(ticket.forecast,0,scratch,0,10);
        if(ticket.mirror==null)ticket.mirror=new RankChoiceR24.Decision();
        if(all.choose(ticket.mirror,ticket.t,ticket.original,base,scratch,proposed,shift,dominant))
            System.arraycopy(scratch,0,scores[2],at,10);
    }
    void beforeTiming(Ticket ticket){
        var d=ticket.route;
        if(d.at<0)return;
        var output=scores[3];
        if(d.switched||d.proposal!=0&&d.swapContext<0)
            System.arraycopy(scores[1],ticket.t*10,output,ticket.t*10,10);
        else System.arraycopy(ticket.original,0,output,ticket.t*10,10);
    }
}
