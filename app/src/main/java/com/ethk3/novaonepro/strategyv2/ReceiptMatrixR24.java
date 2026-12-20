package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;

/**
 * Event-time matrix learner. A training edge is released exactly once,
 * when every constituent has become visible. A late edge contributes at
 * its actual age, never at the old prediction date. It can teach a future
 * matrix even if no forecast existed when its label was drawn. In contrast,
 * the weights on the horizons can learn ONLY from immutable issued vectors.
 *
 * TRANSITION estimates the target category given a past source symbol.
 * ORBIT conditions a distribution of destination slots on the cycle length
 * containing the source in the relative permutation of two past draws.
 * The latter is equivariant to an arbitrary simultaneous relabelling.
 * A separate matrix is fitted for every actual lag. A missing transition
 * is never presented as a lag-one observation.
 */
final class ReceiptMatrixR24 {
    static final String TRANSITION="receipt_transition", ORBIT="receipt_orbit";
    static final String ABI="R24_EVENT_MATRIX_1";
    static final int LAGS=16, WORK=4096, PENDING=128;
    enum Cut { FULL, FIRST_LAG, ON_TIME_ONLY, ONE_SCALE, FROZEN }
    static final class Audit {
        int released,late,learned,backfilled,cleared,scored,settled,expired,missing;
        final int[] issued=new int[LAGS],samples=new int[LAGS];
        final double[] lastWeights=new double[5];
    }
    private static final int[] HALF={8,64,512,4096};
    private static final int B=HALF.length,N=B+1,K=10,M=LAGS*K;
    private static final double[][] KEEP=new double[B][PENDING+1];
    static {
        for(int b=0;b<B;b++)for(int i=0;i<=PENDING;i++)
            KEEP[b][i]=StrictMath.pow(.5,(double)i/HALF[b]);
    }
    static long bytes(int to){return 224L*1024+8L*to;}
    static boolean supports(String op){return TRANSITION.equals(op)||ORBIT.equals(op);}
    static boolean present(PolicyAstR27.Node node){
        if(supports(node.op))return true;
        for(var k:node.kids)if(present(k))return true;
        return false;
    }
    private final ReplayDatasetR27 d;
    private final int target,source;
    private final int[][] labels;
    private final boolean orbit;
    private final Cut cut;
    private final Audit audit;
    // An index heap avoids objects per archived row. Closed segments are
    // forgotten in constant time. No array is sized by a calendar ordinal.
    private final int[] pending;
    private int size,first;
    private final boolean[] known;
    private final byte[] context;
    private final int[] clock=new int[M],support=new int[M];
    private final double[] table=new double[M*B*(K+1)],mix=new double[LAGS*N];
    private final int[] ticket=new int[PENDING],lag=new int[PENDING];
    private final double[] issued=new double[PENDING*N*K];
    private final double[] factor=new double[B];
    private ReceiptMatrixR24(ReplayDatasetR27 data,String kind,int tp,int src,int[][] y,int end,Cut mode,Audit a){
        this.d=data;orbit=kind.equals(ORBIT);labels=y;target=tp-1;source=src-1;cut=mode;audit=a;
        pending=new int[end];known=new boolean[end];context=new byte[end];
        Arrays.fill(context,(byte)-1);clear(0);
    }
    private void clear(int t){
        if(t!=0&&audit!=null){
            audit.cleared++;for(int i:ticket)if(i>=0)audit.expired++;
        }
        size=0;first=t;
        Arrays.fill(table,0);Arrays.fill(clock,-1);Arrays.fill(support,0);Arrays.fill(ticket,-1);
        Arrays.fill(mix,1.0/N);
    }
    private boolean before(int a,int b){
        long x=d.knownAtR31[a],y=d.knownAtR31[b];
        return x<y||x==y&&a<b;
    }
    private void insert(int row){
        int i=size++;
        while(i>0){
            int p=(i-1)>>>1;
            if(before(pending[p],row))break;
            pending[i]=pending[p];i=p;
        }
        pending[i]=row;
    }
    private int pop(){
        int row=pending[0],v=pending[--size],i=0;
        while(2*i+1<size){
            int next=2*i+1;
            if(next+1<size&&before(pending[next+1],pending[next]))next++;
            if(before(v,pending[next]))break;
            pending[i]=pending[next];i=next;
        }
        if(size>0)pending[i]=v;
        return row;
    }
    private static int slot(int[] row,int y){
        for(int j=0;j<K;j++)if(row[j]==y)return j;
        throw new IllegalArgumentException("R24_RECEIPT_PERMUTATION");
    }
    private int key(int base){
        if(base<first||!known[base])return -1;
        if(!orbit)return d.draws[base][source]-1;
        if(base==first||!known[base-1])return -1;
        if(context[base]>=0)return context[base];
        int j=source;
        for(int len=1;len<=K;len++){
            j=slot(d.draws[base-1],d.draws[base][j]);
            if(j==source)return context[base]=(byte)(len-1);
        }
        throw new IllegalArgumentException("R24_RECEIPT_CYCLE");
    }
    private static double decay(int h,int dt){
        return dt<=PENDING?KEEP[h][dt]:StrictMath.pow(.5,(double)dt/HALF[h]);
    }
    private void advance(int row,int t){
        int previous=clock[row];
        if(previous==t)return;
        clock[row]=t;
        if(previous<0)return;
        if(t<previous)throw new IllegalStateException("R24_RECEIPT_ORDER");
        for(int h=0;h<B;h++){
            double a=decay(h,t-previous);
            int j=(row*B+h)*(K+1);
            for(int k=0;k<=K;k++)table[j+k]*=a;
        }
    }
    private void observe(int base,int result,int t){
        if(base<first||result>=t||!known[result])return;
        int x=key(base);if(x<0)return;
        int gap=result-base-1;
        int y=labels[result][target];
        int category=orbit?slot(d.draws[base],y):y-1;
        if(category<0||category>=K)throw new IllegalArgumentException("R24_RECEIPT_LABEL");
        int row=gap*K+x;
        advance(row,t);
        support[row]++;
        int age=t-1-result;
        for(int h=0;h<B;h++){
            double w=age==0?1:decay(h,age);
            int j=(row*B+h)*(K+1);
            table[j+category]+=w;table[j+K]+=w;
        }
        LearningStepsR24.observed(t);
        if(audit!=null){
            audit.learned++;audit.samples[gap]++;
            if(age!=0)audit.backfilled++;
        }
    }
    private void settle(int r,int t){
        int id=r%PENDING;
        if(ticket[id]!=r)return;
        ticket[id]=-1;
        int start=id*N*K+labels[r][target]-1,offset=lag[id]*N;
        double trust=decay(1,t-r-1),norm=0;
        for(int k=0;k<N;k++){
            double likelihood=issued[start+k*K];
            mix[offset+k]*=1+trust*(K*likelihood-1);
            norm+=mix[offset+k];
        }
        for(int k=0;k<N;k++)mix[offset+k]=.98*mix[offset+k]/norm+.02/N;
        if(audit!=null)audit.settled++;
    }
    private void release(int r,int t){
        if(known[r]||r<first||r>=t)throw new IllegalStateException("R24_RECEIPT_RELEASE");
        known[r]=true;
        if(audit!=null){audit.released++;if(t-r>1)audit.late++;}
        if(cut==Cut.FROZEN)return;
        settle(r,t);
        // Complete all edges for which this receipt is the last
        // constituent. The three roles are disjoint and a later update
        // cannot visit a completed edge a second time.
        for(int delta=1;delta<=(cut==Cut.FIRST_LAG?1:LAGS);delta++){
            observe(r-delta,r,t);
            if(r+delta>=t)continue;
            observe(r,r+delta,t);
            if(orbit)observe(r+1,r+1+delta,t);
        }
    }
    private boolean forecast(int t,double[] out){
        int id=t%PENDING;
        if(ticket[id]!=-1){
            ticket[id]=-1;
            if(audit!=null)audit.expired++;
        }
        for(int g=0;g<(cut==Cut.FIRST_LAG?1:LAGS);g++){
            int base=t-g-1,x=key(base);
            if(x<0)continue;
            int row=g*K+x;
            if(cut!=Cut.FROZEN&&support[row]<4)continue;
            advance(row,t);
            int index=id*N*K;
            for(int h=0;h<B;h++){
                int j=(row*B+h)*(K+1);
                factor[h]=1/(table[j+K]+10);
            }
            double peak=0,low=1;
            for(int k=0;k<K;k++){
                int digit=orbit?d.draws[base][k]-1:k;
                double prediction=0;
                for(int h=0;h<N;h++){
                    double q=h==B?.1:(table[(row*B+h)*(K+1)+k]+1)*factor[h];
                    issued[index+h*K+digit]=q;
                    double w=cut==Cut.ONE_SCALE?(h==B-1?1:0):mix[g*N+h];
                    prediction+=q*w;
                }
                out[t*K+digit]=prediction;peak=Math.max(peak,prediction);low=Math.min(low,prediction);
            }
            if(cut!=Cut.FROZEN&&peak-low<1.e-10){
                Arrays.fill(out,t*K,t*K+K,Double.NaN);
                continue;
            }
            if(cut!=Cut.FROZEN){ticket[id]=t;lag[id]=g;}
            if(audit!=null){
                audit.scored++;audit.issued[g]++;
                System.arraycopy(mix,g*N,audit.lastWeights,0,N);
            }
            return true;
        }
        return false;
    }
    private void run(int end,double[] out){
        long last=-1;
        for(int t=0;t<end;t++){
            if((t&7)==0)CooperativeContinuationR26.poll();
            long at=d.causal.before(t);
            if(t!=0&&(!d.consecutive(t,1)||!d.legacyIdentityR31&&(at<=0||last<=0||at<=last)))
                clear(t);
            last=at;
            if(!d.legacyIdentityR31&&at<=0){if(audit!=null)audit.missing++;continue;}
            if(t>first){
                int r=t-1;
                if(d.legacyIdentityR31)release(r,t);
                else{
                    if(d.recordedDrawKnownByR341(r,Long.MAX_VALUE)
                            &&(cut!=Cut.ON_TIME_ONLY||d.recordedDrawKnownByR341(r,at)))insert(r);
                    while(size>0&&d.recordedDrawKnownByR341(pending[0],at)){
                        CooperativeContinuationR26.poll();
                        release(pop(),t);
                    }
                }
            }
            if(!forecast(t,out)&&audit!=null)audit.missing++;
        }
    }
    static void fill(ReplayDatasetR27 d,String kind,int tp,int src,int[][] labels,int end,
                     double[] out,Cut mode,Audit audit){
        if(!supports(kind)||tp<1||tp>K||src<1||src>K||end<0||end>d.size()||mode==null
                ||labels.length<end||out.length!=K*d.size())throw new IllegalArgumentException("R24_RECEIPT_SHAPE");
        Arrays.fill(out,Double.NaN);
        new ReceiptMatrixR24(d,kind,tp,src,labels,end,mode,audit).run(end,out);
    }
}
