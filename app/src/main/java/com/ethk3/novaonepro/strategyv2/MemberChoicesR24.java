package com.ethk3.novaonepro.strategyv2;

/**
 * The population only consumes a member's decisions after scoring. Keep
 * unavailable, abstention and actual K3 distinct. No probabilities, model,
 * interval, pending replay or qualification evidence is reconstructed here.
 * Cold restore and dataset rebind still run the original evaluator.
 */
final class MemberChoicesR24 {
    private static final int WIN=1<<10,MASK=WIN-1;
    private final short[] rows;
    private final int first,select,position;
    private final double temperature;
    private final String dataset,policy;

    MemberChoicesR24(EvolutionLoopR27.Member m,EvalContextR27 context){
        var t=m.trace;
        var split=context.split;
        first=split.trainFrom;select=split.selectFrom;position=m.spec.position;
        temperature=m.tau;dataset=context.data.datasetHash;policy=m.hash();
        if(t==null||t.from!=first||t.to!=split.selectTo||t.to>split.holdoutFrom||
                position<1||position>10||position!=t.position||!Double.isFinite(temperature)
                ||Double.compare(temperature,t.temperature)!=0||context.labels!=context.data.draws)
            throw new IllegalArgumentException("R24_KEPT_TRACE_SCOPE");
        rows=new short[t.to-first];
        for(int i=first;i<t.to;i++){
            if((i&255)==0)CooperativeContinuationR26.poll();
            int code=choice(t,i);
            if(code>0&&i>=select){
                if(t.hit[i]!=0&&t.hit[i]!=1)throw new IllegalArgumentException("R24_KEPT_OUTCOME");
                if(t.hit[i]!=0)code|=WIN;
            }
            rows[i-first]=(short)code;
        }
    }

    void verify(EvolutionLoopR27.Member m,EvalContextR27 c){
        if(m.trace!=null||m.spec.position!=position||Double.compare(temperature,m.tau)!=0
                ||!m.hash().equals(policy)||!dataset.equals(c.data.datasetHash)
                ||first!=c.split.trainFrom||first+rows.length!=c.split.selectTo
                ||select!=c.split.selectFrom||c.labels!=c.data.draws)
            throw new IllegalStateException("R24_KEPT_TRACE_CHANGED");
    }
    static int choice(ReplayEvaluatorR27.Trace t,int i){
        if(t.skipped[i])return -1;
        if(!t.act[i])return 0;
        int mask=0;
        for(int j=0;j<3;j++){
            int n=t.k3[3*i+j];
            if(n<0||n>=10)throw new IllegalArgumentException("R24_OBSERVER_CHOICE");
            mask|=1<<n;
        }
        if(Integer.bitCount(mask)!=3)throw new IllegalArgumentException("R24_OBSERVER_CHOICE");
        return mask;
    }
    int decision(int i){
        int value=rows[i-first];
        return value<0?-1:value&MASK;
    }
    int result(int i){
        if(i<select||decision(i)<=0)throw new IllegalArgumentException("R24_KEPT_NOT_ACTED");
        return (rows[i-first]&WIN)!=0?1:0;
    }
    int payloadBytes(){return rows.length*Short.BYTES;}

    String behavior(BehaviorSignatureR30.Probes probes){
        if(!probes.ready())return null;
        if(!dataset.equals(probes.datasetHash))throw new IllegalArgumentException("R24_KEPT_DATASET");
        int n=probes.rows.length;
        boolean[] act=new boolean[n];
        int[] positions=new int[n],masks=new int[n];
        for(int i=0;i<n;i++){
            int t=probes.rows[i];
            if(t<first||t>=select)throw new IllegalArgumentException("R30_PROBE_OUTSIDE_TRACE");
            int code=decision(t);
            if(code>0){
                act[i]=true;positions[i]=position;
                // R30 encodes numbers 1..10 in bits 1..10.
                masks[i]=code<<1;
            }
        }
        return BehaviorSignatureR30.signature(probes.hash,act,positions,masks);
    }
}
