package com.ethk3.novaonepro.strategyv2;

import java.util.Arrays;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/**
 * Contextual readout of a frozen 10 x 10 prediction. No value or physical
 * position is a key. Learn which *relative role* within the current
 * permutation has outperformed its peers. Each observation is the whole
 * opening and each competitor commits one position before seeing it.
 */
final class BoardRoutingR24 {
    private BoardRoutingR24(){}
    // A two-bit tag disjoint from all previously valid laws. Single-bit
    // corruption of an old selector must not activate an alternative model.
    static final int MARK=0x01400000;
    static boolean enabled(int gene){return (gene&MARK)==MARK;}
    static int original(int gene){
        if(BoardSignalR24.tagged(gene))return gene^(MARK|BoardSignalR24.MARK);
        return enabled(gene)?gene^MARK:gene;
    }

    static boolean member(PolicyAstR27.Node n){
        if(BoardBlendR24.blend(n))return member(BoardBlendR24.arm(n,0))||member(BoardBlendR24.arm(n,1));
        return n!=null&&BoardPreferenceR24.OP.equals(n.op)&&n.ints.length==3&&(enabled(n.ints[2])||BoardMatchedR24.root(n))&&BoardPreferenceR24.validGene(n.ints[2]);
    }
    static final int H=4,ARMS=3;
    static final int JOINT=K,CONTEXT=JOINT+K*K,STATES=CONTEXT+4*K*K;
    static final int ANCHOR=H*ARMS;
    /** Counts on the SAME dates. It is not a replay of the other
     * selector's calendar. Never use these counters as ranking inputs. */
    static final class Impact {
        int eligible,changed,signals,redirected,saved,lost;
        void count(Tape field,int t,int[] y,int site,boolean hit,boolean act){
            int prior=field.originalSite[t];
            if(prior<1||prior>K||site!=field.at(t))throw new IllegalStateException("R24_SITE_ORIGIN");
            eligible++;
            if(prior!=site)changed++;
            if(!act)return;
            signals++;
            if(prior==site)return;
            redirected++;
            boolean earlier=(field.rows.members(t,prior-1)&(1<<(y[prior-1]-1)))!=0;
            if(hit&&!earlier)saved++;
            if(!hit&&earlier)lost++;
        }
    }

    /** Sealed at t, including the exact positions that lost the vote. */
    static final class Ballot {
        final int[] keys=new int[ARMS*K],pick=new int[ANCHOR+1];
        final double[] means=new double[K];
        int issued,actual;
    }

    // Tied roles always share a bin. A tie never resolves to the lowest
    // physical site, including when the full board is relabelled.
    static int ordinal(double[] v,int start,int i){
        double a=v[start+i];int less=0,equal=0;
        for(int j=0;j<K;j++){
            double b=v[start+j];
            if(b<a-1.e-12)less++;
            else if(Math.abs(a-b)<=1.e-12)equal++;
        }
        return less+(equal-1)/2;
    }

    static void encode(Ballot b,double[] x,double[] raw){
        // The two orthogonalized design axes and their interaction are
        // discovered on TRAIN. A context is a property of the entire
        // pre-draw graph, not the observed label or a particular digit.
        double congruence=0.,drift=0.;
        for(int i=0;i<K;i++){
            congruence+=x[3*K+i]*x[4*K+i];
            drift+=x[5*K+i]*raw[4*K+i];
        }
        int shape=(congruence>0.?1:0)+(drift>0.?2:0);
        for(int i=0;i<K;i++){
            int compound=ordinal(x,5*K,i);
            int main=ordinal(x,3*K,i);
            b.keys[i]=compound;
            b.keys[K+i]=JOINT+K*main+compound;
            b.keys[2*K+i]=CONTEXT+(shape*K+main)*K+compound;
        }
    }

    // Posterior predictive rank of the same latent percentile among a
    // second group of nine rivals. With a uniform prior, a rank r gives
    // Beta(r+1,K-r). Integrate the next binomial order against that beta.
    // This shares strength between adjacent roles without imposing an
    // increasing or decreasing effect or breaking a true tie by site id.
    static final double[] KERNEL=kernel();
    static double[] kernel(){
        var out=new double[K*K];
        for(int r=0;r<K;r++){
            double z=out[r*K]=1.;
            for(int j=1;j<K;j++){
                out[r*K+j]=out[r*K+j-1]*(K-j)*(r+j)/(j*(2*K-1.-r-j));
                z+=out[r*K+j];
            }
            for(int j=0;j<K;j++)out[r*K+j]/=z;
        }
        return out;
    }

