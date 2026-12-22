package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/**
 * Same pre-draw physical row and K3 in both arms. Removing the selector
 * means taking every available decision in the historical comparison only.
 * The model cannot read the action and has no outer bias or temperature
 * updates. Both registered protocols therefore have identical forecasts.
 * An unconditional control is never a legal field candidate.
 */
final class BoardPairR24 implements AutoCloseable {
    static final String KEY="jointSelectorProofR24";
    static final int TAKE=1<<14;
    final String id;
    final int from,to;
    final MemoryBudgetR31.Lease lease;
    final BoardFieldR24.Stream stream;
    final BoardFieldR24.Tape tape;
    final ReplayEvaluatorR27.SelectorStateR31 selector;
    final StringBuilder issued=new StringBuilder();
    final double[] probabilities=new double[10];
    final int[] selected=new int[3];
    static void check(boolean test){if(!test)throw new IllegalArgumentException("R24_JOINT_PAIR");}
    static boolean valid(PairedReplayRunnerR30R1 r){
        return BoardProgramR24.contract(r.parent)&&r.tau==1.&&"selector".equals(r.path)
                &&r.without.rule==PolicySpecR27.Rule.ALWAYS&&r.without.program==null
                &&r.without.ast.equals(r.parent.ast)&&r.without.position==0;
    }
    // Context-local continuation, checked out exclusively, never shared
    // while mutating. The on-disk receipt does not depend on this cache.
    static final class Memo implements AutoCloseable {
        private BoardPairR24 cached;
        private boolean closed;
        private long epoch;
        synchronized void trim(){
            epoch++;
            if(cached!=null){cached.close();cached=null;}
        }
        public synchronized void close(){closed=true;trim();}
        String through(PairedReplayRunnerR30R1 runner,EvalContextR27 ctx,int end,String prefix){
            BoardPairR24 work;
            long age;
            synchronized(this){
                check(!closed);age=epoch;work=cached;cached=null;
            }
            if(work!=null&&!work.matches(runner,ctx)){work.close();work=null;}
            if(work==null)work=new BoardPairR24(runner,ctx);
            boolean ok=false;
            try{
                var result=work.extend(runner,ctx,end,prefix);ok=true;return result;
            }finally{
                synchronized(this){
                    if(ok&&!closed&&cached==null&&age==epoch)cached=work;
                    else work.close();
                }
            }
        }
    }
    private BoardPairR24(PairedReplayRunnerR30R1 r,EvalContextR27 c){
        check(valid(r));
        id=r.parent.policyHash();from=r.from;to=r.to;
        long bytes=BoardFieldR24.bytes(r.parent.ast,c.data,to)+8L*to+32768;
        var claim=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!claim.acquired())throw new MemoryBudgetR31.CapacityWait(claim.reason);
        lease=claim.lease;
        boolean ok=false;
        try{
            stream=new BoardFieldR24.Stream(r.parent.ast,c.data,c.cache);
            tape=new BoardFieldR24.Tape(to);
            selector=new ReplayEvaluatorR27.SelectorStateR31(r.parent);
            if(BoardTimingR24.uses(r.parent))selector.joint=new BoardTimingR24(r.parent.program.joint,c.data,c.labels,tape);
            ok=true;
        }finally{if(!ok)lease.close();}
    }
    private boolean matches(PairedReplayRunnerR30R1 r,EvalContextR27 c){
        return r.from==from&&r.to==to&&id.equals(r.parent.policyHash())&&stream.d==c.data&&stream.current()&&
                (stream.input==null||stream.input==c.cache)&&!lease.isClosed();
    }
    private int compute(PairedReplayRunnerR30R1 r,EvalContextR27 c,int t){
        var d=c.data;
        var q=stream.advance(c.labels,t,t+1<to);
        selector.beginRow(d,t);
        int site=stream.chosen;
        if(q==null||site<0)return 0;
        int pos=site+1;
        tape.position[t]=(byte)pos;tape.rows.capture(t,stream.p,q.masks);
        System.arraycopy(stream.p,site*10,probabilities,0,10);
        int mask=q.masks[site],k=0;
        for(int j=0;j<10;j++)if((mask&(1<<j))!=0)selected[k++]=j+1;
        if(!ReplayEvaluatorR27.pitReplaySampleR30(r.parent,d,t,selected,probabilities,pos))return 0;
        // Preserve the evaluator's summation order even for a near tie.
        int[] order=new int[10];ReplayEvaluatorR27.top3(probabilities,order);
        double mass=probabilities[order[0]]+probabilities[order[1]]+probabilities[order[2]];
        boolean act=BoardMatchedR24.root(r.parent.ast)?
                BoardMatchedR24.choose(selector,d.ordinals[t],probabilities,mass,q.signal.originalMass):
                selector.step(d.ordinals[t],mass,probabilities);
        if(!d.causal.label(t)||d.causal.placeholder(t)||
                !ReplayEvaluatorR27.pitReplaySampleR30(r.without,d,t,selected,probabilities,pos))return 0;
        return mask|(pos<<10)|(act?TAKE:0);
    }
    private String extend(PairedReplayRunnerR30R1 r,EvalContextR27 c,int end,String prefix){
        check(valid(r)&&end>=0&&end<=to&&prefix.length()<=4*end);
        while(stream.next<end){
            CooperativeContinuationR26.poll();
            int code=compute(r,c,stream.next);
            for(int shift=12;shift>=0;shift-=4)issued.append(Character.forDigit((code>>>shift)&15,16));
        }
        String result=issued.substring(0,end*4);
        check(result.startsWith(prefix));
        return result;
    }
    static void observe(PairedReplayRunnerR30R1 r,EvalContextR27 c,String proof,int start,int end,List<Object> dest){
        check(proof.length()==4*end&&start>=0&&start<=end);
        for(int t=Math.max(start,r.from);t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            int code=Integer.parseInt(proof.substring(4*t,4*t+4),16);
            if(code==0)continue;
            int site=(code>>>10)&15,mask=code&1023;
            check(site>0&&site<=10&&Integer.bitCount(mask)==3&&code<32768);
            int result=c.data.draws[t][site-1];
            int[] k3=new int[3];int k=0;
            for(int j=0;j<10;j++)if((mask&(1<<j))!=0)k3[k++]=j+1;
            dest.add(Arrays.asList(c.data.ordinals[t],PairedReplayRunnerR30R1.utilityLossR31(true,k3,result),
                    PairedReplayRunnerR30R1.utilityLossR31((code&TAKE)!=0,k3,result)));
        }
    }
    static void restore(PairedReplayRunnerR30R1 r,EvalContextR27 c,Map<?,?> m,List<?> rows){
        check(valid(r)&&!m.containsKey("selectorWith")&&!m.containsKey("selectorWithout"));
        for(boolean with:new boolean[]{true,false})for(double v:r.biasR31(with))check(v==0.);
        Object proof=m.get(KEY);check(proof instanceof String&&((String)proof).length()==4*r.cursor());
        String exact=c.boardPair.through(r,c,r.cursor(),(String)proof);
        List<Object> derived=new ArrayList<>();
        observe(r,c,exact,0,r.cursor(),derived);
        check(JsonR27.write(derived).equals(JsonR27.write(rows)));
        r.boardProof=exact;
    }
    public void close(){lease.close();}
}
