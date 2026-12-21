package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import java.util.List;
import static com.ethk3.novaonepro.strategyv2.AllocationInputR24.N;
import static com.ethk3.novaonepro.strategyv2.AllocationExchangeR24.SEATS;
import static com.ethk3.novaonepro.strategyv2.AllocationExchangeR24.mask;
import static com.ethk3.novaonepro.strategyv2.AllocationExchangeR24.clearBoundary;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;
import static com.ethk3.novaonepro.strategyv2.HankelProgramR24.Cut;

/**
 * The sign of the joint likelihood derivative need not predict the
 * sign of a change at the requested position. Compare exclusive seats
 * with the pre-window law on this very issue. Freeze their identity,
 * partition and issued odds in the pending record. The two matchings
 * used for fitting the joint law are NEVER mutated by the allocator.
 */
final class HankelBoundaryR24 {
    private static final int BITS=14,REVERT=1<<13;
    private final int[] order=new int[N],old=new int[N],sorted=new int[N];
    private final double[] output=new double[N];
    private final boolean active;
    private final int row;
    final HankelPartitionR24 fit;
    int exposed,ties,questions,slots,acted,swaps,observed,learned,restored,won,lost;
    double logGain,marginal;
    HankelBoundaryR24(int target,Cut cut){
        active=cut!=Cut.NO_BOUNDARY;row=target*N;fit=new HankelPartitionR24(cut);
    }
    void clear(){fit.clear();}
    // Five relations, all at the issue clock. No nominal digit,
    // observed target count, or post hoc feature selection enters.
    private int context(HankelIssueR24 f,HankelIssueR24.Law base,int x,int y,
                        HankelConditionalR24 head,HankelIssueR24.Law law){
        double ax=head==null?f.a[row+x]:head.direct[x],ay=head==null?f.a[row+y]:head.direct[y];
        double bx=head==null?f.b[row+x]:head.other[x],by=head==null?f.b[row+y]:head.other[y];
        double a=ax-ay,b=bx-by,du=law.u-base.u,dv=law.v-base.v;
        double fresh=StrictMath.log(law.p[x]/law.p[y]),prior=StrictMath.log(base.p[y]/base.p[x]);
        double direct=head!=null?du*a:HankelIssueR24.SCALE*(du*a+dv*b);
        // The rest of the log-odds shift is the difference of the log
        // ratios of the two corresponding assignment minors.
        double other=fresh+prior-direct;
        double area=(base.u*law.v-base.v*law.u)*(ax*by-ay*bx);
        double projection=0.,transport=0.;
        for(int level=0;level<SCALES;level++){
            if((f.mask&(1<<level))==0)continue;
            int i=WIDTH*level;
            // Contract the displacement and the target column
            // contrast with the Haar response covariance at this lag.
            double uv=f.x[i+2],uu=f.x[i+3],vv=f.x[i+4];
            projection+=a*(uu*du+uv*dv)+b*(uv*du+vv*dv);
            // An oriented two-form between successive response scales.
            if(level>0&&(f.mask&(1<<(level-1)))!=0){
                transport+=(a*dv-b*du)*(f.x[i-WIDTH]*f.x[i+1]-f.x[i+1-WIDTH]*f.x[i]);
            }
        }
        return (fresh>prior?1:0)|(other>0.?2:0)|(area>0.?4:0)
                |(projection>0.?8:0)|(transport>0.?16:0);
    }
    double[] issue(HankelIssueR24 f){return issue(f,null);}
    double[] issue(HankelIssueR24 f,HankelConditionalR24 activeHead){
        f.seats=0;
        if(f.conditional&&activeHead==null)throw new IllegalStateException("R24_FOCUS_HEAD");
        var head=f.conditional&&f.depth>0?activeHead:null;
        var law=f.conditional&&f.depth==0?HankelConditionalR24.original(f):f.full;
        if(!active||!f.emitted||f.window.used==0&&f.depth==0)return law.p;
        var base=head==null&&f.window.used>0?f.window.initial:f.prior;
        if(!base.active())return law.p;
        exposed++;
        int raw=mask(law.p,order),prior=mask(base.p,old);
        if(raw!=law.k3||prior!=base.k3)throw new IllegalStateException("R24_FOCUS_ORIGIN");
        if(!clearBoundary(law.p,order)||!clearBoundary(base.p,old)){ties++;return law.p;}
        if(raw==prior)return law.p;
        questions++;
        System.arraycopy(law.p,0,output,0,N);
        int i=0,j=0,k=0,chosen=raw;
        while(i<SEATS){
            int x=order[i++];
            if((prior&(1<<x))!=0)continue;
            while((raw&(1<<old[j]))!=0)j++;
            int y=old[j++],code=context(f,base,x,y,head,law);
            double p=fit.forecast(code);
            int pair=x|(y<<4)|(code<<8);
            if(p<.5-1.e-12){
                chosen^=(1<<x)|(1<<y);
                pair|=REVERT;
                output[x]=law.p[y];output[y]=law.p[x];
                swaps++;
            }
            if(k==0)f.seat0=p;
            else if(k==1)f.seat1=p;
            else f.seat2=p;
            f.seats|=(long)pair<<(BITS*k);
            k++;slots++;
        }
        if(chosen!=raw)acted++;
        if(chosen!=mask(output,sorted))throw new IllegalStateException("R24_FOCUS_MASK");
        for(i=0;i<SEATS;i++)if(law.p[order[i]]!=output[sorted[i]])
            throw new IllegalStateException("R24_FOCUS_SPECTRUM");
        return output;
    }
    void settle(HankelIssueR24 f,int actual){
        if(f.seats==0)return;
        observed++;
        long bits=f.seats;
        f.seats=0;
        for(int i=0;bits!=0;bits>>>=BITS,i++){
            int x=(int)bits&15,y=(int)(bits>>>4)&15,code=(int)(bits>>>8)&31;
            if(x!=actual&&y!=actual)continue;
            double p=i==0?f.seat0:i==1?f.seat1:f.seat2;
            double px=f.full.p[x],py=f.full.p[y];
            logGain+=StrictMath.log((actual==x?p:1.-p)*(px+py)/f.full.p[actual]);
            if((bits&REVERT)!=0){
                restored++;
                if(y==actual)won++;else lost++;
                marginal+=StrictMath.log((y==actual?px:py)/f.full.p[actual]);
            }
            fit.learn(code,actual==x?1:0);
            learned++;return;
        }
    }
    void check(){
        if(questions+ties>exposed||questions>slots||slots>SEATS*questions||swaps>slots
                ||acted>questions||acted>swaps||swaps>SEATS*acted||observed>questions
                ||learned>observed||fit.feedback!=learned||fit.populated>HankelPartitionR24.SETS*learned
                ||restored>acted||restored>learned||won+lost!=restored||!Double.isFinite(logGain+marginal))
            throw new IllegalStateException("R24_FOCUS_COUNTS");
    }
    List<Object> snapshot(){
        check();
        return Arrays.asList(exposed,ties,questions,slots,acted,swaps,observed,learned,restored,
                won,lost,fit.populated,logGain,marginal);
    }
}
