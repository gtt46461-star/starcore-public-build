package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.Basis;

/**
 * A stationary site can have a consistently larger top-three mass even
 * on dates when its conditional hit probability is entirely ordinary.
 * Track the normal score and the usual assignment matrix of each site
 * using forecasts alone. Predict relative performance from departures
 * observed BEFORE incorporating today's board into those baselines.
 *
 * The caller keeps the original probabilities, mask, ring and price.
 * The delayed conditional likelihood in BoardSignalR24 sees the six
 * contrasts frozen at issue, together with the later opening.
 */
final class SiteContrastR24 {
    static final String ABI="R24_SITE_INNOVATION_1";
    // Both reserved bits are needed. The intact matched syntax underneath
    // can be unwrapped exactly, including a prior role preference.
    static final int FLAG=0x06000000;
    // Include the second, full-field conditional likelihood on a paid
    // comparison plus the prior forecast update on every input.
    static final int WORK=16384;
    static final long HEAP=16L<<10;
    static boolean enabled(int gene){return (gene&FLAG)==FLAG&&BoardMatchedR24.marked(gene);}
    static boolean root(PolicyAstR27.Node n){
        return BoardMatchedR24.root(n)&&enabled(n.ints[2])&&BoardMatchedR24.valid(n.ints[2]);
    }
    static int arms(PolicyAstR27.Node n){
        if(!BoardBlendR24.blend(n))return root(n)?1:0;
        return (root(BoardBlendR24.arm(n,0))?1:0)+(root(BoardBlendR24.arm(n,1))?1:0);
    }
    /** Online switching distribution over four pre-draw predictors and
     * the equal-subset control. Each memory length gives a different
     * return speed to the same prior. The prior reserves half its mass for
     * retaining the original position. No label at issue, no re-ranking
     * after a late label. Score one complete conditional subset per date. */
    static final class Confidence {
        static final int HOME=H;
        final double[][] state=new double[H][H+1];
        final double[] logGain=new double[H],prior=new double[H+1];
        int through=-1;
        double trace;
        Confidence(){
            Arrays.fill(prior,.5/H);prior[HOME]=.5;
            for(double[] line:state)System.arraycopy(prior,0,line,0,prior.length);
        }
        private void advance(int t){
            if(t<through)throw new IllegalStateException("R24_SITE_EVIDENCE_ORDER");
            if(through>=0&&t>through)for(int h=0;h<H;h++){
                double remain=StrictMath.pow(.5,(t-through)/(double)SPANS[h]);
                double[] line=state[h];
                for(int j=0;j<=H;j++)line[j]=prior[j]+remain*(line[j]-prior[j]);
            }
            through=t;
        }
        void freeze(int t,double[] receipt){
            advance(t);
            Arrays.fill(receipt,0.);
            for(double[] line:state)for(int j=0;j<=H;j++)receipt[j]+=line[j]/H;
        }
        static double reliability(double[] receipt,int h){
            double x=receipt[h];
            // Loss of whole-board support preserves the original position.
            // Only attenuate a window already supported by eligible actions.
            if(receipt[HOME]>=.5||x<=0.)return 0.;
            return x/(x+receipt[HOME]/H);
        }
        void observe(int at,int issued,double[] receipt){
            if(at<=issued)throw new IllegalStateException("R24_SITE_EVIDENCE_EARLY");
            advance(at);
            // The score belongs to the distribution committed at issue.
            // The arrival only affects later predictions. Conditional
            // likelihood ratios are bounded by binomial(10,5).
            double mix=receipt[HOME];
            for(int j=0;j<H;j++){
                if(!Double.isFinite(logGain[j])||logGain[j]>StrictMath.log(252.)+1e-9)
                    throw new IllegalStateException("R24_SITE_EVIDENCE_RANGE");
                mix+=receipt[j]*StrictMath.exp(logGain[j]);
            }
            if(!(mix>0.)||!Double.isFinite(mix))throw new IllegalStateException("R24_SITE_EVIDENCE_MIX");
            trace+=StrictMath.log(mix);
            for(int h=0;h<H;h++){
                double age=StrictMath.pow(.5,(at-issued-1)/(double)SPANS[h]);
                double[] line=state[h];double total=line[HOME];
                for(int j=0;j<H;j++)total+=(line[j]*=StrictMath.exp(logGain[j]*age));
                for(int j=0;j<=H;j++)line[j]/=total;
            }
        }
    }
    private static final int H=4,N=K+CELL;
    private final double[][] prior=new double[H][N];
    private final double[] weight=new double[H],fresh=new double[N],shock=new double[CELL],cols=new double[K];
    private long last;
    private boolean open;

