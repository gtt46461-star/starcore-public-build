package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixPolicyR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * A single SELECT comparison has many different decision rules but a
 * common lifetime learner per horizon. Preserve just its exact causal
 * call sequence in the lifetime of compare(). Never share a detector,
 * vote, local learner, confidence, action, outcome, or attribution.
 *
 * A different expression, label view, position, import schedule, segment,
 * event order, or input invalidates reuse. The replay cursor cannot seek
 * to a later event. No static state, serialization or live evaluator.
 */
final class MatrixCommonR24 implements AutoCloseable {
    private static final int CLEAR=0,PREDICT=1,TRAIN=2,STEP=N+K;
    final MatrixDesignR24 design;
    final MatrixFieldsR24 fields;
    final FragmentFieldsR24 fragments;
    private Cut mode;
    private final Node root;
    private final ReplayDatasetR27 data;
    private final int position,limit;
    private final MemoryBudgetR31.Lease lease;
    private final int[] events;
    private final double[] values;
    private boolean writing,active,sealed,closed;
    private int seq,used,recorded,length,pass;

    // Each issue can originate one forecast (including import-only
    // reconstruction) and one training label. A discontinuity can clear
    // each of the H horizons once per clock step.
    static long bytes(int end){
        check(end>0&&end<=10000);
        return 8192L+4L*(H+2)*end+16L*STEP*end+MatrixDesignR24.bytes(end);
    }

