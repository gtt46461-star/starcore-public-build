package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.InnovationTransportR24.R;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;

/**
 * Supervised distributed-lag prediction of the next permutation error.
 *
 * One design column is an entire ten-position by eight-contrast field.
 * For each scale we use its two disjoint means and their signed difference.
 * Regressing the next field on the joint design separates nested windows
 * that would otherwise count the same innovations several times. Two
 * regressions share a frozen design but learn at distinct time scales.
 * The blend is scored on their saved pre-draw predictions, never refitted
 * on the row being predicted. This is not a confidence or eligibility test.
 */
final class ResponseFieldR24 {
    static final String OP="set_response",ABI="R24_RESIDUAL_REGRESSION_1";
    private static final int[] SPAN={10,100,360,1000,2000,4000,8000};
    static final int H=SPAN.length,N=2*H,MAX=SPAN[H-1];
    static final int WORK=32768;
    // Packed float timeline, pending pre-draw designs, two KxD forecasts
    // per pending ticket, two regressions and a margin for headers/scratch.
    static int extra(int end){
        check(end>=0&&end<=10000);
        return Math.min(end,MAX)*(4*R+5)+WAIT*(4*N*R+16*R+128)+(320<<10);
    }
    static final class Log {
        int issued,trained,used,fast,contrasts,peak,partialInputs,partialUpdates;
        final int[] visible=new int[H],led=new int[H];
        final double[] last=new double[N];
        List<Object> values(){
            return Arrays.asList(ABI,issued,trained,used,fast,contrasts,peak,visible.clone(),led.clone(),last.clone(),partialInputs,partialUpdates);
        }
    }

