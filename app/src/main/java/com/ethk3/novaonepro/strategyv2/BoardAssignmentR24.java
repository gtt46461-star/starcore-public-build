package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardOrderR24.Receipt;

/** Both networks and rank models issue a complete distribution on bijections.
 * Their parameter updates differ. The projection and paired action evidence
 * have a single owner so an observer cannot score a second version later. */
abstract class BoardAssignmentR24 extends BoardAlignmentR24 {
    final BoardOrderR24.Partition z=new BoardOrderR24.Partition();
    final BoardCalibrationR24 calibration=new BoardCalibrationR24();
    final BoardCorrectionR24 choice=new BoardCorrectionR24();
    final double[] potential=new double[CELL];
    int updates,learned,through=-1;
    static boolean covers(PolicyAstR27.Node n){
        return BoardInnovationR24.member(n)||BoardCohortR24.member(n)||BoardOrderR24.member(n)||BoardNeuralR24.member(n)||BoardContrastR24.member(n)||BoardMotifR24.member(n);
    }
    static boolean kind(String name){
        return BoardInnovationR24.OP.equals(name)||BoardCohortR24.OP.equals(name)||BoardOrderR24.OP.equals(name)||BoardNeuralR24.OP.equals(name)||BoardContrastR24.OP.equals(name)||BoardMotifR24.OP.equals(name);
    }
    final void project(Receipt a,double[] p){
        double normal=z.solve(potential,p);
        System.arraycopy(p,0,a.forecast,0,CELL);
        calibration.project(a.issued,a.calibration,normal,potential,p);
        calibration.propose(a.calibration);
    }
    @Override void learn(Ticket q,int[] y){reveal(q,y,q.issued+1);}
    abstract void reveal(Ticket q,int[] y,int t);
    final void accept(Ticket q,Receipt a,int[] y,int t){
        if(a==null||a.issued!=q.issued||t<=q.issued||t<through)
            throw new IllegalStateException("ORDER_RECEIPT");
        through=t;
        calibration.reveal(q,a.calibration,y,t);
        choice.settle(q,y,t);
    }
}
