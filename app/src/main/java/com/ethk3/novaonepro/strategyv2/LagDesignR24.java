package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.LagPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.LagCalendarR24.BANDS;
import static com.ethk3.novaonepro.strategyv2.LagWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * One H_SELECT comparison only. The unmodified policy records each
 * disclosed coordinate projection in its issued float representation.
 * A compatible ablation reads only the current row and applies its own
 * suppression mask. Each pass still owns its disclosure heap, pending
 * predictions, factors, reset clocks, gradients, selector and audit.
 */
final class LagDesignR24 implements AutoCloseable {
    private static final int STRIDE=2+2*BANDS;
    private final int[] meta;
    private final float[] features;
    private final MemoryBudgetR31.Lease lease;
    private final Node root;
    private final ReplayDatasetR27 data;
    private final int position,limit;
    private boolean active,ready,closed;
    private int next;
    private static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R24_LAG_DESIGN_SCOPE");
    }
    static boolean compatible(Cut cut){
        switch(cut){
            case FULL:case SINGLE:case PAIR_ONLY:case RECENT:case REMOTE:
            case NO_FACTOR:case NO_PAIR_LOSS:case NO_SET:case NO_LOCAL:case NO_SHARED:
            case NO_SWITCH:case NO_RESET:case ON_TIME:case FROZEN:return true;
            default:return false;
        }
    }
    static long bytes(int end){
        require(end>0&&end<=10000);
        return 4096L+(4L*ROW+4L*STRIDE)*end;
    }
    static LagDesignR24 open(MemoryBudgetR31 memory,Node root,ReplayDatasetR27 d,int tp,int end){
        if(end==0)return null;
        long bytes=bytes(end);
        // Keep room for independent score and learner allocations on all
        // paths. A missed optimization never removes an experiment.
        if(!memory.researchRoomR24(2*bytes+BYTES+80L*end+(8L<<20)))return null;
        var grant=memory.tryAcquire("LAG_ISSUED_DESIGN",MemoryBudgetR31.Kind.MODEL,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!grant.acquired())return null;
        try{return new LagDesignR24(root,d,tp,end,grant.lease);}
        catch(RuntimeException|Error failed){grant.lease.close();throw failed;}
    }
    private LagDesignR24(Node root,ReplayDatasetR27 d,int tp,int end,MemoryBudgetR31.Lease lease){
        check(valid(root)&&tp>=1&&tp<=K&&end<=d.size());
        this.lease=lease;this.root=root;data=d;position=tp;limit=end;
        meta=new int[STRIDE*end];features=new float[ROW*end];
        lease.allocatedOwnedPrimitiveGraphR31(this,Arrays.asList(meta,features));
    }
    void begin(Node node,ReplayDatasetR27 d,int tp,int[][] labels,int end,Cut cut){
        check(!active&&!closed&&root==node&&d==data&&labels==data.draws&&position==tp&&end==limit
                &&compatible(cut)&&(ready!=(cut==Cut.FULL)));
        next=0;active=true;
    }
    // No arbitrary lookup. Advance is invoked after the independent
    // calendar has released its own labels and expired prior tickets.
    boolean project(int t,LagCalendarR24 clock){
        check(active&&t==next&&t<limit&&clock.now==t&&clock.d==data&&clock.labels==data.draws
                &&clock.position+1==position);
        int at=t*STRIDE;
        next++;
        if(!ready){
            meta[at]=clock.anchor;
            if(clock.anchor<0||!clock.build(false,false))return false;
            meta[at+1]=clock.samples;
            for(int i=0;i<BANDS;i++){
                meta[at+2+i]=clock.design[i].samples;
                meta[at+2+BANDS+i]=clock.ranks[i];
            }
            clock.freeze(features,t*ROW,0);
            return true;
        }
        check(meta[at]==clock.anchor);
        if(meta[at+1]==0)return false;
        clock.samples=meta[at+1];
        for(int i=0;i<BANDS;i++){
            clock.design[i].samples=meta[at+2+i];
            clock.ranks[i]=meta[at+2+BANDS+i];
        }
        return true;
    }
    void freeze(int t,float[] target,int offset,int mask){
        check(active&&t>=0&&t+1==next&&meta[t*STRIDE+1]>0);
        System.arraycopy(features,t*ROW,target,offset,ROW);
        for(int bits=mask;bits!=0;bits&=bits-1){
            int start=offset+K*Integer.numberOfTrailingZeros(bits);
            Arrays.fill(target,start,start+K,0.f);
        }
    }
    void finish(){
        check(active&&next==limit);
        active=false;ready=true;
    }
    @Override public void close(){
        if(closed)return;
        closed=true;active=false;lease.close();
    }
}
