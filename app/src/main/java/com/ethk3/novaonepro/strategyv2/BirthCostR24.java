package com.ethk3.novaonepro.strategyv2;

/**
 * Use the birth gate's existing full-input denominator even while building a single
 * family stream. Once elapsed / N already exceeds the limit, no remaining row can
 * possibly make the completed evaluation affordable. Check only at recoverable row
 * boundaries. A partial stream stays private and never yields a signature.
 */
final class BirthCostR24 implements AutoCloseable {
    static final class Exceeded extends RuntimeException {
        private static final long serialVersionUID=1L;
        final double measuredLowerBound;
        Exceeded(double lower){super("R24_PREDICT_COST_LOWER_BOUND");measuredLowerBound=lower;}
    }
    private static final ThreadLocal<BirthCostR24> CURRENT=new ThreadLocal<>();
    private final BudgetTokenSU1 token;
    private final int denominator;
    private final double limit;
    private final BirthCostR24 prior;
    private final long started;

    BirthCostR24(int size,double limit){
        this.limit=limit;
        denominator=Math.max(1,size);
        prior=CURRENT.get();
        token=ExecutionBudgetR26.current();
        started=now();
        CURRENT.set(this);
    }
    private long now(){
        return token==null?CooperativeContinuationR26.computeClockR24():token.activeNanos();
    }
    double elapsedPerPeriodMs(){
        return (now()-started)/1e6/denominator;
    }
    static void beforeFamilyRow(){
        BirthCostR24 probe=CURRENT.get();
        if(probe==null)return;
        double lower=probe.elapsedPerPeriodMs();
        if(lower>probe.limit)throw new Exceeded(lower);
    }
    @Override public void close(){
        if(prior==null)CURRENT.remove();
        else CURRENT.set(prior);
    }
}