    /** Fractional observations and lazy aging. No tenfold evidence
     * inflation when several rows fall in the same equivalence class. */
    static final class History {
        final double[] n=new double[STATES],sum=new double[STATES];
        final double decay;
        int through=-1;
        double clock=1.;
        History(int span){decay=StrictMath.pow(.5,1./span);}
        void age(int t){
            if(through==t)return;
            if(through>t)throw new IllegalArgumentException("BOARD_ROUTE_CLOCK");
            if(through>=0)clock*=through+1==t?decay:StrictMath.pow(decay,t-through);
            through=t;
            if(clock<.00001){
                for(int j=0;j<STATES;j++){sum[j]*=clock;n[j]*=clock;}
                clock=1.;
            }
        }
        double neighborhood(int r){
            double y=0.,w=0.;
            for(int j=0;j<K;j++){
                if(j==r)continue; // do not count a cell as its own prior
                double c=KERNEL[r*K+j];
                y+=c*sum[j];w+=c*n[j];
            }
            return y*clock/(K+w*clock);
        }
        double estimate(int j,double parent){
            // Recursive partial pooling, including an unseen child cell.
            return (sum[j]*clock+K*parent)/(n[j]*clock+K);
        }
        void update(Ballot b,double[] credit,int[] multiplicity,int delay){
            double w=(delay==0?1.:StrictMath.pow(decay,delay))/clock;
            for(int j=0;j<b.keys.length;j++){
                int key=b.keys[j];
                double value=w/multiplicity[j];
                n[key]+=value;sum[key]+=value*credit[j%K];
            }
        }
    }

    /** Each horizon supplies a sequence of conditionally refined choices.
     * Maintain switching likelihoods versus the original paired readout.
     * For a discordant pair the alternative posits odds 2:1 in favour of
     * the challenger. Concordant results contain no directional evidence.
     * A fixed-share prior attaches new evidence to recent as well as old
     * regimes. This is a routing score, never an independent-future test. */
    static final class Learner {
        final History[] h=new History[H];
        final double[] weight=new double[ANCHOR+1];
        final double[] residual=new double[K],candidate=new double[K],vote=new double[K];
        final int[] multiplicity=new int[K*ARMS];
        int settled,replaced,submitted;
        Learner(){
            for(int j=0;j<H;j++)h[j]=new History(SPANS[j]);
            Arrays.fill(weight,.5/ANCHOR);weight[ANCHOR]=.5;
        }
        void predict(Ticket q,double[] raw,double[] x,double[] rank){
            if(q.ballot==null)q.ballot=new Ballot();
            var b=q.ballot;b.issued=q.issued;
            encode(b,x,raw);
            Arrays.fill(vote,0.);
            int keep=b.pick[ANCHOR]=best(rank);
            if(keep>=0)vote[keep]=weight[ANCHOR];
            double avg=0.;
            for(int i=0;i<K;i++)avg+=q.mass[i]/K;
            for(int i=0;i<K;i++)b.means[i]=q.mass[i]-avg;
            for(int j=0;j<H;j++){
                History a=h[j];a.age(q.issued);
                for(int i=0;i<K;i++)residual[i]=a.neighborhood(b.keys[i]);
                for(int k=0;k<ARMS;k++){
                    for(int i=0;i<K;i++){
                        residual[i]=a.estimate(b.keys[k*K+i],residual[i]);
                        candidate[i]=b.means[i]+residual[i];
                    }
                    int arm=j*ARMS+k,selected=b.pick[arm]=best(candidate);
                    if(selected>=0)vote[selected]+=weight[arm];
                }
            }
            // No override while cold, on a tie or with no supported
            // improvement. Never alter a row distribution or its K3 set.
            int elected=best(vote);
            if(keep>=0&&settled>=24&&elected>=0&&elected!=keep&&vote[elected]>weight[ANCHOR]){
                double change=rank[keep]-rank[elected]+(vote[elected]-vote[keep])/K;
                // Penalize other ranks rather than inflating probability.
                if(rank[elected]>-2.+1.e-12){
                    for(int i=0;i<K;i++)if(i!=elected)rank[i]=Math.max(-2.,rank[i]-change);
                    replaced++;
                }
            }
            b.actual=best(rank);submitted++;
        }
        static int hit(Ticket q,int[] label,int i){return (q.masks[i]>>>(label[i]-1))&1;}
        void settle(Ticket q,int[] label,int t){
            Ballot b=q.ballot;
            if(q.masks[0]==0||b==null)return;
            if(b.issued!=q.issued||t<=q.issued)throw new IllegalArgumentException("BOARD_ROUTE_EARLY");
            int delay=t-q.issued-1;
            double mean=0.;
            for(int i=0;i<K;i++)mean+=hit(q,label,i)/(double)K;
            for(int i=0;i<K;i++)residual[i]=hit(q,label,i)-mean-b.means[i];
            for(int j=0;j<multiplicity.length;j++){
                int count=0,at=j-j%K;
                for(int i=at;i<at+K;i++)if(b.keys[i]==b.keys[j])count++;
                multiplicity[j]=count;
            }
            for(var a:h){a.age(t);a.update(b,residual,multiplicity,delay);}
            int keep=b.pick[ANCHOR];
            if(keep>=0){
                int base=hit(q,label,keep);
                double total=weight[ANCHOR];
                for(int j=0;j<ANCHOR;j++){
                    int site=b.pick[j];
                    int diff=site<0?0:hit(q,label,site)-base;
                    double ratio=diff==0?1.:diff>0?4./3.:2./3.;
                    if(delay>0)ratio=StrictMath.pow(ratio,1./(1.+delay));
                    total+=(weight[j]*=ratio);
                }
                double share=1./StrictMath.sqrt(settled+K*K);
                for(int j=0;j<=ANCHOR;j++){
                    double prior=j==ANCHOR?.5:.5/ANCHOR;
                    weight[j]=(1.-share)*weight[j]/total+share*prior;
                }
            }
            settled++;
        }
    }
}
