package com.ethk3.novaonepro.strategyv2;

import java.util.BitSet;

/**
 * Per-evaluation TRAIN receipt. Count calendar steps with an observed
 * state update, not the number of weights, labels or passes. Multiple
 * matrix edges, a replay of the same prefix and an outer bias update at
 * one step can jointly contribute only one bit. No SELECT or later rows.
 */
final class LearningStepsR24 implements AutoCloseable {
    private static final ThreadLocal<LearningStepsR24> CURRENT=new ThreadLocal<>();
    final int start,stop;
    private final BitSet steps=new BitSet();
    private final LearningStepsR24 outer;
    private LearningStepsR24(EvalContextR27 c){
        start=c.split.trainFrom;stop=c.split.trainTo;
        outer=CURRENT.get();CURRENT.set(this);
    }
    static LearningStepsR24 begin(EvalContextR27 c,PolicySpecR27 spec){
        var n=spec.ast;
        return RankSurfaceR24.present(n)||ActionSetR24.present(n)||SubsetTransportR24.present(n)||OrbitSpectrumR24.present(n)||BondForecastR24.present(n)||TrajectoryTreeR24.present(n)||ArrivalPathR24.present(n)||RankTransportR24.present(n)||MatrixProgramR24.present(n)||TripleRuleR24.present(n)||LagWordR24.present(n)||RelationCircuitR24.present(n)||OrthogonalPathR24.uses(n)||MotionWordR24.present(n)||FlowPolicyR24.present(n)||RankResponseR24.present(n)||EpisodeRankR24.present(n)||BoundaryRankR24.present(n)||RankTableR24.present(n)
                ||SwitchTreeR24.present(n)||ReceiptMatrixR24.present(n)||ReceiptStreamR24.present(n)||SlateCreditR24.present(n)||RankPartitionR24.present(n)||BoardProgramR24.kind(n.op)?new LearningStepsR24(c):null;
    }
    static boolean measuring(){return CURRENT.get()!=null;}
    static void observed(int step){
        LearningStepsR24 log=CURRENT.get();
        if(log!=null&&step>=log.start&&step<log.stop)log.steps.set(step-log.start);
    }
    int count(){return steps.cardinality();}
    @Override public void close(){
        if(CURRENT.get()!=this)throw new IllegalStateException("R24_TRAIN_STEP_SCOPE");
        if(outer==null)CURRENT.remove();else CURRENT.set(outer);
    }
}
