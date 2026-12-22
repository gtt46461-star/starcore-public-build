package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Learn repeated intersections of TWO inferred transports of a whole draw.
 * Vertices denote sites, never numeric classes. For edge i -> digit d let j
 * be the previous address of d, and L,R two ordered products of observed
 * maps. Which vertices coincide in
 *
 *   i, j, L(i), R(j), R(L(i)), L(R(j)) ?
 *
 * Repeat reversing the endpoints. Learn a single model on all 100 edges
 * and all addresses, invariant under common relabeling. Only the length
 * 4/5/6 relations are predictive. The partition code has no numeric meaning.
 * The two deeper partitions can change an edge potential ONLY along
 * directions orthogonal to their parent under the permutation null.
 */
final class BoardMotifR24 extends BoardAssignmentR24 {
    static final String OP="field_motif",ABI="JOINT_PARTITION_SCORE_1";
    static final int CODE=48, H=4, DIRECTIONS=2, LEVELS=3;
    // All restricted-growth strings through length six, including root.
    static final int WIDTH=1+1+2+5+15+52+203, SIZE=DIRECTIONS*WIDTH;
    static final long EXTRA=240L<<10, TICKET=36L<<10;
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }
    private static final int[][] CHILD=new int[WIDTH][6];
    static final int[] PARENT=new int[SIZE];
    private static int grow(int id,int used,int depth,int end){
        if(depth<6)for(int i=0;i<=used;i++){
            int child=++end;CHILD[id][i]=child;
            if(depth>=4){PARENT[child]=id;PARENT[child+WIDTH]=id+WIDTH;}
            end=grow(child,Math.max(used,i+1),depth+1,end);
        }
        return end;
    }
    static {
        if(grow(0,0,0,0)!=WIDTH-1)throw new AssertionError("MOTIF_DICTIONARY");
    }
    /** Saved at issue, consumed once, including if a later draw arrived first. */
    static final class Stamp {
        final short[] keys=new short[DIRECTIONS*LEVELS*CELL];
        final double[] projection=new double[SIZE],info=new double[SIZE],experts=new double[H*CELL];
        final double[] prior=new double[H*SIZE];
        final short[] active=new short[SIZE];
        int count,issued=-1;
    }
    final int[] address=new int[K],right=new int[K],classes=new int[K],path=new int[6];
    final int[] cells=new int[SIZE],rows=new int[SIZE*K],columns=new int[SIZE*K];
    final double[] energy=new double[SIZE],gradient=new double[SIZE],update=new double[SIZE];
    final boolean[] seen=new boolean[SIZE];
    final double[][] sum=new double[H][SIZE],fisher=new double[H][SIZE];
    final double[] logDecay=new double[H],weight=new double[H],coeff=new double[SIZE];
    int last=-1;
    BoardMotifR24(){
        for(int h=0;h<H;h++){
            weight[h]=1./H;logDecay[h]=StrictMath.log(.5)/SPANS[h];
        }
    }
    void context(Ticket q,int[] previous){
        for(int i=0;i<K;i++){
            int d=previous[i]-1;address[d]=i;right[i]=q.column[d];
        }
    }
    private void visit(Stamp s,int arm,int i,int d,int[] left){
        int prev=address[d];
        int a=arm==0?i:prev,b=arm==0?prev:i;
        path[0]=a;path[1]=b;path[2]=left[a];path[3]=right[b];
        path[4]=right[path[2]];path[5]=left[path[3]];
        Arrays.fill(classes,-1);
        int id=0,used=0;
        for(int k=0;k<6;k++){
            int x=path[k];
            if(classes[x]<0)classes[x]=used++;
            id=CHILD[id][classes[x]];
            if(k<3)continue;
            int g=arm*WIDTH+id;
            s.keys[(arm*LEVELS+k-3)*CELL+i*K+d]=(short)g;
            if(cells[g]++==0)s.active[s.count++]=(short)g;
            rows[g*K+i]++;columns[g*K+d]++;
        }
    }
    /** Covariance of counts under one uniform bijection.
     * child must be contained in parent. If A is an incidence matrix,
     * M=I-11'/10, then Cov(X_A,X_B)=<MAM,MBM>/9. This also handles
     * degenerate row/column effects which have no information at all. */
    double covariance(int child,int parent){
        int dot=0;
        for(int i=0;i<K;i++)dot+=rows[child*K+i]*rows[parent*K+i]+columns[child*K+i]*columns[parent*K+i];
        return ((long)cells[child]*CELL-(long)K*dot+(long)cells[child]*cells[parent])/(double)(CELL*(K-1));
    }
    void encode(Stamp s,Ticket q){
        s.count=0;
        for(int i=0;i<K;i++)for(int d=0;d<K;d++){
            visit(s,0,i,d,q.row);visit(s,1,i,d,q.row);
        }
        for(int i=0;i<s.count;i++){
            int g=s.active[i];
            energy[g]=covariance(g,g);
        }
        for(int i=0;i<s.count;i++){
            int g=s.active[i],p=PARENT[g];
            double cross=p==0?0.:covariance(g,p);
            double share=s.projection[g]=p!=0&&energy[p]>0.?cross/energy[p]:0.;
            double info=energy[g]-share*cross;
            if(info< -1.e-10)throw new IllegalStateException("MOTIF_INFORMATION");
            s.info[g]=info<1.e-12?0.:info;
        }
        for(int i=0;i<s.count;i++){
            int g=s.active[i];cells[g]=0;
            Arrays.fill(rows,K*g,K*g+K,0);Arrays.fill(columns,K*g,K*g+K,0);
        }
    }
    void age(int t){
        if(t<last)throw new IllegalStateException("MOTIF_CLOCK");
        if(last>=0&&t!=last)for(int h=0;h<H;h++){
            double shrink=StrictMath.exp(logDecay[h]*(t-last));
            var b=sum[h];var v=fisher[h];
            for(int j=0;j<SIZE;j++){b[j]*=shrink;v[j]*=shrink;}
        }
        last=t;
    }
    /** Map fitted contrasts back onto raw cell indicators. The coefficient
     * of a child must be subtracted at its parent on every one of the
     * parent's cells. The parent of that parent is not subtracted twice. */
    void advice(Stamp s,int h){
        for(int i=0;i<s.count;i++)coeff[s.active[i]]=0.;
        for(int i=0;i<s.count;i++){
            int g=s.active[i],parent=PARENT[g];
            double information=fisher[h][g];
            if(s.info[g]==0.)continue;
            double beta=s.prior[h*SIZE+g]=sum[h][g]/(2.+information);
            coeff[g]+=beta;
            if(parent!=0)coeff[parent]-=s.projection[g]*beta;
        }
        for(int j=0;j<CELL;j++){
            double v=0.;
            for(int n=j;n<s.keys.length;n+=CELL)v+=coeff[s.keys[n]];
            // The two directions describe the same draw. They contribute
            // one average potential, never two additional successes.
            s.experts[h*CELL+j]=v/DIRECTIONS;
        }
    }
    @Override void score(Ticket q,double[] p){
        if(q.motif==null)q.motif=new Stamp();
        if(q.order==null)q.order=new BoardOrderR24.Receipt();
        var s=q.motif;
        if(s.issued>=0||q.issued<through)throw new IllegalStateException("MOTIF_OVERWRITE");
        age(q.issued);
        s.issued=q.order.issued=q.issued;
        encode(s,q);
        Arrays.fill(potential,0.);
        for(int h=0;h<H;h++){
            advice(s,h);
            for(int j=0;j<CELL;j++)potential[j]+=weight[h]*s.experts[h*CELL+j];
        }
        for(int j=0;j<CELL;j++)potential[j]=StrictMath.exp(Math.max(-3.,Math.min(3.,potential[j])));
        project(q.order,p);
    }
    // Exact log-likelihood score for the issued permutation distribution
    // before calibration. Normalize the online fit with null information.
    void scoreResidual(Stamp s,double[] forecast,int[] y){
        for(int i=0;i<s.count;i++)gradient[s.active[i]]=0.;
        for(int j=0;j<CELL;j++){
            double u=(y[j/K]-1==j%K?1.:0.)-forecast[j];
            for(int n=j;n<s.keys.length;n+=CELL)gradient[s.keys[n]]+=u;
        }
        for(int i=0;i<s.count;i++){
            int g=s.active[i],parent=PARENT[g];
            update[g]=gradient[g]-(parent==0?0.:s.projection[g]*gradient[parent]);
        }
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        var s=q.motif;
        if(s==null||s.issued!=q.issued||t<=s.issued)throw new IllegalStateException("MOTIF_STAMP");
        accept(q,q.order,y,t);
        age(t);
        scoreResidual(s,q.order.forecast,y);
        // Score the advice that was actually offered, even if several
        // other results arrived since issue. No rescoring with new state.
        double total=0.;
        for(int h=0;h<H;h++){
            double delay=StrictMath.exp((t-s.issued-1)*logDecay[h]);
            double reward=0.;
            for(int j=0;j<CELL;j++)
                reward+=s.experts[h*CELL+j]*((y[j/K]-1==j%K?1.:0.)-q.order.forecast[j]);
            total+=(weight[h]*=StrictMath.exp(Math.max(-1.,Math.min(1.,delay*reward/K))));
            for(int i=0;i<s.count;i++){
                int g=s.active[i];
                if(s.info[g]==0.)continue;
                if(!seen[g]){seen[g]=true;learned++;}
                // Delayed, discounted score increments. Prior model
                // displacement is retained as a one-step Fisher offset.
                double prior=s.prior[h*SIZE+g];
                sum[h][g]+=delay*(update[g]+prior*s.info[g]);
                fisher[h][g]+=delay*s.info[g];
            }
        }
        for(int h=0;h<H;h++)weight[h]=.99*weight[h]/total+.01/H;
        s.issued=q.order.issued=-1;updates++;
    }
}
