package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardSignalR24.H;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.Ticket;

/**
 * Learn position credit without assuming that all sets of k successful
 * positions have the same probability. A digit may occur at most once.
 *
 * For each triple condition on the other seven assignments and the
 * number of hits in the triple. There are at most six legal permutations.
 * At k=1 the sufficient statistic is the winner. At k=2 it is the loser
 * with the opposite sign. Equal winner sets can have different numbers
 * of realizations, including zero. Use the exact multiplicities.
 *
 * Each score is the MEAN conditional log ratio for one draw. Include
 * zero-information blocks in that denominator. The composite likelihood
 * is not 120 independent observations and cannot authorize deployment.
 */
final class PermutationCreditR24 {
    static final String ABI="R24_CONDITIONAL_K3_PERMUTATIONS_1",KEY="assignmentCredit";
    // Reserved bits below BoardRoutingR24 and above all assignment codes.
    static final int FLAG=0x00180000;
    static final int WORK=32768;
    static final long HEAP=8L<<10;
    static boolean tagged(int gene){
        return (gene&FLAG)==FLAG&&SiteContrastR24.enabled(gene);
    }
    static boolean root(PolicyAstR27.Node n){
        return SiteContrastR24.root(n)&&tagged(n.ints[2]);
    }
    static int arms(PolicyAstR27.Node n){
        if(!BoardBlendR24.blend(n))return root(n)?1:0;
        return (root(BoardBlendR24.arm(n,0))?1:0)+(root(BoardBlendR24.arm(n,1))?1:0);
    }

    static final int ALL=(1<<K)-1;
    static final class Score {
        final double[] gain=new double[H],gradient=new double[H*K];
        int groups,informative;
        private void reset(){
            Arrays.fill(gain,0.);Arrays.fill(gradient,0.);
            groups=informative=0;
        }
        private void average(){
            if(groups<1)return;
            for(int i=0;i<H;i++)gain[i]/=groups;
            for(int i=0;i<H*K;i++)gradient[i]/=groups;
        }
    }

    private final int[] accepts=new int[K],ways=new int[3];
    private final double[] positive=new double[H*K],negative=new double[H*K];
    final Score full=new Score(),eligible=new Score();
    private int hits;

    // 'accepts[i]' is indexed by sites that received the requested digits,
    // so this computation cannot run until the complete opening is available.
    void reveal(Ticket q,int[] opening,int hitMask){
        if(opening==null||opening.length!=K||q.signal==null)throw new IllegalArgumentException("R24_CREDIT_OPENING");
        int digits=0;hits=0;
        for(int i=0;i<K;i++){
            if(opening[i]<1||opening[i]>K||Integer.bitCount(q.masks[i])!=3||(q.masks[i]&~ALL)!=0)
                throw new IllegalArgumentException("R24_CREDIT_CLAIMS");
            digits|=1<<(opening[i]-1);
        }
        if(digits!=ALL)throw new IllegalArgumentException("R24_CREDIT_PERMUTATION");
        for(int i=0;i<K;i++){
            int mask=0;
            for(int j=0;j<K;j++)if(((q.masks[i]>>>(opening[j]-1))&1)!=0)mask|=1<<j;
            accepts[i]=mask;hits|=mask&(1<<i);
        }
        var s=q.signal;
        if(hits!=hitMask||(s.eligible&~ALL)!=0||!s.reference&&s.eligible!=0)
            throw new IllegalArgumentException("R24_CREDIT_SCOPE");
        for(int i=0;i<H*K;i++){
            double z=s.logits[i];
            if(!Double.isFinite(z)||Math.abs(z)>8.)throw new IllegalArgumentException("R24_CREDIT_LOGIT");
            positive[i]=StrictMath.exp(z);negative[i]=1./positive[i];
        }
        measure(ALL,s.logits,full);
        if(s.eligible!=ALL)measure(s.eligible,s.logits,eligible);
        else{
            eligible.groups=full.groups;eligible.informative=full.informative;
            System.arraycopy(full.gain,0,eligible.gain,0,H);
            System.arraycopy(full.gradient,0,eligible.gradient,0,H*K);
        }
    }
    private void measure(int scope,double[] z,Score out){
        out.reset();
        int size=Integer.bitCount(scope);
        if(size<2)return;
        if(size==2){
            int i=Integer.numberOfTrailingZeros(scope),j=Integer.numberOfTrailingZeros(scope&(scope-1));
            out.groups=1;
            int h=hits&scope;
            if(h==0||h==scope)return;
            int u=accepts[i]>>>j&1,v=accepts[j]>>>i&1;
            if(u+v!=1||u==((hits>>>i)&1))return;
            ways[0]=ways[1]=1;ways[2]=0;
            add(out,z,i,j,-1,Integer.numberOfTrailingZeros(h),1);
            return;
        }
        for(int a=scope;a!=0;a&=a-1){
            int i=Integer.numberOfTrailingZeros(a);
            for(int b=a&(a-1);b!=0;b&=b-1){
                int j=Integer.numberOfTrailingZeros(b);
                for(int c=b&(b-1);c!=0;c&=c-1){
                    int k=Integer.numberOfTrailingZeros(c);
                    out.groups++;
                    int group=(1<<i)|(1<<j)|(1<<k),h=hits&group;
                    if(h==0||h==group)continue;
                    int neg=Integer.bitCount(h)-1;
                    int actual=Integer.numberOfTrailingZeros(neg==0?h:h^group);
                    int aa=accepts[i],bb=accepts[j],cc=accepts[k];
                    ways[0]=ways[1]=ways[2]=0;
                    count(aa>>>i,bb>>>j,cc>>>k,neg);
                    count(aa>>>i,bb>>>k,cc>>>j,neg);
                    count(aa>>>j,bb>>>i,cc>>>k,neg);
                    count(aa>>>j,bb>>>k,cc>>>i,neg);
                    count(aa>>>k,bb>>>i,cc>>>j,neg);
                    count(aa>>>k,bb>>>j,cc>>>i,neg);
                    if((ways[0]==0?0:1)+(ways[1]==0?0:1)+(ways[2]==0?0:1)>1)
                        add(out,z,i,j,k,actual,neg==0?1:-1);
                }
            }
        }
        out.average();
    }
    private void count(int a,int b,int c,int neg){
        a=(a&1)^neg;b=(b&1)^neg;c=(c&1)^neg;
        if(a+b+c==1)ways[b+2*c]++;
    }
    private void add(Score out,double[] z,int i,int j,int k,int selected,int sign){
        out.informative++;
        int count=ways[0]+ways[1]+ways[2];
        double[] w=sign>0?positive:negative;
        for(int h=0;h<H;h++){
            int o=h*K;
            double a=ways[0]*w[o+i],b=ways[1]*w[o+j],c=k<0?0.:ways[2]*w[o+k];
            double total=a+b+c;
            out.gain[h]+=sign*z[o+selected]+StrictMath.log(count/total);
            out.gradient[o+selected]+=sign;
            out.gradient[o+i]-=sign*a/total;
            out.gradient[o+j]-=sign*b/total;
            if(k>=0)out.gradient[o+k]-=sign*c/total;
        }
    }
}