    /** Exactly one entry per observed prediction. Cells expire by issue
     * time, not callback count. The owner drops all unresolved entries
     * on a known discontinuity. No later correction enters an old design. */
    static void describe(StringBuilder out,Object raw,int emitted,int settled){
        var v=InductionReadbackR24.list(raw,12);
        check(ABI.equals(v.get(0)));
        int n=MatrixReceiptR24.n(v,1),trained=MatrixReceiptR24.n(v,2),used=MatrixReceiptR24.n(v,3);
        int fast=MatrixReceiptR24.n(v,4),slope=MatrixReceiptR24.n(v,5),depth=MatrixReceiptR24.n(v,6);
        check(n>=emitted&&n<=10000&&trained<=n&&trained<=settled&&used<=n&&fast<=used
                &&slope<=used&&depth<=H&&(depth>0||used==0));
        int prefix=MatrixReceiptR24.n(v,10),partial=MatrixReceiptR24.n(v,11);
        check(prefix+n<=10000&&partial<=prefix);
        var visible=InductionReadbackR24.list(v.get(7),H);
        var led=InductionReadbackR24.list(v.get(8),H);
        var last=InductionReadbackR24.list(v.get(9),N);
        out.append("\n多期误差回归 · 学习 ").append(trained).append(" 次，参与计算 ").append(used)
                .append(" 期，近期权重过半 ").append(fast).append(" 期，方向变化参与 ").append(slope).append(" 期");
        out.append("\n部分输入 · 传递路径不可用 ").append(prefix).append(" 期，仅更新已知列 ")
                .append(partial).append(" 次，不计入预测与命中");
        out.append("\n窗口（期） · 可用次数 / 主导次数 · 最近一次水平与变化系数");
        int total=0,seen=0;
        for(int h=0;h<H;h++){
            int a=MatrixReceiptR24.n(visible,h),b=MatrixReceiptR24.n(led,h);
            total+=b;seen+=a;
            check(a<=n&&b<=a);
            double x=InductionReadbackR24.finite(last.get(2*h)),y=InductionReadbackR24.finite(last.get(2*h+1));
            check(a!=0||x==0.&&y==0.);
            if(a==0)continue;
            out.append(String.format(Locale.ROOT,"\n%d · %d / %d · %+.4f，%+.4f",SPAN[h],a,b,x,y));
        }
        check(total==used&&seen>=depth&&seen<=n*depth);
        if(seen==0)out.append(" · 无可用窗口");
    }
    private final int size;
    private final int[] stamp;
    private final boolean[] complete;
    private final float[] history;
    private final double[][] parts=new double[N][R];
    private final int[] count=new int[N],joint=new int[N];
    private final double[] energy=new double[N],orbital=new double[N];
    private int now=-1,first;
    final Log log;
    private final Cut mode;
    private final double[] gram=new double[N*N],rhs=new double[N],target=new double[R];
    private final double[] level=new double[R],slope=new double[R];
    private final double[] mixed=new double[N];
    private final Ridge historyFit=new Ridge(),localFit=new Ridge();
    private final Sample[] pending=new Sample[WAIT];
    private double preference,variance;
    private int updates,leading;
    private double lastFast;
    ResponseFieldR24(int end,Cut cut,Log audit){
        check(end>=0&&end<=10000);
        size=Math.max(1,Math.min(MAX,end));stamp=new int[size];Arrays.fill(stamp,-1);
        history=new float[size*R];complete=new boolean[size];mode=cut;log=audit;
        Arrays.setAll(pending,i->new Sample());
    }
    static final class Sample {
        int issue=-1,mask;
        final float[] features=new float[N*R];
        final double[] slow=new double[R],quick=new double[R];
        boolean used,partial;
    }
    static final class Ridge {
        final double[] a=new double[N*N],b=new double[N],weight=new double[N],l=new double[N*N];
        boolean changed;
        void clear(){
            Arrays.fill(a,0.);Arrays.fill(b,0.);Arrays.fill(weight,0.);changed=false;
        }
        void update(double[] gram,double[] rhs,double decay,double gain){
            for(int i=0;i<N;i++){
                b[i]=decay*b[i]+gain*rhs[i];
                for(int j=0;j<=i;j++){
                    int k=i*N+j;a[k]=decay*a[k]+gain*gram[k];
                }
            }
            changed=true;
        }
        // Solve (I + X'X) w = X'y. The unit ridge is defined on bounded
        // columns. Do not turn a singular system into a guessed weight.
        void fit(){
            if(!changed)return;
            for(int i=0;i<N;i++){
                for(int j=0;j<=i;j++){
                    double z=a[i*N+j]+(i==j?1.:0.);
                    for(int k=0;k<j;k++)z-=l[i*N+k]*l[j*N+k];
                    if(i==j){check(z>0.&&Double.isFinite(z));l[i*N+j]=StrictMath.sqrt(z);}
                    else l[i*N+j]=z/l[j*N+j];
                }
                double r=b[i];
                for(int k=0;k<i;k++)r-=l[i*N+k]*weight[k];
                weight[i]=r/l[i*N+i];
            }
            for(int i=N-1;i>=0;i--){
                double r=weight[i];
                for(int k=i+1;k<N;k++)r-=l[k*N+i]*weight[k];
                weight[i]=r/l[i*N+i];check(Double.isFinite(weight[i]));
            }
            changed=false;
        }
    }
    private void adjust(int issue,int part,int sign){
        if(issue<first||stamp[issue%size]!=issue)return;
        double[] sum=parts[part];int at=(issue%size)*R;
        double power=0.,action=0.;
        boolean full=complete[issue%size];
        for(int i=0;i<R;i++){
            double z=history[at+i];sum[i]+=sign*z;
            if(i%D<4)power+=z*z;else action+=z*z;
        }
        energy[part]+=sign*power;count[part]+=sign;
        if(full){orbital[part]+=sign*action;joint[part]+=sign;}
        check(joint[part]>=0&&joint[part]<=count[part]);
        if(joint[part]==0){
            orbital[part]=0.;
            for(int i=4;i<R;i+=D)Arrays.fill(sum,i,i+4,0.);
        }
        check(count[part]>=0&&count[part]<=SPAN[part/2]/2);
        if(count[part]==0){Arrays.fill(sum,0.);energy[part]=0.;}
    }
    void advance(int t,boolean reset){
        check(t==now+1);now=t;
        if(reset||t==0){
            first=t;updates=0;preference=variance=0.;
            for(double[] a:parts)Arrays.fill(a,0.);
            Arrays.fill(count,0);Arrays.fill(energy,0.);
            Arrays.fill(joint,0);Arrays.fill(orbital,0.);
            historyFit.clear();localFit.clear();
            return;
        }
        for(int k=0;k<H;k++){
            int border=t-1-SPAN[k]/2;
            adjust(t-1-SPAN[k],2*k+1,-1);
            adjust(border,2*k,-1);adjust(border,2*k+1,1);
        }
    }
    int count(int scale,boolean recent){return count[2*scale+(recent?0:1)];}
    double sum(int scale,boolean recent,int axis){return parts[2*scale+(recent?0:1)][axis];}
    private void remember(int issue,double[] residual,boolean full){
        check(issue>=first&&issue<now&&now-issue<=WAIT&&now-issue<=size);
        int slot=issue%size;
        check(stamp[slot]<first||stamp[slot]<=now-1-size);
        stamp[slot]=issue;complete[slot]=full;
        for(int i=0;i<R;i++)history[slot*R+i]=full||i%D<4?(float)residual[i]:0f;
        for(int k=0;k<H;k++)if(now-issue<=SPAN[k])
            adjust(issue,2*k+(now-issue<=SPAN[k]/2?0:1),1);
    }
    private int features(Sample f){
        Arrays.fill(f.features,0f);int mask=0;
        for(int k=0;k<H;k++){
            int p=2*k,q=p+1,h=SPAN[k];
            int newN=count[p],oldN=count[q];
            if(now-first<h||4*newN<h||4*oldN<h)continue;
            mask|=1<<k;if(log!=null&&!f.partial)log.visible[k]++;
            boolean available=!f.partial&&4*joint[p]>=h&&4*joint[q]>=h;
            // Whiten the two half-window means by their joint energy.
            // A quiet field cannot create an arbitrarily large slope.
            double noise=Math.max(0.,energy[p])/(newN*(double)newN)+
                    Math.max(0.,energy[q])/(oldN*(double)oldN);
            if(available)noise+=Math.max(0.,orbital[p])/(joint[p]*(double)joint[p])+
                    Math.max(0.,orbital[q])/(joint[q]*(double)joint[q]);
            double a=1.+noise,b=a;
            for(int j=0;j<R;j++){
                if(j%D>=4&&!available)continue;
                double newest=parts[p][j]/(j%D<4?newN:joint[p]),older=parts[q][j]/(j%D<4?oldN:joint[q]);
                double u=newest+older,v=newest-older;
                a+=u*u;b+=v*v;
                f.features[p*R+j]=(float)u;f.features[q*R+j]=(float)v;
            }
            double ra=1./StrictMath.sqrt(a),rb=1./StrictMath.sqrt(b);
            for(int j=0;j<R;j++){
                f.features[p*R+j]*=ra;f.features[q*R+j]*=rb;
            }
        }
        return mask;
    }
    boolean issue(double[] state){return issue(state,false);}
    boolean issue(double[] state,boolean partial){
        check(now>=0&&state.length==InnovationTransportR24.STATE);
        Sample f=pending[now%WAIT];check(f.issue<first||f.issue<=now-WAIT);
        f.issue=now;f.partial=partial;f.mask=features(f);f.used=false;
        Arrays.fill(state,0.);state[0]=1.;
        if(log!=null&&partial)log.partialInputs++;
        if(log!=null&&!partial){log.issued++;log.peak=Math.max(log.peak,Integer.bitCount(f.mask));}
        if(f.mask==0)return false;
        historyFit.fit();localFit.fit();
        double fast=mode==Cut.LONG_ONLY?0.:mode==Cut.SHORT_ONLY?1.:
                .5+.5*StrictMath.tanh(preference/StrictMath.sqrt(1.+variance));
        Arrays.fill(f.slow,0.);Arrays.fill(f.quick,0.);
        Arrays.fill(level,0.);Arrays.fill(slope,0.);Arrays.fill(mixed,0.);
        int best=-1;double lead=0.,power=0.,velocity=0.;
        for(int i=0;i<N;i++){
            if((f.mask&(1<<(i/2)))==0)continue;
            double x=historyFit.weight[i],y=localFit.weight[i];
            mixed[i]=x+fast*(y-x);
            double size2=0.;
            for(int j=0;j<R;j++){
                double z=f.features[i*R+j],m=mixed[i]*z;
                f.slow[j]+=x*z;f.quick[j]+=y*z;
                level[j]+=m;if((i&1)!=0)slope[j]+=m;
                size2+=m*m;
            }
            if(size2>lead){best=i/2;lead=size2;}
        }
        for(int j=0;j<R;j++){
            power+=level[j]*level[j];velocity+=slope[j]*slope[j];
        }
        if(best<0||!(power>0.))return false;
        // Feed the estimated field and its signed temporal component to
        // the oriented area and feedback path, preserving column order.
        InnovationTransportR24.coordinates(level,slope,1,velocity>0.?1:0,mode,state);
        f.used=true;leading=best;lastFast=fast;
        if(log!=null&&!partial){
            log.used++;log.led[best]++;if(fast>.5)log.fast++;
            if(velocity>0.)log.contrasts++;
            System.arraycopy(mixed,0,log.last,0,N);
        }
        return true;
    }
    /** Read once at the scoring boundary. Never revisit a later ring for
     * the support of an earlier prediction, even when the slot survives. */
    ForecastWindowR24.Frame decision(OrbitSpectrumR24.Clock clock){
        check(now==clock.t);
        Sample f=pending[now%WAIT];
        if(f.issue!=now||!f.used||f.partial||clock.source<0)return null;
        List<Object> rows=new ArrayList<>();
        for(int k=0;k<H;k++)if((f.mask&(1<<k))!=0){
            int p=2*k;
            rows.add(Arrays.asList(SPAN[k],count[p],count[p+1],joint[p],joint[p+1],mixed[p],mixed[p+1]));
        }
        return new ForecastWindowR24.Frame(clock,rows,SPAN[leading],updates,lastFast,now-first);
    }
    static boolean span(int n){return Arrays.binarySearch(SPAN,n)>=0;}
    void receive(int index,double[] residual){
        Sample f=pending[index%WAIT];
        check(index>=first&&index<now&&f.issue==index&&residual.length==R);
        double norm=1.;
        for(int i=0;i<R;i++){
            if(f.partial&&i%D>=4)continue;
            double x=residual[i];check(Double.isFinite(x)&&Math.abs(x)<=8.);norm+=x*x;
        }
        remember(index,residual,!f.partial);
        f.issue=-1;
        if(f.mask==0)return;
        norm=StrictMath.sqrt(norm);
        double gain=0.;
        for(int r=0;r<R;r++){
            double y=target[r]=f.partial&&r%D>=4?0.:residual[r]/norm;
            double a=f.slow[r]-y,b=f.quick[r]-y;
            gain+=a*a-b*b;
        }
        for(int i=0;i<N;i++){
            double sum=0.;
            for(int r=0;r<R;r++)sum+=f.features[i*R+r]*target[r];
            rhs[i]=sum;
            for(int j=0;j<=i;j++){
                double dot=0.;
                if(((f.mask>>(j/2))&1)!=0&&((f.mask>>(i/2))&1)!=0){
                    for(int r=0;r<R;r++)dot+=(double)f.features[i*R+r]*f.features[j*R+r];
                }
                gram[i*N+j]=dot;
            }
        }
        double horizon=StrictMath.sqrt(1.+updates),retain=StrictMath.exp(-1./horizon);
        double lagWeight=StrictMath.exp(-(now-index-1)/horizon);
        historyFit.update(gram,rhs,1.,1.);
        localFit.update(gram,rhs,retain,lagWeight);
        // Losses belong to the two original predictions even when other
        // settlements arrived in the meantime.
        if(f.used){
            gain*=lagWeight;preference=retain*preference+gain;variance=retain*variance+gain*gain;
        }
        updates++;if(log!=null){if(f.partial)log.partialUpdates++;else log.trained++;}
    }
}
