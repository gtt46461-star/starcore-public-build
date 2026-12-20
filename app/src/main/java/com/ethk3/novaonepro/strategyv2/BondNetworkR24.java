package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.*;

/**
 * Conditional choice in a pure two-slot field. Forecast a destination
 * using all ten competing source slots. The reference follows a learned
 * path from a different slot. In the affinity channel the relation is
 * symmetric; in the flux channel reversing the endpoints reverses its
 * sign. Removing the two endpoint potentials after each step prevents a
 * main effect masquerading as a learned pair.
 *
 * The nonlinear component conditions the entire field on the three
 * known motion matrices (30 nonzero edges of 300) and six permutation
 * similarities. It has two trainable hidden layers. Each output slice is
 * itself a projected pair matrix. Every gradient uses the frozen forward
 * pass and the frozen derivatives, including on an out-of-order receipt.
 */
final class BondNetworkR24 {
    static final int HIDDEN=6,RANK=3,EXTRA=END-RAW,EDGES=3*K,INPUTS=3*WIDTH+EXTRA;
    static final int STRIDE=INPUTS+1,SECOND=HIDDEN+1;
    enum Cut { FULL, NO_PAIR, NO_CONTEXT, FIXED_EMBEDDING, NO_MATRIX_INPUT, NO_FEEDBACK,
        SHORT_ONLY, LONG_ONLY, NO_DELAY, FROZEN }
    private static final int[] LIFE={32,512};
    private static final double[][] DECAY=new double[2][129];
    private static final double[] INITIAL=new double[STRIDE*HIDDEN],CONNECT=new double[SECOND*RANK];
    static {
        for(int h=0;h<2;h++)for(int i=0;i<=128;i++)DECAY[h][i]=StrictMath.pow(.5,i/(double)LIFE[h]);
        // Deterministic, nonzero features break hidden-unit symmetry.
        // Output matrices start at exactly zero. No preferred number,
        // slot or forecast can be encoded in this initialization.
        for(int j=0;j<HIDDEN;j++){
            for(int a=0;a<3;a++)for(int r=0;r<K;r++)for(int s=0;s<K;s++){
                int k=STRIDE*j+a*WIDTH+r*K+s;
                INITIAL[k]=.2*StrictMath.cos(Math.PI*(r+.5)*(j+1)/K)*
                        StrictMath.cos(Math.PI*(s+.5)*(1+(j+a*3)%9)/K);
            }
            for(int i=0;i<EXTRA;i++)INITIAL[STRIDE*j+3*WIDTH+i]=.4*StrictMath.cos(Math.PI*(j+1)*(i+.5)/EXTRA);
            for(int b=0;b<RANK;b++)CONNECT[b*SECOND+j]=StrictMath.cos(Math.PI*(j+.5)*(b+1)/HIDDEN);
        }
    }
    static double decay(int horizon,int distance){
        if(distance<0)throw new IllegalArgumentException("R24_BOND_TIME");
        if(distance<=128)return DECAY[horizon][distance];
        return StrictMath.pow(.5,distance/(double)LIFE[horizon]);
    }
    static final class Context {
        final int[] edges=new int[EDGES],path=new int[K];
        final double[] shape=new double[EXTRA];
        int reference,anchor;
        void set(DrawAlgebraR24.Frame raw,double[] features,int anchor,int word){
            if(raw.letters!=6||!raw.word(word,path))throw new IllegalArgumentException("R24_BOND_PREFIX");
            this.anchor=anchor;reference=path[anchor];
            for(int i=0;i<EXTRA;i++)shape[i]=features[RAW+i]*K-1.;
            for(int j=0;j<3;j++)for(int s=0;s<K;s++)edges[K*j+s]=WIDTH*j+K*s+raw.maps[2*j][s];
        }
    }
    static final class Tape {
        final double[] first=new double[HIDDEN],next=new double[RANK];
        final double[] firstJacobian=new double[K*HIDDEN],nextJacobian=new double[K*RANK];
        final double[] p=new double[K];
    }
    static final class Network {
        private final boolean odd;
        private final int level,horizon;
        private final double[] prior=new double[2*K],row=new double[K];
        final double[] first,next,fields;
        private final double[] residual=new double[K];
        private final double[] mid=new double[RANK],inner=new double[HIDDEN];
        private int last;
        private double support;
        // 0: endpoint-only, 1: pure pair, 2: contextual pair
        Network(int level,int horizon,boolean odd){
            this.level=level;this.horizon=horizon;this.odd=odd;
            first=level==2?INITIAL.clone():null;next=level==2?CONNECT.clone():null;
            fields=new double[(level==0?0:level==1?1:1+RANK)*WIDTH];
        }
        private void age(int t){
            if(t==last)return;
            double factor=decay(horizon,t-last);
            support*=factor;
            for(int i=0;i<prior.length;i++)prior[i]*=factor;
            for(int i=0;i<fields.length;i++)fields[i]*=factor;
            last=t;
        }
        private void forward(Context x,Tape f,Cut cut){
            for(int j=0;j<HIDDEN;j++){
                int base=j*STRIDE;
                double v=first[base+INPUTS];
                if(cut!=Cut.NO_MATRIX_INPUT){
                    for(int k:x.edges)v+=first[base+k];
                    for(int i=0;i<EXTRA;i++)v+=first[base+3*WIDTH+i]*x.shape[i];
                }
                f.first[j]=StrictMath.tanh(v);
            }
            for(int r=0;r<RANK;r++){
                double q=next[r*SECOND+HIDDEN];
                for(int j=0;j<HIDDEN;j++)q+=next[r*SECOND+j]*f.first[j];
                f.next[r]=StrictMath.tanh(q);
            }
        }
        void predict(Context x,Tape f,Cut cut,int t){
            age(t);
            if(level==2)forward(x,f,cut);
            double top=Double.NEGATIVE_INFINITY;
            for(int s=0;s<K;s++){
                int at=x.reference*K+x.path[s];
                double z=prior[s]+prior[K+x.path[s]];
                if(level>0)z+=fields[at];
                if(level==2){
                    int j1=s*HIDDEN;
                    Arrays.fill(f.firstJacobian,j1,j1+HIDDEN,0);
                    for(int b=0;b<RANK;b++){
                        double basis=fields[(1+b)*WIDTH+at];
                        z+=basis*f.next[b];
                        double d=basis*(1-f.next[b]*f.next[b]);
                        f.nextJacobian[s*RANK+b]=d;
                        for(int j=0;j<HIDDEN;j++)f.firstJacobian[j1+j]+=d*next[b*SECOND+j];
                    }
                    for(int j=0;j<HIDDEN;j++)f.firstJacobian[j1+j]*=1-f.first[j]*f.first[j];
                }
                f.p[s]=z;top=Math.max(top,z);
            }
            double total=0;
            for(int s=0;s<K;s++)total+=f.p[s]=StrictMath.exp(Math.max(-50,f.p[s]-top));
            for(int s=0;s<K;s++)f.p[s]/=total;
        }
        private static double bounded(double value){return Math.min(4,Math.max(-4,value));}
        // Each matrix slice gets exactly the orthogonal projection of
        // the gradient; no pair update may change an endpoint potential.
        void learn(Context x,Tape f,int winner,int issued,int now,Cut cut){
            age(now);
            double confidence=decay(horizon,now-issued-1);
            support+=confidence;
            double eta=confidence/StrictMath.sqrt(1+support/K);
            for(int s=0;s<K;s++){
                double e=residual[s]=(s==winner?1:0)-f.p[s];
                prior[s]+=.25*eta*e;
                prior[K+x.path[s]]+=.25*eta*e;
            }
            if(level==0)return;
            for(int start=0;start<fields.length;start+=WIDTH){
                double rate=eta*(start==0?1.:f.next[start/WIDTH-1]);
                for(int s=0;s<K;s++)fields[start+x.reference*K+x.path[s]]+=rate*residual[s];
                project(fields,start,odd,row);
            }
            if(level<2||cut==Cut.FIXED_EMBEDDING||cut==Cut.NO_MATRIX_INPUT)return;
            Arrays.fill(mid,0);Arrays.fill(inner,0);
            for(int s=0;s<K;s++){
                for(int b=0;b<RANK;b++)mid[b]+=residual[s]*f.nextJacobian[s*RANK+b];
                for(int j=0;j<HIDDEN;j++)inner[j]+=residual[s]*f.firstJacobian[s*HIDDEN+j];
            }
            for(int b=0;b<RANK;b++){
                int at=b*SECOND;
                double step=eta*mid[b]/(1+HIDDEN);
                for(int j=0;j<HIDDEN;j++)next[at+j]=bounded(next[at+j]+step*f.first[j]);
                next[at+HIDDEN]=bounded(next[at+HIDDEN]+step);
            }
            for(int j=0;j<HIDDEN;j++){
                int at=j*STRIDE;
                double step=eta*inner[j]/(1+EDGES+EXTRA);
                first[at+INPUTS]=bounded(first[at+INPUTS]+step);
                for(int k:x.edges)first[at+k]=bounded(first[at+k]+step);
                for(int k=0;k<EXTRA;k++){
                    int col=at+3*WIDTH+k;first[col]=bounded(first[col]+step*x.shape[k]);
                }
            }
        }
    }
    private BondNetworkR24(){}
}
