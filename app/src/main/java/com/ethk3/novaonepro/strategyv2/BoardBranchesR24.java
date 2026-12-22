package com.ethk3.novaonepro.strategyv2;

import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardProcessR24.*;

/**
 * Context tree over the geometry of two visible relative permutations.
 * A branch earns influence by predicting a later assignment better than
 * its unsplit parent. It cannot select partitions on the revealing label.
 */
final class BoardBranchesR24 {
    static final int DEPTH=4,NODES=1<<(DEPTH+1),ALT=MEMO+K,SIZE=K+DEPTH*ROWS;
    private final double[][] counts=new double[LEVELS][NODES*CELL];
    private final double[][] support=new double[LEVELS][NODES*K];
    private final double[][] gain=new double[LEVELS][NODES];
    private final double[] scale={1.,1.,1.,1.};

    static int length(int[] route,int origin){
        int n=1;
        for(int j=route[origin];j!=origin&&n<=K;j=route[j])n++;
        if(n>K)throw new IllegalArgumentException("BROKEN_ROUTE");
        return n;
    }
    static int path(int[] a,int[] b,int i){
        int x=a[i],y=b[i];
        int px=length(a,i),py=length(b,i);
        int mask=1;
        // Equivariance under any simultaneous relabelling is intentional.
        // Commutation, cycle growth, two-step closure and the change of
        // destination orbit are all structural, not digit classifications.
        mask=mask*2+(a[y]==b[x]?1:0);
        mask=mask*2+(px>py?1:0);
        mask=mask*2+(a[y]==i||b[x]==i?1:0);
        return mask*2+(length(a,y)!=px?1:0);
    }
    void prepare(Ticket q,int[] earlier){
        for(int i=0;i<K;i++)q.hidden[MEMO+i]=path(q.context,earlier,i);
    }
    void age(int h,double decay){
        scale[h]*=decay;
        if(scale[h]>=1.e-5)return;
        BoardSequenceR24.decay(counts[h],scale[h]);BoardSequenceR24.decay(support[h],scale[h]);
        BoardSequenceR24.decay(gain[h],scale[h]);scale[h]=1.;
    }
    static int offset(int h,int depth){return depth==0?h*CELL:ALT+(h*DEPTH+depth-1)*CELL;}
    void predict(Ticket q,int h,double[] prior){
        double[] f=q.hidden;
        for(int pos=0;pos<K;pos++){
            int row=q.row[pos],leaf=(int)f[MEMO+row];
            for(int depth=1;depth<=DEPTH;depth++){
                int node=leaf>>>(DEPTH-depth),source=node*K+row,off=offset(h,depth)+pos*K;
                double n=support[h][source]*scale[h];
                // A split starts with a complexity charge. A sparse child
                // backs off towards its own parent, not an unrelated row.
                double log=Math.max(-24.,Math.min(24.,gain[h][node]*scale[h]));
                double split=1./(1.+2.*StrictMath.exp(-log));
                for(int j=0;j<K;j++){
                    double back=depth==1?prior[pos*K+j]:f[offset(h,depth-1)+pos*K+j];
                    double local=(counts[h][source*K+q.column[j]]*scale[h]+K*back)/(K+n);
                    f[off+j]=back+split*(local-back);
                }
            }
        }
        // Preserve each intermediate distribution. The actual joint
        // forecast is separately projected onto both marginal constraints.
        int base=offset(h,0),last=offset(h,DEPTH);
        System.arraycopy(f,last,f,base,CELL);
        balance(f,base);
        project(f,base);
    }
    // After iterative proportional fitting, a sparse near-permutation can
    // still have a small column excess. Transfer only the surplus and keep
    // each row's sum unchanged. There is no reranking by the true label.
    final double[] column=new double[K],extra=new double[K];
    void project(double[] p,int offset){
        java.util.Arrays.fill(column,0.);
        double missing=0.;
        for(int i=0;i<CELL;i++)column[i%K]+=p[offset+i];
        for(int j=0;j<K;j++){
            missing+=Math.max(0.,1.-column[j]);
            extra[j]=column[j]>1.?1.-1./column[j]:0.;
        }
        if(missing<1.e-12)return;
        for(int i=0;i<K;i++){
            int start=offset+i*K;double released=0.;
            for(int j=0;j<K;j++){
                double d=p[start+j]*extra[j];released+=d;p[start+j]-=d;
            }
            for(int j=0;j<K;j++)if(column[j]<1.)p[start+j]+=released*((1.-column[j])/missing);
        }
    }
    int specialized(){
        int n=0;
        for(int h=0;h<LEVELS;h++)for(int j=2;j<NODES;j++)
            if(gain[h][j]*scale[h]>StrictMath.log(2.))n++;
        return n;
    }
    void update(Ticket q,int[] y,int h,double unit){
        double[] f=q.hidden;
        double w=unit/scale[h];
        for(int pos=0;pos<K;pos++){
            int row=q.row[pos],col=y[row],leaf=(int)f[MEMO+row];
            int issued=pos*K;
            while(q.column[issued-pos*K]!=col)issued++;
            double parent=f[ORIGINAL+issued];
            for(int depth=1;depth<=DEPTH;depth++){
                int node=leaf>>>(DEPTH-depth),source=node*K+row;
                double child=f[offset(h,depth)+issued];
                gain[h][node]+=w*StrictMath.log(child/parent)/K;
                parent=child;
                support[h][source]+=w;
                counts[h][source*K+col]+=w;
            }
        }
    }
}
