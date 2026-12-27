package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** The development allocator for ordinal crossover and stacking. This does
 * not change the deployed generator, the independent branch experiments,
 * the parent pool, or the decision gate. Counts here describe calls, never
 * training, wins or evidence of an increase in subsequent performance. */
final class BranchBudgetR35 {
    static final String KEY="branchBudgetR35";
    private static final String ABI="R35_BRANCH_ALLOCATION_1";
    private static final String X="X_SUBTREE",Y="X_INPUT";
    private static final String[] ARMS={"CROSS/"+X,"CROSS/"+Y,"FUSION/F_STACK"};
    private static final double PRIOR=.6,MIN=OperatorBudgetR24.EXPLORE/2;
    private final Map<String,Object> body=new LinkedHashMap<>();
    private final List<Object> tape=new ArrayList<>();
    final int cross,fusion;
    final double prob;

    private static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R35_BRANCH_ALLOCATION");
    }
    private static int number(Object raw){
        check(raw instanceof Integer||raw instanceof Long);
        return Math.toIntExact(((Number)raw).longValue());
    }
    /** Remove the embedded exploration floor before scaling. Configured
     * zero or restricted shares stay fixed and cannot be opened by credit. */
    private static double scale(double old,double left,double right){
        if(old<=MIN||old>=1-MIN||left==right)return old;
        double a=(old-MIN)*left,b=(1-old-MIN)*right;
        return MIN+(1-2*MIN)*a/(a+b);
    }
    private static int slots(int x,int f,double left,double right,boolean transferable){
        if(!transferable||x<1||f<1||left==right)return x;
        int pool=Math.addExact(x,f);
        double changed=scale(x/(double)pool,left,right);
        int floor=Math.min(Math.min(x,f),(int)Math.ceil(pool*MIN));
        return Math.max(floor,Math.min(pool-floor,(int)Math.round(pool*changed)));
    }
    BranchBudgetR35(CreationBudgetR31 budget,Map<?,?> operators,int cx,int fu,boolean scalar){
        check(cx>=0&&fu>=0);
        boolean rollback=Boolean.TRUE.equals(operators.get("restoredFixedR35"));
        boolean restricted=((Number)operators.get("explorationMass")).doubleValue()==0;
        boolean fixed=rollback||restricted;
        double[] weights=new double[3];
        var arms=new ArrayList<Object>();
        for(int i=0;i<ARMS.length;i++){
            String op=ARMS[i];
            weights[i]=fixed?1:budget.operatorFactorR24(op);
            arms.add(Arrays.asList(op,budget.operatorSupport(op),Double.toHexString(budget.operatorCredit(op)),
                    Double.toHexString(weights[i])));
        }
        prob=scale(PRIOR,weights[0],weights[1]);
        cross=slots(cx,fu,PRIOR*weights[0]+(1-PRIOR)*weights[1],weights[2],scalar);
        fusion=Math.addExact(cx,fu)-cross;
        body.put("partition",budget.credit.partition());body.put("head",budget.credit.proof());
        body.put("baseCross",cx);body.put("baseFusion",fu);body.put("scalar",scalar);
        body.put("restricted",restricted);body.put("rollback",rollback);body.put("support",arms);
        body.put("cross",cross);body.put("fusion",fusion);body.put("probability",Double.toHexString(prob));
        body.put("draws",tape);
    }
    boolean subtree(StatsR27.SplitMix rng,PolicySpecR27 left,PolicySpecR27 right){
        long before=rng.state;
        double u=rng.nextDouble();
        tape.add(Arrays.asList(before,left.policyHash(),right.policyHash(),u<PRIOR?X:Y,u<prob?X:Y));
        return u<prob;
    }
    void publish(Map<String,Object> stats){stats.put(KEY,body);}
    static String seal(Map<?,?> stats){
        check(stats.get(KEY) instanceof Map);
        return StatsR27.sha256(ABI+JsonR27.write(stats.get(KEY)));
    }
    /** Replay the exact pre-gate inputs while this generation still has
     * its opening credit head. The closing head can already include its
     * own debits, so it cannot substitute for the allocation. */
    static void validateSource(Map<String,Object> stats,CreationBudgetR31 budget){
        if(!stats.containsKey(KEY))return;
        var input=(Map<?,?>)stats.get(KEY);
        var rebuilt=new BranchBudgetR35(budget,(Map<?,?>)stats.get(OperatorBudgetR24.KEY),
                number(input.get("baseCross")),number(input.get("baseFusion")),Boolean.TRUE.equals(input.get("scalar")));
        rebuilt.body.put("draws",input.get("draws"));
        check(JsonR27.write(input).equals(JsonR27.write(rebuilt.body)));
    }
    static void reopen(Map<?,?> stats,List<List<?>> calls){
        var input=(Map<?,?>)stats.get(KEY);
        var mutation=(Map<?,?>)stats.get(OperatorBudgetR24.KEY);
        check(input.get("head").equals(mutation.get("creditHeadR35"))
                &&input.get("partition").equals(mutation.get("creditPartitionR35")));
        int cx=number(input.get("cross")),fu=number(input.get("fusion"));
        check(cx==number(stats.get("crossoverInvocations"))&&fu==number(stats.get("fusionInvocations"))
                &&Math.addExact(cx,fu)==Math.addExact(number(input.get("baseCross")),number(input.get("baseFusion"))));
        double p=Double.valueOf((String)input.get("probability"));
        check(p>=MIN&&p<=1-MIN);
        var tape=(List<?>)input.get("draws");
        int i=0;
        for(var call:calls){
            if(!"CROSS".equals(call.get(0))||!(X.equals(call.get(1))||Y.equals(call.get(1))))continue;
            check(i<tape.size());
            var row=(List<?>)tape.get(i++);
            double u=new StatsR27.SplitMix(((Number)row.get(0)).longValue()).nextDouble();
            check(row.size()==5&&(u<PRIOR?X:Y).equals(row.get(3))&&(u<p?X:Y).equals(row.get(4))
                    &&call.get(1).equals(row.get(4)));
        }
        check(i==tape.size()&&i<=cx);
    }
}
