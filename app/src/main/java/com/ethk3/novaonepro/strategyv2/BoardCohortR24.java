package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * A k-set transport, with no target position. Each realized permutation Y maps
 * 10 singletons, 45 pairs and 120 triples. At prediction time M is the latest
 * observed assignment in the two learned frames. For all 45 transpositions
 * of M compute the change in
 *
 *   chi_k(Y^-1 M) = fixed k-sets - fixed (k-1)-sets,  k = 2,3.
 *
 * This is the trace on the highest component of the k-set representation.
 * Its permutation-null inner product with ANY event fixing fewer than k
 * assignments is zero. Counting all fixed sets without the subtraction
 * would repeatedly reward strong single edges. The sufficient statistics
 * below sum these contrasts over the full available past in O(1) history
 * space and never rescan an outcome sequence during online prediction.
 */
final class BoardCohortR24 extends BoardAssignmentR24 {
    static final String OP="field_cohort",ABI="FULL_SUBSET_CHARACTER_1";
    static final int CODE=56,H=4,D=2*H,PAIRS=45,SETS=10+45+120;
    static final int CELLS=10*10+45*45+120*120;
    static final long EXTRA=640L<<10,TICKET=10L<<10;
    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return OP.equals(BoardPreferenceR24.base(n));
    }

    // Indices are local to their respective order. Each row addresses
    // one complete source set. Only sets with exactly one exchanged site
    // change under a transposition.
    static final int[] mask=new int[SETS],index=new int[1<<K],offset=new int[SETS],
            left=new int[PAIRS],right=new int[PAIRS];
    static final int[][] change=new int[PAIRS][2+16+56];
    static {
        int r=0,o=0;
        for(int k=1;k<=3;k++){
            int rows=k==1?K:k==2?45:120,n=0;
            for(int b=1;b<index.length;b++)if(Integer.bitCount(b)==k){
                mask[r]=b;index[b]=n++;offset[r++]=o;o+=rows;
            }
            if(n!=rows)throw new AssertionError("SUBSET_COUNT");
        }
        if(r!=SETS||o!=CELLS)throw new AssertionError("SUBSET_LAYOUT");
        int p=0;
        for(int i=0;i<K;i++)for(int j=i+1;j<K;j++){
            left[p]=i;right[p]=j;
            int n=0;
            for(int a=0;a<SETS;a++)if(Integer.bitCount(mask[a]&((1<<i)|(1<<j)))==1)
                change[p][n++]=a;
            if(n!=change[p++].length)throw new AssertionError("SUBSET_ORBIT");
        }
    }
    static void image(int[] assignment,int[] to){
        for(int r=0;r<SETS;r++){
            int b=mask[r],z=0;
            while(b!=0){z|=1<<assignment[Integer.numberOfTrailingZeros(b)];b&=b-1;}
            to[r]=z;
        }
    }

    static final class Stamp {
        int issued=-1;
        // Data needed for fitting and scoring the actual issued experts,
        // regardless of the order of subsequent publications.
        final double[] design=new double[D*CELL],gram=new double[D*D],beta=new double[H*D];
    }

    static final class Bank {
        final double logAge;
        final double[] flow=new double[CELLS],gram=new double[D*D],target=new double[D];
        int at=-1;
        double unit=1.,square,amount;
        Bank(int span){logAge=-StrictMath.log(2.)/span;}
        // Stored counts use a common unit. A late result is inserted at
        // the weight appropriate for its issue, never at full weight today.
        void arrive(int t,int issued,int[] actual,double[] x,double[] g){
            if(t<at||issued>=t)throw new IllegalStateException("COHORT_TIME");
            if(at>=0){
                double r=StrictMath.exp((t-at)*logAge);
                unit*=r;
                if(unit<1.e-36){
                    for(int a=0;a<CELLS;a++)flow[a]*=unit;
                    unit=1.;
                }
                amount*=r;square*=r*r;
                for(int a=0;a<gram.length;a++)gram[a]*=r;
                for(int a=0;a<D;a++)target[a]*=r;
            }
            at=t;
            double f=StrictMath.exp((t-issued-1)*logAge);
            double u=f/unit;
            for(int a=0;a<SETS;a++)flow[offset[a]+index[actual[a]]]+=u;
            amount+=f;square+=f*f;
            for(int a=0;a<D;a++)target[a]+=f*x[a];
            for(int a=0;a<gram.length;a++)gram[a]+=f*g[a];
        }
        // A single probe supplies all three orders and both directions
        // of the exchange. The diagonal of the proposal has zero change.
        void contrasts(int[] reference,int[] assignment,int[] row,int[] column,double[] result,int start){
            Arrays.fill(result,start,start+2*CELL,0.);
            double factor=unit/StrictMath.sqrt(1.+square);
            for(int p=0;p<PAIRS;p++){
                int i=left[p],j=right[p],a=assignment[i],b=assignment[j];
                int turn=(1<<a)|(1<<b);
                double one=0.,two=0.,three=0.;
                int[] changed=change[p];
                for(int n=0;n<changed.length;n++){
                    int g=changed[n],base=offset[g],z=reference[g];
                    double diff=flow[base+index[z^turn]]-flow[base+index[z]];
                    if(n<2)one+=diff;
                    else if(n<18)two+=diff;
                    else three+=diff;
                }
                int u=row[i]*K+column[b],v=row[j]*K+column[a];
                result[start+u]=result[start+v]=factor*(two-one);
                result[start+CELL+u]=result[start+CELL+v]=factor*(three-two);
            }
        }
        // Solve the joint ridge regression of the realized permutation
        // matrix onto the eight centered effects. At uniform, the exact
        // assignment covariance for centered matrices A,B is <A,B>/9.
        void fit(double[] l,double[] beta,int start){
            double ridge=1.+StrictMath.sqrt(amount);
            for(int i=0;i<D;i++){
                for(int j=0;j<=i;j++){
                    double v=gram[i*D+j]+(i==j?ridge:0.);
                    for(int a=0;a<j;a++)v-=l[D*i+a]*l[D*j+a];
                    if(i==j){
                        if(!(v>0.))throw new IllegalStateException("COHORT_INFORMATION");
                        l[D*i+i]=StrictMath.sqrt(v);
                    }else l[D*i+j]=v/l[D*j+j];
                }
                double w=target[i];
                for(int j=0;j<i;j++)w-=l[D*i+j]*beta[start+j];
                beta[start+i]=w/l[D*i+i];
            }
            for(int i=D-1;i>=0;i--){
                double w=beta[start+i];
                for(int j=i+1;j<D;j++)w-=l[D*j+i]*beta[start+j];
                beta[start+i]=w/l[D*i+i];
            }
        }
    }

    final Bank[] history=new Bank[H];
    final double[] weight=new double[H],scratch=new double[D*D],response=new double[D],
            cols=new double[K];
    final int[] row=new int[K],column=new int[K],observed=new int[K],sets=new int[SETS];
    final boolean[] active=new boolean[D];
    BoardCohortR24(){
        Arrays.fill(weight,1./H);
        for(int i=0;i<H;i++)history[i]=new Bank(SPANS[i]);
    }
    void context(Ticket q,int[] previous){
        for(int i=0;i<K;i++)q.context[q.row[i]]=q.column[previous[i]-1];
    }
    // Remove offsets constant on the space of permutations. The row
    // and column means have no effect on a normalized assignment but
    // would otherwise bias the information matrix and the ridge fit.
    void center(double[] x,int start){
        Arrays.fill(cols,0.);
        for(int i=0;i<K;i++){
            int r=start+K*i;
            double mean=0.;
            for(int j=0;j<K;j++)mean+=x[r+j];
            for(int j=0;j<K;j++)cols[j]+=(x[r+j]-=mean/K);
        }
        for(int i=0;i<CELL;i++)x[start+i]-=cols[i%K]/K;
    }
    @Override void score(Ticket q,double[] p){
        if(q.cohort==null)q.cohort=new Stamp();
        if(q.order==null)q.order=new BoardOrderR24.Receipt();
        Stamp s=q.cohort;
        if(s.issued>=0||q.issued<through)throw new IllegalStateException("COHORT_OVERWRITE");
        s.issued=q.order.issued=q.issued;
        for(int i=0;i<K;i++){row[q.row[i]]=i;column[q.column[i]]=i;}
        image(q.context,sets);
        double[] x=s.design;
        for(int h=0;h<H;h++){
            history[h].contrasts(sets,q.context,row,column,x,2*h*CELL);
            history[h].fit(scratch,s.beta,h*D);
        }
        Arrays.fill(potential,0.);
        for(int i=0;i<D;i++){
            center(x,i*CELL);
            double v=0.;
            for(int h=0;h<H;h++)v+=weight[h]*s.beta[h*D+i];
            for(int c=0;c<CELL;c++)potential[c]+=v*x[i*CELL+c];
            for(int j=0;j<=i;j++){
                double g=0.;
                for(int c=0;c<CELL;c++)g+=x[i*CELL+c]*x[j*CELL+c];
                s.gram[i*D+j]=s.gram[j*D+i]=g/(K-1);
            }
        }
        for(int c=0;c<CELL;c++)potential[c]=StrictMath.exp(Math.max(-3.,Math.min(3.,potential[c])));
        project(q.order,p);
    }
    // Half of the paired improvement in whole-board squared error of
    // the linear predictor U + X beta/9 vs U. U is the uniform matrix.
    // This is a mixing loss only; project() owns the issued probabilities.
    static double gain(Stamp s,double[] y,int h){
        double a=0.;
        for(int i=0;i<D;i++){
            double b=0.;
            for(int j=0;j<D;j++)b+=s.gram[i*D+j]*s.beta[h*D+j];
            a+=s.beta[h*D+i]*(y[i]-.5*b);
        }
        return a/(K-1);
    }
    @Override void reveal(Ticket q,int[] y,int t){
        if(q.masks[0]==0)return;
        Stamp s=q.cohort;
        if(s==null||s.issued!=q.issued||t<=s.issued||!ReplayDatasetR27.legal(y))
            throw new IllegalStateException("COHORT_STAMP");
        accept(q,q.order,y,t);
        for(int i=0;i<K;i++)observed[q.row[i]]=q.column[y[i]-1];
        image(observed,sets);
        for(int a=0;a<D;a++){
            double v=0.;
            for(int i=0;i<K;i++)v+=s.design[a*CELL+K*i+y[i]-1];
            response[a]=v;
            if(!active[a]&&s.gram[D*a+a]>0.){active[a]=true;learned++;}
        }
        double total=0.;
        for(int h=0;h<H;h++){
            double f=StrictMath.exp(history[h].logAge*(t-s.issued-1));
            total+=(weight[h]*=StrictMath.exp(Math.max(-1.,Math.min(1.,f*gain(s,response,h)))));
            history[h].arrive(t,s.issued,sets,response,s.gram);
        }
        for(int h=0;h<H;h++)weight[h]=.99*weight[h]/total+.01/H;
        s.issued=q.order.issued=-1;
        updates++;
    }
}
