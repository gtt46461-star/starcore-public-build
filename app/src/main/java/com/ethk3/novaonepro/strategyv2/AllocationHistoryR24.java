package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.AllocationLossR24.D;

/**
 * Streaming information filter for conditional assignment odds. A delayed
 * draw contributes the gradient and information of its ISSUED parameter.
 * Later refits use that local quadratic, never a retroactive prediction.
 * The reference fit is ridge with unit precision in orthonormal fields.
 */
final class AllocationHistoryR24 {
    static final int MAX_BLOCKS=32;
    static final class State {
        final double[] info=new double[D*D],right=new double[D];
        final AllocationShapeR24.Sums whole=new AllocationShapeR24.Sums();
        int size;
        void clear(){size=0;whole.clear();Arrays.fill(right,0.);Arrays.fill(info,0.);}
        void plus(State b,int sign){
            size+=sign*b.size;whole.plus(b.whole,sign);
            for(int j=0;j<D;j++)right[j]+=sign*b.right[j];
            for(int j=0;j<D*D;j++)info[j]+=sign*b.info[j];
        }
        void discardFrom(int first){
            whole.discardFrom(first);
            for(int k=first;k<D;k++){
                right[k]=0.;
                for(int i=0;i<D;i++)info[k*D+i]=info[i*D+k]=0.;
            }
        }
        void one(AllocationLossR24 loss,int active,double[] issued){
            clear();size=1;
            for(int j=0;j<active;j++){
                double v=loss.gradient[j];
                for(int i=0;i<active;i++){
                    double w=info[D*j+i]=loss.information[D*j+i];
                    v+=w*issued[i];
                }
                right[j]=v;
            }
        }
    }
    static final class Fit {
        final double[] l=new double[D*D],beta=new double[D],forward=new double[D];
        // Integrated quadratic gain, including the log determinant
        // penalty. This is a split criterion, never live evidence.
        double solve(State state,int n){
            double score=0.;
            Arrays.fill(beta,0.);
            for(int j=0;j<n;j++){
                double g=state.right[j];
                int off=j*D;
                for(int i=0;i<=j;i++){
                    double v=state.info[off+i];
                    for(int k=0;k<i;k++)v-=l[off+k]*l[D*i+k];
                    if(i==j){
                        if(!(v> -1.))throw new IllegalStateException("R24_ASSIGNMENT_CURVATURE");
                        double diag=l[off+j]=StrictMath.sqrt(v+1.);
                        forward[j]=g/diag;
                        score+=.5*forward[j]*forward[j]-StrictMath.log(diag);
                    }else{
                        l[off+i]=v/l[D*i+i];
                        g-=forward[i]*l[off+i];
                    }
                }
            }
            for(int j=n-1;j>=0;j--){
                double v=forward[j];for(int k=j+1;k<n;k++)v-=l[D*k+j]*beta[k];
                beta[j]=v/l[D*j+j];
                if(!Double.isFinite(beta[j]))throw new IllegalStateException("R24_ASSIGNMENT_ESTIMATE");
            }
            return score;
        }
    }
    final AllocationShapeR24 shape=new AllocationShapeR24();
    private final double[] scratch=new double[D];
    final AllocationBreakR24 change=new AllocationBreakR24();
    private int carried;
    private final State all=new State(),recent=new State(),older=new State(),proposal=new State();
    private final State[] blocks=new State[MAX_BLOCKS];
    private final Fit fit=new Fit();
    private int length;
    final double[] beta=new double[D];
    int selected,start,changes,examined;
    AllocationHistoryR24(){for(int i=0;i<blocks.length;i++)blocks[i]=new State();}
    void reset(){
        change.cancel();
        carried=length=selected=start=0;all.clear();Arrays.fill(beta,0.);
    }
    void discardFrom(int first){
        if(first<2||first>=D)throw new IllegalArgumentException("R24_ASSIGNMENT_PRUNE");
        change.discardFrom(first);
        for(int j=0;j<=length;j++)(j==length?all:blocks[j]).discardFrom(first);
        Arrays.fill(beta,first,D,0.);
    }
    int receipts(){return carried+all.size;}
    void accept(AllocationLossR24 loss,int n,double[] issued){
        accept(loss,n,issued,null,null);
    }
    void accept(AllocationLossR24 loss,int n,double[] issued,double[][] basis,int[] label){
        accept(loss,n,issued,basis,label,receipts());
    }
    void accept(AllocationLossR24 loss,int n,double[] issued,double[][] basis,int[] label,int announced){
        var point=blocks[length++];
        point.one(loss,n,issued);
        if(basis!=null)point.whole.observe(basis,n,label,scratch);
        all.plus(point,1);
        if(change.take(announced,point)){
            // Preserve the confirmed suffix verbatim as a single older
            // block. Later blocks can split it off again. No subsequent
            // decision can resurrect a superseded prefix by accident.
            carried+=all.size-change.suffix.size;
            length=1;all.clear();blocks[0].clear();
            blocks[0].plus(change.suffix,1);all.plus(blocks[0],1);
            return;
        }
        // Retain one or two recent blocks per scale, including at
        // exact powers of two where an ordinary binary carry loses
        // all possible recent boundaries.
        int last=length-1;
        while(last>=2&&blocks[last-2].size==blocks[last].size){
            State spare=blocks[last-1];
            blocks[last-2].plus(spare,1);
            System.arraycopy(blocks,last,blocks,last-1,length-last);
            blocks[--length]=spare;last-=2;
        }
    }
    // If a break removes the first learned term, refit on exactly the
    // selected suffix. Dropping a term must not make the cut disappear
    // during the same issue.
    void refit(int n){
        int kept=0;
        recent.clear();
        for(int k=length-1;k>=0&&kept<selected;k--){
            recent.plus(blocks[k],1);kept+=blocks[k].size;
        }
        if(kept!=selected)throw new IllegalStateException("R24_ALLOCATION_SUFFIX");
        fit.solve(recent,n);
        System.arraycopy(fit.beta,0,beta,0,D);
        shape.keep(recent.whole);
    }
    void fit(int n,boolean fixed){fit(n,fixed,false);}
    void fit(int n,boolean fixed,boolean responsive){
        fit(n,fixed,responsive,receipts());
    }
    void fit(int n,boolean fixed,boolean responsive,int now){
        double total=fit.solve(all,n);
        System.arraycopy(fit.beta,0,beta,0,D);
        int first=0;
        if(responsive)shape.start(all.whole,n,length);
        if(!fixed&&length>=2){
            recent.clear();older.clear();older.plus(all,1);
            double best=total+StrictMath.log((double)length);
            for(int k=length-1;k>0;k--){
                recent.plus(blocks[k],1);older.plus(blocks[k],-1);
                if(recent.size<=n||older.size<=n)continue;
                double score=fit.solve(older,n)+fit.solve(recent,n);
                examined++;
                if(responsive&&change.term<0&&shape.changed(older.whole,recent.whole,n)){
                    proposal.clear();proposal.plus(recent,1);
                }
                // The incumbent continues with its previous local fit
                // while a distinct whole-draw break is under review.
                if(score>best){
                    best=score;first=older.size;System.arraycopy(fit.beta,0,beta,0,D);
                    if(responsive)shape.keep(recent.whole);
                }
            }
        }
        if(responsive&&!fixed)change.propose(now,shape.coordinate,all,proposal);
        if(start!=carried+first)changes++;
        start=carried+first;selected=all.size-first;
    }
}