    /** For centered mass m_i - mean(m), retain four separate innovations.
     * At cell level remove the row and column means of log p. The omitted
     * row/column potentials cancel on every complete assignment. The
     * resulting four-cell difference is a two-site log odds ratio. */
    private void prepare(int[] masks,double[] probability,double[] mass){
        Arrays.fill(cols,0.);
        double avg=0.;
        for(int i=0;i<K;i++){
            int off=i*K;
            if(Integer.bitCount(masks[i])!=3||(masks[i]>>>K)!=0||!Double.isFinite(mass[i]))
                throw new IllegalArgumentException("R24_SITE_MASK");
            avg+=mass[i]/K;
            double row=0.;
            for(int k=0;k<K;k++){
                double p=probability[off+k];
                if(!Double.isFinite(p)||p<0.||p>1.+1e-10)throw new IllegalArgumentException("R24_SITE_CELL");
                row+=(fresh[K+off+k]=StrictMath.log(Math.max(1e-12,p)))/K;
            }
            for(int k=0;k<K;k++)cols[k]+=(fresh[K+off+k]-=row)/K;
        }
        for(int i=0;i<K;i++){
            fresh[i]=mass[i]-avg;
            for(int k=0;k<K;k++)fresh[K+i*K+k]-=cols[k];
        }
    }
    /** One call per original forecast, including ones that never act.
     * The state machine is owned by a single complete stream. */
    void features(long ordinal,int[] masks,double[] probability,double[] mass,double[] out){
        if(open&&ordinal<=last)throw new IllegalStateException("R24_SITE_ORDER");
        prepare(masks,probability,mass);
        Arrays.fill(shock,0.);Arrays.fill(out,0.);
        for(int h=0;h<H;h++){
            double n=!open?0.:weight[h]*StrictMath.pow(.5,(ordinal-last)/(double)SPANS[h]);
            double keep=n/(n+1.);
            double[] b=prior[h];
            for(int a=0;a<N;a++){
                double delta=fresh[a]-b[a];
                if(a<K)out[h*K+a]=keep*delta;
                else shock[a-K]+=keep*delta/H;
                b[a]+=delta/(n+1.);
            }
            weight[h]=n+1.;
        }
        last=ordinal;open=true;
        // Contrast the same three labels at every competing site. For an
        // exclusive pair k in A_i and l in A_j, the exchange advantage is
        // (r_ik-r_jk) - (r_il-r_jl). Accumulate the two directed terms
        // separately to find which endpoint originated a changed claim.
        for(int i=0;i<K;i++)for(int j=0;j<i;j++){
            int a=masks[i]&~masks[j],b=masks[j]&~masks[i];
            int count=Integer.bitCount(a);
            if(count==0)continue;
            double left=0.,right=0.;
            for(int k=0;k<K;k++){
                double delta=shock[i*K+k]-shock[j*K+k];
                if((a&(1<<k))!=0)left+=delta;
                if((b&(1<<k))!=0)right-=delta;
            }
            double contrast=(left-right)/(count*(K-1));
            out[4*K+i]+=contrast;out[4*K+j]-=contrast;
            double exchange=(left+right)/(count*(K-1));
            out[5*K+i]+=exchange;out[5*K+j]+=exchange;
        }
        for(int h=0;h<6;h++)Basis.normalize(out,K*h);
    }
}
