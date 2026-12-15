package com.ethk3.novaonepro;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Random;

/**
 * Research only. Shared per-symbol network with two nonlinear hidden layers.
 * A class is a symbol, never a position/digit pair encoded as an ordinal.
 * The only supervised value is the revealed number at the original position.
 * Rows are ordered newest first. No label is read while constructing features.
 */
final class PermutationTransferR24 {
    static final int WINDOW=32, X=20, H=8, Z=4;
    static final int M=H*(X+1), O=M+Z*(H+1), N=O+Z;
    static final int BYTES=8*(N*2+1);
    static final String PROTOCOL="R24_PERM_TRANSFER_1";
    private static final String[] FAMILIES={"CONTRAST","HURDLE","COACTIVATION","BOTTLENECK"};
    static void require(boolean valid,String message){
        if(!valid)throw new IllegalArgumentException("R24_TRANSFER_"+message);
    }

    /** Four blocks can be ablated independently. K3 earns no training receipt. */
    static double[][] features(int[][] draws,int pos,int[] k,double p,int route){
        require(draws.length==WINDOW&&pos>0&&pos<=10&&route>=0&&route<4&&p>0&&p<1,"INPUT");
        boolean[] chosen=new boolean[10];
        require(k.length==3,"MASK");
        for(int d:k){
            require(d>0&&d<=10&&!chosen[d-1],"MASK");
            chosen[d-1]=true;
        }
        int[][] at=new int[WINDOW][10];
        for(int i=0;i<WINDOW;i++){
            require(draws[i]!=null&&draws[i].length==10,"WIDTH");
            int mask=0;
            for(int j=0;j<10;j++){
                int d=draws[i][j]-1;
                require(d>=0&&d<10&&(mask&(1<<d))==0,"PERMUTATION");
                mask|=1<<d;
                at[i][d]=j;
            }
        }
        int s=pos-1;
        // Infer a transport kernel. Each observation of a permutation provides
        // ten directed edges with equal total mass per transition.
        double[][] flow=new double[10][10];
        double[] match=new double[WINDOW];
        double total=0;
        for(int i=1;i<WINDOW;i++){
            for(int d=0;d<10;d++)flow[at[i][d]][at[i-1][d]]+=1.0/(WINDOW-1);
            if(i>=3&&i+1<WINDOW){
                double dist=0;
                for(int d=0;d<10;d++){
                    int delta=at[i][draws[i+1][at[1][d]]-1]-at[0][d];
                    dist+=delta*delta;
                }
                match[i]=1.0/(10+dist);total+=match[i];
            }
        }
        double[][] x=new double[10][X];
        for(int d=0;d<10;d++){
            double[] v=x[d];
            int a=at[0][d],b=at[1][d],c=at[2][d];
            double parent=chosen[d]?.7:-.3;
            v[0]=parent;v[1]=p-.3;v[2]=parent*(p-.3);v[3]=parent*(s-a)/9.0;
            v[4]=(s-a)/9.0;v[5]=(a-b)/9.0;
            v[6]=(a-2*b+c)/18.0;v[7]=1.0/(1+Math.abs(2*a-b-s));
            v[8]=flow[a][s]-.1;v[9]=flow[a][s]-flow[s][a];
            double norm=0,two=0;
            for(int j=0;j<10;j++){norm+=flow[a][j]*flow[a][j];two+=flow[a][j]*flow[j][s];}
            v[10]=norm-.1;v[11]=two-flow[a][s];
            // Conditional return and three-step path coherence under the
            // current permutation. Neighbours are transitions before the cutoff.
            for(int i=3;i+1<WINDOW;i++){
                int dest=at[i-1][draws[i][a]-1];
                double w=match[i]/total;
                v[12]+=w*((dest==s?1:0)-flow[a][s]);
                v[13]+=w*(dest-s)/9.0;
                v[14]+=w/(1+Math.abs(at[i][d]-a)+Math.abs(at[i+1][d]-b));
                v[15]+=w*(at[i-1][d]==s?1:0);
            }
            v[16+route]=1;
        }
        return x;
    }

