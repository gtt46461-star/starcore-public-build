package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.PathMarketR24.H;
import static com.ethk3.novaonepro.strategyv2.PathTransferR24.*;

/**
 * Conditional distribution on the symmetric difference of two prospective
 * top-three sets. This is a second clock: the two sets can come from long
 * matrix fits even if only recent disagreements are useful. Neither a shared
 * hit nor a shared miss implies a preference. All ten outcomes are retained.
 *
 * Every specialist redistributes the original mass of the disagreement,
 * preserving relative probabilities on both sides. Combine their distributions
 * once per issue. Multiplying the likelihoods of correlated pairs would give
 * several independent votes to a single result.
 */
final class WindowContestR24 {
    static final int PAIRS=H*(H-1)/2,STATES=5,STRIDE=2*H,N=PAIRS*STRIDE;
    static final int EXTRA=1024*1024;
    static final long WORK=16384;
    private static final double RENEW=1./MARKS[2];
    private final byte[] events;
    private final int slots;
    private final int[] left=new int[PAIRS*STATES*H],right=new int[left.length];
    private final double[] weight=new double[N],shift=new double[K];
    private final int[] set=new int[H];
    private double reference=N;
    private final Log audit;
    private final boolean byState;
    WindowContestR24(int rows,Log log){
        this(rows,log,true);
    }
    WindowContestR24(int rows,Log log,boolean context){
        byState=context;
        slots=Math.min(LONGEST,Math.max(1,rows));
        events=new byte[slots*PAIRS];
        Arrays.fill(weight,1.);
        audit=log;
    }
    static final class Log {
        int issued,ready,different,feedback,exclusive,several,local,neutral;
        double relative;
        final int[] age=new int[H];
        final int[] support=new int[H];
        final int[] involved=new int[H];
        int last=-1,first=-1,second=-1,memory=-1,seen,side,code,consulted;
        double share,baseline;
        List<Object> record(){
            return Arrays.asList(issued,ready,different,feedback,exclusive,several,local,neutral,relative,
                    age.clone(),support.clone(),involved.clone(),last,first,second,memory,seen,side,code,consulted,share,baseline);
        }
    }
    static final class Forecast {
        // Reused only after the pending ticket has been discharged/expired.
        // Store issue-time probabilities, never recompute from later counts.
        final double[] leftRate=new double[N],prior=new double[PAIRS];
        final int[] a=new int[PAIRS],b=new int[PAIRS],context=new int[PAIRS];
        final double[] base=new double[K];
        int used;
        boolean posted;
        void begin(){posted=false;used=0;}
    }
    // There is no arbitrary winner on a tie across rank three.
    static int top(double[] row,int offset){
        int mask=0;
        double third=0.;
        for(int r=0;r<3;r++){
            int k=-1;
            for(int j=0;j<K;j++)if((mask&(1<<j))==0&&(k<0||row[offset+j]>row[offset+k]))k=j;
            mask|=1<<k;third=row[offset+k];
        }
        for(int j=0;j<K;j++)if((mask&(1<<j))==0&&row[offset+j]==third)return 0;
        return mask;
    }
    // LEFT and RIGHT operators are separately centred assignment responses.
    // Which side do they favour on the two exclusive sets, before disclosure?
    private static int context(Forecast f,PathTransferR24.Forecast raw,int l,int r,int p){
        double x=0.,y=0.;
        for(int j=0;j<K;j++){
            int sign=((f.a[p]>>>j)&1)-((f.b[p]>>>j)&1);
            if(sign==0)continue;
            int i=ROUTES*K*l+j,k=ROUTES*K*r+j;
            x+=sign*(raw.values[i+K]+raw.values[k+K]);
            y+=sign*(raw.values[i+2*K]+raw.values[k+2*K]);
        }
        return 1+(x>0.?1:0)+(y>0.?2:0);
    }
    private static int slot(int p,int mode,int k){return (p*STATES+mode)*H+k;}
    int support(int p,int mode,int k){
        int at=slot(p,mode,k);return left[at]+right[at];
    }
    // Same issue ordinals and exact sliding boundary as the parent. A late
    // result outside the short window can train a longer one only.
    void change(int t,int k,int direction){
        int start=(t%slots)*PAIRS;
        for(int p=0;p<PAIRS;p++){
            int event=events[start+p];
            if(event==0)continue;
            int[] which=event>0?left:right;
            int i=slot(p,0,k),j=slot(p,Math.abs(event),k);
            which[i]+=direction;which[j]+=direction;
            check(which[i]>=0&&which[j]>=0);
        }
    }
    private static double mass(double[] base,int mask){
        double total=0.;
        for(;mask!=0;mask&=mask-1)total+=1.+base[Integer.numberOfTrailingZeros(mask)];
        return total;
    }
    void post(Forecast f,PathTransferR24.Forecast raw,double[] stamps,int row){
        check(!f.posted&&raw.selected>=0);
        f.posted=true;
        audit.issued++;
        audit.last=row;audit.first=audit.second=audit.memory=-1;
        audit.code=audit.side=audit.seen=audit.consulted=0;
        audit.share=audit.baseline=0.;
        System.arraycopy(raw.aggregate,0,f.base,0,K);
        Arrays.fill(shift,0.);
        for(int h=0;h<H;h++){
            set[h]=Double.isFinite(stamps[h])?top(raw.combined,h*K):0;
            if(set[h]!=0)audit.support[h]++;
        }
        double charged=0.,largest=0.;
        int p=0,active=0;
        for(int l=0;l<H;l++)for(int r=l+1;r<H;r++,p++){
            f.a[p]=f.b[p]=0;
            if(set[l]==0||set[r]==0||set[l]==set[r])continue;
            f.a[p]=set[l]&~set[r];f.b[p]=set[r]&~set[l];
            int state=f.context[p]=context(f,raw,l,r,p);
            int index=p*STRIDE;
            double a=mass(f.base,f.a[p]),b=mass(f.base,f.b[p]);
            double base=f.prior[p]=a/(a+b);
            double difference=0.;
            for(int i=0;i<STRIDE;i++){
                int k=i%H,which=i<H?0:state;
                int pos=index+i,c=slot(p,which,k);
                int n=left[c]+right[c];
                if(!byState&&i>=H||row<MARKS[k]||n==0){f.leftRate[pos]=0.;continue;}
                // Jeffreys predictive on an exclusive result. Back off to
                // the unchanged expert when its frozen base is better.
                double u=f.leftRate[pos]=(left[c]+.5)/(n+1.);
                double w=weight[pos];
                charged+=w;active++;
                difference+=w*(u-base);
                if(w>largest){
                    largest=w;audit.first=l;audit.second=r;audit.memory=k;
                    audit.seen=n;audit.side=left[c];audit.code=which;
                    audit.share=u;audit.baseline=base;
                }
            }
            for(int j=0;j<K;j++){
                if((f.a[p]&(1<<j))!=0)shift[j]+=difference/base;
                if((f.b[p]&(1<<j))!=0)shift[j]-=difference/(1.-base);
            }
        }
        f.used=audit.consulted=active;
        if(active==0){audit.neutral++;return;}
        // Each awake specialist is paired with an equal slice of the
        // no-change prior. Unavailable horizons do not dilute the result.
        double total=charged+reference*active/N;
        check(Double.isFinite(total)&&total>0.);
        double sum=0.;
        for(int j=0;j<K;j++){
            double next=f.base[j]+(1.+f.base[j])*shift[j]/total;
            check(next> -1.&&next<K-1.);
            raw.aggregate[j]=next;sum+=next;
        }
        check(Math.abs(sum)<1.e-8);
        audit.ready++;audit.involved[audit.first]++;audit.involved[audit.second]++;
        audit.age[audit.memory]++;if(audit.code!=0)audit.local++;
        if(top(raw.aggregate,0)!=top(f.base,0))audit.different++;
    }
    void remember(int t,Forecast f,int y,double[] issued){
        int start=(t%slots)*PAIRS;
        Arrays.fill(events,start,start+PAIRS,(byte)0);
        if(!f.posted)return;
        check(y>=0&&y<K);
        audit.feedback++;
        double ratio=(1.+issued[y])/(1.+f.base[y]);
        check(Double.isFinite(ratio)&&ratio>0.);
        audit.relative+=StrictMath.log(ratio);
        boolean found=false,ambiguous=false;
        int awake=0;
        for(int p=0;p<PAIRS;p++){
            if(f.a[p]==0)continue;
            boolean a=(f.a[p]&(1<<y))!=0,b=(f.b[p]&(1<<y))!=0;
            if(a||b){
                events[start+p]=(byte)(a?f.context[p]:-f.context[p]);
                if(found)ambiguous=true;
                found=true;
            }
            for(int i=p*STRIDE;i<(p+1)*STRIDE;i++){
                double u=f.leftRate[i];if(u==0.)continue;
                double lift=a?u/f.prior[p]:b?(1.-u)/(1.-f.prior[p]):1.;
                weight[i]*=lift/ratio;awake++;
            }
        }
        check(awake==f.used);
        if(found)audit.exclusive++;
        if(ambiguous)audit.several++;
        if(awake==0)return;
        reference*=1.+awake/(double)N*(1./ratio-1.);
        // Delayed labels can arrive out of issue order. Re-normalize the
        // current portfolio after applying the posted likelihood ratio.
        double total=reference;
        for(double x:weight)total+=x;
        check(Double.isFinite(total)&&total>0.);
        double scale=(1.-RENEW)*2.*N/total;
        reference=reference*scale+N*RENEW;
        for(int i=0;i<N;i++)weight[i]=weight[i]*scale+RENEW;
    }
}