    static MatrixCommonR24 open(MemoryBudgetR31 budget,Node root,ReplayDatasetR27 data,int position,int end){
        long bytes=bytes(end);
        // Protect the peak for a fresh policy pass and the control traces.
        // Falling back to fully independent models changes no cut or cost gate.
        // Prefer the more expensive historical contractions. Downgrade
        // the optional storage only, never a window or a control.
        for(int level=end>MatrixScalesR24.MARKS[1]?2:0;level>=0;level--){
            long amount=bytes+(level>0?FragmentFieldsR24.bytes(end):0)
                    +(level>1?MatrixFieldsR24.bytes(end):0);
            if(!budget.researchRoomR24(2*amount+BYTES+80L*end+(8L<<20)))continue;
            var request=budget.tryAcquire("MATRIX_LIFETIME_SELECT",MemoryBudgetR31.Kind.MODEL,
                    amount,()->Thread.currentThread().isInterrupted());
            if(!request.acquired())continue;
            try{return new MatrixCommonR24(root,data,position,end,request.lease,level);}
            catch(RuntimeException|Error failure){request.lease.close();throw failure;}
        }
        return null;
    }
    private MatrixCommonR24(Node root,ReplayDatasetR27 data,int position,int end,MemoryBudgetR31.Lease lease,int level){
        check(valid(root)&&position>=1&&position<=K&&end<=data.size());
        this.lease=lease;this.root=root;this.data=data;this.position=position;limit=end;
        events=new int[(H+2)*end];
        values=new double[2*STEP*end];
        var arrays=new java.util.ArrayList<Object>();
        arrays.add(events);arrays.add(values);
        design=new MatrixDesignR24(root,end,arrays);
        fields=level>1?new MatrixFieldsR24(data,position,end,arrays):null;
        fragments=level>0?new FragmentFieldsR24(end,arrays):null;
        lease.allocatedOwnedPrimitiveGraphR31(this,arrays);
    }
    void measure(int index,MatrixScalesR24.Scale scale,MatrixScalesR24.Prediction f,
                 LagWordR24.Coordinates path,int anchor,double[] expression){
        check(active&&!closed&&fields!=null);
        fields.measure(writing,index,scale,f,path,anchor,expression);
    }
    boolean sharesFragments(){
        return active&&!closed&&fragments!=null&&mode!=Cut.NO_PAST_SEGMENTS&&mode!=Cut.NO_FRAGMENT;
    }
    void project(int t,int band,FragmentArchiveR24 archive,double[] x,FragmentFitR24.Head head){
        // Clock advance can deliver several training rows. Only the
        // subsequent horizon-zero forecast may supply this design.
        check(sharesFragments()&&t>=0&&t<limit&&seq>0&&used>=STEP
                &&events[seq-1]==((t+1)*H)*3+PREDICT&&archive.reusableAt(data,position-1,t));
        int offset=used-STEP;
        for(int j=0;j<N;j++)check(Double.doubleToRawLongBits(x[j])==Double.doubleToRawLongBits(values[offset+j]));
        fragments.project(writing,t,band,archive,x,head);
    }
    static boolean eligible(Cut cut){
        switch(cut){
            case FULL: case NO_CHANGE: case NO_SCALE: case NO_STRUCTURE: case NO_SHOCK:
            case NO_SHORT: case NO_MIDDLE: case NO_LONG: case NO_EXTENDED: case NO_RECALL:
            case ONE_CONTEXT: case NO_CROSS_RANK: case NO_CROSS_CONFIDENCE: case NO_EXCHANGE_PROOF:
            case NO_FRAGMENT: case NO_PAST_SEGMENTS: case NO_WINDOW_PROOF: case NO_RECENT_DEFENSE:
            case NO_EXCHANGE_CONTEXT: case NO_TIMING_CREDIT: case NO_DIRECTION_PROOF:
                return true;
            default:return false;
        }
    }
    void begin(Node n,ReplayDatasetR27 d,int tp,int[][] labels,int end,Cut cut,int omit){
        check(!closed&&!active&&n==root&&data==d&&tp==position&&end==limit
                &&labels==data.draws&&omit==-1&&eligible(cut)&&((cut==Cut.FULL)!=sealed));
        design.begin(n);
        mode=cut;writing=!sealed;active=true;pass++;seq=used=0;
    }
    void release(LagWordR24.Coordinates path,int i,int t,boolean label){
        check(active&&!closed&&path.data==data);
        design.release(writing,path,i,t,label);
    }
    void expression(LagWordR24.Coordinates path,MatrixExpressionR24 expr,int anchor,
                    boolean history,int h,int rows){
        check(active&&!closed&&path.data==data&&used%STEP==0&&h>=0&&h<H);
        if(!writing){
            check(seq<recorded&&used+STEP<=length);
            int op=events[seq]-(rows*H+h)*3;
            // A retrospective training row may have a prior forecast
            // used only by the history fit. Its first input is identical.
            check(op==PREDICT||history&&op==TRAIN);
        }
        design.next(writing,path,expr,anchor,history,used/STEP,values,used);
    }
    void end(){
        check(active&&!closed);
        design.end(writing);
        if(writing){
            recorded=seq;length=used;sealed=true;
        }else check(seq==recorded&&used==length);
        active=false;
    }
    @Override public void close(){
        closed=true;lease.close();
    }
    private static void check(boolean valid){
        if(!valid)throw new IllegalStateException("R24_MATRIX_COMMON_ORDER");
    }
    private void event(int time,int h,int op){
        int tag=(time*H+h)*3+op;
        check(active&&!closed&&time>=0&&time<=limit&&h>=0&&h<H);
        if(writing){check(seq<events.length);events[seq]=tag;}
        else check(seq<recorded&&events[seq]==tag);
        seq++;
    }
    private int input(double[] x,int at){
        int offset=used;used+=STEP;
        if(writing){
            check(used<=values.length);System.arraycopy(x,at,values,offset,N);
        }else{
            check(used<=length);
            for(int j=0;j<N;j++)
                check(Double.doubleToRawLongBits(x[at+j])==Double.doubleToRawLongBits(values[offset+j]));
        }
        return offset+N;
    }

    MatrixModelR24 bind(int h,Audit audit){
        check(active&&!closed);
        return new Lifetime(h,audit);
    }

    private final class Lifetime extends MatrixModelR24 {
        final int horizon;
        final Audit clock;
        final MatrixModelR24 source;
        final int passStart;
        Lifetime(int h,Audit audit){
            super(position-1);
            horizon=h;clock=audit;
            source=writing?MatrixModelR24.build(root.op,target):null;
            passStart=pass;
        }
        private void accept(int op){
            check(passStart==pass);event(clock.rows,horizon,op);
        }
        @Override void clear(){
            accept(CLEAR);
            if(writing)source.clear();
            count=0;
        }
        @Override void predict(double[] x,int at,double[] p,int start){
            accept(PREDICT);
            int offset=input(x,at);
            if(writing){
                source.predict(x,at,p,start);
                System.arraycopy(p,start,values,offset,K);
            }else System.arraycopy(values,offset,p,start,K);
        }
        @Override void train(double[] x,int at,int[] y){
            accept(TRAIN);
            int offset=input(x,at);
            if(writing){
                for(int j=0;j<K;j++)values[offset+j]=y[j];
                source.train(x,at,y);
                check(source.count==count+1);
            }else for(int j=0;j<K;j++)check(values[offset+j]==y[j]);
            count++;
        }
    }
}