    final long count;
    private final double[] w,acc;
    private PermutationTransferR24(long n,double[] w,double[] a){
        this.count=n;this.w=w;acc=a;
    }
    static PermutationTransferR24 fresh(){
        Random seed=new Random(0x3442f9d7abL);
        double[] w=new double[N];
        for(int i=0;i<N;i++){
            int width=i<M?X:i<O?H:Z;
            w[i]=(seed.nextDouble()*2-1)*StrictMath.sqrt(3.0/width);
        }
        return new PermutationTransferR24(0,w,new double[N]);
    }
    byte[] bytes(){
        var b=ByteBuffer.allocate(BYTES).putLong(count);
        for(double v:w)b.putDouble(v);
        for(double v:acc)b.putDouble(v);
        return b.array();
    }
    static PermutationTransferR24 restore(byte[] raw){
        require(raw!=null&&raw.length==BYTES,"SHAPE");
        var b=ByteBuffer.wrap(raw);
        long n=b.getLong();
        require(n>0,"COUNT");
        double[] w=new double[N],a=new double[N];
        for(int i=0;i<N;i++){
            w[i]=b.getDouble();require(Math.abs(w[i])<=4,"WEIGHT");
        }
        for(int i=0;i<N;i++){
            a[i]=b.getDouble();require(a[i]>=0&&a[i]<=4.0*n,"ACCUMULATOR");
        }
        return new PermutationTransferR24(n,w,a);
    }
    private final class Forward {
        final double[][] h=new double[10][H],z=new double[10][Z];
        final double[] prob=new double[10];
        Forward(double[][] x,int skip){
            double max=Double.NEGATIVE_INFINITY;
            for(int d=0;d<10;d++){
                for(int i=0;i<H;i++){
                    int offset=i*(X+1);
                    double u=w[offset+X];
                    for(int j=0;j<X;j++)if(j/4!=skip)u+=w[offset+j]*x[d][j];
                    h[d][i]=StrictMath.tanh(u);
                }
                for(int i=0;i<Z;i++){
                    int offset=M+i*(H+1);
                    double u=w[offset+H];
                    for(int j=0;j<H;j++)u+=w[offset+j]*h[d][j];
                    z[d][i]=StrictMath.tanh(u);
                    prob[d]+=z[d][i]*w[O+i];
                }
                max=Math.max(max,prob[d]);
            }
            double sum=0;
            for(int i=0;i<10;i++)sum+=(prob[i]=StrictMath.exp(prob[i]-max));
            require(sum>0&&Double.isFinite(sum),"PROJECTION");
            for(int i=0;i<10;i++)prob[i]/=sum;
        }
    }

    double[] probabilities(double[][] x){return new Forward(x,-1).prob;}
    /** One regularised cross-entropy update, including both feature layers. */
    PermutationTransferR24 fit(double[][] x,int label){
        require(label>0&&label<=10,"LABEL");
        var f=new Forward(x,-1);
        double[] g=new double[N];
        for(int d=0;d<10;d++){
            double delta=f.prob[d]-(label==d+1?1:0);
            double[] back=new double[H];
            for(int i=0;i<Z;i++){
                int offset=M+i*(H+1);
                double y=f.z[d][i],v=delta*w[O+i]*(1-y*y);
                g[O+i]+=delta*y;
                g[offset+H]+=v;
                for(int j=0;j<H;j++){
                    g[offset+j]+=v*f.h[d][j];
                    back[j]+=v*w[offset+j];
                }
            }
            for(int j=0;j<H;j++){
                int offset=j*(X+1);
                double h=f.h[d][j],v=back[j]*(1-h*h);
                g[offset+X]+=v;
                for(int k=0;k<X;k++)g[offset+k]+=v*x[d][k];
            }
        }
        double[] a=acc.clone(),next=w.clone();
        for(int i=0;i<N;i++){
            double v=Math.max(-2,Math.min(2,g[i]+1e-4*w[i]));
            a[i]+=v*v;
            next[i]=Math.max(-4,Math.min(4,w[i]-.035*v/StrictMath.sqrt(.01+a[i])));
            require(Double.isFinite(next[i]),"GRADIENT");
        }
        require(!Arrays.equals(next,w),"NO_UPDATE");
        return new PermutationTransferR24(Math.addExact(count,1),next,a);
    }

    /** Counterfactual input ablation is a search hint, not evidence of lift. */
    String preferred(double[][] x){
        double[] full=probabilities(x);
        double best=0;
        String result="";
        for(int g=0;g<4;g++){
            double[] ablated=new Forward(x,g).prob;
            double impact=0;
            for(int d=0;d<10;d++)impact+=Math.abs(full[d]-ablated[d]);
            if(impact>best){result=FAMILIES[g];best=impact;}
        }
        return result;
    }
    static byte[] encode(double[][] x){
        var b=ByteBuffer.allocate(8*10*X);
        for(double[] row:x)for(double v:row)b.putDouble(v);
        return b.array();
    }
}
